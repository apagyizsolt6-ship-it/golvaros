package hu.csalad.golvaros.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A klubok csoportjai; az ár és a jegy millióban értendő. */
enum class Group(val label: String, val price: Int, val ticket: Int, val power: Int) {
    HAZAI("Hazai csapatok", 6, 1, 2),
    NAGY("Hazai nagyok", 8, 2, 2),
    KIHIVO("Kihívók", 10, 3, 3),
    AGYU("Nagyágyúk", 15, 4, 4),
    SZTAR("Sztárklubok", 20, 6, 5)
}

data class Field(val code: String, val name: String, val group: Group? = null, val info: String = "")

object Board {
    const val OUTER = 0
    const val INNER = 1
    const val FEL_POS = 15
    const val KI_POS = 9

    /** A két kört összekötő kapuk: külső és belső mező sorszáma. Mindkét irányba járhatók. */
    val gates: List<Pair<Int, Int>> = listOf(0 to 0, 8 to 5, FEL_POS to KI_POS, 23 to 14)

    /** A kapu másik oldala, vagy null, ha ennél a mezőnél nincs kapu. */
    fun gate(ring: Int, pos: Int): Int? =
        if (ring == OUTER) gates.firstOrNull { it.first == pos }?.second
        else gates.firstOrNull { it.second == pos }?.first

    private fun club(code: String, name: String, group: Group) = Field(code, name, group)
    private fun hir() = Field("HÍR", "Sporthír", info = "Húzol egy eseménykártyát, és rögtön teljesül.")

    val outer: List<Field> = listOf(
        Field("START", "Kezdőrúgás", info = "Ha áthaladsz rajta vagy rálépsz, 50 milliót kapsz."),
        club("HON", "Honvéd", Group.HAZAI),
        club("KVA", "Kisvárda", Group.HAZAI),
        club("VAS", "Vasas", Group.HAZAI),
        hir(),
        club("NYI", "Nyíregyháza", Group.HAZAI),
        club("MTK", "MTK", Group.HAZAI),
        club("ZTE", "Zalaegerszeg", Group.HAZAI),
        Field("IGAZ", "Átigazolás", info = "Vehetsz vagy eladhatsz játékost. Egy játékos 3 millió, és +1 erőt ad egy klubodnak. Eladáskor 2 milliót kapsz."),
        club("PAK", "Paks", Group.NAGY),
        club("PUS", "Puskás Akadémia", Group.NAGY),
        Field("SZP", "Szponzor", info = "Dobsz egy kockával, és a dobás ötszörösét kapod millióban."),
        club("DEB", "Debrecen", Group.NAGY),
        club("ETO", "Győr", Group.NAGY),
        club("UTE", "Újpest", Group.NAGY),
        Field("FEL", "Feljutás", info = "Kapu a belső körbe. A többi kapu a START, az IGAZ és a bal oldali HÍR mezőnél van."),
        club("FTC", "Ferencváros", Group.NAGY),
        club("AJA", "Ajax", Group.KIHIVO),
        club("CEL", "Celtic", Group.KIHIVO),
        Field("VB", "Videóbíró", info = "Kapsz egy videóbírót. Egyszer újradobathatsz vele egy ellenfelet, a táblán vagy rangadón."),
        club("FEN", "Fenerbahçe", Group.KIHIVO),
        club("FEY", "Feyenoord", Group.KIHIVO),
        club("GAL", "Galatasaray", Group.KIHIVO),
        hir(),
        club("BEN", "Benfica", Group.KIHIVO),
        club("MAR", "Marseille", Group.KIHIVO),
        Field("RNG", "Rangadó", info = "Kihívsz egy játékost. Dobás + a klub ereje: a nagyobb összeg nyer, és 30 milliót ér."),
        club("POR", "Porto", Group.KIHIVO),
        club("PSV", "PSV Eindhoven", Group.KIHIVO),
        club("SCP", "Sporting CP", Group.KIHIVO)
    )

    val inner: List<Field> = listOf(
        Field("KUPA", "Kupaeste", info = "Ha áthaladsz rajta vagy rálépsz, 50 milliót kapsz. Ha itt állsz meg, dobsz is egyet, és a tízszeresét kapod millióban."),
        club("ROM", "Roma", Group.AGYU),
        club("NAP", "Napoli", Group.AGYU),
        club("MIL", "Milan", Group.AGYU),
        club("JUV", "Juventus", Group.AGYU),
        club("CHE", "Chelsea", Group.AGYU),
        club("BVB", "Borussia Dortmund", Group.AGYU),
        club("ATM", "Atlético Madrid", Group.AGYU),
        club("MUN", "Manchester United", Group.SZTAR),
        Field("KI", "Kijárat", info = "Kapu a külső körbe. A többi kapu a KUPA, a CHE és a BAR mezőnél van."),
        club("INT", "Inter", Group.SZTAR),
        club("ARS", "Arsenal", Group.SZTAR),
        club("LIV", "Liverpool", Group.SZTAR),
        club("MCI", "Manchester City", Group.SZTAR),
        club("BAR", "Barcelona", Group.SZTAR),
        club("FCB", "Bayern München", Group.SZTAR),
        club("PSG", "Paris Saint-Germain", Group.SZTAR),
        club("RMA", "Real Madrid", Group.SZTAR)
    )

    val clubs: Map<String, Field> = (outer + inner).filter { it.group != null }.associateBy { it.code }

    fun ring(ring: Int): List<Field> = if (ring == OUTER) outer else inner

    /** Egy mező sorszáma az animációhoz: a belső kör 100-tól számozódik. */
    fun cell(ring: Int, pos: Int): Int = ring * 100 + pos

    fun field(cell: Int): Field = ring(cell / 100)[cell % 100]

    // A táblakép mérete és körei, ugyanazzal a számítással, amivel a kép készült
    const val WIDTH = 420f
    const val HEIGHT = 610f
    const val RADIUS = 21.5f

    fun xy(cell: Int): Pair<Float, Float> {
        val r = if (cell < 100) 160.0 else 108.0
        val count = ring(cell / 100).size
        val straight = 230.0
        val top = 190.0
        val bottom = top + straight
        val quarter = PI * r / 2
        var t = (cell % 100) * (2 * straight + 2 * PI * r) / count
        val point: Pair<Double, Double> = run {
            if (t < quarter) return@run Pair(210 + r * sin(t / r), top - r * cos(t / r))
            t -= quarter
            if (t < straight) return@run Pair(210 + r, top + t)
            t -= straight
            if (t < 2 * quarter) return@run Pair(210 + r * cos(t / r), bottom + r * sin(t / r))
            t -= 2 * quarter
            if (t < straight) return@run Pair(210 - r, bottom - t)
            t -= straight
            Pair(210 - r * cos(t / r), top - r * sin(t / r))
        }
        return Pair(point.first.toFloat(), point.second.toFloat())
    }
}
