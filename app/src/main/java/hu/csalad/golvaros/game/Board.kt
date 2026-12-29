package hu.csalad.golvaros.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A klubok csoportjai; az ár és a jegy millióban értendő. */
enum class Group(val label: String, val price: Int, val ticket: Int, val power: Int, val colour: String) {
    HAZAI("Hazai csapatok", 6, 1, 2, "piros"),
    NAGY("Hazai nagyok", 8, 2, 2, "zöld"),
    KIHIVO("Kihívók", 10, 3, 3, "kék"),
    AGYU("Nagyágyúk", 15, 4, 4, "lila"),
    SZTAR("Sztárklubok", 20, 6, 5, "sárga"),
    ARANY("Aranyklubok", 40, 12, 6, "arany")
}

data class Field(val code: String, val name: String, val group: Group? = null, val info: String = "")

object Board {
    const val OUTER = 0
    const val INNER = 1
    const val GOLD = 2

    /** Az Aranykör kijárata, és a mező a középső körben, ahová vezet. */
    const val EXIT_POS = 6
    const val FEL_POS = 15
    const val KI_POS = 9

    /** A két kört összekötő kapuk: külső és belső mező sorszáma. Mindkét irányba járhatók. */
    val gates: List<Pair<Int, Int>> = listOf(0 to 0, 8 to 5, FEL_POS to KI_POS, 23 to 14)

    /** A kapu másik oldala, vagy null, ha ennél a mezőnél nincs kapu. */
    fun gate(ring: Int, pos: Int): Int? =
        when (ring) {
            OUTER -> gates.firstOrNull { it.first == pos }?.second
            INNER -> gates.firstOrNull { it.second == pos }?.first
            else -> null
        }

    private fun club(code: String, name: String, group: Group) = Field(code, name, group)
    private fun hir() = Field("HÍR", "Sporthír", info = "Húzol egy eseménykártyát, és rögtön teljesül.")

    private fun sponsor() = Field("SZP", "Szponzor", info = "Dobsz egy kockával, és a dobás ötszörösét kapod millióban.")
    private fun derby() = Field("RNG", "Rangadó", info = "Kihívsz egy játékost egy meccsre. Az erősebb klubnak nagyobb az esélye, a győzelem $DERBY_REWARD milliót ér.")

    val outer: List<Field> = listOf(
        Field("START", "Kezdőrúgás", info = "Ha áthaladsz rajta vagy rálépsz, 50 milliót kapsz."),
        club("HON", "Honvéd", Group.HAZAI),
        club("KVA", "Kisvárda", Group.HAZAI),
        club("VAS", "Vasas", Group.HAZAI),
        hir(),
        club("NYI", "Nyíregyháza", Group.HAZAI),
        club("MTK", "MTK", Group.HAZAI),
        club("ZTE", "Zalaegerszeg", Group.HAZAI),
        Field("IGAZ", "Átigazolás", info = "Vehetsz vagy eladhatsz játékost. Egy játékos 3 millió, és +1 erőt ad egy klubodnak. Eladáskor 2 milliót kapsz. Saját klubodra lépve is igazolhatsz oda egyet, az 5., 15., 25. körben pedig mindenki igazolhat egyet."),
        club("PAK", "Paks", Group.NAGY),
        club("PUS", "Puskás Akadémia", Group.NAGY),
        sponsor(),
        club("DEB", "Debrecen", Group.NAGY),
        club("ETO", "Győr", Group.NAGY),
        club("UTE", "Újpest", Group.NAGY),
        Field("FEL", "Feljutás", info = "Kapu a középső körbe. A többi kapu a START, az IGAZ és a bal oldali HÍR mezőnél van."),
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
        derby(),
        club("POR", "Porto", Group.KIHIVO),
        club("PSV", "PSV Eindhoven", Group.KIHIVO),
        club("SCP", "Sporting CP", Group.KIHIVO)
    )

    private fun wheel() = Field("KERÉK", "Szerencsekerék", info = "Pörgetsz egyet a Szerencsekeréken.")

    val inner: List<Field> = listOf(
        Field("KUPA", "Kupaeste", info = "Ha áthaladsz rajta vagy rálépsz, 50 milliót kapsz. Ha itt állsz meg, dobsz is egyet, és a tízszeresét kapod millióban. Innen nyílik az Aranykör is."),
        club("ROM", "Roma", Group.AGYU),
        club("NAP", "Napoli", Group.AGYU),
        hir(),
        club("MIL", "Milan", Group.AGYU),
        wheel(),
        club("JUV", "Juventus", Group.AGYU),
        club("CHE", "Chelsea", Group.AGYU),
        Field("VIP", "VIP-páholy", info = "Minden klubod után 10 milliót kapsz."),
        Field("KI", "Kijárat", info = "Kapu a külső körbe. Az Aranykörből is ide érkezel."),
        club("BVB", "Borussia Dortmund", Group.AGYU),
        club("ATM", "Atlético Madrid", Group.AGYU),
        derby(),
        club("INT", "Inter", Group.SZTAR),
        sponsor(),
        club("ARS", "Arsenal", Group.SZTAR),
        Field("KINCS", "Kincstár", info = "Dobsz egy kockával, és a dobás húszszorosát kapod millióban."),
        club("MUN", "Manchester United", Group.SZTAR)
    )

    private fun trophy(code: String, name: String) = Field(
        code, name, info = "Trófea: $TROPHY_PRICE millióért megveheted. A végén $TROPHY_WORTH milliót ér, és senki nem veheti el tőled."
    )

    val gold: List<Field> = listOf(
        Field("DÖNTŐ", "Nagydöntő", info = "Kihívsz valakit, és megmérkőztök $FINAL_REWARD millióért. Az ellenfél a legerősebb klubjával áll ki."),
        club("RMA", "Real Madrid", Group.ARANY),
        trophy("T1", "Gólvárosi Serleg"),
        club("BAR", "Barcelona", Group.ARANY),
        wheel(),
        club("FCB", "Bayern München", Group.ARANY),
        Field("KAPU", "Az Aranykör kapuja", info = "Az első érkezéskor választhatsz: kimész vagy maradsz. Másodszorra mindenképp kikerülsz a középső körbe."),
        club("PSG", "Paris Saint-Germain", Group.ARANY),
        trophy("T2", "Arany Síp"),
        club("MCI", "Manchester City", Group.ARANY),
        Field("ADÓ", "Luxusadó", info = "Befizeted a pénzed tizedét."),
        club("LIV", "Liverpool", Group.ARANY)
    )

    val clubs: Map<String, Field> = (outer + inner + gold).filter { it.group != null }.associateBy { it.code }

    /** A klub mezőjének táblaszintű kódja. */
    fun cellOf(code: String): Int = listOf(OUTER, INNER, GOLD).firstNotNullOf { r ->
        ring(r).indexOfFirst { it.code == code }.takeIf { it >= 0 }?.let { cell(r, it) }
    }

    val innerClubs: Set<String> = inner.filter { it.group != null }.map { it.code }.toSet()
    val trophies: List<Field> = gold.filter { it.code == "T1" || it.code == "T2" }

    fun ring(ring: Int): List<Field> = when (ring) {
        OUTER -> outer
        INNER -> inner
        else -> gold
    }

    /** Egy mező sorszáma az animációhoz: a középső kör 100-tól, az Aranykör 200-tól számozódik. */
    fun cell(ring: Int, pos: Int): Int = ring * 100 + pos

    fun field(cell: Int): Field = ring(cell / 100)[cell % 100]

    // A táblakép mérete és körei, ugyanazzal a számítással, amivel a kép készült
    const val WIDTH = 420f
    const val HEIGHT = 610f
    /** Egy mező sugara; az Aranykör mezői kicsit kisebbek. */
    fun radius(cell: Int): Float = if (cell / 100 == GOLD) 20f else 21.5f

    fun xy(cell: Int): Pair<Float, Float> {
        val r = listOf(160.0, 108.0, 64.0)[cell / 100]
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
