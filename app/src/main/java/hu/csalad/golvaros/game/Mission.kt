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
    val rivalWins: Int = 0,
    val giantKills: Int = 0,
    /** Jegybevétel fél millióban. */
    val tickets: Int = 0
)

/**
 * Titkos küldetések. A [short] célszám a 12–30 körös meccsé, a [long] az 50 körös szezoné;
 * a [text] kettőskeresztje helyére a célszám kerül.
 */
@Serializable
enum class Mission(
    val title: String,
    val text: String,
    val difficulty: Difficulty,
    val short: Int,
    val long: Int
) {
    SCOUT("Tehetségkutató", "Igazolj # játékost, és ne add el őket", Difficulty.EASY, 3, 6),
    PATRIOT("Hazafi", "Legyen # magyar klubod a végén", Difficulty.EASY, 3, 4),
    PRESS("Újságíró", "Húzz # Sporthír-kártyát", Difficulty.EASY, 3, 5),
    TRAVELLER("Világjáró", "Jusson fel a bábud a belső körbe (# alkalommal)", Difficulty.EASY, 1, 2),
    BUILDER("Építkezés", "Fejlessz összesen # szintet", Difficulty.EASY, 5, 12),
    DERBY("Derbikirály", "Nyerj meg # rangadót", Difficulty.MEDIUM, 2, 4),
    ARENA("Arénaépítő", "Építs fel arénát (# db)", Difficulty.MEDIUM, 1, 3),
    CROWD("Teltház", "Szedj be összesen # millió jegybevételt", Difficulty.MEDIUM, 40, 200),
    RIVALS("Örök rivális", "Nyerj rangadót a Fradival vagy az Újpesttel (# alkalommal)", Difficulty.MEDIUM, 1, 1),
    DREAM("Álomcsapat", "Egy klubodnak legyen kapusa, védője és csatára is", Difficulty.MEDIUM, 3, 3),
    THRIFTY("Spórolós", "Ne vegyél fel kölcsönt, és legyen # klubod a végén", Difficulty.MEDIUM, 5, 8),
    STARS("Sztárgyűjtő", "Legyen # sztárklubod a végén", Difficulty.HARD, 2, 3),
    INVESTOR("Nagybefektető", "Legyen # klubod a végén", Difficulty.HARD, 8, 12),
    MAGNATE("Stadionmágnás", "Építs fel # arénát", Difficulty.HARD, 3, 6),
    GIANT("Óriásölő", "Nyerj rangadót egy nálad erősebb klub ellen (# alkalommal)", Difficulty.HARD, 1, 2),
    ALLROUND("Mindenevő", "Legyen klubod mind az # csoportból", Difficulty.HARD, 5, 5);

    fun target(rounds: Int): Int = if (rounds >= SEASON) long else short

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
            RIVALS -> stats.rivalWins
            DREAM -> clubs.maxOfOrNull { game.staffOf(it.code).size } ?: 0
            THRIFTY -> if (player.loan) 0 else clubs.size
            STARS -> clubs.count { it.group == Group.SZTAR }
            INVESTOR -> clubs.size
            GIANT -> stats.giantKills
            ALLROUND -> clubs.map { it.group }.distinct().size
        }
    }

    fun done(game: Game, index: Int): Boolean = progress(game, index) >= target(game.settings.rounds)

    companion object {
        /** Mindenki más küldetést kap, és nem ismétlődik meg a saját előzője. */
        fun deal(game: Game, random: Random): Game {
            // A 12 körös meccsen nincs idő a nehezekre
            val pool = entries.filter { game.settings.rounds > 12 || it.difficulty != Difficulty.HARD }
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
