package hu.csalad.golvaros.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.GameViewModel
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Crazy
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.HUE_LIMIT
import hu.csalad.golvaros.game.Tempo
import kotlin.math.ln
import kotlin.math.roundToInt

/** Mit mutasson a tábla kérésre. */
enum class BoardMode(val label: String, val info: String) {
    OWNERS("Kié mi?", "Csak egy játékos klubjai világítanak, a szintjükkel."),
    PRICES("Jegyárak", "Mennyit fizetnél, ha most rálépnél."),
    CHANCES("Hová léphetek?", "Melyik mezőre mekkora eséllyel jutsz a dobásoddal."),
    QUEST("Küldetésnézet", "Mi kell a küldetésedhez. Csak te látod."),
    HISTORY("Mi történt eddig?", "Ki hová lépett, mióta utoljára te jöttél.")
}

/** Egy korábbi lépés a visszajátszáshoz. */
data class Step(val player: Int, val from: Int, val path: List<Int>)

/** Egy mező jelölése: a kiírt szöveg, a színe, és hogy a mező világítson-e. */
class Mark(val cell: Int, val text: String = "", val color: Color = Color.White, val lit: Boolean = true, val round: Boolean = false, val crossed: Boolean = false)

/** Egy nézet a táblán: a jelölések, és a pálya közepére írt kártya. */
class BoardPage(val title: String, val big: String, val note: String, val marks: List<Mark>, val color: Color = Color(0xFFF0CC6A))

private val Soft = Color(0xFFFFE36E)

/** A dobás után elért mezők esélye; a Nagydöntőnél mindenki megáll. */
fun Game.chances(player: Int): Map<Int, Double> {
    val p = players[player]
    val dice = if (p.ring == Board.GOLD) 1 else settings.dice
    val sums = if (dice == 1) (1..6).associateWith { 1 / 6.0 } else (2..12).associateWith { (6 - kotlin.math.abs(it - 7)) / 36.0 }
    val result = linkedMapOf<Int, Double>()
    sums.forEach { (sum, chance) ->
        var at = Triple(p.ring, p.pos, p.closed)
        for (i in 1..sum) {
            at = Board.next(at.first, at.second, at.third)
            if (at.first == Board.GOLD && at.second == Board.FINAL_POS) break
        }
        result.merge(Board.cell(at.first, at.second), chance) { a, b -> a + b }
    }
    return result
}

/** Mennyibe kerülne most a klub jegye a tulajdonosán kívül bárkinek, félmillióban. */
fun Game.priceNow(code: String): Int = owners[code]?.let { owner ->
    ticketOf(Board.clubs.getValue(code)) * (if (players[owner].fullHouse) 2 else 1) * (if (crazy == Crazy.TELT_HAZ) 2 else 1)
} ?: 0

/** Az összes nézet lapja; a visszajátszásé külön készül, mert mozog. */
fun boardPage(mode: BoardMode, game: Game, me: Int, viewer: Int): BoardPage? = when (mode) {
    BoardMode.OWNERS -> {
        val p = game.players[viewer]
        val clubs = game.clubsOf(viewer)
        BoardPage(
            p.name, "${clubs.size} klub", "Fent válthatsz játékost",
            clubs.map { Mark(Board.cellOf(it.code), "${game.level(it.code) + 1}", levelColor(game.level(it.code))) } +
                game.trophiesOf(viewer).map { Mark(Board.cellOf(it.code)) },
            p.look.bright
        )
    }
    BoardMode.PRICES -> {
        val prices = game.owners.filterValues { it != me }.keys.associateWith(game::priceNow)
        val top = ln((prices.values.maxOrNull() ?: 2).coerceAtLeast(2).toDouble())
        BoardPage(
            "Jegyárak", if (prices.isEmpty()) "–" else "max. ${prices.values.max() / 2} M", "Millióban, zöldtől pirosig",
            prices.map { (code, price) ->
                val hue = (130 - 130 * ln(price.coerceAtLeast(1).toDouble()) / top).toFloat().coerceIn(0f, 130f)
                Mark(Board.cellOf(code), if (price % 2 == 0) "${price / 2}" else "${price / 2},5", Color.hsl(hue, 0.75f, 0.36f), lit = false, round = true)
            }
        )
    }
    BoardMode.CHANCES -> {
        val chances = game.chances(me)
        BoardPage(
            "Hová léphetek?", "${chances.size} mező", if (game.players[me].ring == Board.GOLD || game.settings.dice == 1) "Egy kockával" else "Két kockával",
            chances.map { (cell, chance) -> Mark(cell, "${(chance * 100).roundToInt()}%", Soft) }
        )
    }
    BoardMode.QUEST -> if (game.players[me].quest == null) null else {
        val marks = Board.clubs.values.mapNotNull { club ->
            val cell = Board.cellOf(club.code)
            when {
                game.owners[club.code] == me -> if (game.misses(me, club)) Mark(cell, "", Color.White) else null
                game.needs(me, club) -> Mark(cell, "", Color(0xFF5BE88A))
                club.code !in game.owners && game.sameHue(me, club) >= HUE_LIMIT -> Mark(cell, "", Color(0xFFFF8A6B), crossed = true)
                else -> null
            }
        }
        BoardPage(
            "Küldetésed", "${marks.count { !it.crossed && it.color != Color.White }} klub", "Zöld: kell még. Fehér: a tiéd, számít. Áthúzva: ebből a színből már elég van.", marks
        )
    }
    BoardMode.HISTORY -> null
}

/** A nézet jelölései a mezőkön. */
fun DrawScope.marks(page: BoardPage, plan: BoardPlan, pen: Pen) = page.marks.forEach { m ->
    val tile = plan[m.cell]
    when {
        m.crossed -> {
            drawPath(tile.shape, Color(0x99000000))
            drawLine(m.color, tile.at + Offset(-12f, -12f), tile.at + Offset(12f, 12f), 4f, StrokeCap.Round)
            drawLine(m.color, tile.at + Offset(12f, -12f), tile.at + Offset(-12f, 12f), 4f, StrokeCap.Round)
        }
        m.round -> {
            drawCircle(m.color, 19.5f, tile.at)
            drawCircle(Color.White, 19.5f, tile.at, style = Stroke(1.6f))
            pen.write(this, m.text, tile.at - Offset(0f, 2f), if (m.text.length > 2) 12.5f else 16f, Color.White)
            pen.write(this, "M", tile.at + Offset(0f, 11f), 7f, Color.White)
        }
        else -> {
            drawPath(tile.shape, Color(0xFF17130D), style = Stroke(4.4f))
            drawPath(tile.shape, m.color, style = Stroke(2.8f))
            if (m.text.isNotEmpty()) {
                val wide = 10f + m.text.length * 7f
                val at = tile.at + Offset(0f, 17f)
                drawRoundRect(Color(0xFF17130D), at - Offset(wide / 2, 7.5f), Size(wide, 15f), CornerRadius(7.5f))
                pen.write(this, m.text, at, 10.5f, m.color)
            }
        }
    }
}

@Composable
fun ModeDialog(vm: GameViewModel, game: Game, onPick: (BoardMode) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Mit mutasson a tábla?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoardMode.entries.filter { it != BoardMode.QUEST || vm.me?.quest != null }.forEach { mode ->
                    LineButton({ onPick(mode) }, Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(mode.label, fontWeight = FontWeight.Bold)
                            Text(mode.info, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                }
                SwitchRow("Közelítés: lépésnél a kép a bábut követi", vm.follow, game.settings.tempo != Tempo.OFF, vm::useFollow)
                Text("A nézet bezárásához koppints a táblára.", fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Mégse") } }
    )
}

/** A nyolc tábla és a színvilág; csak ezen a telefonon változik. */
@Composable
fun LookPicker(vm: GameViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoardStyle.entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { style ->
                    Choice(vm.board == style, { vm.choose(style) }, Modifier.weight(1f)) {
                        Image(painterResource(style.small), null, Modifier.fillMaxWidth().aspectRatio(Board.WIDTH / Board.HEIGHT))
                        Text(style.label, Modifier.height(30.dp), fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
        if (vm.board.look == null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Look.entries.forEach { look ->
                Choice(vm.look == look, { vm.choose(look) }, Modifier.weight(1f)) {
                    Text(look.label, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, color = look.line, maxLines = 2)
                }
            }
        } else Text("Ennek a táblának saját színei vannak.", fontSize = 12.sp)
    }
}
