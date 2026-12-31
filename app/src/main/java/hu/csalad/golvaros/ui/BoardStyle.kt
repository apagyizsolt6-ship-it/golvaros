package hu.csalad.golvaros.ui

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import hu.csalad.golvaros.R
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Game
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A választható táblák; mindenki a saját telefonján állítja. A [look] az a színvilág, amelyik a saját színű
 * táblákhoz illik; ahol nincs ilyen, ott a három színvilág bármelyike választható.
 */
enum class BoardStyle(
    val label: String, @DrawableRes val small: Int, private val images: List<Pair<Int, Int>>, val look: Look? = null,
    val ink: Color = Color.White
) {
    LELATO(
        "Lelátó", R.drawable.kis_lelato,
        listOf(
            R.drawable.tabla_lelato_arany to R.drawable.tabla_lelato_arany_o,
            R.drawable.tabla_lelato_kristaly to R.drawable.tabla_lelato_kristaly_o,
            R.drawable.tabla_lelato_smaragd to R.drawable.tabla_lelato_smaragd_o
        )
    ),
    MOSTANI(
        "Klasszikus", R.drawable.kis_mostani,
        listOf(
            R.drawable.tabla_mostani_arany to R.drawable.tabla_mostani_arany_o,
            R.drawable.tabla_mostani_kristaly to R.drawable.tabla_mostani_kristaly_o,
            R.drawable.tabla_mostani_smaragd to R.drawable.tabla_mostani_smaragd_o
        )
    ),
    ZSETON(
        "Zseton", R.drawable.kis_zseton,
        listOf(
            R.drawable.tabla_zseton_arany to R.drawable.tabla_zseton_arany_o,
            R.drawable.tabla_zseton_kristaly to R.drawable.tabla_zseton_kristaly_o,
            R.drawable.tabla_zseton_smaragd to R.drawable.tabla_zseton_smaragd_o
        )
    ),
    MEZEK("Mezek", R.drawable.kis_mezek, listOf(R.drawable.tabla_mezek to R.drawable.tabla_mezek_o), Look.SMARAGD),
    METRO("Metrótérkép", R.drawable.kis_metro, listOf(R.drawable.tabla_metro to R.drawable.tabla_metro_o), Look.ARANY, Color(0xFF2A4A2A)),
    GALAXIS("Galaxis", R.drawable.kis_galaxis, listOf(R.drawable.tabla_galaxis to R.drawable.tabla_galaxis_o), Look.KRISTALY),
    ONIX("Ónix és arany", R.drawable.kis_onix, listOf(R.drawable.tabla_onix to R.drawable.tabla_onix_o), Look.ARANY, Color(0xFFD8BE7A)),
    ORA("Svájci óra", R.drawable.kis_ora, listOf(R.drawable.tabla_ora to R.drawable.tabla_ora_o), Look.KRISTALY, Color(0xFFD5DBE4));

    /** Az üres és a birtokolt mezőkkel rajzolt kép; a játék a kettőből rakja össze a táblát. */
    fun images(look: Look): Pair<Int, Int> = images.getOrElse(look.ordinal) { images[0] }
}

/** Egy mező helye és alakja a táblán, táblaegységben. */
class Tile(val at: Offset, val shape: Path, val frame: Path)

/** Egy tábla alakzatai az assets/tablak.json fájlból. */
class BoardPlan(private val tiles: List<List<Tile>>, val mini: Offset, val size: Float, val lines: Color?, val width: Float, val dark: Boolean, val orbit: Boolean, val dash: Boolean) {
    operator fun get(cell: Int): Tile = tiles[cell / 100][cell % 100]

    companion object {
        private val ready = mutableMapOf<BoardStyle, BoardPlan>()

        fun of(context: Context, style: BoardStyle): BoardPlan = synchronized(ready) {
            ready.getOrPut(style) {
                val text = context.assets.open("tablak.json").bufferedReader().use { it.readText() }
                read(Json.parseToJsonElement(text).jsonObject.getValue(style.name).jsonObject)
            }
        }

        private fun read(json: JsonObject): BoardPlan {
            fun flag(name: String) = name in json
            val mini = json.getValue("mini").jsonArray.map { it.jsonPrimitive.float }
            val tiles = json.getValue("rings").jsonArray.map { ring -> ring.jsonArray.map { tile(it.jsonArray) } }
            val lines = json["line"]?.jsonPrimitive?.content?.let { Color(0xFF000000 or it.drop(1).toLong(16)) }
            return BoardPlan(tiles, Offset(mini[0], mini[1]), mini[2], lines, json.getValue("fw").jsonPrimitive.float, flag("dark"), flag("orbit"), flag("dash"))
        }

        private fun tile(json: JsonArray): Tile {
            val at = Offset(json[0].jsonPrimitive.float, json[1].jsonPrimitive.float)
            fun path(text: String): Path =
                if (text[0] == 'c') Path().apply { addOval(Rect(at, text.drop(1).toFloat())) }
                else PathParser().parsePathString(text).toPath()
            return Tile(at, path(json[2].jsonPrimitive.content), path(json[3].jsonPrimitive.content))
        }
    }
}

/** A tábla egy állása képként. A [free] az üres tábla, abból látszik a vásárlás előtti mező. */
class BoardPicture(val style: BoardStyle, val plan: BoardPlan, val free: ImageBitmap, private val owned: ImageBitmap, val full: ImageBitmap) {
    fun with(game: Game): BoardPicture = BoardPicture(style, plan, free, owned, paint(plan, free, owned, game))

    companion object {
        fun load(context: Context, style: BoardStyle, look: Look, game: Game): BoardPicture {
            val plan = BoardPlan.of(context, style)
            val (free, owned) = style.images(look).let { (a, b) -> ImageBitmap.imageResource(context.resources, a) to ImageBitmap.imageResource(context.resources, b) }
            return BoardPicture(style, plan, free, owned, paint(plan, free, owned, game))
        }

        private fun paint(plan: BoardPlan, free: ImageBitmap, owned: ImageBitmap, game: Game): ImageBitmap {
            val image = ImageBitmap(free.width, free.height)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(free.width.toFloat(), free.height.toFloat())) {
                drawImage(free)
                units {
                    game.owners.forEach { (code, owner) -> ownedTile(plan, owned, game, code, owner) }
                    // A trófeák mezőjén csak a gazdájuk kerete látszik
                    game.trophies.forEach { (code, owner) -> frame(plan, plan[Board.cellOf(code)], game.players[owner].look) }
                }
            }
            return image
        }
    }
}

/** A rajz innen táblaegységben számol. */
inline fun DrawScope.units(block: DrawScope.() -> Unit) {
    val u = size.width / Board.WIDTH
    scale(u, u, Offset.Zero, block)
}

/** A teljes tábla képe táblaegységekben. */
fun DrawScope.board(image: ImageBitmap, alpha: Float = 1f) =
    drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(Board.WIDTH.toInt(), Board.HEIGHT.toInt()), alpha)

/** Egyetlen mező kivágva a tábla képéből, a közepe körül nyújtva. */
fun DrawScope.tile(tile: Tile, image: ImageBitmap, x: Float = 1f, y: Float = x) = withTransform({
    scale(x, y, tile.at)
}) { clipPath(tile.shape) { board(image) } }

private fun DrawScope.ownedTile(plan: BoardPlan, owned: ImageBitmap, game: Game, code: String, owner: Int) {
    val tile = plan[Board.cellOf(code)]
    val color = game.players[owner].look
    if (plan.orbit) orbit(tile, color, front = false)
    tile(tile, owned)
    if (plan.orbit) orbit(tile, color, front = true) else frame(plan, tile, color)
    stadium(plan, tile, game.level(code), color)
    if (game.hasStar(code)) goldStar(tile.at + Offset(17.5f, -16.5f), 6.5f)
}

private fun DrawScope.frame(plan: BoardPlan, tile: Tile, color: PawnColor) {
    val brush = color.brush(46f, tile.at - Offset(23f, 23f))
    if (plan.orbit) return orbit(tile, color, front = true)
    drawPath(tile.frame, if (plan.dark) Color(0xFF17130D) else Color.White, style = Stroke(plan.width + 1.7f, join = StrokeJoin.Round))
    drawPath(tile.frame, brush, style = Stroke(plan.width, join = StrokeJoin.Round))
    if (plan.dash) {
        val turn = 2 * PI.toFloat() * tile.frame.getBounds().width / 2
        drawPath(tile.frame, Color.White, style = Stroke(plan.width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, turn / 8 - 3f))))
    }
}

/** A bolygó gyűrűje: a hátsó íve a bolygó mögé, az elülső elé kerül. */
private fun DrawScope.orbit(tile: Tile, color: PawnColor, front: Boolean) {
    val r = tile.shape.getBounds().width / 2 + 7f
    val corner = tile.at + Offset(-r, -5f)
    rotate(-12f, tile.at) {
        val start = if (front) 0f else 180f
        if (front) drawArc(Color.White, start, 180f, false, corner, Size(2 * r, 16f), style = Stroke(5.4f))
        drawArc(color.brush(2 * r, corner), start, 180f, false, corner, Size(2 * r, 16f), style = Stroke(4f))
    }
}

/** Arany csillag, ha sztár játszik a klubnál. */
fun DrawScope.goldStar(at: Offset, long: Float) {
    val star = Path().apply {
        repeat(10) { i ->
            val r = if (i % 2 == 0) long else long * 0.45f
            val angle = i * PI.toFloat() / 5
            val point = at + Offset(sin(angle) * r, -cos(angle) * r)
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
    drawPath(star, Color(0xFF17130D), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(star, Color(0xFFFFD84A))
}

private val paths = mutableMapOf<String, Path>()
private fun svg(text: String): Path = synchronized(paths) { paths.getOrPut(text) { PathParser().parsePathString(text).toPath() } }

/** A mező kis stadionja a klub [level] szintjén (0–14); [size] a rajz nagyítása. */
fun DrawScope.stadium(plan: BoardPlan, tile: Tile, level: Int, color: PawnColor, size: Float = 1f) = withTransform({
    translate(tile.at.x + plan.mini.x, tile.at.y + plan.mini.y)
    scale(plan.size * size, plan.size * size, Offset.Zero)
}) { if (plan.lines != null) lineArt(level + 1, plan.lines, color.bright) else smallStadium(level + 1, color.bright) }

private fun DrawScope.oval(x: Float, y: Float, rx: Float, ry: Float, color: Color, stroke: Stroke? = null) {
    val corner = Offset(x - rx, y - ry)
    if (stroke == null) drawOval(color, corner, Size(2 * rx, 2 * ry)) else drawOval(color, corner, Size(2 * rx, 2 * ry), style = stroke)
}

/** Vonalas stadion a letisztult táblákhoz: a szintekkel gyűrűk, tető és fénysugarak jönnek. */
private fun DrawScope.lineArt(level: Int, line: Color, own: Color) {
    val pen = Stroke(1.3f, cap = StrokeCap.Round)
    oval(0f, 0f, 8f, 3.6f, own)
    if (level >= 2) drawPath(svg("M-9.5 -3.4A11 5.4 0 0 1 9.5 -3.4"), line, style = pen)
    if (level >= 4) oval(0f, 0f, 11.5f, 5.7f, line, pen)
    if (level >= 7) oval(0f, 0f, 15f, 7.8f, line, pen)
    if (level >= 10) drawPath(svg("M-15 0V3.6A15 7.8 0 0 0 15 3.6V0"), line, style = pen)
    if (level >= 13) drawPath(svg("M0 -10.5V-15M-7 -9.8L-9.4 -13.6M7 -9.8L9.4 -13.6"), line, style = pen)
}

private fun DrawScope.smallStadium(level: Int, seats: Color) {
    if (level < 4) {
        oval(0f, 3f, 16f, 7.5f, Color(0xFF1E6B33))
        oval(0f, 2f, 16f, 7.5f, Color(0xFF37AD55))
        oval(0f, 2f, 16f, 7.5f, Color.White, Stroke(0.8f))
        drawPath(svg("M0 -5.5V9.5"), Color.White, style = Stroke(0.8f))
        oval(0f, 2f, 4f, 2f, Color.White, Stroke(0.7f))
        val stand = Color(0xFFAEB4BD)
        if (level >= 2) {
            drawPath(svg("M-11 -4L-9 -11H9L11 -4Z"), stand)
            drawPath(svg("M-11 -4L-9 -11H9L11 -4Z"), Color.White, style = Stroke(0.5f))
            drawPath(svg("M-10 -6.5H10M-9.4 -8.8H9.4"), Color(0xFF555555), style = Stroke(0.8f))
        }
        if (level >= 3) {
            drawPath(svg("M-17 4L-21 -3L-14 -5L-12 -1ZM17 4L21 -3L14 -5L12 -1Z"), stand)
            drawPath(svg("M-17 4L-21 -3L-14 -5L-12 -1ZM17 4L21 -3L14 -5L12 -1Z"), Color.White, style = Stroke(0.5f))
        }
        return
    }
    if (level >= 13) oval(0f, 0f, 21f, 13f, (if (level == 15) Color(0xFFC58BFF) else Color(0xFFFFE27A)).copy(alpha = 0.45f))
    if (level >= 14) for (q in listOf(-10f, 0f, 10f)) drawPath(svg("M${q * 0.7f} -2L${q - 2.5f} -16H${q + 2.5f}Z"), Color(0x99FFF6C8))
    val wall = when {
        level < 7 -> Color(0xFF8E939B)
        level < 10 -> Color(0xFFC9CED6)
        level < 15 -> Color(0xFFE8B93A)
        else -> Color(0xFFB66BFF)
    }
    val side = svg("M-17 -1V4A17 9 0 0 0 17 4V-1Z")
    drawPath(side, wall)
    drawPath(side, Color(0x38000000))
    for (q in -12..12 step 6) {
        val y = 4.6f + 3.6f * sqrt(1 - (q / 17f) * (q / 17f))
        drawLine(Color(0x66000000), Offset(q.toFloat(), y), Offset(q.toFloat(), y + 4f), 1f)
    }
    oval(0f, -1f, 17f, 9f, wall)
    oval(0f, -1f, 17f, 9f, Color(0x99FFFFFF), Stroke(0.5f))
    oval(0f, -1f, 14.6f, 7.4f, if (level < 9) Color(0xFF5E636B) else seats)
    if (level == 7) drawPath(svg("M0 -1L-14.6 -1A14.6 7.4 0 0 0 -2 6.3Z"), seats)
    if (level == 8) drawPath(svg("M-14.6 -1A14.6 7.4 0 0 0 14.6 -1Z"), seats)
    if (level in 5..8) for (a in 20..340 step 40) {
        val angle = a * PI.toFloat() / 180
        drawLine(Color(0xFFE9ECF0), Offset(0f, -1f), Offset(14.6f * cos(angle), -1 + 7.4f * sin(angle)), 0.8f)
    }
    if (level >= 9) oval(0f, -1f, 12.6f, 6.1f, Color(0xF2FFFFFF), Stroke(1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.1f, 1.3f))))
    oval(0f, -0.6f, 9.6f, 4.3f, Color(0xFF2FA04C))
    drawLine(Color.White, Offset(0f, -4.8f), Offset(0f, 3.6f), 0.7f)
    oval(0f, -0.6f, 2.6f, 1.3f, Color.White, Stroke(0.6f))
    if (level >= 6) for (q in listOf(-15f, 15f)) {
        drawLine(Color(0xFFDDDDDD), Offset(q, -3f), Offset(q, -11f), 1.2f)
        drawRect(Color(0xFFFFF8C8), Offset(q - 3, -14f), Size(6f, 3.6f))
    }
    if (level >= 11) {
        val roof = svg("M-17 -1A17 9 0 0 1 17 -1L12.5 -2A12.5 5.6 0 0 0 -12.5 -2Z")
        drawPath(roof, Color(0xFFFFF3C4))
        drawPath(roof, Color(0xFFC99A28), style = Stroke(0.6f))
    }
    if (level >= 12) {
        val star = svg("M0 -17L1.6 -13.4L5.4 -13L2.6 -10.4L3.4 -6.8L0 -8.7L-3.4 -6.8L-2.6 -10.4L-5.4 -13L-1.6 -13.4Z")
        drawPath(star, Color(0xFFFFD43B))
        drawPath(star, Color(0xFF7A5200), style = Stroke(0.6f))
    }
}

/** A tábla képe a háttérben készül; amíg az új nincs kész, a régi látszik. */
@Composable
fun rememberBoardPicture(game: Game, style: BoardStyle, look: Look): BoardPicture? {
    val context = LocalContext.current
    var picture by remember(style, look) { mutableStateOf<BoardPicture?>(null) }
    LaunchedEffect(style, look, game.owners, game.levels, game.stars, game.talents, game.trophies) {
        val old = picture
        picture = withContext(Dispatchers.Default) { old?.with(game) ?: BoardPicture.load(context, style, look, game) }
    }
    return picture
}
