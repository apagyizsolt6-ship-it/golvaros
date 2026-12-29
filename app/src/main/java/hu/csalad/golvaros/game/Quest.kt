package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** A küldetések választható hossza; a szám csak azonosít, körkorlát nincs. */
val questRounds = listOf(30 to "Rövid", 45 to "Normál", 60 to "Hosszú")

/** Eddig a körig lehet egyszer küldetést cserélni, ennyi millióért. */
const val SWAP_UNTIL = 10
const val SWAP_PRICE = 50

/** Ennyi kész feladatnál szól a játék, hogy valaki közel jár. */
const val NEAR = 3

/** Hogyan kapnak küldetést a játékosok. */
@Serializable
enum class QuestPick(val label: String, val text: String) {
    DEAL("Gépi osztás", "A játék oszt mindenkinek egyet"),
    FREE("Szabad választás", "Mind a 20-ból választhattok"),
    FIVE("Öt lapból egy", "Mindenki öt lapot kap, és egyet megtart")
}

/** Ennyi lapból választ mindenki; négy játékossal pont elfogy a 20 küldetés. */
const val OFFERED = 5

enum class Kind { CLUBS, ARENAS, WINS, FINAL, SQUADS, HIRES, TICKETS, BEST, CUPS, STARS, STAR_WINS, COLORS, COUNTRIES, POWER, SEATS, TEMPLES, GALAXY, UPSETS, RIVAL_WINS }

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
     * A körönkénti rangadó győzelmei a játékosszám szerint oszlanak el, ezért ott más a cél.
     */
    fun target(game: Game): Int {
        val base = when {
            game.settings.rounds < 45 -> short
            game.settings.rounds < 60 -> normal
            else -> long
        }
        if (kind == Kind.WINS) return when (game.players.size) {
            // Ketten több a győzelem, de egy adott klubbal vagy országgal nem
            2 -> if (clubs == null) (base * 4 + 1) / 3 else base
            4 -> (base * 3 + 2) / 4
            else -> base
        }
        return base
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
            Kind.GALAXY -> own.count { game.level(it.code) >= GALACTIC }
            Kind.UPSETS -> stats.upsets
            // Az Örökrangadó megnyerése kettőt ér
            Kind.RIVAL_WINS -> sum(stats.wins) + sum(stats.eternal)
            Kind.WINS -> sum(stats.wins)
            Kind.FINAL -> sum(stats.finals)
            Kind.SQUADS -> own.count { game.staffOf(it.code).size == staffNames.size }
            Kind.HIRES -> stats.hired
            Kind.STARS -> own.count { it.code in game.stars }
            Kind.STAR_WINS -> stats.starWins
            Kind.TICKETS -> stats.tickets / 2
            Kind.BEST -> stats.bestTicket / 2
            // A megnyert Nagydöntő is trófeának számít
            Kind.CUPS -> game.trophiesOf(index).size + sum(stats.finals)
            Kind.COLORS -> own.map { it.group }.distinct().size
            Kind.COUNTRIES -> own.map { Board.country(it.code) }.distinct().size
            Kind.POWER -> own.maxOfOrNull { game.basePower(it) } ?: 0
        }
    }

    fun done(game: Game, index: Int): Boolean = progress(game, index) >= target(game)

    /** Közelebb visz-e ehhez a még nyitott feladathoz, ha a játékosé lesz a [club]. */
    fun helps(game: Game, index: Int, club: Field): Boolean {
        val target = target(game)
        val now = progress(game, index)
        if (now >= target) return false
        val own = game.clubsOf(index).count { fits(it) }
        return when (kind) {
            Kind.CLUBS -> fits(club)
            Kind.COLORS, Kind.COUNTRIES -> progress(game.copy(owners = game.owners + (club.code to index)), index) > now
            Kind.ARENAS, Kind.SQUADS, Kind.STARS, Kind.TEMPLES, Kind.GALAXY -> fits(club) && own < target
            Kind.WINS, Kind.FINAL, Kind.RIVAL_WINS -> fits(club) && own == 0
            Kind.SEATS -> capacity(club.code) >= 40_000 && seatsPossible(game, index) < target
            Kind.POWER -> club.group == Group.ARANY && game.goldOf(index) == 0
            else -> false
        }
    }

    private fun seatsPossible(game: Game, index: Int): Int = game.clubsOf(index).sumOf { capacity(it.code) } / 1_000
}

private fun from(vararg countries: String) = { f: Field -> Board.country(f.code) in countries }
private val capital = setOf("FTC", "UTE", "MTK", "HON", "VAS")
private val rivalClubs = Board.rivals.flatMap { listOf(it.first, it.second) }.toSet()
private val budapest = { f: Field -> f.code in capital }
private val country = { f: Field -> Board.country(f.code) == "HU" && f.code !in capital }
private val english = from("EN")
private val italian = from("IT")
private val german = from("DE")
private val iberian = from("ES", "PT")
private val blue = { f: Field -> f.group == Group.KIHIVO }
private val golden = { f: Field -> f.group == Group.ARANY }
private val eternal = { f: Field -> f.code in rivalClubs }

/** Titkos nagy küldetések; aki elsőként teljesíti mind a négy feladatát, az nyer. */
@Serializable
enum class Quest(val title: String, vararg val tasks: Task) {
    ANGOL(
        "Angol Korona",
        Task(Kind.CLUBS, "Legyen # angol klubod", 3, 3, 4, english),
        Task(Kind.ARENAS, "Legyen # angol arénád", 2, 3, 3, english),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 75, 115, 170)
    ),
    OLASZ(
        "Olasz Mester",
        Task(Kind.CLUBS, "Legyen # olasz klubod", 3, 3, 3, italian),
        Task(Kind.ARENAS, "Legyen # olasz arénád", 2, 3, 3, italian),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 7),
        Task(Kind.CUPS, "Szerezz # trófeát (a megnyert Nagydöntő is az)", 1, 1, 1)
    ),
    NEMET(
        "Német Gépezet",
        Task(Kind.CLUBS, "Legyen # német klubod", 3, 3, 3, german),
        Task(Kind.ARENAS, "Legyen # német arénád", 2, 3, 3, german),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 7),
        Task(Kind.STARS, "Legyen # sztárod német klubnál", 1, 1, 2, german)
    ),
    IBER(
        "Ibériai Hódító",
        Task(Kind.CLUBS, "Legyen # spanyol vagy portugál klubod", 3, 4, 4, iberian),
        Task(Kind.ARENAS, "Legyen # arénád ezeknél a kluboknál", 2, 2, 3, iberian),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.FINAL, "Nyerj velük Nagydöntőt", 1, 1, 1, iberian)
    ),
    BUDAPEST(
        "Budapest Bajnoka",
        Task(Kind.CLUBS, "Legyen # budapesti klubod", 3, 3, 4, budapest),
        Task(Kind.ARENAS, "Legyen # budapesti arénád", 2, 3, 4, budapest),
        Task(Kind.WINS, "Nyerj # rangadót budapesti klubbal", 1, 3, 4, budapest),
        Task(Kind.FINAL, "Nyerj Nagydöntőt budapesti klubbal", 1, 1, 1, budapest)
    ),
    VIDEK(
        "Vidék Büszkesége",
        Task(Kind.CLUBS, "Legyen # vidéki magyar klubod", 4, 5, 6, country),
        Task(Kind.ARENAS, "Legyen # vidéki magyar arénád", 3, 4, 5, country),
        Task(Kind.WINS, "Nyerj # rangadót vidéki magyar klubbal", 3, 4, 5, country),
        Task(Kind.TEMPLES, "Építs # vidéki Focitemplomot", 1, 1, 1, country)
    ),
    KEK(
        "Kék Birodalom",
        Task(Kind.CLUBS, "Legyen # kihívó (kék) klubod", 4, 5, 6, blue),
        Task(Kind.ARENAS, "Legyen # kék arénád", 4, 5, 6, blue),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 6, 8),
        Task(Kind.TEMPLES, "Építs # kék Focitemplomot", 1, 1, 1, blue)
    ),
    DERBI(
        "Derbikirály",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.SQUADS, "Legyen # klubodnak teljes kerete", 1, 1, 2),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 5, 7),
        Task(Kind.FINAL, "Nyerj # Nagydöntőt", 1, 2, 2)
    ),
    ORIAS(
        "Óriásölő",
        Task(Kind.CLUBS, "Legyen # klubod", 4, 6, 6),
        Task(Kind.ARENAS, "Legyen # arénád", 2, 4, 4),
        Task(Kind.UPSETS, "Győzz le # nálad erősebb csapatot", 1, 1, 2),
        Task(Kind.FINAL, "Nyerj # Nagydöntőt", 1, 1, 1)
    ),
    RIVALIS(
        "Örök Rivális",
        Task(Kind.CLUBS, "Legyen # klubod az ősi riválisok közül", 3, 4, 5, eternal),
        Task(Kind.ARENAS, "Legyen # arénád ezeknél a kluboknál", 2, 3, 4, eternal),
        Task(Kind.RIVAL_WINS, "Nyerj velük # rangadót (az Örökrangadó 2-t ér)", 3, 5, 6, eternal),
        Task(Kind.SQUADS, "Legyen náluk # teljes kereted", 1, 1, 1, eternal)
    ),
    EDZO(
        "Edzőzseni",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.SQUADS, "Legyen # klubodnak teljes kerete", 1, 2, 2),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 5, 6),
        Task(Kind.POWER, "Legyen egy legalább #-as erejű klubod", 6, 8, 8)
    ),
    MAGNAS(
        "Stadionmágnás",
        Task(Kind.CLUBS, "Legyen # klubod", 6, 8, 9),
        Task(Kind.ARENAS, "Legyen # arénád", 5, 7, 8),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 65, 125, 180),
        Task(Kind.ARENAS, "Legyen # aranyklubod arénával", 1, 1, 1, golden)
    ),
    TEMPLOM(
        "Templomépítő",
        Task(Kind.CLUBS, "Legyen # klubod", 4, 5, 6),
        Task(Kind.TEMPLES, "Építs # Focitemplomot", 1, 2, 3),
        Task(Kind.GALAXY, "Építs # Galaktikus Arénát", 1, 1, 1),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 60, 120, 190)
    ),
    TABOR(
        "Százezres tábor",
        Task(Kind.CLUBS, "Legyen # klubod", 4, 5, 6),
        Task(Kind.SEATS, "Legyen # ezer megépített ülőhelyed", 100, 130, 170),
        Task(Kind.TEMPLES, "Építs # Focitemplomot", 1, 1, 1),
        Task(Kind.WINS, "Nyerj # rangadót", 2, 4, 5)
    ),
    JEGY(
        "Jegykirály",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 7, 8),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 5, 6),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 65, 130, 170),
        Task(Kind.BEST, "Kapj egyszerre legalább # millió jegyárat", 28, 48, 56)
    ),
    ARANYLAZ(
        "Aranyláz",
        Task(Kind.CLUBS, "Legyen # aranyklubod", 2, 3, 3, golden),
        Task(Kind.ARENAS, "Legyen # arénád", 4, 5, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 6, 7),
        Task(Kind.CUPS, "Szerezz # trófeát (a megnyert Nagydöntő is az)", 1, 1, 1)
    ),
    VILAG(
        "Világhódító",
        Task(Kind.COLORS, "Legyen klubod # különböző színből", 6, 6, 6),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 5, 6),
        Task(Kind.HIRES, "Igazolj # játékost", 7, 12, 19),
        Task(Kind.CUPS, "Szerezz # trófeát (a megnyert Nagydöntő is az)", 1, 1, 1)
    ),
    EUROPA(
        "Európa-turista",
        Task(Kind.COUNTRIES, "Legyen klubod # különböző országból", 6, 7, 8),
        Task(Kind.ARENAS, "Legyen # arénád", 4, 5, 6),
        Task(Kind.HIRES, "Igazolj # játékost", 8, 10, 13),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 5, 6)
    ),
    TROFEA(
        "Trófeavadász",
        Task(Kind.CLUBS, "Legyen # klubod", 4, 6, 7),
        Task(Kind.ARENAS, "Legyen # arénád", 3, 4, 5),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 8),
        Task(Kind.CUPS, "Szerezz # trófeát (a megnyert Nagydöntő is az)", 2, 2, 2)
    ),
    SZTAR(
        "Sztárparádé",
        Task(Kind.CLUBS, "Legyen # klubod", 5, 6, 7),
        Task(Kind.STARS, "Legyen # klubodnak sztárja", 3, 3, 3),
        Task(Kind.STAR_WINS, "Nyerj # rangadót pályán lévő sztárral", 1, 2, 3),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 40, 75, 140)
    );

    fun doneCount(game: Game, index: Int): Int = tasks.count { it.done(game, index) }
    fun done(game: Game, index: Int): Boolean = tasks.all { it.done(game, index) }

    companion object {
        /** Mindenki más küldetést kap; választásnál mindenki más lapokat lát. */
        fun deal(game: Game, random: Random): Game {
            val pool = entries.shuffled(random)
            val pick = game.settings.pick
            return game.copy(
                phase = if (pick == QuestPick.DEAL) Phase.ROLL else Phase.CHOOSE,
                players = game.players.mapIndexed { i, p ->
                    p.copy(
                        quest = pool[i].takeIf { pick == QuestPick.DEAL }, mission = null, stats = Stats(),
                        offers = when (pick) {
                            QuestPick.DEAL -> emptyList()
                            QuestPick.FREE -> entries.toList()
                            QuestPick.FIVE -> pool.drop(i * OFFERED).take(OFFERED)
                        }
                    )
                }
            )
        }
    }
}
