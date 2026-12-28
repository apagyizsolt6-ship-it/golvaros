package hu.csalad.golvaros

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** Mennyit beszéljen a kommentátor ezen a telefonon. */
enum class Talk(val label: String) { MUCH("Sokat beszél"), KEY("Csak a fontosat"), OFF("Kikapcsolva") }

/** A hang mélysége; az AUTO férfihangnál nem nyúl hozzá, más hangot mélyít. */
enum class Depth(val label: String, val pitch: Float?) { AUTO("Férfias", null), DEEP("Nagyon mély", 0.55f), PLAIN("Eredeti", 1f) }

enum class VoiceState { STARTING, READY, NO_HUNGARIAN, FAILED }

/** A telefon saját magyar felolvasója; ha nincs, a játék attól még megy, a felirat megmarad. */
class Commentator(context: Context, private val onState: (VoiceState) -> Unit) {
    private val waiting = AtomicInteger(0)
    private var ready = false
    private var voices: List<Voice> = emptyList()
    private var male = false
    private var depth = Depth.AUTO
    private var tts: TextToSpeech? = null

    /** Ennyi magyar hang közül lehet választani. */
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
            engine.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) = finished()
                @Deprecated("Régi Androidok hívják") override fun onError(id: String?) = finished()
                override fun onError(id: String?, code: Int) = finished()
                override fun onStop(id: String?, interrupted: Boolean) = finished()
            })
            // Elöl a férfihangok, aztán a net nélkül is működők
            voices = engine.voices.orEmpty()
                .filter { it.locale.language == "hu" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                .sortedWith(compareByDescending<Voice> { it.isMale }.thenBy { it.isNetworkConnectionRequired }.thenBy { it.name })
            ready = true
            onState(VoiceState.READY)
        }.onFailure { onState(VoiceState.FAILED) }
    }

    private val Voice.isMale: Boolean
        get() = name.lowercase().let { ("male" in it && "female" !in it) || "smtm" in it }

    private fun finished() {
        waiting.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    fun use(voice: Int, depth: Depth) {
        this.depth = depth
        val chosen = voices.getOrNull(if (voices.isEmpty()) 0 else voice.mod(voices.size)) ?: return
        male = chosen.isMale
        runCatching { tts?.voice = chosen }
    }

    /** Az [excited] mondat félbeszakítja az előzőt; a nem [key] mondat kimarad, ha sok vár még. */
    fun say(text: String, key: Boolean, excited: Boolean) {
        val engine = tts ?: return
        if (!ready || (!key && waiting.get() >= 2)) return
        runCatching {
            val base = depth.pitch ?: if (male) 1f else 0.7f
            engine.setPitch(if (excited) base * 1.12f else base)
            engine.setSpeechRate(if (excited) 1.2f else 1.08f)
            if (excited) waiting.set(0)
            waiting.incrementAndGet()
            engine.speak(
                text, if (excited) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "g${System.nanoTime()}"
            )
        }
    }

    fun hush() {
        waiting.set(0)
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching { tts?.shutdown() }
        tts = null
    }
}
