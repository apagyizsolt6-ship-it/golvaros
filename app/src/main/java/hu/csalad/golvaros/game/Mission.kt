package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.random.Random

enum class Difficulty(val label: String, val reward: Int) {
    EASY("Könnyű", 30), MEDIUM("Közepes", 50), HARD("Nehéz", 70)
}

/** Amit a küldetésekhez számolni kell; szezononként újraindul. */
@Serializable
data class Stats(
    val hired: Int = 0,
    val news: Int = 0,
    val upgrades: Int = 0,
    val arenas: Int = 0,
    val derbyWins: Int = 0,
    /** A legnagyobb egyszerre kapott jegyár, fél millióban. */
    val bestTicket: Int = 0,
    /** Jegybevétel fél millióban. */
    val tickets: Int = 0,
    /** Rangadó- és Nagydöntő-győzelmek klubonként; a Nagydöntő rangadónak is számít. */
    val wins: Map<String, Int> = emptyMap(),
    val finals: Map<String, Int> = emptyMap(),
    /** Megnyert Örökrangadók klubonként. */
    val eternal: Map<String, Int> = emptyMap(),
    /** Győzelmek nála erősebb csapat ellen. */
    val upsets: Int = 0,
    /** Győzelmek pályán lévő sztárral. */
    val starWins: Int = 0,
    /** Lőtt gólok klubonként, és külön a sztárok góljai. */
    val goals: Map<String, Int> = emptyMap(),
    val starGoals: Int = 0,
    /** Győzelmek az ellenfél stadionjában. */
    val away: Int = 0,
    /** A leghosszabb győzelmi sorozat. */
    val bestStreak: Int = 0,
    /** Szponzorpénz fél millióban: a Szponzor mező és a névadó szponzor. */
    val sponsor: Int = 0,
    /** Akik már fizettek neki jegyet, és amelyik körről már volt jegybevétele. */
    val payers: Set<Int> = emptySet(),
    val ticketRings: Set<Int> = emptySet(),
    val beaten: Set<Int> = emptySet(),
    val finalClubs: Set<String> = emptySet(),
    /** Hányszor fizettek neki jegyet. */
    val visits: Int = 0,
    /** Győzelmek kapott gól nélkül, illetve legalább két gól különbséggel. */
    val cleanWins: Int = 0,
    val bigWins: Int = 0
)

/**
 * Titkos küldetések. A célszámok sorban a 30 és az 50 körös játékhoz (szezonhoz) tartoznak két kockával,
 * majd ugyanez egy kockával,
 * gépi meccseken kimérve; a [text] kettőskeresztje helyére a célszám kerül.
 */
@Serializable
enum class Mission(
    val title: String,
    val text: String,
    val difficulty: Difficulty,
    private vararg val targets: Int
) {
    SCOUT("Tehetségkutató", "Igazolj # játékost, és ne add el", Difficulty.EASY, 6, 14, 7, 14),
    PATRIOT("Hazafi", "Legyen # magyar klubod a végén", Difficulty.EASY, 3, 4, 3, 4),
    PRESS("Újságíró", "Húzz # Sporthír-kártyát", Difficulty.EASY, 1, 2, 2, 3),
    CHAMPION("Döntőhős", "Nyerj meg # Nagydöntőt", Difficulty.MEDIUM, 2, 3, 1, 2),
    BUILDER("Építkezés", "Fejlessz összesen # szintet", Difficulty.EASY, 52, 88, 52, 84),
    DERBY("Derbikirály", "Nyerj meg # rangadót", Difficulty.MEDIUM, 3, 5, 3, 5),
    ARENA("Arénaépítő", "Építs fel # arénát", Difficulty.MEDIUM, 10, 15, 11, 13),
    CROWD("Teltház", "Szedj be összesen # millió jegybevételt", Difficulty.MEDIUM, 150, 330, 110, 400),
    RIVALS("Örök rivális", "Legyen tiéd a Fradi vagy az Újpest, legalább # szinttel fejlesztve", Difficulty.MEDIUM, 4, 6, 4, 6),
    THRIFTY("Spórolós", "Ne vegyél fel kölcsönt, és legyen # klubod a végén", Difficulty.MEDIUM, 10, 8, 9, 7),
    DREAM("Álomcsapat", "Egy klubodnak legyen kapusa, védője és csatára is (# játékos)", Difficulty.HARD, 3, 3, 3, 3),
    STARS("Sztárgyűjtő", "Legyen # sztár- vagy aranyklubod a végén", Difficulty.HARD, 3, 4, 3, 4),
    INVESTOR("Nagybefektető", "Legyen # klubod a végén", Difficulty.HARD, 11, 12, 11, 12),
    MAGNATE("Stadionmágnás", "Építs fel # arénát", Difficulty.HARD, 11, 15, 11, 15),
    CATCH("Nagy fogás", "Kapj egyszerre legalább # millió jegyárat", Difficulty.MEDIUM, 60, 96, 48, 96),
    ALLROUND("Mindenevő", "Legyen klubod # különböző csoportból", Difficulty.MEDIUM, 5, 5, 5, 5);

    fun target(settings: Settings): Int =
        targets[(if (settings.rounds < SEASON) 0 else 1) + (if (settings.dice == 1) 2 else 0)]

    fun describe(settings: Settings): String = text.replace("#", target(settings).toString())

    /** Hol tart a játékos; a cél eléréséhez a [target] értéket kell elérni. */
    fun progress(game: Game, index: Int): Int {
        val player = game.players[index]
        val stats = player.stats
        val clubs = game.clubsOf(index)
        return when (this) {
            SCOUT -> stats.hired
            PATRIOT -> clubs.count { it.group == Group.HAZAI || it.group == Group.NAGY }
            PRESS -> stats.news
            CHAMPION -> stats.finals.values.sum()
            BUILDER -> stats.upgrades
            DERBY -> stats.derbyWins
            ARENA, MAGNATE -> stats.arenas
            CROWD -> stats.tickets / 2
            RIVALS -> clubs.filter { it.code == "FTC" || it.code == "UTE" }.maxOfOrNull { game.level(it.code) } ?: 0
            DREAM -> clubs.maxOfOrNull { game.staffOf(it.code).size } ?: 0
            THRIFTY -> if (player.loan) 0 else clubs.size
            STARS -> clubs.count { it.group == Group.SZTAR || it.group == Group.ARANY }
            INVESTOR -> clubs.size
            CATCH -> stats.bestTicket / 2
            ALLROUND -> clubs.map { it.group }.distinct().size
        }
    }

    fun done(game: Game, index: Int): Boolean = progress(game, index) >= target(game.settings)

    companion object {
        /** Mindenki más küldetést kap, és nem ismétlődik meg a saját előzője. */
        fun deal(game: Game, random: Random): Game {
            // Sporthír-mező már nincs, ezért az Újságíró nem kerül elő
            val pool = (entries - PRESS).shuffled(random).toMutableList()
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
