package hu.csalad.golvaros

import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.isMilestone

/** Ennyi ideig tart a kockák gurulása, illetve egy mezőnyi lépés a táblán. */
const val DICE_MILLIS = 800L
const val STEP_MILLIS = 230L

/** A Szerencsekerék pörgése és az eredmény kiírása együtt. */
const val WHEEL_MILLIS = 4_600L
const val WHEEL_STOPS = 3_100L

/** Egy fejlesztés építkezése; a mérföldköveknél hosszabb. */
const val BUILD_MILLIS = 1_900L
const val MILESTONE_MILLIS = 4_200L
fun buildMillis(level: Int): Long = if (isMilestone(level)) MILESTONE_MILLIS else BUILD_MILLIS

/** A kör rangadójának sorsolása: gurulás, majd a kihívó kiírása. */
const val CLASH_MILLIS = 5_200L
const val CLASH_STOPS = 2_000L

/**
 * Mi mikor látszik, amíg a játék az egyik állásból a másikba ér. Ebből dolgozik a képernyő,
 * a gépi játékosok várakozása és a kommentátor is, ezért mindig együtt járnak.
 */
class Timeline(old: Game, new: Game) {
    val move = new.move?.takeIf { it.seq != old.move?.seq }
    val rolled = new.rollSeq != old.rollSeq
    val match = new.derby?.match?.takeIf { new.matchSeq != old.matchSeq }
    val wheel = new.wheel?.takeIf { it.seq != old.wheel?.seq }
    val build = new.build?.takeIf { it.seq != old.build?.seq }
    val clash = new.clash?.takeIf { new.clashSeq != old.clashSeq }

    val diceEnd: Long = if (move?.rolled ?: rolled) DICE_MILLIS else 0L
    val matchStart: Long = diceEnd + (move?.path?.size ?: 0) * STEP_MILLIS + (if (move != null) 300L else 0L)
    val wheelStart: Long = matchStart + (match?.millis ?: 0L)
    val buildStart: Long = wheelStart + (if (wheel != null) WHEEL_MILLIS else 0L)
    val clashStart: Long = buildStart + (build?.let { buildMillis(it.level) } ?: 0L)
    val end: Long = clashStart + (if (clash != null) CLASH_MILLIS else 0L)
}
