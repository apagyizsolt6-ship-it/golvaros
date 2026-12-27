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

const val ROUNDS = 12
const val MAX_LEVEL = 3
val levelNames = listOf("Füves pálya", "Lelátó", "Stadion", "Aréna")
val pawnNames = listOf("Labda", "Kupa", "Csapatbusz", "Hangosbemondó")

@Serializable
enum class BotLevel(val label: String) { EASY("Könnyű"), MEDIUM("Közepes"), HARD("Nehéz") }

@Serializable
enum class Phase { LOBBY, ROLL, BUY, PROMOTE, UPGRADE, OVER }

@Serializable
data class Player(
    val id: String,
    val name: String,
    val pawn: Int,
    /** Üres helyre ültetett gépi játékos szintje; embernél null. */
    val bot: BotLevel? = null,
    /** A játékos kérte, hogy játsszon helyette a gép. */
    val away: Boolean = false,
    val money: Int = million(100),
    val ring: Int = Board.OUTER,
    val pos: Int = 0,
    val loan: Boolean = false,
    /** Hány szabad klubot látott már; a könnyű gép minden másodikat veszi meg. */
    val seen: Int = 0
)

@Serializable
data class Settings(
    val timer: Boolean = true,
    val substitute: Boolean = true,
    val substituteLevel: BotLevel = BotLevel.MEDIUM
)

@Serializable
data class Move(val seq: Int, val player: Int, val path: List<Int>)

@Serializable
data class Game(
    val phase: Phase = Phase.LOBBY,
    val players: List<Player> = emptyList(),
    val owners: Map<String, Int> = emptyMap(),
    val levels: Map<String, Int> = emptyMap(),
    val turn: Int = 0,
    val round: Int = 1,
    val dice: List<Int> = emptyList(),
    val move: Move? = null,
    val log: List<String> = emptyList(),
    val settings: Settings = Settings()
) {
    val current: Player get() = players[turn]
    val field: Field get() = Board.ring(current.ring)[current.pos]
    val playing: Boolean get() = phase != Phase.LOBBY && phase != Phase.OVER

    fun level(code: String): Int = levels[code] ?: 0
    fun clubsOf(player: Int): List<Field> =
        owners.filterValues { it == player }.keys.mapNotNull { Board.clubs[it] }

    /** A klub értéke a fejlesztésekkel együtt. */
    fun value(club: Field): Int = million(club.group!!.price) + level(club.code) * upgradePrice(club)

    fun worth(player: Int): Int {
        val p = players[player]
        return p.money + clubsOf(player).sumOf { value(it) } - (if (p.loan) million(25) else 0)
    }

    /** A játékosok sorszáma a legjobbtól; egyenlőségnél a több klub dönt. */
    fun ranking(): List<Int> = players.indices.sortedWith(
        compareByDescending<Int> { worth(it) }.thenByDescending { clubsOf(it).size }
    )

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
        return game.copy(phase = Phase.ROLL, players = players, turn = 0, round = 1)
            .say("A sorsolás szerint ${players[0].name} kezd.")
    }

    fun roll(game: Game, random: Random): Game {
        check(game.phase == Phase.ROLL)
        val dice = listOf(random.nextInt(1, 7), random.nextInt(1, 7))
        val p = game.current
        val size = Board.ring(p.ring).size
        val raw = p.pos + dice.sum()
        val path = (1..dice.sum()).map { Board.cell(p.ring, (p.pos + it) % size) }
        var g = game.copy(
            dice = dice,
            move = Move((game.move?.seq ?: 0) + 1, game.turn, path)
        ).me { it.copy(pos = raw % size) }
        g = g.say("${p.name} dobott: ${dice[0]} + ${dice[1]} = ${dice.sum()}, ide lépett: ${g.field.name}.")
        if (p.ring == Board.OUTER && raw >= size) {
            g = g.me { it.copy(money = it.money + million(10)) }.say("${p.name} áthaladt a STARTon: +10 M.")
        }
        return land(g, random)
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
                else -> finish(pay(game, owner, ticket(field, game.level(field.code)), field))
            }
        }
        return when (field.code) {
            "SZP" -> {
                val die = random.nextInt(1, 7)
                finish(game.me { it.copy(money = it.money + million(die)) }
                    .say("Szponzor: ${p.name} $die M-t kapott."))
            }
            "KUPA" -> {
                val die = random.nextInt(1, 7)
                finish(game.me { it.copy(money = it.money + million(die * 2)) }
                    .say("Kupaeste: a dobás $die, ${p.name} ${die * 2} M-t kapott."))
            }
            "FEL" -> if (p.money >= million(10)) game.copy(phase = Phase.PROMOTE) else finish(game)
            "KI" -> finish(
                game.jump(Board.OUTER, Board.FEL_POS).say("Kiesés! ${p.name} visszakerült a külső körbe.")
            )
            else -> finish(game)
        }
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
    fun pass(game: Game): Game {
        check(game.phase == Phase.BUY || game.phase == Phase.PROMOTE)
        return finish(game.me { if (game.phase == Phase.BUY) it.copy(seen = it.seen + 1) else it })
    }

    fun promote(game: Game): Game {
        check(game.phase == Phase.PROMOTE && game.current.money >= million(10))
        return finish(
            game.me { it.copy(money = it.money - million(10)) }
                .jump(Board.INNER, 0)
                .say("Feljutás! ${game.current.name} a belső körben folytatja.")
        )
    }

    fun upgrade(game: Game, code: String): Game {
        check(game.phase == Phase.UPGRADE)
        val club = Board.clubs.getValue(code)
        check(game.canUpgrade(club))
        val level = game.level(code) + 1
        return next(
            game.me { it.copy(money = it.money - upgradePrice(club)) }
                .copy(levels = game.levels + (code to level))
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
        if (game.upgradable().isNotEmpty()) game.copy(phase = Phase.UPGRADE) else next(game)

    private fun next(game: Game): Game {
        val last = game.turn == game.players.lastIndex
        val round = if (last) game.round + 1 else game.round
        if (round > ROUNDS) {
            val over = game.copy(phase = Phase.OVER)
            return over.say("Vége! A győztes: ${over.players[over.ranking().first()].name}.")
        }
        return game.copy(phase = Phase.ROLL, turn = if (last) 0 else game.turn + 1, round = round)
    }

    private fun pay(game: Game, to: Int, amount: Int, club: Field): Game {
        var g = game
        val name = game.current.name
        if (g.current.money < amount && !g.current.loan) {
            g = g.me { it.copy(money = it.money + million(20), loan = true) }
                .say("$name 20 M kölcsönt kapott.")
        }
        // Ha a kölcsön sem elég, a legolcsóbb klubok mennek el féláron
        while (g.current.money < amount) {
            val sold = g.clubsOf(g.turn).minByOrNull { g.value(it) } ?: break
            val price = g.value(sold) / 2
            g = g.me { it.copy(money = it.money + price) }
                .copy(owners = g.owners - sold.code, levels = g.levels - sold.code)
                .say("$name eladta: ${sold.name} (${money(price)}).")
        }
        val paid = minOf(g.current.money, amount)
        val players = g.players.mapIndexed { i, p ->
            when (i) {
                g.turn -> p.copy(money = p.money - paid)
                to -> p.copy(money = p.money + paid)
                else -> p
            }
        }
        return g.copy(players = players)
            .say("$name jegyet vett: ${club.name}, ${money(paid)} → ${players[to].name}.")
    }

    private fun Game.me(change: (Player) -> Player): Game =
        copy(players = players.mapIndexed { i, p -> if (i == turn) change(p) else p })

    private fun Game.jump(ring: Int, pos: Int): Game = me { it.copy(ring = ring, pos = pos) }

    private fun Game.say(text: String): Game = copy(log = (log + text).takeLast(30))
}

object Bot {
    /** A gépi játékos egyetlen lépése az aktuális helyzetben. */
    fun step(game: Game, level: BotLevel, random: Random): Game {
        val money = game.current.money
        return when (game.phase) {
            Phase.ROLL -> Rules.roll(game, random)
            Phase.BUY -> {
                val left = money - million(game.field.group!!.price)
                val buys = when (level) {
                    BotLevel.EASY -> game.current.seen % 2 == 0
                    BotLevel.MEDIUM -> left >= million(20)
                    // A legolcsóbbakat csak akkor veszi meg, ha marad pénze a drágábbakra
                    BotLevel.HARD -> left >= million(if (game.field.group == Group.HAZAI) 30 else 10)
                }
                if (buys) Rules.buy(game) else Rules.pass(game)
            }
            Phase.PROMOTE -> {
                val limit = when (level) {
                    BotLevel.EASY -> 80
                    BotLevel.MEDIUM -> 50
                    BotLevel.HARD -> 35
                }
                if (money >= million(limit)) Rules.promote(game) else Rules.pass(game)
            }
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
}
