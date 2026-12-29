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

enum class Kind { CLUBS, ARENAS, WINS, FINAL, SQUADS, HIRES, TICKETS, BEST, TROPHIES, CUPS, PLAYED, STARS, STAR_WINS, COLORS, POWER, FULL, GOLD_MIX, SEATS, TEMPLES }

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
    /**
     * Négyen kevesebb klub jut egy játékosra, ezért ott eggyel kisebb a nagy klub- és arénaszám.
     * A körönkénti rangadó győzelmei is a játékosszám szerint oszlanak el.
     */
    fun target(game: Game): Int {
        val base = when {
            game.settings.rounds < 45 || game.settings.rounds == 300 -> short
            game.settings.rounds == 400 -> normal
            game.settings.rounds < 60 -> normal
            else -> long
        }
        if (kind == Kind.WINS) return when (game.players.size) {
            // Ketten több a győzelem, de egy adott klubbal vagy országgal nem
            2 -> if (clubs == null) (base * 4 + 1) / 3 else base
            4 -> (base * 3 + 2) / 4
            else -> base
        }
        val crowded = game.players.size >= 4 && clubs == null && base >= 5
        return if (crowded && (kind == Kind.CLUBS || kind == Kind.ARENAS || kind == Kind.COLORS)) base - 1 else base
    }

    fun describe(game: Game): String = text.replace("#", target(game).toString())

    fun fits(club: Field): Boolean = clubs?.invoke(club) ?: true

    fun progress(game: Game, index: Int): Int {
        val stats = game.players[index].stats
        val own = game.clubsOf(index).filter { fits(it) }
        fun sum(wins: Map<String, Int>) = wins.entries.sumOf { (code, count) ->
            if (fits(Board.clubs.getValue(code))) count else 0
        }
        return when (kind) {
            Kind.CLUBS -> own.size
            Kind.ARENAS -> own.count { game.level(it.code) >= ARENA }
            Kind.SEATS -> own.sumOf { seats(it.code, game.level(it.code)) } / 1_000
            Kind.TEMPLES -> own.count { game.level(it.code) >= TEMPLE }
            Kind.WINS -> sum(stats.wins)
            Kind.FINAL -> sum(stats.finals)
            Kind.SQUADS -> own.count { game.staffOf(it.code).size == staffNames.size }
            Kind.HIRES -> stats.hired
            Kind.STARS -> own.count { it.code in game.stars }
            Kind.STAR_WINS -> stats.starWins
            Kind.TICKETS -> stats.tickets / 2
            Kind.BEST -> stats.bestTicket / 2
            Kind.TROPHIES -> game.trophiesOf(index).size
            Kind.PLAYED -> sum(stats.played)
            // A megnyert Nagydöntő is trófeának számít
            Kind.CUPS -> game.trophiesOf(index).size + sum(stats.finals)
            Kind.COLORS -> own.map { it.group }.distinct().size
            Kind.POWER -> own.maxOfOrNull { game.basePower(it) } ?: 0
            // Aréna (3 szint) és teljes keret (3 játékos) ugyanannál a klubnál
            Kind.FULL -> own.maxOfOrNull { minOf(ARENA, game.level(it.code)) + game.staffOf(it.code).size } ?: 0
            Kind.GOLD_MIX -> own.count { it.group == Group.ARANY }.coerceAtMost(target(game) - 1) +
                game.trophiesOf(index).size.coerceAtMost(1)
        }
    }

    fun done(game: Game, index: Int): Boolean = progress(game, index) >= target(game)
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
        Task(Kind.CLUBS, "Legyen # magyar klubod", 5, 7, 8, hungarian),
        Task(Kind.ARENAS, "Legyen # magyar arénád", 3, 6, 8, hungarian),
        Task(Kind.WINS, "Nyerj # rangadót magyar klubbal", 4, 5, 7, hungarian),
        Task(Kind.FINAL, "Nyerj Nagydöntőt magyar klubbal", 1, 1, 1, hungarian)
    ),
    DERBI(
        "Derbikirály",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.SQUADS, "Legyen # klubodnak teljes kerete", 1, 1, 2),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 7, 8),
        Task(Kind.FINAL, "Nyerj Nagydöntőt", 1, 1, 1)
    ),
    MAGNAS(
        "Stadionmágnás",
        Task(Kind.CLUBS, "Legyen # klubod", 6, 8, 9),
        Task(Kind.ARENAS, "Legyen # arénád", 5, 7, 8),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 65, 125, 180),
        Task(Kind.ARENAS, "Legyen # aranyklubod arénával", 1, 1, 1, golden)
    ),
    ARANYLAZ(
        "Aranyláz",
        Task(Kind.CLUBS, "Legyen # középső köri klubod", 3, 4, 5, middle),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 4, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 7),
        Task(Kind.GOLD_MIX, "Legyen 2 aranyklubod és 1 trófeád", 3, 3, 3)
    ),
    VILAG(
        "Világhódító",
        Task(Kind.COLORS, "Legyen klubod # különböző színből", 6, 6, 6),
        Task(Kind.ARENAS, "Legyen # arénád", 2, 4, 5),
        Task(Kind.HIRES, "Igazolj # játékost", 5, 10, 14),
        Task(Kind.TROPHIES, "Szerezz # trófeát", 1, 1, 1)
    ),
    JEGY(
        "Jegykirály",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 7, 8),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 5, 6),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 80, 130, 150),
        Task(Kind.BEST, "Kapj egyszerre legalább # millió jegyárat", 32, 48, 48)
    ),
    ANGOL(
        "Angol Korona",
        Task(Kind.CLUBS, "Legyen # angol klubod", 3, 3, 3, english),
        Task(Kind.ARENAS, "Legyen # angol arénád", 2, 3, 3, english),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 7),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 115, 200, 310)
    ),
    OLASZ(
        "Olasz Mester",
        Task(Kind.CLUBS, "Legyen # olasz klubod", 3, 3, 4, italian),
        Task(Kind.ARENAS, "Legyen # olasz arénád", 2, 3, 4, italian),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 6, 8),
        Task(Kind.TROPHIES, "Szerezz # trófeát", 1, 1, 1)
    ),
    KEK(
        "Kék Birodalom",
        Task(Kind.CLUBS, "Legyen # kihívó (kék) klubod", 6, 8, 9, blue),
        Task(Kind.ARENAS, "Legyen # kihívó arénád", 5, 7, 8, blue),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 7, 9),
        Task(Kind.CLUBS, "Legyen # aranyklubod", 2, 2, 2, golden)
    ),
    EDZO(
        "Edzőzseni",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.SQUADS, "Legyen # klubodnak teljes kerete", 1, 2, 2),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 5, 6),
        Task(Kind.POWER, "Legyen egy legalább #-es erejű klubod", 6, 6, 7)
    ),
    RIVALIS(
        "Örök Rivális",
        Task(Kind.CLUBS, "Legyen tiéd a Fradi vagy az Újpest", 1, 1, 1, eternal),
        Task(Kind.FULL, "Legyen ott arénád és teljes kereted (# lépés)", 6, 6, 6, eternal),
        Task(Kind.WINS, "Nyerj vele # rangadót", 2, 4, 4, eternal),
        Task(Kind.PLAYED, "Játssz vele Nagydöntőt", 1, 1, 1, eternal)
    ),
    TROFEA(
        "Trófeavadász",
        Task(Kind.CLUBS, "Legyen # klubod", 4, 6, 7),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 4, 5),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 7),
        Task(Kind.CUPS, "Szerezz # trófeát (a megnyert Nagydöntő is annak számít)", 2, 2, 2)
    ),
    SZTAR(
        "Sztárparádé",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.STARS, "Legyen # klubodnak sztárja", 3, 3, 3),
        Task(Kind.STAR_WINS, "Nyerj # rangadót pályán lévő sztárral", 1, 2, 3),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 70, 120, 180)
    ),
    TABOR(
        "Százezres tábor",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.SEATS, "Legyen # ezer megépített ülőhelyed", 100, 100, 100),
        Task(Kind.TEMPLES, "Építs # Focitemplomot", 1, 1, 1),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 5)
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
