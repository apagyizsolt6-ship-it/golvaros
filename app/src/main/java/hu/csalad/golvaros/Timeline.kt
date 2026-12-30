package hu.csalad.golvaros

import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.isMilestone
import hu.csalad.golvaros.game.millis

/** Az animációk hossza az egyes tempókban. */
private fun Tempo.pick(full: Long, fast: Long, off: Long): Long = when (this) {
    Tempo.FULL -> full
    Tempo.FAST -> fast
    Tempo.OFF -> off
}

/** Ennyi ideig tart a kockák gurulása, illetve egy mezőnyi lépés a táblán. */
val Tempo.dice: Long get() = pick(1_000, 500, 0)
val Tempo.step: Long get() = pick(260, 130, 0)

/** A Szerencsekerék pörgése, és a kiírt eredménnyel együtt. */
val Tempo.spin: Long get() = pick(3_100, 1_500, 0)
val Tempo.wheel: Long get() = pick(4_800, 2_900, 1_500)

/** A rangadó előtt elsötétül a tábla, és a reflektorok megkeresik a két klubot. */
val Tempo.night: Long get() = pick(2_200, 1_100, 0)

/** A kör rangadójának sorsolása: gurulás, majd a kihívó kiírása. */
val Tempo.clashStops: Long get() = pick(2_000, 1_000, 0)
val Tempo.clash: Long get() = pick(5_200, 3_400, 2_200)

/** Egy fejlesztés építkezése; a mérföldköveknél nagy stadionrajz jön, a többi a táblán épül. */
fun Tempo.build(level: Int): Long = if (isMilestone(level)) pick(4_200, 2_600, 0) else pick(2_600, 1_300, 0)

/**
 * Mi mikor látszik, amíg a játék az egyik állásból a másikba ér. Ebből dolgozik a képernyő,
 * a gépi játékosok várakozása és a kommentátor is, ezért mindig együtt járnak.
 */
class Timeline(old: Game, new: Game) {
    val tempo: Tempo = new.settings.tempo
    val move = new.move?.takeIf { it.seq != old.move?.seq }
    val rolled = new.rollSeq != old.rollSeq
    val derby = new.derby?.takeIf { it.match != null && new.matchSeq != old.matchSeq }
    val match = derby?.match
    val wheel = new.wheel?.takeIf { it.seq != old.wheel?.seq }
    val build = new.build?.takeIf { it.seq != old.build?.seq }
    val clash = new.clash?.takeIf { new.clashSeq != old.clashSeq }

    val diceEnd: Long = if (move?.rolled ?: rolled) tempo.dice else 0L

    /** Amikor a bábu a helyére ér. */
    val landed: Long = diceEnd + (move?.path?.size ?: 0) * tempo.step + (if (move != null) 300L else 0L)
    val matchStart: Long = landed + (if (derby != null) tempo.night else 0L)
    val wheelStart: Long = matchStart + (derby?.millis ?: 0L)
    val buildStart: Long = wheelStart + (if (wheel != null) tempo.wheel else 0L)
    val clashStart: Long = buildStart + (build?.let { tempo.build(it.level) } ?: 0L)
    val end: Long = clashStart + (if (clash != null) tempo.clash else 0L)
}
