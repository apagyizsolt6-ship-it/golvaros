package hu.csalad.golvaros.ui

import androidx.activity.compose.BackHandler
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
            Controls(vm, game, arrived == seq) { menu = true }
        }
        Spacer(Modifier.height(6.dp))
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
private fun Controls(vm: GameViewModel, game: Game, ready: Boolean, onMenu: () -> Unit) {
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

@Composable
private fun Results(vm: GameViewModel, game: Game) {
    Panel(Modifier.fillMaxWidth()) {
        val ranking = game.ranking()
        GoldText("${game.players[ranking.first()].name} nyert!", 22.sp)
        Spacer(Modifier.height(4.dp))
        ranking.forEachIndexed { place, index ->
            val p = game.players[index]
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${place + 1}.", Modifier.width(26.dp), fontWeight = FontWeight.Bold)
                Image(painterResource(pawnImages[p.pawn]), null, Modifier.height(30.dp))
                Spacer(Modifier.width(8.dp))
                Text(p.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(money(game.worth(index)), fontWeight = FontWeight.Bold)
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
                if (p.loan) Line("Kölcsön", money(-million(25)))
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
                if (vm.isHost) SettingsEditor(room.game.settings, !vm.busy) { s -> vm.edit { it.copy(settings = s) } }
                Text("Kinézet", fontWeight = FontWeight.Bold)
                LookPicker(vm)
                LineButton(onLeave, Modifier.fillMaxWidth()) { Text("Kilépés") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Bezárás") } }
    )
}
