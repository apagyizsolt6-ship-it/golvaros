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
    SZTAR("Sztárklubok", 20, 6, 5),
    ARANY("Aranyklubok", 40, 12, 6)
}

/** A klubok színe a táblán; egy színből legfeljebb négy klub van, és mind ugyanazon a körön. */
enum class Hue(val label: String, val argb: Long) {
    PIROS("piros", 0xFFD9382B),
    NARANCS("narancs", 0xFFE06A00),
    ZOLD("zöld", 0xFF1F8A45),
    LIME("lime", 0xFF7FA300),
    KEK("kék", 0xFF1F62C8),
    TURKIZ("türkiz", 0xFF0B9A92),
    EZUST("ezüst", 0xFF7D8896),
    LILA("lila", 0xFF6B3BC8),
    ROZSA("rózsaszín", 0xFFD62F86),
    SARGA("sárga", 0xFFC79600),
    BARNA("barna", 0xFF7A4A24),
    BORDO("arany-bordó", 0xFF7A1530),
    SOTETKEK("arany-kék", 0xFF1C3C78),
    FEKETE("arany-fekete", 0xFF4A3A14)
}

/** A három kör neve. */
val ringNames = listOf("külső", "középső", "arany")

data class Field(val code: String, val name: String, val group: Group? = null, val info: String = "", val hue: Hue? = null)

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

    private fun club(code: String, name: String, group: Group, hue: Hue) = Field(code, name, group, hue = hue)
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
        club("HON", "Honvéd", Group.HAZAI, Hue.PIROS),
        club("KVA", "Kisvárda", Group.HAZAI, Hue.PIROS),
        club("VAS", "Vasas", Group.HAZAI, Hue.PIROS),
        club("DIÓ", "Diósgyőr", Group.HAZAI, Hue.PIROS),
        hir(),
        club("NYI", "Nyíregyháza", Group.HAZAI, Hue.NARANCS),
        club("MTK", "MTK", Group.HAZAI, Hue.NARANCS),
        club("ZTE", "Zalaegerszeg", Group.HAZAI, Hue.NARANCS),
        transfer(),
        club("PAK", "Paks", Group.NAGY, Hue.ZOLD),
        club("PUS", "Puskás Akadémia", Group.NAGY, Hue.ZOLD),
        sponsor(),
        club("DEB", "Debrecen", Group.NAGY, Hue.ZOLD),
        club("ETO", "Győr", Group.NAGY, Hue.ZOLD),
        club("VID", "Videoton", Group.NAGY, Hue.LIME),
        Field("ÉPÍT", "Építőnap", info = "Egy klubodat ingyen fejlesztheted egy szinttel."),
        club("UTE", "Újpest", Group.NAGY, Hue.LIME),
        club("FTC", "Ferencváros", Group.NAGY, Hue.LIME),
        club("AJA", "Ajax", Group.KIHIVO, Hue.KEK),
        club("CEL", "Celtic", Group.KIHIVO, Hue.KEK),
        wheel(),
        club("FEN", "Fenerbahçe", Group.KIHIVO, Hue.KEK),
        club("FEY", "Feyenoord", Group.KIHIVO, Hue.KEK),
        club("BRU", "Club Brugge", Group.KIHIVO, Hue.TURKIZ),
        hir(),
        club("GAL", "Galatasaray", Group.KIHIVO, Hue.TURKIZ),
        club("MAR", "Marseille", Group.KIHIVO, Hue.TURKIZ),
        derby(),
        club("OLY", "Olimpiakosz", Group.KIHIVO, Hue.EZUST),
        club("LYO", "Lyon", Group.KIHIVO, Hue.EZUST),
        club("PSV", "PSV Eindhoven", Group.KIHIVO, Hue.EZUST)
    )

    val inner: List<Field> = listOf(
        transfer(),
        club("ROM", "Roma", Group.AGYU, Hue.LILA),
        club("BEN", "Benfica", Group.AGYU, Hue.LILA),
        club("SCP", "Sporting CP", Group.AGYU, Hue.LILA),
        hir(),
        club("POR", "Porto", Group.AGYU, Hue.LILA),
        wheel(),
        club("RBL", "RB Leipzig", Group.AGYU, Hue.ROZSA),
        club("SGE", "Eintracht Frankfurt", Group.AGYU, Hue.ROZSA),
        club("ATH", "Athletic Bilbao", Group.AGYU, Hue.ROZSA),
        Field("VIP", "VIP-páholy", info = "Minden klubod után 10 milliót kapsz."),
        Field("KUPA", "Kupaeste", info = "Ha áthaladsz rajta vagy rálépsz, 50 milliót kapsz. Ha itt állsz meg, dobsz is egyet, és a tízszeresét kapod millióban."),
        club("JUV", "Juventus", Group.SZTAR, Hue.SARGA),
        club("MIL", "Milan", Group.SZTAR, Hue.SARGA),
        derby(),
        club("NAP", "Napoli", Group.SZTAR, Hue.SARGA),
        club("TOT", "Tottenham", Group.SZTAR, Hue.SARGA),
        sponsor(),
        club("AVL", "Aston Villa", Group.SZTAR, Hue.BARNA),
        club("NEW", "Newcastle", Group.SZTAR, Hue.BARNA),
        Field("KINCS", "Kincstár", info = "Dobsz egy kockával, és a dobás húszszorosát kapod millióban."),
        club("B04", "Leverkusen", Group.SZTAR, Hue.BARNA)
    )

    val gold: List<Field> = listOf(
        Field("ARANY", "Aranyeső", info = "Dobsz egy kockával, és a dobás harmincszorosát kapod millióban."),
        club("RMA", "Real Madrid", Group.ARANY, Hue.BORDO),
        club("ARS", "Arsenal", Group.ARANY, Hue.BORDO),
        trophy("T1", "Gólvárosi Serleg"),
        club("BAR", "Barcelona", Group.ARANY, Hue.BORDO),
        club("CHE", "Chelsea", Group.ARANY, Hue.BORDO),
        wheel(),
        club("FCB", "Bayern München", Group.ARANY, Hue.SOTETKEK),
        club("BVB", "Borussia Dortmund", Group.ARANY, Hue.SOTETKEK),
        Field("DÖNTŐ", "Nagydöntő", info = "Itt mindenki megáll, akárhányat dobott. Kihívsz valakit, és megmérkőztök $FINAL_REWARD millióért. Az ellenfél a legerősebb klubjával áll ki."),
        club("PSG", "Paris Saint-Germain", Group.ARANY, Hue.SOTETKEK),
        club("ATM", "Atlético Madrid", Group.ARANY, Hue.SOTETKEK),
        club("INT", "Inter", Group.ARANY, Hue.FEKETE),
        trophy("T2", "Arany Síp"),
        club("MCI", "Manchester City", Group.ARANY, Hue.FEKETE),
        club("MUN", "Manchester United", Group.ARANY, Hue.FEKETE),
        Field("ADÓ", "Luxusadó", info = "Befizeted a pénzed tizedét."),
        club("LIV", "Liverpool", Group.ARANY, Hue.FEKETE)
    )

    val clubs: Map<String, Field> = (outer + inner + gold).filter { it.group != null }.associateBy { it.code }

    /** A klub mezőjének táblaszintű kódja. */
    fun cellOf(code: String): Int = listOf(OUTER, INNER, GOLD).firstNotNullOf { r ->
        ring(r).indexOfFirst { it.code == code }.takeIf { it >= 0 }?.let { cell(r, it) }
    }

    /** Melyik körön van a klub. */
    fun ringOf(code: String): Int = rings.getValue(code)
    private val rings: Map<String, Int> = clubs.keys.associateWith { cellOf(it) / 100 }

    /** Az egymás melletti mezőkön álló klubpárok. */
    val pairs: List<Pair<String, String>> = listOf(outer, inner, gold).flatMap { it.zipWithNext() }
        .filter { (a, b) -> a.group != null && b.group != null }.map { (a, b) -> a.code to b.code }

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
