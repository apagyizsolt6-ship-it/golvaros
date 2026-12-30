package hu.csalad.golvaros.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.Timeline
import hu.csalad.golvaros.build
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Crazy
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.levelNames
import hu.csalad.golvaros.game.million
import hu.csalad.golvaros.game.millis
import hu.csalad.golvaros.game.money
import hu.csalad.golvaros.wheel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Egy látványelem a tábla fölött; nem állítja meg a játékot. */
sealed class Effect(val start: Long, val length: Long) {
    /** Érmék repülnek; a helyek táblaegységben, a mezőnél a mező számával. */
    class Coins(val from: Spot, val to: Spot, start: Long, length: Long, val count: Int = 9) : Effect(start, length)
    class Flip(val cell: Int, start: Long, length: Long) : Effect(start, length)
    class Burst(val at: Spot, val radius: Float, start: Long, length: Long, val count: Int = 60) : Effect(start, length)
    class Pop(val at: Spot, val text: String, val size: Float, val color: Color, start: Long, length: Long) : Effect(start, length)
    class Wave(start: Long, length: Long) : Effect(start, length)
    class Storm(val badge: String?, val cells: List<Int>, start: Long, length: Long) : Effect(start, length)
    class Heartbeat(start: Long, length: Long) : Effect(start, length)
    class Works(val cell: Int, val label: String, start: Long, length: Long) : Effect(start, length)

    fun progress(now: Long): Float = (now - start).toFloat() / length
}

/** Egy pont a táblán: egy mező, egy játékos névtáblája vagy a pálya közepe. */
sealed interface Spot {
    data class Field(val cell: Int) : Spot
    data class Chip(val player: Int, val players: Int) : Spot
    data object Middle : Spot

    fun on(plan: BoardPlan): Offset = when (this) {
        is Field -> plan[cell].at
        is Chip -> Offset(Board.WIDTH * (player + 0.5f) / players, -24f)
        Middle -> Offset(210f, 305f)
    }
}

/** A tábla mozgása: a kamera, a világító út, a reflektorok és a futó látványelemek. */
class BoardStage {
    val zoom = Animatable(0f)
    var power by mutableFloatStateOf(2.2f)
    var focus: () -> Offset = { Offset(210f, 305f) }
    var trail by mutableStateOf<List<Int>>(emptyList())
    var night by mutableStateOf<Derby?>(null)
    val sweep = Animatable(0f)
    val effects = mutableStateListOf<Effect>()
    var clock by mutableLongStateOf(0L)

    fun clear() {
        trail = emptyList()
        night = null
    }

    /** Kis építkezés a táblán: ráközelít a mezőre, és menet közben [change] után már az új stadion látszik. */
    suspend fun works(cell: Int, level: Int, at: Offset, tempo: Tempo, change: () -> Unit) = coroutineScope {
        val total = tempo.build(level)
        if (total == 0L) return@coroutineScope change()
        focus = { at }
        power = 2.9f
        val side = total / 4
        effects += Effect.Works(cell, "${level + 1}. ${levelNames[level]}", SystemClock.elapsedRealtime() + side, total - side)
        launch { delay(side + side / 2); change() }
        zoom.animateTo(1f, tween(side.toInt()))
        delay(2 * side)
        zoom.animateTo(0f, tween(side.toInt()))
    }

    suspend fun spotlight(derby: Derby, millis: Long) {
        if (millis == 0L) return
        night = derby
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween((millis * 0.7).toInt()))
        delay(millis * 3 / 10)
        night = null
    }

    /** Összeveti a két állást, és elindítja, ami látványos történt. */
    fun play(old: Game, new: Game, now: Long) {
        val time = Timeline(old, new)
        val tempo = time.tempo
        if (tempo == Tempo.OFF || !old.playing) return
        fun t(full: Long) = if (tempo == Tempo.FAST) full * 3 / 5 else full
        val landed = now + time.landed
        val n = new.players.size
        val move = time.move
        val cell = move?.path?.lastOrNull()
        val home = time.derby?.let { Board.cellOf(it.club) }

        // Vásárlás: a mező átfordul az új gazda színében
        val bought = new.owners.keys - old.owners.keys
        bought.forEach { code ->
            val at = Board.cellOf(code)
            val owner = new.owners.getValue(code)
            effects += Effect.Coins(Spot.Chip(owner, n), Spot.Field(at), landed, t(700), 6)
            effects += Effect.Flip(at, landed, t(900))
            effects += Effect.Burst(Spot.Field(at), 75f, landed + t(600), t(1_500))
            effects += Effect.Pop(Spot.Field(at), "${owns(new.players[owner].name)}!", 17f, Color(0xFFFFE36E), landed + t(500), t(1_700))
        }

        // Pénz: érmék repülnek attól, aki fizet, ahhoz, aki kapja
        val change = new.players.indices.map { new.players[it].money - old.players[it].money }
        val at = when {
            time.derby != null -> now + time.matchStart + time.derby.millis
            time.wheel != null -> now + time.wheelStart + tempo.wheel
            else -> landed
        }
        val payer = change.indices.firstOrNull { change[it] < 0 }
        val getter = change.indices.firstOrNull { change[it] > 0 }
        val place: Spot = when {
            home != null -> Spot.Field(home)
            time.wheel != null || cell == null -> Spot.Middle
            else -> Spot.Field(cell)
        }
        if (bought.isEmpty() && payer != null && getter != null && time.derby == null) {
            effects += Effect.Coins(Spot.Chip(payer, n), place, at, t(900))
            effects += Effect.Coins(place, Spot.Chip(getter, n), at + t(1_000), t(900))
            effects += Effect.Pop(place, money(change[payer]), 20f, Color(0xFFFF8A6B), at, t(1_700))
        } else if (bought.isEmpty()) change.forEachIndexed { i, diff ->
            // Az eladásból és a cseréből nem lesz érmeeső, csak abból, amit a mező, a kerék vagy a meccs adott
            if (diff >= million(5) && (move != null || time.wheel != null || time.derby != null)) {
                effects += Effect.Coins(place, Spot.Chip(i, n), at, t(1_000), if (diff >= million(50)) 14 else 9)
                effects += Effect.Pop(place, "+${money(diff)}", 20f, Color(0xFF7CE08A), at, t(1_700))
            }
        }
        if (time.derby != null) {
            effects += Effect.Wave(at, t(1_900))
            val match = time.derby.match!!
            val winner = if (match.homeWon) time.derby.club else time.derby.rivalClub
            if (winner != null) effects += Effect.Burst(Spot.Field(Board.cellOf(winner)), 90f, at, t(1_600))
        }
        for ((code, star) in new.stars) if (old.stars[code] != star) effects += Effect.Burst(Spot.Field(Board.cellOf(code)), 80f, now, t(1_600))
        time.build?.let { if (hu.csalad.golvaros.game.isMilestone(it.level)) effects += Effect.Wave(now + time.buildStart + tempo.build(it.level), t(1_900)) }

        if (new.round != old.round && new.playing) new.crazy?.let { crazy ->
            val cells = when (crazy) {
                Crazy.TELT_HAZ -> new.owners.keys.map(Board::cellOf)
                Crazy.AKCIO -> Board.clubs.keys.filter { it !in new.owners }.map(Board::cellOf)
                else -> emptyList()
            }
            effects += Effect.Storm(if (crazy == Crazy.TELT_HAZ) "2×" else "½", cells, now + time.end, 3_600)
        }
        if (new.players.count { it.near } > old.players.count { it.near }) effects += Effect.Heartbeat(now + time.end, 3_400)
    }

    /** Egy képkocka: lépteti az órát, és kidobja, ami lejárt. */
    fun tick(now: Long) {
        clock = now
        effects.removeAll { now > it.start + it.length }
    }

    /** Az Őrült kör remegése, táblaegységben. */
    fun shake(): Offset {
        val k = effects.firstNotNullOfOrNull { e -> (e as? Effect.Storm)?.let { (clock - it.start) / 1_000f }?.takeIf { it in 0f..1f } } ?: return Offset.Zero
        return Offset(sin(clock / 17f), cos(clock / 13f)) * 5f * (1 - k)
    }

    /** A szívdobbanás nagyítása. */
    fun pulse(): Float {
        val k = effects.firstNotNullOfOrNull { e -> (e as? Effect.Heartbeat)?.progress(clock)?.takeIf { it in 0f..1f } } ?: return 1f
        return 1f + 0.018f * beat(k)
    }
}

/** Kié: Zsolté, Rékáé. */
fun owns(name: String): String = when (name.lastOrNull()) {
    'a' -> name.dropLast(1) + "áé"
    'e' -> name.dropLast(1) + "éé"
    else -> name + "é"
}

private fun beat(k: Float): Float = sin((k * 8 % 1f) * PI.toFloat()).let { if ((k * 8).toInt() % 2 == 0) it else it * 0.4f }

/** Szöveg a tábla fölött táblaegységben; éles marad, mert a valódi méretében készül. */
class Pen(private val measurer: TextMeasurer, private val u: Float, private val density: Float) {
    fun write(scope: DrawScope, text: String, at: Offset, size: Float, color: Color, outline: Boolean = false, zoom: Float = 1f, alpha: Float = 1f) = with(scope) {
        val style = TextStyle(color, (size * u / density).sp, FontWeight.Bold, fontFamily = Poppins)
        val layout = measurer.measure(text, style, softWrap = false)
        withTransform({
            translate(at.x, at.y)
            scale(zoom / u, zoom / u, Offset.Zero)
        }) {
            val corner = Offset(-layout.size.width / 2f, -layout.size.height / 2f)
            if (outline) drawText(layout, Color(0xFF17130D), corner, alpha, drawStyle = Stroke(size * u * 0.22f, join = StrokeJoin.Round))
            drawText(layout, color, corner, alpha)
        }
    }
}

private val party = listOf(Color(0xFFFF6A3D), Color(0xFFFFD43B), Color(0xFF2FC6BE), Color(0xFFE05FA6), Color.White, Color(0xFF7CE08A))
private fun smooth(k: Float): Float = k.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

fun DrawScope.effect(e: Effect, k: Float, picture: BoardPicture, pen: Pen) {
    val plan = picture.plan
    when (e) {
        is Effect.Coins -> {
            val a = e.from.on(plan)
            val b = e.to.on(plan)
            repeat(e.count) { i ->
                val late = 0.4f * i / e.count
                val q = smooth((k - late) / 0.6f)
                if (q <= 0f || q >= 1f) return@repeat
                val random = Random(i + e.start.toInt())
                val c = Offset((a.x + b.x) / 2 + random.nextInt(-60, 60), min(a.y, b.y) - 20 + random.nextInt(40))
                val p = a * ((1 - q) * (1 - q)) + c * (2 * (1 - q) * q) + b * (q * q)
                drawCircle(Color(0xFFFFD43B), 6f, p)
                drawCircle(Color(0xFF8A5A10), 6f, p, style = Stroke(1.5f))
                drawCircle(Color(0xFF8A5A10), 3.3f, p, style = Stroke(1f))
            }
        }
        is Effect.Flip -> {
            val tile = plan[e.cell]
            // Az átforduló mező mögött egy pillanatra sötét a tábla
            drawPath(tile.shape, Color(0xFF17130D))
            if (k < 0.45f) tile(tile, picture.free, 1 - smooth(k / 0.45f), 1f)
            else {
                val q = smooth((k - 0.45f) / 0.55f)
                val big = 1 + 0.22f * sin(q * PI.toFloat())
                tile(tile, picture.full, q * big, big)
            }
        }
        is Effect.Burst -> {
            val at = e.at.on(plan)
            val out = 1 - (1 - k).pow(3)
            repeat(e.count) { i ->
                val random = Random(i * 31 + 7)
                val angle = random.nextFloat() * 2 * PI.toFloat()
                val far = e.radius * (0.25f + 0.75f * random.nextFloat()) * out
                val p = at + Offset(cos(angle) * far, sin(angle) * far + 70 * k * k)
                rotate((random.nextFloat() - 0.5f) * 800 * k, p) {
                    drawRect(party[i % party.size], p - Offset(3f, 1.6f), Size(6f, 3.2f), alpha = ((1 - k) / 0.4f).coerceIn(0f, 1f))
                }
            }
        }
        is Effect.Pop -> {
            val at = e.at.on(plan)
            val zoom = if (k < 0.15f) k / 0.15f * 1.15f else if (k < 0.22f) 1.15f - (k - 0.15f) / 0.07f * 0.15f else 1f
            // A szélső mezőknél is a táblán belül marad
            val x = at.x.coerceIn(e.text.length * e.size * 0.32f, Board.WIDTH - e.text.length * e.size * 0.32f)
            pen.write(this, e.text, Offset(x, at.y - 30 - 18 * k), e.size, e.color, true, zoom, ((1 - k) * 4).coerceIn(0f, 1f))
        }
        is Effect.Wave -> Board.outer.indices.forEach { i ->
            val d = abs(k * (Board.outer.size + 8) - 4 - i)
            if (d < 3) tile(plan[i], picture.full, 1 + 0.3f * (1 - d / 3))
        }
        is Effect.Storm -> {
            // Két villanás, gyengén, hogy ne legyen kellemetlen
            val s = k * e.length / 1_000f
            val flash = listOf(0.05f, 0.6f).maxOf { from -> ((0.35f - (s - from)) / 0.35f).takeIf { s >= from && it > 0 } ?: 0f }
            if (flash > 0) {
                drawRect(Color.White, Offset(-60f, -80f), Size(540f, 780f), alpha = 0.3f * flash)
                val bolt = Path().apply {
                    moveTo(235f, -10f); lineTo(150f, 250f); lineTo(205f, 250f); lineTo(170f, 560f); lineTo(290f, 210f); lineTo(225f, 210f); lineTo(275f, -10f); close()
                }
                drawPath(bolt, Color(0xFFFFE36E), flash)
                drawPath(bolt, Color.White, flash, Stroke(3f))
            }
            if (e.badge != null) e.cells.forEachIndexed { i, cell ->
                val q = ((s - 0.9f - i * 0.03f) / 0.2f).coerceIn(0f, 1f) * ((1 - k) * 6).coerceIn(0f, 1f)
                if (q > 0) {
                    val at = plan[cell].at + Offset(14f, -14f)
                    drawCircle(Color(0xFFC8322B), 10f * q, at)
                    drawCircle(Color.White, 10f * q, at, style = Stroke(1.5f))
                    pen.write(this, e.badge, at, 10.5f, Color.White, zoom = q)
                }
            }
        }
        is Effect.Heartbeat -> drawRoundRect(
            Color(0xFFFF3B2E), Offset(4f, 4f), Size(412f, 602f), CornerRadius(120f), Stroke(14f), beat(k) * 0.9f
        )
        is Effect.Works -> {
            val tile = plan[e.cell]
            val q = (k / 0.66f).coerceAtMost(1f)
            tile(tile, picture.full, 1 + 0.16f * sin(q * PI.toFloat()))
            repeat(10) { i ->
                val random = Random(i)
                val p = ((q * 1.6f - random.nextFloat() * 0.6f)).coerceIn(0f, 1f)
                if (p > 0 && p < 1) drawCircle(
                    Color(0xFFD9CDB0), 4f * (1 + p), tile.at + Offset((random.nextFloat() - 0.5f) * 40 * (1 + p), 17 - p * 10), 0.6f * (1 - p)
                )
            }
            val wide = 14f + e.label.length * 5.2f
            val at = Offset(tile.at.x.coerceIn(wide / 2 + 2, Board.WIDTH - wide / 2 - 2), if (tile.at.y < 60) tile.at.y + 38 else tile.at.y - 38)
            val alpha = (min(q * 6, (1 - k) * 5)).coerceIn(0f, 1f)
            drawRoundRect(Color(0xFF17130D), at - Offset(wide / 2, 9.5f), Size(wide, 19f), CornerRadius(9.5f), alpha = alpha)
            drawRoundRect(Color(0xFFF0CC6A), at - Offset(wide / 2, 9.5f), Size(wide, 19f), CornerRadius(9.5f), Stroke(1f), alpha)
            pen.write(this, e.label, at, 8.6f, Color(0xFFF0CC6A), alpha = alpha)
        }
    }
}
