package hu.csalad.golvaros.game

import kotlinx.serialization.Serializable

/** Az átigazolási piac lapjai: mindig két sztár, egy játékos, egy edző és egy tehetség. */
@Serializable
enum class Ware(val label: String) { STAR("Sztár"), PLAYER("Játékos"), COACH("Edző"), TALENT("Akadémia") }

/** Egy sztár: melyik klub híressége, és Gólvágó vagy Vezér. Bármelyik arénás klubban játszhat. */
@Serializable
data class StarRef(val from: String, val kind: Int) {
    val name: String get() = starsOf(from)[kind]
    val home: Field get() = Board.clubs.getValue(from)
    val price: Int get() = starPrice(home)
}

/** Egy lap a piacon; a [kind] a poszt vagy az edző sorszáma, a [sold] az, aki már elvitte. */
@Serializable
data class Lot(val ware: Ware, val star: StarRef? = null, val kind: Int = 0, val half: Boolean = false, val sold: Int? = null)

/** Az edzők; az árak millióban. */
@Serializable
enum class Coach(val label: String, val price: Int, val text: String) {
    SZIGORU("Szigorú", 45, "+2 erő, ha téged hívnak ki"),
    MAGUS("Mágus", 70, "Egygólos vereségből 25% eséllyel tizenegyespárbaj lesz"),
    MOTIVATOR("Motivátor", 60, "A sztárod sosem fárad el"),
    TIZENEGYES("Tizenegyes-mester", 50, "Pontosabb tizenegyes, nagyobbat vetődő kapus"),
    TANAR("Tanár", 40, "A tehetséged egy körrel hamarabb lép szintet"),
    UZLETEMBER("Üzletember", 65, "20%-kal drágább jegy")
}

/** Ennyi edzője lehet egy játékosnak. */
const val MAX_COACHES = 3

val talentLevels = listOf("Kölyök", "Ifi", "Nagy reménység", "Saját sztár")
val talentPowers = listOf(0, 1, 2, 5)
const val GROWN = 3

/** Ennyi tehetség nevelkedhet egyszerre, és ennyit ad a bank egy kész sztárért. */
const val MAX_TALENTS = 3
const val TALENT_PRICE = 60

val boyNames = listOf("Bence", "Levente", "Dominik", "Ádám", "Milán", "Zalán", "Botond", "Áron", "Noel", "Marcell")
val girlNames = listOf("Anna", "Hanna", "Zoé", "Luca", "Lili", "Boglárka", "Emma", "Zsófi", "Léna", "Kinga")

/** Saját nevelésű játékos; a [club] null, ha épp nincs csapata. Az [age] az utolsó szintlépés óta eltelt körök száma. */
@Serializable
data class Talent(
    val id: Int, val name: String, val girl: Boolean, val owner: Int, val club: String? = null,
    val level: Int = 0, val age: Int = 0, val goals: Int = 0
) {
    val grown: Boolean get() = level >= GROWN
    val power: Int get() = talentPowers[level]
    /** Ezzel a jellel szerepel a csereajánlatban. */
    val tag: String get() = "#$id"
}

/** Aki a rangadón sztárként pályára lép. */
data class Ace(val name: String, val kind: Int, val power: Int, val own: Boolean)

/** Bemutató a táblán: a legutóbbi igazolás vagy szintlépés, amit minden telefon megünnepel. */
@Serializable
data class Signing(
    val seq: Int, val player: Int, val club: String, val ware: Ware, val name: String, val kind: Int = 0,
    val girl: Boolean = false, val before: Int = 0, val after: Int = 0
)

/** Határidőnap: titkos licit három nagy névért. A [winners] üres, amíg nem adta be mindenki az ajánlatát. */
@Serializable
data class Auction(
    val seq: Int, val stars: List<StarRef>, val bids: Map<Int, List<Int>> = emptyMap(),
    val winners: List<Int?> = emptyList(), val clubs: List<String?> = emptyList()
) {
    val open: Boolean get() = winners.isEmpty()
}

/** Ennyi másodperc jut a licitre, és legalább ennyit ér, aki kalapács alá kerül, millióban. */
const val AUCTION_SECONDS = 40
const val BIG_NAME = 80

/** A legkisebb ajánlat a sztár árának a fele. */
val StarRef.least: Int get() = price / 2
