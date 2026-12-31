package hu.csalad.golvaros.game

import kotlin.random.Random

/** Egy jelenet lefolyása a 3D-s rangadón; a [code] a rajzolónak szól (assets/rangado.html). */
enum class Play(val code: String) {
    ATTACK("play"), FREE("free"), SOLO("solo"), HEAD("head"), LONG("long"), CHIP("chip"), PENALTY("pen"),
    REBOUND("reb"), SCISSORS("bic"), LINE("line"), YELLOW("card"), RED("red")
}

enum class Weather(val code: String) { CLEAR("tiszta"), RAIN("eső"), SNOW("hó") }

/**
 * Egy levetített jelenet: a [scene] a meccs jelenetének sorszáma, a [start] a rangadó elejétől, a [hit] a jelenet
 * elejétől számít, ekkor dől el, mi lesz belőle. A végén [replays] lassított visszajátszás jön.
 */
data class Shot(
    val scene: Int, val play: Play, val start: Long, val hit: Long, val length: Long, val replays: Int, val joy: Int
)

/**
 * A 3D-s rangadó forgatókönyve a kisorsolt meccsből. Csak a meccstől függ, ezért minden telefonon ugyanaz.
 * A sima rangadó 30–35 másodperc, a nagy meccs (Nagydöntő, Örökrangadó) körülbelül egy perc.
 */
class Show(val match: Match, val big: Boolean, val cup: Boolean = false) {
    val intro: Long = if (big) 11_500 else 3_600
    val weather: Weather
    /** Igaz, ha a film után a játékosok rúgják a tizenegyest. */
    val open: Boolean = match.reel >= 0
    val shots: List<Shot>

    /** Amikor a jelenetek után az ünneplés kezdődik. */
    val finale: Long
    val millis: Long

    init {
        val random = Random(match.seq * 7919L + match.film.sumOf { it.min } * 31L)
        weather = when (random.nextInt(10)) { 0, 1 -> Weather.RAIN; 2 -> Weather.SNOW; else -> Weather.CLEAR }
        val scenes = match.film
        // A döntő gól: amivel a győztes végleg megelőzte a másikat
        val loser = minOf(match.score(true), match.score(false))
        var count = 0
        // Ha tizenegyes dönt, a filmben még nincs döntő gól
        val decisive = if (open) -1 else scenes.indices.first { i ->
            if (scenes[i].goal && scenes[i].home == match.homeWon) count++
            count == loser + 1
        }
        val order = listOf(decisive).filter { it >= 0 } + scenes.indices.filter { it != decisive && scenes[it].goal } +
            scenes.indices.filter { !scenes[it].goal }.shuffled(random)
        val picked = mutableListOf<Int>()
        var room = if (big) 40_500L else 25_300L
        order.forEach { i -> if (picked.size < 6 && lengthOf(scenes[i]) <= room) { picked += i; room -= lengthOf(scenes[i]) } }
        picked.sort()

        // Három egymást követő meccsen más-más sorrendben jönnek a gólfajták
        val goals = (goalPlays.shuffled(Random(match.seq / 3 * 104_729L + 5))).let { l -> List(l.size) { l[(it + match.seq % 3 * 3) % l.size] } }.toMutableList()
        val used = mutableSetOf<Play>()
        fun take(list: List<Play>): Play = (list.firstOrNull { it !in used } ?: list.first()).also { used += it }
        val second = picked.firstOrNull { it != decisive && scenes[it].goal }
        var at = intro
        shots = picked.map { i ->
            val s = scenes[i]
            val play = when (s.beat) {
                Beat.GOAL, Beat.GOLDEN -> if (s.star) take(goals.sortedBy { it !in starPlays }) else take(goals)
                Beat.SAVE -> take(savePlays.shuffled(random))
                Beat.POST -> take(postPlays.shuffled(random))
                Beat.CHANCE -> take(missPlays.shuffled(random))
                Beat.CARD -> if (random.nextInt(4) == 0) Play.RED else Play.YELLOW
            }
            val replays = when { i == decisive -> if (big) 2 else 1; big && i == second -> 1; else -> 0 }
            Shot(i, play, at, hitOf(s), lengthOf(s) + replays * REPLAY, replays, random.nextInt(JOYS)).also { at += it.length }
        }
        finale = at
        val ending = if (open) OPEN_END else if (cup) 8_000L else if (big) 6_500L else 3_400L
        millis = if (open) at + ending else maxOf(at + ending, if (big) 50_000L else 30_000L)
    }

    private fun lengthOf(s: Scene): Long = hitOf(s) + when {
        s.goal -> if (big) 4_600L else 3_100L
        s.beat == Beat.CARD -> if (big) 1_900L else 1_500L
        else -> if (big) 1_800L else 1_500L
    }

    private fun hitOf(s: Scene): Long = when {
        s.goal -> if (big) 3_800L else 3_000L
        s.beat == Beat.CARD -> if (big) 3_300L else 2_600L
        else -> if (big) 3_400L else 2_600L
    }

    companion object {
        const val REPLAY = 2_800L
        /** Ennyi ideig látszik, hogy tizenegyes jön. */
        const val OPEN_END = 2_600L
        /** A gólörömök száma: hasalós és térdelős csúszás, babaringatás, csitítás, társak a nyakában, szaltó, repülő, tánc. */
        const val JOYS = 8
        /** Tizenegyes nincs köztük: azt mindig a játékosok rúgják. */
        private val goalPlays = listOf(
            Play.ATTACK, Play.FREE, Play.SOLO, Play.HEAD, Play.LONG, Play.CHIP, Play.REBOUND, Play.SCISSORS
        )
        private val starPlays = setOf(Play.SCISSORS, Play.FREE, Play.SOLO, Play.LONG)
        private val savePlays = listOf(Play.ATTACK, Play.FREE, Play.HEAD, Play.LONG, Play.SCISSORS)
        private val postPlays = listOf(Play.ATTACK, Play.FREE, Play.LONG, Play.HEAD, Play.SCISSORS)
        private val missPlays = listOf(Play.CHIP, Play.LINE, Play.ATTACK)

        fun of(derby: Derby): Show? = derby.match?.let {
            Show(it, derby.eternal || derby.prize == FINAL_REWARD, derby.prize == FINAL_REWARD)
        }
    }
}

val Scene.goal: Boolean get() = beat == Beat.GOAL || beat == Beat.GOLDEN

/** Egy tizenegyes: a nekifutástól az eredményig; a párbaj utolsó rúgása után ünneplés jön. */
const val KICK_MILLIS = 5_000L
const val WIN_MILLIS = 4_000L

/** A rangadó hossza; a két megjelenítés ugyanaddig tart, hogy a telefonok együtt járjanak. */
val Derby.millis: Long get() = Show.of(this)?.millis ?: 0L

/** A régi rangadó jeleneteinek kezdete; a jelenetek közt szétosztja a különbséget, hogy ugyanaddig tartson. */
fun Derby.classicStart(index: Int): Long {
    val m = match ?: return 0L
    return m.startOf(index) + (millis - m.millis) * index / m.film.size
}
