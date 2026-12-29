package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.random.Random

/** Egy jelenet a rangadón. OFF: a videóbíró visszavonja a csapat utolsó gólját. */
@Serializable
enum class Beat { CHANCE, SAVE, POST, CARD, GOAL, OFF, GOLDEN }

@Serializable
data class Scene(val min: Int, val beat: Beat, val home: Boolean)

/**
 * Egy rangadó teljes lejátszása. A szabályok előre kisorsolják, a telefonok csak eljátsszák,
 * ezért mindenhol ugyanaz a meccs látszik. A [from] előtti jeleneteket már mindenki látta.
 */
@Serializable
data class Match(val seq: Int, val scenes: List<Scene>, val from: Int = 0) {
    fun score(home: Boolean, upTo: Int = scenes.size): Int {
        val own = scenes.take(upTo).filter { it.home == home }.map { it.beat }
        return own.count { it == Beat.GOAL || it == Beat.GOLDEN } - own.count { it == Beat.OFF }
    }

    val homeWon: Boolean get() = score(true) > score(false)
    val golden: Boolean get() = scenes.last().beat == Beat.GOLDEN
    val close: Boolean get() = abs(score(true) - score(false)) == 1

    /** A jelenet kezdete a lejátszás elejétől, ezredmásodpercben. */
    fun startOf(index: Int): Long =
        (if (from == 0) INTRO else 900L) + scenes.subList(from, index).sumOf { millis(it.beat) }

    val millis: Long get() = startOf(scenes.size) + ENDING

    companion object {
        const val INTRO = 3_600L
        const val ENDING = 3_800L

        /** A támadás felépítése a jelenet elején; utána dől el, mi lesz belőle. */
        const val BUILD_UP = 1_500L

        fun millis(beat: Beat): Long = when (beat) {
            Beat.GOAL, Beat.GOLDEN -> 5_400L
            Beat.OFF -> 4_000L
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

        fun play(seq: Int, difference: Int, random: Random): Match {
            val homeWins = random.nextDouble() < chance(difference)
            val golden = random.nextInt(5) == 0
            val (won, lost) = if (golden) listOf(0 to 0, 1 to 1, 1 to 1, 2 to 2).random(random)
            else listOf(1 to 0, 2 to 0, 2 to 1, 2 to 1, 3 to 1, 3 to 2, 4 to 1).random(random)
            val beats = mutableListOf<Pair<Beat, Boolean>>()
            repeat(won) { beats += Beat.GOAL to homeWins }
            repeat(lost) { beats += Beat.GOAL to !homeWins }
            repeat(maxOf(2, 5 - beats.size)) {
                beats += listOf(Beat.CHANCE, Beat.SAVE, Beat.POST, Beat.CARD).random(random) to random.nextBoolean()
            }
            val minutes = (3..89).shuffled(random).take(beats.size).sorted()
            val scenes = beats.shuffled(random).mapIndexed { i, (beat, home) -> Scene(minutes[i], beat, home) }
            return Match(seq, if (golden) scenes + Scene(random.nextInt(91, 116), Beat.GOLDEN, homeWins) else scenes)
        }

        /** Videóbíró: a győztes utolsó gólja nem ér, a döntetlent aranygól dönti el. */
        fun review(match: Match, difference: Int, random: Random): Match {
            val time = match.scenes.last().min.coerceAtLeast(90)
            return Match(
                match.seq + 1,
                match.scenes + Scene(time, Beat.OFF, match.homeWon) +
                    Scene(time + random.nextInt(1, 10), Beat.GOLDEN, random.nextDouble() < chance(difference)),
                from = match.scenes.size
            )
        }
    }
}
