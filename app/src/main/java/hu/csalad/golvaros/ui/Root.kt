package hu.csalad.golvaros.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import hu.csalad.golvaros.BuildConfig
import hu.csalad.golvaros.GameViewModel
import hu.csalad.golvaros.game.BotLevel
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.SEASON
import hu.csalad.golvaros.game.Settings
import hu.csalad.golvaros.game.pawnNames
import hu.csalad.golvaros.game.roundChoices
import hu.csalad.golvaros.net.Room
import hu.csalad.golvaros.update.UpdateDialog
import hu.csalad.golvaros.update.UpdateViewModel

@Composable
fun UpdateHost() = UpdateDialog(viewModel<UpdateViewModel>())

@Composable
fun GolvarosRoot(vm: GameViewModel) {
    Backdrop {
        val room = vm.room
        when {
            room == null -> HomeScreen(vm)
            room.game.phase == Phase.LOBBY -> LobbyScreen(vm, room)
            else -> GameScreen(vm, room)
        }
    }
    vm.message?.let { text ->
        AlertDialog(
            onDismissRequest = { vm.message = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { vm.message = null }) { Text("Rendben") } }
        )
    }
}

@Composable
private fun HomeScreen(vm: GameViewModel) {
    val updates = viewModel<UpdateViewModel>()
    var code by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        GoldText("GÓLVÁROS", 42.sp, spacing = 2.sp)
        Text("Focis társasjáték 2–4 játékosnak", color = LocalLook.current.text)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pawnImages.forEach { Image(painterResource(it), null, Modifier.height(84.dp)) }
        }

        Panel(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = vm.name,
                onValueChange = vm::rename,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("A neved") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            )
            Spacer(Modifier.height(12.dp))
            GoldButton(vm::createRoom, Modifier.fillMaxWidth(), enabled = !vm.busy) {
                Text(if (vm.busy) "Egy pillanat…" else "Új szoba nyitása", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(8) },
                    modifier = Modifier.weight(1f),
                    label = { Text("Szobakód") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false
                    )
                )
                Spacer(Modifier.width(10.dp))
                LineButton({ vm.joinRoom(code) }, enabled = !vm.busy) { Text("Belépés") }
            }
            vm.lastRoom?.let { last ->
                Spacer(Modifier.height(10.dp))
                LineButton({ vm.joinRoom(last) }, Modifier.fillMaxWidth(), enabled = !vm.busy) {
                    Text("Folytatás: $last szoba")
                }
            }
        }

        Panel(Modifier.fillMaxWidth()) {
            Text("Kinézet", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LookPicker(vm)
            Spacer(Modifier.height(8.dp))
            SignalSwitches(vm)
        }
        TextButton(onClick = updates::checkManually) {
            Text("Verzió: ${BuildConfig.VERSION_NAME} · Frissítés keresése")
        }
    }
}

@Composable
fun LookPicker(vm: GameViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Look.entries.forEach { look ->
            Choice(vm.look == look, { vm.choose(look) }, Modifier.weight(1f)) {
                Image(painterResource(look.board), null, Modifier.height(84.dp))
                Text(look.label, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
fun Choice(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val look = LocalLook.current
    Surface(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) look.line.copy(alpha = 0.25f) else Color.Transparent,
        contentColor = look.text,
        border = BorderStroke(if (selected) 2.dp else 1.dp, look.line.copy(alpha = if (selected) 1f else 0.35f))
    ) {
        Column(
            Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) { content() }
    }
}

@Composable
private fun LobbyScreen(vm: GameViewModel, room: Room) {
    val context = LocalContext.current
    val game = room.game
    BackHandler { vm.leaveLobby() }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Szobakód", color = LocalLook.current.text)
        GoldText(room.code, 44.sp, spacing = 6.sp)
        LineButton({
            val text = "Játsszunk Gólvárost! A szobakód: ${room.code}\n" +
                "Az app: https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest"
            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                    "Meghívó küldése"
                )
            )
        }) { Text("Meghívó küldése") }

        Panel(Modifier.fillMaxWidth()) {
            Text("Játékosok (${game.players.size}/4)", fontWeight = FontWeight.Bold)
            game.players.forEach { player ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(pawnImages[player.pawn]), pawnNames[player.pawn], Modifier.height(48.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(player.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val role = when {
                            player.bot != null -> "Gépi játékos, ${player.bot.label.lowercase()}"
                            player.id == room.host -> "A szoba nyitója"
                            else -> pawnNames[player.pawn]
                        }
                        Text(role, fontSize = 12.sp)
                    }
                    if (player.bot != null) {
                        Image(painterResource(player.bot.image), null, Modifier.size(36.dp))
                        if (vm.isHost) TextButton(
                            onClick = { vm.edit { g -> g.copy(players = g.players.filter { it.id != player.id }) } }
                        ) { Text("Törlés") }
                    }
                }
            }
        }

        Panel(Modifier.fillMaxWidth()) {
            Text("A bábud", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pawnImages.forEachIndexed { pawn, image ->
                    val owner = game.players.firstOrNull { it.pawn == pawn }
                    val mine = owner?.id == vm.uid
                    Choice(mine, {
                        vm.edit { g ->
                            if (g.players.any { it.pawn == pawn }) g
                            else g.copy(players = g.players.map { if (it.id == vm.uid) it.copy(pawn = pawn) else it })
                        }
                    }, Modifier.weight(1f), enabled = owner == null && !vm.busy) {
                        Image(
                            painterResource(image), pawnNames[pawn], Modifier.height(60.dp),
                            alpha = if (owner == null || mine) 1f else 0.3f
                        )
                    }
                }
            }
        }

        if (vm.isHost) {
            if (game.players.size < 4) Panel(Modifier.fillMaxWidth()) {
                Text("Gépi játékos hozzáadása", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                BotPicker(null, !vm.busy, vm::addBot)
            }
            Panel(Modifier.fillMaxWidth()) {
                Text("A játék hossza", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                roundChoices.chunked(3).forEach { row ->
                    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (rounds, label) ->
                            Choice(game.settings.rounds == rounds, {
                                vm.edit { it.copy(settings = it.settings.copy(rounds = rounds)) }
                            }, Modifier.weight(1f), !vm.busy) {
                                Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("$rounds kör", fontSize = 13.sp)
                            }
                        }
                    }
                }
                if (game.settings.rounds > SEASON) {
                    Text("50 körönként szezonzárás: díjak, új küldetés és új kölcsönlehetőség.", fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                SettingsEditor(game.settings, !vm.busy) { s -> vm.edit { it.copy(settings = s) } }
            }
            GoldButton(vm::start, Modifier.fillMaxWidth(), enabled = !vm.busy && game.players.size >= 2) {
                Text(
                    if (game.players.size < 2) "Legalább 2 játékos kell" else "Kezdődjön a meccs!",
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Text("A játék hossza: ${game.settings.rounds} kör", color = LocalLook.current.text)
            Text("Várjuk, hogy a szoba nyitója elindítsa a játékot…", textAlign = TextAlign.Center,
                color = LocalLook.current.text)
        }
        TextButton(onClick = vm::leaveLobby, enabled = !vm.busy) {
            Text(if (vm.isHost) "Szoba bezárása" else "Kilépés a szobából")
        }
    }
}

@Composable
fun BotPicker(selected: BotLevel?, enabled: Boolean, onPick: (BotLevel) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BotLevel.entries.forEach { level ->
            Choice(selected == level, { onPick(level) }, Modifier.weight(1f), enabled) {
                Image(painterResource(level.image), null, Modifier.size(48.dp))
                Text(level.label, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun SettingsEditor(settings: Settings, enabled: Boolean, onChange: (Settings) -> Unit) {
    SwitchRow("Időzítő (60 másodperc)", settings.timer, enabled) { onChange(settings.copy(timer = it)) }
    SwitchRow("A gép helyettesíti a hiányzót", settings.substitute, enabled) {
        onChange(settings.copy(substitute = it))
    }
    Spacer(Modifier.height(8.dp))
    Text("A helyettes szintje", fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    BotPicker(settings.substituteLevel, enabled) { onChange(settings.copy(substituteLevel = it)) }
}

@Composable
fun SignalSwitches(vm: GameViewModel) {
    SwitchRow("Hang (sípszó)", vm.sound, true, vm::useSound)
    SwitchRow("Rezgés", vm.vibration, true, vm::useVibration)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Switch(checked, onChange, enabled = enabled)
    }
}
