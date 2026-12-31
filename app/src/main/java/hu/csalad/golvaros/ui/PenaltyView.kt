package hu.csalad.golvaros.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.GameViewModel
import hu.csalad.golvaros.KICK_AT
import hu.csalad.golvaros.Sound
import hu.csalad.golvaros.flight
import hu.csalad.golvaros.game.AIM_SECONDS
import hu.csalad.golvaros.game.Aim
import hu.csalad.golvaros.game.Beat
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.Duel
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Kick
import hu.csalad.golvaros.game.Kicker
import hu.csalad.golvaros.game.Match
import kotlinx.coroutines.delay
import kotlin.math.min

/** A kapu helye a képen: a közepe alul, egy fél kapunyi és egy kapumagasságnyi elmozdulás. */
private class GoalFrame(val base: Offset, val side: Offset, val up: Offset) {
    fun at(z: Float, h: Float): Offset = base + side * (z / 3.66f) + up * (h / 2.44f)
    /** A képernyő egy pontja méterben a kapu síkján; az [at] fordítottja, ferde kamerával is pontos. */
    fun point(p: Offset): Offset {
        val d = p - base
        val det = side.x * up.y - side.y * up.x
        if (det == 0f) return Offset.Zero
        return Offset((d.x * up.y - d.y * up.x) / det * 3.66f, (side.x * d.y - side.y * d.x) / det * 2.44f)
    }
    /** Egy méter hossza képpontban. */
    val meter: Float get() = side.getDistance() / 3.66f
}

private fun frameOf(corners: List<Float>?, size: Size): GoalFrame {
    if (corners == null) {
        val w = min(size.width * 0.4f, size.height * 0.36f)
        return GoalFrame(Offset(size.width / 2, size.height * 0.52f), Offset(w, 0f), Offset(0f, -w * 2.44f / 3.66f))
    }
    fun p(i: Int) = Offset(corners[i * 2] * size.width, corners[i * 2 + 1] * size.height)
    val low = (p(0) + p(1)) / 2f
    return GoalFrame(low, (p(1) - p(0)) / 2f, (p(2) + p(3)) / 2f - low)
}

/** Amit a rúgásból a felirat elárul. */
private fun Kick.caption(): String = when (beat) {
    Beat.GOAL, Beat.GOLDEN -> "GÓÓÓL!"
    Beat.SAVE -> "VÉDVE!"
    Beat.POST -> "KAPUFA!"
    else -> if (ball.h > 2.44f) "FÖLÉ!" else "MELLÉ!"
}

/**
 * A tizenegyes kezelője a pálya fölött: célzás, állás és eredmény. A [kick] az éppen lejátszott rúgás,
 * a [start] a kezdete; a [solid] azt jelenti, hogy alatta a 3D-s pálya látszik, különben ez rajzolja a kaput is.
 */
@Composable
fun PenaltyPad(vm: GameViewModel, game: Game, derby: Derby, kick: Kick?, start: Long, won: Boolean, prize: String, solid: Boolean) {
    val match = game.derby?.match ?: return
    val duel = game.duel ?: return
    val key = game.kick?.seq ?: 0
    var corners by remember { mutableStateOf<List<Float>?>(null) }
    // Az eredmény csak akkor látszik, amikor a labda odaért
    var landed by remember(kick?.seq) { mutableStateOf(kick == null) }
    var clock by remember(kick?.seq) { mutableStateOf(0L) }
    LaunchedEffect(kick?.seq) {
        if (kick != null) {
            val hit = KICK_AT + flight(kick.ball.p)
            val first = withFrameMillis { it }
            while (clock < 5_000) withFrameMillis { clock = it - first; if (clock >= hit) landed = true }
        }
    }
    LaunchedEffect(kick?.seq, won, key, duel.spot, solid) {
        if (!solid) return@LaunchedEffect
        when {
            kick != null -> DerbyPage.run("rug", kickJob(kick, before(match, kick)), start)
            won -> DerbyPage.run("gyoz", winJob(duel, match, prize), start)
            else -> {
                corners = null
                DerbyPage.run("duel", waitJob(duel, match), start)
                while (corners == null) { delay(250); DerbyPage.goal { if (it != null) corners = it } }
            }
        }
    }
    val shooting = game.shooter == vm.myIndex
    val aiming = vm.aiming && kick == null && !won && (!solid || corners != null)
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (!solid) FlatPitch(kick, clock)
        if (aiming) AimLayer(vm, game, duel, shooting, corners.takeIf { solid }, key)
        Board(game, derby, match, duel, kick, landed)
        if (kick != null && landed && clock < KICK_AT + flight(kick.ball.p) + 1_900) Text(
            kick.caption(), Modifier.align(Alignment.Center).offset(y = (-70).dp), fontSize = 52.sp, fontWeight = FontWeight.Bold,
            color = if (kick.goal) Color(0xFFFFE36E) else Color.White, textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(0f, 6f), 18f))
        )
        val names = game.players
        val text = when {
            won && !solid -> "Győztes: ${names[if (match.homeWon) derby.by else derby.rival].name}! ${scoreText(match, duel)}\n$prize"
            kick != null || won -> null
            aiming && shooting -> "1. Koppints a kapuban oda, ahová lőnél!\n2. Tartsd nyomva a gombot, és engedd el, ha elég erős!"
            aiming -> "1. Koppints a kapuban oda, ahová vetődjön a kapusod!\n2. Nyomd meg a gombot!"
            vm.aiming -> "Készülj…"
            vm.myIndex == game.shooter || vm.myIndex == game.goalie -> "Megvan! Várunk a másikra…"
            else -> "${names[game.shooter].name} lő, ${names[game.goalie].name} véd."
        }
        if (text != null) Text(
            text, Modifier.align(Alignment.BottomCenter).padding(14.dp).padding(bottom = if (aiming) 84.dp else 0.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xE60B0D16)).padding(horizontal = 14.dp, vertical = 9.dp),
            color = Color.White, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center
        )
    }
}

/** A meccs a rúgás előtti állással, hogy az eredményjelző ne árulja el a végét. */
private fun before(match: Match, kick: Kick): Match = if (kick.spot) match.copy(scenes = match.film) else match

@Composable
private fun Board(game: Game, derby: Derby, match: Match, duel: Duel, kick: Kick?, landed: Boolean) {
    // A meccs közbeni tizenegyes után már az új párbaj állása van a játékban, de az még üres
    val kicks = if (kick != null && !kick.spot && !landed) duel.kicks.dropLast(1) else if (duel.spot) emptyList() else duel.kicks
    val shown = if (kick?.spot == true && !landed) before(match, kick) else match
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        listOf(true, false).forEach { home ->
            val player = game.players[if (home) derby.by else derby.rival]
            Row(
                Modifier.clip(RoundedCornerShape(9.dp)).background(Color(0xE60B0D16)).height(32.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(7.dp).height(32.dp).background(player.look.bright))
                Text(player.name, Modifier.padding(start = 8.dp).width(66.dp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${shown.score(home)}", Modifier.padding(horizontal = 8.dp), color = Color(0xFFF0CC6A), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (!duel.spot && kick?.spot != true) {
                    val own = kicks.filter { it.home == home }
                    val from = (own.size - 6).coerceAtLeast(0)
                    (from until maxOf(duel.best, own.size)).forEach { i ->
                        val k = own.getOrNull(i)
                        Box(
                            Modifier.padding(end = 5.dp).size(14.dp).clip(CircleShape)
                                .background(if (k == null) Color.Transparent else if (k.goal) Color(0xFF35C46A) else Color(0xFFE0463C))
                                .border(2.dp, if (k == null) Color(0xFF7D765F) else Color.Transparent, CircleShape)
                        )
                    }
                }
            }
        }
        if (duel.sudden && kick == null) Text("Hirtelen halál!", color = Color(0xFFFFE36E), fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

/**
 * Célzás két lépésben: koppintással vagy húzással áll be a célkereszt és ott is marad, aztán a gomb rúg vagy vetődik.
 * A karika a valódi szórás, a kapusnál a valódi hatósugár.
 */
@Composable
private fun AimLayer(vm: GameViewModel, game: Game, duel: Duel, shooting: Boolean, corners: List<Float>?, key: Int) {
    var aim by remember(key, duel.spot) { mutableStateOf(Offset(0f, 1f)) }
    var placed by remember(key, duel.spot) { mutableStateOf(false) }
    var held by remember(key, duel.spot) { mutableStateOf(false) }
    var sent by remember(key, duel.spot) { mutableStateOf(false) }
    var power by remember(key, duel.spot) { mutableFloatStateOf(0f) }
    var left by remember(key, duel.spot) { mutableIntStateOf(AIM_SECONDS) }
    var size by remember { mutableStateOf(Size.Zero) }
    val edge = remember(key, duel.spot, shooting) { game.edge(if (shooting) duel.home else !duel.home, shooting) }
    val frame = rememberUpdatedState(frameOf(corners, size))
    fun send(p: Float) { sent = true; vm.aim(Aim(aim.x, aim.y, if (shooting) p else 0f)) }
    LaunchedEffect(key, duel.spot) {
        while (left > 0) { delay(1_000); left-- }
        // Aki már célzott, annak a célpontja számít akkor is, ha a gombot nem nyomta meg; ütközésnél újra próbálja
        while (true) {
            if (sent || placed || held) send(if (power > 0f) power else 0.5f) else vm.aim(null)
            delay(2_000)
        }
    }
    LaunchedEffect(held) {
        if (!held || !shooting) return@LaunchedEffect
        val first = withFrameMillis { it }
        var beat = 0L
        while (true) withFrameMillis {
            power = ((it - first) / 1_700f).coerceIn(0.05f, 1f)
            if (it - first >= beat) { vm.play(Sound.SZIV, 0.8f); beat += 720 }
        }
    }
    Canvas(
        Modifier.fillMaxSize().pointerInput(key, duel.spot) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (sent || held) return@awaitEachGesture
                val f = frame.value
                // A kapura koppintva rögtön oda ugrik, máshonnan húzva az ujj mozgását követi
                val hit = f.point(down.position)
                if (hit.x in -4.6f..4.6f && hit.y in -0.5f..3.4f) aim = clamp(hit)
                placed = true
                val from = aim
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (sent || held) break
                    val moved = f.point(change.position) - f.point(down.position)
                    aim = clamp(from + moved)
                    change.consume()
                    if (!change.pressed) break
                }
            }
        }
    ) {
        size = this.size
        val f = frame.value
        val at = f.at(aim.x, aim.y)
        val color = if (shooting) Color(0xFFFFD94A) else Color(0xFF5BC8FF)
        val r = f.meter * (if (shooting) Kicker.spread(power, edge) else Kicker.reach(0.5f, edge))
        drawCircle(color.copy(alpha = 0.22f), r, at)
        drawCircle(color, r, at, style = Stroke(3.dp.toPx(), pathEffect = if (placed) null else PathEffect.dashPathEffect(floatArrayOf(18f, 14f))))
        // Az álló célkereszt akkor is jól látszik, ha a szórás még pici
        if (shooting) drawCircle(Color.White, 20.dp.toPx(), at, style = Stroke(2.dp.toPx()))
        val c = 11.dp.toPx()
        drawLine(Color.White, at - Offset(c, 0f), at + Offset(c, 0f), 2.5.dp.toPx())
        drawLine(Color.White, at - Offset(0f, c), at + Offset(0f, c), 2.5.dp.toPx())
    }
    Box(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.BottomCenter) {
        val label = when {
            sent -> "Megvan!"
            !shooting -> "VETŐDÉS IDE!"
            held && power > 0.84f -> "Vigyázz, már szór!"
            held -> "Engedd el, és lő!"
            else -> "TARTSD NYOMVA, ÉS LŐJ!"
        }
        Box(
            Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xF0141008))
                .border(2.dp, Color(0xFFF0CC6A), RoundedCornerShape(18.dp))
                .pointerInput(key, duel.spot, shooting) {
                    awaitEachGesture {
                        awaitFirstDown().consume()
                        if (sent) return@awaitEachGesture
                        if (!shooting) { send(0f); return@awaitEachGesture }
                        held = true
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                        held = false
                        if (!sent) send(power)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // A gomb maga az erőmérő: zöldtől a pirosig telik
            Canvas(Modifier.fillMaxSize()) {
                val full = if (shooting) power else 1f
                drawRect(
                    if (shooting) Brush.horizontalGradient(0f to Color(0xFF2E9E57), 0.6f to Color(0xFFD9A93A), 0.84f to Color(0xFFE0463C), 1f to Color(0xFFB3261E), endX = this.size.width)
                    else Brush.horizontalGradient(listOf(Color(0xFF1F6FA8), Color(0xFF2B8FD0))),
                    size = Size(this.size.width * full, this.size.height)
                )
                if (shooting) drawLine(Color.White, Offset(this.size.width * 0.84f, 0f), Offset(this.size.width * 0.84f, this.size.height), 2.dp.toPx())
            }
            Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.TopEnd) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(if (left <= 3) Color(0xFFE2231A) else Color(0xE60B0D16)), contentAlignment = Alignment.Center) {
            Text("$left", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun clamp(p: Offset) = Offset(p.x.coerceIn(-3.9f, 3.9f), p.y.coerceIn(0.12f, 2.7f))

/** Egyszerű kapu azoknak a telefonoknak, ahol nem megy a 3D-s pálya. */
@Composable
private fun FlatPitch(kick: Kick?, clock: Long) {
    Canvas(Modifier.fillMaxSize().background(Color(0xFF0B1020))) {
        val f = frameOf(null, size)
        val ground = f.base.y
        drawRect(Color(0xFF1C2A4A), Offset(0f, ground - f.meter * 4.6f), Size(size.width, f.meter * 4.6f))
        repeat(160) { i ->
            val x = (i * 73 % 100) / 100f * size.width
            val y = ground - f.meter * (2.8f + (i * 31 % 17) / 10f)
            drawCircle(listOf(Color(0xFFF0CC6A), Color(0xFFD9482B), Color(0xFFE9E3D2), Color(0xFF4C9DF5))[i % 4], f.meter * 0.11f, Offset(x, y))
        }
        repeat(8) { i -> drawRect(if (i % 2 == 0) Color(0xFF2B8A41) else Color(0xFF257A39), Offset(0f, ground + (size.height - ground) * i / 8), Size(size.width, (size.height - ground) / 8 + 1)) }
        for (i in -9..9) drawLine(Color(0x55FFFFFF), f.at(i * 0.4f, 0f), f.at(i * 0.4f, 2.44f), 1.5f)
        for (i in 0..6) drawLine(Color(0x55FFFFFF), f.at(-3.66f, i * 0.4f), f.at(3.66f, i * 0.4f), 1.5f)
        val post = f.meter * 0.13f
        drawLine(Color.White, f.at(-3.66f, 0f), f.at(-3.66f, 2.44f), post, StrokeCap.Round)
        drawLine(Color.White, f.at(3.66f, 0f), f.at(3.66f, 2.44f), post, StrokeCap.Round)
        drawLine(Color.White, f.at(-3.66f, 2.44f), f.at(3.66f, 2.44f), post, StrokeCap.Round)
        val fly = if (kick == null) 0f else ((clock - KICK_AT) / flight(kick.ball.p).toFloat()).coerceIn(0f, 1f)
        val dive = if (kick == null) 0f else ((clock - KICK_AT + 120) / (flight(kick.ball.p) + 120).toFloat()).coerceIn(0f, 1f)
        keeper(f, (kick?.keeper?.z ?: 0f) * dive, kick?.keeper?.h ?: 1f, dive)
        val spot = Offset(size.width / 2, ground + (size.height - ground) * 0.62f)
        drawOval(Color(0xAAFFFFFF), spot - Offset(f.meter * 0.3f, -f.meter * 0.2f), Size(f.meter * 0.6f, f.meter * 0.2f))
        val end = kick?.let { f.at(it.ball.z, it.ball.h) } ?: spot
        val ball = spot + (end - spot) * fly - Offset(0f, f.meter * 1.4f * fly * (1 - fly))
        val r = f.meter * (0.42f - 0.24f * fly)
        drawCircle(Color.White, r, ball)
        drawCircle(Color(0xFF20201E), r * 0.38f, ball)
        drawCircle(Color(0xFF20201E), r, ball, style = Stroke(r * 0.1f))
    }
}

private fun DrawScope.keeper(f: GoalFrame, z: Float, h: Float, dive: Float) {
    val body = f.meter * 0.42f
    val feet = f.at(z * 0.45f, 0.1f)
    val hands = f.at(z, 1.75f + (h - 1.75f) * dive)
    val chest = feet + (hands - feet) * 0.62f
    drawLine(Color(0xFF14110B), feet, feet + (chest - feet) * 0.55f, body * 0.8f, StrokeCap.Round)
    drawLine(Color(0xFFFF8A1F), feet + (chest - feet) * 0.55f, chest, body, StrokeCap.Round)
    drawLine(Color(0xFFFF8A1F), chest, hands, body * 0.42f, StrokeCap.Round)
    drawCircle(Color(0xFFF0C9A0), body * 0.5f, chest + (hands - chest) * 0.45f)
    drawCircle(Color(0xFF7EE08F), body * 0.32f, hands)
}
