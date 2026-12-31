package hu.csalad.golvaros.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.dice
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.step
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val allCells: List<Int> =
    Board.outer.indices.map { Board.cell(Board.OUTER, it) } + Board.inner.indices.map { Board.cell(Board.INNER, it) } +
        Board.gold.indices.map { Board.cell(Board.GOLD, it) }

// Ha többen állnak egy mezőn, kissé széthúzódnak
private val spread = listOf(Offset(-9f, 3f), Offset(9f, 3f), Offset(-9f, -7f), Offset(9f, -7f))

/** A visszajátszás állása: hányadik lépés, és azon belül hányadik mezőnél tart. */
private class Replay(val step: Step, val at: Float)

/**
 * A tábla. A [shown] állás klubjait rajzolja, ami lemaradhat a [game] mögött, amíg egy meccs vagy építkezés tart.
 * A [mode] a kért nézet; a [history] a visszajátszandó lépések.
 */
@Composable
fun BoardView(
    game: Game, shown: Game, style: BoardStyle, stage: BoardStage, me: Int, follow: Boolean,
    mode: BoardMode?, viewer: Int, history: List<Step>, onEnd: () -> Unit, modifier: Modifier = Modifier, onField: (Int) -> Unit
) {
    val tap by rememberUpdatedState(onField)
    val open by rememberUpdatedState(mode != null)
    val end by rememberUpdatedState(onEnd)
    val measurer = rememberTextMeasurer(96)
    val density = LocalDensity.current.let { it.density * it.fontScale }
    val picture = rememberBoardPicture(shown, style, LocalLook.current)
    val tempo = game.settings.tempo
    val page = remember(mode, viewer, shown) { mode?.let { boardPage(it, shown, me, viewer) } }
    var replay by remember { mutableStateOf<Replay?>(null) }
    LaunchedEffect(mode) {
        replay = null
        if (mode == BoardMode.HISTORY) {
            history.forEach { step ->
                animate(0f, step.path.size.toFloat(), animationSpec = tween(step.path.size * 240, 400, LinearEasing)) { v, _ -> replay = Replay(step, v) }
                delay(900)
            }
            delay(1_200)
            end()
        }
    }
    val dim by animateFloatAsState(
        if (mode != null || stage.night != null || stage.trail.isNotEmpty()) 1f else 0f, tween(300), label = "sötétség"
    )
    LaunchedEffect(stage.effects.isNotEmpty()) {
        while (stage.effects.isNotEmpty()) withFrameMillis { stage.tick(SystemClock.elapsedRealtime()) }
    }

    BoxWithConstraints(
        // Közelítéskor a tábla nem lóghat a gombokra, máskor az érmék kirepülhetnek a nevekhez
        modifier.aspectRatio(Board.WIDTH / Board.HEIGHT).then(if (stage.zoom.value > 0f) Modifier.clipToBounds() else Modifier)
    ) {
        // Egy táblaegység mérete
        val unit: Dp = maxWidth / Board.WIDTH
        val plan = picture?.plan ?: return@BoxWithConstraints
        Box(Modifier.fillMaxSize().graphicsLayer {
            val u = size.width / Board.WIDTH
            val zoom = 1 + (stage.power - 1) * stage.zoom.value
            val middle = stage.focus() * u
            val shake = stage.shake() * u
            val pulse = stage.pulse()
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = zoom * pulse
            scaleY = zoom * pulse
            translationX = (size.width / 2 - middle.x * zoom).coerceIn(size.width * (1 - zoom), 0f) + shake.x - size.width * (pulse - 1) / 2
            translationY = (size.height / 2 - middle.y * zoom).coerceIn(size.height * (1 - zoom), 0f) + shake.y - size.height * (pulse - 1) / 2
        }) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(plan) {
                    detectTapGestures { point ->
                        if (open) return@detectTapGestures end()
                        val at = point * (Board.WIDTH / size.width)
                        allCells.minByOrNull { (plan[it].at - at).getDistanceSquared() }
                            ?.takeIf { (plan[it].at - at).getDistance() < 24f }
                            ?.let { tap(it) }
                    }
                }
            ) {
                units {
                    board(picture.full, 1 - 0.78f * dim)
                    if (dim > 0.01f) {
                        val lit = page?.marks?.filter { it.lit }?.map { it.cell }
                            ?: stage.night?.let { listOfNotNull(it.club, it.rivalClub).map(Board::cellOf) } ?: stage.trail
                        stage.night?.let { beams(plan, it, stage.sweep.value) }
                        lit.forEach { tile(plan[it], picture.full) }
                        if (page == null && stage.night == null) stage.trail.forEachIndexed { i, cell ->
                            val color = if (i == stage.trail.lastIndex) Color(0xFFFF6A3D) else Color(0xFFFFE36E)
                            drawPath(plan[cell].shape, color, 0.2f)
                            drawPath(plan[cell].shape, color, style = Stroke(3.2f))
                        }
                    }
                }
            }

            val busy = page != null || replay != null || mode != null || stage.night != null
            if (!busy) {
                Text(
                    "${game.round}. kör" + if (game.settings.quest) "" else "\n/ ${game.settings.rounds}",
                    Modifier.align(Alignment.TopCenter).offset(y = unit * 238f),
                    color = style.ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp,
                    textAlign = TextAlign.Center
                )
                if (game.dice.isNotEmpty()) {
                    Dice(game.dice, game.rollSeq, unit * 27f, tempo, Modifier.align(Alignment.TopCenter).offset(y = unit * 291f))
                }
            }

            game.players.forEachIndexed { index, player ->
                val cell = Board.cell(player.ring, player.pos)
                val together = game.players.indices.filter {
                    game.players[it].ring == player.ring && game.players[it].pos == player.pos
                }
                val shift = if (together.size > 1) spread[together.indexOf(index)] else Offset.Zero
                Pawn(game, index, cell, shift, unit, plan, stage, follow, if (busy) 0.25f else 1f)
            }
            // A bábu eltakarná a klub nevét, ezért az a talpa alatt is ott van
            if (!busy && stage.trail.isEmpty()) Canvas(Modifier.fillMaxSize()) {
                val pen = Pen(measurer, size.width / Board.WIDTH, density)
                units {
                    game.players.map { Board.cell(it.ring, it.pos) }.distinct().forEach { cell ->
                        val code = Board.field(cell).takeIf { it.group != null }?.code ?: return@forEach
                        val at = plan[cell].at + Offset(0f, 20f)
                        drawRoundRect(Color(0xE617130D), at - Offset(15f, 6f), Size(30f, 12f), CornerRadius(6f))
                        pen.write(this, code, at, 8.4f, Color.White)
                    }
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / Board.WIDTH
                val pen = Pen(measurer, u, density)
                units {
                    page?.let { marks(it, plan, pen) }
                    replay?.let { r -> trail(plan, r, game.players[r.step.player].look) }
                    val now = stage.clock
                    stage.effects.forEach { e -> e.progress(now).takeIf { it in 0f..1f }?.let { effect(e, it, picture, pen) } }
                }
            }

            val card = page ?: replay?.let { r ->
                val p = game.players[r.step.player]
                BoardPage(p.name, "${r.step.path.size} mező", "Ide ért: ${Board.field(r.step.path.last()).name}", emptyList(), p.look.bright)
            } ?: if (mode == BoardMode.HISTORY) BoardPage("Mi történt?", "–", if (history.isEmpty()) "Azóta még senki sem lépett." else "", emptyList()) else null
            card?.let { Card(it, unit, Modifier.align(Alignment.Center)) }
            stage.night?.let { NightCard(it, unit, Modifier.align(Alignment.Center)) }
        }
    }
}

/** A nézet kártyája a pálya közepén. */
@Composable
private fun Card(page: BoardPage, unit: Dp, modifier: Modifier) {
    val text = with(LocalDensity.current) { { size: Float -> (unit * size).toSp() } }
    Surface(
        modifier.width(unit * 98f), RoundedCornerShape(unit * 9f), Color(0xF217130D), Color.White,
        border = BorderStroke(1.5.dp, page.color)
    ) {
        Column(Modifier.padding(unit * 6f), Arrangement.spacedBy(unit * 3f), Alignment.CenterHorizontally) {
            Text(page.title, color = page.color, fontWeight = FontWeight.Bold, fontSize = text(13f), lineHeight = text(16f), textAlign = TextAlign.Center)
            Text(page.big, fontWeight = FontWeight.Bold, fontSize = text(18f), lineHeight = text(21f), textAlign = TextAlign.Center)
            Text(page.note, fontSize = text(10f), lineHeight = text(13f), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun NightCard(derby: Derby, unit: Dp, modifier: Modifier) {
    val rival = derby.rivalClub ?: return
    Card(
        BoardPage(
            when { derby.prize == hu.csalad.golvaros.game.FINAL_REWARD -> "NAGYDÖNTŐ"; derby.eternal -> "ÖRÖK-RANGADÓ"; else -> "RANGADÓ" },
            "${derby.club} – $rival", "Kigyúlnak a fények…", emptyList()
        ), unit, modifier
    )
}

/** A négy reflektor, ahogy megkeresi a két klubot. */
private fun DrawScope.beams(plan: BoardPlan, derby: Derby, k: Float) {
    val home = plan[Board.cellOf(derby.club)].at
    val away = plan[Board.cellOf(derby.rivalClub ?: return)].at
    listOf(Offset(40f, 40f) to home, Offset(40f, 570f) to home, Offset(380f, 40f) to away, Offset(380f, 570f) to away).forEachIndexed { i, (from, to) ->
        val swing = (1 - k) * 70 * sin(k * 9 + i)
        val at = to + Offset(swing, swing)
        val way = at - from
        val far = way.getDistance().coerceAtLeast(1f)
        val side = Offset(-way.y, way.x) * (24f / far)
        drawPath(Path().apply {
            moveTo(from.x, from.y)
            (at + side).let { lineTo(it.x, it.y) }
            (at - side).let { lineTo(it.x, it.y) }
            close()
        }, Color(0xFFFFF8D0), 0.22f)
    }
}

private fun DrawScope.trail(plan: BoardPlan, r: Replay, color: PawnColor) {
    val points = (listOf(r.step.from) + r.step.path).map { plan[it].at }
    val whole = r.at.toInt().coerceAtMost(points.lastIndex)
    val tip = if (whole < points.lastIndex) lerp(points[whole], points[whole + 1], r.at - whole) else points.last()
    val line = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1..whole) lineTo(points[i].x, points[i].y)
        lineTo(tip.x, tip.y)
    }
    drawPath(line, Color(0xFF17130D), style = Stroke(10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(line, color.bright, style = Stroke(6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Color.White, 11f, tip)
    drawCircle(color.bright, 8.5f, tip)
}

@Composable
private fun Pawn(
    game: Game, index: Int, cell: Int, shift: Offset, unit: Dp, plan: BoardPlan, stage: BoardStage, follow: Boolean, alpha: Float
) {
    val move = game.move?.takeIf { it.player == index }
    val seq = move?.seq ?: 0
    val tempo = game.settings.tempo
    val scope = rememberCoroutineScope()
    var position by remember { mutableStateOf(plan[cell].at + shift) }
    var hop by remember { mutableFloatStateOf(0f) }
    val near by rememberUpdatedState(follow)
    suspend fun go(to: Offset, millis: Int, jump: Float) {
        val from = position
        animate(0f, 1f, animationSpec = tween(millis, easing = if (jump > 0) LinearEasing else androidx.compose.animation.core.FastOutSlowInEasing)) { k, _ ->
            position = lerp(from, to, k)
            hop = sin(k * PI.toFloat()) * jump
        }
        hop = 0f
    }
    // Belépéskor a korábbi lépést már nem játssza le
    var played by remember { mutableIntStateOf(seq) }
    LaunchedEffect(seq, cell, shift, plan) {
        if (move != null && seq != played) {
            played = seq
            if (tempo != Tempo.OFF) try {
                if (move.rolled) delay(tempo.dice)
                stage.trail = move.path
                if (near) {
                    stage.focus = { position }
                    stage.power = 2.2f
                    launch { stage.zoom.animateTo(1f, tween(350)) }
                }
                move.path.forEach { go(plan[it].at, tempo.step.toInt(), 15f) }
            } finally {
                if (stage.trail === move.path) stage.trail = emptyList()
                if (near) scope.launch { delay(500); stage.zoom.animateTo(0f, tween(400)) }
            }
        }
        go(plan[cell].at + shift, if (tempo == Tempo.OFF) 1 else 300, 0f)
    }
    val width = unit * 32f
    PawnImage(
        game.players[index],
        Modifier
            .offset {
                val u = unit.toPx()
                // A bábu talpa kerül a mező közepére
                IntOffset(
                    ((position.x - 16f) * u).roundToInt(),
                    ((position.y - 33f - hop) * u).roundToInt()
                )
            }
            .size(width, width * 1.5f)
            .graphicsLayer { this.alpha = alpha }
    )
}

/** A kockák bepattognak, közben gurulnak. */
@Composable
fun Dice(dice: List<Int>, seq: Int, size: Dp, tempo: Tempo = Tempo.FULL, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(dice) }
    var last by remember { mutableIntStateOf(seq) }
    val roll = remember { Animatable(1f) }
    LaunchedEffect(seq) {
        if (seq != last) {
            last = seq
            val millis = tempo.dice.toInt()
            if (millis > 0) {
                val faces = launch {
                    while (true) {
                        shown = List(dice.size) { Random.nextInt(1, 7) }
                        delay(80)
                    }
                }
                launch { delay(millis * 85L / 100); faces.cancel(); shown = dice }
                roll.snapTo(0f)
                roll.animateTo(1f, tween(millis, easing = LinearEasing))
            }
        }
        shown = dice
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(size / 5)) {
        shown.forEachIndexed { i, value ->
            Die(value, size, Modifier.graphicsLayer {
                val rest = 1 - roll.value
                rotationZ = rest * (if (i == 0) 620f else -700f)
                translationX = rest * size.toPx() * (if (i == 0) -0.8f else 0.8f)
                translationY = -abs(sin(roll.value * 9.42f)) * rest * size.toPx() * 2f
                scaleX = 1 + rest * 0.35f
                scaleY = scaleX
            })
        }
    }
}

@Composable
fun Die(value: Int, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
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
