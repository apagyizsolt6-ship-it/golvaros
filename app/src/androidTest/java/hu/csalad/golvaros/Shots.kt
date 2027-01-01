package hu.csalad.golvaros

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import hu.csalad.golvaros.game.*
import hu.csalad.golvaros.net.Room
import hu.csalad.golvaros.ui.*
import org.junit.Test
import java.io.File

class Shots {
    private val i = InstrumentationRegistry.getInstrumentation()
    private var number = 10 + (android.os.Process.myPid() % 1000) * 100
    private fun shot(name: String, wait: Long) {
        Thread.sleep(wait)
        val f = File(i.targetContext.getExternalFilesDir(null), "${number++}_$name.png")
        f.outputStream().use { (i.uiAutomation.takeScreenshot() ?: return).compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
    private fun press(x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        for (a in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) i.uiAutomation.injectInputEvent(
            MotionEvent.obtain(t, SystemClock.uptimeMillis(), a, x, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }, true)
    }
    private fun tap(text: String) {
        fun find(x: android.view.accessibility.AccessibilityNodeInfo?): android.view.accessibility.AccessibilityNodeInfo? {
            if (x == null) return null
            if (x.text?.toString() == text) return x
            for (k in 0 until x.childCount) find(x.getChild(k))?.let { return it }
            return null
        }
        val n = i.uiAutomation.windows.firstNotNullOfOrNull { find(it.root) } ?: find(i.uiAutomation.rootInActiveWindow)
        if (n == null) { android.util.Log.e("STADION", "nincs: $text"); return }
        val b = Rect().also { n.getBoundsInScreen(it) }
        press(b.exactCenterX(), b.exactCenterY())
    }
    @org.junit.Ignore @Test fun all() {
        i.uiAutomation.serviceInfo = i.uiAutomation.serviceInfo.apply { flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        val people = listOf(Player("a", "Zsolt", 0, color = 18, pos = 9, quest = Quest.EPITES, money = 700), Player("b", "Niki", 1, color = 20, ring = 1, pos = 11, quest = Quest.JEGY, money = 611), Player("c", "Máté", 2, color = 1, ring = 1, pos = 4, quest = Quest.DERBI, money = 1200), Player("d", "Réka", 3, color = 10, ring = 2, pos = 3, quest = Quest.KORUTAZO, money = 900))
        val levels = listOf("FTC", "UTE", "HON", "BAR", "AJA", "MIL", "RMA", "CHE", "PUS", "TOT", "INT", "GAL", "BEN", "PSV", "DEB", "ROM").mapIndexed { i, c -> c to i % 15 }.toMap()
        var g = Game(phase = Phase.ROLL, players = people, owners = levels.keys.mapIndexed { i, c -> c to i % 4 }.toMap(), levels = levels, stars = mapOf("BAR" to 0, "TOT" to 1), settings = Settings(45, quest = true, pick = QuestPick.FIVE), round = 12, dice = listOf(3, 4), rollSeq = 5, move = Move(4, 3, listOf(203)), edition = EDITION, log = listOf("Zsolt dobott: 3 + 4 = 7, ide ért: Juventus."))
        val app = i.targetContext.applicationContext as Application
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var vm: GameViewModel
        var rev = 1L
        fun call(name: String, type: Class<*>, value: Any) = GameViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, value)
        fun go(next: Game) { g = next; scenario.onActivity { call("received", Room::class.java, Room("ABC234", "a", listOf("a", "b", "c", "d"), rev++, g)) } }
        scenario.onActivity {
            vm = GameViewModel(app)
            call("setUid", String::class.java, "a")
            it.setContent { GolvarosTheme(vm.shownLook) { Backdrop { GolvarosRoot(vm) } } }
        }
        go(g)
        Thread.sleep(9000)
        BoardStyle.entries.forEach { s -> scenario.onActivity { vm.choose(s) }; shot(s.name, 1800) }
        scenario.onActivity { vm.choose(BoardStyle.LELATO); vm.choose(Look.KRISTALY) }
        shot("kristaly", 1800)
        scenario.onActivity { vm.choose(Look.ARANY) }
        Thread.sleep(1500)
        // lépés, majd vásárlás
        fun walk(who: Int, n: Int, then: (Game) -> Game) { val p = g.players[who]; val path = (1..n).map { Board.cell(p.ring, (p.pos + it) % Board.ring(p.ring).size) }
            go(then(g.copy(turn = who, dice = listOf(2, n - 2), rollSeq = g.rollSeq + 1, move = Move(g.move!!.seq + 1, who, path), players = g.players.mapIndexed { k, q -> if (k == who) q.copy(pos = path.last() % 100) else q }))) }
        walk(0, 6) { it.copy(phase = Phase.BUY) }
        shot("kocka", 350); shot("fenyut", 900); shot("erkezes", 2600)
        val code = g.field.code
        go(g.copy(owners = g.owners + (code to 0), phase = Phase.UPGRADE, players = g.players.mapIndexed { k, q -> if (k == 0) q.copy(money = q.money - 40) else q }))
        shot("fordul", 250); shot("tied", 500)
        Thread.sleep(2500)
        go(g.copy(build = Build(3, 0, "UTE", 7), levels = g.levels + ("UTE" to 7)))
        shot("epul", 1300); shot("epult", 2500)
        go(g.copy(build = Build(4, 0, "HON", 5), levels = g.levels + ("HON" to 5)))
        shot("mk1", 1200); shot("mk2", 1200); shot("mk3", 1200); Thread.sleep(3500)
        // jegy
        scenario.onActivity { vm.useFollow(true) }
        walk(1, 5) { it.copy(phase = Phase.ROLL, turn = 2, players = it.players.mapIndexed { k, q -> when (k) { 1 -> q.copy(money = q.money - 60); 2 -> q.copy(money = q.money + 60); else -> q } }) }
        shot("koveti", 1900); shot("jegy", 1300); Thread.sleep(3500)
        scenario.onActivity { vm.useFollow(false) }
        for (m in BoardMode.entries) { tap("Nézet"); Thread.sleep(900); if (m == BoardMode.OWNERS) shot("nezetek", 0); tap(m.label); shot(m.name, if (m == BoardMode.HISTORY) 1500 else 1100); if (m == BoardMode.HISTORY) Thread.sleep(4000) else { press(540f, 1000f); Thread.sleep(600) } }
        tap("Menü"); shot("menu", 1200); tap("Bezárás"); Thread.sleep(900)
        // kerék
        go(g.copy(wheel = Wheel(7, 0, Prize.M100), players = g.players.mapIndexed { k, q -> if (k == 0) q.copy(money = q.money + 200) else q }))
        shot("kerek", 3900); shot("kerekpenz", 1200); Thread.sleep(2500)
        // rangadó
        val m = Match(1, listOf(Scene(12, Beat.GOAL, true, true), Scene(33, Beat.SAVE, false), Scene(40, Beat.GOAL, false), Scene(71, Beat.CARD, true), Scene(80, Beat.GOAL, true)))
        val d = Derby("FTC", 1, "BAR", by = 0, star = 0, match = m, round = true)
        fun derby(x: Derby) = go(g.copy(derby = x, matchSeq = g.matchSeq + 1, players = g.players.mapIndexed { k, q -> if (k == 0) q.copy(money = q.money + 60) else q }, log = g.log + "FTC – BAR 2:1. Zsolt nyert, +30 M!"))
        derby(d)
        shot("este", 1300); shot("berepules", 2200); shot("j1", 4200); shot("j2", 5000); shot("j3", 7000); shot("j4", 7000); shot("vege", 5200)
        Thread.sleep(3000 + d.millis - 31000 + 0); shot("utana", 0)
        Thread.sleep(6000)
        scenario.onActivity { vm.useSolid(false) }
        derby(d.copy(match = m.copy(seq = 2)))
        shot("regi", 9000); Thread.sleep(29000)
        go(g.copy(round = 13, crazy = Crazy.TELT_HAZ)); shot("villam", 60); shot("jelvenyek", 1900); Thread.sleep(5000)
        go(g.copy(players = g.players.mapIndexed { k, q -> if (k == 2) q.copy(near = true) else q })); shot("sziv", 300); Thread.sleep(4500)
        go(g.copy(settings = g.settings.copy(tempo = Tempo.OFF)))
        walk(2, 6) { it.copy(phase = Phase.ROLL) }; shot("ki", 700)
        android.util.Log.e("STADION", "kesz 3d hibas=${DerbyPage.broken} regi=${StadiumPage.broken}")
    }

    private fun ask(page: Any, js: String) {
        val web = page.javaClass.getDeclaredField("web").apply { isAccessible = true }.get(page) as android.webkit.WebView?
        i.runOnMainSync { web?.evaluateJavascript(js) { android.util.Log.e("STADION", "$js -> $it att=${web.isAttachedToWindow} ${web.width}x${web.height} hw=${web.isHardwareAccelerated}") } }
    }
    @org.junit.Ignore @Test fun derby() {
        val people = listOf(Player("a", "Zsolt", 0, color = 18, pos = 9, quest = Quest.EPITES, money = 700), Player("b", "Niki", 1, color = 20, ring = 1, pos = 11, quest = Quest.JEGY, money = 611))
        var g = Game(phase = Phase.ROLL, players = people, owners = mapOf("FTC" to 0, "BAR" to 1, "HON" to 0), levels = mapOf("FTC" to 9, "HON" to 4), settings = Settings(45, quest = true, pick = QuestPick.FIVE), round = 12, edition = EDITION)
        val app = i.targetContext.applicationContext as Application
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var vm: GameViewModel
        var rev = 1L
        fun call(name: String, type: Class<*>, value: Any) = GameViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, value)
        fun go(next: Game) { g = next; scenario.onActivity { call("received", Room::class.java, Room("ABC234", "a", listOf("a", "b"), rev++, g)) } }
        scenario.onActivity { vm = GameViewModel(app); call("setUid", String::class.java, "a"); it.setContent { GolvarosTheme(vm.shownLook) { Backdrop { GolvarosRoot(vm) } } } }
        go(g); Thread.sleep(25000)
        val m = Match(1, listOf(Scene(12, Beat.GOAL, true, true), Scene(33, Beat.SAVE, false), Scene(40, Beat.GOAL, false), Scene(71, Beat.CARD, true), Scene(80, Beat.GOAL, true)))
        for (n in 1..2) {
            i.runOnMainSync { DerbyPage.retry() }
            g = g.copy(levels = mapOf("FTC" to listOf(0, 0, 14, 2, 0)[n - 1]))
            go(g.copy(derby = Derby("FTC", 1, "BAR", by = 0, star = 0, match = m.copy(seq = n), round = true), matchSeq = g.matchSeq + 1))
            Thread.sleep(2300)
            repeat(8) { shot("d$n$it", 1800); ask(DerbyPage, "diag()") }
            Thread.sleep(14000)
        }
    }

    @org.junit.Ignore @Test fun uj() {
        i.uiAutomation.serviceInfo = i.uiAutomation.serviceInfo.apply { flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        val people = listOf(Player("a", "Zsolt", 0, color = 18, pos = 8, quest = Quest.EPITES, money = 700), Player("b", "Niki", 1, color = 20, ring = 1, pos = 11, quest = Quest.JEGY, money = 611), Player("c", "Máté", 2, color = 1, ring = 1, pos = 4, quest = Quest.DERBI, money = 1200), Player("d", "Réka", 3, color = 10, ring = 2, pos = 3, quest = Quest.KORUTAZO, money = 900))
        val levels = listOf("FTC", "UTE", "HON", "BAR", "AJA", "MIL", "RMA", "CHE", "PUS", "TOT", "INT", "GAL", "BEN", "PSV", "DEB", "ROM").mapIndexed { i, c -> c to i % 15 }.toMap()
        var g = Game(phase = Phase.ROLL, players = people, owners = levels.keys.mapIndexed { i, c -> c to i % 4 }.toMap(), levels = levels, stars = mapOf("BAR" to 0, "TOT" to 1), settings = Settings(45, quest = true, pick = QuestPick.FIVE), round = 12, dice = listOf(3, 4), rollSeq = 5, move = Move(4, 3, listOf(203)), edition = EDITION)
        val app = i.targetContext.applicationContext as Application
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var vm: GameViewModel
        var rev = 1L
        fun call(name: String, type: Class<*>, value: Any) = GameViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, value)
        fun go(next: Game) { g = next; scenario.onActivity { call("received", Room::class.java, Room("ABC234", "a", listOf("a", "b", "c", "d"), rev++, g)) } }
        scenario.onActivity { vm = GameViewModel(app); call("setUid", String::class.java, "a"); it.setContent { GolvarosTheme(vm.shownLook) { Backdrop { GolvarosRoot(vm) } } } }
        go(g); Thread.sleep(20000)
        shot("tabla", 0)
        var n = 3
        for ((code, level) in listOf("HON" to 1)) {
            go(g.copy(build = Build(n++, 0, code, level), levels = g.levels + (code to level)))
            shot("e${level}a", 1500); shot("e${level}b", 1500); ask(StadiumPage, "cv.width+' '+vw+' '+vh+' '+best+' '+(job&&(performance.now()-job.t0))"); Thread.sleep(4500)
        }
        shot("utana", 0)
        scenario.onActivity { vm.useNarrator(Narrator.WOMAN) }
        tap("Menü"); Thread.sleep(1500); shot("menu", 0); run { val t = SystemClock.uptimeMillis(); for (k in 0..20) { val y = 1700f - k * 55f; i.uiAutomation.injectInputEvent(MotionEvent.obtain(t, SystemClock.uptimeMillis(), if (k == 0) MotionEvent.ACTION_DOWN else if (k == 20) MotionEvent.ACTION_UP else MotionEvent.ACTION_MOVE, 540f, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }, true); Thread.sleep(20) } }
        Thread.sleep(1500); shot("menu2", 0); tap("Kiejtés: rosszul mond valamit?"); shot("kiejtes", 1800); tap("Kész"); Thread.sleep(900); android.util.Log.e("STADION", "hang ${vm.voiceState} ${vm.voiceCount}")
        tap("Bezárás"); Thread.sleep(1000)
        val m = Match(1, listOf(Scene(12, Beat.GOAL, true, true), Scene(33, Beat.SAVE, false), Scene(40, Beat.GOAL, false), Scene(71, Beat.CARD, true), Scene(80, Beat.GOAL, true)))
        for (k in 1..2) {
            i.runOnMainSync { DerbyPage.retry() }
            go(g.copy(derby = Derby("FTC", 1, "BAR", by = 0, star = 0, match = m.copy(seq = k), round = true), matchSeq = g.matchSeq + 1))
            Thread.sleep(2300)
            repeat(9) { shot("d$k$it", 2500); ask(DerbyPage, "diag()+' '+window.ok3+' '+window.weak") }
            Thread.sleep(16000)
        }
        android.util.Log.e("STADION", "kesz hibas=${DerbyPage.broken} regi=${StadiumPage.broken}")
    }

    @org.junit.Ignore @Test fun piac() {
        i.uiAutomation.serviceInfo = i.uiAutomation.serviceInfo.apply { flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        val people = listOf(Player("a", "Zsolt", 0, color = 18, pos = 8, quest = Quest.EPITES, money = 700), Player("b", "Niki", 1, color = 20, ring = 1, pos = 11, quest = Quest.JEGY, money = 611), Player("c", "Máté", 2, color = 1, ring = 1, pos = 4, quest = Quest.DERBI, money = 1200), Player("d", "Réka", 3, color = 10, ring = 2, pos = 3, quest = Quest.KORUTAZO, money = 900))
        val levels = listOf("FTC", "UTE", "HON", "BAR", "AJA", "MIL", "RMA", "CHE", "PUS", "TOT", "INT", "GAL", "BEN", "PSV", "DEB", "ROM").mapIndexed { i, c -> c to i % 15 }.toMap()
        var g = Game(phase = Phase.UPGRADE, players = people, owners = levels.keys.mapIndexed { i, c -> c to i % 4 }.toMap(), levels = levels, stars = mapOf("BAR" to 0, "TOT" to 1), settings = Settings(45, quest = true, pick = QuestPick.FIVE), round = 12, dice = listOf(3, 4), rollSeq = 5, move = Move(4, 3, listOf(203)), edition = EDITION)
        val app = i.targetContext.applicationContext as Application
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var vm: GameViewModel
        var rev = 1L
        fun call(name: String, type: Class<*>, value: Any) = GameViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, value)
        fun go(next: Game) { g = next; scenario.onActivity { call("received", Room::class.java, Room("ABC234", "a", listOf("a", "b", "c", "d"), rev++, g)) } }
        scenario.onActivity { vm = GameViewModel(app); call("setUid", String::class.java, "a"); it.setContent { GolvarosTheme(vm.shownLook) { Backdrop { GolvarosRoot(vm) } } } }
        fun drag(hold: Long, dx: Float, dy: Float, name: String) {
            val t = SystemClock.uptimeMillis()
            fun ev(a: Int, x: Float, y: Float) = i.uiAutomation.injectInputEvent(MotionEvent.obtain(t, SystemClock.uptimeMillis(), a, x, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }, true)
            ev(MotionEvent.ACTION_DOWN, 540f, 1300f)
            for (k in 1..10) { ev(MotionEvent.ACTION_MOVE, 540f + dx * k / 10, 1300f + dy * k / 10); Thread.sleep(hold / 10) }
            shot(name, 0)
            ev(MotionEvent.ACTION_UP, 540f + dx, 1300f + dy)
        }
        val lots = listOf(Lot(Ware.STAR, StarRef("GAL", 0), half = true), Lot(Ware.STAR, StarRef("MCI", 0)), Lot(Ware.PLAYER, kind = 0), Lot(Ware.COACH, kind = 3), Lot(Ware.TALENT, sold = 2))
        val talents = listOf(Talent(1, "Marci", false, 0, "BAR", 2, 1), Talent(2, "Zoé", true, 0, "HON", 3, 0, 4))
        g = g.copy(turn = 0, market = lots, talents = talents, coaches = mapOf("BAR" to Coach.MAGUS), owners = g.owners + mapOf("BAR" to 0, "HON" to 0, "TOT" to 0), levels = g.levels + ("HON" to 6), staff = mapOf("BAR" to listOf(0, 1, 2), "HON" to listOf(1)))
        Thread { repeat(4000) { runCatching { i.runOnMainSync { vm.message = null } }; Thread.sleep(120) } }.apply { isDaemon = true }.start()
        go(g); Thread.sleep(16000)
        shot("p00", 0)
        tap("Piac"); shot("p01", 1500)
        i.uiAutomation.injectInputEvent(MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), 0, 540f, 1500f, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }, true)
        i.uiAutomation.injectInputEvent(MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), 1, 540f, 1500f, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }, true)
        tap("Leigazolom"); shot("p02", 1500); tap("Mégse"); Thread.sleep(700)
        tap("Csapataim"); shot("p03", 1200); tap("Akadémia"); shot("p04", 1200); tap("Vissza a táblához"); Thread.sleep(700)
        val a = Auction(1, listOf(StarRef("RMA", 0), StarRef("LIV", 1), StarRef("PSG", 0)), mapOf(2 to listOf(0, 0, 0)))
        go(g.copy(phase = Phase.AUCTION, auction = a)); Thread.sleep(2500); tap("+"); shot("p05", 1200)
        go(g.copy(phase = Phase.AUCTION, auction = a.copy(bids = a.bids + (0 to listOf(0, 0, 0))))); shot("p06", 1500)
        go(g.copy(phase = Phase.ROLL, auction = a.copy(bids = mapOf(0 to listOf(200, 0, 160), 1 to listOf(190, 0, 170), 2 to listOf(150, 0, 0), 3 to listOf(0, 0, 0)), winners = listOf(0, null, 1), clubs = listOf("BAR", null, "MIL")))); shot("p07", 7300); Thread.sleep(2500)
        go(g.copy(phase = Phase.UPGRADE, signing = Signing(1, 0, "BAR", Ware.STAR, "Mbappé", 0, before = 11, after = 16))); shot("p08", 900); shot("p09", 900); Thread.sleep(3000)
        go(g.copy(signing = Signing(2, 0, "HON", Ware.COACH, "Motivátor", 2))); shot("p10", 1800); Thread.sleep(2000)
        val m = Match(1, listOf(Scene(12, Beat.GOAL, true, true), Scene(33, Beat.SAVE, false), Scene(60, Beat.GOAL, false)), reel = 3)
        for (solid in listOf(true, false)) {
            scenario.onActivity { vm.useSolid(solid) }
            val s = if (solid) "3" else "2"
            val d = Derby("BAR", 1, "FTC", by = 0, star = 0, starName = "Yamal", match = m.copy(seq = g.matchSeq + 1), round = true)
            go(g.copy(phase = Phase.PENALTY, derby = d, matchSeq = g.matchSeq + 1, duel = Duel(false, true)))
            Thread.sleep(2200 + d.millis - 1500); shot("k${s}0", 0); Thread.sleep(3500); shot("k${s}1", 0)
            if (solid) ask(DerbyPage, "diag()+' '+JSON.stringify(kapu())")
            drag(1200, 260f, -120f, "k${s}2"); Thread.sleep(900); shot("k${s}3", 0)
            var seq = g.kick?.seq ?: 0
            var kicks = listOf<Kick>()
            for ((n, k) in listOf(Kick(0, true, Aim(2.6f, 1.6f, .6f), Aim(-2f, 1f), Beat.GOAL, false), Kick(0, false, Aim(-2.2f, .8f, .4f), Aim(-2.2f, .8f), Beat.SAVE, false)).withIndex()) {
                kicks = kicks + k.copy(seq = ++seq)
                go(g.copy(duel = Duel(false, n == 1, kicks = kicks), kick = kicks.last()))
                shot("k${s}4$n", 1500); shot("k${s}5$n", 600); shot("k${s}6$n", 900); Thread.sleep(3200)
            }
            go(g.copy(kick = null, duel = Duel(false, false, kicks = kicks))); 
            go(g.copy(kick = kicks.last())); Thread.sleep(1500); shot("k${s}7", 0); drag(500, -200f, 60f, "k${s}8")
            kicks = kicks + Kick(++seq, true, Aim(-3.1f, .5f, .5f), Aim(2f, 1f), Beat.GOAL, false)
            go(g.copy(phase = Phase.ROLL, turn = 1, derby = d.copy(match = d.match!!.copy(pens = listOf(2, 0))), duel = Duel(false, true, kicks = kicks, over = true), kick = kicks.last(), log = g.log + "BAR 1 : 1 FTC, tizenegyesekkel 2 : 0. Zsolt nyert, +40 M."))
            Thread.sleep(6500); shot("k${s}9", 0); Thread.sleep(4500); shot("k${s}x", 0)
        }
        android.util.Log.e("STADION", "kesz hibas=${DerbyPage.broken} regi=${StadiumPage.broken}")
    }
    @org.junit.Ignore @Test fun celzas() {
        i.uiAutomation.serviceInfo = i.uiAutomation.serviceInfo.apply { flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        val people = listOf(Player("a", "Zsolt", 0, color = 18, pos = 8, quest = Quest.EPITES, money = 700), Player("b", "Niki", 1, color = 20, ring = 1, pos = 11, quest = Quest.JEGY, money = 611), Player("c", "Máté", 2, color = 1, ring = 1, pos = 4, quest = Quest.DERBI, money = 1200), Player("d", "Réka", 3, color = 10, ring = 2, pos = 3, quest = Quest.KORUTAZO, money = 900))
        val levels = listOf("FTC", "UTE", "HON", "BAR", "AJA", "MIL", "RMA", "CHE", "PUS", "TOT", "INT", "GAL", "BEN", "PSV", "DEB", "ROM").mapIndexed { i, c -> c to i % 15 }.toMap()
        var g = Game(phase = Phase.UPGRADE, players = people, owners = levels.keys.mapIndexed { i, c -> c to i % 4 }.toMap(), levels = levels, stars = mapOf("BAR" to 0, "TOT" to 1), settings = Settings(45, quest = true, pick = QuestPick.FIVE), round = 12, dice = listOf(3, 4), rollSeq = 5, move = Move(4, 3, listOf(203)), edition = EDITION)
        val app = i.targetContext.applicationContext as Application
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var vm: GameViewModel
        var rev = 1L
        fun call(name: String, type: Class<*>, value: Any) = GameViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, value)
        fun go(next: Game) { g = next; scenario.onActivity { call("received", Room::class.java, Room("ABC234", "a", listOf("a", "b", "c", "d"), rev++, g)) } }
        scenario.onActivity { vm = GameViewModel(app); call("setUid", String::class.java, "a"); it.setContent { GolvarosTheme(vm.shownLook) { Backdrop { GolvarosRoot(vm) } } } }
        fun press(x: Float, y: Float, hold: Long, name: String) {
            val t = SystemClock.uptimeMillis()
            fun ev(a: Int) = i.uiAutomation.injectInputEvent(MotionEvent.obtain(t, SystemClock.uptimeMillis(), a, x, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }, true)
            ev(MotionEvent.ACTION_DOWN); Thread.sleep(hold); shot(name, 0); ev(MotionEvent.ACTION_UP)
        }
        Thread { repeat(4000) { runCatching { i.runOnMainSync { vm.message = null } }; Thread.sleep(120) } }.apply { isDaemon = true }.start()
        g = g.copy(turn = 0, owners = g.owners + mapOf("BAR" to 0, "FTC" to 1), phase = Phase.UPGRADE)
        go(g); Thread.sleep(16000)
        val m = Match(g.matchSeq + 1, listOf(Scene(12, Beat.GOAL, true, true), Scene(33, Beat.SAVE, false), Scene(60, Beat.GOAL, false)), reel = 3)
        val d = Derby("BAR", 1, "FTC", by = 0, star = 0, starName = "Yamal", match = m, round = true)
        go(g.copy(phase = Phase.PENALTY, derby = d, matchSeq = g.matchSeq + 1, duel = Duel(false, true)))
        Thread.sleep(2200 + d.millis + 3500)
        fun seen(x: android.view.accessibility.AccessibilityNodeInfo?, t: String): Boolean = x != null && (x.text?.contains(t) == true || (0 until x.childCount).any { seen(x.getChild(it), t) })
        fun await(t: String) { repeat(80) { if (!seen(i.uiAutomation.rootInActiveWindow, t)) Thread.sleep(250) } }
        await("TARTSD")
        press(800f, 1080f, 200, "c0"); shot("c1", 400); press(540f, 2150f, 900, "c2")
        val a = Kick(1, true, Aim(2.4f, 1.4f, .5f), Aim(-2.2f, 1f), Beat.GOAL, false)
        go(g.copy(duel = Duel(false, false, kicks = listOf(a)), kick = a)); shot("c3", 1900); shot("c4", 300); Thread.sleep(3000); await("VETŐDÉS"); Thread.sleep(300)
        press(300f, 1080f, 200, "c5"); shot("c6", 400); press(540f, 2150f, 200, "c7")
        val b = Kick(2, false, Aim(2.3f, .9f, .5f), Aim(2.3f, .9f), Beat.SAVE, false)
        go(g.copy(duel = Duel(false, true, kicks = listOf(a, b)), kick = b)); shot("c8", 1900); shot("c9", 400); Thread.sleep(4500)
        go(g.copy(kick = null, duel = null, derby = null, phase = Phase.ROLL)); shot("ca", 2500)
        android.util.Log.e("STADION", "kesz hibas=${DerbyPage.broken}")
    }

    @Test fun tiz() {
        i.uiAutomation.serviceInfo = i.uiAutomation.serviceInfo.apply { flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        val people = listOf(Player("a", "Zsolt", 0, color = 18, pos = 8, quest = Quest.FOGAS, money = 1400), Player("b", "Niki", 1, color = 20, ring = 1, pos = 11, quest = Quest.JEGY, money = 611), Player("c", "Máté", 2, color = 1, ring = 1, pos = 4, quest = Quest.DERBI, money = 1200), Player("d", "Réka", 3, color = 10, ring = 2, pos = 3, quest = Quest.KORUTAZO, money = 900))
        val levels = mapOf("FTC" to 7, "HON" to 1, "BAR" to 3, "AJA" to 5, "RMA" to 9, "ROM" to 4, "MIL" to 6, "PSV" to 2)
        var g = Game(phase = Phase.UPGRADE, players = people, owners = mapOf("FTC" to 0, "HON" to 0, "BAR" to 0, "AJA" to 0, "RMA" to 1, "ROM" to 2, "MIL" to 3, "PSV" to 1), levels = levels, stars = mapOf("BAR" to 0), settings = Settings(QUEST_ROUNDS, quest = true, pick = QuestPick.FIVE), round = 12, dice = listOf(3, 4), rollSeq = 5, move = Move(4, 3, listOf(203)), edition = EDITION)
        val app = i.targetContext.applicationContext as Application
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var vm: GameViewModel
        var rev = 1L
        fun call(name: String, type: Class<*>, value: Any) = GameViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, value)
        fun go(next: Game) { g = next; scenario.onActivity { call("received", Room::class.java, Room("ABC234", "a", listOf("a", "b", "c", "d"), rev++, g)) } }
        scenario.onActivity { vm = GameViewModel(app); call("setUid", String::class.java, "a"); it.setContent { GolvarosTheme(vm.shownLook) { Backdrop { GolvarosRoot(vm) } } } }
        Thread { repeat(4000) { runCatching { i.runOnMainSync { vm.message = null } }; Thread.sleep(120) } }.apply { isDaemon = true }.start()
        go(g.copy(phase = Phase.LOBBY)); Thread.sleep(8000)
        fun swipe() { val t = SystemClock.uptimeMillis(); for (k in 0..20) { val y = 1900f - k * 75f; i.uiAutomation.injectInputEvent(MotionEvent.obtain(t, SystemClock.uptimeMillis(), if (k == 0) MotionEvent.ACTION_DOWN else if (k == 20) MotionEvent.ACTION_UP else MotionEvent.ACTION_MOVE, 540f, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }, true); Thread.sleep(20) } }
        swipe(); swipe(); shot("t00", 900); swipe(); shot("t00b", 900)
        go(g.copy(phase = Phase.UPGRADE)); Thread.sleep(16000)
        shot("t01", 0)
        tap("Fejlesztek"); shot("t02", 1500); tap("Mégse"); Thread.sleep(800)
        tap("Küldetés"); shot("t03", 1500); i.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK); Thread.sleep(900)
        var n = 3
        for (level in listOf(2, 4, 5, 9)) {
            go(g.copy(build = Build(n++, 0, "HON", level), levels = g.levels + ("HON" to level)))
            shot("e${level}a", 1500); shot("e${level}b", 2300); Thread.sleep(6500)
        }
        go(g.copy(build = Build(n++, 0, "FTC", 8), levels = g.levels + ("FTC" to 8)))
        shot("e8a", 1500); shot("e8b", 3000); shot("nev", 4500)
        tap("Most nem"); Thread.sleep(900)
        go(g.copy(stadiums = mapOf("FTC" to "Zsolt Zöld Katlana"))); Thread.sleep(900)
        scenario.onActivity { }
        tap("Zsolt"); shot("t04", 1500)
        tap("Ferencváros"); shot("t05", 3000); tap("Mind a 10 szint"); shot("t06", 1200); tap("Bezárás"); Thread.sleep(700); tap("Bezárás"); Thread.sleep(700)
        val m = Match(1, listOf(Scene(12, Beat.GOAL, true, true), Scene(33, Beat.SAVE, false), Scene(40, Beat.GOAL, false), Scene(80, Beat.GOAL, true)))
        go(g.copy(derby = Derby("FTC", 1, "RMA", by = 0, match = m, round = true), matchSeq = g.matchSeq + 1))
        Thread.sleep(2300); repeat(4) { shot("d$it", 1800) }
        android.util.Log.e("STADION", "kesz hibas=${DerbyPage.broken} regi=${StadiumPage.broken}")
    }
}
