package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** A küldetéses játék választható hosszai, körökben. */
val questRounds = listOf(30 to "Rövid", 45 to "Normál", 60 to "Hosszú")

/** Eddig a körig lehet egyszer küldetést cserélni, ennyi millióért. */
const val SWAP_UNTIL = 10
const val SWAP_PRICE = 50

/** Ennyi kész feladatnál szól a játék, hogy valaki közel jár. */
const val NEAR = 3

enum class Kind { CLUBS, ARENAS, WINS, FINAL, SQUADS, HIRES, TICKETS, BEST, TROPHIES, COLORS, POWER, FULL, GOLD_MIX }

/**
 * Egy küldetés egyik feladata. A célszámok sorban a rövid, a normál és a hosszú játékhoz tartoznak;
 * a [text] kettőskeresztje helyére a célszám kerül. A [clubs] szűkíti, melyik klubok számítanak.
 */
class Task(
    val kind: Kind,
    val text: String,
    private val short: Int,
    private val normal: Int,
    private val long: Int,
    val clubs: ((Field) -> Boolean)? = null
) {
    fun target(settings: Settings): Int = when {
        settings.rounds < 45 -> short
        settings.rounds < 60 -> normal
        else -> long
    }

    fun describe(settings: Settings): String = text.replace("#", target(settings).toString())

    fun fits(club: Field): Boolean = clubs?.invoke(club) ?: true

    fun progress(game: Game, index: Int): Int {
        val stats = game.players[index].stats
        val own = game.clubsOf(index).filter { fits(it) }
        fun sum(wins: Map<String, Int>) = wins.entries.sumOf { (code, count) ->
            if (fits(Board.clubs.getValue(code))) count else 0
        }
        return when (kind) {
            Kind.CLUBS -> own.size
            Kind.ARENAS -> own.count { game.level(it.code) == MAX_LEVEL }
            Kind.WINS -> sum(stats.wins)
            Kind.FINAL -> sum(stats.finals)
            Kind.SQUADS -> own.count { game.staffOf(it.code).size == staffNames.size }
            Kind.HIRES -> stats.hired
            Kind.TICKETS -> stats.tickets / 2
            Kind.BEST -> stats.bestTicket / 2
            Kind.TROPHIES -> game.trophiesOf(index).size
            Kind.COLORS -> own.map { it.group }.distinct().size
            Kind.POWER -> own.maxOfOrNull { game.power(it) } ?: 0
            // Aréna (3 szint) és teljes keret (3 játékos) ugyanannál a klubnál
            Kind.FULL -> own.maxOfOrNull { game.level(it.code) + game.staffOf(it.code).size } ?: 0
            Kind.GOLD_MIX -> own.count { it.group == Group.ARANY }.coerceAtMost(target(game.settings) - 1) +
                game.trophiesOf(index).size.coerceAtMost(1)
        }
    }

    fun done(game: Game, index: Int): Boolean = progress(game, index) >= target(game.settings)
}

private val hungarian = { f: Field -> f.group == Group.HAZAI || f.group == Group.NAGY }
private val english = { f: Field -> f.code in setOf("CHE", "ARS", "MUN", "MCI", "LIV") }
private val italian = { f: Field -> f.code in setOf("ROM", "NAP", "MIL", "JUV", "INT") }
private val blue = { f: Field -> f.group == Group.KIHIVO }
private val golden = { f: Field -> f.group == Group.ARANY }
private val eternal = { f: Field -> f.code == "FTC" || f.code == "UTE" }
private val middle = { f: Field -> f.code in Board.innerClubs }

/** Titkos nagy küldetések; aki elsőként teljesíti mind a négy feladatát, az nyer. */
@Serializable
enum class Quest(val title: String, vararg val tasks: Task) {
    MAGYAR(
        "Magyar Álom",
        Task(Kind.CLUBS, "Legyen # magyar klubod", 5, 6, 6, hungarian),
        Task(Kind.ARENAS, "Legyen # magyar arénád", 2, 3, 4, hungarian),
        Task(Kind.WINS, "Nyerj # rangadót magyar klubbal", 2, 4, 5, hungarian),
        Task(Kind.FINAL, "Nyerj Nagydöntőt magyar klubbal", 1, 1, 1, hungarian)
    ),
    DERBI(
        "Derbikirály",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 5, 6),
        Task(Kind.SQUADS, "Legyen # klubodnak teljes kerete", 1, 1, 2),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 7, 9),
        Task(Kind.FINAL, "Nyerj Nagydöntőt", 1, 1, 1)
    ),
    MAGNAS(
        "Stadionmágnás",
        Task(Kind.CLUBS, "Legyen # klubod", 6, 7, 8),
        Task(Kind.ARENAS, "Legyen # arénád", 5, 7, 8),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 100, 200, 300),
        Task(Kind.ARENAS, "Legyen # aranyklubod arénával", 1, 1, 1, golden)
    ),
    ARANYLAZ(
        "Aranyláz",
        Task(Kind.CLUBS, "Legyen # középső köri klubod", 3, 3, 4, middle),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 3, 4),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 5),
        Task(Kind.GOLD_MIX, "Legyen 2 aranyklubod és 1 trófeád", 3, 3, 3)
    ),
    VILAG(
        "Világhódító",
        Task(Kind.COLORS, "Legyen klubod mind a # színből", 6, 6, 6),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 4, 5),
        Task(Kind.HIRES, "Igazolj # játékost", 4, 6, 8),
        Task(Kind.TROPHIES, "Szerezz # trófeát", 1, 1, 1)
    ),
    JEGY(
        "Jegykirály",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 4, 5),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 150, 400, 600),
        Task(Kind.BEST, "Kapj egyszerre legalább # millió jegyárat", 48, 90, 96)
    ),
    ANGOL(
        "Angol Korona",
        Task(Kind.CLUBS, "Legyen # angol klubod", 2, 3, 3, english),
        Task(Kind.ARENAS, "Legyen # angol arénád", 1, 2, 3, english),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 3, 5),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 100, 200, 300)
    ),
    OLASZ(
        "Olasz Mester",
        Task(Kind.CLUBS, "Legyen # olasz klubod", 2, 3, 3, italian),
        Task(Kind.ARENAS, "Legyen # olasz arénád", 1, 2, 3, italian),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 3, 5),
        Task(Kind.TROPHIES, "Szerezz # trófeát", 1, 1, 1)
    ),
    KEK(
        "Kék Birodalom",
        Task(Kind.CLUBS, "Legyen # kihívó (kék) klubod", 4, 5, 5, blue),
        Task(Kind.ARENAS, "Legyen # kihívó arénád", 2, 3, 4, blue),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 5),
        Task(Kind.CLUBS, "Legyen # aranyklubod", 1, 1, 2, golden)
    ),
    EDZO(
        "Edzőzseni",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 5, 6),
        Task(Kind.SQUADS, "Legyen # klubodnak teljes kerete", 2, 3, 4),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 5, 7),
        Task(Kind.POWER, "Legyen egy legalább #-es erejű klubod", 8, 9, 9)
    ),
    RIVALIS(
        "Örök Rivális",
        Task(Kind.CLUBS, "Legyen tiéd a Fradi vagy az Újpest", 1, 1, 1, eternal),
        Task(Kind.FULL, "Legyen ott arénád és teljes kereted (# lépés)", 6, 6, 6, eternal),
        Task(Kind.WINS, "Nyerj vele # rangadót", 2, 4, 5, eternal),
        Task(Kind.FINAL, "Nyerj vele Nagydöntőt", 1, 1, 1, eternal)
    ),
    TROFEA(
        "Trófeavadász",
        Task(Kind.CLUBS, "Legyen # klubod", 4, 4, 6),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 3, 4),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 5),
        Task(Kind.TROPHIES, "Szerezd meg mind a # trófeát", 2, 2, 2)
    );

    fun doneCount(game: Game, index: Int): Int = tasks.count { it.done(game, index) }
    fun done(game: Game, index: Int): Boolean = tasks.all { it.done(game, index) }

    companion object {
        /** Mindenki más küldetést kap. */
        fun deal(game: Game, random: Random): Game {
            val pool = entries.shuffled(random)
            return game.copy(players = game.players.mapIndexed { i, p -> p.copy(quest = pool[i], mission = null, stats = Stats()) })
        }
    }
}
