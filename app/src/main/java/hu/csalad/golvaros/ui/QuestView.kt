package hu.csalad.golvaros.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.GameViewModel
import hu.csalad.golvaros.Depth
import hu.csalad.golvaros.Talk
import hu.csalad.golvaros.VoiceState
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Rules
import hu.csalad.golvaros.game.SWAP_PRICE
import hu.csalad.golvaros.game.SWAP_UNTIL
import kotlin.random.Random

private val Done = Color(0xFF7EE08F)

/** A nagy küldetés a négy feladatával. */
@Composable
fun QuestDialog(vm: GameViewModel, game: Game, index: Int, onClose: () -> Unit) {
    val quest = game.players[index].quest ?: return onClose()
    var asking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { GoldText(quest.title, 24.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ha elsőként teljesíted mind a négy feladatot, azonnal nyersz.", fontSize = 13.sp)
                QuestTasks(game, index, bars = true)
                Text(
                    "Csak te látod. Ha eladsz egy klubot, a hozzá kötött feladat újra megnyílhat, a győzelmek és a bevétel megmaradnak.",
                    fontSize = 12.sp, lineHeight = 17.sp
                )
                if (vm.myTurn && game.canSwap) {
                    if (!asking) LineButton({ asking = true }, Modifier.fillMaxWidth(), !vm.busy) {
                        Text("Másik küldetést kérek ($SWAP_PRICE M)")
                    } else Column {
                        Text("Biztosan? Csak egyszer lehet, a $SWAP_UNTIL. körig.", fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LineButton({ asking = false }, Modifier.weight(1f)) { Text("Nem") }
                            GoldButton({ onClose(); vm.act { Rules.swapQuest(it, Random.Default) } }, Modifier.weight(1f), !vm.busy) {
                                Text("Csere", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                EntryInfo(game, index)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Rendben") } }
    )
}

@Composable
fun QuestTasks(game: Game, index: Int, bars: Boolean) {
    val quest = game.players[index].quest ?: return
    quest.tasks.forEach { task ->
        val progress = task.progress(game, index)
        val target = task.target(game)
        val done = progress >= target
        Column(Modifier.fillMaxWidth()) {
            Row {
                Text(
                    task.describe(game), Modifier.weight(1f), fontSize = if (bars) 15.sp else 12.sp,
                    lineHeight = if (bars) 20.sp else 16.sp, color = if (done) Done else Color.Unspecified
                )
                Text(
                    if (done) "Kész" else "$progress / $target", Modifier.padding(start = 8.dp),
                    fontSize = if (bars) 15.sp else 12.sp, fontWeight = FontWeight.Bold, color = if (done) Done else Color.Unspecified
                )
            }
            if (bars) LinearProgressIndicator(
                progress = { (progress.toFloat() / target).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp), color = if (done) Done else Color(0xFFF0CC6A)
            )
        }
    }
}

/** Kinek a telefonja legyen a hangszóró. */
@Composable
fun SpeakerPicker(game: Game, enabled: Boolean, onPick: (String?) -> Unit) {
    Text("Melyik telefon kommentáljon?", fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    val people = game.players.filter { it.bot == null }.map { it.id to it.name } + (null to "Mindenkié")
    people.chunked(2).forEach { row ->
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (id, name) ->
                Choice(game.settings.speaker == id, { onPick(id) }, Modifier.weight(1f), enabled) {
                    Text(name, Modifier.padding(vertical = 6.dp), fontSize = 14.sp, maxLines = 1)
                }
            }
        }
    }
}

/** A kommentátor beállításai ezen a telefonon. */
@Composable
fun TalkSettings(vm: GameViewModel) {
    Text("Kommentátor", fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Talk.entries.forEach { talk ->
            Choice(vm.talk == talk, { vm.useTalk(talk) }, Modifier.weight(1f)) {
                Text(talk.label, Modifier.padding(vertical = 4.dp), fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
            }
        }
    }
    if (vm.talk == Talk.OFF) return
    Spacer(Modifier.height(8.dp))
    when (vm.voiceState) {
        VoiceState.READY -> {
            Text("A hangja", fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Depth.entries.forEach { depth ->
                    Choice(vm.depth == depth, { vm.useDepth(depth) }, Modifier.weight(1f)) {
                        Text(depth.label, Modifier.padding(vertical = 4.dp), fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = vm::tryVoice) { Text("Meghallgatom") }
                if (vm.voiceCount > 1) TextButton(onClick = vm::nextVoice) {
                    Text("Másik hang (${vm.voice.mod(vm.voiceCount) + 1}/${vm.voiceCount})")
                }
            }
        }
        VoiceState.NO_HUNGARIAN -> Text(
            "Ezen a telefonon nincs magyar hang. A telefon beállításaiban a szövegfelolvasásnál töltsd le a magyart, addig csak felirat lesz.",
            fontSize = 13.sp, lineHeight = 18.sp
        )
        VoiceState.FAILED -> Text("Ezen a telefonon nem működik a felolvasó, csak felirat lesz.", fontSize = 13.sp)
        VoiceState.STARTING -> Text("A hang betöltése…", fontSize = 13.sp)
    }
}
