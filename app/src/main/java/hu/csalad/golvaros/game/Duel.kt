package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Egy pont a kapuban méterben, középről nézve; lövésnél a [p] az erő 0 és 1 között. */
@Serializable
data class Aim(val z: Float, val h: Float, val p: Float = 0f)

/** Egy elvégzett tizenegyes: hová ment a labda, hová vetődött a kapus, és mi lett belőle. */
@Serializable
data class Kick(val seq: Int, val home: Boolean, val ball: Aim, val keeper: Aim, val beat: Beat, val spot: Boolean) {
    val goal: Boolean get() = beat == Beat.GOAL
}

/**
 * A folyamatban lévő rúgás. A [spot] meccs közben megítélt tizenegyes, különben párbaj, amelyben oldalanként
 * [best] rúgás van, utána hirtelen halál. A két játékos egyszerre dönt: a [shot] a lövőé, a [dive] a kapusé.
 */
@Serializable
data class Duel(
    val spot: Boolean, val home: Boolean, val best: Int = 3, val kicks: List<Kick> = emptyList(),
    val shot: Aim? = null, val dive: Aim? = null, val over: Boolean = false
) {
    fun goals(home: Boolean): Int = kicks.count { it.home == home && it.goal }
    fun taken(home: Boolean): Int = kicks.count { it.home == home }

    /** Eldőlt-e már: a rendes rúgásoknál akkor, ha a másik már nem érheti utol. */
    val decided: Boolean
        get() {
            val a = goals(true)
            val b = goals(false)
            val x = taken(true)
            val y = taken(false)
            return if (x <= best && y <= best) a > b + (best - y) || b > a + (best - x) else x == y && a != b
        }
    val sudden: Boolean get() = !spot && taken(true) >= best && taken(false) >= best
}

/** Ennyi idő van célozni; utána a gép rúg vagy véd a játékos helyett. */
const val AIM_SECONDS = 10

object Kicker {
    /** A lövés szórása méterben: az erős lövés pontatlanabb, a jobb csapaté pontosabb. */
    fun spread(p: Float, edge: Float): Float = (0.22f + 0.42f * p * p + (if (p > 0.84f) (p - 0.84f) * 4 else 0f)) * (1 - 0.25f * edge)

    /** Meddig ér el a kapus méterben; az erős lövésre kevesebb ideje van. */
    fun reach(p: Float, edge: Float): Float = (1.3f - 0.32f * p) * (1 + 0.16f * edge)

    fun kick(seq: Int, home: Boolean, spot: Boolean, shot: Aim, dive: Aim, shooter: Float, keeper: Float, random: Random): Kick {
        val p = shot.p.coerceIn(0f, 1f)
        val angle = random.nextFloat() * 2 * PI.toFloat()
        val off = sqrt(random.nextFloat()) * spread(p, shooter)
        var z = shot.z.coerceIn(-4.1f, 4.1f) + cos(angle) * off
        var h = (shot.h.coerceIn(0.12f, 3f) + sin(angle) * off).coerceAtLeast(0.12f)
        var kz = dive.z.coerceIn(-3.3f, 3.3f)
        var kh = dive.h.coerceIn(0.35f, 2.15f)
        val side = abs(abs(z) - 3.66f) < 0.1f && h < 2.5f
        val bar = abs(h - 2.44f) < 0.1f && abs(z) < 3.7f
        val beat = when {
            side || bar -> Beat.POST
            abs(z) > 3.66f || h > 2.44f -> Beat.CHANCE
            hypot(z - kz, h - kh) < reach(p, keeper) -> Beat.SAVE
            else -> Beat.GOAL
        }
        if (side) z = sign(z) * 3.66f else if (bar) h = 2.44f
        if (beat == Beat.SAVE) { kz = z; kh = h.coerceIn(0.35f, 2.3f) }
        return Kick(seq, home, Aim(z, h, p), Aim(kz, kh), beat, spot)
    }

    /** Ahová a gép céloz vagy vetődik: többnyire oldalra, néha középre. */
    fun guess(random: Random): Aim = random.nextFloat().let { c ->
        val p = 0.3f + random.nextFloat() * 0.5f
        if (c < 0.16f) Aim((random.nextFloat() - 0.5f) * 1.2f, 0.4f + random.nextFloat() * 1.4f, p)
        else Aim((if (c < 0.58f) -1 else 1) * (1.9f + random.nextFloat() * 1.3f), 0.3f + random.nextFloat() * 1.7f, p)
    }
}
