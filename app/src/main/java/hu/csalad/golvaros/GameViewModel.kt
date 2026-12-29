package hu.csalad.golvaros

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import hu.csalad.golvaros.game.COLOR_COUNT
import hu.csalad.golvaros.game.Bot
import hu.csalad.golvaros.game.BotLevel
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Player
import hu.csalad.golvaros.game.Rules
import hu.csalad.golvaros.game.pawnNames
import hu.csalad.golvaros.net.Room
import hu.csalad.golvaros.net.RoomException
import hu.csalad.golvaros.net.Rooms
import hu.csalad.golvaros.ui.Look
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Ennyi idő van egy körre, és ennyi után számít valaki hiányzónak. */
const val TURN_MILLIS = 60_000L
const val VAR_MILLIS = 20_000L
private const val BEAT_MILLIS = 25_000L

enum class Banner { START, TURN, UNLOCKED, GOLD, CRAZY, NEAR, TASK, DONE }

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("golvaros", Context.MODE_PRIVATE)
    private val rooms by lazy { Rooms() }

    var room by mutableStateOf<Room?>(null)
        private set
    var uid by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var name by mutableStateOf(prefs.getString("name", "").orEmpty())
        private set
    var look by mutableStateOf(
        Look.entries.firstOrNull { it.name == prefs.getString("look", null) } ?: Look.ARANY
    )
        private set
    var lastRoom by mutableStateOf(prefs.getString("room", null))
        private set

    /** Hátralévő másodpercek a körből; null, ha nem fut az időzítő. */
    var secondsLeft by mutableStateOf<Int?>(null)
        private set
    var missing by mutableStateOf<Set<String>>(emptySet())
        private set

    private var roomJob: Job? = null
    private var acting = false
    private var revSeenAt = 0L
    private var turnSeenAt = 0L
    private var animatedUntil = 0L
    private val seenAt = mutableMapOf<String, Long>()
    private val beatAt = mutableMapOf<String, Long>()
    private val signals = Signals(application)
    private var signalJob: Job? = null
    private var talkJob: Job? = null
    /** A kommentátor a saját telefonon. */
    var voiceState by mutableStateOf(VoiceState.STARTING)
        private set
    var talk by mutableStateOf(Talk.entries.firstOrNull { it.name == prefs.getString("talk", null) } ?: Talk.MUCH)
        private set
    var narrator by mutableStateOf(Narrator.entries.firstOrNull { it.name == prefs.getString("narrator", null) } ?: Narrator.IMRE)
        private set
    var voice by mutableStateOf(prefs.getInt("voice", 0))
        private set
    private val phrases = Phrases(application.assets.open("mondatok.txt").bufferedReader().use { it.readLines() })
    private val commentator: Commentator = Commentator(application, phrases) { state ->
        voiceState = state
        if (state == VoiceState.READY) applyVoice()
    }.also { it.narrator = narrator }
    val voiceCount: Int get() = commentator.voiceCount

    /** A kommentátor legutóbbi mondata, feliratként. */
    var caption by mutableStateOf("")
        private set

    /** Akiknek éppen nyitva van a játék. */
    var online by mutableStateOf<Set<String>>(emptySet())
        private set
    var banner by mutableStateOf<Banner?>(null)
        private set
    /** Igaz, amikor új titkos küldetés érkezett, és meg kell mutatni. */
    var newMission by mutableStateOf(false)
    var sound by mutableStateOf(prefs.getBoolean("sound", true))
        private set
    var vibration by mutableStateOf(prefs.getBoolean("vibration", true))
        private set

    val isHost: Boolean get() = room?.host == uid
    val myIndex: Int get() = room?.game?.players?.indexOfFirst { it.id == uid } ?: -1
    val me: Player? get() = room?.game?.players?.getOrNull(myIndex)
    val myTurn: Boolean
        get() = room?.game?.let { it.playing && it.pausedBy == null && it.actor == myIndex && !it.players[myIndex].away } == true

    fun rename(value: String) {
        name = value.take(16)
        prefs.edit().putString("name", name).apply()
    }

    fun choose(value: Look) {
        look = value
        prefs.edit().putString("look", value.name).apply()
    }

    /** A legutóbb választott bábu és szín, ezt ajánlja fel legközelebb is. */
    private val pawn: Int get() = prefs.getInt("pawn", 0)
    private val color: Int get() = prefs.getInt("color", 0)

    fun choosePawn(value: Int) {
        prefs.edit().putInt("pawn", value).apply()
        edit { game ->
            if (game.players.any { it.pawn == value }) game
            else game.copy(players = game.players.map { if (it.id == uid) it.copy(pawn = value) else it })
        }
    }

    fun chooseColor(value: Int) {
        prefs.edit().putInt("color", value).apply()
        edit { game ->
            if (game.players.any { it.color == value }) game
            else game.copy(players = game.players.map { if (it.id == uid) it.copy(color = value) else it })
        }
    }

    fun useSound(value: Boolean) {
        sound = value
        prefs.edit().putBoolean("sound", value).apply()
    }

    fun useVibration(value: Boolean) {
        vibration = value
        prefs.edit().putBoolean("vibration", value).apply()
    }

    fun useTalk(value: Talk) {
        talk = value
        prefs.edit().putString("talk", value.name).apply()
        if (value == Talk.OFF) commentator.hush()
    }

    fun useNarrator(value: Narrator) {
        narrator = value
        prefs.edit().putString("narrator", value.name).apply()
        commentator.narrator = value
        tryVoice()
    }

    fun nextVoice() {
        voice = (voice + 1) % voiceCount.coerceAtLeast(1)
        prefs.edit().putInt("voice", voice).apply()
        applyVoice()
        tryVoice()
    }

    private fun applyVoice() = commentator.useVoice(voice)

    fun tryVoice() {
        commentator.hush()
        commentator.say(Commentary.sample(phrases))
    }

    /** Elmondja, mi történt; hangosan csak a kijelölt telefon beszél, a felirat mindenhol megjelenik. */
    private fun narrate(old: Room, fresh: Room) {
        val lines = Commentary.script(phrases, old.game, fresh.game, fresh.rev * 7919 + fresh.code.hashCode())
        if (lines.isEmpty() || talk == Talk.OFF) return
        val start = now()
        talkJob = viewModelScope.launch {
            lines.forEach { line ->
                delay((start + line.at - now()).coerceAtLeast(0))
                val speaker = (room ?: return@launch).game.settings.speaker
                caption = line.text
                if ((speaker == null || speaker == uid) && (line.key || talk == Talk.MUCH)) {
                    commentator.say(line)
                }
            }
        }
    }

    override fun onCleared() {
        commentator.shutdown()
    }

    fun createRoom() = run {
        val code = rooms.create(cleanName(), pawn, color)
        enter(code)
    }

    fun joinRoom(code: String) = run {
        val clean = code.filter { it.isLetterOrDigit() }.uppercase()
        if (clean.length != 6) throw RoomException("A szobakód 6 betűből vagy számból áll.")
        rooms.join(clean, cleanName(), pawn, color)
        enter(clean)
    }

    private fun cleanName(): String =
        name.trim().ifEmpty { throw RoomException("Előbb írd be a neved.") }

    private suspend fun enter(code: String) {
        uid = rooms.signIn()
        prefs.edit().putString("room", code).apply()
        lastRoom = code
        follow(code)
    }

    private fun follow(code: String) {
        roomJob?.cancel()
        seenAt.clear()
        beatAt.clear()
        online = emptySet()
        missing = emptySet()
        roomJob = viewModelScope.launch {
            launch { guarded { rooms.listen(code).collect(::received) } }
            launch {
                quietly {
                    rooms.beats(code).collect { beats ->
                        beats.forEach { (id, time) ->
                            seenAt[id] = now()
                            beatAt[id] = time
                        }
                    }
                }
            }
            launch {
                while (isActive) {
                    quietly { rooms.beat(code, uid!!) }
                    delay(BEAT_MILLIS)
                }
            }
            launch {
                while (isActive) {
                    delay(400)
                    guarded { tick() }
                }
            }
        }
    }

    private fun received(fresh: Room?) {
        if (fresh == null || uid !in fresh.uids) {
            close(forget = true)
            message = "A szoba megszűnt."
            return
        }
        val old = room
        if (old != null && fresh.rev <= old.rev) return
        val time = now()
        if (old == null || old.game.actor != fresh.game.actor || old.game.turn != fresh.game.turn || old.game.round != fresh.game.round ||
            old.game.phase == Phase.LOBBY || (old.game.pausedBy != null && fresh.game.pausedBy == null)
        ) turnSeenAt = time
        revSeenAt = time
        if (old != null) {
            val length = Timeline(old.game, fresh.game).end
            if (length > 0) {
                animatedUntil = time + length
                // A meccs és a kerék ideje nem megy le a gondolkodási időből
                if (length > 3_000 || turnSeenAt == time) turnSeenAt = animatedUntil
            }
        }
        // Aki most került a szobába, annak is jár a türelmi idő
        fresh.uids.forEach { seenAt.getOrPut(it) { time } }
        val wasMine = old != null && myTurn
        val wasLocked = old != null && me?.unlocked == false
        val wasGoldLocked = old != null && me?.goldOpen == false
        val tasksBefore = old?.game?.tasksDone(myIndex) ?: 0
        room = fresh
        val started = old != null && old.game.phase == Phase.LOBBY && fresh.game.playing
        val newSeason = old != null && fresh.game.playing && fresh.game.report?.season != old.game.report?.season
        val opened = wasLocked && me?.unlocked == true && fresh.game.playing
        val notices = listOfNotNull(
            Banner.UNLOCKED.takeIf { opened },
            Banner.GOLD.takeIf { wasGoldLocked && me?.goldOpen == true && fresh.game.playing },
            Banner.TASK.takeIf { old != null && fresh.game.playing && fresh.game.phase != Phase.REVEAL && fresh.game.tasksDone(myIndex) > tasksBefore },
            Banner.NEAR.takeIf { old != null && fresh.game.players.count { it.near } > old.game.players.count { it.near } },
            Banner.DONE.takeIf { old != null && fresh.game.phase == Phase.REVEAL && old.game.phase != Phase.REVEAL },
            Banner.CRAZY.takeIf { old != null && fresh.game.crazy != null && old.game.round != fresh.game.round }
        )
        if (old != null) narrate(old, fresh)
        val swapped = old != null && fresh.game.playing && fresh.game.players.getOrNull(myIndex)?.swapped == true && old.game.players.getOrNull(myIndex)?.swapped == false
        if (swapped) newMission = true
        if (started || newSeason || notices.isNotEmpty() || (old != null && !wasMine && myTurn)) signal(started, newSeason, notices)
    }

    /** Sípszó a kezdéskor, rövid jelzés, amikor én jövök. */
    private fun signal(started: Boolean, newSeason: Boolean, notices: List<Banner>) {
        signalJob?.cancel()
        banner = null
        signalJob = viewModelScope.launch {
            if (started) {
                if (sound) signals.whistle()
                if (vibration) signals.longBuzz()
                banner = Banner.START
                delay(2_600)
                banner = null
            } else {
                // A jelzés megvárja, amíg a másik bábu a helyére ér
                delay((animatedUntil + 400 - now()).coerceAtLeast(0))
            }
            for (notice in notices) {
                if (vibration) { if (notice == Banner.TASK) signals.shortBuzz() else signals.longBuzz() }
                if (sound && notice == Banner.DONE) signals.whistle()
                banner = notice
                delay(2_600)
                banner = null
            }
            if (myTurn) {
                if (vibration) signals.shortBuzz()
                banner = Banner.TURN
                delay(1_400)
                banner = null
            }
            if (started || newSeason) newMission = true
        }
    }

    val isEnoughOffered: Boolean get() = room?.game?.let { it.settings.quest && it.playing && it.winner == null } == true

    fun enough(wants: Boolean) = edit { game -> uid?.let { Rules.enough(game, it, wants) } ?: game }

    fun pause() = edit { it.copy(pausedBy = me?.name ?: "Valaki") }

    fun resume() = edit { it.copy(pausedBy = null) }

    /** Leállítja a szoba figyelését. A játékba később vissza lehet lépni. */
    fun close(forget: Boolean = false) {
        roomJob?.cancel()
        roomJob = null
        signalJob?.cancel()
        talkJob?.cancel()
        commentator.hush()
        caption = ""
        banner = null
        newMission = false
        room = null
        secondsLeft = null
        if (forget) {
            prefs.edit().remove("room").apply()
            lastRoom = null
        }
    }

    fun leaveLobby() = run {
        val current = room ?: return@run
        val host = isHost
        // Előbb a figyelés áll le, hogy a saját kilépésünkről ne jöjjön hibaüzenet
        close(forget = true)
        if (host) {
            rooms.delete(current.code)
        } else {
            val game = current.game.copy(players = current.game.players.filter { it.id != uid })
            rooms.write(current, game, current.uids - uid!!)
        }
    }

    /** Bármilyen változtatás a szobán: váróterem, beállítások, helyettesítés. */
    fun edit(change: (Game) -> Game) = run {
        val current = room ?: return@run
        if (!rooms.write(current, change(current.game))) {
            message = "Közben más is módosított, próbáld újra."
        }
    }

    fun setAway(away: Boolean) = edit { game ->
        game.copy(players = game.players.map { if (it.id == uid) it.copy(away = away) else it })
    }

    fun addBot(level: BotLevel) = edit { game ->
        if (game.players.size >= 4) return@edit game
        val number = game.players.count { it.bot != null } + 1
        val id = generateSequence(1) { it + 1 }.map { "bot$it" }.first { i -> game.players.none { it.id == i } }
        val bot = Player(
            id = id, name = "Robi $number", bot = level,
            pawn = game.freePawn(pawnNames.indices.random()), color = game.freeColor((0 until COLOR_COUNT).random())
        )
        game.copy(players = game.players + bot)
    }

    fun start() = edit { Rules.start(it, Random.Default) }

    /** Új játék ugyanebben a szobában, ugyanazokkal a játékosokkal. */
    fun again() = edit { game ->
        Game(
            settings = game.settings,
            players = game.players.map { Player(id = it.id, name = it.name, pawn = it.pawn, color = it.color, bot = it.bot) }
        )
    }

    /** A saját lépésem. */
    fun act(change: (Game) -> Game) {
        if (myTurn) run { step(change) }
    }

    private suspend fun step(change: (Game) -> Game) {
        val current = room ?: return
        if (acting) return
        acting = true
        try {
            rooms.write(current, change(current.game))
        } finally {
            acting = false
        }
    }

    private fun isMissing(player: Player): Boolean =
        player.bot == null && player.id != uid && now() - (seenAt[player.id] ?: now()) > TURN_MILLIS

    /** Az első jelen lévő játékos telefonja lépteti a gépi és a hiányzó játékosokat. */
    private fun iDrive(game: Game): Boolean =
        game.players.firstOrNull { it.bot == null && !isMissing(it) }?.id == uid

    private suspend fun tick() {
        val game = room?.game ?: return
        missing = game.players.filter(::isMissing).map { it.id }.toSet()
        // A saját friss életjelem adja a viszonyítási időt
        val latest = beatAt.values.maxOrNull() ?: 0L
        online = game.players.filter { p ->
            p.id == uid || (!isMissing(p) && latest - (beatAt[p.id] ?: 0L) < TURN_MILLIS)
        }.map { it.id }.toSet()
        if (!game.playing || game.pausedBy != null) {
            secondsLeft = null
            return
        }
        val player = game.players[game.actor]
        val settings = game.settings
        val absent = isMissing(player)
        val bot = player.bot ?: settings.substituteLevel.takeIf { player.away || (absent && settings.substitute) }
        val waited = now() - revSeenAt
        // A videóbíróra mindig rövid az idő, hogy ne álljon a játék
        val quick = game.phase == Phase.VAR || game.phase == Phase.REVEAL
        val timed = settings.timer || quick
        val limit = if (quick) VAR_MILLIS else TURN_MILLIS
        val left = limit - (now() - turnSeenAt)
        secondsLeft = if (timed && bot == null) (left / 1000).toInt().coerceIn(0, (limit / 1000).toInt()) else null

        // A lépés animációját mindenki megvárja
        val early = waited < 1_300L || now() < animatedUntil + 900L
        when {
            early && bot != null -> Unit
            bot != null -> if (iDrive(game)) step { Bot.step(it, bot, Random.Default) }
            absent -> if (iDrive(game)) step { if (it.phase == Phase.ROLL) Rules.skip(it) else timeUp(it) }
            timed && left <= 0 && player.id == uid -> step(::timeUp)
        }
    }

    /** Lejárt idő: a játék dob, de nem vásárol és nem fejleszt. */
    private fun timeUp(game: Game): Game = when (game.phase) {
        Phase.ROLL -> Rules.roll(game, Random.Default)
        Phase.BUY, Phase.PROMOTE, Phase.LEAVE, Phase.TROPHY -> Rules.pass(game, Random.Default)
        Phase.UPGRADE -> Rules.endTurn(game)
        Phase.VAR -> Rules.passVar(game, Random.Default)
        Phase.REVEAL -> Rules.reveal(game)
        // A kör rangadója nem maradhat el, a játék választ helyette
        Phase.DERBY -> if (game.clash != null) Bot.step(game, BotLevel.MEDIUM, Random.Default) else Rules.done(game)
        Phase.TRANSFER, Phase.GRAND -> Rules.done(game)
        // Ha nem választ, a legolcsóbb klubja megy el
        Phase.SELL -> Rules.sell(game, game.clubsOf(game.turn).minBy { game.value(it) }.code)
        Phase.PICK -> Rules.walkTo(game, game.walkable().random(), Random.Default)
        Phase.TRADE_REPLY -> Rules.answer(game, accept = false)
        Phase.DERBY_REPLY -> Rules.reply(game, game.derbyClubs(game.actor).maxBy { game.power(it) }.code, Random.Default)
        Phase.LOBBY, Phase.OVER -> game
    }

    private fun now() = SystemClock.elapsedRealtime()

    private fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                guarded(block)
            } finally {
                busy = false
            }
        }
    }

    private suspend fun guarded(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = describe(e)
        }
    }

    private suspend fun quietly(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Az életjel hiánya nem állíthatja meg a játékot
        }
    }

    private fun describe(error: Exception): String = when {
        error is RoomException -> error.message.orEmpty()
        error is FirebaseNetworkException -> "Nincs internetkapcsolat."
        error is FirebaseAuthException ->
            "A belépés nincs bekapcsolva a Firebase-ben (Authentication → Anonymous)."
        error is FirebaseFirestoreException -> when (error.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "A Firebase nem engedi. Ellenőrizd a Firestore szabályait (Rules)."
            FirebaseFirestoreException.Code.UNAVAILABLE -> "Nincs internetkapcsolat."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "Még nincs létrehozva a Firestore adatbázis."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                "Mára elfogyott az ingyenes keret."
            else -> "Hiba: ${error.code}"
        }
        else -> "Hiba: ${error.message}"
    }
}
