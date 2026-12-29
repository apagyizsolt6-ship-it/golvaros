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
data class Match(val seq: Int, val scenes: List<Scene>) {
    fun score(home: Boolean, upTo: Int = scenes.size): Int {
        val own = scenes.take(upTo).filter { it.home == home }.map { it.beat }
        return own.count { it == Beat.GOAL || it == Beat.GOLDEN }
    }

    val homeWon: Boolean get() = score(true) > score(false)
    val golden: Boolean get() = scenes.last().beat == Beat.GOLDEN

    /** A jelenet kezdete a lejátszás elejétől, ezredmásodpercben. */
    fun startOf(index: Int): Long =
        INTRO + scenes.subList(0, index).sumOf { millis(it.beat) }

    val millis: Long get() = startOf(scenes.size) + ENDING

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

        /** Az aranygól esélye: a Gólvágó csapata legalább 65%, a szektoros aréna csapata legalább 70%. */
        private fun goldenChance(difference: Int, home: Int?, away: Int?, homeFans: Boolean, awayFans: Boolean): Double {
            val base = chance(difference)
            fun edge(star: Int?, fans: Boolean) = if (fans) FANS_CHANCE else if (star == SCORER) GOLDEN_CHANCE else 0.0
            val ours = edge(home, homeFans)
            val theirs = edge(away, awayFans)
            return when {
                ours > theirs -> maxOf(base, ours)
                theirs > ours -> minOf(base, 1 - theirs)
                else -> base
            }
        }

        /** Lőheti-e a sztár: a Gólvágó gyakrabban. */
        private fun byStar(star: Int?, random: Random): Boolean = when (star) {
            SCORER -> random.nextInt(10) < 6
            LEADER -> random.nextInt(10) < 3
            else -> false
        }

        fun play(
            seq: Int, difference: Int, random: Random, homeStar: Int? = null, awayStar: Int? = null,
            homeFans: Boolean = false, awayFans: Boolean = false
        ): Match {
            val golden = random.nextInt(5) == 0
            val homeWins = random.nextDouble() <
                (if (golden) goldenChance(difference, homeStar, awayStar, homeFans, awayFans) else chance(difference))
            val (won, lost) = if (golden) listOf(0 to 0, 1 to 1, 1 to 1, 2 to 2).random(random)
            else listOf(1 to 0, 2 to 0, 2 to 1, 2 to 1, 3 to 1, 3 to 2, 4 to 1).random(random)
            val beats = mutableListOf<Pair<Beat, Boolean>>()
            repeat(won) { beats += Beat.GOAL to homeWins }
            repeat(lost) { beats += Beat.GOAL to !homeWins }
            repeat(maxOf(2, 5 - beats.size)) {
                beats += listOf(Beat.CHANCE, Beat.SAVE, Beat.POST, Beat.CARD).random(random) to random.nextBoolean()
            }
            val minutes = (3..89).shuffled(random).take(beats.size).sorted()
            val scenes = beats.shuffled(random).mapIndexed { i, (beat, home) ->
                Scene(minutes[i], beat, home, beat == Beat.GOAL && byStar(if (home) homeStar else awayStar, random))
            }
            val winner = if (homeWins) homeStar else awayStar
            return Match(
                seq,
                if (golden) scenes + Scene(random.nextInt(91, 116), Beat.GOLDEN, homeWins, winner == SCORER) else scenes
            )
        }
    }
}
