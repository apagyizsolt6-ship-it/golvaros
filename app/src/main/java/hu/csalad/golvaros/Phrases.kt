package hu.csalad.golvaros

import hu.csalad.golvaros.game.Board
import java.util.zip.CRC32

/** Szavak, amiket a telefonok felolvasója rosszul mondhat; a leírásuk a beállításokban választható. */
enum class Spoken(val label: String, private val stem: String, val ways: List<String>, val sample: String) {
    TAPSOL("Tapsol", "tapsol", listOf("tappsol", "tapsol", "tap-sol", "tap sol", "tabsol", "tapszsol"), "Állva tapsol az egész stadion!"),
    KAPUS("Kapus", "kapus", listOf("kapuss", "kapus", "kapús", "kapu-s", "kappus", "kapuzs"), "Ez aztán a kapus! Ott van a kapus, és véd!"),
    LYON("Lyon", "Lyon", listOf("Lijon", "Lion", "Li-on", "Líjon", "Lijón", "Lí on"), "Itt támad a Lyon!");

    private val pattern = Regex("(?<!\\p{L})(${stem.first().uppercase()}|${stem.first().lowercase()})${stem.drop(1)}")

    /** A szó és a ragozott alakjai a választott leírással, a kezdőbetű megmarad. */
    fun write(text: String, said: String): String = pattern.replace(text) { m ->
        if (m.value.first().isUpperCase()) said.replaceFirstChar { it.uppercase() } else said
    }
}

/**
 * A közvetítés mondatai az assets/mondatok.txt fájlból. Egy mondat részekből áll, és minden részhez
 * külön felvétel tartozhat; a felvétel neve a kiírt szövegből számolható.
 */
class Phrases(lines: List<String>) {
    private val spoken: Map<String, String> = lines.map { it.trim() }
        .filter { it.startsWith("@") && '=' in it }
        .associate { it.drop(1).substringBefore('=') to it.substringAfter('=') }

    /** A külföldi neveket kiejtés szerint kapja a telefon felolvasója; a hosszabb név az első. */
    private val names: List<Pair<String, String>> = Board.clubs.values
        .mapNotNull { club -> spoken[club.code]?.let { club.name to it } }
        .plus(spoken.filterKeys { it.startsWith("!") }.map { (name, said) -> name.drop(1) to said })
        .sortedByDescending { it.first.length }

    val events: Map<String, List<List<String>>> = lines.map { it.trim() }
        .filter { it.isNotEmpty() && it[0] != '#' && it[0] != '@' }
        .groupBy({ it.substringBefore(": ") }, { line -> line.substringAfter(": ").split(" / ").map { it.trim() } })

    /** A telefon felolvasójának szánt szöveg; a [fixes] a családban kiválasztott leírásokkal. */
    fun pronounce(text: String, fixes: Map<Spoken, String> = emptyMap()): String = names.fold(
        fixes.entries.fold(text) { t, (word, said) -> word.write(t, said) }
    ) { t, (name, said) ->
        t.replace(Regex("(?<!\\p{L})" + Regex.escape(name) + "(?!\\p{L})"), Regex.escapeReplacement(said))
    }

    companion object {
        fun clip(part: String): String =
            "%08x".format(CRC32().apply { update(part.toByteArray()) }.value)

        fun withArticle(name: String): String =
            (if (name.first().lowercaseChar() in "aáeéiíoóöőuúüű" || name == "MTK" || name.startsWith("RB ")) "az " else "a ") + name
    }
}
