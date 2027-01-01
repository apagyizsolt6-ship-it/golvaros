package hu.csalad.golvaros.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.derbyLook
import hu.csalad.golvaros.game.FINAL_REWARD
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Show
import hu.csalad.golvaros.game.Kick
import hu.csalad.golvaros.game.Duel
import hu.csalad.golvaros.game.Match
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.abs

fun Derby.title(): String = when {
    prize == FINAL_REWARD -> "Nagydöntő"
    eternal -> "Örökrangadó"
    round -> "A kör rangadója"
    else -> "Rangadó"
}

/** Mennyire üt el két szín; 150 alatt a pályán összetéveszthető. */
private fun gap(a: Int, b: Int): Int =
    abs((a shr 16 and 255) - (b shr 16 and 255)) + abs((a shr 8 and 255) - (b shr 8 and 255)) + abs((a and 255) - (b and 255))

/** A két csapat meze: a hazai a klub színében játszik, a vendég másik mezt vesz fel, ha hasonló lenne. */
fun strips(home: String, away: String): Pair<Pair<Int, Int>, Pair<Int, Int>> {
    val a = kits.getValue(home)
    val (main, other) = kits.getValue(away)
    val shirts = listOf(main to other, other to main, 0xF4F4F0 to main, 0xFFD43B to 0x1A1A1A, 0x1A1A1A to 0xF4F4F0)
    return a to (shirts.firstOrNull { gap(it.first, a.first) >= 200 } ?: shirts.maxBy { gap(it.first, a.first) })
}

private fun hex(color: Int): String = "#%06x".format(color and 0xFFFFFF)

/** A 3D-s rangadó minden adata a rajzolónak; a [before] a meccs előtti állás. */
fun derbyJob(before: Game, derby: Derby, prize: String, sound: Boolean): JsonObject? {
    val match = derby.match ?: return null
    val show = Show.of(derby) ?: return null
    val rival = derby.rivalClub ?: return null
    val (homeKit, awayKit) = strips(derby.club, rival)
    return buildJsonObject {
        put("level", derbyLook(before.level(derby.club)))
        put("stad", before.stadiums[derby.club].orEmpty())
        put("weather", show.weather.code)
        put("big", show.big)
        put("cup", show.cup)
        put("eternal", derby.eternal)
        put("title", derby.title())
        put("sound", sound)
        put("intro", show.intro)
        put("finale", show.finale)
        put("total", show.millis)
        putJsonArray("score") { add(match.score(true)); add(match.score(false)) }
        put("last", match.film.lastOrNull()?.min ?: 90)
        put("open", show.open)
        put("openText", if (match.spot != null) "Tizenegyes a végén!" else "Döntetlen! Tizenegyespárbaj!")
        put("spot", match.spot ?: true)
        put("prize", prize)
        putJsonArray("shots") {
            show.shots.forEach { shot ->
                val scene = match.film[shot.scene]
                addJsonObject {
                    put("min", scene.min)
                    put("kind", shot.play.code)
                    put("beat", scene.beat.name)
                    put("home", scene.home)
                    put("star", scene.star)
                    put("joy", shot.joy)
                    put("start", shot.start)
                    put("hit", shot.hit)
                    put("len", shot.length)
                    put("rep", shot.replays)
                    putJsonArray("sc") { add(match.score(true, shot.scene)); add(match.score(false, shot.scene)) }
                    putJsonArray("sc2") { add(match.score(true, shot.scene + 1)); add(match.score(false, shot.scene + 1)) }
                }
            }
        }
        fun side(key: String, code: String, player: Int, star: String?, kit: Pair<Int, Int>) = putJsonObject(key) {
            val club = Board.clubs.getValue(code)
            put("n", club.name)
            put("c", code)
            put("p", before.players[player].name)
            put("w", before.derbyPower(club, player, key == "b"))
            put("s", star.orEmpty())
            put("pc", hex(before.players[player].look.bright.toArgb()))
            putJsonArray("k") { add(hex(kit.first)); add(hex(kit.second)) }
        }
        side("a", derby.club, derby.by, derby.starName, homeKit)
        side("b", rival, derby.rival, derby.rivalStarName, awayKit)
    }
}

/** A 3D-s meccs előre betöltött lapja (assets/rangado.html). */
@SuppressLint("StaticFieldLeak")
object DerbyPage {
    private var web: WebView? = null
    private var ready = false
    private var current: Pair<String, Long>? = null

    /** Hány képpont jut egy egységre; lassabb telefonon kevesebb. */
    private var sharpness = 1.5f
    private fun prefs(context: Context) = context.getSharedPreferences("golvaros", Context.MODE_PRIVATE)

    /** Igaz, ha ezen a telefonon nem megy a 3D-s rajz; ilyenkor a régi rangadó látszik. */
    var broken by mutableStateOf(false)
        private set

    @SuppressLint("SetJavaScriptEnabled")
    fun view(context: Context): WebView? {
        if (broken) return null
        web?.let { return it }
        sharpness = prefs(context).getFloat("elesseg", 1.5f)
        return try {
            WebView(context.applicationContext).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(0xFF05070C.toInt())
                settings.javaScriptEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                isClickable = false
                isFocusable = false
                setOnTouchListener { _, _ -> true }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        view.evaluateJavascript("typeof show") { type ->
                            if (type == "\"function\"") {
                                ready = true
                                current?.let(::send)
                            } else fail()
                        }
                    }

                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail?): Boolean {
                        fail()
                        return true
                    }
                }
                loadUrl("file:///android_asset/rangado.html#$sharpness")
            }.also { web = it }
        } catch (_: Exception) {
            fail()
            null
        }
    }

    private fun fail() {
        broken = true
        ready = false
        web = null
    }

    /** Kapcsoláskor újra megpróbálja. */
    fun retry() {
        broken = false
    }

    /** Ha a lap hibára fut a meccsen, a következő már a régi módon megy. */
    private fun send(job: Pair<String, Long>) {
        val at = SystemClock.elapsedRealtime() - job.second
        web?.evaluateJavascript("(function(){try{var j=${job.first};j.at=$at;show(j);return 'ok'}catch(e){return 'baj'}})()") { if (it != "\"ok\"") fail() }
        command()
    }

    /** A tizenegyesek utolsó parancsa; ha a lap később töltődik be, akkor kapja meg. */
    private var order: Pair<String, Long>? = null

    /** A [name] a lap függvénye: duel, rug vagy gyoz; a [start] óta eltelt idővel indul. */
    fun run(name: String, data: JsonObject, start: Long) {
        order = "$name(Object.assign($data,{at:%AT%}))" to start
        if (ready && current != null) command()
    }

    private fun command() {
        val (code, start) = order ?: return
        val call = code.replace("%AT%", (SystemClock.elapsedRealtime() - start).coerceAtLeast(0).toString())
        web?.evaluateJavascript("(function(){try{$call;return 'ok'}catch(e){return 'baj'}})()") { if (it != "\"ok\"") fail() }
    }

    /** A kapu négy sarka a képernyőn, a kép arányában; null, amíg a lap nem rajzolta ki. */
    fun goal(use: (List<Float>?) -> Unit) {
        val page = web
        if (page == null || !ready) return use(null)
        page.evaluateJavascript("(function(){var k=kapu();return k?k.join(','):''})()") { text ->
            use(text.trim('"').split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 8 })
        }
    }

    fun show(job: Pair<String, Long>) {
        current = job
        order = null
        if (ready) send(job)
    }

    /**
     * A meccs után friss lap töltődik a következőhöz. Ha akadozott a kép, az már kisebb felbontású lesz;
     * ha a legkisebb is akadozik, vagy elveszett a kép, a régi rangadó jön.
     */
    fun stop(job: Pair<String, Long>, context: Context) {
        if (current !== job) return
        current = null
        order = null
        val old = web ?: return
        if (!ready) return
        old.evaluateJavascript("(function(){var r=speed();stop();return r})()") { text ->
            val fps = text.toFloatOrNull() ?: 60f
            if (web !== old || current != null) return@evaluateJavascript
            web = null
            ready = false
            (old.parent as? ViewGroup)?.removeView(old)
            old.destroy()
            when {
                fps < 0 || (fps < 9 && sharpness <= LOWEST) -> broken = true
                fps < 26 && sharpness > LOWEST -> {
                    sharpness = if (sharpness > 1f) 1f else LOWEST
                    prefs(context).edit().putFloat("elesseg", sharpness).apply()
                }
            }
            view(context)
        }
    }
}

private const val LOWEST = 0.7f

/** A 3D-s rangadó a teljes képernyőn. A [start] az óra, amihez a hang és a felirat is igazodik. */
@Composable
fun DerbyOverlay(before: Game, derby: Derby, prize: String, sound: Boolean, start: Long) {
    val context = LocalContext.current
    val web = remember { DerbyPage.view(context) } ?: return
    val job = remember(derby.match?.seq) { derbyJob(before, derby, prize, sound)?.let { it.toString() to start } } ?: return
    Box(Modifier.fillMaxSize().background(Color(0xFF05070C)).pointerInput(Unit) { detectTapGestures { } }) {
        AndroidView(factory = { web.apply { (parent as? ViewGroup)?.removeView(this) } }, modifier = Modifier.fillMaxSize().safeDrawingPadding())
    }
    DisposableEffect(job) {
        DerbyPage.show(job)
        onDispose { DerbyPage.stop(job, context) }
    }
}

/** Az állás a meccsen és a párbajban, például „1 : 1 (4 : 3)”. */
fun scoreText(match: Match, duel: Duel?): String = "${match.score(true)} : ${match.score(false)}" +
    (duel?.takeIf { !it.spot }?.let { " (${it.goals(true)} : ${it.goals(false)})" }.orEmpty())

/** A tizenegyes képei a 3D-s lapnak: várakozás, a rúgás, és a párbaj végén az ünneplés. */
fun waitJob(duel: Duel, match: Match): JsonObject = buildJsonObject {
    put("home", duel.home)
    putJsonArray("sc") { add(match.score(true)); add(match.score(false)) }
}

fun kickJob(kick: Kick, match: Match): JsonObject = buildJsonObject {
    put("home", kick.home)
    put("z", kick.ball.z)
    put("h", kick.ball.h)
    put("p", kick.ball.p)
    put("kz", kick.keeper.z)
    put("kh", kick.keeper.h)
    put("beat", kick.beat.name)
    put("joy", kick.seq * 3 % Show.JOYS)
    putJsonArray("sc") { add(match.score(true)); add(match.score(false)) }
}

fun winJob(duel: Duel, match: Match, prize: String): JsonObject = buildJsonObject {
    putJsonArray("pens") {
        add(if (duel.spot) match.score(true) else duel.goals(true))
        add(if (duel.spot) match.score(false) else duel.goals(false))
    }
    put("text", scoreText(match, duel))
    put("prize", prize)
}
