package hu.csalad.golvaros.game

/** A 15 fejlesztési szint, fejezetenként három; egy körben két szintet lehet lépni. */
val levelNames = listOf(
    "Füves pálya", "Lelátó", "Kisstadion", "Stadion", "Szektorok", "Aréna", "Első székek", "Fél lelátó", "Teljes lelátó",
    "VIP-páholyok", "Nyitható tető", "Focitemplom", "Stadionváros", "Fénypalota", "Galaktikus Aréna"
)
val chapterNames = listOf("A kezdetek", "A stadion", "A szurkolók", "A luxus", "A legenda")

/** Tizenegyesnél előny. */
const val SECTORS = 4
/** Innentől igazolható sztár, és ettől számít arénának. */
const val ARENA = 5
/** A tehetség egy körrel hamarabb lép szintet. */
const val FIRST_SEATS = 6
const val HALF_FULL = 7
/** +1 erő. */
const val FULL_SEATS = 8
const val VIP = 9
/** Innentől fizet a névadó szponzor. */
const val ROOF = 10
/** Még +1 erő. */
const val TEMPLE = 11
/** Dupla szponzorpénz. */
const val CITY = 12
const val PALACE = 13
/** Még +1 erő. */
const val GALACTIC = 14
const val MAX_LEVEL = GALACTIC

/** Ennyivel erősebb tizenegyesnél, akinek a szurkolói szektorokból buzdítanak. */
const val FANS_EDGE = 0.4f

/** Ennyi körönként fizet a névadó szponzor a nyitható tetőtől, a klub árát. */
const val NAMING_EVERY = 5

/** Ennyi megkezdett ülőhely ad egy milliót a jegyárhoz. */
const val SEATS_PER_MILLION = 5_000

private val ticketTimes = listOf(1, 2, 3, 5, 6, 8, 9, 10, 11, 13, 14, 16, 18, 20, 23)

/** A szint ára a klub fél árához képest. */
private val costTimes = listOf(0, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 4, 4, 6, 8)

/** A stadionok valódi férőhelye. */
private val capacities = mapOf(
    "HON" to 8_000, "KVA" to 2_993, "VAS" to 5_154, "NYI" to 8_150, "MTK" to 5_014, "ZTE" to 11_200,
    "PAK" to 6_150, "PUS" to 3_816, "DEB" to 20_340, "ETO" to 15_600, "UTE" to 12_670, "FTC" to 22_043,
    "AJA" to 55_445, "CEL" to 60_411, "FEN" to 47_911, "FEY" to 47_500, "GAL" to 53_978, "BEN" to 68_100,
    "MAR" to 67_394, "POR" to 50_033, "PSV" to 35_200, "SCP" to 52_095,
    "ROM" to 70_634, "NAP" to 54_732, "MIL" to 75_817, "JUV" to 41_507, "CHE" to 40_044, "BVB" to 81_365, "ATM" to 70_813,
    "INT" to 75_817, "ARS" to 60_704, "MUN" to 74_244,
    "RMA" to 83_186, "BAR" to 62_652, "FCB" to 75_024, "PSG" to 48_229, "MCI" to 61_470, "LIV" to 61_276,
    "DIÓ" to 15_325, "VID" to 14_201, "BRU" to 29_042, "OLY" to 33_334, "LYO" to 59_186, "RBL" to 47_800,
    "SGE" to 59_500, "ATH" to 53_331, "TOT" to 62_850, "AVL" to 43_205, "NEW" to 52_729, "B04" to 30_210
)

fun capacity(code: String): Int = capacities.getValue(code)

/** Hány szék van már a helyén: hatod, fél, majd a teljes férőhely. */
fun seats(code: String, level: Int): Int {
    val all = capacity(code)
    return when {
        level < FIRST_SEATS -> 0
        level == FIRST_SEATS -> (all + 300) / 600 * 100
        level == HALF_FULL -> (all + 100) / 200 * 100
        else -> all
    }
}

/** A következő szint ára, fél millióban; az alap a klub árának a fele. */
fun upgradePrice(club: Field, level: Int = 1): Int = club.group!!.price * costTimes[level]

/** Amennyibe a szintek eddig kerültek. */
fun builtPrice(club: Field, level: Int): Int = (1..level).sumOf { upgradePrice(club, it) }

fun ticket(club: Field, level: Int): Int = million(
    club.group!!.ticket * ticketTimes[level] + (seats(club.code, level) + SEATS_PER_MILLION - 1) / SEATS_PER_MILLION
)

/** A nagy jutalmú szintek, fejezetenként az utolsó; ezek kapnak hosszabb animációt. */
fun isMilestone(level: Int): Boolean = level >= ARENA && level % 3 == 2

/** Mit ad a szint a jegyáron felül. */
fun perk(level: Int): String = when (level) {
    0 -> "Megvetted a klubot!"
    1 -> "Dupla jegyár"
    2 -> "Három oldalon lelátó"
    3 -> "Kigyúltak a reflektorok"
    SECTORS -> "Tizenegyesnél a szurkolóid segítenek"
    ARENA -> "Jöhet a sztárigazolás!"
    FIRST_SEATS -> "A tehetséged egy körrel hamarabb lép szintet"
    HALF_FULL -> "Jönnek a szurkolók"
    FULL_SEATS -> "+1 erő minden rangadón"
    VIP, PALACE -> "Nagyobb jegyárugrás"
    ROOF -> "Szponzorpénz minden $NAMING_EVERY. körben"
    TEMPLE -> "Még +1 erő minden rangadón"
    CITY -> "Dupla szponzorpénz"
    else -> "Még +1 erő, a csillagok között!"
}
