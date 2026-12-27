package hu.csalad.golvaros.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.input.pointer.pointerInput
import hu.csalad.golvaros.Banner
import hu.csalad.golvaros.game.MissionResult
import hu.csalad.golvaros.game.SeasonReport
import hu.csalad.golvaros.game.seasonPrizes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.DICE_MILLIS
import hu.csalad.golvaros.GameViewModel
import hu.csalad.golvaros.STEP_MILLIS
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Field
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Rules
import hu.csalad.golvaros.game.levelNames
import hu.csalad.golvaros.game.million
import hu.csalad.golvaros.game.money
import hu.csalad.golvaros.game.staffNames
import hu.csalad.golvaros.game.ticket
import hu.csalad.golvaros.game.upgradePrice
import hu.csalad.golvaros.net.Room
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun GameScreen(vm: GameViewModel, room: Room) {
    val game = room.game
    var field by remember { mutableStateOf<Int?>(null) }
    var player by remember { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var mission by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // A gombok csak akkor jelennek meg, amikor a bábu már megérkezett
    val moveSeq = game.move?.seq ?: 0
    val seq = game.rollSeq + moveSeq
    var arrived by remember { mutableIntStateOf(seq) }
    var arrivedMove by remember { mutableIntStateOf(moveSeq) }
    LaunchedEffect(seq) {
        if (seq != arrived) {
            val steps = if (moveSeq != arrivedMove) game.move?.path?.size ?: 0 else 0
            delay((if (steps == 0 || game.move?.rolled == true) DICE_MILLIS else 0L) + steps * STEP_MILLIS + 300)
            arrivedMove = moveSeq
            arrived = seq
        }
    }

    BackHandler { leaving = true }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            game.players.indices.forEach { i ->
                PlayerChip(game, i, game.players[i].id in vm.missing, Modifier.weight(1f)) { player = i }
            }
        }
        Box(Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            BoardView(game) { field = it }
        }
        if (game.phase == Phase.OVER && arrived == seq) {
            Results(vm, game)
        } else {
            Controls(vm, game, arrived == seq, onMission = { mission = true }) { menu = true }
        }
        Spacer(Modifier.height(6.dp))
    }

    vm.banner?.let { BannerOverlay(it) }
    if (game.pausedBy != null && game.playing) PauseOverlay(vm, game) { vm.close() }

    // Csak a most érkező szezonzárást mutatja, a régit belépéskor nem
    val season = game.report?.season ?: 0
    var seenSeason by remember { mutableIntStateOf(season) }
    val report = game.report?.takeIf { game.playing && season != seenSeason }
    if (report != null) {
        SeasonDialog(game, report) { seenSeason = season }
    } else if (vm.newMission || mission) {
        MissionDialog(game, vm.myIndex) { vm.newMission = false; mission = false }
    }

    field?.let { cell -> FieldDialog(game, Board.field(cell)) { field = null } }
    player?.let { index -> PlayerDialog(game, index) { player = null } }
    if (menu) MenuDialog(vm, room, onLeave = { menu = false; leaving = true }) { menu = false }
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        title = { Text("Kilépsz a játékból?") },
        text = {
            Text(
                if (game.settings.substitute) "Később visszatérhetsz. Amíg nem vagy itt, 60 másodperc után a gép játszik helyetted."
                else "Később visszatérhetsz. Amíg nem vagy itt, kimaradsz a köreidből."
            )
        },
        confirmButton = { TextButton(onClick = { vm.close() }) { Text("Kilépés") } },
        dismissButton = { TextButton(onClick = { leaving = false }) { Text("Maradok") } }
    )
}

@Composable
private fun PlayerChip(game: Game, index: Int, missing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    val p = game.players[index]
    val active = game.playing && game.turn == index
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (active) pawnColors[p.pawn].copy(alpha = 0.4f) else look.panel,
        contentColor = look.text,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) pawnColors[p.pawn] else look.line.copy(alpha = 0.4f))
    ) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            val robot = p.bot ?: game.settings.substituteLevel.takeIf { p.away || (missing && game.settings.substitute) }
            Box {
                Image(painterResource(pawnImages[p.pawn]), null, Modifier.height(36.dp))
                if (robot != null) Image(
                    painterResource(robot.image), "Gép játszik",
                    Modifier.size(18.dp).align(Alignment.BottomEnd)
                )
            }
            Spacer(Modifier.width(3.dp))
            Column {
                Text(p.name, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(money(p.money), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Controls(
    vm: GameViewModel, game: Game, ready: Boolean, onMission: () -> Unit, onMenu: () -> Unit
) {
    val mine = vm.myTurn
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val title = when {
                vm.me?.away == true -> "Most a gép játszik helyetted"
                mine -> "Te jössz!"
                game.phase == Phase.VAR || game.phase == Phase.DERBY_REPLY -> "${game.players[game.actor].name} dönt"
                else -> "${game.current.name} jön"
            }
            GoldText(title, 17.sp, Modifier.weight(1f))
            vm.secondsLeft?.let {
                Text("$it mp", fontWeight = FontWeight.Bold, color = if (it <= 10) Color(0xFFFF8A65) else Color.Unspecified)
            }
            if (vm.me?.mission != null) TextButton(onClick = onMission) { Text("Küldetés") }
            TextButton(onClick = onMenu) { Text("Menü") }
        }
        val lines = if (ready) game.log.takeLast(2) else listOf("Mozgás a pályán…")
        Column(Modifier.heightIn(min = 38.dp)) {
            lines.forEach { Text(it, fontSize = 13.sp, lineHeight = 18.sp) }
        }
        Spacer(Modifier.height(8.dp))
        val enabled = !vm.busy
        when {
            vm.me?.away == true -> GoldButton({ vm.setAway(false) }, Modifier.fillMaxWidth(), enabled) {
                Text("Visszaveszem", fontWeight = FontWeight.Bold)
            }
            !mine || !ready -> Spacer(Modifier.height(52.dp))
            game.phase == Phase.ROLL ->
                GoldButton({ vm.act { Rules.roll(it, Random.Default) } }, Modifier.fillMaxWidth(), enabled) {
                    Text("Dobok", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            game.phase == Phase.BUY -> TwoButtons(
                "Megveszem (${money(million(game.field.group!!.price))})", { vm.act(Rules::buy) },
                "Kihagyom", { vm.act { Rules.pass(it, Random.Default) } }, enabled
            )
            game.phase == Phase.PROMOTE -> TwoButtons(
                "Feljutok (10 M)", { vm.act(Rules::promote) },
                if (game.remaining > 0) "Továbblépek" else "Maradok",
                { vm.act { Rules.pass(it, Random.Default) } }, enabled
            )
            game.phase == Phase.LEAVE -> {
                Text("Kilépsz a külső körbe? Ingyen van.", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                TwoButtons(
                    "Kilépek", { vm.act(Rules::leave) },
                    if (game.remaining > 0) "Továbblépek" else "Maradok",
                    { vm.act { Rules.pass(it, Random.Default) } }, enabled
                )
            }
            game.phase == Phase.UPGRADE -> UpgradeButtons(vm, game, enabled)
            game.phase == Phase.VAR -> VarButtons(vm, game, enabled)
            game.phase == Phase.TRANSFER -> TransferButtons(vm, game, enabled)
            game.phase == Phase.DERBY -> DerbyButtons(vm, game, enabled)
            game.phase == Phase.DERBY_REPLY -> {
                var open by remember { mutableStateOf(true) }
                GoldButton({ open = true }, Modifier.fillMaxWidth(), enabled) {
                    Text("Válassz klubot a rangadóra", fontWeight = FontWeight.Bold)
                }
                val derby = game.derby
                if (open && derby != null) ClubPicker(
                    "${game.current.name} kihívott: ${Board.clubs.getValue(derby.club).name}. Kivel állsz ki?",
                    game, game.actor, { open = false }
                ) { code -> open = false; vm.act { Rules.reply(it, code, Random.Default) } }
            }
        }
    }
}

@Composable
private fun TwoButtons(yes: String, onYes: () -> Unit, no: String, onNo: () -> Unit, enabled: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LineButton(onNo, Modifier.weight(1f), enabled) { Text(no) }
        GoldButton(onYes, Modifier.weight(1.4f), enabled) { Text(yes, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun UpgradeButtons(vm: GameViewModel, game: Game, enabled: Boolean) {
    var open by remember(game.turn, game.round) { mutableStateOf(false) }
    TwoButtons("Fejlesztek", { open = true }, "Kör vége", { vm.act(Rules::endTurn) }, enabled)
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Melyik klubot fejleszted?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                game.upgradable().sortedByDescending { it.group!!.price }.forEach { club ->
                    val level = game.level(club.code)
                    LineButton({ open = false; vm.act { Rules.upgrade(it, club.code) } }, Modifier.fillMaxWidth(), enabled) {
                        Column(Modifier.weight(1f)) {
                            Text("${club.name}: ${levelNames[level + 1]}", fontWeight = FontWeight.Bold)
                            Text(
                                "Ára ${money(upgradePrice(club))} · jegy: ${money(ticket(club, level))} → ${money(ticket(club, level + 1))}",
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Mégse") } }
    )
}

@Composable
private fun VarButtons(vm: GameViewModel, game: Game, enabled: Boolean) {
    val question = if (game.review?.derby == true) "Kikapsz a rangadón. Bevetés?"
    else "${game.current.name} ide lépne: ${game.target.name}."
    Text(question, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    TwoButtons(
        "Videóbíró: újra!", { vm.act { Rules.useVar(it, Random.Default) } },
        "Maradjon", { vm.act { Rules.passVar(it, Random.Default) } }, enabled
    )
}

@Composable
private fun TransferButtons(vm: GameViewModel, game: Game, enabled: Boolean) {
    var open by remember { mutableStateOf(true) }
    TwoButtons("Igazolok", { open = true }, "Kör vége", { vm.act(Rules::done) }, enabled)
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Átigazolás") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vétel: 3 M, +1 erő. Eladás: 2 M. A pénzed: ${money(game.current.money)}", fontSize = 13.sp)
                game.clubsOf(game.turn).sortedByDescending { game.power(it) }.forEach { club ->
                    Text("${club.name}, erő +${game.power(club)}", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffNames.forEachIndexed { role, name ->
                            val has = role in game.staffOf(club.code)
                            Choice(
                                has,
                                {
                                    vm.act {
                                        if (has) Rules.release(it, club.code, role) else Rules.hire(it, club.code, role)
                                    }
                                },
                                Modifier.weight(1f),
                                enabled && (has || game.current.money >= million(3))
                            ) {
                                Text(name, fontSize = 13.sp)
                                Text(if (has) "Eladom" else "Veszem", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false; vm.act(Rules::done) }, enabled = enabled) { Text("Kész") } }
    )
}

@Composable
private fun DerbyButtons(vm: GameViewModel, game: Game, enabled: Boolean) {
    var rival by remember { mutableStateOf<Int?>(null) }
    Text("Rangadó! Kit hívsz ki?", fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        game.rivals().forEach { i ->
            GoldButton({ rival = i }, Modifier.weight(1f), enabled) {
                Text(game.players[i].name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    rival?.let { chosen ->
        ClubPicker("Melyik klubod játsszon?", game, game.turn, { rival = null }) { code ->
            rival = null
            vm.act { Rules.challenge(it, code, chosen) }
        }
    }
}

@Composable
private fun ClubPicker(title: String, game: Game, player: Int, onClose: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                game.clubsOf(player).sortedByDescending { game.power(it) }.forEach { club ->
                    LineButton({ onPick(club.code) }, Modifier.fillMaxWidth()) {
                        Text(club.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text("Erő +${game.derbyPower(club, player)}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Mégse") } }
    )
}

/** Előbb egyenként felfordulnak a titkos küldetések, csak utána jön a sorrend. */
@Composable
private fun Results(vm: GameViewModel, game: Game) {
    val missions = game.report?.missions.orEmpty()
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(600)
        while (shown <= missions.size) {
            shown++
            delay(1_700)
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        if (shown <= missions.size) {
            GoldText("Titkos küldetések…", 20.sp)
            Spacer(Modifier.height(6.dp))
            missions.take(shown).forEach { MissionRow(game, it) }
            TextButton(onClick = { shown = missions.size + 1 }) { Text("Ugrás a végeredményre") }
            return@Panel
        }
        val ranking = game.ranking()
        GoldText("${game.players[ranking.first()].name} nyert!", 22.sp)
        Text(game.winReason(), fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier.heightIn(max = 270.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val best = game.worth(ranking.first()).coerceAtLeast(1)
            ranking.forEachIndexed { place, index -> ResultRow(game, place, index, best) }
            missions.forEach { MissionRow(game, it) }
            game.players.maxBy { it.tickets }.takeIf { it.tickets > 0 }?.let {
                Text("Legtöbb jegybevétel: ${it.name}, ${money(it.tickets)}", fontSize = 12.sp)
            }
            game.income.maxByOrNull { it.value }?.let { (code, sum) ->
                Text("Legjobb klub: ${Board.clubs.getValue(code).name}, ${money(sum)}", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton({ vm.close(forget = true) }, Modifier.weight(1f)) { Text("Kilépés") }
            if (vm.isHost) GoldButton(vm::again, Modifier.weight(1.4f), !vm.busy) {
                Text("Új játék", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ResultRow(game: Game, place: Int, index: Int, best: Int) {
    val p = game.players[index]
    val parts = listOf(
        Color(0xFFF0CC6A) to p.money,
        Color(0xFF4C9DF5) to game.clubsWorth(index),
        Color(0xFF4CC468) to game.upgradesWorth(index),
        Color(0xFFA47BFF) to p.bonus
    )
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${place + 1}.", Modifier.width(24.dp), fontWeight = FontWeight.Bold)
            Image(painterResource(pawnImages[p.pawn]), null, Modifier.height(28.dp))
            Spacer(Modifier.width(8.dp))
            Text(p.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(money(game.worth(index)), fontWeight = FontWeight.Bold)
        }
        // A sávok a győztes birodalmához mérve látszanak
        val total = maxOf(best, parts.sumOf { it.second })
        Row(Modifier.fillMaxWidth().height(9.dp)) {
            parts.filter { it.second > 0 }.forEach { (color, value) ->
                Box(Modifier.weight(value.toFloat()).fillMaxHeight().background(color))
            }
            val rest = total - parts.sumOf { it.second }
            if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
        }
        val text = buildString {
            append("Pénz ${money(p.money)} · Klubok ${money(game.clubsWorth(index))}")
            append(" · Fejlesztés ${money(game.upgradesWorth(index))}")
            if (p.bonus > 0) append(" · Küldetés ${money(p.bonus)}")
            if (game.debt(index) > 0) append(" · Kölcsön ${money(-game.debt(index))}")
        }
        Text(text, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun MissionRow(game: Game, result: MissionResult) {
    val rounds = game.settings.rounds
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row {
            Text(
                "${game.players[result.player].name}: ${result.mission.title}",
                Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
            Text(
                if (result.done) "+${money(result.reward)}" else "Nem sikerült",
                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (result.done) Color(0xFF7EE08F) else Color(0xFFFF9A76)
            )
        }
        Text(
            "${result.mission.describe(rounds)} (${result.progress}/${result.mission.target(rounds)})",
            fontSize = 11.sp, lineHeight = 15.sp
        )
    }
}

@Composable
private fun MissionDialog(game: Game, index: Int, onClose: () -> Unit) {
    val mission = game.players[index].mission ?: return onClose()
    val rounds = game.settings.rounds
    val progress = mission.progress(game, index)
    val target = mission.target(rounds)
    AlertDialog(
        onDismissRequest = onClose,
        title = { GoldText("Titkos küldetésed", 20.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(mission.title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(mission.describe(rounds) + ".")
                LinearProgressIndicator(
                    progress = { (progress.toFloat() / target).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Line("Most", "$progress / $target" + if (progress >= target) ", megvan!" else "", true)
                Line(mission.difficulty.label, "Jutalom: ${mission.difficulty.reward} M")
                Text("Csak te látod. A végén derül ki a többieknek.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Rendben") } }
    )
}

@Composable
private fun SeasonDialog(game: Game, report: SeasonReport, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { GoldText("${report.season}. szezon vége", 20.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                report.ranking.forEachIndexed { place, index ->
                    val prize = seasonPrizes.getOrNull(place)
                    Line("${place + 1}. ${game.players[index].name}", if (prize != null) "+$prize M" else "")
                }
                Spacer(Modifier.height(4.dp))
                report.missions.forEach { MissionRow(game, it) }
                Text("Új szezon, új titkos küldetés! Újra lehet kölcsönt kapni.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Tovább") } }
    )
}

@Composable
private fun PauseOverlay(vm: GameViewModel, game: Game, onLeave: () -> Unit) {
    // Elnyeli az érintéseket, hogy szünetben ne lehessen a táblát nyomkodni
    Box(
        Modifier.fillMaxSize().background(Color(0xD9000000)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Panel(Modifier.padding(24.dp).fillMaxWidth()) {
            GoldText("Szünet", 26.sp)
            Text("${game.pausedBy} kérte. A játék el van mentve, másnap is innen folytatódik.")
            Spacer(Modifier.height(10.dp))
            game.players.filter { it.bot == null }.forEach { p ->
                val here = p.id in vm.online
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(pawnImages[p.pawn]), null, Modifier.height(30.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(p.name, Modifier.weight(1f))
                    Text(
                        if (here) "Itt van" else "Még nincs itt", fontSize = 13.sp,
                        color = if (here) Color(0xFF7EE08F) else Color(0xFFFF9A76)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldButton(vm::resume, Modifier.fillMaxWidth(), !vm.busy) {
                Text("Folytatjuk!", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            LineButton(onLeave, Modifier.fillMaxWidth()) { Text("Kilépés, később folytatom") }
        }
    }
}

/** Nem fogja meg az érintéseket, így közben is lehet nyomni a gombokat. */
@Composable
private fun BannerOverlay(banner: Banner) {
    val pulse = rememberInfiniteTransition(label = "villanás")
    val alpha by pulse.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(300), RepeatMode.Reverse), label = "villanás"
    )
    val color = if (banner == Banner.START) Color(0xFFF0CC6A) else Color(0xFFFF7A52)
    Box(
        Modifier.fillMaxSize().border(8.dp, color.copy(alpha = alpha)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF017130D), shape = RoundedCornerShape(20.dp), border = BorderStroke(2.dp, color)
        ) {
            GoldText(
                if (banner == Banner.START) "Kezdődik a meccs!" else "Te jössz!", 28.sp,
                Modifier.padding(horizontal = 26.dp, vertical = 18.dp)
            )
        }
    }
}

@Composable
private fun FieldDialog(game: Game, field: Field, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(field.name) },
        text = {
            val group = field.group
            if (group == null) {
                Text(field.info)
            } else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(color = group.color, contentColor = Color.White, shape = RoundedCornerShape(8.dp)) {
                    Text(group.label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), fontWeight = FontWeight.Bold)
                }
                val owner = game.owners[field.code]
                Text(if (owner == null) "Szabad klub" else "Tulajdonos: ${game.players[owner].name}")
                Line("Ár", money(million(group.price)))
                Line("Fejlesztés szintenként", money(upgradePrice(field)))
                levelNames.forEachIndexed { level, name ->
                    val now = owner != null && game.level(field.code) == level
                    Line("Jegy: $name" + if (now) " (most)" else "", money(ticket(field, level)), now)
                }
                Line("Erő", "+${game.power(field)}")
                val staff = game.staffOf(field.code)
                if (staff.isNotEmpty()) Line("Igazolt", staff.sorted().joinToString { staffNames[it] })
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Bezárás") } }
    )
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), fontWeight = weight)
        Text(value, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
}

@Composable
private fun PlayerDialog(game: Game, index: Int, onClose: () -> Unit) {
    val p = game.players[index]
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(p.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Line("Pénz", money(p.money))
                if (game.debt(index) > 0) Line("Kölcsön", money(-game.debt(index)))
                Line("A birodalom értéke", money(game.worth(index)), true)
                if (p.vars > 0) Line("Videóbíró", "${p.vars} db")
                if (p.fullHouse) Text("Telt ház: a következő jegybevétele dupla.")
                if (p.derbyBonus) Text("A következő rangadóján +2 erő.")
                if (p.missesTurn) Text("A következő körből kimarad.")
                Spacer(Modifier.height(6.dp))
                val clubs = game.clubsOf(index).sortedByDescending { game.value(it) }
                if (clubs.isEmpty()) Text("Még nincs klubja.")
                clubs.forEach { Line(it.name, levelNames[game.level(it.code)]) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Bezárás") } }
    )
}

@Composable
private fun MenuDialog(vm: GameViewModel, room: Room, onLeave: () -> Unit, onClose: () -> Unit) {
    val away = vm.me?.away == true
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Szoba: ${room.code}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LineButton({ vm.setAway(!away); onClose() }, Modifier.fillMaxWidth(), !vm.busy) {
                    Text(if (away) "Visszaveszem a játékot" else "Játssz helyettem")
                }
                LineButton({ vm.pause(); onClose() }, Modifier.fillMaxWidth(), !vm.busy) {
                    Text("Szünet és mentés")
                }
                SignalSwitches(vm)
                if (vm.isHost) SettingsEditor(room.game.settings, !vm.busy) { s -> vm.edit { it.copy(settings = s) } }
                Text("Kinézet", fontWeight = FontWeight.Bold)
                LookPicker(vm)
                LineButton(onLeave, Modifier.fillMaxWidth()) { Text("Kilépés") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Bezárás") } }
    )
}
