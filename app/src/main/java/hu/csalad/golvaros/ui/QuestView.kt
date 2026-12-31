package hu.csalad.golvaros.ui

import androidx.compose.material3.OutlinedTextField
import hu.csalad.golvaros.Spoken
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.input.pointer.pointerInput
import hu.csalad.golvaros.game.Quest
import hu.csalad.golvaros.game.QuestPick
import hu.csalad.golvaros.game.ARENA
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.HUE_LIMIT
import hu.csalad.golvaros.game.TASK_REWARD
import hu.csalad.golvaros.game.ringNames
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
import hu.csalad.golvaros.Narrator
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
                if (game.playing) quest.hint(game, index)?.let { hint ->
                    Surface(color = Color(0xFF3A2F14), contentColor = Color.White, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Color(0xFFF0CC6A))) {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            Text("💡 Következő jó lépésed", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFFFE594))
                            Text(hint, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                }
                RoutePlan(game, index)
                Text("Egy színből legfeljebb $HUE_LIMIT klub számít. Minden először teljesített feladat $TASK_REWARD milliót ér.", fontSize = 12.sp, lineHeight = 17.sp)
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
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Rendben") } }
    )
}

/** Útiterv: a három kör, pipával ott, ahol már van klubja, és hogy éppen melyiken jár. */
@Composable
private fun RoutePlan(game: Game, index: Int) {
    Text("🧭 Útiterv", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFFFE594))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ringNames.forEachIndexed { ring, name ->
            val own = game.clubsOf(index).filter { Board.ringOf(it.code) == ring }
            val arenas = own.count { game.level(it.code) >= ARENA }
            val here = game.players[index].ring == ring
            Surface(
                Modifier.weight(1f), color = if (own.isNotEmpty()) Color(0xFF173D22) else Color(0xFF17130C), contentColor = Color.White,
                shape = RoundedCornerShape(12.dp), border = BorderStroke(if (here) 2.dp else 1.dp, if (here) Color(0xFFF0CC6A) else Color(0x66FFFFFF))
            ) {
                Column(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text((if (own.isNotEmpty()) "✅ " else "") + name.replaceFirstChar { it.uppercase() }, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("${own.size} klub", fontSize = 12.sp)
                    Text("$arenas aréna", fontSize = 12.sp)
                    Text(if (here) "itt jársz" else "${game.stepsToRing(index, ring)} mező", fontSize = 11.sp, color = Color(0xFFCFC8B4))
                }
            }
        }
    }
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
                    fontSize = if (bars) 15.sp else 12.sp, lineHeight = if (bars) 20.sp else 16.sp, fontWeight = FontWeight.Bold,
                    color = if (done) Done else Color.Unspecified
                )
            }
            if (bars) LinearProgressIndicator(
                progress = { (progress.toFloat() / target).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp), color = if (done) Done else Color(0xFFF0CC6A)
            )
        }
    }
}

/** Titkos küldetés választása a játék elején; a kijelölt lap kinyílik, és külön kell véglegesíteni. */
@Composable
fun QuestPicker(vm: GameViewModel, game: Game) {
    val me = vm.me ?: return
    var chosen by remember { mutableStateOf<Quest?>(null) }
    Box(Modifier.fillMaxSize().background(Color(0xF20B0907)).pointerInput(Unit) { detectTapGestures { } }) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GoldText("Válassz küldetést!", 26.sp)
            Text(
                if (game.settings.pick == QuestPick.FIVE) "Ezt az öt lapot csak te kaptad. Egyet tarts meg, a többiek nem látják."
                else "Mind a 20 közül választhatsz. A többiek nem látják, melyiket viszed.",
                color = Color.White, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                me.offers.forEach { quest ->
                    val open = quest == chosen
                    Surface(
                        Modifier.fillMaxWidth().clickable { chosen = quest },
                        color = if (open) Color(0xFF3A2F14) else Color(0xFF17130C), contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp), border = BorderStroke(if (open) 3.dp else 1.dp, Color(0xFFF0CC6A))
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(quest.title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFFFFE594))
                            quest.tasks.forEach { Text("• ${it.describe(game)}", fontSize = 13.sp, lineHeight = 19.sp) }
                            if (open) Text("💡 ${quest.tip}", Modifier.padding(top = 6.dp), fontSize = 12.sp, lineHeight = 17.sp, color = Color(0xFFCFC8B4))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            GoldButton({ chosen?.let { vm.choose(it) } }, Modifier.fillMaxWidth(), !vm.busy && chosen != null) {
                Text(chosen?.let { "Ezt választom: ${it.title}" } ?: "Koppints egy lapra", fontWeight = FontWeight.Bold)
            }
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
    Text("Ki kommentáljon?", fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Narrator.entries.forEach { narrator ->
            Choice(vm.narrator == narrator, { vm.useNarrator(narrator) }, Modifier.weight(1f)) {
                Text(narrator.label, Modifier.padding(vertical = 4.dp), fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
    val phone = vm.narrator == Narrator.WOMAN
    var spelling by remember { mutableStateOf(false) }
    if (spelling) SpokenDialog(vm) { spelling = false }
    if (phone && vm.voiceState == VoiceState.READY) TextButton(onClick = { spelling = true }) { Text("Kiejtés: rosszul mond valamit?") }
    if (!phone || vm.voiceState == VoiceState.READY) Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = vm::tryVoice) { Text("Meghallgatom") }
        if (phone && vm.voiceCount > 1) TextButton(onClick = vm::nextVoice) {
            Text("Másik hang (${vm.voice.mod(vm.voiceCount) + 1}/${vm.voiceCount})")
        }
    } else Text(
        when (vm.voiceState) {
            VoiceState.NO_HUNGARIAN -> "Ezen a telefonon nincs magyar hang. A telefon beállításaiban a szövegfelolvasásnál töltsd le a magyart, vagy válaszd Imrét."
            VoiceState.FAILED -> "Ezen a telefonon nem működik a felolvasó, válaszd Imrét."
            else -> "A hang betöltése…"
        },
        fontSize = 13.sp, lineHeight = 18.sp
    )
}

/** A női hang kiejtése: minden szónál több leírás próbálható ki, vagy saját is beírható. */
@Composable
private fun SpokenDialog(vm: GameViewModel, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Kiejtés") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Koppints egy gombra, és meghallod. Amelyiket utoljára választod, az marad.", fontSize = 13.sp, lineHeight = 18.sp)
                Spoken.entries.forEach { word ->
                    val now = vm.spoken.getValue(word)
                    Spacer(Modifier.height(12.dp))
                    Text(word.label, fontWeight = FontWeight.Bold)
                    word.ways.chunked(3).forEach { row ->
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { way ->
                                Choice(now == way, { vm.useSpoken(word, way) }, Modifier.weight(1f)) {
                                    Text("${word.ways.indexOf(way) + 1}. $way", Modifier.padding(vertical = 6.dp), fontSize = 13.sp, maxLines = 1)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    var own by remember { mutableStateOf(now.takeIf { it !in word.ways }.orEmpty()) }
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            own, { own = it.take(24) }, Modifier.weight(1f), singleLine = true,
                            label = { Text("Saját leírás", fontSize = 12.sp) }
                        )
                        TextButton(onClick = { vm.useSpoken(word, own.trim()) }, enabled = own.isNotBlank()) { Text("Ez legyen") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Kész") } }
    )
}
