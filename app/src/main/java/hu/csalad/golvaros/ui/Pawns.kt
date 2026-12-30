package hu.csalad.golvaros.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import hu.csalad.golvaros.R
import hu.csalad.golvaros.game.Player
import hu.csalad.golvaros.game.pawnNames

/** Egy bábuszín; a [second] színnel csíkos, a [shine] színnel fémes. */
class PawnColor(val name: String, val main: Color, private val second: Color? = null, private val shine: Color? = null) {
    /** Ecset egy [size] képpont széles rajzhoz, aminek a bal felső sarka az [at]. */
    fun brush(size: Float, at: Offset = Offset.Zero): Brush = when {
        second != null -> Brush.linearGradient(
            0f to main, 0.5f to main, 0.5f to second, 1f to second,
            start = at, end = at + Offset(size / 4f, 0f), tileMode = TileMode.Repeated
        )
        shine != null -> Brush.linearGradient(
            0f to shine, 0.45f to main, 0.6f to shine, 1f to main, start = at, end = at + Offset(size, size)
        )
        else -> SolidColor(main)
    }

    /** Összetéveszthető-e egy másik színnel a táblán. */
    fun near(other: PawnColor): Boolean = close(main, other.main) && close(second ?: main, other.second ?: other.main)

    /** Van-e benne fekete; ilyenkor világos körvonalat kap. */
    val dark: Boolean get() = main == Black || second == Black

    /** Jól látszik-e a szín sötét háttéren, például a neveknél. */
    val bright: Color get() = if (main == Black) Color(0xFF9A9A9A) else main

    private fun close(a: Color, b: Color): Boolean {
        val r = a.red - b.red
        val g = a.green - b.green
        val b2 = a.blue - b.blue
        return r * r + g * g + b2 * b2 < 0.09f
    }
}

private val Black = Color(0xFF2A2A2A)

val pawnPalette = listOf(
    PawnColor("Narancs", Color(0xFFFF7A52)),
    PawnColor("Piros", Color(0xFFE5383B)),
    PawnColor("Bordó", Color(0xFFA3324E)),
    PawnColor("Rózsaszín", Color(0xFFF57FB0)),
    PawnColor("Lila", Color(0xFFA47BFF)),
    PawnColor("Sötétkék", Color(0xFF3557D6)),
    PawnColor("Világoskék", Color(0xFF5CB8FF)),
    PawnColor("Türkiz", Color(0xFF2FC6BE)),
    PawnColor("Zöld", Color(0xFF3FB65A)),
    PawnColor("Lime", Color(0xFFB5E03A)),
    PawnColor("Sárga", Color(0xFFFFD43B)),
    PawnColor("Barna", Color(0xFFA06A3C)),
    PawnColor("Arany", Color(0xFFD9A93A), shine = Color(0xFFFFF0B8)),
    PawnColor("Ezüst", Color(0xFF9AA3AF), shine = Color(0xFFFFFFFF)),
    PawnColor("Zöld-fehér", Color(0xFF2A9A4A), second = Color.White),
    PawnColor("Lila-fehér", Color(0xFF6F3FC4), second = Color.White),
    PawnColor("Piros-fehér", Color(0xFFE5262B), second = Color.White),
    PawnColor("Kék-fehér", Color(0xFF1F5FD0), second = Color.White),
    PawnColor("Piros-fekete", Color(0xFFD3122B), second = Black),
    PawnColor("Kék-fekete", Color(0xFF1C66D8), second = Black),
    PawnColor("Fekete-fehér", Black, second = Color.White),
    PawnColor("Sárga-fekete", Color(0xFFFFDF1A), second = Black),
    PawnColor("Kék-bordó", Color(0xFF2456B8), second = Color(0xFFB01A48)),
    PawnColor("Piros-kék", Color(0xFFE0202C), second = Color(0xFF2347A8)),
    PawnColor("Sárga-piros", Color(0xFFFFB81C), second = Color(0xFFC1102E)),
    PawnColor("Sárga-kék", Color(0xFFFFDD1F), second = Color(0xFF24408E)),
    PawnColor("Égkék-fehér", Color(0xFF6CB8EC), second = Color.White),
    PawnColor("Bordó-égkék", Color(0xFF8A1538), second = Color(0xFF8CC8F0)),
    PawnColor("Fehér-arany", Color.White, second = Color(0xFFD9A93A)),
    PawnColor("Fehér", Color.White)
)

// A régi játékokban a bábu döntötte el a színt: narancs, világoskék, lila, zöld
private val oldColors = listOf(0, 6, 4, 8)

val Player.look: PawnColor
    get() = pawnPalette[if (color in pawnPalette.indices) color else oldColors[pawn % oldColors.size]]

@DrawableRes
private val tints = listOf(
    R.drawable.pawn_tint_0, R.drawable.pawn_tint_1, R.drawable.pawn_tint_2, R.drawable.pawn_tint_3,
    R.drawable.pawn_tint_4, R.drawable.pawn_tint_5, R.drawable.pawn_tint_6, R.drawable.pawn_tint_7,
    R.drawable.pawn_tint_8, R.drawable.pawn_tint_9, R.drawable.pawn_tint_10, R.drawable.pawn_tint_11
)

@DrawableRes
private val tops = listOf(
    R.drawable.pawn_top_0, R.drawable.pawn_top_1, R.drawable.pawn_top_2, R.drawable.pawn_top_3,
    R.drawable.pawn_top_4, R.drawable.pawn_top_5, R.drawable.pawn_top_6, R.drawable.pawn_top_7,
    R.drawable.pawn_top_8, R.drawable.pawn_top_9, R.drawable.pawn_top_10, R.drawable.pawn_top_11
)

/** A bábu két rétegből áll: a szürke részek felveszik a választott színt, a többi állandó. */
@Composable
fun PawnImage(pawn: Int, color: PawnColor, modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(2f / 3f)) {
        if (color.dark) Image(
            painterResource(tints[pawn]), null, Modifier.matchParentSize().scale(1.09f, 1.06f),
            colorFilter = ColorFilter.tint(Color(0xFFF0E9D6), BlendMode.SrcIn)
        )
        Image(
            painterResource(tints[pawn]), pawnNames[pawn],
            Modifier.matchParentSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(color.brush(size.width), blendMode = BlendMode.Modulate)
                }
        )
        Image(painterResource(tops[pawn]), null, Modifier.matchParentSize())
    }
}

@Composable
fun PawnImage(player: Player, modifier: Modifier = Modifier) = PawnImage(player.pawn, player.look, modifier)
