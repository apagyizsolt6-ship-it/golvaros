package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.random.Random

enum class Difficulty(val label: String, val reward: Int) {
    EASY("Könnyű", 15), MEDIUM("Közepes", 25), HARD("Nehéz", 35)
}

/** Amit a küldetésekhez számolni kell; szezononként újraindul. */
@Serializable
data class Stats(
    val hired: Int = 0,
    val news: Int = 0,
    val inner: Int = 0,
    val upgrades: Int = 0,
    val arenas: Int = 0,
    val derbyWins: Int = 0,
    /** A legnagyobb egyszerre kapott jegyár, fél millióban. */
    val bestTicket: Int = 0,
    /** Jegybevétel fél millióban. */
    val tickets: Int = 0
)

/**
 * Titkos küldetések. A célszámok sorban a 12, 20, 30 és 50 körös játékhoz (szezonhoz) tartoznak,
 * gépi meccseken kimérve; a [text] kettőskeresztje helyére a célszám kerül.
 */
@Serializable
enum class Mission(
    val title: String,
    val text: String,
    val difficulty: Difficulty,
    private vararg val targets: Int
) {
    SCOUT("Tehetségkutató", "Igazolj # játékost, és ne add el", Difficulty.EASY, 1, 1, 2, 4),
    PATRIOT("Hazafi", "Legyen # magyar klubod a végén", Difficulty.EASY, 3, 3, 4, 4),
    PRESS("Újságíró", "Húzz # Sporthír-kártyát", Difficulty.EASY, 1, 1, 2, 2),
    TRAVELLER("Világjáró", "Jusson fel a bábud a belső körbe # alkalommal", Difficulty.EASY, 2, 4, 6, 9),
    BUILDER("Építkezés", "Fejlessz összesen # szintet", Difficulty.EASY, 9, 16, 23, 30),
    DERBY("Derbikirály", "Nyerj meg # rangadót", Difficulty.MEDIUM, 1, 1, 1, 1),
    ARENA("Arénaépítő", "Építs fel # arénát", Difficulty.MEDIUM, 3, 5, 7, 8),
    CROWD("Teltház", "Szedj be összesen # millió jegybevételt", Difficulty.MEDIUM, 15, 45, 80, 180),
    RIVALS("Örök rivális", "Legyen tiéd a Fradi vagy az Újpest, legalább # szinttel fejlesztve", Difficulty.MEDIUM, 1, 2, 2, 3),
    THRIFTY("Spórolós", "Ne vegyél fel kölcsönt, és legyen # klubod a végén", Difficulty.MEDIUM, 7, 9, 10, 9),
    DREAM("Álomcsapat", "Egy klubodnak legyen kapusa, védője és csatára is (# játékos)", Difficulty.HARD, 3, 3, 3, 3),
    STARS("Sztárgyűjtő", "Legyen # sztárklubod a végén", Difficulty.HARD, 3, 5, 6, 5),
    INVESTOR("Nagybefektető", "Legyen # klubod a végén", Difficulty.HARD, 8, 10, 11, 13),
    MAGNATE("Stadionmágnás", "Építs fel # arénát", Difficulty.HARD, 3, 6, 9, 11),
    CATCH("Nagy fogás", "Kapj egyszerre legalább # millió jegyárat", Difficulty.HARD, 12, 32, 48, 64),
    ALLROUND("Mindenevő", "Legyen klubod mind az # csoportból", Difficulty.MEDIUM, 5, 5, 5, 5);

    fun target(rounds: Int): Int = targets[
        when {
            rounds <= 12 -> 0
            rounds <= 20 -> 1
            rounds <= 30 -> 2
            else -> 3
        }
    ]

    fun describe(rounds: Int): String = text.replace("#", target(rounds).toString())

    /** Hol tart a játékos; a cél eléréséhez a [target] értéket kell elérni. */
    fun progress(game: Game, index: Int): Int {
        val player = game.players[index]
        val stats = player.stats
        val clubs = game.clubsOf(index)
        return when (this) {
            SCOUT -> stats.hired
            PATRIOT -> clubs.count { it.group == Group.HAZAI || it.group == Group.NAGY }
            PRESS -> stats.news
            TRAVELLER -> stats.inner
            BUILDER -> stats.upgrades
            DERBY -> stats.derbyWins
            ARENA, MAGNATE -> stats.arenas
            CROWD -> stats.tickets / 2
            RIVALS -> clubs.filter { it.code == "FTC" || it.code == "UTE" }.maxOfOrNull { game.level(it.code) } ?: 0
            DREAM -> clubs.maxOfOrNull { game.staffOf(it.code).size } ?: 0
            THRIFTY -> if (player.loan) 0 else clubs.size
            STARS -> clubs.count { it.group == Group.SZTAR }
            INVESTOR -> clubs.size
            CATCH -> stats.bestTicket / 2
            ALLROUND -> clubs.map { it.group }.distinct().size
        }
    }

    fun done(game: Game, index: Int): Boolean = progress(game, index) >= target(game.settings.rounds)

    companion object {
        /** Mindenki más küldetést kap, és nem ismétlődik meg a saját előzője. */
        fun deal(game: Game, random: Random): Game {
            // A 12 körös meccsen nincs idő a nehezekre, és a ritka mezőkre sem biztos, hogy rálép valaki
            val rare = setOf(SCOUT, DERBY)
            val pool = entries
                .filter { game.settings.rounds > 12 || (it.difficulty != Difficulty.HARD && it !in rare) }
                .shuffled(random).toMutableList()
            return game.copy(players = game.players.map { player ->
                val mission = pool.first { it != player.mission }
                pool.remove(mission)
                player.copy(mission = mission, stats = Stats())
            })
        }
    }
}

@Serializable
data class MissionResult(val player: Int, val mission: Mission, val progress: Int, val done: Boolean) {
    val reward: Int get() = if (done) million(mission.difficulty.reward) else 0
}

/** Egy lezárt szezon: a küldetések eredménye és a díjazottak sorrendje. */
@Serializable
data class SeasonReport(val season: Int, val missions: List<MissionResult>, val ranking: List<Int>)
