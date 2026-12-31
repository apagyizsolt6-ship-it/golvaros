package hu.csalad.golvaros

import hu.csalad.golvaros.game.Beat
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Show
import hu.csalad.golvaros.game.classicStart
import hu.csalad.golvaros.game.Match
import hu.csalad.golvaros.game.Ware

/** A játék hangjai. */
enum class Sound(val file: Int) {
    KOCKA(R.raw.kocka), LEPES(R.raw.lepes), PENZ(R.raw.penz), FIZET(R.raw.fizet), VASARLAS(R.raw.vasarlas), EPIT(R.raw.epit),
    SZTAR(R.raw.sztar), KEREK(R.raw.kerek), ROSSZ(R.raw.rossz), KULDETES(R.raw.kuldetes), RUG(R.raw.rug), KAPUFA(R.raw.kapufa),
    HALO(R.raw.halo), VED(R.raw.ved), GOL(R.raw.gol), JAJ(R.raw.jaj), TAPS(R.raw.taps), SZIV(R.raw.sziv), NYER(R.raw.nyer), SIP(R.raw.sipszo)
}

data class Cue(val at: Long, val sound: Sound, val volume: Float = 1f, val rate: Float = 1f)

/** A tizenegyes képe a rúgás előtt ennyivel kezdődik, és ennyi idő múlva ér oda a labda. */
const val KICK_AT = 1_500L
fun flight(power: Float): Long = (640 - 270 * power).toLong()

/** Melyik hang mikor szól két állás között; ugyanahhoz az órához igazodik, mint a képernyő. */
object Sounds {
    fun script(old: Game, new: Game, solid: Boolean, me: Int): List<Cue> {
        if (old.players.size != new.players.size || old.phase == Phase.LOBBY) return emptyList()
        val time = Timeline(old, new)
        val cues = mutableListOf<Cue>()
        fun cue(at: Long, sound: Sound, volume: Float = 1f, rate: Float = 1f) { cues += Cue(at, sound, volume, rate) }
        if (time.rolled && time.diceEnd > 0) cue(0, Sound.KOCKA)
        time.move?.path?.indices?.forEach { if (time.tempo.step > 0) cue(time.diceEnd + it * time.tempo.step, Sound.LEPES, 0.5f, 1f + it % 6 * 0.04f) }
        // A saját pénzem mozgása; meccs és kerék után akkor szól, amikor már kiderült
        if (me in new.players.indices) {
            val change = new.players[me].money - old.players[me].money
            val at = if (time.wheel != null) time.wheelStart + time.tempo.spin else if (time.derby != null || time.kick != null) time.wheelStart else time.landed
            if (change > 0) cue(at, Sound.PENZ, 0.8f) else if (change < 0 && new.owners.size == old.owners.size && time.build == null) cue(at, Sound.FIZET, 0.8f)
            if (new.tasksDone(me) > old.tasksDone(me)) cue(time.end + 200, Sound.KULDETES)
        }
        if (new.owners.size > old.owners.size) cue(time.landed, Sound.VASARLAS)
        time.build?.let { if (time.tempo.build(it.level) > 0) cue(time.buildStart + 200, Sound.EPIT) }
        if (time.wheel != null) cue(time.wheelStart, Sound.KEREK)
        time.signing?.let { cue(time.signingStart, if (it.ware == Ware.STAR || it.kind == 3) Sound.SZTAR else Sound.VASARLAS) }
        if (time.auction != null) cue(time.auctionStart + time.tempo.auction * 3 / 4, Sound.SZTAR)
        if (new.card != null && old.card != new.card && new.card.name in setOf("BEAZAS", "BUSZ", "SERULES")) cue(time.landed + 200, Sound.ROSSZ)
        time.derby?.let { d ->
            val match = d.match ?: return@let
            // A 3D-s lap a sípszót és a rúgásokat maga szólaltatja meg
            if (!solid) cue(time.matchStart + 200, Sound.SIP, 0.6f)
            if (solid) Show.of(d)?.shots?.forEach { shot -> beat(cues, time.matchStart + shot.start + shot.hit, match.film[shot.scene].beat, kicked = true) }
            else match.film.forEachIndexed { i, s -> beat(cues, time.matchStart + d.classicStart(i) + Match.BUILD_UP, s.beat) }
            if (match.reel < 0) cue(time.wheelStart - 3_000, Sound.TAPS, 0.8f)
        }
        time.kick?.let {
            cue(time.landed, Sound.SIP, 0.6f)
            cue(time.landed + KICK_AT, Sound.RUG)
            beat(cues, time.landed + KICK_AT + flight(it.ball.p), it.beat, kicked = true)
            if (time.won) cue(time.kickEnd, Sound.NYER)
        }
        if (new.phase == Phase.OVER && old.phase != Phase.OVER) cue(time.end + 200, Sound.NYER)
        return cues.sortedBy { it.at }
    }

    private fun beat(cues: MutableList<Cue>, at: Long, beat: Beat, kicked: Boolean = false) {
        if (!kicked && beat != Beat.CARD) cues += Cue(at - 350, Sound.RUG, 0.8f)
        when (beat) {
            Beat.GOAL, Beat.GOLDEN -> { cues += Cue(at, Sound.HALO); cues += Cue(at + 80, Sound.GOL, 0.8f) }
            Beat.SAVE -> { cues += Cue(at, Sound.VED); cues += Cue(at + 450, Sound.TAPS, 0.6f) }
            Beat.POST -> { cues += Cue(at, Sound.KAPUFA); cues += Cue(at + 160, Sound.JAJ, 0.7f) }
            Beat.CHANCE -> cues += Cue(at, Sound.JAJ, 0.7f)
            Beat.CARD -> cues += Cue(at, Sound.SIP, 0.6f)
        }
    }
}
