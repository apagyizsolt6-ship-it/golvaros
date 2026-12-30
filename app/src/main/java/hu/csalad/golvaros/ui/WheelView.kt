package hu.csalad.golvaros.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.game.Prize
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.Wheel
import hu.csalad.golvaros.spin

private val slices = listOf(
    Color(0xFFD9482B), Color(0xFF2673D9), Color(0xFF5E5E5E), Color(0xFF2A9A4A),
    Color(0xFFA87412), Color(0xFF7547DB), Color(0xFF993556), Color(0xFF0F6E56)
)

/** A már kisorsolt nyereményre álló kerék; minden telefonon ugyanaz látszik. */
@Composable
fun WheelOverlay(wheel: Wheel, name: String, tempo: Tempo) {
    // A kerék a pálya közepéből nő ki
    val grow = remember(wheel.seq) { Animatable(if (tempo == Tempo.OFF) 1f else 0.1f) }
    LaunchedEffect(wheel.seq) { grow.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f)) }
    val turn = remember(wheel.seq) { Animatable(0f) }
    var stopped by remember(wheel.seq) { mutableStateOf(false) }
    val step = 360f / Prize.entries.size
    LaunchedEffect(wheel.seq) {
        turn.animateTo(
            360f * 5 - wheel.prize.ordinal * step,
            tween(tempo.spin.toInt().coerceAtLeast(1), easing = CubicBezierEasing(0.15f, 0.7f, 0.2f, 1f))
        )
        stopped = true
    }
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = Color.White, fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GoldText("Szerencsekerék", 26.sp)
            Canvas(Modifier.size(300.dp).graphicsLayer { scaleX = grow.value; scaleY = grow.value }) {
                val radius = size.width / 2 * 0.93f
                val middle = Offset(size.width / 2, size.height / 2)
                val box = Size(radius * 2, radius * 2)
                val corner = Offset(middle.x - radius, middle.y - radius)
                rotate(turn.value) {
                    Prize.entries.forEachIndexed { i, prize ->
                        val start = i * step - 90f - step / 2
                        drawArc(slices[i], start, step, true, corner, box)
                        drawArc(Color(0xFFF0CC6A), start, step, true, corner, box, style = Stroke(2.dp.toPx()))
                        val text = measurer.measure(prize.label, style)
                        rotate(i * step) {
                            drawText(
                                text,
                                topLeft = Offset(
                                    middle.x - text.size.width / 2, middle.y - radius * 0.82f
                                )
                            )
                        }
                    }
                    drawCircle(GoldBrush, radius, middle, style = Stroke(8.dp.toPx()))
                }
                drawCircle(GoldBrush, radius * 0.15f, middle)
                val pointer = Path().apply {
                    moveTo(middle.x - 14.dp.toPx(), 0f)
                    lineTo(middle.x + 14.dp.toPx(), 0f)
                    lineTo(middle.x, 32.dp.toPx())
                    close()
                }
                drawPath(pointer, Color.White)
            }
            Text(
                if (stopped) "$name ${wheel.prize.text}!" else "$name pörget…",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center
            )
        }
    }
}
