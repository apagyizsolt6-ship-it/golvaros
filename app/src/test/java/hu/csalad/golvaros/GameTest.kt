package hu.csalad.golvaros

import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Bot
import hu.csalad.golvaros.game.BotLevel
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Group
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Player
import hu.csalad.golvaros.game.Rules
import hu.csalad.golvaros.game.million
import hu.csalad.golvaros.game.money
import hu.csalad.golvaros.game.ticket
import hu.csalad.golvaros.game.upgradePrice
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {
    private fun players(count: Int) = List(count) {
        Player(id = "p$it", name = "J$it", pawn = it, bot = BotLevel.entries[it % 3])
    }

    private fun game(phase: Phase, vararg players: Player) = Game(phase = phase, players = players.toList())

    @Test
    fun boardHas38Clubs() {
        assertEquals(30, Board.outer.size)
        assertEquals(18, Board.inner.size)
        assertEquals(38, Board.clubs.size)
        assertEquals("FEL", Board.outer[Board.FEL_POS].code)
        assertEquals(listOf(6, 6, 10, 7, 9), Group.entries.map { g -> Board.clubs.values.count { it.group == g } })
    }

    @Test
    fun moneyFormat() {
        assertEquals("100 M", money(million(100)))
        assertEquals("7,5 M", money(15))
        assertEquals("–0,5 M", money(-1))
        assertEquals(15, upgradePrice(Board.clubs.getValue("JUV")))
        assertEquals(million(48), ticket(Board.clubs.getValue("RMA"), 3))
    }

    @Test
    fun botGamesAlwaysFinish() {
        repeat(600) { seed ->
            val random = Random(seed)
            var game = Rules.start(Game(players = players(2 + seed % 3)), random)
            var steps = 0
            while (game.phase != Phase.OVER) {
                game = Bot.step(game, game.current.bot!!, random)
                assertTrue(game.players.all { it.money >= 0 })
                assertTrue(game.owners.values.all { it in game.players.indices })
                assertTrue(game.owners.keys.containsAll(game.levels.keys))
                assertTrue(++steps < 1000)
            }
            assertEquals(12, game.round)
            val json = Json.encodeToString(game)
            assertEquals(game, Json.decodeFromString<Game>(json))
            assertTrue(json.length < 30_000)
        }
    }

    @Test
    fun buyingAndTicket() {
        val a = Player("a", "A", 0, pos = 7)
        val b = Player("b", "B", 1)
        val bought = Rules.buy(game(Phase.BUY, a, b))
        assertEquals(million(94), bought.players[0].money)
        assertEquals(0, bought.owners["ZTE"])
        // A vásárlás után lehet fejleszteni
        assertEquals(Phase.UPGRADE, bought.phase)
        val upgraded = Rules.upgrade(bought, "ZTE")
        assertEquals(million(91), upgraded.players[0].money)
        assertEquals(1, upgraded.turn)
        assertEquals(million(100), upgraded.worth(0))
    }

    @Test
    fun startGivesTenMillion() {
        val g = Rules.roll(game(Phase.ROLL, Player("a", "A", 0, pos = 29), Player("b", "B", 1)), Random(1))
        assertTrue(g.log.any { "STARTon" in it })
        assertTrue(g.players[0].money >= million(110))
    }

    @Test
    fun promotionMovesToInnerRing() {
        val g = Rules.promote(game(Phase.PROMOTE, Player("a", "A", 0, pos = 15), Player("b", "B", 1)))
        assertEquals(Board.INNER, g.players[0].ring)
        assertEquals(0, g.players[0].pos)
        assertEquals(million(90), g.players[0].money)
    }

    @Test
    fun brokePlayerGetsLoanThenSells() {
        // Minden klub a másiké, a legdrágább szinten; csak az első játékos dob
        val owners = Board.clubs.keys.associateWith { 1 }
        val levels = Board.clubs.keys.associateWith { 3 }
        var checked = 0
        repeat(200) { seed ->
            val start = game(Phase.ROLL, Player("a", "A", 0, money = 2, ring = 1), Player("b", "B", 1))
                .copy(owners = owners - "HON" + ("HON" to 0), levels = levels - "HON")
            val g = Rules.roll(start, Random(seed))
            if (g.players[0].loan) {
                checked++
                assertTrue(g.players[0].money >= 0)
                assertTrue("HON" !in g.owners)
            }
        }
        assertTrue(checked > 0)
    }

    @Test
    fun fieldsDoNotOverlap() {
        val cells = Board.outer.indices.map { Board.cell(0, it) } + Board.inner.indices.map { Board.cell(1, it) }
        for (a in cells) for (b in cells) if (a < b) {
            val (ax, ay) = Board.xy(a)
            val (bx, by) = Board.xy(b)
            assertTrue((ax - bx) * (ax - bx) + (ay - by) * (ay - by) > 43f * 43f)
        }
    }
}
