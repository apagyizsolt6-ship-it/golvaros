package hu.csalad.golvaros.ui

import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI
import androidx.compose.ui.graphics.Path
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.DICE_MILLIS
import hu.csalad.golvaros.STEP_MILLIS
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Game
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

private val allCells: List<Int> =
    Board.outer.indices.map { Board.cell(Board.OUTER, it) } + Board.inner.indices.map { Board.cell(Board.INNER, it) } +
        Board.gold.indices.map { Board.cell(Board.GOLD, it) }

private fun center(cell: Int): Offset = Board.xy(cell).let { Offset(it.first, it.second) }

// Ha többen állnak egy mezőn, kissé széthúzódnak
private val spread = listOf(Offset(-9f, 3f), Offset(9f, 3f), Offset(-9f, -7f), Offset(9f, -7f))

@Composable
fun BoardView(game: Game, me: Int = -1, modifier: Modifier = Modifier, onField: (Int) -> Unit) {
    val tap by rememberUpdatedState(onField)
    val measurer = rememberTextMeasurer(64)
    BoxWithConstraints(modifier.aspectRatio(Board.WIDTH / Board.HEIGHT)) {
        // Egy táblaegység mérete
        val unit: Dp = maxWidth / Board.WIDTH
        Image(painterResource(LocalLook.current.board), "Játéktábla", Modifier.fillMaxSize())
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures { point ->
                    val at = point * (Board.WIDTH / size.width)
                    allCells.minByOrNull { (center(it) - at).getDistanceSquared() }
                        ?.takeIf { (center(it) - at).getDistance() < 24f }
                        ?.let { tap(it) }
                }
            }
        ) {
            val u = size.width / Board.WIDTH
            allCells.forEach { cell ->
                val code = Board.field(cell).code
                val owner = game.owners[code] ?: game.trophies[code] ?: return@forEach
                val ring = Board.radius(cell)
                val c = center(cell) * u
                drawCircle(if (game.players[owner].look.dark) Color(0xFFF0E9D6) else Color.Black, (ring + 1.5f) * u, c, style = Stroke(2f * u))
                translate(c.x - 23.5f * u, c.y - 23.5f * u) {
                    drawCircle(
                        game.players[owner].look.brush(47f * u), (ring - 0.5f) * u, Offset(23.5f * u, 23.5f * u),
                        style = Stroke(4f * u)
                    )
                }
                if (code in game.stars) {
                    // Sztár a klubnál: arany csillag a mező alján
                    val at = c + Offset(0f, 21f) * u
                    val star = starPath(at, 9f * u, 4f * u)
                    drawPath(star, Color(0xFFFFE594))
                    drawPath(star, Color.Black, style = Stroke(1.2f * u))
                }
                val level = game.level(code)
                if (level > 0) {
                    // A szint száma a fejezet színében, a mező tetején
                    val text = measurer.measure(
                        "${level + 1}", TextStyle(Color(0xFF14110B), (11f * u).toSp(), FontWeight.Bold, fontFamily = Poppins)
                    )
                    val w = (if (level >= 9) 20f else 15f) * u
                    val at = c + Offset(0f, -21f) * u - Offset(w / 2, 7.5f * u)
                    drawRoundRect(Color.Black, at - Offset(1.4f, 1.4f) * u, Size(w + 2.8f * u, 17.8f * u), CornerRadius(8f * u))
                    drawRoundRect(levelColor(level), at, Size(w, 15f * u), CornerRadius(7f * u))
                    drawText(text, topLeft = at + Offset((w - text.size.width) / 2, (15f * u - text.size.height) / 2))
                }
            }
            allCells.forEach { cell ->
                val code = Board.field(cell).code
                val club = Board.clubs[code]
                if (club != null && me in game.players.indices && game.owners[code] != me && game.wanted(me, club)) {
                    // Csak a saját telefonon: ez a klub kell a küldetéshez
                    val at = center(cell) * u + Offset(-14.5f, 14.5f) * u
                    drawCircle(Color.Black, 8.6f * u, at)
                    drawCircle(Color(0xFF1FA84A), 7.4f * u, at)
                    drawPath(starPath(at, 6f * u, 2.6f * u), Color.White)
                }
            }
        }

        Text(
            "${game.round}. kör" + if (game.settings.quest) "" else "\n/ ${game.settings.rounds}",
            Modifier.align(Alignment.TopCenter).offset(y = unit * 214f),
            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp,
            textAlign = TextAlign.Center
        )
        if (game.dice.isNotEmpty()) {
            Dice(game.dice, game.rollSeq, unit * 27f, Modifier.align(Alignment.TopCenter).offset(y = unit * 291f))
        }

        game.players.forEachIndexed { index, player ->
            val cell = Board.cell(player.ring, player.pos)
            val together = game.players.indices.filter {
                game.players[it].ring == player.ring && game.players[it].pos == player.pos
            }
            val shift = if (together.size > 1) spread[together.indexOf(index)] else Offset.Zero
            Pawn(game, index, cell, shift, unit)
        }
    }
}

private fun starPath(at: Offset, long: Float, short: Float) = Path().apply {
    repeat(10) { i ->
        val r = if (i % 2 == 0) long else short
        val angle = i * PI.toFloat() / 5
        val point = at + Offset(sin(angle) * r, -cos(angle) * r)
        if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
    close()
}

@Composable
private fun Pawn(game: Game, index: Int, cell: Int, shift: Offset, unit: Dp) {
    val move = game.move?.takeIf { it.player == index }
    val seq = move?.seq ?: 0
    val position = remember { Animatable(center(cell) + shift, Offset.VectorConverter) }
    // Belépéskor a korábbi lépést már nem játssza le
    var played by remember { mutableIntStateOf(seq) }
    LaunchedEffect(seq, cell, shift) {
        if (move != null && seq != played) {
            if (move.rolled) delay(DICE_MILLIS)
            move.path.forEach { position.animateTo(center(it), tween(STEP_MILLIS.toInt())) }
            played = seq
        }
        position.animateTo(center(cell) + shift, tween(450))
    }
    val width = unit * 32f
    PawnImage(
        game.players[index],
        Modifier
            .offset {
                val u = unit.toPx()
                // A bábu talpa kerül a mező közepére
                IntOffset(
                    ((position.value.x - 16f) * u).roundToInt(),
                    ((position.value.y - 33f) * u).roundToInt()
                )
            }
            .size(width, width * 1.5f)
    )
}

@Composable
fun Dice(dice: List<Int>, seq: Int, size: Dp, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(dice) }
    var last by remember { mutableIntStateOf(seq) }
    LaunchedEffect(seq) {
        if (seq != last) {
            repeat(8) {
                shown = List(dice.size) { Random.nextInt(1, 7) }
                delay(DICE_MILLIS / 8)
            }
            last = seq
        }
        shown = dice
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(size / 5)) {
        shown.forEach { Die(it, size) }
    }
}

@Composable
fun Die(value: Int, size: Dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width
        val corner = CornerRadius(s * 0.22f)
        drawRoundRect(Color(0xFFA79C80), Offset(0f, s * 0.08f), Size(s, s * 0.92f), corner)
        drawRoundRect(Color(0xFFFBF8F0), Offset.Zero, Size(s, s * 0.92f), corner)
        val low = 0.25f
        val high = 0.75f
        val spots = when (value) {
            1 -> listOf(0.5f to 0.5f)
            2 -> listOf(low to low, high to high)
            3 -> listOf(low to low, 0.5f to 0.5f, high to high)
            4 -> listOf(low to low, high to low, low to high, high to high)
            5 -> listOf(low to low, high to low, 0.5f to 0.5f, low to high, high to high)
            else -> listOf(low to low, high to low, low to 0.5f, high to 0.5f, low to high, high to high)
        }
        spots.forEach { (x, y) -> drawCircle(Color(0xFF1E3A24), s * 0.09f, Offset(x * s, y * s * 0.92f)) }
    }
}
