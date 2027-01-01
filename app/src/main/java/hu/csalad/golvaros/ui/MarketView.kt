package hu.csalad.golvaros.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.GameViewModel
import hu.csalad.golvaros.R
import hu.csalad.golvaros.auction
import hu.csalad.golvaros.game.STAR_LEVEL
import hu.csalad.golvaros.game.AUCTION_SECONDS
import hu.csalad.golvaros.game.Auction
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Coach
import hu.csalad.golvaros.game.Field
import hu.csalad.golvaros.game.GROWN
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Lot
import hu.csalad.golvaros.game.MAX_COACHES
import hu.csalad.golvaros.game.MAX_TALENTS
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Rules
import hu.csalad.golvaros.game.SCORER
import hu.csalad.golvaros.game.Signing
import hu.csalad.golvaros.game.StarRef
import hu.csalad.golvaros.game.TALENT_PRICE
import hu.csalad.golvaros.game.Talent
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.Ware
import hu.csalad.golvaros.game.boyNames
import hu.csalad.golvaros.game.girlNames
import hu.csalad.golvaros.game.least
import hu.csalad.golvaros.game.million
import hu.csalad.golvaros.game.money
import hu.csalad.golvaros.game.staffNames
import hu.csalad.golvaros.game.starNames
import hu.csalad.golvaros.game.starPowers
import hu.csalad.golvaros.game.talentLevels
import hu.csalad.golvaros.game.talentPowers
import hu.csalad.golvaros.show
import kotlinx.coroutines.delay

/** Mit tud a három poszt a +1 erőn felül. */
val rolePerks = listOf("jobban védi a tizenegyest", "idegenben még +1", "pontosabban lövi a tizenegyest")
private val roleImages = listOf(R.drawable.lap_kapus, R.drawable.lap_vedo, R.drawable.lap_csatar)
private val roleColors = listOf(0xFF8A6A00, 0xFF1D5F8A, 0xFFA63C00).map(::Color)
private val CoachColor = Color(0xFF17663F)
private val TalentColor = Color(0xFF7A2F86)

private fun kit(code: String): Pair<Color, Color> =
    kits.getValue(code).let { (a, b) -> Color(0xFF000000 or a.toLong()) to Color(0xFF000000 or b.toLong()) }

/** Egy mez hátulról, névvel és számmal, címer nélkül. */
@Composable
fun Shirt(color: Color, name: String, number: String, size: Dp, modifier: Modifier = Modifier) {
    val ink = if (color.luminance() > 0.45f) Color(0xFF14110B) else Color.White
    Box(modifier.size(size), contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val u = this.size.width / 200f
            fun path(vararg p: Float) = Path().apply {
                moveTo(p[0] * u, p[1] * u)
                for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
            }
            val body = path(66f, 18f, 24f, 40f, 6f, 86f, 38f, 100f, 48f, 80f, 48f, 184f, 152f, 184f, 152f, 80f, 162f, 100f, 194f, 86f, 176f, 40f, 134f, 18f)
            body.quadraticTo(100 * u, 40 * u, 66 * u, 18 * u)
            drawPath(body, color)
            val shade = path(150f, 26f, 176f, 40f, 194f, 86f, 162f, 100f, 152f, 80f, 152f, 184f, 134f, 184f)
            drawPath(shade, Color(0x22000000))
            drawPath(body, if (color.luminance() > 0.45f) Color(0xFF5B4A26) else Color.White, style = Stroke(4 * u, join = StrokeJoin.Round))
        }
        val unit = size.value / 200f
        Text(
            name, Modifier.padding(top = (unit * 50).dp).width((unit * 100).dp), color = ink, fontWeight = FontWeight.Bold,
            fontSize = (unit * minOf(20f, 170f / name.length.coerceAtLeast(1))).sp, lineHeight = (unit * 24).sp,
            textAlign = TextAlign.Center, maxLines = 1, softWrap = false
        )
        Text(
            number, Modifier.padding(top = (unit * 76).dp), color = ink, fontWeight = FontWeight.Bold,
            fontSize = (unit * 74).sp, lineHeight = (unit * 90).sp
        )
    }
}

private fun number(kind: Int): String = if (kind == SCORER) "9" else "10"

private fun Lot.title(): String = when (ware) {
    Ware.STAR -> star!!.name
    Ware.PLAYER -> staffNames[kind]
    Ware.COACH -> Coach.entries[kind].label
    Ware.TALENT -> "Fiatal tehetség"
}

private fun Lot.about(): String = when (ware) {
    Ware.STAR -> starLine(star!!.kind)
    Ware.PLAYER -> "+1 erő, és ${rolePerks[kind]}"
    Ware.COACH -> Coach.entries[kind].text
    Ware.TALENT -> "Te nevezed el, és sztárrá neveled"
}

private fun starLine(kind: Int): String =
    "${starNames[kind]}, +${starPowers[kind]} erő, " + if (kind == SCORER) "meccs után pihen egyet" else "sosem fárad el"

private fun Lot.brush(): Brush = when (ware) {
    Ware.STAR -> Brush.linearGradient(0f to Color(0xFFE9BD4B), 0.7f to kit(star!!.from).first.let { if (it.luminance() > 0.45f) Color(0xFF5B4A26) else it })
    Ware.PLAYER -> Brush.linearGradient(listOf(roleColors[kind], roleColors[kind]))
    Ware.COACH -> Brush.linearGradient(listOf(CoachColor, CoachColor))
    Ware.TALENT -> Brush.linearGradient(listOf(TalentColor, TalentColor))
}

@Composable
private fun LotPicture(lot: Lot, size: Dp) = when (lot.ware) {
    Ware.STAR -> Shirt(kit(lot.star!!.from).first, lot.star.name, number(lot.star.kind), size)
    Ware.PLAYER -> Image(painterResource(roleImages[lot.kind]), null, Modifier.size(size))
    Ware.COACH -> Image(painterResource(R.drawable.lap_edzo), null, Modifier.size(size))
    Ware.TALENT -> Image(painterResource(R.drawable.lap_tehetseg), null, Modifier.size(size))
}

/** Az igazolási iroda: a piac, a saját csapatok és az akadémia. Nézni bárki bármikor nézheti. */
@Composable
fun MarketOverlay(vm: GameViewModel, game: Game, me: Int, onClose: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val look = LocalLook.current
    val mine = vm.myTurn && !vm.busy
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides look.text) { Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(look.top, look.bottom)))
            .pointerInput(Unit) { detectTapGestures { } }.safeDrawingPadding().padding(horizontal = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GoldText("Igazolási iroda", 22.sp, Modifier.weight(1f))
            if (me in game.players.indices) Text(money(game.players[me].money), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color(0xFFF0CC6A))
        }
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Piac", "Csapataim", "Akadémia").forEachIndexed { i, name ->
                Choice(tab == i, { tab = i }, Modifier.weight(1f)) { Text(name, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (tab) {
                0 -> Market(vm, game, me, mine)
                1 -> Teams(vm, game, me, mine)
                else -> Academy(vm, game, me, mine)
            }
            Spacer(Modifier.height(4.dp))
        }
        GoldButton(onClose, Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Vissza a táblához", fontWeight = FontWeight.Bold) }
    } }
}

@Composable
private fun Market(vm: GameViewModel, game: Game, me: Int, mine: Boolean) {
    var picked by remember { mutableStateOf<Int?>(null) }
    val open = mine && game.phase == Phase.UPGRADE && !game.signed
    Text(
        when {
            game.signed && game.turn == me -> "Ebben a körben már igazoltál. A lapokat a következő körödben is nézheted."
            open && game.sale -> "Az IGAZ mezőn jártál: most minden lap féláron van! Egyet vihetsz."
            open -> "Egy lapot vihetsz ebben a körben. Mind ugyanezt az öt lapot látjátok."
            else -> "Mind ugyanezt az öt lapot látjátok. Igazolni a köröd végén lehet, a fejlesztésnél."
        },
        fontSize = 14.sp, lineHeight = 19.sp
    )
    game.market.withIndex().chunked(2).forEach { pair ->
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { (i, lot) -> LotCard(game, lot, open, Modifier.weight(1f).fillMaxHeight()) { picked = i } }
        }
    }
    picked?.let { i ->
        val lot = game.market.getOrNull(i) ?: return@let
        if (lot.sold != null) return@let
        SignDialog(game, lot, { picked = null }) { code, name, girl ->
            picked = null
            vm.act { Rules.sign(it, i, code, name, girl) }
        }
    }
}

@Composable
private fun LotCard(game: Game, lot: Lot, open: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val price = game.lotPrice(lot)
    val full = game.copy(sale = false).lotPrice(lot.copy(half = false))
    val fits = game.lotClubs(lot).any { game.canSignLot(lot, it) }
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(lot.brush())) {
        Column(Modifier.padding(12.dp).fillMaxWidth().graphicsLayer { alpha = if (lot.sold != null) 0.3f else 1f }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                LotPicture(lot, 92.dp)
                if (price < full) Surface(color = Color(0xFFE2231A), contentColor = Color.White, shape = RoundedCornerShape(8.dp)) {
                    Text("Féláron", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Text(lot.ware.label, color = Color.White, fontSize = 12.sp)
            Text(lot.title(), color = Color.White, fontSize = if (lot.title().length > 13) 14.sp else 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Text(lot.about(), color = Color.White, fontSize = 13.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(4.dp).weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                if (price < full) Text(money(full), Modifier.padding(end = 6.dp), color = Color.White, fontSize = 13.sp, textDecoration = TextDecoration.LineThrough)
                Text(money(price), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            if (lot.sold == null && open) {
                if (fits) GoldButton(onPick, Modifier.fillMaxWidth().padding(top = 6.dp)) { Text("Leigazolom", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1) }
                else Text(why(game, lot, price), Modifier.padding(top = 6.dp).heightIn(min = 46.dp), color = Color.White, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
        lot.sold?.let {
            Text(
                "${game.players[it].name}\nvitte el!", Modifier.align(Alignment.Center).rotate(-12f), color = Color.White, fontSize = 20.sp,
                lineHeight = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            )
        }
    }
}

/** Miért nem vihető most a lap. */
private fun why(game: Game, lot: Lot, price: Int): String = when {
    game.lotClubs(lot).isNotEmpty() -> "Nincs rá elég pénzed (${money(price)})"
    game.clubsOf(game.turn).isEmpty() -> "Előbb kell egy klub"
    lot.ware == Ware.STAR -> "Kell hozzá egy Stadion (4. szint)"
    lot.ware == Ware.PLAYER -> "Ilyened már minden klubban van"
    lot.ware == Ware.COACH -> "Már $MAX_COACHES edződ van"
    else -> "Most nincs hely az akadémián"
}

/** Klubválasztás az új igazoláshoz; tehetségnél a nevét is meg kell adni. */
@Composable
private fun SignDialog(game: Game, lot: Lot, onClose: () -> Unit, onSign: (String, String, Boolean) -> Unit) {
    var girl by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(boyNames.random()) }
    AlertDialog(
        onDismissRequest = onClose, modifier = Modifier.imePadding(),
        title = { Text(if (lot.ware == Ware.TALENT) "Új tehetség" else "${lot.title()}: melyik klubodhoz?", fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lot.ware == Ware.TALENT) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choice(!girl, { if (girl) { girl = false; name = boyNames.random() } }, Modifier.weight(1f)) { Text("Fiú") }
                        Choice(girl, { if (!girl) { girl = true; name = girlNames.random() } }, Modifier.weight(1f)) { Text("Lány") }
                    }
                    OutlinedTextField(name, { name = it.take(12) }, Modifier.fillMaxWidth(), label = { Text("A neve, ez lesz a mezén") }, singleLine = true)
                    Text("Melyik klubodnál nevelkedjen?", fontWeight = FontWeight.Bold)
                }
                game.lotClubs(lot).sortedByDescending { game.power(it) }.forEach { club ->
                    LineButton({ onSign(club.code, name, girl) }, Modifier.fillMaxWidth(), game.canSignLot(lot, club)) {
                        Column(Modifier.weight(1f)) {
                            Text(club.name, fontWeight = FontWeight.Bold)
                            val note = when {
                                lot.ware == Ware.STAR && club.code in game.stars -> "${game.starName(club.code)} helyére, érte ${money(game.refund(club.code))} jár"
                                lot.ware == Ware.STAR && lot.star!!.from == club.code -> "🏠 Hazatérő: még +1 erő!"
                                lot.ware == Ware.COACH -> game.coaches[club.code]?.let { "${it.label} helyére" }
                                lot.ware == Ware.PLAYER && game.staffOf(club.code).size == 2 -> "🤝 Összeáll a csapat: még +1 erő!"
                                else -> null
                            }
                            if (note != null) Text(note, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                        Text("Erő +${game.power(club)}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Mégse") } }
    )
}

@Composable
private fun Teams(vm: GameViewModel, game: Game, me: Int, mine: Boolean) {
    if (me !in game.players.indices) return
    val clubs = game.clubsOf(me).sortedByDescending { game.power(it) }
    val can = mine && (game.phase == Phase.ROLL || game.phase == Phase.UPGRADE)
    var moving by remember { mutableStateOf<String?>(null) }
    if (clubs.isEmpty()) Text("Még nincs klubod.")
    else Text(
        "Edzőid: ${game.coachesOf(me)} / $MAX_COACHES. Körönként egy sztárt ingyen átvihetsz egy másik klubodhoz, ahol már van Stadion.",
        fontSize = 14.sp, lineHeight = 19.sp
    )
    clubs.forEach { club ->
        val color = club.hue!!.color
        Surface(color = LocalLook.current.panel, contentColor = LocalLook.current.text, shape = RoundedCornerShape(16.dp)) {
            Column {
                Row(Modifier.fillMaxWidth().background(color).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(club.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(game.coaches[club.code]?.let { "Edző: ${it.label}" } ?: "Még nincs edzője", color = Color.White, fontSize = 13.sp)
                    }
                    Text("${game.power(club)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 30.sp)
                    Text(" erő", color = Color.White, fontSize = 13.sp)
                }
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    staffNames.forEachIndexed { i, name ->
                        Slot(name, i in game.staffOf(club.code), Modifier.weight(1f)) { Image(painterResource(roleImages[i]), null, Modifier.size(56.dp)) }
                    }
                    val star = game.starOf(club.code)
                    Slot(star?.name ?: "Sztár", star != null, Modifier.weight(1f)) { Shirt(kit(club.code).first, star?.name ?: "", star?.let { number(it.kind) } ?: "?", 56.dp) }
                    game.talents.filter { it.club == club.code }.forEach { t ->
                        Slot(t.name, true, Modifier.weight(1f)) { if (t.grown) Shirt(kit(club.code).first, t.name, "11", 56.dp) else Image(painterResource(R.drawable.lap_tehetseg), null, Modifier.size(56.dp)) }
                    }
                }
                val extras = listOfNotNull(
                    "🤝 Összeszokott csapat, +1".takeIf { game.staffOf(club.code).size == staffNames.size },
                    "🏠 Hazatérő sztár, +1".takeIf { game.starOf(club.code)?.from == club.code },
                    "Sztár a 4. szinttől jöhet".takeIf { game.level(club.code) < STAR_LEVEL }
                )
                if (extras.isNotEmpty()) Text(extras.joinToString("  "), Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp), fontSize = 13.sp, lineHeight = 18.sp)
                val targets = clubs.filter { it != club && game.level(it.code) >= STAR_LEVEL }
                if (club.code in game.stars && targets.isNotEmpty()) LineButton(
                    { moving = club.code }, Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 10.dp), can && !game.moved
                ) { Text(if (game.moved && game.turn == me) "Ebben a körben már volt átvitel" else "${game.starName(club.code)} átviszem", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
    moving?.let { from ->
        MoveDialog(game, "${game.starName(from)} hová menjen?", clubs.filter { it.code != from && game.level(it.code) >= STAR_LEVEL }, { c ->
            listOfNotNull(game.starName(c.code)?.let { "Helyet cserél vele: $it" }, "🏠 Hazatérő: még +1 erő!".takeIf { game.starOf(from)?.from == c.code }).joinToString(" ").ifEmpty { null }
        }, { moving = null }) { to -> moving = null; vm.act { Rules.moveStar(it, from, to) } }
    }
}

@Composable
private fun Slot(label: String, has: Boolean, modifier: Modifier, picture: @Composable () -> Unit) {
    Column(modifier.graphicsLayer { alpha = if (has) 1f else 0.28f }, horizontalAlignment = Alignment.CenterHorizontally) {
        picture()
        Text(label, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MoveDialog(game: Game, title: String, clubs: List<Field>, note: (Field) -> String?, onClose: () -> Unit, onPick: (String) -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title, fontSize = 18.sp) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            clubs.forEach { club ->
                LineButton({ onPick(club.code) }, Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(club.name, fontWeight = FontWeight.Bold)
                        note(club)?.let { Text(it, fontSize = 12.sp, lineHeight = 16.sp) }
                    }
                    Text("Erő +${game.power(club)}")
                }
            }
        }
    },
    confirmButton = { TextButton(onClick = onClose) { Text("Mégse") } }
)

@Composable
private fun Academy(vm: GameViewModel, game: Game, me: Int, mine: Boolean) {
    if (me !in game.players.indices) return
    val own = game.talentsOf(me)
    val can = mine && (game.phase == Phase.ROLL || game.phase == Phase.UPGRADE)
    var moving by remember { mutableStateOf<Talent?>(null) }
    Text(
        "Nevelkedik: ${own.count { !it.grown }} / $MAX_TALENTS. Új tehetséget a piacon indíthatsz. ${game.growTime(null)} körönként lép egy szintet, a Tanár edzőnél eggyel hamarabb.",
        fontSize = 14.sp, lineHeight = 19.sp
    )
    if (own.isEmpty()) Text("Még nincs tehetséged. Akit felnevelsz, abból +5 erős saját sztár lesz!", fontWeight = FontWeight.Bold)
    own.forEach { t ->
        val club = t.club?.let { Board.clubs.getValue(it) }
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Shirt(club?.let { kit(it.code).first } ?: Color(0xFF777777), t.name, "11", 84.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(club?.name ?: "Most nincs csapata, vidd egy klubodhoz!", fontSize = 13.sp)
                    Text("${talentLevels[t.level]}, +${talentPowers[t.level]} erő" + (if (t.goals > 0) ", ${t.goals} gól" else ""), fontSize = 14.sp, color = Color(0xFFFFE594), fontWeight = FontWeight.Bold)
                }
            }
            if (!t.grown) {
                val need = game.growTime(t.club)
                val left = (need - t.age).coerceAtLeast(1)
                LinearProgressIndicator({ (t.level + t.age.toFloat() / need) / GROWN }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Text("Még $left kör, és ${talentLevels[t.level + 1].lowercase()} lesz (+${talentPowers[t.level + 1]} erő).", fontSize = 13.sp)
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineButton({ moving = t }, Modifier.weight(1f), can && game.clubsOf(me).any { it.code != t.club }) { Text("Átviszem", maxLines = 1) }
                if (t.grown) LineButton({ vm.act { Rules.sellTalent(it, t.id) } }, Modifier.weight(1f), can) { Text("Eladom, +$TALENT_PRICE M", maxLines = 1, fontSize = 13.sp) }
            }
        }
    }
    moving?.let { t ->
        MoveDialog(game, "${t.name} hová menjen?", game.clubsOf(me).filter { it.code != t.club }.sortedByDescending { game.power(it) }, { c ->
            (if (t.grown) game.grown(c.code) else game.junior(c.code))?.let { "Helyet cserél vele: ${it.name}" }
        }, { moving = null }) { to -> moving = null; vm.act { Rules.moveTalent(it, t.id, to) } }
    }
}

// --- Határidőnap

@Composable
private fun StarRow(star: StarRef, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Shirt(kit(star.from).first, star.name, number(star.kind), 78.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(star.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 20.sp)
            content()
        }
    }
}

/** Titkos licit; aki végzett, az látja, kire várnak még. */
@Composable
fun BidOverlay(vm: GameViewModel, game: Game, auction: Auction) {
    val me = vm.myIndex
    val mine = vm.bidding
    var bids by remember(auction.seq) { mutableStateOf(auction.stars.map { 0 }) }
    var left by remember(auction.seq) { mutableIntStateOf(AUCTION_SECONDS) }
    LaunchedEffect(auction.seq, mine) {
        while (mine && left > 0) { delay(1_000); left-- }
        // Ha egyszerre többen küldték be, újra próbálja
        while (mine) { vm.bid(bids); delay(2_500) }
    }
    val cash = game.players.getOrNull(me)?.money ?: 0
    Overlay {
        GoldText("Határidőnap", 28.sp)
        if (mine) {
            Text(
                "Titkos licit: írd be, ki mennyit ér neked! Csak a nyertes fizet, annyit, amennyit beírt.",
                color = Color.White, fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center
            )
            LinearProgressIndicator({ left / AUCTION_SECONDS.toFloat() }, Modifier.fillMaxWidth(), color = Color(0xFFE2231A))
            auction.stars.forEachIndexed { i, star ->
                StarRow(star) {
                    Text(starLine(star.kind) + ". Legalább ${money(star.least)}", color = Color(0xFFD9CFB4), fontSize = 12.sp, lineHeight = 16.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val step = million(5)
                        LineButton({ bids = bids.toMutableList().also { it[i] = if (it[i] > star.least) it[i] - step else 0 } }, Modifier.width(58.dp), bids[i] > 0) { Text("−", fontSize = 20.sp) }
                        Text(if (bids[i] == 0) "Nem kell" else money(bids[i]), Modifier.weight(1f), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        val more = if (bids[i] == 0) star.least else step
                        LineButton({ bids = bids.toMutableList().also { it[i] += more } }, Modifier.width(58.dp), bids.sum() + more <= cash) { Text("+", fontSize = 20.sp) }
                    }
                }
            }
            GoldButton({ vm.bid(bids) }, Modifier.fillMaxWidth(), !vm.busy) {
                Text(if (bids.sum() == 0) "Most nem licitálok" else "Beadom: összesen ${money(bids.sum())}", fontWeight = FontWeight.Bold)
            }
        } else {
            auction.stars.forEach { star -> StarRow(star) { Text(starLine(star.kind), color = Color(0xFFD9CFB4), fontSize = 13.sp, lineHeight = 17.sp) } }
            val waiting = game.bidders().map { game.players[it].name }
            if (me in game.players.indices && !game.canBid(me)) Text("Te most nem licitálhatsz: Stadion (4. szint) és elég pénz kell hozzá.", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
            Text("Még gondolkodik: ${waiting.joinToString()}", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

/** A licit eredménye: sorban kiderül, ki mennyit írt be. */
@Composable
fun AuctionOverlay(game: Game, auction: Auction) {
    val total = game.settings.tempo.auction
    var shown by remember(auction.seq) { mutableIntStateOf(0) }
    LaunchedEffect(auction.seq) { repeat(auction.stars.size) { delay(total / 5); shown = it + 1 } }
    Overlay {
        GoldText("A licit eredménye", 26.sp)
        auction.stars.forEachIndexed { i, star ->
            val best = auction.winners.getOrNull(i)
            StarRow(star) {
                if (shown <= i) Text("…", color = Color.White, fontSize = 22.sp)
                else {
                    val all = game.players.indices.filter { (auction.bids[it]?.getOrNull(i) ?: 0) > 0 }.sortedByDescending { auction.bids.getValue(it)[i] }
                    val top = all.maxOfOrNull { auction.bids.getValue(it)[i] } ?: 1
                    if (all.isEmpty()) Text("Senki nem kérte.", color = Color(0xFFD9CFB4), fontSize = 14.sp)
                    all.forEach { p ->
                        val bid = auction.bids.getValue(p)[i]
                        Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(game.players[p].name, Modifier.width(64.dp), color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(Modifier.fillMaxWidth((0.4f + 0.6f * bid / top)).clip(RoundedCornerShape(6.dp)).background(if (p == best) Color(0xFFF0CC6A) else Color(0xFF5B4A26)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                Text(money(bid), color = if (p == best) Color(0xFF2B1D00) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                    if (best != null) Text(
                        "${game.players[best].name} viszi" + (auction.clubs[i]?.let { ", új klubja: ${Board.clubs.getValue(it).name}" }.orEmpty()),
                        color = Color(0xFFFFE594), fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// --- Bemutató

/** Az új igazolás ünneplése: reflektorok, konfetti, és a mezen már ott a neve. */
@Composable
fun SigningOverlay(game: Game, signing: Signing) {
    val tempo: Tempo = game.settings.tempo
    val rise = remember(signing.seq) { Animatable(0f) }
    var clock by remember(signing.seq) { mutableStateOf(0L) }
    LaunchedEffect(signing.seq) { rise.animateTo(1f, tween((tempo.show(signing) * 0.38f).toInt().coerceAtLeast(1), easing = FastOutSlowInEasing)) }
    LaunchedEffect(signing.seq) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { clock = it - start }
    }
    val club = Board.clubs.getValue(signing.club)
    val color = kit(club.code).first
    val star = signing.ware == Ware.STAR || signing.kind == GROWN && signing.ware == Ware.TALENT
    Box(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(color, Color(0xFF070604)))).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Két mozgó reflektor felülről
            listOf(0.12f to 1f, 0.88f to -1f).forEach { (x, side) ->
                val swing = kotlin.math.sin(clock / 700f) * 14f * side
                val top = Offset(size.width * x, -20f)
                rotate(swing - 14f * side, top) {
                    val w = size.width * 0.22f
                    drawPath(
                        Path().apply { moveTo(top.x, top.y); lineTo(top.x - w, size.height); lineTo(top.x + w, size.height); close() },
                        Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x00FFFFFF)))
                    )
                }
            }
            if (rise.value > 0.6f) confetti(clock, color)
        }
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.graphicsLayer {
                translationY = (1 - rise.value) * size.height * 2.2f
                rotationY = (1 - rise.value) * 540f
                cameraDistance = 14f * density
                alpha = (rise.value * 4).coerceAtMost(1f)
            }) {
                when {
                    signing.ware == Ware.COACH -> Image(painterResource(R.drawable.lap_edzo), null, Modifier.size(200.dp))
                    star -> Shirt(color, signing.name, if (signing.ware == Ware.TALENT) "11" else number(signing.kind), 250.dp)
                    else -> Image(painterResource(R.drawable.lap_tehetseg), null, Modifier.size(200.dp))
                }
            }
            Column(
                Modifier.graphicsLayer { alpha = ((rise.value - 0.8f) * 5).coerceIn(0f, 1f) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            GoldText(signing.name, 34.sp)
            val who = game.players[signing.player].name
            Text(
                when {
                    signing.ware == Ware.TALENT && star -> "Saját nevelésű sztár lett!"
                    signing.ware == Ware.TALENT -> "Új tehetség az akadémián"
                    signing.ware == Ware.COACH -> Coach.entries[signing.kind].text
                    else -> "Új igazolás!"
                },
                color = Color.White, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            )
            Text("${club.name}, $who klubja", color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
            if (signing.after > signing.before) Text("Erő: ${signing.before} → ${signing.after}", color = Color(0xFFFFE594), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
