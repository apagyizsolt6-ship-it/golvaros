package hu.csalad.golvaros.game

/** Gólvágó: +5 erő, de egy rangadó után pihen. Vezér: +4 erő, és sosem fárad el. */
const val SCORER = 0
const val LEADER = 1
val starNames = listOf("Gólvágó", "Vezér")
val starPowers = listOf(5, 4)

/** Ennyivel pontosabb a tizenegyese annak, akinél Gólvágó játszik, illetve van csatár, kapus vagy Tizenegyes-mester. */
const val SCORER_EDGE = 0.3f
const val ROLE_EDGE = 0.35f
const val MASTER_EDGE = 0.6f

/** Ennyi körig nem játszhat a megsérült sztár. */
const val INJURY_ROUNDS = 2

/** A klubok két-két sztárja 2026 decemberében: Gólvágó és Vezér. */
private val clubStars: Map<String, List<String>> = mapOf(
    "HON" to listOf("Szamosi", "Csontos"),
    "KVA" to listOf("Matanovic", "Herc"),
    "VAS" to listOf("Koszta", "Urblík"),
    "NYI" to listOf("Kvasina", "Hős"),
    "MTK" to listOf("Jurek", "Bognár"),
    "ZTE" to listOf("Machado", "Amato"),
    "FTC" to listOf("Zachariassen", "Corbu"),
    "UTE" to listOf("Matko", "Horváth"),
    "DEB" to listOf("Szendrei", "Kocsis"),
    "ETO" to listOf("Kulenovic", "Djukanovic"),
    "PAK" to listOf("Szalai", "Pető"),
    "PUS" to listOf("Németh", "Dárdai"),
    "AJA" to listOf("Arokodare", "Brandt"),
    "CEL" to listOf("Durán", "Nygren"),
    "FEN" to listOf("Asensio", "Kanté"),
    "FEY" to listOf("Hadj Moussa", "Valente"),
    "GAL" to listOf("Osimhen", "Torreira"),
    "BEN" to listOf("Pavlidis", "Aursnes"),
    "MAR" to listOf("Gouiri", "Højbjerg"),
    "POR" to listOf("William Gomes", "Diogo Costa"),
    "PSV" to listOf("Pepi", "Mijnans"),
    "SCP" to listOf("Luis Suárez", "Catamo"),
    "ROM" to listOf("Malen", "Koné"),
    "NAP" to listOf("Højlund", "McTominay"),
    "MIL" to listOf("Pulisic", "Rabiot"),
    "JUV" to listOf("Kolo Muani", "Yıldız"),
    "CHE" to listOf("João Pedro", "Palmer"),
    "BVB" to listOf("Guirassy", "Nmecha"),
    "ATM" to listOf("Julián Alvarez", "Baena"),
    "INT" to listOf("Lautaro Martínez", "Barella"),
    "ARS" to listOf("Saka", "Rice"),
    "MUN" to listOf("Šeško", "Bruno Fernandes"),
    "RMA" to listOf("Mbappé", "Bellingham"),
    "BAR" to listOf("Yamal", "Pedri"),
    "FCB" to listOf("Kane", "Olise"),
    "PSG" to listOf("Dembélé", "Vitinha"),
    "MCI" to listOf("Haaland", "Cherki"),
    "LIV" to listOf("Isak", "Szoboszlai"),
    "DIÓ" to listOf("Molnár", "Borvető"),
    "VID" to listOf("Németh Dániel", "Zsótér"),
    "BRU" to listOf("Tresoldi", "Vanaken"),
    "OLY" to listOf("Jota Silva", "Retsos"),
    "LYO" to listOf("Nuamah", "Tolisso"),
    "RBL" to listOf("Nkunku", "Orbán"),
    "SGE" to listOf("Burkardt", "Koch"),
    "ATH" to listOf("Berenguer", "Nico Williams"),
    "TOT" to listOf("Maddison", "Van de Ven"),
    "AVL" to listOf("Jackson", "McGinn"),
    "NEW" to listOf("Barnes", "Joelinton"),
    "B04" to listOf("Schick", "Maza")
)

/** A sztár ára színcsoportonként. */
fun starPrice(club: Field): Int = million(
    when (club.group!!) {
        Group.HAZAI -> 40
        Group.NAGY -> 50
        Group.KIHIVO -> 60
        Group.AGYU -> 80
        Group.SZTAR -> 100
        Group.ARANY -> 150
    }
)

fun starsOf(code: String): List<String> = clubStars.getValue(code)
