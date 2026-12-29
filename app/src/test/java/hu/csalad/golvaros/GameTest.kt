package hu.csalad.golvaros

import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Bot
import hu.csalad.golvaros.game.BotLevel
import hu.csalad.golvaros.game.Card
import hu.csalad.golvaros.game.Crazy
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Prize
import hu.csalad.golvaros.game.goldClubs
import hu.csalad.golvaros.game.Group
import hu.csalad.golvaros.game.Beat
import hu.csalad.golvaros.game.Clash
import hu.csalad.golvaros.game.Match
import hu.csalad.golvaros.game.Mission
import hu.csalad.golvaros.game.Quest
import hu.csalad.golvaros.game.questRounds
import hu.csalad.golvaros.game.starsOf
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
import hu.csalad.golvaros.game.seats
import hu.csalad.golvaros.game.ARENA
import hu.csalad.golvaros.game.CITY
import hu.csalad.golvaros.game.FULL_SEATS
import hu.csalad.golvaros.game.GALACTIC
import hu.csalad.golvaros.game.MAX_LEVEL
import hu.csalad.golvaros.game.TEMPLE
import hu.csalad.golvaros.game.capacity
import hu.csalad.golvaros.game.isMilestone
import hu.csalad.golvaros.game.levelNames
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
        assertEquals(12, Board.gold.size)
        assertEquals("KAPU", Board.gold[Board.EXIT_POS].code)
        assertEquals("KI", Board.inner[Board.KI_POS].code)
        assertEquals(listOf(6, 6, 10, 7, 3, 6), Group.entries.map { g -> Board.clubs.values.count { it.group == g } })
    }

    @Test
    fun moneyFormat() {
        assertEquals("100 M", money(million(100)))
        assertEquals("7,5 M", money(15))
        assertEquals("–0,5 M", money(-1))
        assertEquals(15, upgradePrice(Board.clubs.getValue("JUV")))
        val real = Board.clubs.getValue("RMA")
        assertEquals(listOf(12, 24, 36, 60, 72, 96, 111, 129, 149).map(::million), (0..8).map { ticket(real, it) })
        assertEquals(million(293), ticket(real, MAX_LEVEL))
        assertEquals(million(51), ticket(Board.clubs.getValue("FTC"), MAX_LEVEL))
        assertEquals(listOf(0, 3_700, 11_000, 22_043), (5..8).map { seats("FTC", it) })
        assertEquals(15, levelNames.size)
        assertEquals(listOf(ARENA, FULL_SEATS, TEMPLE, GALACTIC), (0..MAX_LEVEL).filter(::isMilestone))
        assertTrue(Board.clubs.keys.all { Board.field(Board.cellOf(it)).code == it && capacity(it) > 0 })
    }

    @Test
    fun botGamesAlwaysFinish() {
        val phases = mutableSetOf<Phase>()
        val cards = mutableSetOf<Card>()
        val prizes = mutableSetOf<Prize>()
        val crazies = mutableSetOf<Crazy>()
        val phrases = Phrases(java.io.File("src/main/assets/mondatok.txt").readLines())
        val spoken = mutableSetOf<String>()
        var inner = 0
        repeat(600) { seed ->
            val random = Random(seed)
            var game = Rules.start(
                Game(
                    players = players(2 + seed % 3),
                    settings = if (seed % 2 == 0) Settings(roundChoices[seed / 2 % 4].first, dice = 1 + seed / 8 % 2)
                    else Settings(questRounds[seed / 2 % 3].first, dice = 1 + seed / 8 % 2, quest = true)
                ),
                random
            )
            var steps = 0
            while (game.phase != Phase.OVER) {
                // A küldetéses módnak nincs körkorlátja, a ritka elakadást a közös befejezés oldja meg
                if (game.settings.quest && game.round > 150) {
                    game = Rules.enough(game, "", true)
                    break
                }
                phases += game.phase
                game.card?.let { cards += it }
                game.wheel?.let { prizes += it.prize }
                game.crazy?.let { crazies += it }
                val before = game
                game = Bot.step(game, game.players[game.actor].bot!!, random)
                // A közvetítés minden helyzetben értelmes, és nem lóg túl az animáción
                val lines = Commentary.script(phrases, before, game, steps.toLong())
                val end = Timeline(before, game).end
                lines.forEach { line ->
                    assertTrue(line.text, line.text.isNotBlank() && '{' !in line.text && !Regex("\\bnull\\b").containsMatchIn(line.text) && line.at in -200..end + 500)
                    spoken += line.text
                }
                assertTrue(game.players.all { it.money >= 0 })
                assertTrue(game.owners.values.all { it in game.players.indices })
                assertTrue(game.owners.keys.containsAll(game.levels.keys))
                assertTrue(game.owners.keys.containsAll(game.staff.keys))
                assertTrue(game.players.all { it.vars >= 0 })
                assertTrue(++steps < 12_000)
            }
            if (game.winner == null && !game.settings.quest) assertEquals(game.settings.rounds, game.round)
            else if (game.winner != null) assertEquals(game.winner, game.ranking().first())
            if (game.players.any { it.goldOpen }) inner++
            assertTrue(game.players.none { it.ring == Board.GOLD && it.goldLaps > 1 })
            val json = Json.encodeToString(game)
            assertEquals(game, Json.decodeFromString<Game>(json))
            assertTrue(json.length < 30_000)
        }
        // A játékok jó részében valakinek megnyílik az Aranykör
        assertTrue("$inner", inner > 100)
        // Minden lépésfajta és kártya előfordult a próbajátékokban
        // Az eladás ritka, azt külön teszt nézi
        println("MONDATOK ${spoken.size}")
        spoken.shuffled(Random(5)).take(45).forEach { println("MONDAT $it") }
        println("HIANYZO_FAZIS ${Phase.entries.toSet() - phases}")
        assertEquals(emptySet<Phase>(), Phase.entries.toSet() - phases - setOf(Phase.LOBBY, Phase.OVER, Phase.SELL))
        assertEquals(Card.entries.toSet(), cards)
        assertEquals(Prize.entries.toSet(), prizes)
        assertEquals(Crazy.entries.toSet(), crazies)
    }

    /** Kiírja, milyen gyakran sikerülnek a küldetések; ebből van beállítva a célszámuk. */
    @Test
    fun missionsAreDoableButNotCertain() {
        for ((rounds, dice) in listOf(30 to 2, 50 to 2, 30 to 1, 50 to 1)) {
            val done = mutableMapOf<Mission, MutableList<Boolean>>()
            var opened = 0
            var loans = 0
            var gold = 0
            var trophies = 0
            var worth = 0L
            repeat(300) { seed ->
                val random = Random(seed + rounds * 10_000 + dice)
                val people = List(2 + seed % 3) { Player("p$it", "J$it", it, bot = BotLevel.MEDIUM) }
                var game = Rules.start(Game(players = people, settings = Settings(rounds = rounds, dice = dice)), random)
                assertEquals(people.size, game.players.map { it.mission }.toSet().size)
                while (game.phase != Phase.OVER) game = Bot.step(game, BotLevel.MEDIUM, random)
                game.report!!.missions.forEach { done.getOrPut(it.mission) { mutableListOf() } += it.done }
                if (game.players.all { it.unlocked }) opened++
                if (game.players.any { it.debts > 0 }) loans++
                if (game.players.any { it.goldOpen }) gold++
                trophies += game.trophies.size
                worth += game.players.indices.sumOf { game.worth(it) } / game.players.size / 2
                assertTrue(game.winReason().isNotEmpty())
            }
            println("KULDETES $rounds/$dice X BELEPO ${opened * 100 / 1500}%")
            println("KULDETES $rounds/$dice X KOLCSON ${loans * 100 / 1500}%")
            println("KULDETES $rounds/$dice X ARANYKOR ${gold * 100 / 1500}%")
            println("KULDETES $rounds/$dice X TROFEA ${trophies * 100 / 3000}%")
            println("KULDETES $rounds/$dice X VAGYON_MILLIO ${worth / 1500}%")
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
        // Egy körben még egy szintet léphet
        assertEquals(Phase.UPGRADE, upgraded.phase)
        assertTrue(upgraded.built && upgraded.build?.level == 1)
        assertEquals(1, Rules.endTurn(upgraded).turn)
        assertEquals(1, Rules.upgrade(upgraded, "ZTE").turn)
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
            .copy(owners = clubs.associateWith { 0 }, levels = mapOf("HON" to 6, "KVA" to 1))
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
        val levels = Board.clubs.keys.associateWith { ARENA } - "HON" - "FTC"
        val start = game(Phase.ROLL, Player("a", "A", 0, money = 2, pos = 16), Player("b", "B", 1, money = 0))
            .copy(owners = owners, levels = levels)
        // Kihívó arénában 24 M a jegy: a kölcsönnel kijön
        val paid = (0..50).map { Rules.roll(start, Random(it)) }.first { it.field.group == Group.KIHIVO && !it.spin && it.wheel == null }
        assertEquals(million(24), paid.players[1].money)
        assertTrue(paid.players[0].loan)
        // Ha a szezonban már volt kölcsöne, választania kell
        val broke = start.copy(players = start.players.map { it.copy(loan = it.id == "a") })
        val sell = (0..50).map { Rules.roll(broke, Random(it)) }.first { it.phase == Phase.SELL && !it.spin }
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

    private fun gold(pos: Int, laps: Int = 0) = game(
        Phase.ROLL, Player("a", "A", 0, ring = Board.GOLD, pos = pos, goldLaps = laps, goldOpen = true), Player("b", "B", 1)
    )

    @Test
    fun goldRingAsksFirstThenSendsOut() {
        repeat(40) { seed ->
            val first = Rules.roll(gold(5), Random(seed))
            assertEquals(1, first.dice.size)
            assertEquals(Phase.LEAVE, first.phase)
            assertEquals(Board.EXIT_POS, first.players[0].pos)
            assertEquals(1, first.players[0].goldLaps)
            assertEquals(Board.GOLD, Rules.pass(first.copy(remaining = 0, spin = false), Random(seed)).players[0].ring)
            val second = Rules.roll(gold(5, laps = 1), Random(seed))
            assertEquals(Board.INNER, second.players[0].ring.coerceAtMost(Board.INNER))
            assertTrue(second.move!!.path.first() == Board.cell(Board.INNER, Board.KI_POS))
        }
    }

    @Test
    fun goldOpensWithInnerClubsAndArenas() {
        val levels = mapOf("ROM" to ARENA, "NAP" to ARENA - 1)
        val g = game(Phase.UPGRADE, Player("a", "A", 0), Player("b", "B", 1))
            .copy(owners = mapOf("ROM" to 0, "NAP" to 0, "MIL" to 0), levels = levels)
        assertTrue(!Rules.endTurn(g).players[0].goldOpen)
        assertTrue(Rules.upgrade(g, "NAP").players[0].goldOpen)
        assertEquals(2, goldClubs(4))
        val at = game(Phase.LEAVE, Player("a", "A", 0, ring = 1, pos = 0, goldOpen = true), Player("b", "B", 1))
        val inside = Rules.enterGold(at.copy(remaining = 4))
        assertEquals(Board.GOLD, inside.players[0].ring)
        assertEquals(0, inside.players[0].pos)
        assertTrue(!at.copy(players = at.players.map { it.copy(goldOpen = false) }).canEnterGold)
    }

    @Test
    fun trophyIsWorthDouble() {
        val g = game(Phase.TROPHY, Player("a", "A", 0, ring = Board.GOLD, pos = 2), Player("b", "B", 1))
        val bought = Rules.buyTrophy(g)
        assertEquals(million(440), bought.players[0].money)
        assertEquals(million(560), bought.worth(0))
    }

    @Test
    fun crazyRoundsChangePricesAndTickets() {
        val g = game(Phase.BUY, Player("a", "A", 0, pos = 7), Player("b", "B", 1)).copy(crazy = Crazy.AKCIO)
        assertEquals(million(497), Rules.buy(g).players[0].money)
        val start = game(Phase.ROLL, Player("a", "A", 0, pos = 16), Player("b", "B", 1, money = 0))
            .copy(owners = Board.clubs.keys.associateWith { 1 }, crazy = Crazy.TELT_HAZ)
        val paid = (0..80).map { Rules.roll(start, Random(it)) }.first { it.wheel == null && Board.outer[it.players[0].pos].group == Group.KIHIVO }
        assertEquals(million(6), paid.players[1].money)
    }

    @Test
    fun crazyRoundComesEveryTenth() {
        val g = game(Phase.UPGRADE, Player("a", "A", 0), Player("b", "B", 1)).copy(turn = 1, round = 9)
        val ten = Rules.endTurn(g)
        assertTrue(ten.crazy != null)
        assertTrue(Rules.endTurn(ten.copy(phase = Phase.UPGRADE, turn = 1)).crazy == null)
    }

    @Test
    fun doubleGivesASpin() {
        val start = game(Phase.ROLL, Player("a", "A", 0), Player("b", "B", 1))
        (0..200).map { Rules.roll(start, Random(it)) }.forEach { g ->
            // Vásárlásnál a pörgetés még hátravan
            val lucky = g.dice[0] == g.dice[1]
            if (g.phase == Phase.BUY) assertEquals(lucky, g.spin)
            else if (g.field.code != "KERÉK") assertEquals(lucky, g.wheel != null)
        }
        val one = start.copy(settings = Settings(dice = 1))
        val six = (0..80).map { Rules.roll(one, Random(it)) }.first { it.dice == listOf(6) }
        assertTrue(Rules.pass(six, Random(1)).wheel != null)
    }

    @Test
    fun freeUpgradeCostsNothing() {
        val g = game(Phase.UPGRADE, Player("a", "A", 0, money = 0), Player("b", "B", 1))
            .copy(owners = mapOf("RMA" to 0), freeUpgrade = true)
        val up = Rules.upgrade(g, "RMA")
        assertEquals(1, up.level("RMA"))
        assertEquals(0, up.players[0].money)
        assertTrue(!up.freeUpgrade)
    }

    @Test
    fun templesGivePowerAndSponsorMoney() {
        val aja = Board.clubs.getValue("AJA")
        val g = game(Phase.UPGRADE, Player("a", "A", 0, money = million(900)), Player("b", "B", 1))
            .copy(owners = mapOf("AJA" to 0), turn = 1, round = 5)
        fun at(level: Int) = g.copy(levels = mapOf("AJA" to level))
        assertEquals(listOf(3, 3, 4, 5, 5, 6), listOf(0, ARENA, FULL_SEATS, TEMPLE, CITY, GALACTIC).map { at(it).power(aja) })
        assertEquals(listOf(900, 910, 920), listOf(FULL_SEATS, TEMPLE, CITY).map { Rules.endTurn(at(it)).players[0].money / 2 })
        // A legfelső szintről nincs tovább
        assertTrue(at(MAX_LEVEL).copy(turn = 0).upgradable().isEmpty())
        // A teljes út ára a klub árának 17 és félszerese
        assertEquals(million(175), (1..MAX_LEVEL).sumOf { upgradePrice(aja, it) })
    }

    @Test
    fun questModeHasNoRoundLimitButCanEndTogether() {
        val stats = Stats(derbyWins = 3)
        val g = game(Phase.ROLL, Player("a", "A", 0, quest = Quest.MAGYAR), Player("b", "B", 1, quest = Quest.EDZO, stats = stats), Player("c", "Robi", 2, bot = BotLevel.EASY, quest = Quest.ANGOL))
            .copy(settings = Settings(30, quest = true), owners = listOf("HON", "KVA", "VAS", "NYI", "MTK").associateWith { 1 })
        val late = Rules.endTurn(g.copy(phase = Phase.UPGRADE, round = 77, turn = 2))
        assertTrue(late.playing)
        val one = Rules.enough(g, "a", true)
        assertEquals(Phase.ROLL, one.phase)
        assertEquals(Phase.ROLL, Rules.enough(Rules.enough(one, "a", false), "b", true).phase)
        val over = Rules.enough(one, "b", true)
        assertEquals(Phase.OVER, over.phase)
        assertEquals(1, over.ranking().first())
        assertTrue(over.winReason(), "Közösen" in over.winReason())
    }

    @Test
    fun imreKnowsEveryTicketPrice() {
        val files = java.io.File("src/main/assets/imre").list()!!.toSet()
        val prices = Board.clubs.values.flatMap { club -> (0..MAX_LEVEL).flatMap { l -> ticket(club, l).let { t -> if (l < ARENA) listOf(t) else listOf(t, t * 3 / 2) } } }
        val missing = prices.flatMap { listOf(it, it * 2) }.toSet().map { "Az ára ${money(it).removeSuffix(" M")} millió!" }.filter { Phrases.clip(it) + ".ogg" !in files }
        assertTrue("$missing", missing.isEmpty())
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
            val match = derby.match!!
            val home = match.score(true)
            val away = match.score(false)
            assertTrue(home != away)
            val prize = if (match.golden) 140 else 130
            assertEquals(million(if (home > away) prize else 100), g.players[0].money)
            assertEquals(million(if (home > away) 100 else prize), g.players[1].money)
            assertTrue(match.millis in 15_000L..42_000L)
            assertTrue(!g.players[1].derbyBonus)
        }
    }

    @Test
    fun derbyLoserCanAskForVar() {
        val asked = Rules.challenge(derbyGame(1), "RMA", 1)
        val g = (0..200).map { Rules.reply(asked, "HON", Random(it)) }.first { it.phase == Phase.VAR }
        assertEquals(1, g.actor)
        assertEquals(million(200), g.players.sumOf { it.money })
        val again = Rules.useVar(g, Random(3))
        val match = again.derby!!.match!!
        assertEquals(0, again.players[1].vars)
        // A visszavont gól után aranygól dönt, ezért 40 millió a díj
        assertEquals(listOf(Beat.OFF, Beat.GOLDEN), match.scenes.takeLast(2).map { it.beat })
        assertEquals(2, match.scenes.size - match.from)
        assertEquals(million(240), again.players.sumOf { it.money })
    }

    @Test
    fun hiringAtHomeAndInTheWindow() {
        // Saját klubra lépve oda, és csak egyet
        val home = game(Phase.TRANSFER, Player("a", "A", 0, pos = 1, money = million(100)), Player("b", "B", 1))
            .copy(owners = mapOf("HON" to 0, "FTC" to 0), hireClub = "HON", hireOne = true)
        assertEquals(listOf("HON"), home.hireable().map { it.code })
        val signed = Rules.hire(home, "HON", 0)
        assertEquals(listOf(0), signed.staffOf("HON"))
        assertTrue(signed.phase != Phase.TRANSFER && !signed.hireOne && signed.hireClub == null)
        // Az 5. körben a lépés után mindenki igazolhat egyet, de csak egyszer
        val window = Rules.done(home.copy(round = 5))
        assertEquals(Phase.TRANSFER, window.phase)
        assertEquals(2, window.hireable().size)
        assertTrue(Rules.done(window).phase != Phase.TRANSFER)
    }

    @Test
    fun everyRoundHasANewStarter() {
        var g = Rules.start(Game(players = players(4), settings = Settings(45, quest = true)), Random(4))
        val order = mutableListOf<Int>()
        repeat(12) { order += g.turn; g = Rules.skip(g) }
        assertEquals(listOf(0, 1, 2, 3, 1, 2, 3, 0, 2, 3, 0, 1), order)
    }

    @Test
    fun imreKnowsTheFamilyAndTheClubs() {
        val files = java.io.File("src/main/assets/imre").list()!!.toSet()
        val phrases = Phrases(java.io.File("src/main/assets/mondatok.txt").readLines())
        val parts = phrases.events.values.flatten().flatten().toSet().filter { it[0] != '@' }
        val wanted = parts.flatMap { part ->
            when {
                "{n}" in part || "{o}" in part -> listOf("Zsolt", "Niki", "Máté", "Réka").map { part.replace("{n}", it).replace("{o}", it) }
                "{k}" in part -> Board.clubs.values.map { part.replace("{k}", it.name) }
                "{ak}" in part -> Board.clubs.values.map { part.replace("{ak}", Phrases.withArticle(it.name)) }
                '{' in part && "{j}" !in part -> emptyList()
                "{j}" in part -> Board.clubs.keys.flatMap { starsOf(it) }.map { part.replace("{j}", it) }
                else -> listOf(part)
            }
        }
        val missing = wanted.filter { Phrases.clip(it) + ".ogg" !in files }
        assertTrue("$missing", missing.size <= 1)
        assertEquals("Mancseszter Junájtid", phrases.pronounce("Manchester United"))
    }

    @Test
    fun strongerTeamWinsMoreOften() {
        listOf(0 to 50, 1 to 65, 2 to 77, 3 to 87, 5 to 93, -2 to 23).forEach { (difference, percent) ->
            val random = Random(1)
            val won = (0 until 20_000).count { Match.play(1, difference, random).homeWon }
            assertTrue("$difference: $won", won / 200.0 in percent - 2.0..percent + 2.0)
        }
    }

    @Test
    fun roundDerbyUsesTheColourOfTheField() {
        val end = game(Phase.UPGRADE, Player("a", "A", 0, pos = 1), Player("b", "B", 1, pos = 9), Player("c", "C", 2, pos = 2))
            .copy(turn = 2, round = 4, settings = Settings(45, quest = true), owners = mapOf("HON" to 0, "FTC" to 1, "MTK" to 1, "RMA" to 2))
        val seen = mutableSetOf<Int>()
        repeat(40) {
            // Mindenki a saját mezője színéből játszik; a harmadiknak nincs piros klubja
            val g = Rules.endTurn(end.copy(clashSeq = it))
            assertEquals(Phase.DERBY, g.phase)
            val by = g.clash!!.by
            seen += by
            assertEquals(by, g.actor)
            assertEquals(listOf("HON"), g.derbyClubs(0).map { c -> c.code })
            assertEquals(listOf("FTC"), g.derbyClubs(1).map { c -> c.code })
            assertEquals(listOf(1 - by), g.rivals())
            val codes = listOf("HON", "FTC")
            val next = Rules.reply(Rules.challenge(g, codes[by], 1 - by), codes[1 - by], Random(it))
            assertEquals(5, next.round)
            assertEquals(1, next.turn)
            assertTrue(next.clash == null)
        }
        assertEquals(setOf(0, 1), seen)
        // Ha nincs két játékos a megfelelő színen, vagy páratlan a kör, elmarad
        assertEquals(null, Rules.endTurn(end.copy(owners = mapOf("HON" to 0, "MTK" to 1))).clash)
        assertEquals(null, Rules.endTurn(end.copy(round = 3)).clash)
    }

    @Test
    fun starsNeedAnArenaAndGetTired() {
        val start = game(Phase.TRANSFER, Player("a", "A", 0, money = million(400)), Player("b", "B", 1, money = million(100)))
            .copy(owners = mapOf("BAR" to 0, "DEB" to 0, "RMA" to 1), levels = mapOf("BAR" to ARENA), hireOne = true)
        assertEquals(listOf("BAR"), start.starable().map { it.code })
        val bar = Board.clubs.getValue("BAR")
        val g = Rules.signStar(start, "BAR", 0)
        assertEquals("Yamal", g.starName("BAR"))
        assertEquals(listOf("Szendrei", "Kocsis"), starsOf("DEB"))
        assertEquals(million(250), g.players[0].money)
        assertEquals(11, g.power(bar))
        assertEquals(million(144), g.ticketOf(bar))
        // A Gólvágó a meccs után pihen egyet, a Vezér nem
        fun play(state: Game) = Rules.reply(Rules.challenge(state.copy(phase = Phase.DERBY, turn = 0), "BAR", 1), "RMA", Random(3))
        val once = play(g)
        assertEquals(0, once.derby!!.star)
        assertEquals(6, once.power(bar))
        val twice = play(once)
        assertEquals(null, twice.derby!!.star)
        assertEquals(11, twice.power(bar))
        val leader = Rules.signStar(once.copy(phase = Phase.TRANSFER, turn = 0, hireOne = true), "BAR", 1)
        assertEquals(once.players[0].money - million(75), leader.players[0].money)
        assertEquals(10, play(leader).power(bar))
        // A sérült sztár két körig nem játszik
        assertEquals(6, leader.copy(injured = mapOf("BAR" to leader.round + 2)).power(bar))
        assertEquals(10, leader.copy(injured = mapOf("BAR" to leader.round - 1)).power(bar))
        assertTrue(Board.clubs.keys.all { starsOf(it).toSet().size == 2 })
    }

    @Test
    fun threeWinsInARowPayExtra() {
        val g = derbyGame(0).let { d -> d.copy(players = d.players.map { it.copy(streak = 2) }) }
        val end = Rules.reply(Rules.challenge(g, "RMA", 1), "HON", Random(1))
        val golden = if (end.derby!!.match!!.golden) 10 else 0
        assertEquals(million(200 + 30 + 50 + golden), end.players.sumOf { it.money })
        assertEquals(listOf(0, 0), end.players.map { it.streak })
    }

    @Test
    fun finishingTheQuestWinsAtOnce() {
        val clubs = listOf("FTC", "HON", "RMA", "MIL", "INT", "VAS", "UTE")
        val stats = Stats(wins = mapOf("HON" to 30), derbyWins = 30)
        val g = game(Phase.UPGRADE, Player("a", "A", 0, quest = Quest.MAGYAR), Player("b", "B", 1, quest = Quest.EDZO, stats = stats))
            .copy(
                settings = Settings(45, quest = true), owners = clubs.associateWith { 1 },
                staff = mapOf("RMA" to listOf(0, 1, 2), "INT" to listOf(0, 1))
            )
        val near = Rules.endTurn(g)
        assertTrue(near.players[1].near && near.winner == null)
        val done = Rules.endTurn(g.copy(staff = g.staff + ("INT" to listOf(0, 1, 2))))
        assertEquals(Phase.REVEAL, done.phase)
        assertEquals(1, done.actor)
        val over = Rules.reveal(done)
        assertEquals(listOf(1, 0), over.ranking())
        assertTrue("Edzőzseni" in over.winReason())
    }

    @Test
    fun questCanBeSwappedOnce() {
        val start = Rules.start(Game(players = players(4), settings = Settings(45, quest = true)), Random(2))
        assertEquals(4, start.players.mapNotNull { it.quest }.toSet().size)
        val g = Rules.swapQuest(start, Random(3))
        assertEquals(4, g.players.mapNotNull { it.quest }.toSet().size)
        assertTrue(g.players[0].quest != start.players[0].quest)
        assertEquals(million(450), g.players[0].money)
        assertTrue(!g.canSwap && start.copy(round = 10).canSwap && !start.copy(round = 11).canSwap)
    }

    /** Kiírja, melyik nagy küldetéssel milyen gyakran nyernek; ebből vannak beállítva a célszámok. */
    @Test
    fun questsAreBalanced() {
        for ((rounds, count, start) in questRounds.flatMap { (r, _) -> (2..4).map { Triple(r, it, 500) } } ) {
            val won = mutableMapOf<Quest, Int>()
            val dealt = mutableMapOf<Quest, Int>()
            val parts = mutableMapOf<Quest, IntArray>()
            var finished = 0
            var length = 0
            val total = if (count == 4) 1500 else 500
            val lengths = mutableListOf<Int>()
            val seat = IntArray(4)
            val income = LongArray(6)
            val owned = LongArray(6)
            val spent = LongArray(6)
            var inner = 0; var innerN = 0; var gold = 0; var goldN = 0
            var matches = 0; var starCount = 0; var loans = 0; var hired = 0; var full = 0; var upset = 0; var uneven = 0; var draws = 0; var lost = 0
            var temples = 0; var firstTemple = 0; var withTemple = 0; var topTicket = 0L; var big = 0; var sells = 0; var templeWins = 0; var ups = 0; var chances = 0
            val reached = IntArray(15)
            val cash = LongArray(4)
            repeat(total) { seed ->
                val random = Random(seed * 7 + rounds * 10_000 + count)
                val people = List(count) { Player("p$it", "J$it", it, bot = BotLevel.HARD, money = million(start)) }
                var game = Rules.start(Game(players = people, settings = Settings(rounds, 1 + seed % 2, quest = true)), random)
                while (game.phase != Phase.OVER && game.round < 250) {
                    val old = game
                    game = Bot.step(game, BotLevel.HARD, random)
                    game.players.forEachIndexed { i, p ->
                        if (p.unlocked && !old.players[i].unlocked) { inner += game.round; innerN++ }
                        if (p.goldOpen && !old.players[i].goldOpen) { gold += game.round; goldN++ }
                    }
                    if (game.clashSeq != old.clashSeq) draws++
                    if (old.phase == Phase.SELL) sells++
                    if (old.phase != Phase.UPGRADE && game.phase == Phase.UPGRADE) chances++
                    if (game.levels.size >= old.levels.size) game.levels.forEach { (c, l) -> if (l > old.level(c)) { ups++; reached[l]++; if (l == 11 && game.levels.values.count { it >= 11 } == 1) { firstTemple += game.round; withTemple++ } } }
                    game.players.forEachIndexed { i, p -> if (p.stats.tickets - old.players[i].stats.tickets >= million(100)) big++ }
                    if (old.phase == Phase.DERBY_REPLY && game.derby?.match != null) {
                        val d = game.derby!!
                        val diff = old.power(Board.clubs.getValue(d.club)) - old.power(Board.clubs.getValue(d.rivalClub!!))
                        matches++
                        if (diff != 0) { uneven++; if ((diff > 0) != d.match!!.homeWon) upset++ }
                    }
                }
                if (game.winner != null) finished++
                seat[game.ranking().first()]++
                game.owners.forEach { (code, _) ->
                    val c = Board.clubs.getValue(code)
                    owned[c.group!!.ordinal]++; spent[c.group!!.ordinal] += game.value(c).toLong(); income[c.group!!.ordinal] += (game.income[code] ?: 0).toLong()
                }
                starCount += game.stars.size
                temples += game.levels.values.count { it >= 11 }
                topTicket += game.players.maxOf { it.stats.bestTicket }
                if (withTemple >= 0 && game.templesOf(game.ranking().first()).isNotEmpty()) templeWins++
                game.players.forEach { loans += it.debts + (if (it.loan) 1 else 0); hired += it.stats.hired; cash[0] += it.money.toLong() }
                full += game.staff.values.count { it.size == 3 }
                length += game.round
                lengths += if (game.winner == null) 999 else game.round
                game.players.forEachIndexed { i, p ->
                    val quest = p.quest!!
                    dealt.merge(quest, 1, Int::plus)
                    if (game.ranking().first() == i) won.merge(quest, 1, Int::plus)
                    val list = parts.getOrPut(quest) { IntArray(4) }
                    quest.tasks.forEachIndexed { n, task -> if (task.done(game, i)) list[n]++ }
                }
            }
            val people = total * count
            println("MERES $rounds/$count/$start hely ${seat.take(count).map { it * 100 * count / total }} kozepso ${inner / maxOf(1, innerN)}. kor ${innerN * 100 / people}% arany ${gold / maxOf(1, goldN)}. kor ${goldN * 100 / people}% sorsolt ${draws * 10 / total}/10 meccs ${matches * 10 / total}/10 meglepetes ${upset * 100 / maxOf(1, uneven)}% igazolas/fo ${hired * 10 / people}/10 teljes keret/fo ${full * 10 / people}/10 sztar/fo ${starCount * 10 / people}/10 kolcson ${loans * 100 / people}% penz ${cash[0] / 2 / people}")
            println("MERES $rounds/$count/$start megterules " + Group.entries.joinToString { g -> val o = g.ordinal; "${g.colour}: ${owned[o] * 10 / total}/10 db ${if (spent[o] == 0L) 0 else income[o] * 100 / spent[o]}%" })
            lengths.sort()
            println("HOSSZ $rounds/$count nemert veget ${lengths.count { it == 999 } * 1000 / total}/1000 negyed ${lengths[total / 4]} fele ${lengths[total / 2]} 90% ${lengths[total * 9 / 10]} 98% ${lengths[total * 98 / 100]}")
            println("MERES $rounds/$count/$start epites templom/jatek ${temples * 10 / total}/10, van templom ${withTemple * 100 / total}% elso ${firstTemple / maxOf(1, withTemple)}. kor, gyoztesnek van ${templeWins * 100 / total}%, legnagyobb jegy ${topTicket / 2 / total} M, 100M+ jegy ${big * 10 / total}/10, eladas ${sells * 10 / total}/10, fejlesztes/fo ${ups * 10 / people}/10, lehetoseg/fo ${chances * 10 / people}/10, szintek ${reached.drop(1).map { it * 10 / total }}")
            println("${if (start == 500) "KULDETES" else "MERES $start"} $rounds/$count VEGE ${finished * 100 / total}% kor ${length / total}%")
            Quest.entries.forEach { q ->
                val n = dealt.getValue(q)
                // 100 az átlagos győzelmi arány
                if (start == 500) println("KULDETES $rounds/$count $q ${(won[q] ?: 0) * 100 * count / n} " + parts.getValue(q).joinToString("/") { "${it * 100 / n}" } + "%")
            }
        }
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
        val cells = Board.outer.indices.map { Board.cell(0, it) } + Board.inner.indices.map { Board.cell(1, it) } +
            Board.gold.indices.map { Board.cell(2, it) }
        for (a in cells) for (b in cells) if (a < b) {
            val (ax, ay) = Board.xy(a)
            val (bx, by) = Board.xy(b)
            val gap = Board.radius(a) + Board.radius(b)
            assertTrue((ax - bx) * (ax - bx) + (ay - by) * (ay - by) > gap * gap)
        }
    }
}
