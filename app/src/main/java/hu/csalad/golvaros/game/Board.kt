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

    /** Az Aranykör Nagydöntő mezője; itt mindenki megáll. */
    const val FINAL_POS = 9

    /** A KUPA mező a középső körben; aki áthalad rajta, pénzt kap. */
    const val CUP_POS = 11

    /**
     * A következő mező a folyamatos útvonalon: egy teljes kör után a [closed] bábu a kör tetejéről
     * a következő kör tetejére lép. Külső kör, középső kör, Aranykör, majd megint a külső.
     */
    fun next(ring: Int, pos: Int, closed: Boolean): Triple<Int, Int, Boolean> {
        if (pos == 0 && closed) return Triple((ring + 1) % 3, 0, false)
        val on = (pos + 1) % ring(ring).size
        return Triple(ring, on, on == 0)
    }

    private fun club(code: String, name: String, group: Group) = Field(code, name, group)
    private fun hir() = Field("HÍR", "Sporthír", info = "Húzol egy eseménykártyát, és rögtön teljesül.")

    private fun sponsor() = Field("SZP", "Szponzor", info = "Dobsz egy kockával, és a dobás ötszörösét kapod millióban.")
    private fun derby() = Field("RNG", "Rangadó", info = "Kihívsz egy játékost egy meccsre. Az erősebb klubnak nagyobb az esélye, a győzelem $DERBY_REWARD milliót ér.")

    private fun transfer() = Field("IGAZ", "Átigazolás", info = "Vehetsz vagy eladhatsz játékost. Egy játékos 3 millió, és +1 erőt ad egy klubodnak. Eladáskor 2 milliót kapsz. Saját klubodra lépve is igazolhatsz oda egyet, az 5., 15., 25. körben pedig mindenki igazolhat egyet.")
    private fun wheel() = Field("KERÉK", "Szerencsekerék", info = "Pörgetsz egyet a Szerencsekeréken.")
    private fun trophy(code: String, name: String) = Field(
        code, name, info = "Trófea: $TROPHY_PRICE millióért megveheted. A végén $TROPHY_WORTH milliót ér, és senki nem veheti el tőled."
    )

    val outer: List<Field> = listOf(
        Field("START", "Kezdőrúgás", info = "Ha áthaladsz rajta vagy rálépsz, 50 milliót kapsz."),
        club("HON", "Honvéd", Group.HAZAI),
        club("KVA", "Kisvárda", Group.HAZAI),
        club("VAS", "Vasas", Group.HAZAI),
        club("DIÓ", "Diósgyőr", Group.HAZAI),
        hir(),
        club("NYI", "Nyíregyháza", Group.HAZAI),
        club("MTK", "MTK", Group.HAZAI),
        club("ZTE", "Zalaegerszeg", Group.HAZAI),
        transfer(),
        club("PAK", "Paks", Group.NAGY),
        club("PUS", "Puskás Akadémia", Group.NAGY),
        sponsor(),
        club("DEB", "Debrecen", Group.NAGY),
        club("ETO", "Győr", Group.NAGY),
        club("VID", "Videoton", Group.NAGY),
        Field("ÉPÍT", "Építőnap", info = "Egy klubodat ingyen fejlesztheted egy szinttel."),
        club("UTE", "Újpest", Group.NAGY),
        club("FTC", "Ferencváros", Group.NAGY),
        club("AJA", "Ajax", Group.KIHIVO),
        club("CEL", "Celtic", Group.KIHIVO),
        wheel(),
        club("FEN", "Fenerbahçe", Group.KIHIVO),
        club("FEY", "Feyenoord", Group.KIHIVO),
        club("BRU", "Club Brugge", Group.KIHIVO),
        hir(),
        club("GAL", "Galatasaray", Group.KIHIVO),
        club("MAR", "Marseille", Group.KIHIVO),
        derby(),
        club("OLY", "Olimpiakosz", Group.KIHIVO),
        club("LYO", "Lyon", Group.KIHIVO),
        club("PSV", "PSV Eindhoven", Group.KIHIVO)
    )

    val inner: List<Field> = listOf(
        transfer(),
        club("ROM", "Roma", Group.AGYU),
        club("BEN", "Benfica", Group.AGYU),
        club("SCP", "Sporting CP", Group.AGYU),
        hir(),
        club("POR", "Porto", Group.AGYU),
        wheel(),
        club("RBL", "RB Leipzig", Group.AGYU),
        club("SGE", "Eintracht Frankfurt", Group.AGYU),
        club("ATH", "Athletic Bilbao", Group.AGYU),
        Field("VIP", "VIP-páholy", info = "Minden klubod után 10 milliót kapsz."),
        Field("KUPA", "Kupaeste", info = "Ha áthaladsz rajta vagy rálépsz, 50 milliót kapsz. Ha itt állsz meg, dobsz is egyet, és a tízszeresét kapod millióban."),
        club("JUV", "Juventus", Group.SZTAR),
        club("MIL", "Milan", Group.SZTAR),
        derby(),
        club("NAP", "Napoli", Group.SZTAR),
        club("TOT", "Tottenham", Group.SZTAR),
        sponsor(),
        club("AVL", "Aston Villa", Group.SZTAR),
        club("NEW", "Newcastle", Group.SZTAR),
        Field("KINCS", "Kincstár", info = "Dobsz egy kockával, és a dobás húszszorosát kapod millióban."),
        club("B04", "Leverkusen", Group.SZTAR)
    )

    val gold: List<Field> = listOf(
        Field("ARANY", "Aranyeső", info = "Dobsz egy kockával, és a dobás harmincszorosát kapod millióban."),
        club("RMA", "Real Madrid", Group.ARANY),
        club("ARS", "Arsenal", Group.ARANY),
        trophy("T1", "Gólvárosi Serleg"),
        club("BAR", "Barcelona", Group.ARANY),
        club("CHE", "Chelsea", Group.ARANY),
        wheel(),
        club("FCB", "Bayern München", Group.ARANY),
        club("BVB", "Borussia Dortmund", Group.ARANY),
        Field("DÖNTŐ", "Nagydöntő", info = "Itt mindenki megáll, akárhányat dobott. Kihívsz valakit, és megmérkőztök $FINAL_REWARD millióért. Az ellenfél a legerősebb klubjával áll ki."),
        club("PSG", "Paris Saint-Germain", Group.ARANY),
        club("ATM", "Atlético Madrid", Group.ARANY),
        club("INT", "Inter", Group.ARANY),
        trophy("T2", "Arany Síp"),
        club("MCI", "Manchester City", Group.ARANY),
        club("MUN", "Manchester United", Group.ARANY),
        Field("ADÓ", "Luxusadó", info = "Befizeted a pénzed tizedét."),
        club("LIV", "Liverpool", Group.ARANY)
    )

    val clubs: Map<String, Field> = (outer + inner + gold).filter { it.group != null }.associateBy { it.code }

    /** A klub mezőjének táblaszintű kódja. */
    fun cellOf(code: String): Int = listOf(OUTER, INNER, GOLD).firstNotNullOf { r ->
        ring(r).indexOfFirst { it.code == code }.takeIf { it >= 0 }?.let { cell(r, it) }
    }

    /** A klubok országa: magyar, holland, skót, török, belga, görög, francia, olasz, portugál, német, spanyol, angol. */
    private val countries: Map<String, List<String>> = mapOf(
        "NL" to listOf("AJA", "FEY", "PSV"), "SCO" to listOf("CEL"), "TR" to listOf("FEN", "GAL"),
        "BE" to listOf("BRU"), "GR" to listOf("OLY"), "FR" to listOf("MAR", "LYO", "PSG"),
        "IT" to listOf("ROM", "JUV", "MIL", "NAP", "INT"), "PT" to listOf("BEN", "SCP", "POR"),
        "DE" to listOf("RBL", "SGE", "B04", "FCB", "BVB"), "ES" to listOf("ATH", "RMA", "BAR", "ATM"),
        "EN" to listOf("TOT", "AVL", "NEW", "ARS", "CHE", "MCI", "MUN", "LIV")
    )
    fun country(code: String): String = countries.entries.firstOrNull { code in it.value }?.key ?: "HU"

    /** Az ősi riválisok párjai; egymás elleni meccsük az Örökrangadó. */
    val rivals: List<Pair<String, String>> = listOf(
        "FTC" to "UTE", "RMA" to "BAR", "MIL" to "INT", "LIV" to "MUN", "ARS" to "TOT",
        "FEN" to "GAL", "AJA" to "FEY", "FCB" to "BVB", "PSG" to "MAR", "BEN" to "SCP"
    )
    fun isEternal(a: String, b: String): Boolean = (a to b) in rivals || (b to a) in rivals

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
    fun radius(cell: Int): Float = if (cell / 100 == GOLD) 19.3f else 21f

    fun xy(cell: Int): Pair<Float, Float> {
        val r = listOf(160.0, 108.0, 65.5)[cell / 100]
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
