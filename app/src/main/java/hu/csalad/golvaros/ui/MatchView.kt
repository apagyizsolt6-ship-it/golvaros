package hu.csalad.golvaros.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.CLASH_STOPS
import hu.csalad.golvaros.game.Beat
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Clash
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.FINAL_REWARD
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Match
import hu.csalad.golvaros.game.levelNames
import hu.csalad.golvaros.game.starsOf
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A mezőnyjátékosok alaphelyzete a pálya bal felén; a jobb oldali csapaté a tükörképe. */
private val lineup = listOf(
    Offset(0.05f, 0.5f), Offset(0.2f, 0.25f), Offset(0.2f, 0.75f), Offset(0.36f, 0.5f), Offset(0.42f, 0.2f), Offset(0.42f, 0.8f)
)

private val Beat.caption: String
    get() = when (this) {
        Beat.GOAL -> "GÓÓÓL!"
        Beat.GOLDEN -> "ARANYGÓL!"
        Beat.SAVE -> "Hatalmas védés!"
        Beat.POST -> "Kapufa!"
        Beat.CARD -> "Sárga lap"
        Beat.OFF -> "VIDEÓBÍRÓ: nem ér a gól!"
        Beat.CHANCE -> "Kimaradt helyzet"
    }

/** A kisorsolt meccs lejátszása; minden telefonon ugyanaz a jelenetsor fut. */
@Composable
fun MatchOverlay(game: Game, derby: Derby, match: Match, prize: String?) {
    // Az utolsó megkezdett jelenet; a végén eggyel túlmegy rajta
    var scene by remember(match.seq) { mutableIntStateOf(match.from - 1) }
    var landed by remember(match.seq) { mutableStateOf(true) }
    val ball = remember(match.seq) { Animatable(Offset(0.5f, 0.5f), Offset.VectorConverter) }
    var clock by remember(match.seq) { mutableStateOf(0L) }
    LaunchedEffect(match.seq) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { clock = it - start }
    }
    LaunchedEffect(match.seq) {
        var at = 0L
        for (i in match.from until match.scenes.size) {
            delay(match.startOf(i) - at)
            at = match.startOf(i)
            landed = false
            scene = i
            val s = match.scenes[i]
            val goal = if (s.home) 0.975f else 0.025f
            val side = if (s.home) 1 else -1
            val lane = 0.5f + ((s.min * 7) % 17 - 8) / 100f
            var used = 0L
            suspend fun kick(x: Float, y: Float, millis: Int) {
                ball.animateTo(Offset(x, y), tween(millis, easing = FastOutSlowInEasing))
                used += millis
            }
            when (s.beat) {
                Beat.CARD -> kick(0.5f + 0.12f * side, 0.3f + (s.min % 5) / 10f, 450)
                Beat.OFF -> kick(0.5f, 0.5f, 500)
                else -> {
                    kick(0.5f + 0.22f * side, if (s.min % 2 == 0) 0.22f else 0.78f, (Match.BUILD_UP - 260).toInt())
                    when (s.beat) {
                        Beat.GOAL, Beat.GOLDEN -> kick(goal, lane, 260)
                        Beat.SAVE -> { kick(goal - 0.05f * side, lane, 260); kick(goal - 0.2f * side, lane + 0.25f, 380) }
                        Beat.POST -> { kick(goal, 0.385f, 260); kick(goal - 0.22f * side, 0.2f, 380) }
                        else -> kick(goal + 0.03f * side, if (s.min % 2 == 0) 0.16f else 0.84f, 320)
                    }
                }
            }
            landed = true
            // A következő jelenet előtt visszakerül középre
            delay((Match.millis(s.beat) - used - 700).coerceAtLeast(0))
            ball.animateTo(Offset(0.5f, 0.5f), tween(450))
            at = match.startOf(i) + Match.millis(s.beat) - 250
        }
        delay((match.startOf(match.scenes.size) - at).coerceAtLeast(0))
        scene = match.scenes.size
    }
    val shown = if (landed) scene + 1 else scene
    val upTo = shown.coerceIn(match.from, match.scenes.size)
    val current = match.scenes.getOrNull(scene)?.takeIf { scene >= match.from }
    val over = scene >= match.scenes.size
    val home = Board.clubs.getValue(derby.club)
    val away = Board.clubs.getValue(derby.rivalClub ?: return)
    val a = game.players[derby.by]
    val b = game.players[derby.rival]

    Overlay {
        GoldText(
            when {
                derby.prize == FINAL_REWARD -> "Nagydöntő"
                derby.round -> "A kör rangadója"
                else -> "Rangadó"
            }, 24.sp
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Team(home.name, a.name, game.derbyPower(home, derby.by), derby.star?.let { starsOf(home.code)[it] }, a.look.main, Modifier.weight(1f))
            GoldText("${match.score(true, upTo)} : ${match.score(false, upTo)}", 38.sp, Modifier.padding(horizontal = 8.dp))
            Team(away.name, b.name, game.derbyPower(away, derby.rival), derby.rivalStar?.let { starsOf(away.code)[it] }, b.look.main, Modifier.weight(1f))
        }
        val field = Modifier.fillMaxWidth().aspectRatio(1.32f).clip(RoundedCornerShape(14.dp))
        if (!StadiumPage.broken) MatchStadium(game, derby, match, a.look.main, b.look.main, field)
        else Canvas(
            Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(14.dp))
        ) {
            pitch()
            val flash = current != null && landed && (current.beat == Beat.GOAL || current.beat == Beat.GOLDEN)
            crowd(clock, flash)
            team(true, a.look.main, ball.value, clock)
            team(false, b.look.main, ball.value, clock)
            ball(ball.value, clock)
            if (current?.beat == Beat.CARD && landed) {
                val x = ball.value.x * size.width
                val y = ball.value.y * size.height - 34.dp.toPx()
                drawRoundRect(Color(0xFFFFD83A), Offset(x, y), Size(13.dp.toPx(), 19.dp.toPx()), CornerRadius(3.dp.toPx()))
            }
            if (flash) confetti(clock, if (current?.home == true) a.look.main else b.look.main)
        }
        val level = game.level(home.code)
        Text("${home.name}: ${levelNames[level]}", color = levelColor(level), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        val (title, sub) = when {
            over && prize == null -> "Még nincs vége!" to "Jöhet a videóbíró?"
            over -> "Győztes: ${if (match.homeWon) home.name else away.name}" to prize.orEmpty()
            current == null -> (if (match.from == 0) "Kezdődik a meccs!" else "Videóbíró!") to "Hajrá!"
            !landed && current.beat != Beat.OFF -> "Támadás…" to "${current.min}. perc"
            else -> {
                val club = if (current.home) home else away
                val scorer = (if (current.home) derby.star else derby.rivalStar)?.takeIf { current.star }
                current.beat.caption to "${current.min}. perc, " + (scorer?.let { "★ ${starsOf(club.code)[it]}" } ?: club.name)
            }
        }
        Column(Modifier.heightIn(min = 74.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GoldText(title, 24.sp)
            Text(sub, color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Sötét háttér, ami elnyeli az érintéseket. */
@Composable
fun Overlay(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xE6000000)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.padding(14.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
        ) { content() }
    }
}

@Composable
private fun Team(club: String, player: String, power: Int, star: String?, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            club, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Surface(color = color, shape = RoundedCornerShape(3.dp), modifier = Modifier.padding(vertical = 4.dp)) {
            Spacer(Modifier.width(44.dp).height(5.dp))
        }
        Text("$player, erő $power", color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (star != null) Text(
            "★ $star", color = Color(0xFFFFE594), fontWeight = FontWeight.Bold, fontSize = 13.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

private fun DrawScope.pitch() {
    val stripes = 10
    repeat(stripes) { i ->
        drawRect(
            if (i % 2 == 0) Color(0xFF2B8A41) else Color(0xFF257A39),
            Offset(size.width * i / stripes, 0f), Size(size.width / stripes + 1f, size.height)
        )
    }
    val line = Stroke(1.5.dp.toPx())
    val white = Color(0xCCFFFFFF)
    val m = size.width * 0.03f
    val top = size.height * 0.09f
    drawRect(white, Offset(m, top), Size(size.width - 2 * m, size.height - 2 * top), style = line)
    drawLine(white, Offset(size.width / 2, top), Offset(size.width / 2, size.height - top), line.width)
    drawCircle(white, size.height * 0.15f, center, style = line)
    for (left in listOf(true, false)) {
        val box = Size(size.width * 0.13f, size.height * 0.46f)
        drawRect(white, Offset(if (left) m else size.width - m - box.width, (size.height - box.height) / 2), box, style = line)
        val net = Size(m, size.height * 0.23f)
        drawRect(Color(0x66FFFFFF), Offset(if (left) 0f else size.width - m, (size.height - net.height) / 2), net)
        drawRect(Color.White, Offset(if (left) 0f else size.width - m, (size.height - net.height) / 2), net, style = line)
    }
}

/** A két szélső lelátó; gólnál hullámzik. */
private fun DrawScope.crowd(clock: Long, cheer: Boolean) {
    val height = size.height * 0.08f
    drawRect(Color(0xFF1C1710), Offset.Zero, Size(size.width, height))
    drawRect(Color(0xFF1C1710), Offset(0f, size.height - height), Size(size.width, height))
    val colors = listOf(Color(0xFFF0CC6A), Color(0xFFE9E3D2), Color(0xFFD9482B), Color(0xFF4C9DF5))
    val count = 44
    repeat(count * 2) { i ->
        val jump = if (cheer) sin(clock / 90f + i).coerceAtLeast(0f) * height * 0.35f else 0f
        val x = size.width * ((i % count) + 0.5f) / count
        val y = (if (i < count) height * 0.62f else size.height - height * 0.35f) - jump
        drawCircle(colors[(i * 7) % colors.size], height * 0.2f, Offset(x, y))
    }
}

private fun DrawScope.team(left: Boolean, color: Color, ball: Offset, clock: Long) {
    lineup.forEachIndexed { i, base ->
        val home = if (left) base else Offset(1 - base.x, base.y)
        // A kapus a vonalon marad, a többiek a labda felé húzódnak
        val pull = if (i == 0) 0f else 0.34f
        val sway = Offset(sin(clock / 420f + i * 2f + (if (left) 0f else 1f)), cos(clock / 510f + i * 3f)) * 0.012f
        val x = home.x + (ball.x - home.x) * pull + sway.x
        val y = home.y + (ball.y - home.y) * (if (i == 0) 0.3f else pull) + sway.y
        val at = Offset(x * size.width, y * size.height)
        val r = size.height * 0.036f
        drawCircle(Color(0x55000000), r, at + Offset(r * 0.25f, r * 0.45f))
        drawCircle(color, r, at)
        drawCircle(if (left) Color.White else Color(0xFF14110B), r, at, style = Stroke(r * 0.32f))
        drawCircle(Color(0xFFF0C9A0), r * 0.42f, at)
    }
}

private fun DrawScope.ball(position: Offset, clock: Long) {
    val at = Offset(position.x * size.width, position.y * size.height)
    val r = size.height * 0.026f
    drawCircle(Color(0x66000000), r, at + Offset(r * 0.4f, r * 0.6f))
    drawCircle(Color.White, r, at)
    rotate(clock * 0.36f % 360f, at) {
        drawCircle(Color(0xFF20201E), r * 0.36f, at)
        repeat(5) { i ->
            val angle = i * 2 * PI.toFloat() / 5
            drawCircle(Color(0xFF20201E), r * 0.16f, at + Offset(cos(angle), sin(angle)) * r * 0.74f)
        }
    }
}

fun DrawScope.confetti(clock: Long, color: Color) {
    val colors = listOf(color, Color(0xFFF0CC6A), Color.White)
    repeat(60) { i ->
        val random = Random(i)
        val x = random.nextFloat() * size.width + sin(clock / 300f + i) * size.width * 0.02f
        val speed = 0.35f + random.nextFloat() * 0.5f
        val y = ((random.nextFloat() + clock / 1000f * speed) % 1.1f) * size.height
        rotate(clock * 0.3f + i * 40f, Offset(x, y)) {
            drawRect(colors[i % 3], Offset(x, y), Size(6.dp.toPx(), 3.5.dp.toPx()))
        }
    }
}

/** Hulló konfetti a teljes képernyőn, a győztesnek. */
@Composable
fun Confetti(color: Color, millis: Long) {
    var clock by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (clock < millis) withFrameMillis { clock = it - start }
    }
    if (clock < millis) Canvas(Modifier.fillMaxSize()) { confetti(clock, color) }
}

/** A kör rangadójának sorsolása: mindenki dob, a legnagyobb jogosult dobó lesz a kihívó. */
@Composable
fun ClashOverlay(game: Game, clash: Clash) {
    var rolls by remember(clash.seq) { mutableStateOf(clash.rolls.map { Random.nextInt(1, 7) }) }
    var stopped by remember(clash.seq) { mutableStateOf(false) }
    LaunchedEffect(clash.seq) {
        repeat((CLASH_STOPS / 100).toInt()) {
            rolls = clash.rolls.map { Random.nextInt(1, 7) }
            delay(100)
        }
        rolls = clash.rolls
        stopped = true
    }
    Overlay {
        GoldText("A kör rangadója", 26.sp)
        game.players.indices.forEach { i ->
            val p = game.players[i]
            val chosen = stopped && i == clash.by
            Surface(
                color = if (chosen) p.look.main.copy(alpha = 0.55f) else Color(0x22FFFFFF),
                contentColor = Color.White, shape = RoundedCornerShape(12.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PawnImage(p, Modifier.height(40.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.Bold)
                        if (chosen) Text("Ő a kihívó!", fontSize = 13.sp)
                    }
                    Die(rolls[i], 38.dp)
                }
            }
        }
        val higher = clash.rolls.any { it > clash.rolls[clash.by] }
        Text(
            when {
                !stopped -> "Mindenki dob…"
                clash.group == null -> "Senki nem áll jó színen, ezért bármelyik klub játszhat."
                higher -> "Szín: ${clash.group.colour}. A nagyobbat dobónak itt nincs ilyen színű klubja."
                else -> "Szín: ${clash.group.colour}, mert ilyen mezőn áll a bábuja."
            },
            Modifier.heightIn(min = 48.dp), color = Color.White, textAlign = TextAlign.Center
        )
        if (stopped && clash.group != null) Surface(color = clash.group.color, contentColor = Color.White, shape = RoundedCornerShape(8.dp)) {
            Text(clash.group.label, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), fontWeight = FontWeight.Bold)
        }
    }
}
