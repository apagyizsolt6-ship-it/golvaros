package hu.csalad.golvaros.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Build
import hu.csalad.golvaros.game.Derby
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import hu.csalad.golvaros.game.Field
import hu.csalad.golvaros.game.STADIUM_NAME
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Match
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.classicStart
import hu.csalad.golvaros.game.isMilestone
import hu.csalad.golvaros.game.levelNames
import hu.csalad.golvaros.game.money
import hu.csalad.golvaros.game.perk
import hu.csalad.golvaros.game.seats

val chapterColors = listOf(
    Color(0xFF5FD07A), Color(0xFF5AA8FF), Color(0xFFFF7F5C), Color(0xFFC08CFF), Color(0xFFFFD666)
)

fun levelColor(level: Int): Color = chapterColors[level / 2]

/** Egy jelenet a stadionrajzolónak; a [start] óta eltelt idővel indul, így a hanggal és a felirattal együtt jár. */
class StadiumScene(private val body: String, val start: Long = SystemClock.elapsedRealtime()) {
    fun script(): String = "show({$body,at:${SystemClock.elapsedRealtime() - start}})"

    companion object {
        private fun rgb(color: Int): String = "[${color shr 16 and 255},${color shr 8 and 255},${color and 255}]"
        private fun kit(code: String): String = kits.getValue(code).let { (a, b) -> "a:${rgb(a)},b:${rgb(b)}" }

        /** A stadion neve a rajzolónak; idézőjel és kötőjeles trükk nem törheti el a lapot. */
        private fun quote(name: String?): String = org.json.JSONObject.quote(name.orEmpty())

        fun view(code: String, level: Int, name: String? = null) = StadiumScene("mode:'view',level:$level,nev:${quote(name)},${kit(code)}")

        fun build(code: String, level: Int, speed: Float) = StadiumScene("mode:'build',level:$level,speed:$speed,${kit(code)}")

        fun match(derby: Derby, level: Int, match: Match, home: Color, away: Color): StadiumScene {
            val scenes = match.scenes.indices.joinToString(",") { i ->
                val s = match.scenes[i]
                "[${s.min},'${s.beat.name}',${if (s.home) 1 else 0},${derby.classicStart(i)},${minOf(Match.millis(s.beat), derby.classicStart(i + 1) - derby.classicStart(i))}]"
            }
            return StadiumScene(
                "mode:'match',level:$level,${kit(derby.club)},pa:${rgb(home.toArgb())},pb:${rgb(away.toArgb())},scenes:[$scenes]"
            )
        }
    }
}

/**
 * A stadiont az assets/stadion.html rajzolja. Egyetlen, előre betöltött lap van, azt veszik át egymástól
 * a képernyők, így az építkezés és a meccs azonnal indul.
 */
@SuppressLint("StaticFieldLeak")
object StadiumPage {
    private var web: WebView? = null
    private var ready = false
    private var current: StadiumScene? = null

    /** Igaz, ha ezen a telefonon nem megy a rajz; ilyenkor az egyszerű pálya látszik helyette. */
    var broken by mutableStateOf(false)
        private set

    @SuppressLint("SetJavaScriptEnabled")
    fun view(context: Context): WebView? {
        if (broken) return null
        web?.let { return it }
        return try {
            WebView(context.applicationContext).apply {
                // Enélkül a lap nulla magasnak látja magát, és üres marad
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(0xFF0B0907.toInt())
                settings.javaScriptEnabled = true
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
                                current?.let { view.evaluateJavascript(it.script(), null) }
                            } else fail()
                        }
                    }

                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail?): Boolean {
                        fail()
                        return true
                    }
                }
                loadUrl("file:///android_asset/stadion.html")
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

    fun show(scene: StadiumScene) {
        current = scene
        if (ready) web?.evaluateJavascript(scene.script(), null)
    }

    /** Csak akkor állítja le, ha közben nem vette át más képernyő. */
    fun stop(scene: StadiumScene) {
        if (current !== scene) return
        current = null
        if (ready) web?.evaluateJavascript("stop()", null)
    }
}

@Composable
fun StadiumView(scene: StadiumScene, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val web = if (StadiumPage.broken) null else remember { StadiumPage.view(context) }
    if (web == null) {
        Box(modifier.background(Color(0xFF2B8A41)))
        return
    }
    AndroidView(
        factory = { web.apply { (parent as? ViewGroup)?.removeView(this) } },
        modifier = modifier
    )
    DisposableEffect(scene) {
        StadiumPage.show(scene)
        onDispose { StadiumPage.stop(scene) }
    }
}

/** A 10 szint pöttyei, kettesével más színnel. */
@Composable
fun LevelDots(level: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        levelNames.indices.forEach { i ->
            if (i > 0 && i % 2 == 0) Spacer(Modifier.width(3.dp))
            Box(
                Modifier.size(if (isMilestone(i)) 13.dp else 8.dp).clip(CircleShape)
                    .background(if (i <= level) levelColor(i) else Color(0x44FFFFFF))
            )
        }
    }
}

/** Az építkezés minden telefonon: a klub stadionja az új szintre nő. */
@Composable
fun BuildOverlay(old: Game, game: Game, build: Build) {
    val club = Board.clubs.getValue(build.code)
    val level = build.level
    val scene = remember(build.seq) { StadiumScene.build(build.code, level, if (game.settings.tempo == Tempo.FAST) 1.7f else 1f) }
    Overlay {
        GoldText(club.name, 26.sp)
        LevelDots(level)
        StadiumView(scene, Modifier.fillMaxWidth().aspectRatio(0.92f).clip(RoundedCornerShape(16.dp)))
        GoldText("${level + 1}. ${levelNames[level]}", 24.sp)
        game.stadiums[club.code]?.let { Text(it, color = Color.White, fontWeight = FontWeight.Bold) }
        Text(perk(level), color = Color(0xFF7EE08F), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Figure("Jegyár", "${money(old.ticketOf(club, level - 1))} → ${money(game.ticketOf(club, level))}", Modifier.weight(1f))
            val seats = seats(club.code, level)
            if (seats > 0) Figure("Ülőhely", "%,d".format(seats).replace(',', ' '), Modifier.weight(1f))
        }
        Text("${game.players[build.player].name} építkezik", color = Color.White, fontSize = 14.sp)
    }
}

/** A Focikomplexum jutalma: a klub gazdája nevet ad a stadionjának. */
@Composable
fun NameDialog(club: Field, now: String?, onClose: () -> Unit, onName: (String) -> Unit) {
    var name by remember { mutableStateOf(now.orEmpty()) }
    AlertDialog(
        onDismissRequest = onClose, modifier = Modifier.imePadding(),
        title = { Text("Mi legyen a stadionod neve?", fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${club.name}: ez a név látszik majd a stadionon és a rangadókon, mindenkinél.", fontSize = 14.sp)
                OutlinedTextField(name, { name = it.take(STADIUM_NAME) }, Modifier.fillMaxWidth(), label = { Text("A stadion neve") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onName(name); onClose() }, enabled = name.isNotBlank()) { Text("Kész") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Most nem") } }
    )
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier) {
    Surface(modifier, color = Color(0x22FFFFFF), contentColor = Color.White, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 12.sp)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFFFFE594), maxLines = 1)
        }
    }
}

/** A meccs a hazai csapat stadionjában, abban az állapotban, ahol éppen tart. */
@Composable
fun MatchStadium(game: Game, derby: Derby, match: Match, home: Color, away: Color, modifier: Modifier) {
    val scene = remember(match.seq) { StadiumScene.match(derby, game.level(derby.club), match, home, away) }
    StadiumView(scene, modifier)
}

/** A klubok két színe a lelátóhoz. */
val kits: Map<String, Pair<Int, Int>> = mapOf(
    "HON" to (0xC4122E to 0x1A1A1A), "KVA" to (0xD22630 to 0xF4F4F0), "VAS" to (0xC8102E to 0x1F4FA3),
    "NYI" to (0xD3202B to 0x1D4E9E), "MTK" to (0x1F5FBF to 0xF4F4F0), "ZTE" to (0x1E50A0 to 0xF4F4F0),
    "PAK" to (0x1E8A3C to 0xF4F4F0), "PUS" to (0x1B3F8B to 0xF2C230), "DEB" to (0xC41E3A to 0xF4F4F0),
    "ETO" to (0x1E8A3C to 0xF4F4F0), "UTE" to (0x6A2C8F to 0xF4F4F0), "FTC" to (0x22A04E to 0xF8F8F0),
    "AJA" to (0xD2122E to 0xF4F4F0), "CEL" to (0x1D9A48 to 0xF4F4F0), "FEN" to (0x1B2F6E to 0xF7D417),
    "FEY" to (0xE4002B to 0xF4F4F0), "GAL" to (0xA90432 to 0xFDB912), "BEN" to (0xE20613 to 0xF4F4F0),
    "MAR" to (0x2FAEE0 to 0xF4F4F0), "POR" to (0x1D4FA1 to 0xF4F4F0), "PSV" to (0xE2001A to 0xF4F4F0),
    "SCP" to (0x0B8457 to 0xF4F4F0), "ROM" to (0x8E1F2F to 0xF0BC42), "NAP" to (0x1BA0DC to 0xF4F4F0),
    "MIL" to (0xD3122B to 0x1A1A1A), "JUV" to (0x222222 to 0xF4F4F0), "CHE" to (0x1546A0 to 0xF4F4F0),
    "BVB" to (0xFDE100 to 0x1A1A1A), "ATM" to (0xCB3524 to 0xF4F4F0), "INT" to (0x1160B0 to 0x1A1A1A),
    "ARS" to (0xE01020 to 0xF4F4F0), "MUN" to (0xDA1F26 to 0x1A1A1A), "RMA" to (0xF4F4F0 to 0xD8B24A),
    "BAR" to (0x1C4A9E to 0xA5123F), "FCB" to (0xDC052D to 0xF4F4F0), "PSG" to (0x14406F to 0xDA291C),
    "MCI" to (0x6CABDD to 0xF4F4F0), "LIV" to (0xC8102E to 0xF4F4F0),
    "DIÓ" to (0xD21F2C to 0xF4F4F0), "VID" to (0x1D3F94 to 0xD8202A), "BRU" to (0x1569B8 to 0x1A1A1A),
    "OLY" to (0xD81E2C to 0xF4F4F0), "LYO" to (0xF4F4F0 to 0x1C3F94), "RBL" to (0xF4F4F0 to 0xDD0741),
    "SGE" to (0x1A1A1A to 0xE1000F), "ATH" to (0xDA1F2A to 0xF4F4F0), "TOT" to (0xF4F4F0 to 0x14224A),
    "AVL" to (0x7A1535 to 0x94C5EC), "NEW" to (0x1A1A1A to 0xF4F4F0), "B04" to (0xE32221 to 0x1A1A1A)
)
