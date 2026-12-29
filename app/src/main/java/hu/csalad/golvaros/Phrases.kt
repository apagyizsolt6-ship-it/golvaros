package hu.csalad.golvaros

import hu.csalad.golvaros.game.Board
import java.util.zip.CRC32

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

    fun pronounce(text: String): String = names.fold(text) { t, (name, said) ->
        t.replace(Regex("(?<!\\p{L})" + Regex.escape(name) + "(?!\\p{L})"), Regex.escapeReplacement(said))
    }

    companion object {
        fun clip(part: String): String =
            "%08x".format(CRC32().apply { update(part.toByteArray()) }.value)

        fun withArticle(name: String): String =
            (if (name.first().lowercaseChar() in "aáeéiíoóöőuúüű" || name == "MTK" || name.startsWith("RB ")) "az " else "a ") + name
    }
}
