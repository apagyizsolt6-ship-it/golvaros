package hu.csalad.golvaros

import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Bot
import hu.csalad.golvaros.game.BotLevel
import hu.csalad.golvaros.game.Card
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Group
import hu.csalad.golvaros.game.Mission
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.SEASON
import hu.csalad.golvaros.game.Player
import hu.csalad.golvaros.game.Rules
import hu.csalad.golvaros.game.Settings
import hu.csalad.golvaros.game.Stats
import hu.csalad.golvaros.game.Trade
import hu.csalad.golvaros.game.million
import hu.csalad.golvaros.game.money
import hu.csalad.golvaros.game.roundChoices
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
        val phases = mutableSetOf<Phase>()
        val cards = mutableSetOf<Card>()
        var inner = 0
        repeat(600) { seed ->
            val random = Random(seed)
            var game = Rules.start(
                Game(
                    players = players(2 + seed % 3),
                    settings = Settings(rounds = roundChoices[seed % roundChoices.size].first, dice = 1 + seed / 4 % 2)
                ),
                random
            )
            var steps = 0
            while (game.phase != Phase.OVER) {
                phases += game.phase
                game.card?.let { cards += it }
                game = Bot.step(game, game.players[game.actor].bot!!, random)
                assertTrue(game.players.all { it.money >= 0 })
                assertTrue(game.owners.values.all { it in game.players.indices })
                assertTrue(game.owners.keys.containsAll(game.levels.keys))
                assertTrue(game.owners.keys.containsAll(game.staff.keys))
                assertTrue(game.players.all { it.vars >= 0 })
                assertTrue(++steps < 12_000)
            }
            assertEquals(game.settings.rounds, game.round)
            if (game.players.any { it.ring == Board.INNER }) inner++
            val json = Json.encodeToString(game)
            assertEquals(game, Json.decodeFromString<Game>(json))
            assertTrue(json.length < 30_000)
        }
        // Könnyű feljutni: a játékok többségében jár valaki a belső körben a végén is
        assertTrue("$inner", inner > 300)
        // Minden lépésfajta és kártya előfordult a próbajátékokban
        assertEquals(Phase.entries.toSet() - Phase.LOBBY - Phase.OVER - Phase.TRADE_REPLY, phases)
        assertEquals(Card.entries.toSet(), cards)
    }

    /** Kiírja, milyen gyakran sikerülnek a küldetések; ebből van beállítva a célszámuk. */
    @Test
    fun missionsAreDoableButNotCertain() {
        for ((rounds, dice) in listOf(30 to 2, 50 to 2, 30 to 1, 50 to 1)) {
            val done = mutableMapOf<Mission, MutableList<Boolean>>()
            var opened = 0
            var loans = 0
            repeat(1500) { seed ->
                val random = Random(seed + rounds * 10_000 + dice)
                val people = List(2 + seed % 3) { Player("p$it", "J$it", it, bot = BotLevel.MEDIUM) }
                var game = Rules.start(Game(players = people, settings = Settings(rounds = rounds, dice = dice)), random)
                assertEquals(people.size, game.players.map { it.mission }.toSet().size)
                while (game.phase != Phase.OVER) game = Bot.step(game, BotLevel.MEDIUM, random)
                game.report!!.missions.forEach { done.getOrPut(it.mission) { mutableListOf() } += it.done }
                if (game.players.all { it.unlocked }) opened++
                if (game.players.any { it.debts > 0 }) loans++
                assertTrue(game.winReason().isNotEmpty())
            }
            println("KULDETES $rounds/$dice X BELEPO ${opened * 100 / 1500}%")
            println("KULDETES $rounds/$dice X KOLCSON ${loans * 100 / 1500}%")
            done.toSortedMap().forEach { (mission, list) ->
                println("KULDETES $rounds/$dice ${mission.difficulty} $mission ${list.count { it } * 100 / list.size}%")
            }
        }
    }

    @Test
    fun seasonGivesPrizesNewLoanAndNewMission() {
        val start = Rules.start(
            Game(players = players(3), settings = Settings(rounds = 100)), Random(1)
        )
        val last = start.copy(
            phase = Phase.UPGRADE, round = SEASON, turn = 2,
            players = start.players.mapIndexed { i, p ->
                p.copy(mission = Mission.MAGNATE, loan = i == 0, debts = if (i == 0) 1 else 0, money = million(listOf(300, 60, 20)[i]))
            }
        )
        val g = Rules.endTurn(last)
        assertEquals(SEASON + 1, g.round)
        assertEquals(1, g.report!!.season)
        assertEquals(listOf(0, 1, 2), g.report!!.ranking)
        assertEquals(listOf(million(400), million(110), million(50)), g.players.map { it.money })
        assertTrue(g.players.none { it.loan || it.mission == Mission.MAGNATE })
        // A régi tartozás megmarad
        assertEquals(million(340), g.worth(0))
    }

    @Test
    fun finalMissionBonusCanDecide() {
        val last = game(
            Phase.UPGRADE, Player("a", "A", 0, money = million(100), mission = Mission.MAGNATE),
            Player("b", "B", 1, money = million(90), mission = Mission.DERBY, stats = Stats(derbyWins = 2))
        ).copy(turn = 1, round = 30)
        val g = Rules.endTurn(last)
        assertEquals(Phase.OVER, g.phase)
        assertEquals(1, g.ranking().first())
        assertEquals(million(140), g.worth(1))
        assertTrue("küldetés" in g.winReason())
    }

    @Test
    fun buyingAndTicket() {
        val a = Player("a", "A", 0, money = million(100), pos = 7)
        val b = Player("b", "B", 1, money = million(100))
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
    fun startGivesFiftyMillion() {
        val g = Rules.roll(game(Phase.ROLL, Player("a", "A", 0, money = million(100), pos = 29), Player("b", "B", 1, money = million(100))), Random(1))
        assertTrue(g.log.any { "STARTon" in it })
        assertTrue(g.players[0].money >= million(150))
    }

    @Test
    fun promotionMovesToInnerRing() {
        val g = Rules.promote(
            game(Phase.PROMOTE, Player("a", "A", 0, money = million(100), pos = 15, unlocked = true), Player("b", "B", 1)),
            Random(1)
        )
        assertEquals(Board.INNER, g.players[0].ring)
        assertEquals(Board.KI_POS, g.players[0].pos)
        assertEquals(million(100), g.players[0].money)
    }

    @Test
    fun passingTheGateOffersPromotion() {
        val start = game(Phase.ROLL, Player("a", "A", 0, money = million(100), pos = 14, unlocked = true), Player("b", "B", 1, money = million(100)))
        val stopped = Rules.roll(start, Random(2))
        val total = stopped.dice.sum()
        assertEquals(Phase.PROMOTE, stopped.phase)
        assertEquals(Board.FEL_POS, stopped.players[0].pos)
        assertEquals(total - 1, stopped.remaining)
        // A maradék lépések már a belső körben folytatódnak
        val up = Rules.promote(stopped, Random(2))
        assertEquals(Board.cell(1, (Board.KI_POS + total - 1) % 18), up.move!!.path.last())
        assertEquals(Board.cell(1, Board.KI_POS), up.move!!.path.first())
        assertEquals(Board.INNER, up.players[0].ring)
        assertEquals(0, up.remaining)
        val on = Rules.pass(stopped, Random(2))
        assertEquals(Board.cell(0, 14 + total), on.move!!.path.last())
        assertEquals(0, on.remaining)
    }

    @Test
    fun leavingTheInnerRingIsOptional() {
        val start = game(Phase.ROLL, Player("a", "A", 0, ring = 1, pos = 8), Player("b", "B", 1))
        val stopped = Rules.roll(start, Random(2))
        assertEquals(Phase.LEAVE, stopped.phase)
        assertEquals(Board.KI_POS, stopped.players[0].pos)
        val out = Rules.leave(stopped.copy(remaining = 0), Random(2))
        assertEquals(Board.OUTER, out.players[0].ring)
        assertEquals(Board.FEL_POS, out.players[0].pos)
        assertEquals(million(500), out.players[0].money)
        val on = Rules.pass(stopped, Random(2))
        assertEquals(Board.cell(1, 8 + stopped.dice.sum()), on.move!!.path.last())
        // Ha pontosan rálép, akkor is ő dönt
        val exact = stopped.copy(remaining = 0)
        assertEquals(Board.INNER, Rules.pass(exact, Random(2)).players[0].ring)
    }

    @Test
    fun gateIsSilentUntilEntryIsDone() {
        repeat(50) { seed ->
            val g = Rules.roll(game(Phase.ROLL, Player("a", "A", 0, pos = 14), Player("b", "B", 1)), Random(seed))
            assertTrue(g.phase != Phase.PROMOTE)
            assertEquals(Board.OUTER, g.players[0].ring)
        }
    }

    @Test
    fun entryOpensForeverAfterFiveClubsAndFiveLevels() {
        val clubs = listOf("HON", "KVA", "VAS", "NYI", "MTK")
        val g = game(Phase.UPGRADE, Player("a", "A", 0), Player("b", "B", 1))
            .copy(owners = clubs.associateWith { 0 }, levels = mapOf("HON" to 3, "KVA" to 1))
        val opened = Rules.upgrade(g, "KVA")
        assertTrue(opened.players[0].unlocked)
        assertTrue(!Rules.endTurn(g).players[0].unlocked)
    }

    @Test
    fun gatesConnectNeighbours() {
        Board.gates.forEach { (outer, inner) ->
            assertEquals(inner, Board.gate(Board.OUTER, outer))
            assertEquals(outer, Board.gate(Board.INNER, inner))
            val (ax, ay) = Board.xy(Board.cell(0, outer))
            val (bx, by) = Board.xy(Board.cell(1, inner))
            assertTrue((ax - bx) * (ax - bx) + (ay - by) * (ay - by) < 56f * 56f)
        }
    }

    @Test
    fun brokePlayerGetsLoanThenChoosesWhatToSell() {
        // Minden klub a másiké, a legdrágább szinten; csak kettő az első játékosé
        val owners = Board.clubs.keys.associateWith { 1 } + mapOf("HON" to 0, "FTC" to 0)
        val levels = Board.clubs.keys.associateWith { 3 } - "HON" - "FTC"
        val start = game(Phase.ROLL, Player("a", "A", 0, money = 2, pos = 16), Player("b", "B", 1, money = 0))
            .copy(owners = owners, levels = levels)
        // Kihívó arénában 24 M a jegy: a kölcsönnel kijön
        val paid = (0..50).map { Rules.roll(start, Random(it)) }.first { it.field.group == Group.KIHIVO }
        assertEquals(million(24), paid.players[1].money)
        assertTrue(paid.players[0].loan)
        // Ha a szezonban már volt kölcsöne, választania kell
        val broke = start.copy(players = start.players.map { it.copy(loan = it.id == "a") })
        val sell = (0..50).map { Rules.roll(broke, Random(it)) }.first { it.phase == Phase.SELL }
        assertEquals(0, sell.actor)
        val one = Rules.sell(sell, "FTC")
        assertTrue("FTC" !in one.owners && one.phase == Phase.SELL)
        // Ha elfogyott a klubja, kifizeti, amije van
        val all = Rules.sell(one, "HON")
        assertEquals(0, all.players[0].money)
        assertEquals(2 + million(4) + million(3), all.players[1].money)
        assertTrue(all.due == null && all.phase == Phase.ROLL && all.turn == 1)
    }

    @Test
    fun tradeMovesClubWithStadiumAndMoney() {
        val g = game(Phase.ROLL, Player("a", "A", 0, money = million(100)), Player("b", "B", 1, money = million(100)))
            .copy(owners = mapOf("FTC" to 0, "AJA" to 1), levels = mapOf("AJA" to 2))
        assertTrue(!g.canTrade(Trade(1, null, null, 10)))
        assertTrue(!g.canTrade(Trade(1, "AJA", null)))
        assertTrue(!g.canTrade(Trade(1, "FTC", "AJA", million(101))))
        val asked = Rules.offer(g, Trade(1, "FTC", "AJA", million(20)))
        assertEquals(1, asked.actor)
        val yes = Rules.answer(asked, true)
        assertEquals(mapOf("FTC" to 1, "AJA" to 0), yes.owners)
        assertEquals(2, yes.level("AJA"))
        assertEquals(listOf(million(80), million(120)), yes.players.map { it.money })
        assertEquals(Phase.ROLL, yes.phase)
        assertTrue(yes.traded)
        assertEquals(g.owners, Rules.answer(asked, false).owners)
        // A gép csak akkor fogadja el, ha neki is megéri
        val bad = Rules.offer(g, Trade(1, null, "AJA", 0))
        assertEquals(1, Bot.step(bad, BotLevel.MEDIUM, Random(1)).owners["AJA"])
        val good = Rules.offer(g, Trade(1, "FTC", null, 0))
        assertEquals(1, Bot.step(good, BotLevel.MEDIUM, Random(1)).owners["FTC"])
    }

    @Test
    fun oneDieMovesOneToSix() {
        repeat(60) { seed ->
            val g = Rules.roll(
                game(Phase.ROLL, Player("a", "A", 0), Player("b", "B", 1)).copy(settings = Settings(dice = 1)), Random(seed)
            )
            assertEquals(1, g.dice.size)
            assertEquals(g.dice[0], g.move!!.path.size)
        }
    }

    @Test
    fun lastPlayerGetsHelpEveryTenRounds() {
        val g = game(Phase.UPGRADE, Player("a", "A", 0, money = million(10)), Player("b", "B", 1, money = million(100)))
            .copy(turn = 1, round = 10)
        assertEquals(listOf(million(40), million(100)), Rules.endTurn(g).players.map { it.money })
    }

    @Test
    fun wishedPawnAndColorAreKeptWhenFree() {
        val g = game(Phase.LOBBY, Player("a", "A", 0, color = 3))
        assertEquals(listOf(5, 1), listOf(g.freePawn(5), g.freePawn(0)))
        assertEquals(listOf(7, 0), listOf(g.freeColor(7), g.freeColor(3)))
    }

    private fun derbyGame(vars: Int) = game(
        Phase.DERBY, Player("a", "A", 0, money = million(100), pos = 26), Player("b", "B", 1, money = million(100), vars = vars, derbyBonus = true)
    ).copy(owners = mapOf("RMA" to 0, "HON" to 1), staff = mapOf("RMA" to listOf(0, 1, 2)))

    @Test
    fun derbyPaysTheWinner() {
        repeat(100) { seed ->
            val asked = Rules.challenge(derbyGame(0), "RMA", 1)
            assertEquals(1, asked.actor)
            val g = Rules.reply(asked, "HON", Random(seed))
            val derby = g.derby!!
            // Real: 5 + 3 igazolás; Honvéd: 2 + 2 a kártyáért
            val home = derby.die + 8
            val away = derby.rivalDie + 4
            assertTrue(home != away)
            assertEquals(million(if (home > away) 130 else 100), g.players[0].money)
            assertEquals(million(if (home > away) 100 else 130), g.players[1].money)
            assertTrue(!g.players[1].derbyBonus)
        }
    }

    @Test
    fun derbyLoserCanAskForVar() {
        val asked = Rules.challenge(derbyGame(1), "RMA", 1)
        val g = (0..50).map { Rules.reply(asked, "HON", Random(it)) }.first { it.phase == Phase.VAR }
        assertEquals(1, g.actor)
        assertEquals(million(200), g.players.sumOf { it.money })
        val again = Rules.useVar(g, Random(3))
        assertEquals(0, again.players[1].vars)
        assertEquals(million(230), again.players.sumOf { it.money })
    }

    @Test
    fun varStopsTheMoveUntilDecision() {
        val start = game(Phase.ROLL, Player("a", "A", 0, money = million(100)), Player("b", "B", 1, money = million(100), vars = 1))
        val rolled = Rules.roll(start, Random(5))
        assertEquals(Phase.VAR, rolled.phase)
        assertEquals(0, rolled.players[0].pos)
        val target = rolled.target
        val passed = Rules.passVar(rolled, Random(5))
        assertEquals(target, Board.field(passed.move!!.path.last()))
        assertEquals(1, passed.players[1].vars)
        assertEquals(0, Rules.useVar(rolled, Random(6)).players[1].vars)
    }

    @Test
    fun transferAddsPower() {
        val g = game(Phase.TRANSFER, Player("a", "A", 0, money = million(100), pos = 8), Player("b", "B", 1, money = million(100)))
            .copy(owners = mapOf("FTC" to 0))
        val hired = Rules.hire(g, "FTC", 2)
        assertEquals(3, hired.power(Board.clubs.getValue("FTC")))
        assertEquals(million(97), hired.players[0].money)
        assertEquals(million(99), Rules.release(hired, "FTC", 2).players[0].money)
    }

    @Test
    fun missedBusSkipsOneTurn() {
        val g = game(Phase.UPGRADE, Player("a", "A", 0, money = million(100)), Player("b", "B", 1, money = million(100), missesTurn = true), Player("c", "C", 2, money = million(100)))
        val after = Rules.endTurn(g)
        assertEquals(2, after.turn)
        assertTrue(!after.players[1].missesTurn)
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
