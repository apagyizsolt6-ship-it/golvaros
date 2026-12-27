package hu.csalad.golvaros.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.R
import hu.csalad.golvaros.game.BotLevel
import hu.csalad.golvaros.game.Group

/** A választható kinézetek; mindenki a saját telefonján állítja. */
enum class Look(
    val label: String,
    @DrawableRes val board: Int,
    val top: Color,
    val bottom: Color,
    val panel: Color,
    val line: Color,
    val text: Color
) {
    ARANY(
        "Fekete-arany", R.drawable.board_arany,
        Color(0xFF24201A), Color(0xFF080706), Color(0xFF2A241A), Color(0xFFD9B35A), Color(0xFFF6E3B0)
    ),
    KRISTALY(
        "Kristálykék", R.drawable.board_kristaly,
        Color(0xFF1C3E86), Color(0xFF060F2E), Color(0xFF16306B), Color(0xFFA9D8FF), Color(0xFFEAF5FF)
    ),
    SMARAGD(
        "Smaragd", R.drawable.board_smaragd,
        Color(0xFF0F5A45), Color(0xFF03231A), Color(0xFF0B4535), Color(0xFFE5C878), Color(0xFFF3F7E9)
    )
}

val LocalLook = staticCompositionLocalOf { Look.ARANY }

val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_bold, FontWeight.Bold)
)

private val Gold = Color(0xFFF0CC6A)
private val OnGold = Color(0xFF2B1D00)
val GoldBrush = Brush.linearGradient(
    listOf(Color(0xFFFFF0B8), Color(0xFFD9A93A), Color(0xFFFFE9A0), Color(0xFFC08A1E))
)

/** A bábuk színe a játékosok sorában és a birtokolt mezőkön. */
val pawnColors = listOf(Color(0xFFFF7A52), Color(0xFF4C9DF5), Color(0xFFA47BFF), Color(0xFF4CC468))
val pawnImages = listOf(R.drawable.pawn_0, R.drawable.pawn_1, R.drawable.pawn_2, R.drawable.pawn_3)

val BotLevel.image: Int
    get() = when (this) {
        BotLevel.EASY -> R.drawable.robot_easy
        BotLevel.MEDIUM -> R.drawable.robot_medium
        BotLevel.HARD -> R.drawable.robot_hard
    }

val Group.color: Color
    get() = when (this) {
        Group.HAZAI -> Color(0xFFD9482B)
        Group.NAGY -> Color(0xFF2A9A4A)
        Group.KIHIVO -> Color(0xFF2673D9)
        Group.AGYU -> Color(0xFF7547DB)
        Group.SZTAR -> Color(0xFFDDA21F)
    }

@Composable
fun GolvarosTheme(look: Look, content: @Composable () -> Unit) {
    val base = Typography()
    fun TextStyle.p() = copy(fontFamily = Poppins)
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Gold,
                onPrimary = OnGold,
                secondary = look.line,
                background = look.bottom,
                onBackground = look.text,
                surface = look.panel,
                onSurface = look.text,
                onSurfaceVariant = look.text.copy(alpha = 0.8f),
                surfaceContainerHigh = look.panel,
                surfaceContainerHighest = look.panel,
                outline = look.line
            ),
            typography = Typography(
                headlineSmall = base.headlineSmall.p(),
                titleLarge = base.titleLarge.p(),
                titleMedium = base.titleMedium.p(),
                bodyLarge = base.bodyLarge.p(),
                bodyMedium = base.bodyMedium.p(),
                bodySmall = base.bodySmall.p(),
                labelLarge = base.labelLarge.p(),
                labelMedium = base.labelMedium.p(),
                labelSmall = base.labelSmall.p()
            ),
            content = content
        )
    }
}

@Composable
fun Backdrop(content: @Composable BoxScope.() -> Unit) {
    val look = LocalLook.current
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(look.top, look.bottom))),
        content = content
    )
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val look = LocalLook.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = look.panel.copy(alpha = 0.85f),
        contentColor = look.text,
        border = BorderStroke(1.dp, look.line.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun GoldText(text: String, size: TextUnit, modifier: Modifier = Modifier, spacing: TextUnit = 0.sp) {
    Text(
        text,
        modifier = modifier,
        style = TextStyle(
            brush = GoldBrush, fontFamily = Poppins, fontWeight = FontWeight.Bold,
            fontSize = size, letterSpacing = spacing
        )
    )
}

@Composable
fun GoldButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = OnGold),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
fun LineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val look = LocalLook.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, look.line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = look.text),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        content = content
    )
}
