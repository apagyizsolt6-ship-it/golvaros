package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** A küldetések választható hossza; a szám csak azonosít, körkorlát nincs. */
val questRounds = listOf(30 to "Rövid", 45 to "Normál", 60 to "Hosszú")

/** Eddig a körig lehet egyszer küldetést cserélni, ennyi millióért. */
const val SWAP_UNTIL = 10
const val SWAP_PRICE = 50

/** Egy színből ennyi klub számít a küldetésben. */
const val HUE_LIMIT = 2

/** Minden először teljesített feladat jutalma, millióban. */
const val TASK_REWARD = 30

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

/** A feladatok fajtái; a körökre (RINGS) és a színekre (HUES) osztott feladatok az egész táblára szétszórják a küldetést. */
enum class Kind {
    SPREAD, WINS, STAR_GALAXY, ARENA_HUES, TEMPLE_HUES, CITIES, SEATS, FULL_HUES, LEVELS, ARENAS, WIN_HUES, BEATEN,
    UPSETS, AWAY, STREAK, WIN_RINGS, GOALS, GOAL_RINGS, TICKETS, PAYERS, BEST, TICKET_RINGS, MONEY, SPONSOR, ARENA_RINGS,
    STAR_HUES, STAR_WINS, SQUADS, POWER, HIRES, KEEPER_RINGS, STAR_GOALS, STAR_RINGS, CUPS, FINALS, FINAL_CLUBS, PAIRS, PAIR_ARENA
}

/**
 * Egy küldetés egyik feladata. A célszámok sorban a rövid, a normál és a hosszú játékhoz tartoznak;
 * a [text] kettőskeresztje helyére a célszám kerül. Egyik feladat sem köt meg színt, országot vagy klubot.
 */
class Task(
    val kind: Kind,
    val text: String,
    private val short: Int,
    private val normal: Int,
    private val long: Int
) {
    /** A körönkénti rangadó győzelmei a játékosszám szerint oszlanak el, ezért ott más a cél. */
    fun target(game: Game): Int {
        val base = when {
            game.settings.rounds < 45 -> short
            game.settings.rounds < 60 -> normal
            else -> long
        }
        return when (kind) {
            Kind.WINS -> when (game.players.size) {
                2 -> (base * 4 + 1) / 3
                4 -> (base * 3 + 2) / 4
                else -> base
            }
            // Ennyi ellenfél van összesen
            Kind.PAYERS, Kind.BEATEN -> minOf(base, game.players.size - 1).coerceAtLeast(1)
            else -> base
        }
    }

    fun describe(game: Game): String = text.replace("#", target(game).toString())

    fun progress(game: Game, index: Int): Int {
        val player = game.players[index]
        val stats = player.stats
        val own = game.clubsOf(index)
        fun hues(clubs: List<Field>) = clubs.map { it.hue }.distinct().size
        fun rings(codes: Collection<String>) = codes.map { Board.ringOf(it) }.distinct().size
        fun level(least: Int) = own.filter { game.level(it.code) >= least }
        fun stars() = own.filter { game.hasStar(it.code) }
        return when (kind) {
            // Amíg egy körről hiányzik klub, addig annyival kevesebb a haladás
            Kind.SPREAD -> minOf(counted(own), target(game) - (3 - rings(own.map { it.code }))).coerceAtLeast(0)
            Kind.WINS -> stats.wins.values.sum()
            Kind.STAR_GALAXY -> level(GALACTIC).count { game.hasStar(it.code) }
            Kind.ARENA_HUES -> hues(level(ARENA))
            Kind.TEMPLE_HUES -> hues(level(TEMPLE))
            Kind.CITIES -> level(CITY).size
            Kind.SEATS -> own.sumOf { seats(it.code, game.level(it.code)) } / 1_000
            Kind.FULL_HUES -> hues(level(FULL_SEATS))
            Kind.LEVELS -> game.levelsOf(index)
            Kind.ARENAS -> level(ARENA).let { minOf(counted(it), target(game) - (3 - hues(it)).coerceAtLeast(0)).coerceAtLeast(0) }
            Kind.WIN_HUES -> stats.wins.keys.map { Board.clubs.getValue(it).hue }.distinct().size
            Kind.BEATEN -> stats.beaten.size
            Kind.UPSETS -> stats.upsets
            Kind.AWAY -> stats.away
            Kind.STREAK -> stats.bestStreak
            Kind.WIN_RINGS -> rings(stats.wins.keys)
            Kind.GOALS -> stats.goals.values.sum()
            Kind.GOAL_RINGS -> rings(stats.goals.keys)
            Kind.TICKETS -> stats.tickets / 2
            Kind.PAYERS -> stats.payers.size
            Kind.BEST -> stats.bestTicket / 2
            Kind.TICKET_RINGS -> stats.ticketRings.size
            Kind.MONEY -> player.money / 2
            Kind.SPONSOR -> stats.sponsor / 2
            Kind.ARENA_RINGS -> rings(level(ARENA).map { it.code })
            Kind.STAR_HUES -> hues(stars())
            Kind.STAR_WINS -> stats.starWins
            Kind.SQUADS -> own.count { game.staffOf(it.code).size == staffNames.size }
            Kind.POWER -> own.maxOfOrNull { game.basePower(it) + (game.ace(it.code, rested = true)?.power ?: 0) } ?: 0
            Kind.HIRES -> stats.hired
            Kind.KEEPER_RINGS -> rings(own.map { it.code }.filter { 0 in game.staffOf(it) })
            Kind.STAR_GOALS -> stats.starGoals
            Kind.STAR_RINGS -> rings(stars().map { it.code })
            // A megnyert Nagydöntő is trófeának számít
            Kind.CUPS -> game.trophiesOf(index).size + stats.finals.values.sum()
            Kind.FINALS -> stats.finals.values.sum()
            Kind.FINAL_CLUBS -> stats.finalClubs.size
            Kind.PAIRS -> pairs(game, index).size
            Kind.PAIR_ARENA -> pairs(game, index).count { (a, b) -> maxOf(game.level(a), game.level(b)) >= ARENA }
        }
    }

    fun done(game: Game, index: Int): Boolean = progress(game, index) >= target(game)

    /** Közelebb visz-e ehhez a még nyitott feladathoz, ha a játékosé lesz a [club]. */
    fun helps(game: Game, index: Int, club: Field): Boolean {
        val target = target(game)
        val now = progress(game, index)
        if (now >= target) return false
        // Egy színből a harmadik klub már csak szomszédnak jó
        if (kind != Kind.PAIRS && game.sameHue(index, club) >= HUE_LIMIT) return false
        val own = game.clubsOf(index)
        val stats = game.players[index].stats
        // Ami egyszer már sikerült egy színnel vagy körrel, ahhoz nem kell új klub
        val past: Collection<String> = when (kind) {
            Kind.WIN_HUES, Kind.WIN_RINGS -> stats.wins.keys
            Kind.GOAL_RINGS -> stats.goals.keys
            else -> emptyList()
        }
        val ring = Board.ringOf(club.code)
        val newRing = (own.map { it.code } + past).none { Board.ringOf(it) == ring } &&
            !(kind == Kind.TICKET_RINGS && ring in stats.ticketRings)
        val hues = (own.map { it.hue } + past.map { Board.clubs.getValue(it).hue }).distinct()
        return when (kind) {
            Kind.SPREAD, Kind.PAIRS -> progress(game.copy(owners = game.owners + (club.code to index)), index) > now
            Kind.ARENA_HUES, Kind.TEMPLE_HUES, Kind.FULL_HUES, Kind.WIN_HUES, Kind.STAR_HUES -> hues.size < target && club.hue !in hues
            Kind.WIN_RINGS, Kind.GOAL_RINGS, Kind.TICKET_RINGS, Kind.ARENA_RINGS, Kind.KEEPER_RINGS, Kind.STAR_RINGS -> newRing
            Kind.SEATS -> capacity(club.code) >= 40_000 && own.sumOf { capacity(it.code) } / 1_000 < target
            Kind.ARENAS, Kind.FINAL_CLUBS -> own.size < target
            else -> false
        }
    }

    /** Miért kell hozzá a [club]: a vásárlásnál a játékos ezt olvassa. */
    fun reason(game: Game, index: Int, club: Field): String {
        if (kind != Kind.SPREAD) return "ehhez: ${describe(game)}."
        val after = progress(game.copy(owners = game.owners + (club.code to index)), index)
        return "ez lenne a(z) $after. a szükséges ${target(game)} klubból.".replace("a(z) 1.", "az 1.").replace("a(z) 5.", "az 5.").replace("a(z)", "a")
    }

    /** Mit érdemes most tenni ezért a feladatért; a Küldetés gomb tippje. */
    fun hint(game: Game, index: Int): String {
        val own = game.clubsOf(index)
        val player = game.players[index]
        val left = target(game) - progress(game, index)
        fun away(ring: Int): String = if (player.ring == ring) "éppen ezen a körön jársz" else "${game.stepsToRing(index, ring)} mező múlva odaérsz"
        fun missing(codes: Collection<String>): Int? = (0..2).firstOrNull { r -> codes.none { Board.ringOf(it) == r } }
        val derby = if (game.round % CLASH_EVERY == 0) "ennek a körnek a végén" else "a következő kör végén"
        /** A legközelebb álló klub, amelyiket az adott szintig érdemes építeni. */
        fun build(least: Int, fits: (Field) -> Boolean = { true }): String {
            val club = own.filter { game.level(it.code) < least && fits(it) }.minByOrNull { c -> (game.level(c.code) + 1..least).sumOf { upgradePrice(c, it) } }
                ?: return "Vegyél még egy klubot olyan színből vagy körről, ahol még nincs!"
            return "Fejleszd ezt: ${club.name}. Még ${least - game.level(club.code)} szint, és kész: ${levelNames[least]}."
        }
        fun fresh(least: Int): (Field) -> Boolean {
            val ready = own.filter { game.level(it.code) >= least }.map { it.hue }.toSet()
            return { it.hue !in ready }
        }
        fun ringClub(codes: Collection<String>, what: String): String {
            val ring = missing(codes) ?: return "Folytasd így, már minden körön megvan!"
            return own.filter { Board.ringOf(it.code) == ring }.maxByOrNull { game.power(it) }?.let { "$what: ${it.name}. Ez a(z) ${ringNames[ring]} körön van." }
                ?: "Kell egy klub a(z) ${ringNames[ring]} körről, ${away(ring)}."
        }
        return when (kind) {
            Kind.SPREAD -> missing(own.map { it.code })?.let { "A(z) ${ringNames[it]} körről még nincs klubod, ${away(it)}. Tegyél félre rá pénzt!" }
                ?: "Még $left klub hiányzik. Olyan színűt vegyél, amiből még nincs $HUE_LIMIT!"
            Kind.WINS, Kind.STREAK, Kind.BEATEN, Kind.GOALS -> "A következő rangadó $derby jön. Addig erősítsd azt a klubodat, amelyik még nem játszott!"
            Kind.STAR_GALAXY -> own.maxByOrNull { game.level(it.code) }?.let {
                if (game.level(it.code) < GALACTIC) "Építsd tovább ezt: ${it.name}. Még ${GALACTIC - game.level(it.code)} szint a csúcsig." else "Vigyél sztárt ide: ${it.name}!"
            } ?: "Vegyél egy olcsó klubot, azt a legolcsóbb végigépíteni."
            Kind.ARENA_HUES, Kind.ARENAS -> build(ARENA, if (kind == Kind.ARENA_HUES) fresh(ARENA) else { _ -> true })
            Kind.TEMPLE_HUES -> build(TEMPLE, fresh(TEMPLE))
            Kind.CITIES -> build(CITY)
            Kind.SEATS -> own.filter { game.level(it.code) < FULL_SEATS }.maxByOrNull { capacity(it.code) }
                ?.let { "Építs lelátót itt: ${it.name}. ${"%,d".format(capacity(it.code)).replace(',', ' ')} férőhelyes lehet!" } ?: "Vegyél egy nagy stadionú klubot!"
            Kind.FULL_HUES -> build(FULL_SEATS, fresh(FULL_SEATS))
            Kind.LEVELS -> "Még $left szint kell. Minden körben lépj kettőt, az olcsó klubokon a legkönnyebb!"
            Kind.WIN_HUES -> own.filter { c -> player.stats.wins.keys.none { Board.clubs.getValue(it).hue == c.hue } }.maxByOrNull { game.power(it) }
                ?.let { "A következő rangadón ezzel állj ki: ${it.name}. Ilyen színnel még nem nyertél." } ?: "Vegyél egy klubot új színből!"
            Kind.UPSETS -> own.minByOrNull { game.power(it) }?.let { "A következő rangadón a gyengébb csapatoddal állj ki: ${it.name}." } ?: "Vegyél egy klubot a rangadóhoz!"
            Kind.AWAY -> "Ez akkor sikerülhet, ha téged hívnak ki. Tartogass egy erős klubot, ami még nem játszott!"
            Kind.WIN_RINGS -> ringClub(player.stats.wins.keys, "A következő rangadón ezzel állj ki")
            Kind.GOAL_RINGS -> ringClub(player.stats.goals.keys, "A következő rangadón ezzel állj ki")
            Kind.TICKETS, Kind.PAYERS, Kind.BEST -> own.filter { game.level(it.code) < MAX_LEVEL }.maxByOrNull { game.ticketOf(it, game.level(it.code) + 1) }
                ?.let { "Fejleszd ezt: ${it.name}. A jegye ${money(game.ticketOf(it, game.level(it.code) + 1))} lesz!" } ?: "Vegyél klubot, hogy jegyet szedhess!"
            Kind.TICKET_RINGS -> (0..2).firstOrNull { it !in player.stats.ticketRings }.let { ring ->
                val name = ringNames[ring ?: 0]
                if (own.any { Board.ringOf(it.code) == ring }) "A(z) $name körről még nincs jegybevételed. Fejleszd az ottani klubodat, és várd a vendégeket!"
                else "A(z) $name körről még nincs klubod, ${away(ring ?: 0)}."
            }
            Kind.MONEY -> "Még $left millió hiányzik. Most inkább gyűjts, és csak a legfontosabbra költs!"
            Kind.SPONSOR -> if (game.templesOf(index).isEmpty()) build(TEMPLE) + " Onnantól minden 5. körben fizet a névadó szponzor." else "A névadó szponzor minden 5. körben fizet. Egy újabb Focitemplom még többet hoz!"
            Kind.ARENA_RINGS -> missing(own.filter { game.level(it.code) >= ARENA }.map { it.code }).let { ring ->
                if (ring == null || own.any { Board.ringOf(it.code) == ring }) build(ARENA) { Board.ringOf(it.code) == ring }
                else "Kell egy klub a(z) ${ringNames[ring]} körről, ${away(ring)}."
            }
            Kind.STAR_HUES, Kind.STAR_RINGS, Kind.STAR_GOALS, Kind.STAR_WINS -> own.filter { !game.hasStar(it.code) && game.level(it.code) >= ARENA }.minByOrNull { it.group!!.price }
                ?.let { "Vigyél sztárt ide: ${it.name}. A piacon vagy a licitben vehetsz, de az akadémián nevelhetsz is!" } ?: if (own.any { game.hasStar(it.code) }) "Állj ki a sztáros klubjaiddal a rangadón!" else build(ARENA) + " Oda már jöhet sztár."
            Kind.SQUADS, Kind.POWER, Kind.HIRES -> own.filter { game.staffOf(it.code).size < staffNames.size }.maxByOrNull { game.staffOf(it.code).size * 10 + game.basePower(it) }
                ?.let { "Igazolj játékost ide: ${it.name}. A piacon, az IGAZ mezőn vagy a saját klubodra lépve teheted meg." } ?: "Vegyél még egy klubot, ahová igazolhatsz!"
            Kind.KEEPER_RINGS -> ringClub(own.map { it.code }.filter { 0 in game.staffOf(it) }, "Kapust ide igazolj")
            Kind.CUPS, Kind.FINALS, Kind.FINAL_CLUBS -> "A Nagydöntő mezőig még ${game.stepsTo(index) { ring, field -> ring == Board.GOLD && field.code == "DÖNTŐ" }} mező. Addig erősítsd a legjobb csapatodat!"
            Kind.PAIRS -> Board.pairs.firstNotNullOfOrNull { (a, b) ->
                when {
                    game.owners[a] == index && b !in game.owners -> Board.clubs.getValue(b)
                    game.owners[b] == index && a !in game.owners -> Board.clubs.getValue(a)
                    else -> null
                }
            }?.let { club -> "Ez a szomszéd még szabad: ${club.name}. ${game.stepsTo(index) { _, field -> field.code == club.code }} mezőre van tőled." }
                ?: "Vegyél olyan klubot, ami mellett szabad a szomszéd, vagy ajánlj cserét!"
            Kind.PAIR_ARENA -> pairs(game, index).flatMap { listOf(it.first, it.second) }.maxByOrNull { game.level(it) }?.let { code -> build(ARENA) { it.code == code } }
                ?: "Előbb egy szomszédpár kell."
        }.replace("A(z) arany", "Az arany").replace("a(z) arany", "az arany").replace("A(z)", "A").replace("a(z)", "a")
    }
}

/** Ennyi klub számít: egy színből legfeljebb [HUE_LIMIT]. */
private fun counted(clubs: List<Field>): Int = clubs.groupBy { it.hue }.values.sumOf { minOf(it.size, HUE_LIMIT) }

private fun pairs(game: Game, index: Int): List<Pair<String, String>> =
    Board.pairs.filter { (a, b) -> game.owners[a] == index && game.owners[b] == index }

/** Titkos nagy küldetések; aki elsőként teljesíti mind a négy feladatát, az nyer. */
@Serializable
enum class Quest(val title: String, val tip: String, vararg val tasks: Task) {
    GALAKTIKUS(
        "Galaktikus Álom", "Olcsó klubbal kezdd! Pirosnál 105, aranynál 700 millió végigépíteni.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 6, 7, 8),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 6, 9),
        Task(Kind.STAR_GALAXY, "Építs # Galaktikus Arénát, sztárral", 1, 1, 1),
        Task(Kind.ARENA_HUES, "Legyen arénád # különböző színből", 3, 3, 4)
    ),
    TEMPLOM(
        "Templomépítő", "Ne kezdj egyszerre ötöt, inkább hármat építs végig.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 8),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 6, 9),
        Task(Kind.TEMPLE_HUES, "Építs # Focitemplomot, mind más színből", 2, 3, 3),
        Task(Kind.CITIES, "Legyen # Stadionvárosod (13. szint)", 1, 1, 3)
    ),
    TABOR(
        "Százezres tábor", "A nagy stadionú klubok viszik előre, például a Real, a Dortmund, a Milan vagy az Inter.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 5, 7),
        Task(Kind.SEATS, "Legyen # ezer megépített ülőhelyed", 100, 160, 250),
        Task(Kind.FULL_HUES, "Legyen teljes lelátód # különböző színű klubnál", 3, 4, 5)
    ),
    EPITES(
        "Építésvezető", "Körönként kettőt léphetsz, ezért egyetlen kört se hagyj ki.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 6, 7, 8),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 5, 7),
        Task(Kind.LEVELS, "Legyen összesen # megépített szinted", 34, 40, 54),
        Task(Kind.ARENAS, "Legyen # arénád, legalább 3 színből", 4, 5, 6)
    ),
    DERBI(
        "Derbikirály", "A körforgó miatt több jó csapat kell, ne csak egyet erősíts.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 6, 9),
        Task(Kind.WIN_HUES, "Nyerj # különböző színű klubbal", 2, 3, 4),
        Task(Kind.BEATEN, "Győzz le # különböző ellenfelet", 2, 2, 2)
    ),
    ORIAS(
        "Óriásölő", "A gyengébb csapatod a titkos fegyvered. A körforgó miatt úgyis sorra kerül!",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 4),
        Task(Kind.UPSETS, "Győzz le # nálad erősebb csapatot", 1, 1, 1),
        Task(Kind.AWAY, "Nyerj #-szer az ellenfél stadionjában", 1, 2, 2)
    ),
    SOROZAT(
        "Sorozatgyőztes", "A legerősebb csapatodat tartogasd a harmadik meccsre.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 5, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 5, 6, 7),
        Task(Kind.STREAK, "Nyerj # rangadót egymás után", 2, 3, 3),
        Task(Kind.WIN_RINGS, "Nyerj # különböző kör klubjával", 2, 2, 3)
    ),
    GOLOK(
        "Gólgyáros", "A vesztes meccsen lőtt gól is számít, ezért játssz sokat.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 5, 7),
        Task(Kind.GOALS, "Lőjetek összesen # gólt", 9, 14, 20),
        Task(Kind.GOAL_RINGS, "Lőjetek gólt mind a # kör klubjaival", 3, 3, 3)
    ),
    JEGY(
        "Jegykirály", "Ahol a többiek sűrűn járnak, ott építkezz először.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.TICKETS, "Szedj be # millió jegybevételt", 48, 78, 135),
        Task(Kind.PAYERS, "Fizessen neked jegyet mind a # ellenfeled", 3, 3, 3)
    ),
    FOGAS(
        "Nagy Fogás", "A sztár másfélszerezi, a telt ház duplázza a jegyet.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 5, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.BEST, "Kapj egyetlen jegyből # milliót", 21, 34, 50),
        Task(Kind.TICKET_RINGS, "Legyen jegybevételed # különböző körről", 2, 2, 3)
    ),
    MILLIARD(
        "Milliárdos", "Előbb építs, utána gyűjts!",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 5, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.MONEY, "Legyen egyszerre # millió a kasszádban", 900, 950, 1000),
        Task(Kind.ARENA_HUES, "Legyen arénád # különböző színből", 3, 3, 4)
    ),
    SZPONZOR(
        "Szponzorok Kedvence", "A SZP mező és a Focitemplom névadó szponzora is számít.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.SPONSOR, "Gyűjts # millió szponzorpénzt", 40, 80, 130),
        Task(Kind.ARENA_RINGS, "Legyen arénád # különböző körön", 2, 2, 3)
    ),
    SZTAR(
        "Sztárparádé", "A piacon mindig van két sztár, és az akadémián nevelt sztárod is számít.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 5, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 7),
        Task(Kind.STAR_HUES, "Legyen # sztárod, mind más színű klubnál", 3, 4, 5),
        Task(Kind.STAR_WINS, "Nyerj # rangadót pályán lévő sztárral", 3, 4, 5)
    ),
    EDZO(
        "Edzőzseni", "A győztes klub ingyen kap egy játékost.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 5, 7),
        Task(Kind.SQUADS, "Legyen # klubodnak teljes kerete", 2, 3, 4),
        Task(Kind.POWER, "Legyen egy klubod, aminek az ereje legalább #", 10, 11, 12)
    ),
    KUTATO(
        "Tehetségkutató", "A piacon és a saját klubodra lépve is igazolhatsz.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 5, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.HIRES, "Igazolj # játékost vagy sztárt", 9, 13, 19),
        Task(Kind.KEEPER_RINGS, "Legyen kapusod mind a # kör egy-egy klubjánál", 3, 3, 3)
    ),
    CSATAR(
        "Sztárcsatár", "Minél hamarabb igazolj sztárt, mert a gólokhoz idő kell.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 5, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 6),
        Task(Kind.STAR_GOALS, "Lőjenek a sztárjaid # gólt", 3, 5, 6),
        Task(Kind.STAR_RINGS, "Legyen sztárod # különböző körön", 2, 2, 2)
    ),
    TROFEA(
        "Trófeavadász", "A megnyert Nagydöntő is trófeának számít, így nem akadhatsz el.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 7),
        Task(Kind.CUPS, "Szerezz # trófeát (a megnyert Nagydöntő is az)", 2, 2, 2),
        Task(Kind.ARENA_HUES, "Legyen arénád # különböző színből", 3, 4, 6)
    ),
    DONTO(
        "Döntőhős", "Az is számít, ha téged hívnak ki a Nagydöntőre.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 5, 6),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 5, 6),
        Task(Kind.FINALS, "Nyerj # Nagydöntőt", 1, 1, 2),
        Task(Kind.FINAL_CLUBS, "Játssz Nagydöntőt # különböző klubbal", 2, 2, 2)
    ),
    KORUTAZO(
        "Körutazó", "Aranyklub mindenkinek jut: 12 van, és egy játékosé csak 3 lehet.",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 8),
        Task(Kind.WINS, "Nyerj # rangadót", 3, 4, 8),
        Task(Kind.ARENA_RINGS, "Legyen arénád mind a # körön", 3, 3, 3),
        Task(Kind.WIN_RINGS, "Nyerj # különböző kör klubjával", 2, 3, 3)
    ),
    SZOMSZED(
        "Szomszédvár", "Bárhol jó a táblán. Figyeld, melyik klubod mellett szabad még a szomszéd!",
        Task(Kind.SPREAD, "Legyen # klubod, minden körről legalább 1", 5, 6, 7),
        Task(Kind.WINS, "Nyerj # rangadót", 4, 5, 7),
        Task(Kind.PAIRS, "Legyen # szomszédpárod: két egymás melletti klub", 1, 2, 2),
        Task(Kind.PAIR_ARENA, "Legyen legalább 1 aréna egy szomszédpárodban", 1, 1, 1)
    );

    /** A legközelebb álló nyitott feladat tippje. */
    fun hint(game: Game, index: Int): String? = tasks.filter { !it.done(game, index) }.maxByOrNull {
        it.progress(game, index).toFloat() / it.target(game) + (if (it.kind == Kind.SPREAD) 0.35f else 0f)
    }?.hint(game, index)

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
