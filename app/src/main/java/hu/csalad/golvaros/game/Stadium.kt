package hu.csalad.golvaros.game

/** A 10 fejlesztési szint; egy körben két szintet lehet lépni. */
val levelNames = listOf(
    "Füves pálya", "Lelátó", "Kis Stadion", "Stadion", "Székes Stadion",
    "Kis Aréna", "Aréna", "Nyitható Tető", "Focikomplexum", "Galaktikus Aréna"
)

/** Megnyitó: a klubhoz ingyen csatlakozik egy játékos. */
const val OPENING = 2
/** Innentől igazolható sztár. */
const val STAR_LEVEL = 3
/** Szektorok és székek: tizenegyesnél előny, és a férőhely fele a helyén van. */
const val SECTORS = 4
/** A tehetség egy körrel hamarabb lép szintet, és ettől számít arénának. */
const val ARENA = 5
/** Teljes lelátó: +1 erő. */
const val FULL_SEATS = 6
/** Innentől fizet a névadó szponzor. */
const val ROOF = 7
/** Még +1 erő, és a gazdája elnevezheti a stadiont. */
const val COMPLEX = 8
/** Még +1 erő és dupla szponzorpénz. */
const val GALACTIC = 9
const val MAX_LEVEL = GALACTIC

/** Ennyivel erősebb tizenegyesnél, akinek a szurkolói szektorokból buzdítanak. */
const val FANS_EDGE = 0.4f

/** Ennyi körönként fizet a névadó szponzor a nyitható tetőtől, a klub árát. */
const val NAMING_EVERY = 5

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

/** Hány szék van már a helyén: a fele, majd a teljes férőhely. */
fun seats(code: String, level: Int): Int = when {
    level < SECTORS -> 0
    level < FULL_SEATS -> (capacity(code) + 100) / 200 * 100
    else -> capacity(code)
}

/** Minden szint a klub árának a felébe kerül, fél millióban. */
fun upgradePrice(club: Field): Int = club.group!!.price

/** Amennyibe a szintek eddig kerültek. */
fun builtPrice(club: Field, level: Int): Int = upgradePrice(club) * level

/** A jegy ára fél millióban: a csoport alapjegye annyiszor, ahányadik szinten áll a stadion. */
fun ticket(club: Field, level: Int): Int = club.group!!.ticket * (level + 1)

/** Egy stadionnév legfeljebb ilyen hosszú lehet. */
const val STADIUM_NAME = 20

/** A régi, 15 szintes mentések szintjei az új tíz szinten. */
private val moved = listOf(0, 1, 2, 3, 3, 4, 4, 5, 6, 6, 7, 8, 8, 8, 9)
fun fromFifteen(level: Int): Int = moved[level.coerceIn(moved.indices)]

/** A 3D-s rangadó pályája 15 fokozatot tud rajzolni; melyik szinthez melyik illik. */
private val derbyLook = listOf(1, 2, 3, 6, 7, 8, 9, 11, 13, 15)
fun derbyLook(level: Int): Int = derbyLook[level]

/** Az építkezés hossza rendes tempóban; a nagyobb szinteknél több minden épül fel egymás után. */
private val buildMillis = listOf(3_000L, 3_600L, 3_800L, 4_400L, 5_400L, 4_400L, 5_600L, 5_200L, 5_600L, 8_200L)
fun buildMillis(level: Int): Long = buildMillis[level]

/** A nagy jutalmú szintek; ezek kapnak hosszabb animációt. */
fun isMilestone(level: Int): Boolean = level in setOf(STAR_LEVEL, ARENA, FULL_SEATS, COMPLEX, GALACTIC)

/** Mit ad a szint a jegyáron felül. */
fun perk(level: Int): String = when (level) {
    0 -> "Megvetted a klubot!"
    1 -> "Dupla jegyár"
    OPENING -> "Megnyitó: egy játékos ingyen csatlakozik"
    STAR_LEVEL -> "Jöhet a sztárigazolás!"
    SECTORS -> "Tizenegyesnél a szurkolóid segítenek"
    ARENA -> "A tehetséged egy körrel hamarabb lép szintet"
    FULL_SEATS -> "+1 erő minden rangadón"
    ROOF -> "Szponzorpénz minden $NAMING_EVERY. körben"
    COMPLEX -> "Még +1 erő, és elnevezheted a stadionodat"
    else -> "Még +1 erő és dupla szponzorpénz, a csillagok között!"
}
