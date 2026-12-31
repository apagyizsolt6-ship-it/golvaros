package hu.csalad.golvaros

import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.KICK_MILLIS
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.WIN_MILLIS
import hu.csalad.golvaros.game.Ware
import hu.csalad.golvaros.game.Signing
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

/** Egy fejlesztés építkezése nagy stadionrajzzal; a mérföldkő kicsit tovább tart. */
fun Tempo.build(level: Int): Long = if (isMilestone(level)) pick(4_800, 2_800, 0) else pick(4_000, 2_200, 0)

/** Az igazolás bemutatója: fények, konfetti és a név; edzőnél és tehetségnél rövidebb. */
fun Tempo.show(signing: Signing): Long =
    if (signing.ware == Ware.STAR || signing.kind == 3) pick(3_600, 2_200, 0) else pick(2_600, 1_600, 0)

/** A licit eredménye: sorban kiderül, ki mennyit ajánlott. */
val Tempo.auction: Long get() = pick(8_500, 6_500, 4_500)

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
    /** A legutóbbi tizenegyes; ha ezzel vége a meccsnek, utána ünneplés jön. */
    val kick = new.kick?.takeIf { it.seq != old.kick?.seq && derby == null }
    val won: Boolean = kick != null && new.duel?.over == true
    val signing = new.signing?.takeIf { it.seq != old.signing?.seq }
    val auction = new.auction?.takeIf { !it.open && (old.auction?.seq != it.seq || old.auction.open) }

    val diceEnd: Long = if (move?.rolled ?: rolled) tempo.dice else 0L

    /** Amikor a bábu a helyére ér. */
    val landed: Long = diceEnd + (move?.path?.size ?: 0) * tempo.step + (if (move != null) 300L else 0L)
    val matchStart: Long = landed + (if (derby != null) tempo.night else 0L)
    val kickEnd: Long = matchStart + (derby?.millis ?: 0L) + (if (kick != null) KICK_MILLIS else 0L)
    val wheelStart: Long = kickEnd + (if (won) WIN_MILLIS else 0L)
    val buildStart: Long = wheelStart + (if (wheel != null) tempo.wheel else 0L)
    val clashStart: Long = buildStart + (build?.let { tempo.build(it.level) } ?: 0L)
    val signingStart: Long = clashStart + (if (clash != null) tempo.clash else 0L)
    val auctionStart: Long = signingStart + (signing?.let { tempo.show(it) } ?: 0L)
    val end: Long = auctionStart + (if (auction != null) tempo.auction else 0L)
}
