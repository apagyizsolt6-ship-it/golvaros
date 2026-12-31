package hu.csalad.golvaros

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** Mennyit beszéljen a kommentátor ezen a telefonon. */
enum class Talk(val label: String) { MUCH("Sokat beszél"), KEY("Csak a fontosat"), OFF("Kikapcsolva") }

/** Imre felvételei az appban vannak, a női hang a telefon saját felolvasója. */
enum class Narrator(val label: String) { IMRE("Imre (férfi)"), WOMAN("Női hang") }

enum class VoiceState { STARTING, READY, NO_HUNGARIAN, FAILED }

private val attributes: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

/** Kimondja a közvetítés mondatait; hiba esetén csendben marad, a felirat akkor is látszik. */
class Commentator(private val context: Context, private val phrases: Phrases, private val onState: (VoiceState) -> Unit) {
    var narrator = Narrator.IMRE
        set(value) {
            hush()
            field = value
        }

    /** A nehéz szavak leírása a telefon felolvasójának. */
    var spoken: Map<Spoken, String> = emptyMap()

    // Imre: a felvételek sorban, egymás után
    private val clips: Set<String> = runCatching { context.assets.list("imre")?.toSet() }.getOrNull().orEmpty()
    private val queue = ArrayDeque<String>()
    private var player: MediaPlayer? = null

    // A telefon felolvasója
    private val waiting = AtomicInteger(0)
    private var ready = false
    private var voices: List<Voice> = emptyList()
    private var tts: TextToSpeech? = null
    val voiceCount: Int get() = voices.size

    init {
        tts = runCatching {
            TextToSpeech(context.applicationContext) { status -> started(status == TextToSpeech.SUCCESS) }
        }.getOrElse { onState(VoiceState.FAILED); null }
    }

    private fun started(success: Boolean) {
        val engine = tts
        if (!success || engine == null) return onState(VoiceState.FAILED)
        runCatching {
            if (engine.setLanguage(Locale("hu", "HU")) < TextToSpeech.LANG_AVAILABLE) return onState(VoiceState.NO_HUNGARIAN)
            engine.setAudioAttributes(attributes)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) = finished()
                @Deprecated("Régi Androidok hívják") override fun onError(id: String?) = finished()
                override fun onError(id: String?, code: Int) = finished()
                override fun onStop(id: String?, interrupted: Boolean) = finished()
            })
            voices = engine.voices.orEmpty()
                .filter { it.locale.language == "hu" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenBy { it.name })
            ready = true
            onState(VoiceState.READY)
        }.onFailure { onState(VoiceState.FAILED) }
    }

    private fun finished() {
        waiting.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    fun useVoice(index: Int) {
        val chosen = voices.getOrNull(if (voices.isEmpty()) 0 else index.mod(voices.size)) ?: return
        runCatching { tts?.voice = chosen }
    }

    /** Az izgatott mondat félbeszakítja az előzőt; a nem fontos kimarad, ha sok vár még. */
    fun say(line: Line) = if (narrator == Narrator.IMRE) play(line) else read(line)

    private fun play(line: Line) {
        if (!line.key && queue.size >= 2) return
        if (line.excited) hush()
        // Amiről nincs felvétel (például egy vendég neve), az kimarad, a felirat mutatja
        queue += line.parts.mapNotNull { part ->
            when {
                part.startsWith(GOAL_MARK) -> "gol/${part.removePrefix(GOAL_MARK)}.ogg"
                part == WHISTLE_MARK -> WHISTLE_MARK
                else -> "${Phrases.clip(part)}.ogg".takeIf { it in clips }?.let { "imre/$it" }
            }
        }
        if (player == null) advance()
    }

    private fun advance() {
        release()
        val next = queue.removeFirstOrNull() ?: return
        runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(attributes)
                val file = if (next == WHISTLE_MARK) context.resources.openRawResourceFd(R.raw.sipszo) else context.assets.openFd(next)
                file.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                setOnCompletionListener { advance() }
                setOnErrorListener { _, _, _ -> advance(); true }
                prepare()
                start()
            }
        }.onFailure { advance() }
    }

    private fun release() {
        runCatching { player?.release() }
        player = null
    }

    private fun read(line: Line) {
        val engine = tts ?: return
        if (!ready || (!line.key && waiting.get() >= 2)) return
        runCatching {
            engine.setPitch(if (line.excited) 1.12f else 1f)
            engine.setSpeechRate(if (line.excited) 1.2f else 1.08f)
            if (line.excited) waiting.set(0)
            waiting.incrementAndGet()
            engine.speak(
                phrases.pronounce(line.text, spoken), if (line.excited) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null, "g${System.nanoTime()}"
            )
        }
    }

    fun hush() {
        queue.clear()
        release()
        waiting.set(0)
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        hush()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
