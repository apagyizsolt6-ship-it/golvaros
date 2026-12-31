package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.random.Random

/** Minden pénzösszeg fél millióban van tárolva, mert a fejlesztés ára lehet 7,5 millió is. */
fun million(value: Int): Int = value * 2

fun money(half: Int): String {
    val sign = if (half < 0) "–" else ""
    val abs = kotlin.math.abs(half)
    return sign + (abs / 2) + (if (abs % 2 == 1) ",5" else "") + " M"
}

/** A választható játékhosszok, körökben. */
val roundChoices = listOf(
    30 to "Gyors", 50 to "Normál", 100 to "Hosszú", 150 to "Maraton"
)

/** Ennyi kör egy szezon a hosszú futamokon. */
const val SEASON = 50
val seasonPrizes = listOf(100, 50)

/** Jutalmak és kölcsön, millióban. */
const val LAP_REWARD = 50
const val DERBY_REWARD = 30

/** Tizenegyespárbajban szerzett győzelem és három egymás utáni győzelem ráadása. */
const val GOLDEN_BONUS = 10
const val STREAK = 3
const val STREAK_BONUS = 50

/** Ennyi körönként van kör végi rangadó. */
const val CLASH_EVERY = 2

/** Határidőnap: az 5., 15., 25. … kör elején titkos licit van a nagy nevekért. */
fun isWindow(round: Int): Boolean = round % 10 == 5
const val LOAN = 50
const val LOAN_BACK = 60

/** Ennyi körönként kap segítséget az utolsó helyezett. */
const val CATCH_UP_EVERY = 10
const val CATCH_UP = 30

/** Ennyi aranyklubja lehet egy játékosnak; aki már nem vehet többet, ennyit kap a szabad aranyklubon. */
const val MAX_GOLD = 3
const val GOLD_GIFT = 20

/** Az ősi riválisok meccse dupla pénzt ér. */
const val ETERNAL_REWARD = 60

/** A tábla változata; a régebbi szobákat az app nem nyitja meg. */
const val EDITION = 4
const val TROPHY_PRICE = 60
const val TROPHY_WORTH = 120
const val FINAL_REWARD = 100

/** Ennyi körönként indul Városi verseny, és ennyi a díja millióban. */
const val RACE_EVERY = 5
const val RACE_REWARD = 50

/** Városi verseny: aki először megcsinálja, viszi a díjat. */
@Serializable
enum class Race(val text: String) {
    GOLD("fejleszt aranyklubot"),
    AWAY("nyer rangadót az ellenfél stadionjában"),
    GOALS("lő három gólt egy meccsen"),
    TICKET("kap legalább $RACE_TICKET milliós jegyet"),
    HIRE("igazol egy játékost"),
    START("halad át a STARTon"),
    BUY("vesz új klubot"),
    ARENA("épít új arénát")
}
const val RACE_TICKET = 20

/** Ennyi körönként jön egy Őrült kör. */
const val CRAZY_EVERY = 10

@Serializable
enum class Crazy(val title: String, val text: String) {
    AKCIO("Akciónap", "minden szabad klub féláron"),
    TELT_HAZ("Telt házas nap", "minden jegy dupla"),
    DERBI("Derbinap", "mindenki játszik egy rangadót"),
    KEREK("Kerékparti", "mindenki pörget egyet")
}

/** A Szerencsekerék mezői, a rajzolt sorrendben. */
@Serializable
enum class Prize(val label: String, val text: String) {
    M50("+50 M", "50 milliót nyert"),
    BUILD("Építkezés", "ingyen fejleszthet egy klubot"),
    TAX("–20 M", "20 milliót fizet"),
    AGAIN("Újra", "még egyszer jön"),
    M100("+100 M", "a főnyereményt, 100 milliót nyert"),
    DOUBLE("Dupla", "a következő jegybevétele dupla"),
    SWAP("Csere", "helyet cserél valakivel"),
    HIRE("Igazolás", "ingyen igazolhat egy játékost")
}

@Serializable
data class Wheel(val seq: Int, val player: Int, val prize: Prize)
const val START_MONEY = 800
val pawnNames = listOf(
    "Labda", "Kupa", "Csapatbusz", "Hangosbemondó", "Síp", "Kesztyű",
    "Mez", "Dob", "Zászló", "Lapok", "Szotyi", "Kabalamaci"
)

/** A választható bábuszínek száma; a színek a képernyő kódjában vannak. */
const val COLOR_COUNT = 30

@Serializable
enum class BotLevel(val label: String) { EASY("Könnyű"), MEDIUM("Közepes"), HARD("Nehéz") }

@Serializable
enum class Phase { LOBBY, CHOOSE, ROLL, BUY, TRANSFER, DERBY, DERBY_REPLY, SELL, TRADE_REPLY, TROPHY, GRAND, UPGRADE, REVEAL, OVER, AUCTION, PENALTY }

/** Sporthír-kártyák. */
@Serializable
enum class Card(val title: String, val text: String) {
    TELT_HAZ("Telt ház", "A következő jegybevétel dupla"),
    BEAZAS("Beázott az öltöző", "Fizess 10 milliót"),
    SZTAR("Sztár a lelátón", "Mindenkitől 5 millió jár"),
    BUSZ("Lekésett csapatbusz", "Egy körből kimaradsz"),
    GOL("Utolsó perces gól", "A következő rangadón +2 erő"),
    SERULES("Megsérült a sztár", "Egy sztárod $INJURY_ROUNDS körig nem játszhat")
}

val staffNames = listOf("Kapus", "Védő", "Csatár")

/** Rangadó: a kihívó és az ellenfél klubja, majd a lejátszott meccs. */
@Serializable
data class Derby(
    val club: String,
    val rival: Int,
    val rivalClub: String? = null,
    val prize: Int = DERBY_REWARD,
    /** A kihívó sorszáma. */
    val by: Int = 0,
    val match: Match? = null,
    /** Melyik sztár játszik a két csapatban; null, ha nincs vagy pihen. */
    val star: Int? = null,
    val rivalStar: Int? = null,
    /** A kör végi rangadó, nem a táblán kihívott. */
    val round: Boolean = false,
    /** Ősi riválisok meccse. */
    val eternal: Boolean = false,
    val starName: String? = null,
    val rivalStarName: String? = null,
    /** Saját nevelésű sztár játszik-e; ő nem fárad el. */
    val starOwn: Boolean = false,
    val rivalStarOwn: Boolean = false
) {
    fun nameOf(home: Boolean): String? = if (home) starName else rivalStarName
}

/**
 * A kör rangadója: mindenki dobott egyet, és a legnagyobb dobó lett a kihívó, akinek van klubja.
 */
@Serializable
data class Clash(val seq: Int, val rolls: List<Int>, val by: Int)

/** Függő fizetés: a játékosnak előbb el kell adnia valamit, hogy kijöjjön. */
@Serializable
data class Due(val amount: Int, val to: Int?, val reason: String)

/** Csereajánlat a soron lévő játékostól. A [cash] fél millióban: pozitív, ha ő fizet, negatív, ha ő kap. */
@Serializable
data class Trade(val to: Int, val give: String?, val want: String?, val cash: Int = 0)

@Serializable
data class Player(
    val id: String,
    val name: String,
    val pawn: Int,
    /** A bábu színe; -1 a régebbi játékokban, ott a bábu dönti el. */
    val color: Int = -1,
    /** Üres helyre ültetett gépi játékos szintje; embernél null. */
    val bot: BotLevel? = null,
    /** A játékos kérte, hogy játsszon helyette a gép. */
    val away: Boolean = false,
    val money: Int = million(START_MONEY),
    val ring: Int = Board.OUTER,
    val pos: Int = 0,
    val loan: Boolean = false,
    /** Hány szabad klubot látott már; a könnyű gép minden másodikat veszi meg. */
    val seen: Int = 0,
    val fullHouse: Boolean = false,
    val missesTurn: Boolean = false,
    val derbyBonus: Boolean = false,
    /** Körbeért a mostani körén, a következő lépés a következő körbe viszi. */
    val closed: Boolean = false,
    /** Hány kölcsönt vett fel összesen; a [loan] csak az aktuális szezoné. */
    val debts: Int = 0,
    val mission: Mission? = null,
    val stats: Stats = Stats(),
    /** A végén megkapott küldetésjutalom. */
    val bonus: Int = 0,
    /** Az egész játék jegybevétele. */
    val tickets: Int = 0,
    /** Nagy küldetés a küldetéses módban. */
    val quest: Quest? = null,
    /** Ezekből a küldetésekből választhat a játék elején. */
    val offers: List<Quest> = emptyList(),
    val swapped: Boolean = false,
    /** A játék már jelezte, hogy valaki közel jár. */
    val near: Boolean = false,
    /** Egymás utáni rangadó-győzelmek. */
    val streak: Int = 0,
    /** Szeretné, ha a küldetéses játék most érne véget. */
    val enough: Boolean = false,
    /** Az egész játékban megnyert rangadók, a díjkiosztóhoz. */
    val derbies: Int = 0,
    /** Körforgó: ezek a klubjai már játszottak rangadót, amíg a többi sorra nem kerül. */
    val used: Set<String> = emptySet(),
    /** Amelyik feladataiért már megkapta a részjutalmat. */
    val paid: Set<Int> = emptySet(),
    /** Hány tehetséget indított el eddig; ettől drágul a következő. */
    val trained: Int = 0
)

@Serializable
data class Settings(
    /** A Birodalom módban ennyi körig tart; a küldetéses módban nincs körkorlát, csak a feladatok hossza függ tőle. */
    val rounds: Int = 30,
    /** Egy vagy két kockával lépnek. */
    val dice: Int = 2,
    val substitute: Boolean = true,
    val substituteLevel: BotLevel = BotLevel.MEDIUM,
    /** Küldetéses mód: nem a vagyon, hanem a titkos nagy küldetés dönt. */
    val quest: Boolean = false,
    val pick: QuestPick = QuestPick.DEAL,
    /** Annak a játékosnak az azonosítója, akinek a telefonja kommentál; null, ha mindenkié. */
    val speaker: String? = null,
    /** Az animációk tempója; közös, hogy a telefonok együtt járjanak. */
    val tempo: Tempo = Tempo.FULL
)

@Serializable
enum class Tempo(val label: String) { FULL("Teljes"), FAST("Gyors"), OFF("Ki") }

/** A legutóbbi fejlesztés, ebből játssza le minden telefon az építkezést. */
@Serializable
data class Build(val seq: Int, val player: Int, val code: String, val level: Int)

/** A játék legdrágább jegye. */
@Serializable
data class Dearest(val code: String, val player: Int, val price: Int)

/** Egy díj a játék végén; a [player] null, ha nem egy játékosé. */
data class Award(val title: String, val player: Int?, val text: String)

@Serializable
data class Move(val seq: Int, val player: Int, val path: List<Int>, val rolled: Boolean = true)

@Serializable
data class Game(
    val phase: Phase = Phase.LOBBY,
    val players: List<Player> = emptyList(),
    val owners: Map<String, Int> = emptyMap(),
    val levels: Map<String, Int> = emptyMap(),
    val turn: Int = 0,
    val round: Int = 1,
    val dice: List<Int> = emptyList(),
    /** Minden dobásnál nő, ebből tudja a képernyő, hogy guruljon a kocka. */
    val rollSeq: Int = 0,
    val move: Move? = null,
    /** Igazolt játékosok klubonként, a [staffNames] sorszámaival. */
    val staff: Map<String, List<Int>> = emptyMap(),
    val card: Card? = null,
    val derby: Derby? = null,
    val due: Due? = null,
    val trade: Trade? = null,
    /** Körönként egy csereajánlat tehető. */
    val traded: Boolean = false,
    /** Trófeák gazdái. */
    val trophies: Map<String, Int> = emptyMap(),
    val wheel: Wheel? = null,
    /** Dupla vagy hatos dobás után a lépés végén pörgetés jár. */
    val spin: Boolean = false,
    /** A kerék ajándékai erre a körre: újabb dobás, ingyen fejlesztés. */
    val again: Boolean = false,
    val freeUpgrade: Boolean = false,
    val freeHire: Boolean = false,
    /** Ebben a körben már lépett egy szintet, még egyet léphet. */
    val built: Boolean = false,
    val build: Build? = null,
    val crazy: Crazy? = null,
    /** A most futó Városi verseny. */
    val race: Race? = null,
    /** Derbinapon a soron lévő már játszott. */
    val derbyDone: Boolean = false,
    /** Klubonként a leigazolt sztár: Gólvágó vagy Vezér. */
    val stars: Map<String, Int> = emptyMap(),
    /** Klubok, amelyeknek a sztárja a következő meccsen pihen, illetve meddig sérült. */
    val tired: Set<String> = emptySet(),
    val injured: Map<String, Int> = emptyMap(),
    val clash: Clash? = null,
    /** Ha nem null, csak ehhez a klubhoz lehet most igazolni, mert a bábu itt áll. */
    val hireClub: String? = null,
    /** Egyetlen játékost lehet igazolni (saját klub vagy átigazolási időszak), eladni nem. */
    val hireOne: Boolean = false,
    /** Honnan jött a klub sztárja; ha nincs benne, a klub saját híressége. */
    val starFrom: Map<String, String> = emptyMap(),
    val coaches: Map<String, Coach> = emptyMap(),
    val talents: List<Talent> = emptyList(),
    /** Az átigazolási piac lapjai. */
    val market: List<Lot> = emptyList(),
    /** Ebben a körben már igazolt a piacról, illetve átvitt egy sztárt. */
    val signed: Boolean = false,
    val moved: Boolean = false,
    /** Az IGAZ mezőn ebben a körben minden lap féláron van. */
    val sale: Boolean = false,
    /** Ebben a körben már nem építhet többet. */
    val maxed: Boolean = false,
    val signing: Signing? = null,
    val auction: Auction? = null,
    /** A folyamatban lévő tizenegyes; a [kick] az utolsó rúgás, ezt játsszák le a telefonok. */
    val duel: Duel? = null,
    val kick: Kick? = null,
    /** Minden sorsolásnál és meccsnél nő. */
    val clashSeq: Int = 0,
    val matchSeq: Int = 0,
    /** Aki teljesítette a küldetését. */
    val winner: Int? = null,
    /** Aki szünetet kért; amíg nem null, áll a játék. */
    val pausedBy: String? = null,
    /** Klubonként az összes jegybevétel. */
    val income: Map<String, Int> = emptyMap(),
    /** A sztárok góljai, "játékos:név" kulccsal. */
    val goals: Map<String, Int> = emptyMap(),
    val dearest: Dearest? = null,
    val edition: Int = 1,
    val report: SeasonReport? = null,
    val log: List<String> = emptyList(),
    val settings: Settings = Settings()
) {
    val current: Player get() = players[turn]
    val field: Field get() = Board.ring(current.ring)[current.pos]
    /** Akinek éppen döntenie kell; rangadón nem a soron lévő játékos. */
    val actor: Int
        get() = when (phase) {
            Phase.CHOOSE -> players.indexOfFirst { it.quest == null }.coerceAtLeast(0)
            Phase.DERBY_REPLY -> derby?.rival ?: turn
            Phase.TRADE_REPLY -> trade?.to ?: turn
            Phase.DERBY -> challenger
            Phase.AUCTION -> bidders().firstOrNull() ?: turn
            Phase.PENALTY -> aimers().firstOrNull() ?: turn
            Phase.REVEAL -> winner ?: turn
            else -> turn
        }
    /** Aki a rangadón kihív: a kör rangadóján a sorsolás győztese. */
    val challenger: Int get() = clash?.by ?: turn
    val playing: Boolean get() = phase != Phase.LOBBY && phase != Phase.OVER

    /** Amelyik klubjához most igazolhat a soron lévő játékos. */
    fun hireable(): List<Field> =
        clubsOf(turn).filter { (hireClub == null || it.code == hireClub) && staffOf(it.code).size < staffNames.size }

    fun staffOf(code: String): List<Int> = staff[code].orEmpty()
    /** Akik még nem adták be a licitjüket. */
    fun bidders(): List<Int> = auction?.takeIf { it.open }?.let { a -> players.indices.filter { it !in a.bids } }.orEmpty()

    /** A lövő és a kapus közül, aki még nem döntött. */
    fun aimers(): List<Int> {
        val d = duel?.takeIf { phase == Phase.PENALTY } ?: return emptyList()
        return listOfNotNull(shooter.takeIf { d.shot == null }, goalie.takeIf { d.dive == null })
    }
    val shooter: Int get() = derby?.let { if (duel?.home != false) it.by else it.rival } ?: turn
    val goalie: Int get() = derby?.let { if (duel?.home != false) it.rival else it.by } ?: turn

    /** Mennyivel jobb a csapat a tizenegyesnél a másiknál; a lövőre és a kapusra más-más játékos számít. */
    fun edge(home: Boolean, shooting: Boolean): Float {
        val d = derby ?: return 0f
        val code = if (home) d.club else d.rivalClub ?: return 0f
        val gap = derbyPower(Board.clubs.getValue(d.club), d.by) - derbyPower(Board.clubs.getValue(d.rivalClub ?: return 0f), d.rival, true)
        val star = if (home) d.star else d.rivalStar
        return ((if (home) gap else -gap) / 3f).coerceIn(-1f, 1f) +
            (if ((if (shooting) 2 else 0) in staffOf(code)) ROLE_EDGE else 0f) +
            (if (coaches[code] == Coach.TIZENEGYES) MASTER_EDGE else 0f) +
            (if (level(code) >= SECTORS) FANS_EDGE else 0f) + (if (shooting && star == SCORER) SCORER_EDGE else 0f)
    }

    /** A klub ereje a sztárja nélkül; a teljes keret még egyet hozzátesz. */
    fun basePower(club: Field): Int = club.group!!.power + staffOf(club.code).size +
        (if (staffOf(club.code).size == staffNames.size) 1 else 0) + (junior(club.code)?.power ?: 0) +
        (if (level(club.code) >= FULL_SEATS) 1 else 0) + (if (level(club.code) >= TEMPLE) 1 else 0) + (if (level(club.code) >= GALACTIC) 1 else 0)
    fun power(club: Field): Int = basePower(club) + (ace(club.code)?.power ?: 0)

    /** A sztár, ha van, és most pályára léphet. */
    fun playingStar(code: String): Int? = stars[code]?.takeIf { code !in tired && !isInjured(code) }
    fun isInjured(code: String): Boolean = round <= (injured[code] ?: 0)
    fun starOf(code: String): StarRef? = stars[code]?.let { StarRef(starFrom[code] ?: code, it) }
    fun starName(code: String): String? = starOf(code)?.name
    fun hasStar(code: String): Boolean = code in stars || grown(code) != null

    /** A klub még fejlődő tehetsége, illetve kész saját sztárja. */
    fun junior(code: String): Talent? = talents.firstOrNull { it.club == code && !it.grown }
    fun grown(code: String): Talent? = talents.firstOrNull { it.club == code && it.grown }

    /** Aki sztárként pályára lép: a két sztár közül a jobbik. A hazatérő sztár eggyel erősebb. */
    fun ace(code: String, rested: Boolean = false): Ace? {
        val bought = (if (rested) stars[code] else playingStar(code))?.let { kind ->
            val star = StarRef(starFrom[code] ?: code, kind)
            Ace(star.name, kind, starPowers[kind] + (if (star.from == code) 1 else 0), false)
        }
        val own = grown(code)?.let { Ace(it.name, SCORER, it.power, true) }
        return listOfNotNull(own, bought).maxByOrNull { it.power }
    }

    fun talentsOf(player: Int): List<Talent> = talents.filter { it.owner == player }
    fun coachesOf(player: Int): Int = clubsOf(player).count { it.code in coaches }

    /** Ennyi kör kell egy szintlépéshez: hosszabb játékban lassabb, a Tanárnál eggyel gyorsabb. */
    fun growTime(code: String?): Int =
        (if (settings.rounds < 45) 3 else if (settings.rounds < 100) 4 else 5) - (if (coaches[code] == Coach.TANAR) 1 else 0)

    fun lotPrice(lot: Lot): Int {
        val full = when (lot.ware) {
            Ware.STAR -> lot.star!!.price
            Ware.PLAYER -> million(3)
            Ware.COACH -> million(Coach.entries[lot.kind].price)
            Ware.TALENT -> million(listOf(10, 20, 30)[current.trained.coerceIn(0, 2)])
        }
        return if (lot.half || sale) (full + 1) / 2 else full
    }

    /** Amennyit a bank a lecserélt sztárért ad. */
    fun refund(code: String): Int = starOf(code)?.let { it.price / 2 } ?: 0

    /** Melyik klubjaihoz jöhet a lap, ha a pénzt nem nézzük. */
    fun lotClubs(lot: Lot): List<Field> {
        if (lot.sold != null) return emptyList()
        val own = clubsOf(turn)
        // Akinek betelt az edzői vagy az akadémiai kerete, az csak cserélhet, illetve nem vehet
        val room = when (lot.ware) {
            Ware.COACH -> own.count { it.code in coaches } < MAX_COACHES
            Ware.TALENT -> talents.count { it.owner == turn && !it.grown } < MAX_TALENTS
            else -> true
        }
        return own.filter { c ->
            when (lot.ware) {
                Ware.STAR -> level(c.code) >= ARENA
                Ware.PLAYER -> lot.kind !in staffOf(c.code)
                Ware.COACH -> coaches[c.code]?.ordinal != lot.kind && (room || c.code in coaches)
                Ware.TALENT -> room && junior(c.code) == null
            }
        }
    }
    private fun affords(lot: Lot, club: Field): Boolean =
        current.money + (if (lot.ware == Ware.STAR) refund(club.code) else 0) >= lotPrice(lot)
    fun canSignLot(lot: Lot, club: Field): Boolean = affords(lot, club) && club in lotClubs(lot)

    /** Van-e olyan lap a piacon, amit a soron lévő most meg tud venni. */
    val canDeal: Boolean get() = !signed && market.any { lot -> lotClubs(lot).any { affords(lot, it) } }

    /** Akik beszállhatnak a licitbe: van arénájuk, ahová a sztár mehet. */
    fun canBid(player: Int): Boolean =
        arenasOf(player) > 0 && auction?.stars.orEmpty().any { players[player].money >= it.least }

    val hireCost: Int get() = if (freeHire) 0 else if (sale) million(3) / 2 else million(3)
    /** Eladáskor annyit kap, hogy a féláras játékoson ne lehessen nyerészkedni. */
    val releasePrice: Int get() = million(1)

    fun goldOf(player: Int): Int = clubsOf(player).count { it.group == Group.ARANY }

    /** Betelt-e a játékosnak a három aranyklub. */
    fun goldFull(player: Int, club: Field): Boolean = club.group == Group.ARANY && goldOf(player) >= MAX_GOLD

    /** Kell-e a klub a játékos nyitott feladataihoz. */
    fun needs(player: Int, club: Field): Boolean = why(player, club) != null

    /** Miért kell a klub a játékos küldetéséhez; null, ha nem visz közelebb. */
    fun why(player: Int, club: Field): String? =
        if (goldFull(player, club)) null
        else players[player].quest?.tasks.orEmpty().firstOrNull { it.helps(this, player, club) }?.reason(this, player, club)

    /** Betelt-e a klub köre: innen már van elég, a többi körről viszont még hiányzik. */
    fun ringFull(player: Int, club: Field): Boolean {
        val quest = players[player].quest ?: return false
        val rings = clubsOf(player).map { Board.ringOf(it.code) }.toSet()
        return Board.ringOf(club.code) in rings && rings.size < ringNames.size && !quest.tasks.first().done(this, player)
    }

    /** Fájna-e a küldetésnek, ha a játékos megválna a saját klubjától. */
    fun misses(player: Int, club: Field): Boolean {
        val without = copy(owners = owners - club.code)
        return players[player].quest?.tasks.orEmpty().any {
            it.progress(without, player) < minOf(it.progress(this, player), it.target(this))
        }
    }

    /** Hány ugyanilyen színű klubja van a játékosnak. */
    fun sameHue(player: Int, club: Field): Int = clubsOf(player).count { it.hue == club.hue }

    /** Hány lépésre van a játékostól az első ilyen mező az útvonalon. */
    fun stepsTo(player: Int, fits: (Int, Field) -> Boolean): Int {
        var at = players[player].let { Triple(it.ring, it.pos, it.closed) }
        for (i in 1..80) {
            at = Board.next(at.first, at.second, at.third)
            if (fits(at.first, Board.ring(at.first)[at.second])) return i
        }
        return 0
    }
    fun stepsToRing(player: Int, ring: Int): Int = stepsTo(player) { r, _ -> r == ring }

    /** Van-e kit igazolni a klubjaihoz a piacon kívül, amire futja is. */
    val canSign: Boolean
        get() = hireable().isNotEmpty() && current.money >= hireCost

    /** A jegy ára; a sztár másfélszeresére emeli. */
    fun ticketOf(club: Field, level: Int = level(club.code)): Int =
        ticket(club, level).let { if (hasStar(club.code)) it * 3 / 2 else it }
            .let { if (coaches[club.code] == Coach.UZLETEMBER) maxOf(it + 1, (it * 6 / 5 + 1) / 2 * 2) else it }
    fun strongest(player: Int): Field? = clubsOf(player).maxByOrNull { power(it) }

    fun level(code: String): Int = levels[code] ?: 0
    fun clubsOf(player: Int): List<Field> =
        owners.filterValues { it == player }.keys.mapNotNull { Board.clubs[it] }

    /** A klub értéke a fejlesztésekkel együtt. */
    /** A klub értéke a fejlesztésekkel; a sztár a fél árán számít, ennyiért adható el. */
    fun value(club: Field): Int = million(club.group!!.price) + builtPrice(club, level(club.code)) +
        refund(club.code)

    /** A kész saját sztárok értéke; ennyit ad értük a bank. */
    fun talentsWorth(player: Int): Int = million(TALENT_PRICE) * talentsOf(player).count { it.grown }

    fun worth(player: Int): Int {
        val p = players[player]
        return p.money + clubsOf(player).sumOf { value(it) } + trophiesWorth(player) + talentsWorth(player) + p.bonus - debt(player)
    }

    fun trophiesOf(player: Int): List<Field> = Board.trophies.filter { trophies[it.code] == player }
    fun trophiesWorth(player: Int): Int = million(TROPHY_WORTH) * trophiesOf(player).size
    fun arenasOf(player: Int): Int = clubsOf(player).count { level(it.code) >= ARENA }
    fun templesOf(player: Int): List<Field> = clubsOf(player).filter { level(it.code) >= TEMPLE }
    fun seatsOf(player: Int): Int = clubsOf(player).sumOf { seats(it.code, level(it.code)) }

    /** Szabad klub ára, fél millióban; Akciónapon a fele. */
    fun price(club: Field): Int = million(club.group!!.price) / (if (crazy == Crazy.AKCIO) 2 else 1)
    fun upgradeCost(club: Field): Int = if (freeUpgrade) 0 else upgradePrice(club, level(club.code) + 1)

    /** Hány kockával dob a soron lévő; az Aranykörben mindig eggyel. */
    val diceCount: Int get() = if (current.ring == Board.GOLD) 1 else settings.dice

    fun debt(player: Int): Int = million(LOAN_BACK) * maxOf(players[player].debts, if (players[player].loan) 1 else 0)
    fun clubsWorth(player: Int): Int = clubsOf(player).sumOf { million(it.group!!.price) }
    fun upgradesWorth(player: Int): Int = clubsOf(player).sumOf { value(it) } - clubsWorth(player)

    /** Egy mondat arról, mi döntött a győztes és a második között. */
    fun winReason(): String {
        val (first, second) = ranking()
        if (settings.quest) return questReason(first, second)
        val a = players[first].name
        val b = players[second].name
        if (worth(first) == worth(second)) {
            return if (clubsOf(first).size > clubsOf(second).size) "Egyforma értékű birodalmak, de $a több klubot szerzett."
            else "Teljes döntetlen!"
        }
        if (players[first].bonus > 0 && worth(first) - players[first].bonus < worth(second)) {
            return "A titkos küldetés döntött! A ${money(players[first].bonus)} jutalom nélkül nem $a nyert volna."
        }
        val parts = listOf(
            Triple("a fejlesztések döntöttek", upgradesWorth(first), upgradesWorth(second)),
            Triple("a klubok értéke döntött", clubsWorth(first), clubsWorth(second)),
            Triple("a trófeák döntöttek", trophiesWorth(first), trophiesWorth(second)),
            Triple("a megmaradt pénz döntött", players[first].money, players[second].money),
            Triple("a titkos küldetés döntött", players[first].bonus, players[second].bonus),
            Triple("a kölcsön döntött", -debt(first), -debt(second))
        )
        val (what, x, y) = parts.maxBy { it.second - it.third }
        return "Főleg $what: $a ${money(x)}, $b ${money(y)}."
    }

    private fun questReason(first: Int, second: Int): String {
        val a = players[first]
        if (winner == first) return "Elsőként teljesítette a küldetését: ${a.quest?.title}."
        val mine = tasksDone(first)
        return if (mine > tasksDone(second)) "Közösen befejeztétek, és ${a.name} jutott a legtovább: $mine kész feladat."
        else "Közösen befejeztétek. Feladatokban egál, de ${a.name} birodalma ér többet."
    }

    /** Hány feladattal van kész a küldetéséből. */
    fun tasksDone(player: Int): Int = players.getOrNull(player)?.quest?.doneCount(this, player) ?: 0

    /** A játékosok sorszáma a legjobbtól; egyenlőségnél a több klub dönt. */
    fun ranking(): List<Int> = players.indices.sortedWith(
        compareByDescending<Int> { settings.quest && it == winner }
            .thenByDescending { if (settings.quest && phase == Phase.OVER) tasksDone(it) else 0 }
            .thenByDescending { worth(it) }.thenByDescending { clubsOf(it).size }
    )

    /** A kért bábu, vagy ha más már elvitte, az első szabad. */
    fun freePawn(wish: Int): Int =
        (listOf(wish) + pawnNames.indices).first { p -> p in pawnNames.indices && players.none { it.pawn == p } }

    fun freeColor(wish: Int): Int =
        (listOf(wish) + (0 until COLOR_COUNT)).first { c -> c in 0 until COLOR_COUNT && players.none { it.color == c } }

    fun levelsOf(player: Int): Int = clubsOf(player).sumOf { level(it.code) }

    /** Klub vagy tehetség (#sorszám) gazdája. */
    fun talent(tag: String?): Talent? = talents.firstOrNull { it.tag == tag }
    fun holder(code: String): Int? = if (code[0] == '#') talent(code)?.owner else owners[code]

    /** Teljesíthető-e a csere mindkét oldalról. */
    fun canTrade(offer: Trade): Boolean {
        if (offer.to == turn || offer.to !in players.indices) return false
        if (offer.give == null && offer.want == null) return false
        if (offer.give != null && holder(offer.give) != turn) return false
        if (offer.want != null && holder(offer.want) != offer.to) return false
        fun gold(code: String?) = if (code != null && Board.clubs[code]?.group == Group.ARANY) 1 else 0
        val extra = gold(offer.want) - gold(offer.give)
        if (extra > 0 && goldOf(turn) + extra > MAX_GOLD || extra < 0 && goldOf(offer.to) - extra > MAX_GOLD) return false
        return current.money >= offer.cash && players[offer.to].money >= -offer.cash
    }

    /** Akiket rangadóra lehet hívni. */
    fun rivals(): List<Int> = players.indices.filter { it != challenger && derbyClubs(it).isNotEmpty() }

    /**
     * Akikkel a játékos rangadóra kiállhat. Körforgó: amíg nem játszott minden klubja, egyik sem jöhet újra.
     * A Nagydöntőre ez nem vonatkozik.
     */
    fun derbyClubs(player: Int): List<Field> =
        clubsOf(player).let { own -> own.filter { it.code !in players[player].used }.ifEmpty { own } }

    /** A már szerepelt, most pihenő klubok. */
    fun resting(player: Int): List<Field> = clubsOf(player) - derbyClubs(player).toSet()

    val canSwap: Boolean
        get() = settings.quest && phase == Phase.ROLL && round <= SWAP_UNTIL && !current.swapped &&
            current.money >= million(SWAP_PRICE)

    /** Az [away] csapatot kihívták, idegenben játszik: a védő és a Szigorú edző ilyenkor segít. */
    fun derbyPower(club: Field, player: Int, away: Boolean = false): Int = power(club) + (if (players[player].derbyBonus) 2 else 0) +
        (if (away && 1 in staffOf(club.code)) 1 else 0) + (if (away && coaches[club.code] == Coach.SZIGORU) 2 else 0)

    /** Van-e kit venni vagy eladni az átigazolásnál. */
    fun canTransfer(): Boolean = canSign || clubsOf(turn).any {
        val size = staffOf(it.code).size
        size > 0 || current.money >= hireCost
    }

    fun canUpgrade(club: Field): Boolean =
        owners[club.code] == turn && level(club.code) < MAX_LEVEL && current.money >= upgradeCost(club)

    fun upgradable(): List<Field> = if (maxed) emptyList() else clubsOf(turn).filter { canUpgrade(it) }

    /** A játék végi díjak; amelyikhez nem volt esemény, az kimarad. */
    fun awards(): List<Award> = listOfNotNull(
        goals.maxByOrNull { it.value }?.let { (key, count) ->
            Award("A legjobb góllövő sztár", key.substringBefore(':').toIntOrNull()?.takeIf { it in players.indices }, "${key.substringAfter(':')}, $count gól")
        },
        talents.filter { it.goals > 0 }.maxByOrNull { it.goals }?.let {
            Award("Az év felfedezettje", it.owner, "${it.name}, ${it.goals} gól")
        },
        dearest?.let { Award("A legdrágább jegy", it.player, "${Board.clubs.getValue(it.code).name}, ${money(it.price)}") },
        levels.filter { it.value > 0 && it.key in owners }.maxWithOrNull(
            compareBy<Map.Entry<String, Int>> { it.value }.thenBy { Board.clubs.getValue(it.key).group!!.price }.thenBy { capacity(it.key) }
        )?.let { (code, level) -> Award("A legszebb stadion", owners[code], "${Board.clubs.getValue(code).name}, ${levelNames[level]}") },
        players.indices.maxByOrNull { players[it].derbies }?.takeIf { players[it].derbies > 0 }?.let {
            Award("A legtöbb megnyert rangadó", it, "${players[it].derbies} győzelem")
        }
    )
}

object Rules {
    fun start(game: Game, random: Random): Game {
        require(game.players.size in 2..4)
        val players = game.players.shuffled(random)
        val first = game.copy(phase = Phase.ROLL, players = players, turn = 0, round = 1)
        return (if (game.settings.quest) Quest.deal(first, random) else Mission.deal(first, random)).stock(random)
            .say("A sorrend végig ez: ${players.joinToString { it.name }}.")
    }

    /** Küldetésválasztás a játék elején; a gépi játékosok az emberek után választanak. */
    fun choose(game: Game, player: Int, quest: Quest, random: Random): Game {
        check(game.phase == Phase.CHOOSE && game.players[player].quest == null)
        check(quest in game.players[player].offers && game.players.none { it.quest == quest })
        var g = game.change(player) { it.copy(quest = quest, offers = emptyList()) }
        if (g.players.any { it.bot == null && it.quest == null }) return g
        g.players.forEachIndexed { i, p ->
            if (p.quest == null) {
                val pick = p.offers.filter { q -> g.players.none { it.quest == q } }.random(random)
                g = g.change(i) { it.copy(quest = pick, offers = emptyList()) }
            }
        }
        return g.copy(phase = Phase.ROLL).say("Mindenki választott. ${g.current.name} kezd!")
    }

    fun roll(game: Game, random: Random): Game {
        check(game.phase == Phase.ROLL)
        val dice = List(game.diceCount) { random.nextInt(1, 7) }
        return advance(game.copy(dice = dice, rollSeq = game.rollSeq + 1, card = null, derby = null), random)
    }

    private fun advance(start: Game, random: Random): Game {
        val lucky = if (start.dice.size == 1) start.dice[0] == 6 else start.dice.distinct().size == 1
        return land(walk(start.copy(spin = lucky || start.crazy == Crazy.KEREK), start.dice.sum()), random)
    }

    /** Lépés a folyamatos útvonalon; a Nagydöntőnél mindenki megáll. */
    private fun walk(game: Game, steps: Int): Game {
        val p = game.current
        var at = Triple(p.ring, p.pos, p.closed)
        val path = mutableListOf<Int>()
        for (i in 1..steps) {
            at = Board.next(at.first, at.second, at.third)
            path += Board.cell(at.first, at.second)
            if (at.first == Board.GOLD && at.second == Board.FINAL_POS) break
        }
        var g = game.copy(move = Move((game.move?.seq ?: 0) + 1, game.turn, path))
            .me { it.copy(ring = at.first, pos = at.second, closed = at.third) }
        g = g.say("${p.name} dobott: ${rolledText(game.dice)}, ide ért: ${g.field.name}.")
        val start = path.count { it == Board.cell(Board.OUTER, 0) }
        if (start > 0) g = g.me { it.copy(money = it.money + million(LAP_REWARD)) }
            .say("${p.name} áthaladt a STARTon: +$LAP_REWARD M.").race(Race.START, g.turn)
        if (Board.cell(Board.INNER, Board.CUP_POS) in path) g = g.me { it.copy(money = it.money + million(LAP_REWARD)) }
            .say("${p.name} áthaladt a KUPÁN: +$LAP_REWARD M.")
        return g
    }

    private fun rolledText(dice: List<Int>): String =
        if (dice.size == 1) "${dice[0]}" else "${dice.joinToString(" + ")} = ${dice.sum()}"

    private fun land(game: Game, random: Random): Game {
        val field = game.field
        val p = game.current
        if (field.group != null) {
            val owner = game.owners[field.code]
            return when {
                owner == null && game.goldFull(game.turn, field) -> finish(
                    game.me { it.copy(money = it.money + million(GOLD_GIFT)) }
                        .say("${p.name} már $MAX_GOLD aranyklub gazdája, ezért $GOLD_GIFT M-t kapott.")
                )
                owner == null && p.money >= game.price(field) -> game.copy(phase = Phase.BUY)
                owner == null -> finish(game.say("${p.name} most nem tudja megvenni: ${field.name}."))
                // Hazai pályán egy játékost lehet igazolni a klubhoz
                owner == game.turn -> game.copy(hireClub = field.code, hireOne = true).let {
                    if (it.canSign) it.copy(phase = Phase.TRANSFER) else finish(game)
                }
                else -> {
                    val full = game.players[owner].fullHouse
                    val price = game.ticketOf(field) *
                        (if (full) 2 else 1) * (if (game.crazy == Crazy.TELT_HAZ) 2 else 1)
                    val g = if (full) {
                        game.change(owner) { it.copy(fullHouse = false) }.say("Telt ház: dupla jegyár!")
                    } else game
                    pay(g, price, owner, "${p.name} jegyet vett: ${field.name}")
                }
            }
        }
        return when (field.code) {
            "SZP" -> {
                val die = random.nextInt(1, 7)
                finish(game.me { it.copy(money = it.money + million(die * 5), stats = it.stats.copy(sponsor = it.stats.sponsor + million(die * 5))) }
                    .say("Szponzor: a dobás $die, ${p.name} ${die * 5} M-t kapott."))
            }
            "KUPA" -> {
                val die = random.nextInt(1, 7)
                finish(game.me { it.copy(money = it.money + million(die * 10)) }
                    .say("Kupaeste: a dobás $die, ${p.name} ${die * 10} M-t kapott."))
            }
            "HÍR" -> draw(game, random)
            "KERÉK" -> spinWheel(game)
            "KINCS" -> {
                val die = random.nextInt(1, 7)
                finish(game.me { it.copy(money = it.money + million(die * 20)) }
                    .say("Kincstár: a dobás $die, ${p.name} ${die * 20} M-t kapott."))
            }
            "VIP" -> {
                val gift = 10 * game.clubsOf(game.turn).size
                finish(game.me { it.copy(money = it.money + million(gift)) }
                    .say("VIP-páholy: ${p.name} $gift M-t kapott."))
            }
            "ADÓ" -> pay(game, p.money / 10, null, "Luxusadó: ${p.name} befizette a pénze tizedét")
            "T1", "T2" -> when (game.trophies[field.code]) {
                null -> if (p.money >= million(TROPHY_PRICE)) game.copy(phase = Phase.TROPHY)
                else finish(game.say("${p.name} most nem tudja megvenni: ${field.name}."))
                else -> finish(game)
            }
            "DÖNTŐ" -> if (game.clubsOf(game.turn).isNotEmpty() && game.rivals().isNotEmpty()) {
                game.copy(phase = Phase.GRAND)
            } else finish(game.say("A Nagydöntő elmarad, nincs hozzá két klub."))
            "ARANY" -> {
                val die = random.nextInt(1, 7)
                finish(game.me { it.copy(money = it.money + million(die * 30)) }
                    .say("Aranyeső: a dobás $die, ${p.name} ${die * 30} M-t kapott."))
            }
            "ÉPÍT" -> if (game.clubsOf(game.turn).any { game.level(it.code) < MAX_LEVEL }) {
                finish(game.copy(freeUpgrade = true).say("Építőnap: ${p.name} ingyen fejleszthet egy szintet."))
            } else finish(game.say("Építőnap, de ${p.name} most nem tud mit fejleszteni."))
            "IGAZ" -> game.copy(sale = true).say("Átigazolás: ${p.name} most mindent féláron vehet a piacon.")
                .let { if (it.canTransfer()) it.copy(phase = Phase.TRANSFER) else finish(it) }
            "RNG" -> if (game.clubsOf(game.turn).isNotEmpty() && game.rivals().isNotEmpty()) {
                game.copy(phase = Phase.DERBY, derbyDone = true)
            } else finish(game.say("A rangadó elmarad, nincs hozzá két klub."))
            else -> finish(game)
        }
    }

    private fun draw(game: Game, random: Random): Game {
        val card = Card.entries.random(random)
        val name = game.current.name
        val g = game.copy(card = card).stat(game.turn) { it.copy(news = it.news + 1) }.say("Sporthír ($name): ${card.title}. ${card.text}.")
        return when (card) {
            Card.TELT_HAZ -> finish(g.me { it.copy(fullHouse = true) })
            Card.BEAZAS -> if (g.clubsOf(g.turn).any { g.level(it.code) >= ROOF }) finish(g.say("$name klubját megvédte a tető.")) else pay(g, million(10), null, "$name kifizette a javítást")
            Card.SZTAR -> {
                val gifts = g.players.mapIndexed { i, p -> if (i == g.turn) 0 else minOf(p.money, million(5)) }
                finish(g.copy(players = g.players.mapIndexed { i, p ->
                    p.copy(money = if (i == g.turn) p.money + gifts.sum() else p.money - gifts[i])
                }))
            }
            Card.BUSZ -> finish(g.me { it.copy(missesTurn = true) })
            Card.GOL -> finish(g.me { it.copy(derbyBonus = true) })
            Card.SERULES -> {
                val club = g.clubsOf(g.turn).filter { it.code in g.stars && g.level(it.code) < FIRST_SEATS }.randomOrNull(random)
                    ?: return finish(g.say("$name megúszta, nincs sérülékeny sztárja."))
                finish(
                    g.copy(injured = g.injured + (club.code to g.round + INJURY_ROUNDS))
                        .say("Megsérült: ${g.starName(club.code)} (${club.name}).")
                )
            }
        }
    }

    fun hire(game: Game, code: String, role: Int): Game {
        check(game.phase == Phase.TRANSFER && game.hireable().any { it.code == code })
        check(game.current.money >= game.hireCost && role in staffNames.indices && role !in game.staffOf(code))
        return game.me { it.copy(money = it.money - game.hireCost) }
            .copy(staff = game.staff + (code to game.staffOf(code) + role))
            .stat(game.turn) { it.copy(hired = it.hired + 1) }
            .say("${game.current.name} igazolt: ${staffNames[role]} → ${Board.clubs.getValue(code).name}.").race(Race.HIRE, game.turn)
            .let { if (game.hireOne) finish(it) else it }
    }

    /** Igazolás a piacról: sztár, játékos, edző vagy tehetség; körönként egy. A tehetségnek nevet is kell adni. */
    fun sign(game: Game, index: Int, code: String, name: String = "", girl: Boolean = false): Game {
        val lot = game.market[index]
        val club = Board.clubs.getValue(code)
        check(game.phase == Phase.UPGRADE && !game.signed && game.canSignLot(lot, club))
        val who = game.current.name
        val price = game.lotPrice(lot)
        var g = game.me { it.copy(money = it.money - price + (if (lot.ware == Ware.STAR) game.refund(code) else 0)) }
            .copy(signed = true, market = game.market.mapIndexed { i, l -> if (i == index) l.copy(sold = game.turn) else l })
        val label: String
        when (lot.ware) {
            Ware.STAR -> {
                g = g.place(lot.star!!, code)
                label = lot.star.name
                g = g.say("Sztárigazolás! $who: $label → ${club.name}.")
            }
            Ware.PLAYER -> {
                label = staffNames[lot.kind]
                g = g.copy(staff = g.staff + (code to g.staffOf(code) + lot.kind)).say("$who igazolt: $label → ${club.name}.")
            }
            Ware.COACH -> {
                val coach = Coach.entries[lot.kind]
                label = coach.label
                g = g.copy(coaches = g.coaches + (code to coach)).say("Új edző: $label → ${club.name}, $who klubja.")
            }
            Ware.TALENT -> {
                label = name.filter { it.isLetter() || it == ' ' || it == '-' }.trim().take(12).ifEmpty { (if (girl) girlNames else boyNames).random(game.luck()) }
                g = g.copy(talents = g.talents + Talent((g.talents.maxOfOrNull { it.id } ?: 0) + 1, label, girl, game.turn, code))
                    .me { it.copy(trained = it.trained + 1) }.say("Az akadémián: $label, ${club.name}, $who tehetsége.")
            }
        }
        if (lot.ware == Ware.STAR || lot.ware == Ware.PLAYER) g = g.stat(game.turn) { it.copy(hired = it.hired + 1) }.race(Race.HIRE, game.turn)
        if (lot.ware != Ware.PLAYER) g = g.copy(
            signing = Signing((g.signing?.seq ?: 0) + 1, game.turn, code, lot.ware, label, lot.kind, girl, game.power(club), g.power(club))
        )
        return stay(g.notice())
    }

    /** A kör végi lépések közt marad, ha még van mit fejleszteni vagy igazolni. */
    private fun stay(game: Game): Game =
        champion(game) ?: if (game.upgradable().isNotEmpty() || game.canDeal) game.copy(phase = Phase.UPGRADE) else next(game)

    /** A sztár a klubhoz kerül; aki eddig ott volt, azt a bank már kifizette. */
    private fun Game.place(star: StarRef, code: String): Game = copy(
        stars = stars + (code to star.kind), starFrom = starFrom + (code to star.from), tired = tired - code, injured = injured - code
    )

    private fun canMove(game: Game): Boolean = game.phase == Phase.ROLL || game.phase == Phase.UPGRADE

    /** Sztár átvitele egy másik saját arénás klubhoz, ingyen, körönként egyszer; ha ott is van sztár, helyet cserélnek. */
    fun moveStar(game: Game, from: String, to: String): Game {
        check(canMove(game) && !game.moved && from != to && from in game.stars)
        check(game.owners[from] == game.turn && game.owners[to] == game.turn && game.level(to) >= ARENA)
        val swap = mapOf(from to to, to to from)
        fun key(code: String) = swap[code] ?: code
        val origin = game.stars.keys.associateWith { game.starFrom[it] ?: it }
        return game.copy(
            moved = true, stars = game.stars.mapKeys { key(it.key) }, starFrom = origin.mapKeys { key(it.key) },
            tired = game.tired.map(::key).toSet(), injured = game.injured.mapKeys { key(it.key) }
        ).say("${game.starName(from)} mostantól itt játszik: ${Board.clubs.getValue(to).name}.").notice().let { champion(it) ?: it }
    }

    /** Tehetség átvitele egy másik saját klubhoz, ingyen; ha ott is van ugyanilyen, helyet cserélnek. */
    fun moveTalent(game: Game, id: Int, to: String): Game {
        val talent = game.talents.first { it.id == id }
        check(canMove(game) && talent.owner == game.turn && game.owners[to] == game.turn && talent.club != to)
        val other = if (talent.grown) game.grown(to) else game.junior(to)
        return game.copy(talents = game.talents.map { if (it.id == id) it.copy(club = to) else if (it.id == other?.id) it.copy(club = talent.club) else it })
            .settleTalents(game.turn).say("${talent.name} mostantól itt játszik: ${Board.clubs.getValue(to).name}.").notice().let { champion(it) ?: it }
    }

    fun sellTalent(game: Game, id: Int): Game {
        val talent = game.talents.first { it.id == id }
        check(canMove(game) && talent.owner == game.turn && talent.grown)
        return game.copy(talents = game.talents - talent).me { it.copy(money = it.money + million(TALENT_PRICE)) }
            .say("${game.current.name} eladta a saját sztárját: ${talent.name}, +$TALENT_PRICE M.").notice().let { champion(it) ?: it }
    }

    /** Akinek nincs csapata, az a gazdája legerősebb olyan klubjához kerül, ahol van hely. */
    private fun Game.settleTalents(player: Int): Game =
        talents.filter { it.owner == player && (it.club == null || owners[it.club] != player) }.fold(this) { g, t ->
            val club = g.clubsOf(player).filter { (if (t.grown) g.grown(it.code) else g.junior(it.code)) == null }.maxByOrNull { g.basePower(it) }
            g.copy(talents = g.talents.map { if (it.id == t.id) it.copy(club = club?.code) else it })
        }

    /** A kör végén minden tehetség öregszik egyet, és ha eljött az ideje, szintet lép. */
    private fun Game.grow(): Game {
        var g = this
        for (t in talents.filter { !it.grown && it.club != null }) {
            val club = Board.clubs.getValue(t.club!!)
            val up = t.age + 1 >= growTime(t.club)
            val next = if (up) t.copy(age = 0, level = t.level + 1) else t.copy(age = t.age + 1)
            val before = g.power(club)
            // Kész sztárból klubonként egy lehet, a második máshol kap helyet
            val moved = if (next.grown && g.grown(t.club) != null) next.copy(club = null) else next
            g = g.copy(talents = g.talents.map { if (it.id == t.id) moved else it })
            if (moved.club == null) g = g.settleTalents(t.owner)
            if (up) g = g.say("${t.name} szintet lépett: ${talentLevels[next.level]} (${players[t.owner].name}).")
            if (up && next.grown) g = g.copy(signing = Signing((g.signing?.seq ?: 0) + 1, t.owner, t.club, Ware.TALENT, t.name, GROWN, t.girl, before, g.power(club)))
        }
        return g
    }

    /** Kik szabadok még: akit senki nem igazolt le, és a piacon sincs kint. */
    private fun Game.freeStars(): List<StarRef> {
        val taken = stars.keys.mapNotNull { starOf(it) } + market.filter { it.sold == null }.mapNotNull { it.star } +
            auction?.takeIf { it.open }?.stars.orEmpty()
        return Board.clubs.keys.flatMap { c -> listOf(StarRef(c, SCORER), StarRef(c, LEADER)) } - taken.toSet()
    }

    /** Új lapok a piacra: körönként az egyik sztár, a játékos és az edző is cserélődik. */
    private fun Game.stock(random: Random): Game {
        val old = market.filter { it.ware == Ware.STAR }
        val fresh = old.isEmpty()
        var g = copy(market = emptyList())
        val cards = (0..1).map { slot ->
            // Az első hely az olcsóbb, a második a drágább sztároké; mindegyik két körig marad
            old.getOrNull(slot)?.takeIf { it.sold == null && round % 2 != slot && it.star !in stars.keys.mapNotNull { c -> starOf(c) } }?.copy(half = false)
                ?: Lot(Ware.STAR, (g.freeStars() - old.mapNotNull { it.star }.toSet()).filter { (it.price >= million(BIG_NAME)) == (slot == 1) }.random(random))
        }
        g = copy(market = cards + Lot(Ware.PLAYER, kind = random.nextInt(staffNames.size)) + Lot(Ware.COACH, kind = random.nextInt(Coach.entries.size)) + Lot(Ware.TALENT))
        if (!fresh && round % 3 == 0) {
            val lucky = random.nextInt(g.market.size)
            g = g.copy(market = g.market.mapIndexed { i, l -> l.copy(half = i == lucky) })
        }
        return g
    }

    /** Határidőnap a kör elején, ha van, aki licitálni tud. */
    private fun openAuction(game: Game): Game {
        val luck = game.luck()
        val stars = game.freeStars().filter { it.price >= million(BIG_NAME) }.shuffled(luck).take(3)
        val g = game.copy(auction = Auction((game.auction?.seq ?: 0) + 1, stars))
        if (stars.size < 3 || g.players.indices.none { g.canBid(it) }) return game
        val nobody = List(stars.size) { 0 }
        return knock(
            g.copy(phase = Phase.AUCTION, auction = g.auction!!.copy(bids = g.players.indices.filter { !g.canBid(it) }.associateWith { nobody }))
                .say("Határidőnap! Titkos licit: ${stars.joinToString { it.name }}.")
        )
    }

    /** Egy játékos titkos ajánlatai fél millióban, sztáronként egy; a nulla azt jelenti, hogy nem kéri. */
    fun bid(game: Game, player: Int, bids: List<Int>): Game {
        val a = checkNotNull(game.auction)
        check(game.phase == Phase.AUCTION && player in game.bidders() && bids.size == a.stars.size)
        check(bids.sum() <= game.players[player].money && bids.indices.all { bids[it] == 0 || bids[it] >= a.stars[it].least })
        return knock(game.copy(auction = a.copy(bids = a.bids + (player to bids))))
    }

    /** Ha már mindenki licitált, a legtöbbet ajánló viszi; egyenlőnél az, akinek kevesebb pénze van. */
    private fun knock(game: Game): Game {
        val a = checkNotNull(game.auction)
        if (game.bidders().isNotEmpty()) return game
        var g = game
        val winners = mutableListOf<Int?>()
        val clubs = mutableListOf<String?>()
        a.stars.forEachIndexed { i, star ->
            // Annyi sztárt vihet valaki, ahány arénája van
            val best = game.players.indices.filter { (a.bids[it]?.get(i) ?: 0) > 0 && winners.count { w -> w == it } < game.arenasOf(it) }
                .minWithOrNull(compareByDescending<Int> { a.bids.getValue(it)[i] }.thenBy { game.players[it].money }.thenBy { it })
            // Üres arénába kerül, ha van; különben a legolcsóbb sztárja helyére, akiért a bank a fél árát adja
            val club = best?.let { p ->
                g.clubsOf(p).filter { g.level(it.code) >= ARENA && it.code !in clubs }
                    .minWithOrNull(compareBy<Field> { g.refund(it.code) }.thenByDescending { if (it.code == star.from) 99 else g.basePower(it) })?.code
            }
            winners += best
            clubs += club
            if (best != null && club != null) {
                val price = a.bids.getValue(best)[i]
                g = g.change(best) { it.copy(money = it.money - price + g.refund(club)) }.place(star, club)
                    .stat(best) { it.copy(hired = it.hired + 1) }
                    .say("Licit: ${g.players[best].name} vitte el ${money(price)}-ért: ${star.name} → ${Board.clubs.getValue(club).name}.")
                    .race(Race.HIRE, best)
            }
        }
        if (winners.all { it == null }) g = g.say("A licitben most senki nem ajánlott.")
        return g.copy(phase = Phase.ROLL, auction = a.copy(winners = winners, clubs = clubs)).notice().let { champion(it) ?: it }
    }

    fun release(game: Game, code: String, role: Int): Game {
        check(game.phase == Phase.TRANSFER && !game.hireOne && game.owners[code] == game.turn && role in game.staffOf(code))
        return game.me { it.copy(money = it.money + game.releasePrice) }
            .copy(staff = game.staff + (code to game.staffOf(code) - role))
            .stat(game.turn) { it.copy(hired = it.hired - 1) }
            .say("${game.current.name} eladta: ${staffNames[role]} (${Board.clubs.getValue(code).name}).")
    }

    /** Az igazolás vége, illetve a rangadó kihagyása, ha lejárt az idő. */
    fun done(game: Game): Game {
        check(game.phase == Phase.TRANSFER || game.phase == Phase.DERBY || game.phase == Phase.GRAND)
        return finish(game)
    }

    fun challenge(game: Game, code: String, rival: Int): Game {
        val by = game.challenger
        check(game.phase == Phase.DERBY && game.derbyClubs(by).any { it.code == code } && rival in game.rivals())
        return game.copy(phase = Phase.DERBY_REPLY, derby = Derby(code, rival, by = by, round = game.clash != null))
            .say("Rangadó! ${game.players[by].name} (${Board.clubs.getValue(code).name}) kihívta: ${game.players[rival].name}.")
    }

    /** Nagydöntő: az ellenfél legerősebb klubja áll ki; a küldetéses módban a kihívó választhat a sajátjai közül. */
    fun grand(game: Game, rival: Int, random: Random, code: String = game.strongest(game.turn)!!.code): Game {
        check(game.phase == Phase.GRAND && rival in game.rivals() && game.owners[code] == game.turn)
        val derby = Derby(code, rival, game.strongest(rival)!!.code, FINAL_REWARD, by = game.turn)
        return kickOff(
            game.copy(derby = derby).say("Nagydöntő! ${game.current.name} kihívta: ${game.players[rival].name}."), random
        )
    }

    private fun Game.difference(derby: Derby): Int =
        derbyPower(Board.clubs.getValue(derby.club), derby.by) -
            derbyPower(Board.clubs.getValue(checkNotNull(derby.rivalClub)), derby.rival, true)

    private fun kickOff(game: Game, random: Random): Game {
        val pair = checkNotNull(game.derby)
        val eternal = Board.isEternal(pair.club, checkNotNull(pair.rivalClub))
        val home = game.ace(pair.club)
        val away = game.ace(pair.rivalClub)
        val derby = pair.copy(
            star = home?.kind, rivalStar = away?.kind, starName = home?.name, rivalStarName = away?.name,
            starOwn = home?.own == true, rivalStarOwn = away?.own == true, eternal = eternal,
            prize = if (eternal && pair.prize == DERBY_REWARD) ETERNAL_REWARD else pair.prize
        )
        val match = mage(Match.play(game.matchSeq + 1, game.difference(derby), random, derby.star, derby.rivalStar), game, derby, random)
        val g = game.copy(derby = derby.copy(match = match), matchSeq = match.seq, duel = null, kick = null)
        if (match.reel < 0) return settle(g)
        val spot = match.spot
        return if (spot != null) g.copy(phase = Phase.PENALTY, duel = Duel(true, spot, 1))
            .say("Tizenegyes a végén! ${(if (spot) g.players[derby.by] else g.players[derby.rival]).name} rúgja.")
        else g.shootout()
    }

    /** A Mágus egygólos vereségből néha döntetlent varázsol. */
    private fun mage(match: Match, game: Game, derby: Derby, random: Random): Match {
        val gap = match.score(true) - match.score(false)
        if (match.reel >= 0 || abs(gap) != 1) return match
        val loser = gap < 0
        if (game.coaches[if (loser) derby.club else derby.rivalClub] != Coach.MAGUS || random.nextInt(4) != 0) return match
        val scenes = match.scenes + Scene(90, Beat.GOAL, loser)
        return match.copy(scenes = scenes, reel = scenes.size)
    }

    private fun Game.shootout(): Game {
        val d = checkNotNull(derby)
        val best = if (d.eternal || d.prize == FINAL_REWARD) 5 else 3
        return copy(phase = Phase.PENALTY, duel = Duel(false, true, best)).say("Döntetlen! Tizenegyespárbaj jön, oldalanként $best rúgással.")
    }

    /** A lövő vagy a kapus döntése; ha mindkettő megvan, jön a rúgás. */
    fun aim(game: Game, player: Int, aim: Aim, random: Random): Game {
        check(game.phase == Phase.PENALTY && player in game.aimers())
        val duel = checkNotNull(game.duel)
        val now = if (duel.shot == null && player == game.shooter) duel.copy(shot = aim) else duel.copy(dive = aim)
        val shot = now.shot
        val dive = now.dive
        if (shot == null || dive == null) return game.copy(duel = now)
        val home = duel.home
        val kick = Kicker.kick(
            (game.kick?.seq ?: 0) + 1, home, duel.spot, shot, dive, game.edge(home, true), game.edge(!home, false), random
        )
        val after = now.copy(kicks = duel.kicks + kick, shot = null, dive = null)
        val g = game.copy(kick = kick, duel = after)
        val derby = checkNotNull(game.derby)
        val match = checkNotNull(derby.match)
        if (duel.spot) {
            val star = (if (home) derby.star else derby.rivalStar) != null
            val played = match.copy(scenes = match.scenes + Scene(90, kick.beat, home, star && kick.goal))
            val done = g.copy(derby = derby.copy(match = played), duel = after.copy(over = true))
            return if (played.score(true) == played.score(false)) done.shootout() else settle(done)
        }
        if (!after.decided) return g.copy(duel = after.copy(home = !home))
        val pens = listOf(after.goals(true), after.goals(false))
        return settle(g.copy(derby = derby.copy(match = match.copy(pens = pens)), duel = after.copy(over = true)))
    }

    fun buyTrophy(game: Game): Game {
        check(game.phase == Phase.TROPHY && game.field.code !in game.trophies)
        check(game.current.money >= million(TROPHY_PRICE))
        return finish(
            game.copy(trophies = game.trophies + (game.field.code to game.turn))
                .me { it.copy(money = it.money - million(TROPHY_PRICE)) }
                .say("Trófea! ${game.current.name} megszerezte: ${game.field.name}.")
        )
    }

    /** Pörgetés; a nyeremény azonnal jár, a képernyő közben mutatja a kereket. */
    private fun spinWheel(game: Game): Game {
        val luck = game.luck()
        val prize = Prize.entries[luck.nextInt(Prize.entries.size)]
        val name = game.current.name
        val g = game.copy(wheel = Wheel((game.wheel?.seq ?: 0) + 1, game.turn, prize))
            .say("Szerencsekerék: $name ${prize.text}.")
        return when (prize) {
            Prize.M50 -> finish(g.me { it.copy(money = it.money + million(50)) })
            Prize.M100 -> finish(g.me { it.copy(money = it.money + million(100)) })
            Prize.TAX -> pay(g, million(20), null, "$name befizette")
            Prize.BUILD -> finish(g.copy(freeUpgrade = true))
            Prize.AGAIN -> finish(g.copy(again = true))
            Prize.DOUBLE -> finish(g.me { it.copy(fullHouse = true) })
            Prize.HIRE -> g.copy(freeHire = true, hireOne = true, hireClub = null).let {
                if (it.hireable().isNotEmpty()) it.copy(phase = Phase.TRANSFER)
                else finish(it.say("$name klubjainál most nincs szabad hely."))
            }
            Prize.SWAP -> {
                val other = g.players.indices.filter { it != g.turn }.random(luck)
                val a = g.current
                val b = g.players[other]
                finish(
                    g.me { it.copy(ring = b.ring, pos = b.pos, closed = b.closed) }
                        .change(other) { it.copy(ring = a.ring, pos = a.pos, closed = a.closed) }
                        .say("$name és ${b.name} helyet cserélt.")
                )
            }
        }
    }

    /** Az állásból számolt véletlen azokhoz a sorsolásokhoz, amiket nem a játékos dobása indít. */
    private fun Game.luck(): Random = Random(
        rollSeq * 7919L + (move?.seq ?: 0) * 104_729L + (wheel?.seq ?: 0) * 31L + players.sumOf { it.money } * 17L + round
    )

    fun reply(game: Game, code: String, random: Random): Game {
        val derby = checkNotNull(game.derby)
        check(game.phase == Phase.DERBY_REPLY && game.derbyClubs(derby.rival).any { it.code == code })
        return kickOff(game.copy(derby = derby.copy(rivalClub = code)), random)
    }

    /** Kifizeti a rangadót. */
    private fun settle(game: Game): Game {
        val derby = checkNotNull(game.derby)
        val match = checkNotNull(derby.match)
        val home = Board.clubs.getValue(derby.club)
        val away = Board.clubs.getValue(checkNotNull(derby.rivalClub))
        val winner = if (match.homeWon) derby.by else derby.rival
        val loser = if (match.homeWon) derby.rival else derby.by
        val club = if (match.homeWon) home.code else away.code
        val result = "${home.name} ${match.score(true)} : ${match.score(false)} ${away.name}" +
            (if (match.shootout) ", tizenegyesekkel ${match.pens[0]} : ${match.pens[1]}" else "")
        val prize = derby.prize + (if (match.shootout) GOLDEN_BONUS else 0)
        val streak = game.players[winner].streak + 1
        // A Gólvágó egy meccs után pihen egyet, aki most pihent, az legközelebb játszhat
        val played = listOf(home.code to derby.star, away.code to derby.rivalStar)
        val tired = game.tired - setOf(home.code, away.code) + played.filter { (code, star) ->
            star == SCORER && game.coaches[code] != Coach.MOTIVATOR && !(if (code == home.code) derby.starOwn else derby.rivalStarOwn)
        }.map { it.first }
        val withStar = played.first { it.first == club }.second != null
        // Meglepetés, ha a gyengébb nyert
        val upset = game.difference(derby).let { if (match.homeWon) it < 0 else it > 0 }
        val scored = match.scenes.filter { it.star }.groupingBy { "${if (it.home) derby.by else derby.rival}:${derby.nameOf(it.home).orEmpty()}" }.eachCount()
        val grown = listOfNotNull(game.grown(home.code)?.takeIf { derby.starOwn }?.let { it.id to true }, game.grown(away.code)?.takeIf { derby.rivalStarOwn }?.let { it.id to false }).toMap()
        var g = game.copy(tired = tired, goals = scored.entries.fold(game.goals) { all, (who, n) -> all + (who to (all[who] ?: 0) + n) },
            talents = game.talents.map { t -> grown[t.id]?.let { side -> t.copy(goals = t.goals + match.scenes.count { it.star && it.home == side }) } ?: t })
            .change(winner) { it.copy(money = it.money + million(prize), streak = streak % STREAK, derbies = it.derbies + 1) }
            .change(loser) { it.copy(streak = 0) }
            .stat(derby.by) { it.scored(home.code, match, true, derby) }
            .stat(derby.rival) { it.scored(away.code, match, false, derby) }
            .stat(winner) {
                it.copy(
                    derbyWins = it.derbyWins + 1, wins = it.wins.plusOne(club),
                    finals = if (derby.prize == FINAL_REWARD) it.finals.plusOne(club) else it.finals,
                    starWins = it.starWins + (if (withStar) 1 else 0),
                    upsets = it.upsets + (if (upset) 1 else 0),
                    eternal = if (derby.eternal) it.eternal.plusOne(club) else it.eternal,
                    away = it.away + (if (match.homeWon) 0 else 1),
                    bestStreak = maxOf(it.bestStreak, streak),
                    beaten = it.beaten + loser
                )
            }
            .recruit(winner, club)
            .change(derby.by) { it.copy(derbyBonus = false) }
            .change(derby.rival) { it.copy(derbyBonus = false) }
            .say("$result. ${game.players[winner].name} nyert, +$prize M.")
        if (streak == STREAK) {
            g = g.change(winner) { it.copy(money = it.money + million(STREAK_BONUS)) }
                .say("Három győzelem sorban: ${game.players[winner].name} +$STREAK_BONUS M.")
        }
        if (derby.prize != FINAL_REWARD) g = g.rotate(derby.by, home.code).rotate(derby.rival, away.code)
        if (!match.homeWon) g = g.race(Race.AWAY, winner)
        if (maxOf(match.score(true), match.score(false)) >= 3) g = g.race(Race.GOALS, winner)
        return finish(g)
    }

    /** A küldetéses módban a győztes klubhoz ingyen csatlakozik egy játékos, amíg nincs teljes kerete. */
    private fun Game.recruit(player: Int, code: String): Game {
        val role = staffNames.indices.firstOrNull { it !in staffOf(code) }
        if (!settings.quest || role == null || owners[code] != player) return this
        return copy(staff = staff + (code to staffOf(code) + role)).stat(player) { it.copy(hired = it.hired + 1) }
    }

    /** Egy meccs góljai és a Nagydöntőn szereplő klub a játékos számlálóiban. */
    private fun Stats.scored(code: String, match: Match, home: Boolean, derby: Derby): Stats {
        val count = match.score(home)
        return copy(
            goals = if (count > 0) goals + (code to (goals[code] ?: 0) + count) else goals,
            starGoals = starGoals + match.scenes.count { it.star && it.home == home },
            finalClubs = if (derby.prize == FINAL_REWARD) finalClubs + code else finalClubs
        )
    }

    /** Körforgó: a klub lejátszotta a meccsét; ha már mind sorra került, új kör indul. */
    private fun Game.rotate(player: Int, code: String): Game {
        val own = clubsOf(player).map { it.code }.toSet()
        val before = players[player].used.intersect(own).let { if (it.containsAll(own)) emptySet() else it }
        val now = before + code
        if (!now.containsAll(own)) return change(player) { it.copy(used = now) }
        val g = change(player) { it.copy(used = emptySet()) }
        return if (own.size > 1) g.say("Körforgó: ${players[player].name} minden klubja játszott, újra bármelyik jöhet.") else g
    }

    /** Városi verseny: aki először teljesíti, megkapja a díjat. */
    private fun Game.race(kind: Race, player: Int): Game =
        if (race != kind) this
        else copy(race = null).change(player) { it.copy(money = it.money + million(RACE_REWARD)) }
            .say("Városi verseny: ${players[player].name} megnyerte, +$RACE_REWARD M!")

    /** Új Városi verseny, olyan feladattal, amit most valaki meg is tud csinálni. */
    private fun newRace(game: Game): Game {
        val owned = game.owners.keys.map { Board.clubs.getValue(it) }
        val able = Race.entries.filter { race ->
            when (race) {
                Race.GOLD -> owned.any { it.group == Group.ARANY && game.level(it.code) < MAX_LEVEL }
                Race.AWAY, Race.GOALS -> game.owners.values.distinct().size > 1
                Race.BUY -> game.owners.size < Board.clubs.size
                Race.ARENA -> owned.any { game.level(it.code) < ARENA }
                Race.TICKET -> owned.any { game.ticketOf(it) >= million(RACE_TICKET) }
                Race.HIRE, Race.START -> true
            }
        }
        val race = able.random(game.luck())
        return game.copy(race = race).say("Városi verseny indul! Aki először ${race.text}, $RACE_REWARD M-t kap.")
    }

    private fun Map<String, Int>.plusOne(code: String): Map<String, Int> = this + (code to (this[code] ?: 0) + 1)

    /** Új titkos küldetés a játék elején, egyszer, pénzért. */
    fun swapQuest(game: Game, random: Random): Game {
        check(game.canSwap)
        val taken = game.players.map { it.quest }
        val fresh = Quest.entries.filter { it !in taken }.random(random)
        // Ami az új küldetésből már kész, azért nem jár újra részjutalom
        val ready = fresh.tasks.indices.filter { fresh.tasks[it].done(game, game.turn) }.toSet()
        return game.me { it.copy(quest = fresh, swapped = true, near = false, paid = ready, money = it.money - million(SWAP_PRICE)) }
            .say("${game.current.name} küldetést cserélt.")
            .notice()
    }

    /** A nyertes felfedi a küldetését. */
    fun reveal(game: Game): Game {
        check(game.phase == Phase.REVEAL)
        return game.copy(phase = Phase.OVER)
            .say("Vége! ${game.players[checkNotNull(game.winner)].name} teljesítette a küldetését.")
    }

    /** Ha valaki kész a küldetésével, vége a játéknak; egyszerre többen: aki éppen soron van. */
    private fun champion(game: Game): Game? {
        if (!game.settings.quest) return null
        val order = listOf(game.challenger) + game.players.indices.filter { it != game.challenger }
        val winner = order.firstOrNull { game.players[it].quest?.done(game, it) == true } ?: return null
        return game.copy(phase = Phase.REVEAL, winner = winner, due = null, trade = null)
            .say("Valaki teljesítette a küldetését!")
    }

    /** A kör rangadója: mindenki dob, és a legnagyobb dobó hív ki valakit. */
    private fun startClash(game: Game): Game? {
        if (game.players.indices.count { game.clubsOf(it).isNotEmpty() } < 2) return null
        val luck = Random(game.clashSeq * 6151L + game.players.sumOf { it.money } * 13L + game.rollSeq * 97L + game.round)
        // Egyenlő dobásnál újra dobnak
        var rolls: List<Int>
        do rolls = game.players.map { luck.nextInt(1, 7) } while (rolls.distinct().size < rolls.size)
        val order = game.players.indices.sortedByDescending { rolls[it] }
        val seq = game.clashSeq + 1
        val clash = Clash(seq, rolls, order.first { game.clubsOf(it).isNotEmpty() })
        return game.copy(phase = Phase.DERBY, clash = clash, clashSeq = seq)
            .say("A kör rangadója! ${game.players[clash.by].name} dobta a legnagyobbat.")
    }

    fun buy(game: Game): Game {
        check(game.phase == Phase.BUY)
        val field = game.field
        val price = game.price(field)
        check(game.current.money >= price && field.code !in game.owners)
        return finish(
            game.me { it.copy(money = it.money - price, seen = it.seen + 1) }
                .copy(owners = game.owners + (field.code to game.turn))
                .settleTalents(game.turn)
                .say("${game.current.name} megvette: ${field.name} (${money(price)}).").race(Race.BUY, game.turn)
        )
    }

    /** A vásárlás kihagyása. */
    fun pass(game: Game): Game {
        check(game.phase == Phase.BUY || game.phase == Phase.TROPHY)
        return finish(if (game.phase == Phase.BUY) game.me { it.copy(seen = it.seen + 1) } else game)
    }

    /** Csereajánlat a saját kör elején, dobás előtt. */
    fun offer(game: Game, trade: Trade): Game {
        check(game.phase == Phase.ROLL && !game.traded && game.canTrade(trade))
        return game.copy(phase = Phase.TRADE_REPLY, trade = trade, traded = true)
            .say("${game.current.name} cserét ajánlott neki: ${game.players[trade.to].name}.")
    }

    fun answer(game: Game, accept: Boolean): Game {
        val trade = checkNotNull(game.trade)
        check(game.phase == Phase.TRADE_REPLY)
        val g = game.copy(phase = Phase.ROLL, trade = null)
        val other = game.players[trade.to].name
        if (!accept || !game.canTrade(trade)) return g.say("$other nem fogadta el a cserét.")
        // A klubbal együtt megy a stadionja és az igazolt játékosai is
        val moved = listOfNotNull(trade.give?.to(trade.to), trade.want?.to(game.turn))
        val (talents, clubs) = moved.partition { it.first[0] == '#' }
        return g.copy(
            owners = game.owners + clubs,
            talents = game.talents.map { t -> talents.firstOrNull { it.first == t.tag }?.let { t.copy(owner = it.second, club = null) } ?: t }
        ).settleTalents(game.turn).settleTalents(trade.to)
            .me { it.copy(money = it.money - trade.cash) }
            .change(trade.to) { it.copy(money = it.money + trade.cash) }
            .say("Megvan a csere! ${game.current.name} és $other megegyezett.")
            .notice()
            .let { champion(it) ?: it }
    }

    /** Klub eladása féláron a banknak, amikor nem futja a fizetésre. */
    fun sell(game: Game, code: String): Game {
        check(game.phase == Phase.SELL && game.owners[code] == game.turn)
        val club = Board.clubs.getValue(code)
        val price = game.value(club) / 2
        val g = game.me { it.copy(money = it.money + price) }
            .copy(owners = game.owners - code, levels = game.levels - code, staff = game.staff - code,
                stars = game.stars - code, tired = game.tired - code, injured = game.injured - code,
                starFrom = game.starFrom - code, coaches = game.coaches - code)
            .settleTalents(game.turn)
            .say("${game.current.name} eladta: ${club.name} (${money(price)}).")
        return collect(g)
    }

    fun upgrade(game: Game, code: String): Game {
        check(game.phase == Phase.UPGRADE)
        val club = Board.clubs.getValue(code)
        check(game.canUpgrade(club))
        val level = game.level(code) + 1
        val g = game.me { it.copy(money = it.money - game.upgradeCost(club)) }
                .copy(freeUpgrade = false, levels = game.levels + (code to level),
                    build = Build((game.build?.seq ?: 0) + 1, game.turn, code, level))
                .stat(game.turn) {
                    it.copy(upgrades = it.upgrades + 1, arenas = it.arenas + (if (level == ARENA) 1 else 0))
                }
                .say("${game.current.name} fejlesztett: ${club.name} – ${levelNames[level]}.")
                .let { if (club.group == Group.ARANY) it.race(Race.GOLD, game.turn) else it }
                .let { if (level == ARENA) it.race(Race.ARENA, game.turn) else it }
        // Egy körben két szintet is léphet
        return stay(g.notice().copy(built = true, maxed = game.built || game.freeUpgrade))
    }

    /**
     * A küldetéses játéknak nincs körkorlátja, ezért közös döntéssel is véget érhet: ha minden ember kéri,
     * az nyer, aki a legtöbb feladattal kész.
     */
    fun enough(game: Game, id: String, wants: Boolean): Game {
        if (!game.settings.quest || !game.playing || game.winner != null) return game
        val g = game.copy(players = game.players.map { if (it.id == id) it.copy(enough = wants) else it })
        if (g.players.any { it.bot == null && !it.enough }) return g
        val over = g.copy(phase = Phase.OVER, pausedBy = null)
        return over.say("Közös döntéssel vége! A győztes: ${over.players[over.ranking().first()].name}.")
    }

    fun endTurn(game: Game): Game {
        check(game.phase == Phase.UPGRADE)
        return next(game)
    }

    /** A hiányzó játékos kimarad, ha nincs helyettesítés. */
    fun skip(game: Game): Game {
        check(game.playing)
        return next(game.say("${game.current.name} nincs itt, ezért kimarad."))
    }

    /** A lépés vége: jöhet még pörgetés, Derbinapon rangadó, aztán a fejlesztés. */
    private fun finish(game: Game): Game {
        val g = game.copy(hireClub = null, hireOne = false, freeHire = false).notice()
        champion(g)?.let { return it }
        // A kör rangadója után a következő kör jön
        if (g.clash != null) return onward(g.copy(derbyDone = true))
        return when {
            g.spin -> spinWheel(g.copy(spin = false))
            g.crazy == Crazy.DERBI && !g.derbyDone && g.clubsOf(g.turn).isNotEmpty() && g.rivals().isNotEmpty() ->
                g.copy(phase = Phase.DERBY, derbyDone = true)
            else -> stay(g)
        }
    }

    /** Szól, ha valaki már közel jár a küldetéséhez. */
    private fun Game.notice(): Game {
        val rich = players.indices.fold(this) { g, i -> g.reward(i) }
        val close = rich.players.indices.filter { !rich.players[it].near && rich.tasksDone(it) in NEAR until 4 }
        return close.fold(rich) { g, i ->
            g.change(i) { it.copy(near = true) }.say("Valaki közel jár a küldetéséhez!")
        }
    }

    /** Részjutalom minden feladatért, amit a játékos először teljesít. */
    private fun Game.reward(index: Int): Game {
        val p = players[index]
        val fresh = p.quest?.tasks.orEmpty().indices.filter { it !in p.paid && p.quest!!.tasks[it].done(this, index) }
        if (fresh.isEmpty()) return this
        return change(index) { it.copy(paid = it.paid + fresh, money = it.money + million(TASK_REWARD) * fresh.size) }
            .say("Részjutalom: ${p.name} +${TASK_REWARD * fresh.size} M egy kész feladatért.")
    }

    private fun next(game: Game): Game {
        var g = game.notice().copy(due = null, trade = null, freeUpgrade = false, built = false, maxed = false, signed = false, moved = false, sale = false, spin = false, derbyDone = false)
        champion(g)?.let { return it }
        if (g.again) return g.copy(phase = Phase.ROLL, again = false).say("${g.current.name} újra jön!")
        return onward(g.copy(traded = false))
    }

    /** A következő játékos jön; a kör végén előbb a kör rangadója. */
    private fun onward(game: Game): Game = turnOver(game).let {
        if (it.phase == Phase.ROLL && it.round > game.round && isWindow(it.round)) openAuction(it) else it
    }

    private fun turnOver(game: Game): Game {
        var g = game
        while (true) {
            val last = g.turn == g.players.lastIndex
            if (last && g.settings.quest && g.clash == null && g.round % CLASH_EVERY == 0) startClash(g)?.let { return it }
            g = g.copy(clash = null, derbyDone = false)
            val round = if (last) g.round + 1 else g.round
            if (round > g.settings.rounds && !g.settings.quest) {
                val results = g.missionResults()
                val over = g.copy(
                    phase = Phase.OVER,
                    players = g.players.mapIndexed { i, p ->
                        p.copy(bonus = results.firstOrNull { it.player == i }?.reward ?: 0)
                    },
                    report = SeasonReport((g.round - 1) / SEASON + 1, results, emptyList())
                )
                return over.say("Vége! A győztes: ${over.players[over.ranking().first()].name}.")
            }
            if (last) g = g.grow()
            if (last && g.round % NAMING_EVERY == 0) g = naming(g)
            if (last && g.round % CATCH_UP_EVERY == 0) {
                val behind = g.ranking().last()
                g = g.change(behind) { it.copy(money = it.money + million(CATCH_UP)) }
                    .say("Felzárkóztatás: ${g.players[behind].name} +$CATCH_UP M.")
            }
            if (last && g.round % SEASON == 0 && !g.settings.quest) g = closeSeason(g)
            g = g.copy(phase = Phase.ROLL, turn = (g.turn + 1) % g.players.size, round = round)
            if (last) {
                val crazy = if (round % CRAZY_EVERY == 0) Crazy.entries.random(g.luck()) else null
                g = g.copy(crazy = crazy)
                if (crazy != null) g = g.say("Őrült kör! ${crazy.title}: ${crazy.text}.")
                if (round % RACE_EVERY == 0) g = newRace(g)
                g = g.stock(g.luck())
            }
            if (!g.current.missesTurn) return g
            g = g.me { it.copy(missesTurn = false) }.say("${g.current.name} lekéste a buszt, kimarad.")
        }
    }

    /** Névadó szponzor: minden Focitemplom a klub árát fizeti a gazdájának. */
    private fun naming(game: Game): Game = game.players.indices.fold(game) { g, i ->
        val sum = g.templesOf(i).sumOf { million(it.group!!.price) * (if (g.level(it.code) >= CITY) 2 else 1) }
        if (sum == 0) g
        else g.change(i) { it.copy(money = it.money + sum, stats = it.stats.copy(sponsor = it.stats.sponsor + sum)) }.say("Névadó szponzor: ${g.players[i].name} +${money(sum)}.")
    }

    private fun Game.missionResults(): List<MissionResult> = players.mapIndexedNotNull { i, p ->
        p.mission?.let { MissionResult(i, it, it.progress(this, i), it.done(this, i)) }
    }

    /** Szezonzárás: küldetésjutalom, díj az első kettőnek, új kölcsönlehetőség és új küldetés. */
    private fun closeSeason(game: Game): Game {
        val season = game.round / SEASON
        val results = game.missionResults()
        var g = game.copy(players = game.players.mapIndexed { i, p ->
            p.copy(money = p.money + (results.firstOrNull { it.player == i }?.reward ?: 0))
        })
        val ranking = g.ranking()
        seasonPrizes.zip(ranking).forEach { (prize, index) ->
            g = g.change(index) { it.copy(money = it.money + million(prize)) }
        }
        g = g.copy(
            players = g.players.map { it.copy(debts = maxOf(it.debts, if (it.loan) 1 else 0), loan = false) },
            report = SeasonReport(season, results, ranking)
        ).say("Vége a(z) $season. szezonnak! Az élen: ${g.players[ranking.first()].name}.")
        // Az állásból számolt mag, hogy a szabályok kiszámíthatók maradjanak
        return Mission.deal(g, g.luck())
    }

    /**
     * Fizetés egy játékosnak vagy (null) a banknak. Ha a kölcsönnel sem jön ki,
     * a játékos kiválasztja, melyik klubját adja el.
     */
    private fun pay(game: Game, amount: Int, to: Int?, reason: String): Game {
        var g = game.copy(due = Due(amount, to, reason))
        if (g.current.money < amount && !g.current.loan) {
            g = g.me { it.copy(money = it.money + million(LOAN), loan = true, debts = it.debts + 1) }
                .say("${g.current.name} $LOAN M kölcsönt kapott.")
        }
        return collect(g)
    }

    private fun collect(game: Game): Game {
        val (amount, to, reason) = checkNotNull(game.due)
        if (game.current.money < amount && game.clubsOf(game.turn).isNotEmpty()) return game.copy(phase = Phase.SELL)
        val g = game.copy(due = null)
        val paid = minOf(g.current.money, amount)
        val players = g.players.mapIndexed { i, p ->
            when (i) {
                g.turn -> p.copy(money = p.money - paid)
                to -> p.copy(
                    money = p.money + paid, tickets = p.tickets + paid,
                    stats = p.stats.copy(
                        tickets = p.stats.tickets + paid, bestTicket = maxOf(p.stats.bestTicket, paid),
                        payers = p.stats.payers + g.turn, ticketRings = p.stats.ticketRings + g.current.ring
                    )
                )
                else -> p
            }
        }
        val income = if (to == null) g.income else g.field.code.let { g.income + (it to (g.income[it] ?: 0) + paid) }
        return finish(
            g.copy(
                players = players, income = income,
                dearest = if (to != null && paid > (g.dearest?.price ?: 0)) Dearest(g.field.code, to, paid) else g.dearest
            )
                .say("$reason, ${money(paid)}" + (if (to != null) " → ${players[to].name}." else "."))
                .let { if (to != null && paid >= million(RACE_TICKET)) it.race(Race.TICKET, to) else it }
        )
    }

    private fun Game.me(change: (Player) -> Player): Game = change(turn, change)

    private fun Game.change(index: Int, change: (Player) -> Player): Game =
        copy(players = players.mapIndexed { i, p -> if (i == index) change(p) else p })

    private fun Game.stat(index: Int, change: (Stats) -> Stats): Game =
        change(index) { it.copy(stats = change(it.stats)) }

    private fun Game.jump(ring: Int, pos: Int): Game = me { it.copy(ring = ring, pos = pos) }

    private fun Game.say(text: String): Game = copy(log = (log + text).takeLast(30))
}

object Bot {
    /** A gépi játékos egyetlen lépése az aktuális helyzetben. */
    fun step(game: Game, level: BotLevel, random: Random): Game {
        val money = game.current.money
        val quest = game.settings.quest && level != BotLevel.EASY
        return when (game.phase) {
            Phase.ROLL -> (if (quest) deal(game, random) else null)?.let { Rules.offer(game, it) } ?: Rules.roll(game, random)
            Phase.REVEAL -> Rules.reveal(game)
            Phase.CHOOSE -> game.players[game.actor].offers.filter { q -> game.players.none { it.quest == q } }.random(random)
                .let { Rules.choose(game, game.actor, it, random) }
            Phase.TRANSFER -> {
                val limit = when (level) {
                    BotLevel.EASY -> 60
                    BotLevel.MEDIUM -> 40
                    BotLevel.HARD -> 25
                }.let { if (level != BotLevel.EASY && unfinished(game) in staffMissions || quest) 10 else it }
                val tasks = if (quest) open(game, game.turn).map { it.kind } else emptyList()
                val keeper = Kind.KEEPER_RINGS in tasks
                val kept = game.clubsOf(game.turn).filter { 0 in game.staffOf(it.code) }.map { Board.ringOf(it.code) }
                // A legerősebb, még nem teljes keretű klubot erősíti
                val club = game.hireable().maxByOrNull {
                    if (keeper && Board.ringOf(it.code) !in kept) 100
                    else game.power(it) + (if (Kind.SQUADS in tasks) game.staffOf(it.code).size * 10 else 0)
                }
                if (club == null || (money < million(limit) && !game.freeHire)) Rules.done(game)
                else Rules.hire(game, club.code, staffNames.indices.first { it !in game.staffOf(club.code) })
            }
            Phase.DERBY -> {
                val by = game.challenger
                val clubs = game.derbyClubs(by)
                val giant = quest && open(game, by).any { it.kind == Kind.UPSETS }
                val own = if (level == BotLevel.EASY) clubs.random(random)
                // Az Óriásölő szándékosan a gyengébb klubjával megy
                else if (giant) clubs.minBy { game.power(it) }
                else line(game, by, clubs, quest)
                val fresh = if (quest && open(game, by).any { it.kind == Kind.BEATEN }) game.rivals().filter { it !in game.players[by].stats.beaten } else emptyList()
                val pool = fresh.ifEmpty { game.rivals() }
                val rival = if (giant) pool.shuffled(random).maxBy { i -> game.derbyClubs(i).maxOf { game.power(it) } }
                else if (level == BotLevel.HARD) pool.shuffled(random).minBy { i -> game.derbyClubs(i).maxOf { game.power(it) } }
                else pool.random(random)
                Rules.challenge(game, own.code, rival)
            }
            Phase.DERBY_REPLY -> {
                val rival = game.actor
                val clubs = game.derbyClubs(rival)
                val facing = game.power(Board.clubs.getValue(game.derby!!.club))
                val club = if (level == BotLevel.EASY) clubs.random(random)
                else if (quest && open(game, rival).any { it.kind == Kind.UPSETS }) {
                    clubs.filter { game.power(it) < facing }.maxByOrNull { game.power(it) } ?: clubs.maxBy { game.power(it) }
                } else line(game, rival, clubs, quest)
                Rules.reply(game, club.code, random)
            }
            Phase.SELL -> Rules.sell(game, game.clubsOf(game.turn).minBy { game.value(it) }.code)
            Phase.TRADE_REPLY -> Rules.answer(game, likes(game, level))
            Phase.TROPHY -> if (money >= million(if (quest) TROPHY_PRICE else TROPHY_PRICE + 30)) Rules.buyTrophy(game) else Rules.pass(game)
            Phase.GRAND -> Rules.grand(
                game, game.rivals().shuffled(random).minBy { game.derbyPower(game.strongest(it)!!, it) }, random,
                game.clubsOf(game.turn).maxBy {
                    game.power(it) - (if (quest && it.code in game.current.stats.finalClubs && open(game, game.turn).any { t -> t.kind == Kind.FINAL_CLUBS }) 20 else 0)
                }.code
            )
            Phase.BUY -> {
                val left = money - game.price(game.field)
                val buys = when (level) {
                    BotLevel.EASY -> game.current.seen % 2 == 0
                    BotLevel.MEDIUM -> left >= million(20)
                    // A legolcsóbbakat csak akkor veszi meg, ha marad pénze a drágábbakra
                    BotLevel.HARD -> left >= million(if (game.field.group == Group.HAZAI) 30 else 10)
                } || (level != BotLevel.EASY && left >= million(5) && (helpsMission(game) || (quest && game.needs(game.turn, game.field))))
                if (buys) Rules.buy(game) else Rules.pass(game)
            }
            Phase.AUCTION -> bid(game, game.actor, level, random)
            Phase.PENALTY -> Rules.aim(game, game.actor, Kicker.guess(random), random)
            Phase.UPGRADE -> {
                shop(game, level, random)?.let { return it }
                val options = game.upgradable()
                val tasks = if (quest) open(game, game.turn).map { it.kind } else emptyList()
                val wish = if (level == BotLevel.EASY) null else unfinished(game)
                val old = options.filter { c ->
                    money - game.upgradeCost(c) >= million(15) && when (wish) {
                        Mission.ARENA, Mission.MAGNATE -> game.level(c.code) < ARENA
                        Mission.RIVALS -> c.code == "FTC" || c.code == "UTE"
                        else -> false
                    }
                }.maxByOrNull { c -> game.level(c.code) * 100 - c.group!!.price }
                val aim = old ?: plan(game, tasks, options.filter { money - game.upgradeCost(it) >= million(15) })
                // A Milliárdos a végén már csak gyűjt
                if (aim == null && Kind.MONEY in tasks && !game.freeUpgrade) return Rules.endTurn(game)
                val pick = aim ?: when (level) {
                    BotLevel.EASY -> if (random.nextInt(4) == 0) options.randomOrNull(random) else null
                    BotLevel.MEDIUM -> options.filter { money - game.upgradeCost(it) >= million(30) }
                        .maxByOrNull { it.group!!.ticket }
                    // Ahol egy millióért a legtöbbet nő a jegyár
                    BotLevel.HARD -> options.filter { money - game.upgradeCost(it) >= million(10) }
                        .maxByOrNull {
                            val now = game.level(it.code)
                            (ticket(it, now + 1) - ticket(it, now)).toFloat() / upgradePrice(it, now + 1)
                        }
                }
                if (pick != null) Rules.upgrade(game, pick.code) else Rules.endTurn(game)
            }
            Phase.LOBBY, Phase.OVER -> game
        }
    }

    /** Vásárlás a piacról: a küldetéshez kellő sztár, aztán edző, tehetség és játékos, ha marad rá pénz. */
    private fun shop(game: Game, level: BotLevel, random: Random): Game? {
        if (!game.canDeal || (level == BotLevel.EASY && random.nextInt(3) != 0)) return null
        val money = game.current.money
        val tasks = if (game.settings.quest && level != BotLevel.EASY) open(game, game.turn).map { it.kind } else emptyList()
        val wantsStar = tasks.any { it in starKinds }
        val starred = game.clubsOf(game.turn).filter { game.hasStar(it.code) }
        game.market.forEachIndexed { i, lot ->
            val price = game.lotPrice(lot)
            val clubs = game.lotClubs(lot).filter { money + (if (lot.ware == Ware.STAR) game.refund(it.code) else 0) >= price }
            when (lot.ware) {
                Ware.STAR -> {
                    val club = clubs.filter { !game.hasStar(it.code) }.maxByOrNull { c ->
                        when {
                            Kind.STAR_GALAXY in tasks -> game.level(c.code) * 1_000
                            Kind.STAR_HUES in tasks && starred.none { it.hue == c.hue } -> 1_000 - c.group!!.price
                            Kind.STAR_RINGS in tasks && starred.none { Board.ringOf(it.code) == Board.ringOf(c.code) } -> 1_000 - c.group!!.price
                            else -> game.basePower(c)
                        }
                    }
                    if (club != null && money - price >= million(if (wantsStar) 20 else 250)) return Rules.sign(game, i, club.code)
                }
                Ware.COACH -> {
                    val club = clubs.filter { it.code !in game.coaches }.maxByOrNull { game.power(it) + game.level(it.code) }
                    val useful = lot.kind != Coach.MOTIVATOR.ordinal || club?.code in game.stars
                    if (club != null && useful && money - price >= million(200)) return Rules.sign(game, i, club.code)
                }
                Ware.TALENT -> clubs.maxByOrNull { game.power(it) }?.takeIf { money - price >= million(if (wantsStar) 40 else 120) }?.let { club ->
                    val girl = random.nextBoolean()
                    val used = game.talents.map { it.name }
                    val names = (if (girl) girlNames else boyNames)
                    return Rules.sign(game, i, club.code, names.filter { it !in used }.ifEmpty { names }.random(random), girl)
                }
                Ware.PLAYER -> {
                    val keeper = Kind.KEEPER_RINGS in tasks && lot.kind == 0
                    val kept = game.clubsOf(game.turn).filter { 0 in game.staffOf(it.code) }.map { Board.ringOf(it.code) }
                    val club = clubs.maxByOrNull {
                        if (keeper && Board.ringOf(it.code) !in kept) 100
                        else game.power(it) + (if (Kind.SQUADS in tasks) game.staffOf(it.code).size * 10 else 0)
                    }
                    if (club != null && money - price >= million(20)) return Rules.sign(game, i, club.code)
                }
            }
        }
        return null
    }

    /** A gép ajánlata; aki csak hiányzik, és nincs helyettese, az nem licitál. */
    fun bid(game: Game, player: Int, level: BotLevel?, random: Random): Game =
        Rules.bid(game, player, if (level == null) game.auction!!.stars.map { 0 } else bids(game, player, level, random))

    /** Titkos ajánlatok: a gép csak a pénze egy részét kockáztatja, a nehéz bátrabban licitál. */
    private fun bids(game: Game, player: Int, level: BotLevel, random: Random): List<Int> {
        val stars = game.auction!!.stars
        val tasks = if (game.settings.quest) open(game, player).map { it.kind } else emptyList()
        val keep = if (tasks.any { it in starKinds }) 30 else if (level == BotLevel.HARD) 180 else 250
        var left = game.players[player].money - million(keep)
        var room = game.clubsOf(player).count { game.level(it.code) >= ARENA && !game.hasStar(it.code) }
        return stars.map { star ->
            val bid = star.least + million(5) * random.nextInt(0, 7)
            if (room > 0 && bid <= left && random.nextInt(4) != 0) { left -= bid; room--; bid } else 0
        }
    }

    /** Megéri-e a csere annak, aki kapta: a klub értéke mellett a jegyára is számít. */
    private fun likes(game: Game, level: BotLevel): Boolean {
        val trade = checkNotNull(game.trade)
        fun worth(code: String?): Int = code?.let {
            game.talent(it)?.let { t -> return million(if (t.grown) 90 else 20 + 15 * t.level) }
            val club = Board.clubs.getValue(it)
            game.value(club) + 2 * game.ticketOf(club)
        } ?: 0
        // Amire a küldetéséhez szüksége van, azt nem adja
        if (level != BotLevel.EASY && trade.want != null && trade.want in Board.clubs && game.misses(trade.to, Board.clubs.getValue(trade.want))) return false
        val gain = worth(trade.give) + trade.cash - worth(trade.want)
        return gain >= when (level) {
            BotLevel.EASY -> million(-5)
            BotLevel.MEDIUM -> million(5)
            BotLevel.HARD -> million(15)
        }
    }

    /** A játékos még nem teljesített feladatai. */
    private fun open(game: Game, player: Int): List<Task> =
        game.players[player].quest?.tasks.orEmpty().filter { !it.done(game, player) }

    private val starKinds = setOf(Kind.STAR_GALAXY, Kind.STAR_HUES, Kind.STAR_RINGS, Kind.STAR_GOALS, Kind.STAR_WINS, Kind.POWER, Kind.BEST)

    /** Aki kiáll a rangadóra: a legerősebb, de előbb az, amelyikkel a küldetése is halad. */
    private fun line(game: Game, player: Int, clubs: List<Field>, quest: Boolean): Field {
        val stats = game.players[player].stats
        val tasks = if (quest) open(game, player).map { it.kind } else emptyList()
        val good = clubs.filter { c ->
            (Kind.WIN_RINGS in tasks && stats.wins.keys.none { Board.ringOf(it) == Board.ringOf(c.code) }) ||
                (Kind.GOAL_RINGS in tasks && stats.goals.keys.none { Board.ringOf(it) == Board.ringOf(c.code) }) ||
                (Kind.WIN_HUES in tasks && stats.wins.keys.none { Board.clubs.getValue(it).hue == c.hue }) ||
                ((Kind.STAR_GOALS in tasks || Kind.STAR_WINS in tasks) && game.playingStar(c.code) != null)
        }
        return good.ifEmpty { clubs }.maxBy { game.power(it) }
    }

    /** Építkezés a küldetéshez: kevés klubot épít magasra, de a színeket és a köröket is nézi. */
    private fun plan(game: Game, tasks: List<Kind>, options: List<Field>): Field? {
        val own = game.clubsOf(game.turn)
        val (limit, count) = when {
            Kind.STAR_GALAXY in tasks -> GALACTIC to 1
            Kind.TEMPLE_HUES in tasks || Kind.CITIES in tasks || Kind.SPONSOR in tasks -> CITY to 4
            Kind.SEATS in tasks || Kind.FULL_HUES in tasks -> FULL_SEATS to 5
            Kind.LEVELS in tasks -> FULL_SEATS to 7
            Kind.BEST in tasks -> TEMPLE to 2
            else -> 0 to 0
        }
        val spread = tasks.any { it in setOf(Kind.ARENA_HUES, Kind.ARENA_RINGS, Kind.ARENAS, Kind.STAR_HUES, Kind.STAR_RINGS, Kind.STAR_GOALS, Kind.PAIR_ARENA) }
        if (limit == 0 && !spread) return null
        val arenas = own.filter { game.level(it.code) >= ARENA }
        val paired = Board.pairs.filter { (a, b) -> game.owners[a] == game.turn && game.owners[b] == game.turn }.flatMap { listOf(it.first, it.second) }
        // Magasra különböző színű klubokat épít, az olcsókat előbb
        val best = own.sortedWith(compareByDescending<Field> { game.level(it.code) }.thenBy { if (Kind.SEATS in tasks) -capacity(it.code) / 5_000 else if (Kind.BEST in tasks) -it.group!!.price else it.group!!.price })
            .distinctBy { it.hue }.take(count)
        fun wants(c: Field): Int {
            val l = game.level(c.code)
            if (c in best && l < limit) return 200 + l
            if (!spread || l >= ARENA) return 0
            val hue = (Kind.ARENA_HUES in tasks || Kind.STAR_HUES in tasks || Kind.ARENAS in tasks) && arenas.none { it.hue == c.hue }
            val ring = (Kind.ARENA_RINGS in tasks || Kind.STAR_RINGS in tasks) && arenas.none { Board.ringOf(it.code) == Board.ringOf(c.code) }
            val pair = Kind.PAIR_ARENA in tasks && c.code in paired
            return if (hue || ring || pair || Kind.ARENAS in tasks || (Kind.STAR_GOALS in tasks && arenas.isEmpty())) 100 + l * 5 - c.group!!.price / 2 else 0
        }
        return options.filter { wants(it) > 0 }.maxByOrNull { wants(it) }
    }

    /** Néha ajánlatot tesz egy klubért, ami a küldetéséhez kell. */
    private fun deal(game: Game, random: Random): Trade? {
        if (game.traded || game.round < 5 || random.nextInt(4) != 0) return null
        val clubs = game.owners.filterValues { it != game.turn }.keys.map { Board.clubs.getValue(it) }.filter { club ->
            game.needs(game.turn, club)
        }
        val club = clubs.randomOrNull(random) ?: return null
        val cash = game.value(club) + 2 * game.ticketOf(club) + million(20)
        return Trade(game.owners.getValue(club.code), null, club.code, cash)
            .takeIf { game.canTrade(it) && game.current.money - cash >= million(40) }
    }

    private val staffMissions = setOf(Mission.SCOUT, Mission.DREAM)

    /** A soron lévő játékos még nem teljesített küldetése. */
    private fun unfinished(game: Game): Mission? =
        game.current.mission?.takeIf { !it.done(game, game.turn) }

    private fun helpsMission(game: Game): Boolean {
        val group = game.field.group
        return when (unfinished(game)) {
            Mission.PATRIOT -> group == Group.HAZAI || group == Group.NAGY
            Mission.STARS -> group == Group.SZTAR || group == Group.ARANY
            Mission.INVESTOR, Mission.THRIFTY -> true
            Mission.ALLROUND -> game.clubsOf(game.turn).none { it.group == group }
            Mission.RIVALS -> game.field.code == "FTC" || game.field.code == "UTE"
            else -> false
        }
    }
}
