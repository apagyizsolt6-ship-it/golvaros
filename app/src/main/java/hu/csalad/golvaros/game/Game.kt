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
const val LOAN = 50
const val LOAN_BACK = 60

/** Ennyi körönként kap segítséget az utolsó helyezett. */
const val CATCH_UP_EVERY = 10
const val CATCH_UP = 30

/** Ennyi klub és fejlesztés kell a belső körhöz. */
const val ENTRY_CLUBS = 5
const val ENTRY_LEVELS = 5
const val MAX_LEVEL = 3
const val START_MONEY = 500
val levelNames = listOf("Füves pálya", "Lelátó", "Stadion", "Aréna")
val pawnNames = listOf(
    "Labda", "Kupa", "Csapatbusz", "Hangosbemondó", "Síp", "Kesztyű",
    "Mez", "Dob", "Zászló", "Lapok", "Szotyi", "Kabalamaci"
)

/** A választható bábuszínek száma; a színek a képernyő kódjában vannak. */
const val COLOR_COUNT = 16

@Serializable
enum class BotLevel(val label: String) { EASY("Könnyű"), MEDIUM("Közepes"), HARD("Nehéz") }

@Serializable
enum class Phase { LOBBY, ROLL, VAR, BUY, PROMOTE, LEAVE, TRANSFER, DERBY, DERBY_REPLY, SELL, TRADE_REPLY, UPGRADE, OVER }

/** Sporthír-kártyák. */
@Serializable
enum class Card(val title: String, val text: String) {
    TELT_HAZ("Telt ház", "A következő jegybevétel dupla"),
    BEAZAS("Beázott az öltöző", "Fizess 10 milliót"),
    SZTAR("Sztár a lelátón", "Mindenkitől 5 millió jár"),
    BUSZ("Lekésett csapatbusz", "Egy körből kimaradsz"),
    GOL("Utolsó perces gól", "A következő rangadón +2 erő")
}

val staffNames = listOf("Kapus", "Védő", "Csatár")

/** Rangadó: a kihívó és az ellenfél klubja, majd a két dobás. */
@Serializable
data class Derby(
    val club: String,
    val rival: Int,
    val rivalClub: String? = null,
    val die: Int = 0,
    val rivalDie: Int = 0
)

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
    /** Hány kölcsönt vett fel összesen; a [loan] csak az aktuális szezoné. */
    val debts: Int = 0,
    val mission: Mission? = null,
    val stats: Stats = Stats(),
    /** A végén megkapott küldetésjutalom. */
    val bonus: Int = 0,
    /** Az egész játék jegybevétele. */
    val tickets: Int = 0
)

@Serializable
data class Settings(
    val rounds: Int = 30,
    /** Egy vagy két kockával lépnek. */
    val dice: Int = 2,
    val timer: Boolean = true,
    val substitute: Boolean = true,
    val substituteLevel: BotLevel = BotLevel.MEDIUM
)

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
            else -> turn
        }
    val playing: Boolean get() = phase != Phase.LOBBY && phase != Phase.OVER

    fun staffOf(code: String): List<Int> = staff[code].orEmpty()
    fun power(club: Field): Int = club.group!!.power + staffOf(club.code).size
    fun strongest(player: Int): Field? = clubsOf(player).maxByOrNull { power(it) }

    /** Hova lépne a soron lévő játékos az utolsó dobással. */
    val target: Field get() = Board.ring(current.ring).let { it[(current.pos + dice.sum()) % it.size] }

    fun level(code: String): Int = levels[code] ?: 0
    fun clubsOf(player: Int): List<Field> =
        owners.filterValues { it == player }.keys.mapNotNull { Board.clubs[it] }

    /** A klub értéke a fejlesztésekkel együtt. */
    fun value(club: Field): Int = million(club.group!!.price) + level(club.code) * upgradePrice(club)

    fun worth(player: Int): Int {
        val p = players[player]
        return p.money + clubsOf(player).sumOf { value(it) } + p.bonus - debt(player)
    }

    fun debt(player: Int): Int = million(LOAN_BACK) * maxOf(players[player].debts, if (players[player].loan) 1 else 0)
    fun clubsWorth(player: Int): Int = clubsOf(player).sumOf { million(it.group!!.price) }
    fun upgradesWorth(player: Int): Int = clubsOf(player).sumOf { value(it) } - clubsWorth(player)

    /** Egy mondat arról, mi döntött a győztes és a második között. */
    fun winReason(): String {
        val (first, second) = ranking()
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
            Triple("a megmaradt pénz döntött", players[first].money, players[second].money),
            Triple("a titkos küldetés döntött", players[first].bonus, players[second].bonus),
            Triple("a kölcsön döntött", -debt(first), -debt(second))
        )
        val (what, x, y) = parts.maxBy { it.second - it.third }
        return "Főleg $what: $a ${money(x)}, $b ${money(y)}."
    }

    /** A játékosok sorszáma a legjobbtól; egyenlőségnél a több klub dönt. */
    fun ranking(): List<Int> = players.indices.sortedWith(
        compareByDescending<Int> { worth(it) }.thenByDescending { clubsOf(it).size }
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
    fun rivals(): List<Int> = players.indices.filter { it != turn && clubsOf(it).isNotEmpty() }

    fun derbyPower(club: Field, player: Int): Int = power(club) + (if (players[player].derbyBonus) 2 else 0)

    /** Van-e kit venni vagy eladni az átigazolásnál. */
    fun canTransfer(): Boolean = clubsOf(turn).any {
        val size = staffOf(it.code).size
        size > 0 || current.money >= million(3)
    }

    fun canUpgrade(club: Field): Boolean =
        owners[club.code] == turn && level(club.code) < MAX_LEVEL && current.money >= upgradePrice(club)

    fun upgradable(): List<Field> = clubsOf(turn).filter { canUpgrade(it) }
}

/** A klub árának a fele, fél millióban: éppen annyi, ahány millió az ára. */
fun upgradePrice(club: Field): Int = club.group!!.price

fun ticket(club: Field, level: Int): Int = million(club.group!!.ticket) shl level

object Rules {
    fun start(game: Game, random: Random): Game {
        require(game.players.size in 2..4)
        val players = game.players.shuffled(random)
        return Mission.deal(game.copy(phase = Phase.ROLL, players = players, turn = 0, round = 1), random)
            .say("A sorsolás szerint ${players[0].name} kezd.")
    }

    fun roll(game: Game, random: Random): Game {
        check(game.phase == Phase.ROLL)
        val dice = List(game.settings.dice) { random.nextInt(1, 7) }
        val rolled = game.copy(
            dice = dice, rollSeq = game.rollSeq + 1, card = null, derby = null, review = null
        )
        // Akinél videóbíró van, az a lépés előtt még közbeszólhat
        val holder = (1 until game.players.size).map { (game.turn + it) % game.players.size }
            .firstOrNull { game.players[it].vars > 0 }
        return if (holder == null) advance(rolled, random)
        else rolled.copy(phase = Phase.VAR, review = Review(holder))
    }

    private fun advance(game: Game, random: Random): Game {
        val p = game.current
        val steps = game.dice.sum()
        val size = Board.ring(p.ring).size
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
        if (raw >= size) {
            val where = if (p.ring == Board.OUTER) "STARTon" else "KUPÁN"
            g = g.me { it.copy(money = it.money + million(LAP_REWARD)) }
                .say("${p.name} áthaladt a $where: +$LAP_REWARD M.")
        }
        return g
    }

    private fun rolledText(dice: List<Int>): String =
        if (dice.size == 1) "${dice[0]}" else "${dice.joinToString(" + ")} = ${dice.sum()}"

    /** Átlépés a kapun: a dobás maradékát már a másik körben lépi le. */
    private fun cross(game: Game, text: String, random: Random): Game {
        val p = game.current
        val ring = if (p.ring == Board.OUTER) Board.INNER else Board.OUTER
        val pos = checkNotNull(Board.gate(p.ring, p.pos))
        val moved = game.jump(ring, pos).say(text)
        return land(walk(moved, game.remaining, rolled = false, through = Board.cell(ring, pos)), random)
    }

    private fun land(game: Game, random: Random): Game {
        val field = game.field
        val p = game.current
        if (field.group != null) {
            val owner = game.owners[field.code]
            return when {
                owner == null && p.money >= million(field.group.price) -> game.copy(phase = Phase.BUY)
                owner == null -> finish(game.say("${p.name} most nem tudja megvenni: ${field.name}."))
                owner == game.turn -> finish(game)
                else -> {
                    val full = game.players[owner].fullHouse
                    val price = ticket(field, game.level(field.code)) * (if (full) 2 else 1)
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
            "VB" -> finish(game.me { it.copy(vars = it.vars + 1) }.say("${p.name} kapott egy videóbírót."))
            "IGAZ" -> if (game.canTransfer()) game.copy(phase = Phase.TRANSFER)
            else finish(game.say("${p.name} most nem tud igazolni."))
            "RNG" -> if (game.clubsOf(game.turn).isNotEmpty() && game.rivals().isNotEmpty()) {
                game.copy(phase = Phase.DERBY)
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
            Card.BEAZAS -> pay(g, million(10), null, "$name kifizette a javítást")
            Card.SZTAR -> {
                val gifts = g.players.mapIndexed { i, p -> if (i == g.turn) 0 else minOf(p.money, million(5)) }
                finish(g.copy(players = g.players.mapIndexed { i, p ->
                    p.copy(money = if (i == g.turn) p.money + gifts.sum() else p.money - gifts[i])
                }))
            }
            Card.BUSZ -> finish(g.me { it.copy(missesTurn = true) })
            Card.GOL -> finish(g.me { it.copy(derbyBonus = true) })
        }
    }

    /** Videóbíró: az ellenfél újra dob. A második dobás már végleges. */
    fun useVar(game: Game, random: Random): Game {
        check(game.phase == Phase.VAR)
        val review = checkNotNull(game.review)
        val name = game.players[review.holder].name
        val g = game.change(review.holder) { it.copy(vars = it.vars - 1) }
            .copy(rollSeq = game.rollSeq + 1)
            .say("Videóbíró! $name újradobat.")
        if (!review.derby) {
            return advance(g.copy(dice = List(g.settings.dice) { random.nextInt(1, 7) }), random)
        }
        val derby = checkNotNull(g.derby)
        // A vesztes kérte, tehát a másik dob újra
        return settle(
            if (review.holder == g.turn) g.copy(derby = derby.copy(rivalDie = random.nextInt(1, 7)))
            else g.copy(derby = derby.copy(die = random.nextInt(1, 7))),
            random, final = true
        )
    }

    fun passVar(game: Game, random: Random): Game {
        check(game.phase == Phase.VAR)
        return if (checkNotNull(game.review).derby) settle(game, random, final = true) else advance(game, random)
    }

    fun hire(game: Game, code: String, role: Int): Game {
        check(game.phase == Phase.TRANSFER && game.owners[code] == game.turn)
        check(game.current.money >= million(3) && role in staffNames.indices && role !in game.staffOf(code))
        return game.me { it.copy(money = it.money - million(3)) }
            .copy(staff = game.staff + (code to game.staffOf(code) + role))
            .stat(game.turn) { it.copy(hired = it.hired + 1) }
            .say("${game.current.name} igazolt: ${staffNames[role]} → ${Board.clubs.getValue(code).name}.")
    }

    fun release(game: Game, code: String, role: Int): Game {
        check(game.phase == Phase.TRANSFER && game.owners[code] == game.turn && role in game.staffOf(code))
        return game.me { it.copy(money = it.money + million(2)) }
            .copy(staff = game.staff + (code to game.staffOf(code) - role))
            .stat(game.turn) { it.copy(hired = it.hired - 1) }
            .say("${game.current.name} eladta: ${staffNames[role]} (${Board.clubs.getValue(code).name}).")
    }

    /** Az igazolás vége, illetve a rangadó kihagyása, ha lejárt az idő. */
    fun done(game: Game): Game {
        check(game.phase == Phase.TRANSFER || game.phase == Phase.DERBY)
        return finish(game)
    }

    fun challenge(game: Game, code: String, rival: Int): Game {
        check(game.phase == Phase.DERBY && game.owners[code] == game.turn && rival in game.rivals())
        return game.copy(phase = Phase.DERBY_REPLY, derby = Derby(code, rival))
            .say("Rangadó! ${game.current.name} (${Board.clubs.getValue(code).name}) kihívta: ${game.players[rival].name}.")
    }

    fun reply(game: Game, code: String, random: Random): Game {
        val derby = checkNotNull(game.derby)
        check(game.phase == Phase.DERBY_REPLY && game.owners[code] == derby.rival)
        return settle(
            game.copy(
                rollSeq = game.rollSeq + 1,
                derby = derby.copy(
                    rivalClub = code, die = random.nextInt(1, 7), rivalDie = random.nextInt(1, 7)
                )
            ),
            random, final = false
        )
    }

    /** Eldönti a rangadót; ha nem végleges, a vesztes még videóbírót kérhet. */
    private fun settle(game: Game, random: Random, final: Boolean): Game {
        var derby = checkNotNull(game.derby)
        val home = Board.clubs.getValue(derby.club)
        val away = Board.clubs.getValue(checkNotNull(derby.rivalClub))
        val homePower = game.derbyPower(home, game.turn)
        val awayPower = game.derbyPower(away, derby.rival)
        while (derby.die + homePower == derby.rivalDie + awayPower) {
            derby = derby.copy(die = random.nextInt(1, 7), rivalDie = random.nextInt(1, 7))
        }
        val homeSum = derby.die + homePower
        val awaySum = derby.rivalDie + awayPower
        val winner = if (homeSum > awaySum) game.turn else derby.rival
        val loser = if (homeSum > awaySum) derby.rival else game.turn
        val g = game.copy(derby = derby, dice = listOf(derby.die, derby.rivalDie), review = null)
        if (!final && g.players[loser].vars > 0) {
            return g.copy(phase = Phase.VAR, review = Review(loser, derby = true))
                .say("${home.name} $homeSum : $awaySum ${away.name}")
        }
        return finish(
            g.change(winner) { it.copy(money = it.money + million(DERBY_REWARD)) }
                .stat(winner) { it.copy(derbyWins = it.derbyWins + 1) }
                .change(g.turn) { it.copy(derbyBonus = false) }
                .change(derby.rival) { it.copy(derbyBonus = false) }
                .say("${home.name} $homeSum : $awaySum ${away.name}. ${g.players[winner].name} nyert, +$DERBY_REWARD M.")
        )
    }

    fun buy(game: Game): Game {
        check(game.phase == Phase.BUY)
        val field = game.field
        val price = million(field.group!!.price)
        check(game.current.money >= price && field.code !in game.owners)
        return finish(
            game.me { it.copy(money = it.money - price, seen = it.seen + 1) }
                .copy(owners = game.owners + (field.code to game.turn))
                .say("${game.current.name} megvette: ${field.name} (${money(price)}).")
        )
    }

    /** A vásárlás vagy a feljutás kihagyása. */
    fun pass(game: Game, random: Random): Game {
        check(game.phase == Phase.BUY || game.phase == Phase.PROMOTE || game.phase == Phase.LEAVE)
        if (game.phase == Phase.BUY) return finish(game.me { it.copy(seen = it.seen + 1) })
        // A kapunál maradva lelépi a dobás maradékát, vagy ha pont itt állt meg, a mező hatása jön
        return land(if (game.remaining > 0) walk(game, game.remaining, rolled = false) else game, random)
    }

    fun promote(game: Game, random: Random): Game {
        check(game.phase == Phase.PROMOTE && game.current.unlocked)
        return cross(
            game.stat(game.turn) { it.copy(inner = it.inner + 1) },
            "Feljutás! ${game.current.name} a belső körben folytatja.", random
        )
    }

    /** Kilépés a belső körből a külsőbe. */
    fun leave(game: Game, random: Random): Game {
        check(game.phase == Phase.LEAVE)
        return cross(game, "${game.current.name} kilépett a külső körbe.", random)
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
    }

    /** Klub eladása féláron a banknak, amikor nem futja a fizetésre. */
    fun sell(game: Game, code: String): Game {
        check(game.phase == Phase.SELL && game.owners[code] == game.turn)
        val club = Board.clubs.getValue(code)
        val price = game.value(club) / 2
        val g = game.me { it.copy(money = it.money + price) }
            .copy(owners = game.owners - code, levels = game.levels - code, staff = game.staff - code)
            .say("${game.current.name} eladta: ${club.name} (${money(price)}).")
        return collect(g)
    }

    fun upgrade(game: Game, code: String): Game {
        check(game.phase == Phase.UPGRADE)
        val club = Board.clubs.getValue(code)
        check(game.canUpgrade(club))
        val level = game.level(code) + 1
        return next(
            game.me { it.copy(money = it.money - upgradePrice(club)) }
                .copy(levels = game.levels + (code to level))
                .stat(game.turn) {
                    it.copy(upgrades = it.upgrades + 1, arenas = it.arenas + (if (level == MAX_LEVEL) 1 else 0))
                }
                .say("${game.current.name} fejlesztett: ${club.name} – ${levelNames[level]}.")
        )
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

    private fun finish(game: Game): Game =
        game.unlock().let { if (it.upgradable().isNotEmpty()) it.copy(phase = Phase.UPGRADE) else next(it) }

    /** Akinek megvan a belépője, annak végleg megnyílik a belső kör. */
    private fun Game.unlock(): Game {
        val ready = players.indices.filter {
            !players[it].unlocked && clubsOf(it).size >= ENTRY_CLUBS && levelsOf(it) >= ENTRY_LEVELS
        }
        return ready.fold(this) { g, i ->
            g.change(i) { it.copy(unlocked = true) }.say("Megnyílt a belső kör neki: ${players[i].name}!")
        }
    }

    private fun next(game: Game): Game {
        var g = game.unlock().copy(traded = false, due = null, trade = null)
        while (true) {
            val last = g.turn == g.players.lastIndex
            val round = if (last) g.round + 1 else g.round
            if (round > g.settings.rounds) {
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
            if (last && g.round % CATCH_UP_EVERY == 0) {
                val behind = g.ranking().last()
                g = g.change(behind) { it.copy(money = it.money + million(CATCH_UP)) }
                    .say("Felzárkóztatás: ${g.players[behind].name} +$CATCH_UP M.")
            }
            if (last && g.round % SEASON == 0) g = closeSeason(g)
            g = g.copy(phase = Phase.ROLL, turn = if (last) 0 else g.turn + 1, round = round)
            if (!g.current.missesTurn) return g
            g = g.me { it.copy(missesTurn = false) }.say("${g.current.name} lekéste a buszt, kimarad.")
        }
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
        return Mission.deal(g, Random(g.rollSeq * 7919 + g.players.sumOf { it.money }))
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
        return when (game.phase) {
            Phase.ROLL -> Rules.roll(game, random)
            Phase.VAR -> if (wantsVar(game, level, random)) Rules.useVar(game, random)
            else Rules.passVar(game, random)
            Phase.TRANSFER -> {
                val limit = when (level) {
                    BotLevel.EASY -> 60
                    BotLevel.MEDIUM -> 40
                    BotLevel.HARD -> 25
                }.let { if (level != BotLevel.EASY && unfinished(game) in staffMissions) 10 else it }
                // A legerősebb, még nem teljes keretű klubot erősíti
                val club = game.clubsOf(game.turn).filter { game.staffOf(it.code).size < staffNames.size }
                    .maxByOrNull { game.power(it) }
                if (club == null || money < million(limit)) Rules.done(game)
                else Rules.hire(game, club.code, staffNames.indices.first { it !in game.staffOf(club.code) })
            }
            Phase.DERBY -> {
                val own = if (level == BotLevel.EASY) game.clubsOf(game.turn).random(random)
                else game.strongest(game.turn)!!
                val rival = if (level == BotLevel.HARD) {
                    game.rivals().minBy { game.derbyPower(game.strongest(it)!!, it) }
                } else game.rivals().random(random)
                Rules.challenge(game, own.code, rival)
            }
            Phase.DERBY_REPLY -> {
                val rival = game.actor
                val club = if (level == BotLevel.EASY) game.clubsOf(rival).random(random) else game.strongest(rival)!!
                Rules.reply(game, club.code, random)
            }
            Phase.SELL -> Rules.sell(game, game.clubsOf(game.turn).minBy { game.value(it) }.code)
            Phase.TRADE_REPLY -> Rules.answer(game, likes(game, level))
            Phase.BUY -> {
                val left = money - million(game.field.group!!.price)
                val buys = when (level) {
                    BotLevel.EASY -> game.current.seen % 2 == 0
                    BotLevel.MEDIUM -> left >= million(20)
                    // A legolcsóbbakat csak akkor veszi meg, ha marad pénze a drágábbakra
                    BotLevel.HARD -> left >= million(if (game.field.group == Group.HAZAI) 30 else 10)
                } || (level != BotLevel.EASY && left >= million(5) && helpsMission(game))
                if (buys) Rules.buy(game) else Rules.pass(game, random)
            }
            Phase.PROMOTE -> {
                val limit = when (level) {
                    BotLevel.EASY -> 80
                    BotLevel.MEDIUM -> 50
                    BotLevel.HARD -> 35
                }.let { if (level != BotLevel.EASY && unfinished(game) in innerMissions) 25 else it }
                val stays = level != BotLevel.EASY && missesOuterGroup(game)
                if (money >= million(limit) && !stays) Rules.promote(game, random) else Rules.pass(game, random)
            }
            Phase.LEAVE -> if (wantsOut(game, level, random)) Rules.leave(game, random) else Rules.pass(game, random)
            Phase.UPGRADE -> {
                val options = game.upgradable()
                val pick = when (level) {
                    BotLevel.EASY -> if (random.nextInt(4) == 0) options.random(random) else null
                    BotLevel.MEDIUM -> options.filter { money - upgradePrice(it) >= million(30) }
                        .maxByOrNull { it.group!!.ticket }
                    // Ahol egy millióért a legtöbbet nő a jegyár
                    BotLevel.HARD -> options.filter { money - upgradePrice(it) >= million(10) }
                        .maxByOrNull { ticket(it, game.level(it.code)).toFloat() / upgradePrice(it) }
                }
                if (pick != null) Rules.upgrade(game, pick.code) else Rules.endTurn(game)
            }
            Phase.LOBBY, Phase.OVER -> game
        }
    }

    /** Megéri-e a csere annak, aki kapta: a klub értéke mellett a jegyára is számít. */
    private fun likes(game: Game, level: BotLevel): Boolean {
        val trade = checkNotNull(game.trade)
        fun worth(code: String?): Int = code?.let {
            val club = Board.clubs.getValue(it)
            game.value(club) + 2 * ticket(club, game.level(it))
        } ?: 0
        val gain = worth(trade.give) + trade.cash - worth(trade.want)
        return gain >= when (level) {
            BotLevel.EASY -> million(-5)
            BotLevel.MEDIUM -> million(5)
            BotLevel.HARD -> million(15)
        }
    }

    /** Kimegy, ha a küldetése odaköti, vagy ha odakint olcsóbban megússza a jegyeket. */
    private fun wantsOut(game: Game, level: BotLevel, random: Random): Boolean {
        if (level == BotLevel.EASY) return random.nextInt(3) == 0
        val mission = unfinished(game)
        if (mission in outerMissions || missesOuterGroup(game)) return true
        if (mission in innerMissions && mission != Mission.TRAVELLER) return false
        fun danger(ring: Int): Float = Board.ring(ring).sumOf { field ->
            val owner = game.owners[field.code]
            if (owner == null || owner == game.turn) 0 else ticket(field, game.level(field.code))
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
            Mission.STARS -> group == Group.SZTAR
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
