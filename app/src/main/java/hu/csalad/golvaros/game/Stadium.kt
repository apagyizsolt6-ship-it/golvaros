package hu.csalad.golvaros.game

/** A fejlesztési szintek; az aréna után a belsejét lehet kiépíteni. */
val levelNames = listOf(
    "Füves pálya", "Lelátó", "Stadion", "Aréna", "Szektorok", "Első székek", "Fél lelátó", "Teljes lelátó", "Focitemplom",
    "Nyitható tető", "Stadionváros", "Galaktikus Aréna"
)
const val ARENA = 3
/** Aranygólnál előny. */
const val SECTORS = 4
/** A sztár nem sérül meg. */
const val FIRST_SEATS = 5
const val HALF_FULL = 6
/** +1 erő. */
const val FULL_SEATS = 7
/** Még +1 erő és szponzorpénz. */
const val TEMPLE = 8
/** Nem árt a beázás. */
const val ROOF = 9
/** Dupla szponzorpénz. */
const val CITY = 10
/** Még +1 erő. */
const val GALACTIC = 11
const val MAX_LEVEL = GALACTIC

/** A szektorokkal épült klub esélye az aranygólra. */
const val FANS_CHANCE = 0.70

/** Ennyi körönként fizet a névadó szponzor a Focitemplomoknak, a klub árát. */
const val NAMING_EVERY = 5

/** Ennyi megkezdett ülőhely ad egy milliót a jegyárhoz. */
const val SEATS_PER_MILLION = 5_000

private val ticketTimes = listOf(1, 2, 4, 8, 9, 10, 12, 13, 15, 17, 19, 22)

/** A szint ára a klub fél árához képest. */
private val costTimes = listOf(0, 1, 1, 1, 1, 1, 1, 2, 4, 4, 6, 8)

/** A stadionok valódi férőhelye. */
private val capacities = mapOf(
    "HON" to 8_000, "KVA" to 2_993, "VAS" to 5_154, "NYI" to 8_150, "MTK" to 5_014, "ZTE" to 11_200,
    "PAK" to 6_150, "PUS" to 3_816, "DEB" to 20_340, "ETO" to 15_600, "UTE" to 12_670, "FTC" to 22_043,
    "AJA" to 55_445, "CEL" to 60_411, "FEN" to 47_911, "FEY" to 47_500, "GAL" to 53_978, "BEN" to 68_100,
    "MAR" to 67_394, "POR" to 50_033, "PSV" to 35_200, "SCP" to 52_095,
    "ROM" to 70_634, "NAP" to 54_732, "MIL" to 75_817, "JUV" to 41_507, "CHE" to 40_044, "BVB" to 81_365, "ATM" to 70_813,
    "INT" to 75_817, "ARS" to 60_704, "MUN" to 74_244,
    "RMA" to 83_186, "BAR" to 62_652, "FCB" to 75_024, "PSG" to 48_229, "MCI" to 61_470, "LIV" to 61_276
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
