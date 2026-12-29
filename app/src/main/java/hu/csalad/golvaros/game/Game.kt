package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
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

/** Aranygólos győzelem és három egymás utáni győzelem ráadása. */
const val GOLDEN_BONUS = 10
const val STREAK = 3
const val STREAK_BONUS = 50

/** Ennyi körönként van kör végi rangadó. */
const val CLASH_EVERY = 2

/** Átigazolási időszak: az 5., 15., 25. … körben mindenki igazolhat egy játékost. */
fun isWindow(round: Int): Boolean = round % 10 == 5
const val LOAN = 50
const val LOAN_BACK = 60

/** Ennyi körönként kap segítséget az utolsó helyezett. */
const val CATCH_UP_EVERY = 10
const val CATCH_UP = 30

/** Ennyi klub és fejlesztés kell a belső körhöz. */
const val ENTRY_CLUBS = 5
const val ENTRY_LEVELS = 8

/** Az Aranykör belépője: ennyi középső köri klub és aréna. Négyen kevesebb klub jut egy játékosra. */
fun goldClubs(players: Int): Int = if (players >= 4) 2 else 3
const val GOLD_ARENAS = 2
const val TROPHY_PRICE = 60
const val TROPHY_WORTH = 120
const val FINAL_REWARD = 100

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
    WALK("Séta", "bármelyik mezőre léphet a körében"),
    SWAP("Csere", "helyet cserél valakivel"),
    VAR("VB", "kapott egy videóbírót")
}

@Serializable
data class Wheel(val seq: Int, val player: Int, val prize: Prize)
const val START_MONEY = 500
val pawnNames = listOf(
    "Labda", "Kupa", "Csapatbusz", "Hangosbemondó", "Síp", "Kesztyű",
    "Mez", "Dob", "Zászló", "Lapok", "Szotyi", "Kabalamaci"
)

/** A választható bábuszínek száma; a színek a képernyő kódjában vannak. */
const val COLOR_COUNT = 16

@Serializable
enum class BotLevel(val label: String) { EASY("Könnyű"), MEDIUM("Közepes"), HARD("Nehéz") }

@Serializable
enum class Phase { LOBBY, ROLL, VAR, BUY, PROMOTE, LEAVE, TRANSFER, DERBY, DERBY_REPLY, SELL, TRADE_REPLY, PICK, TROPHY, GRAND, UPGRADE, REVEAL, OVER }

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
    val round: Boolean = false
)

/**
 * A kör rangadója: mindenki dobott egyet, és a legnagyobb dobó lett a kihívó, akinek van klubja a mezője
 * színéből. Ha a [group] null, bármelyik klubbal lehet játszani.
 */
@Serializable
data class Clash(val seq: Int, val rolls: List<Int>, val by: Int, val group: Group? = null)

/** Valaki videóbírót kérhet az utolsó dobásra. */
@Serializable
data class Review(val holder: Int, val derby: Boolean = false)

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
    val vars: Int = 0,
    /** Teljesítette a belépőt, bemehet a belső körbe. */
    val unlocked: Boolean = false,
    /** Teljesítette az Aranykör belépőjét is. */
    val goldOpen: Boolean = false,
    /** Hányszor érte el az Aranykör kapuját a mostani bent létében. */
    val goldLaps: Int = 0,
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
    val swapped: Boolean = false,
    /** A játék már jelezte, hogy valaki közel jár. */
    val near: Boolean = false,
    /** Egymás utáni rangadó-győzelmek. */
    val streak: Int = 0,
    /** Szeretné, ha a küldetéses játék most érne véget. */
    val enough: Boolean = false
)

@Serializable
data class Settings(
    /** A Birodalom módban ennyi körig tart; a küldetéses módban nincs körkorlát, csak a feladatok hossza függ tőle. */
    val rounds: Int = 30,
    /** Egy vagy két kockával lépnek. */
    val dice: Int = 2,
    val timer: Boolean = true,
    val substitute: Boolean = true,
    val substituteLevel: BotLevel = BotLevel.MEDIUM,
    /** Küldetéses mód: nem a vagyon, hanem a titkos nagy küldetés dönt. */
    val quest: Boolean = false,
    /** Annak a játékosnak az azonosítója, akinek a telefonja kommentál; null, ha mindenkié. */
    val speaker: String? = null
)

/** A legutóbbi fejlesztés, ebből játssza le minden telefon az építkezést. */
@Serializable
data class Build(val seq: Int, val player: Int, val code: String, val level: Int)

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
    /** Ennyi lépés maradt még, ha a bábu a Feljutásnál megállt dönteni. */
    val remaining: Int = 0,
    /** Igazolt játékosok klubonként, a [staffNames] sorszámaival. */
    val staff: Map<String, List<Int>> = emptyMap(),
    val card: Card? = null,
    val derby: Derby? = null,
    val review: Review? = null,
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
    /** Ebben a körben már lépett egy szintet, még egyet léphet. */
    val built: Boolean = false,
    val build: Build? = null,
    val crazy: Crazy? = null,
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
    val windowDone: Boolean = false,
    /** Minden sorsolásnál és meccsnél nő. */
    val clashSeq: Int = 0,
    val matchSeq: Int = 0,
    /** Aki teljesítette a küldetését. */
    val winner: Int? = null,
    /** Aki szünetet kért; amíg nem null, áll a játék. */
    val pausedBy: String? = null,
    /** Klubonként az összes jegybevétel. */
    val income: Map<String, Int> = emptyMap(),
    val report: SeasonReport? = null,
    val log: List<String> = emptyList(),
    val settings: Settings = Settings()
) {
    val current: Player get() = players[turn]
    val field: Field get() = Board.ring(current.ring)[current.pos]
    /** Akinek éppen döntenie kell; rangadón és videóbírónál nem a soron lévő játékos. */
    val actor: Int
        get() = when (phase) {
            Phase.VAR -> review?.holder ?: turn
            Phase.DERBY_REPLY -> derby?.rival ?: turn
            Phase.TRADE_REPLY -> trade?.to ?: turn
            Phase.DERBY -> challenger
            Phase.REVEAL -> winner ?: turn
            else -> turn
        }
    /** Aki az adott kört kezdi: a küldetéses módban körönként a következő játékos. */
    fun starter(round: Int): Int = if (settings.quest) (round - 1) % players.size else 0

    /** Aki a rangadón kihív: a kör rangadóján a sorsolás győztese. */
    val challenger: Int get() = clash?.by ?: turn
    val playing: Boolean get() = phase != Phase.LOBBY && phase != Phase.OVER

    /** Amelyik klubjához most igazolhat a soron lévő játékos. */
    fun hireable(): List<Field> =
        clubsOf(turn).filter { (hireClub == null || it.code == hireClub) && staffOf(it.code).size < staffNames.size }

    fun staffOf(code: String): List<Int> = staff[code].orEmpty()
    /** A klub ereje a sztárja nélkül. */
    fun basePower(club: Field): Int = club.group!!.power + staffOf(club.code).size +
        (if (level(club.code) >= FULL_SEATS) 1 else 0) + (if (level(club.code) >= TEMPLE) 1 else 0) + (if (level(club.code) >= GALACTIC) 1 else 0)
    fun power(club: Field): Int = basePower(club) + (playingStar(club.code)?.let { starPowers[it] } ?: 0)

    /** A sztár, ha van, és most pályára léphet. */
    fun playingStar(code: String): Int? = stars[code]?.takeIf { code !in tired && !isInjured(code) }
    fun isInjured(code: String): Boolean = round <= (injured[code] ?: 0)
    fun starName(code: String): String? = stars[code]?.let { starsOf(code)[it] }

    /** Amelyik arénás klubjához most sztárt igazolhat; a mostanit közben fél áron eladja. */
    fun starable(): List<Field> = clubsOf(turn).filter {
        (hireClub == null || it.code == hireClub) && level(it.code) >= ARENA && current.money >= starCost(it)
    }
    fun starCost(club: Field): Int = starPrice(club) - (if (club.code in stars) starPrice(club) / 2 else 0)

    /** Van-e kit igazolni a klubjaihoz, amire futja is. */
    val canSign: Boolean
        get() = (hireable().isNotEmpty() && current.money >= million(3)) || starable().any { it.code !in stars }

    /** A jegy ára; a sztár másfélszeresére emeli. */
    fun ticketOf(club: Field, level: Int = level(club.code)): Int =
        ticket(club, level).let { if (club.code in stars) it * 3 / 2 else it }
    fun strongest(player: Int): Field? = clubsOf(player).maxByOrNull { power(it) }

    /** Hova lépne a soron lévő játékos az utolsó dobással. */
    val target: Field get() = Board.ring(current.ring).let { it[(current.pos + dice.sum()) % it.size] }

    fun level(code: String): Int = levels[code] ?: 0
    fun clubsOf(player: Int): List<Field> =
        owners.filterValues { it == player }.keys.mapNotNull { Board.clubs[it] }

    /** A klub értéke a fejlesztésekkel együtt. */
    /** A klub értéke a fejlesztésekkel; a sztár a fél árán számít, ennyiért adható el. */
    fun value(club: Field): Int = million(club.group!!.price) + builtPrice(club, level(club.code)) +
        (if (club.code in stars) starPrice(club) / 2 else 0)

    fun worth(player: Int): Int {
        val p = players[player]
        return p.money + clubsOf(player).sumOf { value(it) } + trophiesWorth(player) + p.bonus - debt(player)
    }

    fun trophiesOf(player: Int): List<Field> = Board.trophies.filter { trophies[it.code] == player }
    fun trophiesWorth(player: Int): Int = million(TROPHY_WORTH) * trophiesOf(player).size
    fun arenasOf(player: Int): Int = clubsOf(player).count { level(it.code) >= ARENA }
    fun templesOf(player: Int): List<Field> = clubsOf(player).filter { level(it.code) >= TEMPLE }
    fun seatsOf(player: Int): Int = clubsOf(player).sumOf { seats(it.code, level(it.code)) }
    fun innerClubsOf(player: Int): Int = clubsOf(player).count { it.code in Board.innerClubs }

    /** Szabad klub ára, fél millióban; Akciónapon a fele. */
    fun price(club: Field): Int = million(club.group!!.price) / (if (crazy == Crazy.AKCIO) 2 else 1)
    fun upgradeCost(club: Field): Int = if (freeUpgrade) 0 else upgradePrice(club, level(club.code) + 1)

    /** Hány kockával dob a soron lévő; az Aranykörben mindig eggyel. */
    val diceCount: Int get() = if (current.ring == Board.GOLD) 1 else settings.dice

    /** A Séta nyereménynél választható mezők a saját körben. */
    fun walkable(): List<Int> = Board.ring(current.ring).indices.filter {
        it != current.pos && Board.ring(current.ring)[it].code !in setOf("KERÉK", "KAPU")
    }

    val canEnterGold: Boolean
        get() = phase == Phase.LEAVE && current.ring == Board.INNER && current.pos == 0 && current.goldOpen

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

    /** Teljesíthető-e a csere mindkét oldalról. */
    fun canTrade(offer: Trade): Boolean {
        if (offer.to == turn || offer.to !in players.indices) return false
        if (offer.give == null && offer.want == null) return false
        if (offer.give != null && owners[offer.give] != turn) return false
        if (offer.want != null && owners[offer.want] != offer.to) return false
        return current.money >= offer.cash && players[offer.to].money >= -offer.cash
    }

    /** Akiket rangadóra lehet hívni. */
    fun rivals(): List<Int> = players.indices.filter { it != challenger && derbyClubs(it).isNotEmpty() }

    /** Akikkel a játékos kiállhat; a kör rangadóján csak a kisorsolt színből. */
    fun derbyClubs(player: Int): List<Field> =
        clubsOf(player).filter { clash == null || it.group == standsOn(player) }

    /** Annak a mezőnek a színe, amelyen a játékos bábuja áll. */
    fun standsOn(player: Int): Group? = players[player].let { Board.ring(it.ring)[it.pos].group }

    val canSwap: Boolean
        get() = settings.quest && phase == Phase.ROLL && round <= SWAP_UNTIL && !current.swapped &&
            current.money >= million(SWAP_PRICE)

    fun derbyPower(club: Field, player: Int): Int = power(club) + (if (players[player].derbyBonus) 2 else 0)

    /** Van-e kit venni vagy eladni az átigazolásnál. */
    fun canTransfer(): Boolean = canSign || clubsOf(turn).any {
        val size = staffOf(it.code).size
        size > 0 || current.money >= million(3)
    }

    fun canUpgrade(club: Field): Boolean =
        owners[club.code] == turn && level(club.code) < MAX_LEVEL && current.money >= upgradeCost(club)

    fun upgradable(): List<Field> = clubsOf(turn).filter { canUpgrade(it) }
}

object Rules {
    fun start(game: Game, random: Random): Game {
        require(game.players.size in 2..4)
        val players = game.players.shuffled(random)
        val first = game.copy(phase = Phase.ROLL, players = players, turn = 0, round = 1)
        return (if (game.settings.quest) Quest.deal(first, random) else Mission.deal(first, random))
            .say("A sorsolás szerint ${players[0].name} kezd.")
    }

    fun roll(game: Game, random: Random): Game {
        check(game.phase == Phase.ROLL)
        val dice = List(game.diceCount) { random.nextInt(1, 7) }
        val rolled = game.copy(
            dice = dice, rollSeq = game.rollSeq + 1, card = null, derby = null, review = null
        )
        // Akinél videóbíró van, az a lépés előtt még közbeszólhat
        val holder = (1 until game.players.size).map { (game.turn + it) % game.players.size }
            .firstOrNull { game.players[it].vars > 0 }
        return if (holder == null) advance(rolled, random)
        else rolled.copy(phase = Phase.VAR, review = Review(holder))
    }

    private fun advance(start: Game, random: Random): Game {
        val p = start.current
        val steps = start.dice.sum()
        val lucky = if (start.dice.size == 1) start.dice[0] == 6 else start.dice.distinct().size == 1
        val game = start.copy(spin = lucky || start.crazy == Crazy.KEREK)
        val size = Board.ring(p.ring).size
        if (p.ring == Board.GOLD) {
            val exit = (1..steps).firstOrNull { (p.pos + it) % size == Board.EXIT_POS }
                ?: return land(walk(game, steps, rolled = true), random)
            // Először kérdez, másodszorra vége az Aranykörnek
            val there = walk(game, exit, rolled = true).copy(remaining = steps - exit)
            if (p.goldLaps == 0) return there.copy(phase = Phase.LEAVE).me { it.copy(goldLaps = 1) }
            return cross(there, Board.INNER, Board.KI_POS, "Letelt az Aranykör, ${p.name} visszakerült a középső körbe.", random)
        }
        // Ha a dobás kaput ér, a bábu ott megáll, és a játékos eldönti, átmegy-e. Körönként egyszer kérdez.
        val open = p.ring == Board.INNER || p.unlocked
        val gate = (1..steps).firstOrNull { open && Board.gate(p.ring, (p.pos + it) % size) != null }
        if (gate != null) {
            return walk(game, gate, rolled = true).copy(
                phase = if (p.ring == Board.OUTER) Phase.PROMOTE else Phase.LEAVE, remaining = steps - gate
            )
        }
        return land(walk(game, steps, rolled = true), random)
    }

    /** Lépés a táblán; a [through] az átlépett kapu túloldala, ahonnan a lépés indul. */
    private fun walk(game: Game, steps: Int, rolled: Boolean, through: Int? = null): Game {
        val p = game.current
        val size = Board.ring(p.ring).size
        val raw = p.pos + steps
        val path = listOfNotNull(through) + (1..steps).map { Board.cell(p.ring, (p.pos + it) % size) }
        var g = game.copy(
            review = null,
            remaining = 0,
            move = Move((game.move?.seq ?: 0) + 1, game.turn, path, rolled)
        ).me { it.copy(pos = raw % size) }
        g = g.say(
            if (rolled) "${p.name} dobott: ${rolledText(game.dice)}, ide ért: ${g.field.name}."
            else "${p.name} továbblépett ide: ${g.field.name}."
        )
        if (raw >= size && p.ring != Board.GOLD) {
            val where = if (p.ring == Board.OUTER) "STARTon" else "KUPÁN"
            g = g.me { it.copy(money = it.money + million(LAP_REWARD)) }
                .say("${p.name} áthaladt a $where: +$LAP_REWARD M.")
        }
        return g
    }

    private fun rolledText(dice: List<Int>): String =
        if (dice.size == 1) "${dice[0]}" else "${dice.joinToString(" + ")} = ${dice.sum()}"

    /** Átlépés egy kapun: a dobás maradékát már a másik körben lépi le. */
    private fun cross(game: Game, ring: Int, pos: Int, text: String, random: Random): Game {
        val moved = game.jump(ring, pos).say(text)
        return land(walk(moved, game.remaining, rolled = false, through = Board.cell(ring, pos)), random)
    }

    private fun land(game: Game, random: Random): Game {
        val field = game.field
        val p = game.current
        if (field.group != null) {
            val owner = game.owners[field.code]
            return when {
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
                finish(game.me { it.copy(money = it.money + million(die * 5)) }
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
            "VB" -> finish(game.me { it.copy(vars = it.vars + 1) }.say("${p.name} kapott egy videóbírót."))
            "IGAZ" -> if (game.canTransfer()) game.copy(phase = Phase.TRANSFER)
            else finish(game.say("${p.name} most nem tud igazolni."))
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

    /** Videóbíró: az ellenfél újra dob. A második dobás már végleges. */
    fun useVar(game: Game, random: Random): Game {
        check(game.phase == Phase.VAR)
        val review = checkNotNull(game.review)
        val name = game.players[review.holder].name
        val g = game.change(review.holder) { it.copy(vars = it.vars - 1) }
            .say(if (review.derby) "Videóbíró! $name szerint les volt." else "Videóbíró! $name újradobat.")
        if (!review.derby) {
            return advance(g.copy(rollSeq = game.rollSeq + 1, dice = List(g.diceCount) { random.nextInt(1, 7) }), random)
        }
        val derby = checkNotNull(g.derby)
        val match = Match.review(checkNotNull(derby.match), g.difference(derby), random, derby.star, derby.rivalStar, g.fans(derby.club), g.fans(derby.rivalClub!!))
        return settle(g.copy(derby = derby.copy(match = match), matchSeq = match.seq), final = true)
    }

    fun passVar(game: Game, random: Random): Game {
        check(game.phase == Phase.VAR)
        return if (checkNotNull(game.review).derby) settle(game, final = true) else advance(game, random)
    }

    fun hire(game: Game, code: String, role: Int): Game {
        check(game.phase == Phase.TRANSFER && game.hireable().any { it.code == code })
        check(game.current.money >= million(3) && role in staffNames.indices && role !in game.staffOf(code))
        return game.me { it.copy(money = it.money - million(3)) }
            .copy(staff = game.staff + (code to game.staffOf(code) + role))
            .stat(game.turn) { it.copy(hired = it.hired + 1) }
            .say("${game.current.name} igazolt: ${staffNames[role]} → ${Board.clubs.getValue(code).name}.")
            .let { if (game.hireOne) finish(it) else it }
    }

    /** Sztár igazolása arénás klubhoz; ha már volt ott, azt a bank fél áron megveszi. */
    fun signStar(game: Game, code: String, star: Int): Game {
        check(game.phase == Phase.TRANSFER && game.starable().any { it.code == code })
        check(star in starNames.indices && game.stars[code] != star)
        val club = Board.clubs.getValue(code)
        val g = game.me { it.copy(money = it.money - game.starCost(club)) }
            .copy(stars = game.stars + (code to star), tired = game.tired - code, injured = game.injured - code)
            .stat(game.turn) { it.copy(hired = it.hired + 1) }
        return g.say("Sztárigazolás! ${game.current.name}: ${g.starName(code)} → ${club.name}.")
            .let { if (game.hireOne) finish(it) else it }
    }

    fun release(game: Game, code: String, role: Int): Game {
        check(game.phase == Phase.TRANSFER && !game.hireOne && game.owners[code] == game.turn && role in game.staffOf(code))
        return game.me { it.copy(money = it.money + million(2)) }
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
            derbyPower(Board.clubs.getValue(checkNotNull(derby.rivalClub)), derby.rival)

    private fun Game.fans(code: String): Boolean = level(code) >= SECTORS

    private fun kickOff(game: Game, random: Random): Game {
        val pair = checkNotNull(game.derby)
        val derby = pair.copy(star = game.playingStar(pair.club), rivalStar = game.playingStar(checkNotNull(pair.rivalClub)))
        val match = Match.play(game.matchSeq + 1, game.difference(derby), random, derby.star, derby.rivalStar, game.fans(derby.club), game.fans(derby.rivalClub!!))
        return settle(game.copy(derby = derby.copy(match = match), matchSeq = match.seq), final = false)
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

    /** Séta: a kerék nyereménye, a játékos által választott mezőre lép. */
    fun walkTo(game: Game, pos: Int, random: Random): Game {
        check(game.phase == Phase.PICK && pos in game.walkable())
        val ring = game.current.ring
        val move = Move((game.move?.seq ?: 0) + 1, game.turn, listOf(Board.cell(ring, pos)), rolled = false)
        val g = game.jump(ring, pos).copy(move = move)
        return land(g.say("${g.current.name} ide sétált: ${g.field.name}."), random)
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
            Prize.WALK -> g.copy(phase = Phase.PICK)
            Prize.VAR -> finish(g.me { it.copy(vars = it.vars + 1) })
            Prize.SWAP -> {
                val other = g.players.indices.filter { it != g.turn }.random(luck)
                val a = g.current
                val b = g.players[other]
                finish(
                    g.me { it.copy(ring = b.ring, pos = b.pos, goldLaps = b.goldLaps) }
                        .change(other) { it.copy(ring = a.ring, pos = a.pos, goldLaps = a.goldLaps) }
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

    /** Kifizeti a rangadót; egygólos vereségnél a vesztes előbb még videóbírót kérhet. */
    private fun settle(game: Game, final: Boolean): Game {
        val derby = checkNotNull(game.derby)
        val match = checkNotNull(derby.match)
        val home = Board.clubs.getValue(derby.club)
        val away = Board.clubs.getValue(checkNotNull(derby.rivalClub))
        val winner = if (match.homeWon) derby.by else derby.rival
        val loser = if (match.homeWon) derby.rival else derby.by
        val club = if (match.homeWon) home.code else away.code
        val result = "${home.name} ${match.score(true)} : ${match.score(false)} ${away.name}"
        if (!final && match.close && game.players[loser].vars > 0) {
            return game.copy(phase = Phase.VAR, review = Review(loser, derby = true)).say(result)
        }
        val prize = derby.prize + (if (match.golden) GOLDEN_BONUS else 0)
        val streak = game.players[winner].streak + 1
        // A Gólvágó egy meccs után pihen egyet, aki most pihent, az legközelebb játszhat
        val played = listOf(home.code to derby.star, away.code to derby.rivalStar)
        val tired = game.tired - setOf(home.code, away.code) + played.filter { it.second == SCORER }.map { it.first }
        val withStar = played.first { it.first == club }.second != null
        var g = game.copy(review = null, tired = tired)
            .change(winner) { it.copy(money = it.money + million(prize), streak = streak % STREAK) }
            .change(loser) { it.copy(streak = 0) }
            .stat(winner) {
                it.copy(
                    derbyWins = it.derbyWins + 1, wins = it.wins.plusOne(club),
                    finals = if (derby.prize == FINAL_REWARD) it.finals.plusOne(club) else it.finals,
                    starWins = it.starWins + (if (withStar) 1 else 0)
                )
            }
            .recruit(winner, club)
            .stat(derby.by) { if (derby.prize == FINAL_REWARD) it.copy(played = it.played.plusOne(home.code)) else it }
            .stat(derby.rival) { if (derby.prize == FINAL_REWARD) it.copy(played = it.played.plusOne(away.code)) else it }
            .change(derby.by) { it.copy(derbyBonus = false) }
            .change(derby.rival) { it.copy(derbyBonus = false) }
            .say("$result. ${game.players[winner].name} nyert, +$prize M.")
        if (streak == STREAK) {
            g = g.change(winner) { it.copy(money = it.money + million(STREAK_BONUS)) }
                .say("Három győzelem sorban: ${game.players[winner].name} +$STREAK_BONUS M.")
        }
        return finish(g)
    }

    /** A küldetéses módban a győztes klubhoz ingyen csatlakozik egy játékos, amíg nincs teljes kerete. */
    private fun Game.recruit(player: Int, code: String): Game {
        val role = staffNames.indices.firstOrNull { it !in staffOf(code) }
        if (!settings.quest || role == null || owners[code] != player) return this
        return copy(staff = staff + (code to staffOf(code) + role)).stat(player) { it.copy(hired = it.hired + 1) }
    }

    private fun Map<String, Int>.plusOne(code: String): Map<String, Int> = this + (code to (this[code] ?: 0) + 1)

    /** Új titkos küldetés a játék elején, egyszer, pénzért. */
    fun swapQuest(game: Game, random: Random): Game {
        check(game.canSwap)
        val taken = game.players.map { it.quest }
        val fresh = Quest.entries.filter { it !in taken }.random(random)
        return game.me { it.copy(quest = fresh, swapped = true, near = false, money = it.money - million(SWAP_PRICE)) }
            .say("${game.current.name} küldetést cserélt.")
            .unlock()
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
        return game.copy(phase = Phase.REVEAL, winner = winner, due = null, trade = null, review = null)
            .say("Valaki teljesítette a küldetését!")
    }

    /** A kör rangadója: mindenki dob, és a legnagyobb dobó hív ki valakit a mezője színéből. */
    private fun startClash(game: Game): Game? {
        if (game.players.indices.count { game.clubsOf(it).isNotEmpty() } < 2) return null
        val luck = Random(game.clashSeq * 6151L + game.players.sumOf { it.money } * 13L + game.rollSeq * 97L + game.round)
        // Egyenlő dobásnál újra dobnak
        var rolls: List<Int>
        do rolls = game.players.map { luck.nextInt(1, 7) } while (rolls.distinct().size < rolls.size)
        val order = game.players.indices.sortedByDescending { rolls[it] }
        val seq = game.clashSeq + 1
        fun of(player: Int): Clash? {
            val p = game.players[player]
            val group = Board.ring(p.ring)[p.pos].group ?: return null
            val able = game.players.indices.filter { i -> game.clubsOf(i).any { it.group == game.standsOn(i) } }
            return if (player in able && able.size > 1) Clash(seq, rolls, player, group) else null
        }
        val clash = order.firstNotNullOfOrNull { of(it) } ?: return null
        return game.copy(phase = Phase.DERBY, clash = clash, clashSeq = seq)
            .say("A kör rangadója! ${game.players[clash.by].name} dobta a legnagyobbat a játszani tudók közül.")
    }

    fun buy(game: Game): Game {
        check(game.phase == Phase.BUY)
        val field = game.field
        val price = game.price(field)
        check(game.current.money >= price && field.code !in game.owners)
        return finish(
            game.me { it.copy(money = it.money - price, seen = it.seen + 1) }
                .copy(owners = game.owners + (field.code to game.turn))
                .say("${game.current.name} megvette: ${field.name} (${money(price)}).")
        )
    }

    /** A vásárlás vagy a kapu kihagyása. */
    fun pass(game: Game, random: Random): Game {
        check(game.phase in setOf(Phase.BUY, Phase.TROPHY, Phase.PROMOTE, Phase.LEAVE))
        if (game.phase == Phase.TROPHY) return finish(game)
        if (game.phase == Phase.BUY) return finish(game.me { it.copy(seen = it.seen + 1) })
        // A kapunál maradva lelépi a dobás maradékát, vagy ha pont itt állt meg, a mező hatása jön
        return land(if (game.remaining > 0) walk(game, game.remaining, rolled = false) else game, random)
    }

    fun promote(game: Game, random: Random): Game {
        check(game.phase == Phase.PROMOTE && game.current.unlocked)
        return cross(
            game.stat(game.turn) { it.copy(inner = it.inner + 1) },
            Board.INNER, checkNotNull(Board.gate(Board.OUTER, game.current.pos)),
            "Feljutás! ${game.current.name} a középső körben folytatja.", random
        )
    }

    /** Kilépés eggyel kijjebb: a középső körből a külsőbe, az Aranykörből a középsőbe. */
    fun leave(game: Game, random: Random): Game {
        check(game.phase == Phase.LEAVE)
        val p = game.current
        return if (p.ring == Board.GOLD) {
            cross(game, Board.INNER, Board.KI_POS, "${p.name} kilépett az Aranykörből.", random)
        } else {
            cross(
                game, Board.OUTER, checkNotNull(Board.gate(Board.INNER, p.pos)),
                "${p.name} kilépett a külső körbe.", random
            )
        }
    }

    /** Belépés a KUPA mezőről. A dobás maradéka elvész, a következő körben indul bentről. */
    fun enterGold(game: Game): Game {
        check(game.canEnterGold)
        val move = Move((game.move?.seq ?: 0) + 1, game.turn, listOf(Board.cell(Board.GOLD, 0)), rolled = false)
        val inside = game.copy(remaining = 0, move = move).jump(Board.GOLD, 0).me { it.copy(goldLaps = 0) }
            .say("${game.current.name} belépett az Aranykörbe!")
        // A küldetéses módban a belépő rögtön Nagydöntőt játszhat
        return if (game.settings.quest) land(inside, Random(0)) else finish(inside)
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
        return g.copy(owners = game.owners + moved)
            .me { it.copy(money = it.money - trade.cash) }
            .change(trade.to) { it.copy(money = it.money + trade.cash) }
            .say("Megvan a csere! ${game.current.name} és $other megegyezett.")
            .unlock()
            .let { champion(it) ?: it }
    }

    /** Klub eladása féláron a banknak, amikor nem futja a fizetésre. */
    fun sell(game: Game, code: String): Game {
        check(game.phase == Phase.SELL && game.owners[code] == game.turn)
        val club = Board.clubs.getValue(code)
        val price = game.value(club) / 2
        val g = game.me { it.copy(money = it.money + price) }
            .copy(owners = game.owners - code, levels = game.levels - code, staff = game.staff - code,
                stars = game.stars - code, tired = game.tired - code, injured = game.injured - code)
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
        // Egy körben két szintet is léphet
        val more = g.unlock().copy(built = true)
        return if (!game.built && !game.freeUpgrade && champion(more) == null && more.upgradable().isNotEmpty()) more
        else next(g)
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
        val g = game.copy(hireClub = null, hireOne = false).unlock()
        champion(g)?.let { return it }
        // A kör rangadója után a következő kör jön
        if (g.clash != null) return onward(g.copy(derbyDone = true))
        return when {
            g.spin -> spinWheel(g.copy(spin = false))
            g.crazy == Crazy.DERBI && !g.derbyDone && g.clubsOf(g.turn).isNotEmpty() && g.rivals().isNotEmpty() ->
                g.copy(phase = Phase.DERBY, derbyDone = true)
            isWindow(g.round) && !g.windowDone && g.canSign ->
                g.copy(phase = Phase.TRANSFER, hireOne = true, windowDone = true)
            g.upgradable().isNotEmpty() -> g.copy(phase = Phase.UPGRADE)
            else -> next(g)
        }
    }

    /** Akinek megvan a belépője, annak végleg megnyílik a belső kör. */
    private fun Game.unlock(): Game {
        val ready = players.indices.filter {
            !players[it].unlocked && clubsOf(it).size >= ENTRY_CLUBS && levelsOf(it) >= ENTRY_LEVELS
        }
        val golden = players.indices.filter {
            !players[it].goldOpen && innerClubsOf(it) >= goldClubs(players.size) && arenasOf(it) >= GOLD_ARENAS
        }
        val first = ready.fold(this) { g, i ->
            g.change(i) { it.copy(unlocked = true) }.say("Megnyílt a középső kör neki: ${players[i].name}!")
        }
        val open = golden.fold(first) { g, i ->
            g.change(i) { it.copy(goldOpen = true) }.say("Megnyílt az Aranykör neki: ${players[i].name}!")
        }
        val close = players.indices.filter { !players[it].near && open.tasksDone(it) in NEAR until 4 }
        return close.fold(open) { g, i ->
            g.change(i) { it.copy(near = true) }.say("Valaki közel jár a küldetéséhez!")
        }
    }

    private fun next(game: Game): Game {
        var g = game.unlock().copy(due = null, trade = null, freeUpgrade = false, built = false, spin = false, derbyDone = false)
        champion(g)?.let { return it }
        if (g.again) return g.copy(phase = Phase.ROLL, again = false).say("${g.current.name} újra jön!")
        return onward(g.copy(traded = false))
    }

    /** A következő játékos jön; a kör végén előbb a kör rangadója. */
    private fun onward(game: Game): Game {
        var g = game
        while (true) {
            val last = (g.turn + 1) % g.players.size == g.starter(g.round)
            if (last && g.settings.quest && g.clash == null && g.round % CLASH_EVERY == 0) startClash(g)?.let { return it }
            g = g.copy(clash = null, derbyDone = false, windowDone = false)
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
            if (last && g.round % NAMING_EVERY == 0) g = naming(g)
            if (last && g.round % CATCH_UP_EVERY == 0) {
                val behind = g.ranking().last()
                g = g.change(behind) { it.copy(money = it.money + million(CATCH_UP)) }
                    .say("Felzárkóztatás: ${g.players[behind].name} +$CATCH_UP M.")
            }
            if (last && g.round % SEASON == 0 && !g.settings.quest) g = closeSeason(g)
            g = g.copy(phase = Phase.ROLL, turn = if (last) g.starter(round) else (g.turn + 1) % g.players.size, round = round)
            if (last) {
                val crazy = if (round % CRAZY_EVERY == 0) Crazy.entries.random(g.luck()) else null
                g = g.copy(crazy = crazy)
                if (crazy != null) g = g.say("Őrült kör! ${crazy.title}: ${crazy.text}.")
            }
            if (!g.current.missesTurn) return g
            g = g.me { it.copy(missesTurn = false) }.say("${g.current.name} lekéste a buszt, kimarad.")
        }
    }

    /** Névadó szponzor: minden Focitemplom a klub árát fizeti a gazdájának. */
    private fun naming(game: Game): Game = game.players.indices.fold(game) { g, i ->
        val sum = g.templesOf(i).sumOf { million(it.group!!.price) * (if (g.level(it.code) >= CITY) 2 else 1) }
        if (sum == 0) g
        else g.change(i) { it.copy(money = it.money + sum) }.say("Névadó szponzor: ${g.players[i].name} +${money(sum)}.")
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
                        tickets = p.stats.tickets + paid, bestTicket = maxOf(p.stats.bestTicket, paid)
                    )
                )
                else -> p
            }
        }
        val income = if (to == null) g.income else g.field.code.let { g.income + (it to (g.income[it] ?: 0) + paid) }
        return finish(
            g.copy(players = players, income = income)
                .say("$reason, ${money(paid)}" + (if (to != null) " → ${players[to].name}." else "."))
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
            Phase.VAR -> if (wantsVar(game, level, random)) Rules.useVar(game, random)
            else Rules.passVar(game, random)
            Phase.TRANSFER -> {
                val limit = when (level) {
                    BotLevel.EASY -> 60
                    BotLevel.MEDIUM -> 40
                    BotLevel.HARD -> 25
                }.let { if (level != BotLevel.EASY && unfinished(game) in staffMissions || quest) 10 else it }
                // Sztárt a legerősebb arénás klubjához hoz, ha marad mellette pénze
                val wantsStar = quest && open(game, game.turn).any { it.kind == Kind.STARS || it.kind == Kind.STAR_WINS }
                val reserve = million(if (wantsStar) 20 else 120)
                if (level != BotLevel.EASY) game.starable().filter { it.code !in game.stars && money - game.starCost(it) >= reserve }
                    .maxByOrNull { (if (wantsStar) -it.group!!.price else game.basePower(it)) + (if (quest && favourite(game, game.turn, it)) 100 else 0) }
                    ?.let { return Rules.signStar(game, it.code, if (random.nextInt(3) == 0) LEADER else SCORER) }
                // A legerősebb, még nem teljes keretű klubot erősíti
                val club = game.hireable()
                    .maxByOrNull { game.power(it) + (if (quest && favourite(game, game.turn, it)) 20 else 0) }
                if (club == null || money < million(limit)) Rules.done(game)
                else Rules.hire(game, club.code, staffNames.indices.first { it !in game.staffOf(club.code) })
            }
            Phase.DERBY -> {
                val by = game.challenger
                val clubs = game.derbyClubs(by)
                val own = if (level == BotLevel.EASY) clubs.random(random)
                else clubs.maxBy { game.power(it) + (if (quest && favourite(game, by, it)) 20 else 0) }
                val rival = if (level == BotLevel.HARD) {
                    game.rivals().minBy { i -> game.derbyClubs(i).maxOf { game.power(it) } }
                } else game.rivals().random(random)
                Rules.challenge(game, own.code, rival)
            }
            Phase.DERBY_REPLY -> {
                val rival = game.actor
                val clubs = game.derbyClubs(rival)
                val club = if (level == BotLevel.EASY) clubs.random(random)
                else clubs.maxBy { game.power(it) + (if (quest && favourite(game, rival, it)) 20 else 0) }
                Rules.reply(game, club.code, random)
            }
            Phase.SELL -> Rules.sell(game, game.clubsOf(game.turn).minBy { game.value(it) }.code)
            Phase.TRADE_REPLY -> Rules.answer(game, likes(game, level))
            Phase.PICK -> Rules.walkTo(game, bestWalk(game), random)
            Phase.TROPHY -> if (money >= million(if (quest) TROPHY_PRICE else TROPHY_PRICE + 30)) Rules.buyTrophy(game) else Rules.pass(game, random)
            Phase.GRAND -> Rules.grand(
                game, game.rivals().minBy { game.derbyPower(game.strongest(it)!!, it) }, random,
                game.clubsOf(game.turn).maxBy {
                    game.power(it) + (if (quest && open(game, game.turn).any { t -> (t.kind == Kind.FINAL || t.kind == Kind.PLAYED) && t.clubs != null && t.fits(it) }) 20 else 0)
                }.code
            )
            Phase.BUY -> {
                val left = money - game.price(game.field)
                val buys = when (level) {
                    BotLevel.EASY -> game.current.seen % 2 == 0
                    BotLevel.MEDIUM -> left >= million(20)
                    // A legolcsóbbakat csak akkor veszi meg, ha marad pénze a drágábbakra
                    BotLevel.HARD -> left >= million(if (game.field.group == Group.HAZAI) 30 else 10)
                } || (level != BotLevel.EASY && left >= million(5) && (helpsMission(game) || (quest && needs(game, game.turn, game.field))))
                if (buys) Rules.buy(game) else Rules.pass(game, random)
            }
            Phase.PROMOTE -> if (quest) {
                if (pull(game, random) != Board.OUTER) Rules.promote(game, random) else Rules.pass(game, random)
            } else {
                val limit = when (level) {
                    BotLevel.EASY -> 80
                    BotLevel.MEDIUM -> 50
                    BotLevel.HARD -> 35
                }.let { if (level != BotLevel.EASY && unfinished(game) in innerMissions) 25 else it }
                val stays = level != BotLevel.EASY && missesOuterGroup(game)
                if (money >= million(limit) && !stays) Rules.promote(game, random) else Rules.pass(game, random)
            }
            Phase.LEAVE -> if (quest) {
                val to = pull(game, random)
                when {
                    game.canEnterGold && to == Board.GOLD -> Rules.enterGold(game)
                    game.current.ring > to -> Rules.leave(game, random)
                    else -> Rules.pass(game, random)
                }
            } else if (game.canEnterGold && money >= million(100) && (level != BotLevel.EASY || random.nextInt(3) == 0)) {
                Rules.enterGold(game)
            } else if (game.current.ring == Board.GOLD) {
                if (money >= million(100)) Rules.pass(game, random) else Rules.leave(game, random)
            } else if (wantsOut(game, level, random)) Rules.leave(game, random) else Rules.pass(game, random)
            Phase.UPGRADE -> {
                val options = game.upgradable()
                val arenas = if (quest) open(game, game.turn).filter { it.kind in setOf(Kind.ARENAS, Kind.FULL, Kind.STARS, Kind.SEATS, Kind.TEMPLES) } else emptyList()
                val wish = if (level == BotLevel.EASY) null else unfinished(game)
                val old = options.filter { c ->
                    money - game.upgradeCost(c) >= million(15) && when (wish) {
                        Mission.ARENA, Mission.MAGNATE -> game.level(c.code) < ARENA
                        Mission.RIVALS -> c.code == "FTC" || c.code == "UTE"
                        else -> false
                    }
                }.maxByOrNull { c -> game.level(c.code) * 100 - c.group!!.price }
                val aim = old ?: options.filter { c -> money - game.upgradeCost(c) >= million(15) && arenas.any { it.fits(c) && (it.kind == Kind.SEATS || it.kind == Kind.TEMPLES || game.level(c.code) < ARENA) } }
                    .maxByOrNull { c -> game.level(c.code) * 100 - c.group!!.price + (if (arenas.any { it.clubs != null && it.fits(c) }) 1000 else 0) }
                val pick = aim ?: when (level) {
                    BotLevel.EASY -> if (random.nextInt(4) == 0) options.random(random) else null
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

    /** A legdrágább megvehető klub, ha nincs, akkor egy biztonságos mező. */
    private fun bestWalk(game: Game): Int {
        val ring = Board.ring(game.current.ring)
        val options = game.walkable()
        if (game.settings.quest) options.firstOrNull { i ->
            val club = ring[i]
            club.group != null && club.code !in game.owners && needs(game, game.turn, club) &&
                game.price(club) + million(10) <= game.current.money
        }?.let { return it }
        return options.filter { i ->
            ring[i].group != null && ring[i].code !in game.owners && game.price(ring[i]) + million(20) <= game.current.money
        }.maxByOrNull { game.price(ring[it]) }
            ?: options.firstOrNull { ring[it].code in setOf("KINCS", "KUPA", "VIP", "SZP") }
            ?: options.first { ring[it].group == null || game.owners[ring[it].code] == game.turn }
    }

    /** Megéri-e a csere annak, aki kapta: a klub értéke mellett a jegyára is számít. */
    private fun likes(game: Game, level: BotLevel): Boolean {
        val trade = checkNotNull(game.trade)
        fun worth(code: String?): Int = code?.let {
            val club = Board.clubs.getValue(it)
            game.value(club) + 2 * game.ticketOf(club)
        } ?: 0
        // Amire a küldetéséhez szüksége van, azt nem adja
        if (level != BotLevel.EASY && trade.want != null && favourite(game, trade.to, Board.clubs.getValue(trade.want))) return false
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

    /** Olyan klub, amelyikkel a küldetése konkrétan számol. */
    private fun favourite(game: Game, player: Int, club: Field): Boolean =
        game.players[player].quest?.tasks.orEmpty().any { it.clubs != null && it.fits(club) } &&
            (game.owners[club.code] != player || game.clubsOf(player).isNotEmpty())

    /** Kell-e még ez a klub a küldetéshez. */
    private fun needs(game: Game, player: Int, club: Field): Boolean {
        val goldWanted = open(game, player).any { it.wantsGold }
        if (goldWanted && !game.players[player].goldOpen && club.code in Board.innerClubs) return true
        return open(game, player).any { task ->
            when (task.kind) {
                Kind.CLUBS, Kind.ARENAS, Kind.FULL -> task.fits(club)
                Kind.SEATS -> capacity(club.code) >= 40_000
                Kind.WINS, Kind.FINAL, Kind.PLAYED -> task.clubs != null && task.fits(club)
                Kind.COLORS -> game.clubsOf(player).none { it.group == club.group }
                Kind.GOLD_MIX, Kind.POWER, Kind.BEST -> club.group == Group.ARANY
                else -> false
            }
        }
    }

    private val Task.wantsGold: Boolean
        get() = kind in setOf(Kind.FINAL, Kind.PLAYED, Kind.TROPHIES, Kind.CUPS, Kind.GOLD_MIX, Kind.COLORS, Kind.POWER, Kind.BEST) ||
            (clubs != null && Board.gold.any { it.group != null && clubs.invoke(it) })

    /** Melyik körben van most dolga a küldetése szerint. */
    private fun pull(game: Game, random: Random): Int {
        val me = game.turn
        val tasks = open(game, me)
        fun free(ring: Int) = Board.ring(ring).any { it.group != null && it.code !in game.owners && needs(game, me, it) }
        val outside = free(Board.OUTER) ||
            tasks.any { it.kind in setOf(Kind.SQUADS, Kind.HIRES, Kind.POWER, Kind.FULL, Kind.STARS) } ||
            tasks.any { it.kind == Kind.WINS && it.clubs != null }
        val gold = tasks.any { it.wantsGold }
        val inside = free(Board.INNER) || (gold && game.current.goldOpen)
        return when {
            gold && game.current.goldOpen && (!outside || random.nextInt(3) > 0) -> Board.GOLD
            inside && (!outside || random.nextBoolean()) -> Board.INNER
            outside -> Board.OUTER
            else -> Board.INNER
        }
    }

    /** Néha ajánlatot tesz egy klubért, ami a küldetéséhez kell. */
    private fun deal(game: Game, random: Random): Trade? {
        if (game.traded || game.round < 5 || random.nextInt(4) != 0) return null
        val clubs = game.owners.filterValues { it != game.turn }.keys.map { Board.clubs.getValue(it) }.filter { club ->
            open(game, game.turn).any { it.clubs != null && it.fits(club) || it.kind == Kind.COLORS && needs(game, game.turn, club) }
        }
        val club = clubs.randomOrNull(random) ?: return null
        val cash = game.value(club) + 2 * game.ticketOf(club) + million(20)
        return Trade(game.owners.getValue(club.code), null, club.code, cash)
            .takeIf { game.canTrade(it) && game.current.money - cash >= million(40) }
    }

    /** Kimegy, ha a küldetése odaköti, vagy ha odakint olcsóbban megússza a jegyeket. */
    private fun wantsOut(game: Game, level: BotLevel, random: Random): Boolean {
        if (level == BotLevel.EASY) return random.nextInt(3) == 0
        val mission = unfinished(game)
        if (mission in outerMissions || missesOuterGroup(game)) return true
        if (mission in innerMissions && mission != Mission.TRAVELLER) return false
        fun danger(ring: Int): Float = Board.ring(ring).sumOf { field ->
            val owner = game.owners[field.code]
            if (owner == null || owner == game.turn) 0 else game.ticketOf(field)
        }.toFloat() / Board.ring(ring).size
        val free = Board.inner.any { it.group != null && it.code !in game.owners }
        return !free && danger(Board.INNER) > danger(Board.OUTER) || danger(Board.INNER) > 2 * danger(Board.OUTER) + 4
    }

    /** A Mindenevőnek előbb a külső kör csoportjaiból kell klub. */
    private fun missesOuterGroup(game: Game): Boolean {
        if (unfinished(game) != Mission.ALLROUND) return false
        val groups = game.clubsOf(game.turn).map { it.group }
        return listOf(Group.HAZAI, Group.NAGY, Group.KIHIVO).any { it !in groups }
    }

    private val outerMissions = setOf(
        Mission.TRAVELLER, Mission.PATRIOT, Mission.RIVALS, Mission.SCOUT, Mission.PRESS, Mission.DERBY, Mission.DREAM
    )
    private val innerMissions = setOf(Mission.TRAVELLER, Mission.STARS, Mission.ALLROUND)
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

    private fun wantsVar(game: Game, level: BotLevel, random: Random): Boolean {
        if (level == BotLevel.EASY) return random.nextInt(3) == 0
        if (game.review?.derby == true) return true
        // Akkor szól közbe, ha az ellenfél jó helyre lépne
        val target = game.target
        val price = target.group?.price ?: return target.code == "KUPA" || target.code == "START"
        return target.code !in game.owners && price >= 15 && game.current.money >= million(price)
    }
}
