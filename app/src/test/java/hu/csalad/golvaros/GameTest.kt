package hu.csalad.golvaros

import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.millis
import hu.csalad.golvaros.game.goal
import hu.csalad.golvaros.game.classicStart
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.Show
import hu.csalad.golvaros.game.Play
import hu.csalad.golvaros.game.Move
import hu.csalad.golvaros.game.FINAL_REWARD
import hu.csalad.golvaros.game.DERBY_REWARD
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.Bot
import hu.csalad.golvaros.game.BotLevel
import hu.csalad.golvaros.game.Card
import hu.csalad.golvaros.game.Crazy
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Prize
import hu.csalad.golvaros.game.QuestPick
import hu.csalad.golvaros.game.Group
import hu.csalad.golvaros.game.Beat
import hu.csalad.golvaros.game.Clash
import hu.csalad.golvaros.game.Match
import hu.csalad.golvaros.game.Mission
import hu.csalad.golvaros.game.Quest
import hu.csalad.golvaros.game.QUEST_ROUNDS
import hu.csalad.golvaros.game.STAR_LEVEL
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
import hu.csalad.golvaros.game.COMPLEX
import hu.csalad.golvaros.game.FULL_SEATS
import hu.csalad.golvaros.game.GALACTIC
import hu.csalad.golvaros.game.MAX_LEVEL
import hu.csalad.golvaros.game.builtPrice
import hu.csalad.golvaros.game.capacity
import hu.csalad.golvaros.game.isMilestone
import hu.csalad.golvaros.game.levelNames
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import hu.csalad.golvaros.game.*
import kotlin.random.Random

class GameTest {
    private fun players(count: Int) = List(count) {
        Player(id = "p$it", name = "J$it", pawn = it, bot = BotLevel.entries[it % 3])
    }

    private fun game(phase: Phase, vararg players: Player) = Game(phase = phase, players = players.toList())

    /** Lejátssza a hátralévő tizenegyeseket, mintha mindkét oldalon gép rúgna. */
    private fun Game.kicks(random: Random): Game {
        var g = this
        while (g.phase == Phase.PENALTY) g = Rules.aim(g, g.aimers().first(), Kicker.guess(random), random)
        return g
    }

    @Test
    fun boardHas50Clubs() {
        assertEquals(listOf(32, 22, 18), listOf(Board.outer.size, Board.inner.size, Board.gold.size))
        assertEquals(50, Board.clubs.size)
        assertEquals("KUPA", Board.inner[Board.CUP_POS].code)
        assertEquals("DÖNTŐ", Board.gold[Board.FINAL_POS].code)
        assertEquals(listOf(7, 7, 10, 7, 7, 12), Group.entries.map { g -> Board.clubs.values.count { it.group == g } })
        // Egy színből legfeljebb négy klub van, mind ugyanazon a körön és egyforma áron
        assertEquals(14, Board.clubs.values.mapNotNull { it.hue }.toSet().size)
        Board.clubs.values.groupBy { it.hue }.values.forEach { same ->
            assertTrue(same.size in 3..4 && same.map { Board.ringOf(it.code) to it.group }.toSet().size == 1)
        }
        assertEquals(12, Board.clubs.keys.map { Board.country(it) }.toSet().size)
        assertEquals(14, Board.clubs.keys.count { Board.country(it) == "HU" })
        assertTrue(Board.rivals.all { it.first in Board.clubs && it.second in Board.clubs })
    }

    /** A bábu körönként teljes kört tesz: külső, középső, arany, és megint a külső. */
    @Test
    fun routeIsContinuous() {
        var at = Triple(Board.OUTER, 0, false)
        val path = mutableListOf<Int>()
        repeat(75) { at = Board.next(at.first, at.second, at.third); path += Board.cell(at.first, at.second) }
        assertEquals(Triple(Board.OUTER, 0, false), at)
        assertEquals(listOf(1, 2), path.take(2))
        assertEquals(listOf(31, 0, 100, 101), path.subList(30, 34))
        assertEquals(listOf(121, 100, 200, 201), path.subList(53, 57))
        assertEquals(listOf(217, 200, 0), path.takeLast(3))
    }

    @Test
    fun everyoneStopsAtTheFinal() {
        repeat(60) { seed ->
            val g = Rules.roll(
                game(Phase.ROLL, Player("a", "A", 0, ring = Board.GOLD, pos = 8), Player("b", "B", 1))
                    .copy(owners = mapOf("HON" to 0, "FTC" to 1)), Random(seed)
            )
            assertEquals(1, g.dice.size)
            assertEquals(Board.FINAL_POS, g.players[0].pos)
            assertEquals(Phase.GRAND, g.phase)
        }
    }

    @Test
    fun onlyThreeGoldClubs() {
        val g = game(Phase.ROLL, Player("a", "A", 0, ring = Board.GOLD, pos = 0), Player("b", "B", 1))
            .copy(owners = mapOf("BAR" to 0, "CHE" to 0, "INT" to 0, "LIV" to 1, "HON" to 0))
        val real = (0..60).map { Rules.roll(g, Random(it)) }.first { it.field.code == "RMA" }
        assertEquals(million(820), real.players[0].money)
        assertTrue("RMA" !in real.owners)
        assertTrue(!g.canTrade(Trade(1, "HON", "LIV")))
        assertTrue(g.canTrade(Trade(1, "BAR", "LIV")))
    }

    @Test
    fun questsNeverConflictAndCanBeChosen() {
        assertEquals(20, Quest.entries.size)
        val five = Rules.start(
            Game(players = List(4) { Player("p$it", "J$it", it, bot = if (it == 3) BotLevel.HARD else null) },
                settings = Settings(45, quest = true, pick = QuestPick.FIVE)), Random(1)
        )
        assertEquals(Phase.CHOOSE, five.phase)
        assertEquals(20, five.players.flatMap { it.offers }.toSet().size)
        var g = five
        five.players.indices.filter { five.players[it].bot == null }.reversed().forEach { i -> g = Rules.choose(g, i, g.players[i].offers[2], Random(1)) }
        assertEquals(Phase.ROLL, g.phase)
        assertEquals(4, g.players.mapNotNull { it.quest }.toSet().size)
        val free = Rules.start(five.copy(settings = five.settings.copy(pick = QuestPick.FREE)), Random(1))
        val human = free.players.indices.filter { free.players[it].bot == null }
        val one = Rules.choose(free, human[0], Quest.JEGY, Random(1))
        assertTrue(runCatching { Rules.choose(one, human[1], Quest.JEGY, Random(1)) }.isFailure)
    }

    @Test
    fun warningsFollowTheQuest() {
        val g = game(Phase.BUY, Player("a", "A", 0, quest = Quest.JEGY), Player("b", "B", 1, quest = Quest.EDZO))
            .copy(settings = Settings(45, quest = true), owners = mapOf("CHE" to 0, "HON" to 0, "KVA" to 0))
        fun club(code: String) = Board.clubs.getValue(code)
        val spread = Quest.JEGY.tasks[0]
        assertEquals(6, spread.target(g))
        assertEquals(3, spread.progress(g, 0))
        // A harmadik piros klub már nem számít, a narancs igen
        assertTrue(!g.needs(0, club("VAS")) && g.needs(0, club("MTK")) && g.needs(0, club("TOT")))
        assertEquals(2, g.sameHue(0, club("VAS")))
        assertTrue(g.misses(0, club("CHE")))
        // Hat klub sem elég, ha egy kör kimarad
        val two = g.copy(owners = listOf("HON", "KVA", "MTK", "ZTE", "PAK", "CHE", "BAR").associateWith { 0 })
        assertEquals(5, spread.progress(two, 0))
        assertTrue(spread.done(two.copy(owners = two.owners + ("ROM" to 0)), 0))
        assertTrue("középső" in Quest.JEGY.hint(two, 0)!!)
    }

    /** Amire a játék azt írja, hogy kell, az tényleg közelebb visz: teljesen kiépített klubokkal több lenne meg a feladatból. */
    @Test
    fun neededClubsReallyHelp() {
        val random = Random(12)
        val all = Board.clubs.keys.toList()
        fun full(g: Game): Game {
            val own = g.clubsOf(0).map { it.code }
            val won = own.associateWith { 1 }
            return g.copy(
                levels = own.associateWith { 14 }, stars = own.associateWith { 0 }, staff = own.associateWith { listOf(0, 1, 2) },
                players = g.players.mapIndexed { i, p ->
                    if (i > 0) p else p.copy(stats = p.stats.copy(
                        wins = p.stats.wins + won, goals = p.stats.goals + won, finalClubs = p.stats.finalClubs + own,
                        ticketRings = p.stats.ticketRings + own.map { Board.ringOf(it) }
                    ))
                }
            )
        }
        var yes = 0
        var no = 0
        Quest.entries.forEach { quest ->
            repeat(60) {
                val own = all.shuffled(random).take(random.nextInt(0, 9))
                val past = all.shuffled(random).take(random.nextInt(0, 3))
                val stats = hu.csalad.golvaros.game.Stats(wins = past.associateWith { 1 }, goals = past.associateWith { 1 })
                val g = game(Phase.BUY, Player("a", "A", 0, quest = quest, stats = stats), Player("b", "B", 1), Player("c", "C", 2))
                    .copy(settings = Settings(45, quest = true), owners = own.associateWith { 0 })
                (all - own.toSet()).map { Board.clubs.getValue(it) }.forEach { club ->
                    val why = g.why(0, club)
                    if (why == null) no++ else {
                        yes++
                        val more = g.copy(owners = g.owners + (club.code to 0))
                        assertTrue("${quest.title} ${club.name} $own $past: $why", quest.tasks.any {
                            it.progress(g, 0) < it.target(g) && it.progress(full(more), 0) > it.progress(full(g), 0)
                        })
                        assertTrue(why, "(" !in why && "null" !in why)
                    }
                }
            }
        }
        println("KELL igen $yes, nem $no")
        assertTrue(yes > 1000 && no > 1000)
    }

    /** Minden küldetésnek minden helyzetben van értelmes tippje. */
    @Test
    fun hintsAlwaysMakeSense() {
        Quest.entries.forEach { quest ->
            repeat(6) { seed ->
                val random = Random(seed)
                var g = Rules.start(Game(players = players(3).map { it.copy(bot = BotLevel.HARD) }, settings = Settings(45, quest = true)), random)
                g = g.copy(players = g.players.mapIndexed { i, p -> if (i == 0) p.copy(quest = quest) else p })
                repeat(seed * 90) { if (g.playing) g = Bot.step(g, BotLevel.HARD, random) }
                quest.tasks.filter { !it.done(g, 0) }.forEach { task ->
                    val hint = task.hint(g, 0)
                    assertTrue(hint, hint.length in 15..190 && "null" !in hint && "(" !in hint && " 0 " !in " $hint")
                    if (seed == 2) println("TIPP ${quest.title}: $hint")
                }
            }
        }
    }

    @Test
    fun derbyClubsTakeTurns() {
        var g = game(Phase.DERBY, Player("a", "A", 0), Player("b", "B", 1))
            .copy(owners = mapOf("RMA" to 0, "HON" to 0, "FTC" to 0, "BAR" to 1))
        val seen = mutableListOf<String>()
        repeat(6) {
            val club = g.derbyClubs(0).maxBy { c -> g.power(c) }.code
            seen += club
            assertEquals(listOf("BAR"), g.derbyClubs(1).map { c -> c.code })
            g = Rules.reply(Rules.challenge(g, club, 1), "BAR", Random(it)).kicks(Random(it)).copy(phase = Phase.DERBY, turn = 0)
        }
        assertEquals(setOf("RMA", "HON", "FTC"), seen.take(3).toSet())
        assertEquals(setOf("RMA", "HON", "FTC"), seen.drop(3).toSet())
        // Pihenő klubbal nem lehet kihívni, de a Nagydöntőre igen
        val rest = g.copy(players = g.players.mapIndexed { i, p -> if (i == 0) p.copy(used = setOf("RMA")) else p })
        assertTrue(runCatching { Rules.challenge(rest, "RMA", 1) }.isFailure)
        val final = Rules.grand(rest.copy(phase = Phase.GRAND), 1, Random(1), "RMA").kicks(Random(1))
        assertEquals(setOf("RMA"), final.players[0].used)
    }

    @Test
    fun thirdClubOfAColourNeverHelps() {
        val reds = Board.clubs.values.groupBy { it.hue }.values.first { it.size >= 3 }
        Quest.entries.filter { q -> q.tasks.none { it.kind == hu.csalad.golvaros.game.Kind.PAIRS } }.forEach { quest ->
            val g = game(Phase.BUY, Player("a", "A", 0, quest = quest), Player("b", "B", 1))
                .copy(settings = Settings(45, quest = true), owners = mapOf(reds[0].code to 0))
            assertTrue(quest.name, g.needs(0, reds[1]))
            assertFalse(quest.name, g.copy(owners = g.owners + (reds[1].code to 0)).needs(0, reds[2]))
        }
    }

    @Test
    fun taskRewardIsPaidOnce() {
        val g = game(Phase.UPGRADE, Player("a", "A", 0, money = 0, quest = Quest.EDZO), Player("b", "B", 1, quest = Quest.JEGY))
            .copy(settings = Settings(45, quest = true), owners = listOf("RMA", "HON", "FTC", "KVA", "VAS").associateWith { 0 }, staff = listOf("RMA", "HON", "FTC", "KVA", "VAS").associateWith { listOf(0, 1, 2) }, levels = mapOf("RMA" to GALACTIC), stars = mapOf("RMA" to 1))
        val once = Rules.endTurn(g)
        // Öt teljes keret és tizennégyes erő: két kész feladat
        assertEquals(million(60), once.players[0].money)
        val again = Rules.endTurn(once.copy(phase = Phase.UPGRADE, turn = 0))
        assertEquals(million(60), again.players[0].money)
    }

    @Test
    fun cityRaceStartsEveryFiveRoundsAndPaysTheFirst() {
        val end = game(Phase.UPGRADE, Player("a", "A", 0, money = million(100), pos = 1), Player("b", "B", 1, money = 0)).copy(turn = 1, round = 4)
        val g = Rules.endTurn(end)
        assertTrue(g.race != null && Rules.endTurn(end.copy(round = 5)).race == null)
        val bought = Rules.buy(g.copy(phase = Phase.BUY, race = hu.csalad.golvaros.game.Race.BUY, turn = 0))
        assertEquals(million(144), bought.players[0].money)
        assertEquals(null, bought.race)
    }


    @Test
    fun eternalDerbyPaysDouble() {
        val g = game(Phase.DERBY, Player("a", "A", 0, money = 0), Player("b", "B", 1, money = 0))
            .copy(owners = mapOf("UTE" to 0, "FTC" to 1))
        val end = Rules.reply(Rules.challenge(g, "UTE", 1), "FTC", Random(1)).kicks(Random(1))
        val golden = if (end.derby!!.match!!.shootout) 10 else 0
        assertTrue(end.derby!!.eternal)
        assertEquals(million(60 + golden), end.players.sumOf { it.money })
        assertEquals(1, end.players.sumOf { it.stats.eternal.values.sum() })
        assertEquals("A legtöbb megnyert rangadó", end.awards().last().title)
    }
    @Test
    fun moneyFormat() {
        assertEquals("100 M", money(million(100)))
        assertEquals("7,5 M", money(15))
        assertEquals("–0,5 M", money(-1))
        assertEquals(15, upgradePrice(Board.clubs.getValue("ROM")))
        val real = Board.clubs.getValue("RMA")
        assertEquals(listOf(6, 12, 18, 24, 30, 36, 42, 48, 54, 60).map(::million), (0..9).map { ticket(real, it) })
        assertEquals(million(10), ticket(Board.clubs.getValue("FTC"), MAX_LEVEL))
        assertEquals(listOf(0, 11_000, 11_000, 22_043), (3..6).map { seats("FTC", it) })
        assertEquals(10, levelNames.size)
        assertEquals(listOf(STAR_LEVEL, ARENA, FULL_SEATS, COMPLEX, GALACTIC), (0..MAX_LEVEL).filter(::isMilestone))
        assertTrue(Board.clubs.keys.all { Board.field(Board.cellOf(it)).code == it && capacity(it) > 0 })
    }

    @Test
    fun botGamesAlwaysFinish() {
        val phases = mutableSetOf<Phase>()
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
                    else Settings(QUEST_ROUNDS, dice = 1 + seed / 8 % 2, quest = true, pick = QuestPick.entries[seed % 3])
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
                game.wheel?.let { prizes += it.prize }
                game.crazy?.let { crazies += it }
                val before = game
                game = Bot.step(game, game.players[game.actor].bot!!, random)
                // A közvetítés minden helyzetben értelmes, és nem lóg túl az animáción
                val lines = Commentary.script(phrases, before, game, steps.toLong())
                val end = Timeline(before, game).end
                Commentary.script(phrases, before, game, steps.toLong(), solid = true).forEach { line ->
                    assertTrue(line.text, line.text.isNotBlank() && '{' !in line.text && line.at in -200..end + 500)
                    spoken += line.text
                }
                lines.forEach { line ->
                    assertTrue(line.text, line.text.isNotBlank() && '{' !in line.text && !Regex("\\bnull\\b").containsMatchIn(line.text) && line.at in -200..end + 500)
                    spoken += line.text
                }
                assertTrue(game.players.all { it.money >= 0 })
                assertTrue(game.owners.values.all { it in game.players.indices })
                assertTrue(game.owners.keys.containsAll(game.levels.keys))
                assertTrue(game.owners.keys.containsAll(game.staff.keys))
                assertTrue(game.players.indices.all { game.goldOf(it) <= 3 })
                assertTrue(++steps < 12_000)
            }
            if (game.winner == null && !game.settings.quest) assertEquals(game.settings.rounds, game.round)
            else if (game.winner != null) assertEquals(game.winner, game.ranking().first())
            if (game.awards().size >= 3) inner++
            val json = Json.encodeToString(game)
            assertEquals(game, Json.decodeFromString<Game>(json))
            assertTrue(json.length < 30_000)
        }
        assertTrue("$inner", inner > 300)
        // Minden lépésfajta és kártya előfordult a próbajátékokban
        // Az eladás ritka, azt külön teszt nézi
        println("MONDATOK ${spoken.size}")
        spoken.shuffled(Random(5)).take(45).forEach { println("MONDAT $it") }
        println("HIANYZO_FAZIS ${Phase.entries.toSet() - phases}")
        assertEquals(emptySet<Phase>(), Phase.entries.toSet() - phases - setOf(Phase.LOBBY, Phase.OVER, Phase.SELL))
        assertEquals(Prize.entries.toSet(), prizes)
        assertEquals(Crazy.entries.toSet(), crazies)
    }

    /** Kiírja, milyen gyakran sikerülnek a küldetések; ebből van beállítva a célszámuk. */
    @Test
    fun missionsAreDoableButNotCertain() {
        for ((rounds, dice) in listOf(30 to 2, 50 to 2, 30 to 1, 50 to 1)) {
            val done = mutableMapOf<Mission, MutableList<Boolean>>()
            var loans = 0
            var trophies = 0
            var worth = 0L
            repeat(300) { seed ->
                val random = Random(seed + rounds * 10_000 + dice)
                val people = List(2 + seed % 3) { Player("p$it", "J$it", it, bot = BotLevel.MEDIUM) }
                var game = Rules.start(Game(players = people, settings = Settings(rounds = rounds, dice = dice)), random)
                assertEquals(people.size, game.players.map { it.mission }.toSet().size)
                while (game.phase != Phase.OVER) game = Bot.step(game, BotLevel.MEDIUM, random)
                game.report!!.missions.forEach { done.getOrPut(it.mission) { mutableListOf() } += it.done }
                if (game.players.any { it.debts > 0 }) loans++
                trophies += game.trophies.size
                worth += game.players.indices.sumOf { game.worth(it) } / game.players.size / 2
                assertTrue(game.winReason().isNotEmpty())
            }
            println("KULDETES $rounds/$dice X KOLCSON ${loans * 100 / 1500}%")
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
            Player("b", "B", 1, money = million(90), mission = Mission.DERBY, stats = Stats(derbyWins = 3))
        ).copy(turn = 1, round = 30)
        val g = Rules.endTurn(last)
        assertEquals(Phase.OVER, g.phase)
        assertEquals(1, g.ranking().first())
        assertEquals(million(140), g.worth(1))
        assertTrue("küldetés" in g.winReason())
    }

    @Test
    fun buyingAndTicket() {
        val a = Player("a", "A", 0, money = million(100), pos = 8)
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
        val g = Rules.roll(game(Phase.ROLL, Player("a", "A", 0, money = million(100), pos = 31), Player("b", "B", 1, money = million(100))), Random(1))
        assertTrue(g.log.any { "STARTon" in it })
        assertTrue(g.players[0].money >= million(150))
    }

    @Test
    fun brokePlayerGetsLoanThenChoosesWhatToSell() {
        // Minden klub a másiké, a legdrágább szinten; csak kettő az első játékosé
        val owners = Board.clubs.keys.associateWith { 1 } + mapOf("HON" to 0, "FTC" to 0)
        val levels = Board.clubs.keys.associateWith { ARENA } - "HON" - "FTC"
        val start = game(Phase.ROLL, Player("a", "A", 0, money = 2, pos = 18), Player("b", "B", 1, money = 0))
            .copy(owners = owners, levels = levels)
        // Kihívó Kis Arénában 9 M a jegy: a kölcsönnel kijön
        val paid = (0..50).map { Rules.roll(start, Random(it)) }.first { it.field.group == Group.KIHIVO && !it.spin && it.wheel == null }
        assertEquals(million(9), paid.players[1].money)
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

    @Test
    fun trophyIsWorthDouble() {
        val g = game(Phase.TROPHY, Player("a", "A", 0, ring = Board.GOLD, pos = 3), Player("b", "B", 1))
        val bought = Rules.buyTrophy(g)
        assertEquals(million(740), bought.players[0].money)
        assertEquals(million(860), bought.worth(0))
    }

    @Test
    fun crazyRoundsChangePricesAndTickets() {
        val g = game(Phase.BUY, Player("a", "A", 0, pos = 8), Player("b", "B", 1)).copy(crazy = Crazy.AKCIO)
        assertEquals(million(797), Rules.buy(g).players[0].money)
        val start = game(Phase.ROLL, Player("a", "A", 0, pos = 18), Player("b", "B", 1, money = 0))
            .copy(owners = Board.clubs.keys.associateWith { 1 }, crazy = Crazy.TELT_HAZ)
        val paid = (0..80).map { Rules.roll(start, Random(it)) }.first { it.wheel == null && Board.field(it.move!!.path.last()).group == Group.KIHIVO }
        assertEquals(million(3), paid.players[1].money)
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
        assertTrue(Rules.pass(six).wheel != null)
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
        assertEquals(listOf(3, 3, 4, 4, 5, 6), listOf(0, ARENA, FULL_SEATS, ROOF, COMPLEX, GALACTIC).map { at(it).power(aja) })
        assertEquals(listOf(900, 910, 910, 920), listOf(FULL_SEATS, ROOF, COMPLEX, GALACTIC).map { Rules.endTurn(at(it)).players[0].money / 2 })
        // A legfelső szintről nincs tovább
        assertTrue(at(MAX_LEVEL).copy(turn = 0).upgradable().isEmpty())
        // A teljes út ára a klub árának négy és félszerese
        assertEquals(million(45), builtPrice(aja, MAX_LEVEL))
    }

    @Test
    fun questModeHasNoRoundLimitButCanEndTogether() {
        val stats = Stats(derbyWins = 3)
        val g = game(Phase.ROLL, Player("a", "A", 0, quest = Quest.TEMPLOM), Player("b", "B", 1, quest = Quest.EDZO, stats = stats), Player("c", "Robi", 2, bot = BotLevel.EASY, quest = Quest.JEGY))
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
        val prices = Board.clubs.values.flatMap { club -> (0..MAX_LEVEL).flatMap { l -> ticket(club, l).let { t -> if (l < STAR_LEVEL) listOf(t) else listOf(t, t * 3 / 2) } } }
            .flatMap { listOf(it, maxOf(it + 1, (it * 6 / 5 + 1) / 2 * 2)) }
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

    private fun derbyGame() = game(
        Phase.DERBY, Player("a", "A", 0, money = million(100), pos = 28), Player("b", "B", 1, money = million(100), derbyBonus = true)
    ).copy(owners = mapOf("RMA" to 0, "HON" to 1), staff = mapOf("RMA" to listOf(0, 1, 2)))

    @Test
    fun derbyPaysTheWinner() {
        repeat(100) { seed ->
            val asked = Rules.challenge(derbyGame(), "RMA", 1)
            assertEquals(1, asked.actor)
            val g = Rules.reply(asked, "HON", Random(seed)).kicks(Random(seed))
            val derby = g.derby!!
            val match = derby.match!!
            val home = match.score(true)
            val away = match.score(false)
            assertTrue(home != away || match.shootout)
            assertEquals(match.reel >= 0, g.kick != null)
            val prize = if (match.shootout) 140 else 130
            assertEquals(million(if (match.homeWon) prize else 100), g.players[0].money)
            assertEquals(million(if (match.homeWon) 100 else prize), g.players[1].money)
            assertTrue(match.millis in 12_000L..42_000L)
            assertTrue("${derby.millis}", derby.millis in (if (match.reel < 0) 30_000L else 10_000L)..35_500L)
            assertEquals(Show.of(derby)!!.shots, Show.of(derby)!!.shots)
            assertTrue(!g.players[1].derbyBonus)
        }
    }

    @Test
    fun solidMatchTellsTheRealScore() {
        val plays = mutableSetOf<Play>()
        val lengths = mutableMapOf<Boolean, MutableList<Long>>()
        repeat(4_000) { seed ->
            val random = Random(seed)
            val match = Match.play(seed, random.nextInt(-4, 5), random, listOf(null, 0, 1).random(random), listOf(null, 0, 1).random(random))
            val derby = Derby("FTC", 1, "BAR", if (seed % 3 == 0) FINAL_REWARD else DERBY_REWARD, match = match, eternal = seed % 3 == 1)
            val show = Show.of(derby)!!
            // A jelenetek sorban jönnek, hézag és átfedés nélkül, és a döntő gól mindig látszik
            var at = show.intro
            show.shots.forEach { shot ->
                assertEquals(at, shot.start)
                assertTrue(shot.hit in 1 until shot.length - shot.replays * Show.REPLAY)
                at += shot.length
                plays += shot.play
            }
            assertEquals(at, show.finale)
            assertTrue(show.shots.map { it.scene } == show.shots.map { it.scene }.sorted() && show.shots.size in 2..6)
            if (match.reel < 0) assertEquals(1, show.shots.count { it.replays > 0 && match.film[it.scene].home == match.homeWon && match.film[it.scene].goal }.coerceAtMost(1))
            assertTrue(derby.classicStart(match.film.size) + (if (match.reel < 0) Match.ENDING else 0L) <= derby.millis)
            // A régi megjelenítésben is marad idő minden jelenetre
            match.film.indices.forEach {
                val gap = derby.classicStart(it + 1) - derby.classicStart(it)
                assertTrue("$gap", match.reel >= 0 || gap >= if (match.film[it].beat == Beat.CARD) 1_300 else 2_200)
            }
            assertEquals(match.reel >= 0, show.open)
            if (match.reel < 0) lengths.getOrPut(show.big) { mutableListOf() } += derby.millis
        }
        assertEquals(Play.entries.toSet() - Play.PENALTY, plays)
        println("RANGADO rovid ${lengths[false]!!.min()}..${lengths[false]!!.max()} atlag ${lengths[false]!!.average()} nagy ${lengths[true]!!.min()}..${lengths[true]!!.max()} atlag ${lengths[true]!!.average()}")
        assertTrue(lengths[false]!!.all { it in 30_000L..35_500L })
        assertTrue(lengths[true]!!.all { it in 50_000L..69_000L })
    }

    @Test
    fun oldRoomsOpenWithFullAnimations() {
        val old = Json { ignoreUnknownKeys = true }.decodeFromString<Settings>("""{"rounds":45,"quest":true}""")
        assertEquals(Tempo.FULL, old.tempo)
        // Kikapcsolt animációnál csak a meccs, a kerék és a sorsolás állítja meg a játékot
        val before = game(Phase.ROLL, Player("a", "A", 0), Player("b", "B", 1)).copy(settings = Settings(tempo = Tempo.OFF))
        val after = before.copy(rollSeq = before.rollSeq + 1, move = Move(9, 0, listOf(1, 2, 3)))
        assertEquals(300L, Timeline(before, after).end)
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
    }

    @Test
    fun orderNeverChanges() {
        var g = Rules.start(Game(players = players(4), settings = Settings(45, quest = true)), Random(4))
        val order = mutableListOf<Int>()
        repeat(12) { order += g.turn; g = Rules.skip(g) }
        assertEquals(List(12) { it % 4 }, order)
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
        // A családnak javítható szavak: ragozva és nagy kezdőbetűvel is
        val fixes = mapOf(Spoken.KAPUS to "kapuss", Spoken.TAPSOL to "tappsol", Spoken.LYON to "Lijon")
        assertEquals("Kapussra lő a Lijon, tappsol az Újpest!", phrases.pronounce("Kapusra lő a Lyon, tapsol az Újpest!", fixes))
        assertEquals("Kapusra lő a Lion!", phrases.pronounce("Kapusra lő a Lyon!", mapOf(Spoken.KAPUS to "kapus", Spoken.LYON to "Lion")))
    }

    @Test
    fun strongerTeamWinsMoreOften() {
        val wins = listOf(-2, 0, 1, 2, 3, 5).map { difference ->
            val random = Random(1)
            var open = 0
            val won = (0 until 20_000).count {
                val m = Match.play(1, difference, random)
                if (m.reel < 0) return@count m.homeWon
                open++
                val edge = (difference / 3f).coerceIn(-1f, 1f)
                fun goal(home: Boolean) = Kicker.kick(1, home, true, Kicker.guess(random), Kicker.guess(random), if (home) edge else -edge, if (home) -edge else edge, random).goal
                val spot = m.spot
                val gap = m.score(true) - m.score(false) + (if (spot != null && goal(spot)) (if (spot) 1 else -1) else 0)
                if (gap != 0) return@count gap > 0
                var duel = Duel(false, true)
                while (!duel.decided) duel = duel.copy(home = !duel.home, kicks = duel.kicks + Kick(1, duel.home, Aim(0f, 0f), Aim(0f, 0f), if (goal(duel.home)) Beat.GOAL else Beat.SAVE, false))
                duel.goals(true) > duel.goals(false)
            }
            println("ESELY $difference: ${won / 200} tizenegyessel ${open / 200}%")
            won / 200
        }
        assertEquals(wins.sorted(), wins)
        assertTrue(wins[0] in 18..34 && wins[1] in 48..52 && wins[3] in 66..82 && wins[5] in 82..95)
    }

    @Test
    fun roundDerbyIsFreeForAll() {
        val end = game(Phase.UPGRADE, Player("a", "A", 0), Player("b", "B", 1), Player("c", "C", 2))
            .copy(turn = 2, round = 4, settings = Settings(45, quest = true), owners = mapOf("HON" to 0, "FTC" to 1, "MTK" to 1))
        val seen = mutableSetOf<Int>()
        repeat(40) {
            val g = Rules.endTurn(end.copy(clashSeq = it))
            assertEquals(Phase.DERBY, g.phase)
            val by = g.clash!!.by
            seen += by
            assertEquals(by, g.actor)
            assertEquals(setOf("FTC", "MTK"), g.derbyClubs(1).map { c -> c.code }.toSet())
            assertEquals(listOf(1 - by), g.rivals())
            val codes = listOf("HON", "MTK")
            val next = Rules.reply(Rules.challenge(g, codes[by], 1 - by), codes[1 - by], Random(it)).kicks(Random(it))
            assertEquals(5, next.round)
            assertEquals(0, next.turn)
            assertTrue(next.clash == null)
            assertEquals(setOf("MTK"), next.players[1].used)
        }
        // Akinek nincs klubja, nem lehet kihívó
        assertEquals(setOf(0, 1), seen)
        assertEquals(null, Rules.endTurn(end.copy(owners = mapOf("FTC" to 1, "MTK" to 1))).clash)
        assertEquals(null, Rules.endTurn(end.copy(round = 3)).clash)
    }


    @Test
    fun starsNeedAnArenaAndGetTired() {
        val lots = listOf(Lot(Ware.STAR, StarRef("BAR", 0)), Lot(Ware.STAR, StarRef("RMA", 1)), Lot(Ware.PLAYER, kind = 2), Lot(Ware.COACH, kind = Coach.MOTIVATOR.ordinal), Lot(Ware.TALENT))
        val start = game(Phase.UPGRADE, Player("a", "A", 0, money = million(400)), Player("b", "B", 1, money = million(100)))
            .copy(owners = mapOf("BAR" to 0, "DEB" to 0, "RMA" to 1), levels = mapOf("BAR" to ARENA), market = lots)
        assertEquals(listOf("BAR"), start.lotClubs(lots[0]).map { it.code })
        val bar = Board.clubs.getValue("BAR")
        val g = Rules.sign(start, 0, "BAR")
        assertEquals("Yamal", g.starName("BAR"))
        assertEquals(million(250), g.players[0].money)
        // A hazatérő sztár eggyel erősebb, és egy körben csak egyszer lehet igazolni
        assertEquals(12, g.power(bar))
        assertEquals(million(54), g.ticketOf(bar))
        assertTrue(g.signed && !g.canDeal && g.market[0].sold == 0 && g.signing!!.after == 12)
        fun play(state: Game) = Rules.reply(Rules.challenge(state.copy(phase = Phase.DERBY, turn = 0, players = state.players.map { it.copy(used = emptySet()) }), "BAR", 1), "RMA", Random(3)).kicks(Random(3))
        val once = play(g)
        assertEquals(0, once.derby!!.star)
        assertEquals("Yamal", once.derby!!.starName)
        assertEquals(6, once.power(bar))
        assertEquals(12, play(once).power(bar))
        // A Motivátor sztárja nem pihen
        assertEquals(12, play(g.copy(coaches = mapOf("BAR" to Coach.MOTIVATOR))).power(bar))
        // Idegen klub Vezére a régi sztár helyére, akiért a bank a fél árát adja
        val leader = Rules.sign(once.copy(phase = Phase.UPGRADE, turn = 0, signed = false), 1, "BAR")
        assertEquals(once.players[0].money - million(75), leader.players[0].money)
        assertEquals("Bellingham", leader.starName("BAR"))
        assertEquals(10, play(leader).power(bar))
        assertEquals(6, leader.copy(injured = mapOf("BAR" to leader.round + 2)).power(bar))
        // A sztár átvihető a másik arénás klubhoz, és a fáradtsága is vele megy
        val two = once.copy(phase = Phase.ROLL, turn = 0, levels = once.levels + ("DEB" to ARENA))
        val moved = Rules.moveStar(two, "BAR", "DEB")
        assertEquals("Yamal", moved.starName("DEB"))
        assertTrue("BAR" !in moved.stars && "DEB" in moved.tired && moved.moved)
        assertEquals(7, moved.copy(tired = emptySet()).power(Board.clubs.getValue("DEB")))
        assertTrue(Board.clubs.keys.all { starsOf(it).toSet().size == 2 })
    }

    @Test
    fun coachesAndRolesHelp() {
        val g = game(Phase.UPGRADE, Player("a", "A", 0, money = million(500)), Player("b", "B", 1))
            .copy(owners = mapOf("FTC" to 0, "HON" to 1), market = listOf(Lot(Ware.COACH, kind = 0), Lot(Ware.PLAYER, kind = 1)))
        val ftc = Board.clubs.getValue("FTC")
        val coach = Rules.sign(g, 0, "FTC")
        assertEquals(million(455), coach.players[0].money)
        assertEquals(listOf(2, 4), listOf(false, true).map { coach.derbyPower(ftc, 0, it) })
        assertEquals(listOf(3, 4), listOf(false, true).map { Rules.sign(g, 1, "FTC").derbyPower(ftc, 0, it) })
        // Teljes keret: három játékos és az összeszokottság
        assertEquals(6, g.copy(staff = mapOf("FTC" to listOf(0, 1, 2))).power(ftc))
        assertEquals(3, g.copy(coaches = mapOf("FTC" to Coach.UZLETEMBER)).ticketOf(ftc))
        // Az IGAZ mezőn minden féláron van
        assertEquals(million(45) / 2, g.copy(sale = true).lotPrice(g.market[0]))
        val full = g.copy(owners = listOf("FTC", "MTK", "VAS", "DEB").associateWith { 0 }, coaches = listOf("MTK", "VAS", "DEB").associateWith { Coach.TANAR })
        assertEquals(setOf("MTK", "VAS", "DEB"), full.lotClubs(full.market[0]).map { it.code }.toSet())
    }

    @Test
    fun talentGrowsIntoAStar() {
        var g = game(Phase.UPGRADE, Player("a", "A", 0, money = million(500)), Player("b", "B", 1))
            .copy(settings = Settings(30), owners = mapOf("FTC" to 0, "HON" to 1), market = listOf(Lot(Ware.TALENT)))
        g = Rules.sign(g, 0, "FTC", "Réka#1:", true)
        assertEquals("Réka", g.talents.single().name)
        assertEquals(million(490), g.players[0].money)
        val ftc = Board.clubs.getValue("FTC")
        val powers = mutableListOf<Int>()
        repeat(9) { g = Rules.endTurn(g.copy(phase = Phase.UPGRADE, turn = 1)); powers += g.power(ftc) }
        assertEquals(listOf(2, 2, 3, 3, 3, 4, 4, 4, 7), powers)
        assertTrue(g.hasStar("FTC") && g.ace("FTC")!!.own && g.signing!!.name == "Réka")
        // Cserébe is adható, a klub eladásakor pedig a gazdájánál marad
        val away = Rules.answer(Rules.offer(g.copy(phase = Phase.ROLL, turn = 0, traded = false), Trade(1, "#1", null, -million(10))), true)
        assertEquals(1, away.talents.single().owner)
        assertEquals("HON", away.talents.single().club)
        val sold = Rules.sell(g.copy(phase = Phase.SELL, turn = 0, due = Due(million(5), null, "x")), "FTC")
        assertEquals(0, sold.talents.single().owner)
        assertEquals(null, sold.talents.single().club)
        assertEquals(million(60), Rules.sellTalent(g.copy(phase = Phase.ROLL, turn = 0), 1).players[0].money - g.players[0].money)
        // A gólja számít az év felfedezettjéhez
        val scored = g.copy(talents = g.talents.map { it.copy(goals = 3) })
        assertEquals("Réka, 3 gól", scored.awards().first { it.title == "Az év felfedezettje" }.text)
    }

    @Test
    fun secretAuctionGoesToTheHighestBid() {
        val stars = listOf(StarRef("BAR", 0), StarRef("ROM", 0), StarRef("RMA", 0))
        val g = game(Phase.AUCTION, Player("a", "A", 0, money = million(500)), Player("b", "B", 1, money = million(300)), Player("c", "C", 2))
            .copy(owners = mapOf("FTC" to 0, "BAR" to 1, "HON" to 2), levels = mapOf("FTC" to ARENA, "BAR" to ARENA), auction = Auction(1, stars, mapOf(2 to listOf(0, 0, 0))))
        assertEquals(listOf(0, 1), g.bidders())
        assertTrue(runCatching { Rules.bid(g, 0, listOf(million(74), 0, 0)) }.isFailure)
        assertTrue(runCatching { Rules.bid(g, 1, listOf(million(200), million(120), 0)) }.isFailure)
        val one = Rules.bid(g, 1, listOf(million(100), million(60), 0))
        assertEquals(Phase.AUCTION, one.phase)
        // Egyenlő ajánlatnál a szegényebb nyer; akinek egy arénája van, egy sztárt vihet
        val end = Rules.bid(one, 0, listOf(million(100), million(50), 0))
        assertEquals(Phase.ROLL, end.phase)
        assertEquals(listOf(1, 0, null), end.auction!!.winners)
        assertEquals(listOf("BAR", "FTC", null), end.auction!!.clubs)
        assertEquals(listOf(450, 200), end.players.take(2).map { it.money / 2 })
        assertEquals(stars[1], end.starOf("FTC"))
        // A határidőnap az 5. kör elején nyílik, ha van kinek licitálnia
        val before = g.copy(phase = Phase.UPGRADE, auction = null, turn = 2, round = 4)
        assertEquals(Phase.AUCTION, Rules.endTurn(before).phase)
        assertEquals(Phase.ROLL, Rules.endTurn(before.copy(levels = emptyMap())).phase)
        assertEquals(Phase.ROLL, Rules.endTurn(before.copy(round = 5)).phase)
    }

    @Test
    fun penaltiesAreTakenByThePlayers() {
        val random = Random(4)
        var spots = 0
        var duels = 0
        repeat(300) { seed ->
            var g = Rules.reply(Rules.challenge(derbyGame(), "RMA", 1), "HON", Random(seed))
            val open = g.phase == Phase.PENALTY
            assertEquals(open, g.derby!!.match!!.reel >= 0)
            if (!open) return@repeat
            assertEquals(million(200), g.players.sumOf { it.money })
            if (g.duel!!.spot) spots++ else duels++
            while (g.phase == Phase.PENALTY) {
                assertEquals(setOf(g.shooter, g.goalie), setOf(0, 1))
                val later = Rules.aim(g, g.goalie, Kicker.guess(random), random)
                assertEquals(listOf(g.shooter), later.aimers())
                val before = g
                g = Rules.aim(later, later.shooter, Kicker.guess(random), random)
                val time = Timeline(before, g)
                assertTrue(time.kick != null && time.derby == null && time.end >= KICK_MILLIS)
                assertEquals(g.duel!!.over, time.won)
            }
            val match = g.derby!!.match!!
            assertEquals(million(if (match.shootout) 240 else 230), g.players.sumOf { it.money })
        }
        assertTrue("$spots $duels", spots > 20 && duels > 35)
        // Az üres kapuba gól, a kapus kezébe védés, mellé pedig mellé
        fun kick(z: Float, h: Float, kz: Float) = Kicker.kick(1, true, false, Aim(z, h), Aim(kz, h), 0f, 0f, Random(1)).beat
        assertEquals(listOf(Beat.GOAL, Beat.SAVE, Beat.CHANCE), listOf(kick(-2.5f, 1f, 3f), kick(-2.5f, 1f, -2.5f), kick(-4.1f, 1f, 3f)))
        // Erősebb csapat, csatár és mester: pontosabb lövés
        val g = Rules.reply(Rules.challenge(derbyGame().copy(coaches = mapOf("RMA" to Coach.TIZENEGYES)), "RMA", 1), "HON", Random(1))
        assertEquals(1f + ROLE_EDGE + MASTER_EDGE, g.edge(true, true), 0.001f)
        assertEquals(-1f, g.edge(false, false), 0.001f)
    }

    @Test
    fun marketAlwaysHasFiveCards() {
        var g = Rules.start(Game(players = players(3), settings = Settings(60)), Random(1))
        val random = Random(2)
        repeat(40) {
            assertEquals(listOf(Ware.STAR, Ware.STAR, Ware.PLAYER, Ware.COACH, Ware.TALENT), g.market.map { it.ware })
            assertTrue(g.market[0].star!!.price < million(80) && g.market[1].star!!.price >= million(80))
            val round = g.round
            while (g.round == round) g = Bot.step(g, BotLevel.HARD, random)
        }
        val taken = g.stars.keys.map { g.starOf(it) }
        assertEquals(taken.size, taken.toSet().size)
    }

    @Test
    fun threeWinsInARowPayExtra() {
        val g = derbyGame().let { d -> d.copy(players = d.players.map { it.copy(streak = 2) }) }
        val end = Rules.reply(Rules.challenge(g, "RMA", 1), "HON", Random(1)).kicks(Random(1))
        val golden = if (end.derby!!.match!!.shootout) 10 else 0
        assertEquals(million(200 + 30 + 50 + golden), end.players.sumOf { it.money })
        assertEquals(listOf(0, 0), end.players.map { it.streak })
    }

    @Test
    fun finishingTheQuestWinsAtOnce() {
        val clubs = listOf("FTC", "HON", "RMA", "MIL", "INT", "VAS", "UTE")
        val stats = Stats(wins = mapOf("HON" to 30), derbyWins = 30)
        val g = game(Phase.UPGRADE, Player("a", "A", 0, quest = Quest.TEMPLOM), Player("b", "B", 1, quest = Quest.EDZO, stats = stats))
            .copy(settings = Settings(45, quest = true), owners = clubs.associateWith { 1 }, stars = mapOf("RMA" to 1), levels = mapOf("RMA" to GALACTIC), staff = listOf("RMA", "HON", "FTC").associateWith { listOf(0, 1, 2) } + ("INT" to listOf(0, 1)))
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
        assertEquals(million(750), g.players[0].money)
        assertTrue(!g.canSwap && start.copy(round = 10).canSwap && !start.copy(round = 11).canSwap)
    }

    /** Kiírja, melyik nagy küldetéssel milyen gyakran nyernek; ebből vannak beállítva a célszámok. */
    @Test
    fun questsAreBalanced() {
        for ((rounds, count, start) in (2..4).map { Triple(QUEST_ROUNDS, it, 800) }) {
            val won = mutableMapOf<Quest, Int>()
            val dealt = mutableMapOf<Quest, Int>()
            val parts = mutableMapOf<Quest, IntArray>()
            var finished = 0
            var length = 0
            val total = if (count == 4) 4000 else 1500
            val lengths = mutableListOf<Int>()
            val seat = IntArray(4)
            val income = LongArray(6)
            val owned = LongArray(6)
            val spent = LongArray(6)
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
                    if (game.clashSeq != old.clashSeq) draws++
                    if (old.phase == Phase.SELL) sells++
                    if (old.phase != Phase.UPGRADE && game.phase == Phase.UPGRADE) chances++
                    if (game.levels.size >= old.levels.size) game.levels.forEach { (c, l) -> if (l > old.level(c)) { ups++; reached[l]++; if (l == 7 && game.levels.values.count { it >= 7 } == 1) { firstTemple += game.round; withTemple++ } } }
                    game.players.forEachIndexed { i, p -> if (p.stats.tickets - old.players[i].stats.tickets >= million(100)) big++ }
                    if (old.phase == Phase.DERBY_REPLY && game.derby?.match?.let { it.reel < 0 } == true) {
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
                starCount += Board.clubs.keys.count { game.hasStar(it) }
                temples += game.levels.values.count { it >= 7 }
                topTicket += game.players.maxOf { it.stats.bestTicket }
                if (withTemple >= 0 && game.sponsored(game.ranking().first()).isNotEmpty()) templeWins++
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
            println("MERES $rounds/$count/$start hely ${seat.take(count).map { it * 100 * count / total }} sorsolt ${draws * 10 / total}/10 meccs ${matches * 10 / total}/10 meglepetes ${upset * 100 / maxOf(1, uneven)}% igazolas/fo ${hired * 10 / people}/10 teljes keret/fo ${full * 10 / people}/10 sztar/fo ${starCount * 10 / people}/10 kolcson ${loans * 100 / people}% penz ${cash[0] / 2 / people}")
            println("MERES $rounds/$count/$start megterules " + Group.entries.joinToString { g -> val o = g.ordinal; "${g.label}: ${owned[o] * 10 / total}/10 db ${if (spent[o] == 0L) 0 else income[o] * 100 / spent[o]}%" })
            lengths.sort()
            println("HOSSZ $rounds/$count nemert veget ${lengths.count { it == 999 } * 1000 / total}/1000 negyed ${lengths[total / 4]} fele ${lengths[total / 2]} 90% ${lengths[total * 9 / 10]} 98% ${lengths[total * 98 / 100]}")
            println("MERES $rounds/$count/$start epites templom/jatek ${temples * 10 / total}/10, van templom ${withTemple * 100 / total}% elso ${firstTemple / maxOf(1, withTemple)}. kor, gyoztesnek van ${templeWins * 100 / total}%, legnagyobb jegy ${topTicket / 2 / total} M, 100M+ jegy ${big * 10 / total}/10, eladas ${sells * 10 / total}/10, fejlesztes/fo ${ups * 10 / people}/10, lehetoseg/fo ${chances * 10 / people}/10, szintek ${reached.drop(1).map { it * 10 / total }}")
            println("${if (start == 800) "KULDETES" else "MERES $start"} $rounds/$count VEGE ${finished * 100 / total}% kor ${length / total}%")
            Quest.entries.forEach { q ->
                val n = dealt.getValue(q)
                // 100 az átlagos győzelmi arány
                if (start == 800) println("KULDETES $rounds/$count $q ${(won[q] ?: 0) * 100 * count / n} " + parts.getValue(q).joinToString("/") { "${it * 100 / n}" } + "%")
            }
        }
    }

    @Test
    fun transferAddsPower() {
        val g = game(Phase.TRANSFER, Player("a", "A", 0, money = million(100), pos = 8), Player("b", "B", 1, money = million(100)))
            .copy(owners = mapOf("FTC" to 0))
        val hired = Rules.hire(g, "FTC", 2)
        assertEquals(3, hired.power(Board.clubs.getValue("FTC")))
        assertEquals(million(97), hired.players[0].money)
        assertEquals(million(98), Rules.release(hired, "FTC", 2).players[0].money)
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

    @Test
    fun openingBringsAPlayerAndTheComplexGetsAName() {
        val g = game(Phase.UPGRADE, Player("a", "A", 0, money = million(100)), Player("b", "B", 1))
            .copy(owners = mapOf("FTC" to 0), levels = mapOf("FTC" to 1))
        val open = Rules.upgrade(g, "FTC")
        assertEquals(listOf(0), open.staffOf("FTC"))
        assertEquals(1, open.players[0].stats.hired)
        // A teljes keret mellé már nem jön negyedik
        assertEquals(3, Rules.upgrade(g.copy(staff = mapOf("FTC" to listOf(0, 1, 2))), "FTC").staffOf("FTC").size)
        assertEquals(g, Rules.nameStadium(g, 0, "FTC", "Zöld Katlan"))
        val done = g.copy(levels = mapOf("FTC" to COMPLEX))
        assertEquals("Zöld Katlan", Rules.nameStadium(done, 0, "FTC", "  Zöld   Katlan ").stadiums["FTC"])
        assertEquals(done, Rules.nameStadium(done, 1, "FTC", "Nem az enyém"))
        assertEquals(hu.csalad.golvaros.game.STADIUM_NAME, Rules.nameStadium(done, 0, "FTC", "A".repeat(60)).stadiums["FTC"]!!.length)
    }

    @Test
    fun oldFifteenLevelsFitTheNewTen() {
        val all = (0..14).map { hu.csalad.golvaros.game.fromFifteen(it) }
        assertEquals(all.sorted(), all)
        assertEquals(listOf(0, MAX_LEVEL), listOf(all.first(), all.last()))
        assertEquals((1..15).toList().size - 5, (0..MAX_LEVEL).map { hu.csalad.golvaros.game.derbyLook(it) }.toSet().size)
    }

    @Test
    fun matchQuestsCountCleanAndBigWins() {
        var clean = 0; var big = 0
        repeat(200) { seed ->
            val g = Rules.reply(Rules.challenge(derbyGame(), "RMA", 1), "HON", Random(seed)).kicks(Random(seed))
            val m = g.derby!!.match!!
            val won = m.score(m.homeWon); val lost = m.score(!m.homeWon)
            assertEquals(if (lost == 0) 1 else 0, g.players.sumOf { it.stats.cleanWins })
            assertEquals(if (won - lost >= 2) 1 else 0, g.players.sumOf { it.stats.bigWins })
            if (lost == 0) clean++; if (won - lost >= 2) big++
        }
        assertTrue("$clean $big", clean > 10 && big > 10)
    }
}
