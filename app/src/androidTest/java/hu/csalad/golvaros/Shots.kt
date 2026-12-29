package hu.csalad.golvaros

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import hu.csalad.golvaros.game.*
import hu.csalad.golvaros.net.Room
import hu.csalad.golvaros.ui.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class Shots {
    private fun shot(name: String, wait: Long) {
        Thread.sleep(wait)
        val i = InstrumentationRegistry.getInstrumentation()
        val f = File(i.targetContext.getExternalFilesDir(null), "$name.png")
        f.outputStream().use { i.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
    @Test fun all() {
        val people = listOf(Player("a", "Zsolt", 0, color = 18, quest = Quest.EPITES, money = 700), Player("b", "Niki", 1, color = 20, ring = 1, pos = 11, quest = Quest.JEGY), Player("c", "Máté", 2, color = 22, ring = 1, pos = 4, quest = Quest.DERBI), Player("d", "Réka", 3, color = 28, ring = 2, pos = 9, quest = Quest.KORUTAZO))
        val levels = mapOf("FTC" to 14, "UTE" to 8, "HON" to 2, "BAR" to 5, "AJA" to 11, "MIL" to 6, "RMA" to 9, "CHE" to 3)
        val base = Game(phase = Phase.UPGRADE, players = people, owners = levels.keys.mapIndexed { i, c -> c to i % 4 }.toMap(), levels = levels, stars = mapOf("BAR" to 0), settings = Settings(45, quest = true, pick = QuestPick.FIVE), round = 12, dice = listOf(3, 4), edition = EDITION, log = listOf("Zsolt dobott: 3 + 4 = 7, ide ért: Juventus."))
        fun at(code: String) = Board.cellOf(code).let { c -> base.copy(phase = Phase.BUY, players = people.mapIndexed { i, p -> if (i == 0) p.copy(ring = c / 100, pos = c % 100) else p }) }
        val derby = Derby("FTC", 1, "UTE", star = 0, eternal = true, prize = ETERNAL_REWARD)
        val m = Match(1, listOf(Scene(12, Beat.GOAL, true, true), Scene(40, Beat.SAVE, false), Scene(80, Beat.CARD, true)))
        val hue = Board.clubs.values.groupBy { it.hue }.values.first { it.size >= 3 }
        val third = at(hue[2].code!!).let { g -> g.copy(owners = g.owners - hue[2].code!! + (hue[0].code!! to 0) + (hue[1].code!! to 0)) }
        val states = listOf(
            Rules.start(base.copy(phase = Phase.LOBBY), Random(1)).let { g -> g.copy(players = g.players.sortedBy { it.id }) },
            at("JUV").copy(race = Race.AWAY), third,
            base.copy(phase = Phase.DERBY_REPLY, turn = 1, derby = Derby("UTE", 0), players = people.mapIndexed { i, p -> if (i == 0) p.copy(used = setOf("FTC")) else p }),
            base.copy(phase = Phase.OVER, winner = 0, goals = mapOf("BAR:0" to 4, "FTC:1" to 2), dearest = Dearest("BAR", 3, 192), players = people.mapIndexed { i, p -> p.copy(derbies = i + 2) }),
            base.copy(phase = Phase.LOBBY)
        )
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var vm: GameViewModel
        var step by mutableStateOf(-1)
        fun set(name: String, type: Class<*>, value: Any) = GameViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, value)
        scenario.onActivity {
            vm = GameViewModel(app)
            set("setUid", String::class.java, "a")
            it.setContent { GolvarosTheme(Look.ARANY) { Backdrop {
                if (step in states.indices) key(step) { set("setRoom", Room::class.java, Room("ABC234", "a", listOf("a", "b", "c", "d"), step.toLong(), states[step])); GolvarosRoot(vm) }
                if (step == 6) QuestDialog(vm, base, 0) {}
                if (step == 7) MatchOverlay(base, derby.copy(match = m), m, "+60 M")
                if (step == 8) WheelOverlay(Wheel(1, 0, Prize.HIRE), "Zsolt")
            } } }
        }
        Thread.sleep(4000)
        for ((i, w) in listOf(0 to 4000L, 1 to 4000L, 2 to 3000L, 3 to 3000L, 4 to 6000L, 5 to 3000L, 6 to 3000L, 7 to 7000L, 8 to 4200L)) { scenario.onActivity { step = i }; shot("$i", w) }
    }
}
