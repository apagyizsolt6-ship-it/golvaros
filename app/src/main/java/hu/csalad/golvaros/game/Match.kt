package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.random.Random

/** Egy jelenet a rangadón; a gólt a klub sztárja is lőheti. */
@Serializable
enum class Beat { CHANCE, SAVE, POST, CARD, GOAL, GOLDEN }

@Serializable
data class Scene(val min: Int, val beat: Beat, val home: Boolean, val star: Boolean = false)

/**
 * Egy rangadó teljes lejátszása. A szabályok előre kisorsolják, a telefonok csak eljátsszák,
 * ezért mindenhol ugyanaz a meccs látszik.
 */
@Serializable
data class Match(
    val seq: Int, val scenes: List<Scene>,
    /** Ha a meccset tizenegyes dönti el, ennyi jelenet látszik előtte; különben -1. */
    val reel: Int = -1,
    /** A párbaj végeredménye, hazai és vendég gólok. */
    val pens: List<Int> = emptyList(),
    /** Meccs közbeni tizenegyes a végén: a hazaiak (true) vagy a vendégek kapják. */
    val spot: Boolean? = null
) {
    /** A tizenegyesekig tartó része, amit film mutat. */
    val film: List<Scene> get() = if (reel < 0) scenes else scenes.take(reel)
    val shootout: Boolean get() = pens.isNotEmpty()

    fun score(home: Boolean, upTo: Int = scenes.size): Int {
        val own = scenes.take(upTo).filter { it.home == home }.map { it.beat }
        return own.count { it == Beat.GOAL || it == Beat.GOLDEN }
    }

    val homeWon: Boolean
        get() = (score(true) - score(false)).let { if (it == 0 && shootout) pens[0] > pens[1] else it > 0 }

    /** A jelenet kezdete a lejátszás elejétől, ezredmásodpercben. */
    fun startOf(index: Int): Long =
        INTRO + scenes.subList(0, index).sumOf { millis(it.beat) }

    val millis: Long get() = startOf(film.size) + ENDING

    companion object {
        const val INTRO = 3_600L
        const val ENDING = 3_800L

        /** A támadás felépítése a jelenet elején; utána dől el, mi lesz belőle. */
        const val BUILD_UP = 1_500L

        fun millis(beat: Beat): Long = when (beat) {
            Beat.GOAL, Beat.GOLDEN -> 5_400L
            Beat.CARD -> 2_800L
            else -> 3_600L
        }

        /** A hazai csapat győzelmi esélye az erőkülönbségből. */
        fun chance(difference: Int): Double {
            val better = when (abs(difference)) {
                0 -> 0.5
                1 -> 0.65
                2 -> 0.77
                3 -> 0.87
                else -> 0.93
            }
            return if (difference >= 0) better else 1 - better
        }

        /** Lőheti-e a sztár: a Gólvágó gyakrabban. */
        private fun byStar(star: Int?, random: Random): Boolean = when (star) {
            SCORER -> random.nextInt(10) < 6
            LEADER -> random.nextInt(10) < 3
            else -> false
        }

        fun play(seq: Int, difference: Int, random: Random, homeStar: Int? = null, awayStar: Int? = null): Match {
            // Minden ötödik meccs döntetlen, és néhányban a végén tizenegyest ítél a bíró
            val kind = random.nextInt(20)
            val better = random.nextDouble() < chance(difference)
            val spot = better.takeIf { kind in 4..6 }
            // A tizenegyes előtt vagy döntetlen az állás, vagy épp a rúgó csapat van hátrányban
            val behind = spot != null && random.nextBoolean()
            val leader = if (behind) !better else better
            val (won, lost) = when {
                behind -> listOf(1 to 0, 2 to 1, 2 to 1, 3 to 2)
                kind < 7 -> listOf(0 to 0, 1 to 1, 1 to 1, 2 to 2)
                else -> listOf(1 to 0, 2 to 0, 2 to 1, 2 to 1, 3 to 1, 3 to 2, 4 to 1)
            }.random(random)
            val beats = mutableListOf<Pair<Beat, Boolean>>()
            repeat(won) { beats += Beat.GOAL to leader }
            repeat(lost) { beats += Beat.GOAL to !leader }
            repeat(maxOf(2, 5 - beats.size)) {
                beats += listOf(Beat.CHANCE, Beat.SAVE, Beat.POST, Beat.CARD).random(random) to random.nextBoolean()
            }
            val minutes = (3..88).shuffled(random).take(beats.size).sorted()
            val scenes = beats.shuffled(random).mapIndexed { i, (beat, home) ->
                Scene(minutes[i], beat, home, beat == Beat.GOAL && byStar(if (home) homeStar else awayStar, random))
            }
            return Match(seq, scenes, if (kind < 7) scenes.size else -1, spot = spot)
        }
    }
}
