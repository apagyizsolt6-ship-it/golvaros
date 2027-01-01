package hu.csalad.golvaros.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.input.pointer.pointerInput
import hu.csalad.golvaros.Banner
import hu.csalad.golvaros.game.MissionResult
import hu.csalad.golvaros.game.SeasonReport
import hu.csalad.golvaros.game.seasonPrizes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.csalad.golvaros.Talk
import hu.csalad.golvaros.Timeline
import hu.csalad.golvaros.GameViewModel
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Trade
import hu.csalad.golvaros.game.Group
import hu.csalad.golvaros.game.Kind
import hu.csalad.golvaros.game.HUE_LIMIT
import hu.csalad.golvaros.game.RACE_REWARD
import hu.csalad.golvaros.game.Race
import hu.csalad.golvaros.game.MAX_GOLD
import hu.csalad.golvaros.game.Crazy
import hu.csalad.golvaros.game.FINAL_REWARD
import hu.csalad.golvaros.game.TROPHY_PRICE
import hu.csalad.golvaros.game.TROPHY_WORTH
import hu.csalad.golvaros.game.Wheel
import hu.csalad.golvaros.game.Clash
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Rules
import hu.csalad.golvaros.game.Build
import hu.csalad.golvaros.game.MAX_LEVEL
import hu.csalad.golvaros.game.COMPLEX
import hu.csalad.golvaros.game.capacity
import hu.csalad.golvaros.game.perk
import hu.csalad.golvaros.game.levelNames
import hu.csalad.golvaros.build
import hu.csalad.golvaros.clash
import hu.csalad.golvaros.night
import hu.csalad.golvaros.wheel
import hu.csalad.golvaros.game.Tempo
import hu.csalad.golvaros.game.millis
import android.os.SystemClock
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.mutableLongStateOf
import hu.csalad.golvaros.game.million
import hu.csalad.golvaros.game.money
import hu.csalad.golvaros.game.staffNames
import hu.csalad.golvaros.game.starNames
import hu.csalad.golvaros.game.Field
import hu.csalad.golvaros.game.ARENA
import hu.csalad.golvaros.game.starPowers
import hu.csalad.golvaros.game.starPrice
import hu.csalad.golvaros.game.starsOf
import hu.csalad.golvaros.game.Auction
import hu.csalad.golvaros.game.KICK_MILLIS
import hu.csalad.golvaros.game.Kick
import hu.csalad.golvaros.game.MAX_COACHES
import hu.csalad.golvaros.game.Signing
import hu.csalad.golvaros.game.StarRef
import hu.csalad.golvaros.game.WIN_MILLIS
import hu.csalad.golvaros.game.talentLevels
import hu.csalad.golvaros.game.talentPowers
import hu.csalad.golvaros.auction
import hu.csalad.golvaros.show
import hu.csalad.golvaros.game.upgradePrice
import hu.csalad.golvaros.net.Room
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun GameScreen(vm: GameViewModel, room: Room) {
    val game = room.game
    var field by remember { mutableStateOf<Int?>(null) }
    var player by remember { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var mission by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf<Field?>(null) }
    // Aki felépítette a Focikomplexumot, az építkezés után rögtön nevet adhat neki
    var asked by remember { mutableIntStateOf(game.build?.seq ?: 0) }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // A gombok csak akkor jelennek meg, amikor a bábu már megérkezett
    val seq = game.rollSeq + (game.move?.seq ?: 0) + (game.wheel?.seq ?: 0) + game.matchSeq + game.clashSeq + (game.build?.seq ?: 0) +
        (game.kick?.seq ?: 0) + (game.signing?.seq ?: 0) + (game.auction?.let { it.seq * 2 - (if (it.open) 1 else 0) } ?: 0)
    var arrived by remember { mutableIntStateOf(seq) }
    // Az utoljára lejátszott állás; a pénz is ezt mutatja, hogy ne árulja el előre a meccs végét
    var settled by remember { mutableStateOf(game) }
    var spinning by remember { mutableStateOf<Wheel?>(null) }
    var kicking by remember { mutableStateOf<Derby?>(null) }
    var kickoff by remember { mutableLongStateOf(0L) }
    var drawing by remember { mutableStateOf<Clash?>(null) }
    var building by remember { mutableStateOf<Build?>(null) }
    // A meccs a tizenegyesekig és azok végéig ugyanazon a pályán zajlik
    var arena by remember { mutableStateOf<Derby?>(null) }
    var kick by remember { mutableStateOf<Kick?>(null) }
    var kicked by remember { mutableLongStateOf(0L) }
    var won by remember { mutableStateOf(false) }
    var signing by remember { mutableStateOf<Signing?>(null) }
    var auction by remember { mutableStateOf<Auction?>(null) }
    var market by remember { mutableStateOf(false) }
    // Amit a tábla mutat: az építkezés közben vált át az új állásra
    var revealed by remember { mutableStateOf(game) }
    val stage = remember { BoardStage() }
    var mode by remember { mutableStateOf<BoardMode?>(null) }
    var modes by remember { mutableStateOf(false) }
    var viewer by remember { mutableIntStateOf(vm.myIndex.coerceAtLeast(0)) }
    val tempo = game.settings.tempo
    val context = LocalContext.current
    // A stadionrajzoló és a 3D-s pálya előre betölt, hogy az első meccs is azonnal induljon
    LaunchedEffect(Unit) {
        StadiumPage.view(context)
        delay(1_500)
        if (vm.solid) DerbyPage.view(context)
    }
    var played by remember { mutableStateOf(game) }
    LaunchedEffect(game) {
        val now = SystemClock.elapsedRealtime()
        if (played.players.size == game.players.size) stage.play(played, game, now)
        // Új esemény jött, a nézet ne takarja el
        if (played.matchSeq != game.matchSeq || played.wheel?.seq != game.wheel?.seq || played.build?.seq != game.build?.seq || (played.turn != game.turn && game.turn == vm.myIndex)) mode = null
        played = game
    }
    LaunchedEffect(seq) {
        spinning = null
        kicking = null
        drawing = null
        building = null
        kick = null
        won = false
        signing = null
        auction = null
        if (game.phase != Phase.PENALTY && game.kick?.seq == settled.kick?.seq) arena = null
        stage.night = null
        if (stage.zoom.value > 0f) stage.zoom.snapTo(0f)
        if (seq != arrived) {
            val time = Timeline(settled, game)
            revealed = settled
            delay(time.landed)
            time.derby?.let {
                field = null
                stage.spotlight(it, tempo.night)
                kickoff = SystemClock.elapsedRealtime()
                kicking = it
                arena = it
                delay(it.millis)
                kicking = null
                if (it.match!!.reel < 0) arena = null
            }
            time.kick?.let {
                field = null
                if (arena == null) { arena = game.derby; kickoff = SystemClock.elapsedRealtime() }
                kicked = SystemClock.elapsedRealtime()
                kick = it
                delay(KICK_MILLIS)
                if (time.won) {
                    kicked = SystemClock.elapsedRealtime()
                    won = true
                    kick = null
                    delay(WIN_MILLIS)
                    won = false
                    arena = null
                }
                kick = null
            }
            time.wheel?.let {
                spinning = it
                delay(tempo.wheel)
                spinning = null
            }
            time.build?.let {
                field = null
                val length = tempo.build(it.level)
                if (length > 0) {
                    building = it
                    delay(length)
                    revealed = game
                    building = null
                }
            }
            time.clash?.let {
                drawing = it
                delay(tempo.clash)
                drawing = null
            }
            time.signing?.let {
                val length = tempo.show(it)
                if (length > 0) {
                    field = null
                    market = false
                    signing = it
                    delay(length)
                    signing = null
                }
            }
            time.auction?.let {
                field = null
                market = false
                auction = it
                delay(tempo.auction)
                auction = null
            }
            arrived = seq
        }
    }
    LaunchedEffect(game, arrived) {
        if (arrived == seq) {
            settled = game
            revealed = game
            // Aki közben lépett vissza, az is a pályán találja magát
            if (game.phase == Phase.PENALTY && arena == null) { kickoff = SystemClock.elapsedRealtime() - 600_000L; arena = game.derby }
        }
    }
    LaunchedEffect(game.turn, game.phase == Phase.UPGRADE) { if (game.turn != vm.myIndex) market = false }

    BackHandler { leaving = true }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            game.players.indices.forEach { i ->
                PlayerChip(if (arrived == seq) game else settled, i, game.players[i].id in vm.missing, Modifier.weight(1f), mode == BoardMode.OWNERS && viewer == i) {
                    if (mode == BoardMode.OWNERS) viewer = i else player = i
                }
            }
        }
        Box(Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            BoardView(
                game, if (arrived == seq) game else revealed, vm.board, stage, vm.myIndex.coerceAtLeast(0), vm.follow,
                mode, viewer, vm.history, onEnd = { mode = null }
            ) { cell -> field = cell }
        }
        if (game.phase == Phase.OVER && arrived == seq) {
            Results(vm, game)
        } else {
            Controls(vm, game, arrived == seq, onMission = { mission = true }, onModes = { modes = true }, onMarket = { market = true }) { menu = true }
        }
        Spacer(Modifier.height(6.dp))
    }

    spinning?.let { WheelOverlay(it, game.players[it.player].name, tempo) }
    arena?.let { derby ->
        val match = derby.match ?: return@let
        val prize = game.log.lastOrNull { "nyert, +" in it }?.substringAfterLast(". ").orEmpty()
        val solid = vm.solid && !DerbyPage.broken
        // Az erőket a meccs előtti állásból mutatja, a győztes ugyanis közben új játékost kap
        if (solid) DerbyOverlay(settled, derby, prize, vm.sound && vm.speaking, kickoff)
        else if (kicking != null) MatchOverlay(settled, derby, match, prize)
        if (kicking == null && (arrived == seq || kick != null || won)) PenaltyPad(vm, game, derby, kick, kicked, won, prize, solid)
    }
    if (market) MarketOverlay(vm, game, vm.myIndex) { market = false }
    building?.let { BuildOverlay(settled, game, it) }
    drawing?.let { ClashOverlay(game, it) }
    if (game.phase == Phase.AUCTION && arrived == seq) game.auction?.let { BidOverlay(vm, game, it) }
    signing?.let { SigningOverlay(game, it) }
    auction?.let { AuctionOverlay(game, it) }
    if (game.phase == Phase.OVER && game.settings.quest && arrived == seq) {
        Confetti(game.players[game.ranking().first()].look.main, 9_000)
    }
    vm.banner?.let { BannerOverlay(it, game.crazy, game.race) }
    if (vm.choosing && game.phase == Phase.CHOOSE) QuestPicker(vm, game)
    if (game.pausedBy != null && game.playing) PauseOverlay(vm, game) { vm.close() }

    // Csak a most érkező szezonzárást mutatja, a régit belépéskor nem
    val season = game.report?.season ?: 0
    var seenSeason by remember { mutableIntStateOf(season) }
    val report = game.report?.takeIf { game.playing && season != seenSeason }
    if (report != null) {
        SeasonDialog(game, report) { seenSeason = season }
    } else if ((vm.newMission || mission) && game.settings.quest) {
        QuestDialog(vm, game, vm.myIndex) { vm.newMission = false; mission = false }
    } else if (vm.newMission || mission) {
        MissionDialog(game, vm.myIndex) { vm.newMission = false; mission = false }
    }

    LaunchedEffect(building, arrived) {
        val done = game.build ?: return@LaunchedEffect
        if (building != null || arrived != seq || done.seq == asked) return@LaunchedEffect
        asked = done.seq
        if (done.player == vm.myIndex && done.level == COMPLEX && done.code !in game.stadiums) naming = Board.clubs.getValue(done.code)
    }
    naming?.let { club -> NameDialog(club, game.stadiums[club.code], { naming = null }) { vm.nameStadium(club.code, it) } }
    field?.let { cell -> FieldDialog(game, cell, vm.myIndex, { naming = it }) { field = null } }
    player?.let { index ->
        PlayerDialog(game, index, onClub = { code -> player = null; field = Board.cellOf(code) }) { player = null }
    }
    if (modes) ModeDialog(vm, game, { modes = false; viewer = vm.myIndex.coerceAtLeast(0); mode = it }) { modes = false }
    if (menu) MenuDialog(vm, room, onLeave = { menu = false; leaving = true }) { menu = false }
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        title = { Text("Kilépsz a játékból?") },
        text = {
            Text(
                if (game.settings.substitute) "Később visszatérhetsz. Amíg nem vagy itt, 60 másodperc után a gép játszik helyetted."
                else "Később visszatérhetsz. Amíg nem vagy itt, kimaradsz a köreidből."
            )
        },
        confirmButton = { TextButton(onClick = { vm.close() }) { Text("Kilépés") } },
        dismissButton = { TextButton(onClick = { leaving = false }) { Text("Maradok") } }
    )
}

@Composable
private fun PlayerChip(game: Game, index: Int, missing: Boolean, modifier: Modifier, watched: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    val p = game.players[index]
    val active = watched || (game.playing && game.turn == index)
    // A pénz számolva nő vagy fogy; közben egész milliókat mutat
    val rolling by animateIntAsState(p.money, if (game.settings.tempo == Tempo.OFF) snap() else tween(900), label = "pénz")
    val cash = if (rolling == p.money) rolling else rolling / 2 * 2
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (active) p.look.bright.copy(alpha = 0.4f) else look.panel,
        contentColor = look.text,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) p.look.bright else look.line.copy(alpha = 0.4f))
    ) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            val robot = p.bot ?: game.settings.substituteLevel.takeIf { p.away || (missing && game.settings.substitute) }
            Box {
                PawnImage(p, Modifier.height(36.dp))
                if (robot != null) Image(
                    painterResource(robot.image), "Gép játszik",
                    Modifier.size(18.dp).align(Alignment.BottomEnd)
                )
            }
            Spacer(Modifier.width(3.dp))
            Column {
                Text(p.name, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(money(cash), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SmallButton(label: String, onClick: () -> Unit) =
    TextButton(onClick, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(label, maxLines = 1) }

@Composable
private fun Controls(
    vm: GameViewModel, game: Game, ready: Boolean, onMission: () -> Unit, onModes: () -> Unit, onMarket: () -> Unit, onMenu: () -> Unit
) {
    val mine = vm.myTurn
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val title = when {
                vm.me?.away == true -> "Most a gép játszik helyetted"
                game.phase == Phase.CHOOSE -> "Küldetésválasztás"
                game.phase == Phase.AUCTION -> "Határidőnap"
                game.phase == Phase.PENALTY -> "Tizenegyes!"
                game.phase == Phase.REVEAL && !mine -> "Megvan a győztes!"
                mine -> "Te jössz!"
                game.actor != game.turn -> "${game.players[game.actor].name} dönt"
                else -> "${game.current.name} jön"
            }
            GoldText(title, 17.sp, Modifier.weight(1f))
            if (vm.me?.mission != null || vm.me?.quest != null) SmallButton("Küldetés", onMission)
            SmallButton("Nézet", onModes)
            SmallButton("Menü", onMenu)
        }
        game.crazy?.let {
            Text("${it.title}: ${it.text}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFED6FA3))
        }
        game.race?.let {
            Text("🏁 Városi verseny: aki először ${it.text}, $RACE_REWARD M-t kap!", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7FD8FF))
        }
        val lines = when {
            vm.talk != Talk.OFF && vm.caption.isNotEmpty() -> listOf(vm.caption)
            ready -> game.log.takeLast(2)
            else -> listOf("Mozgás a pályán…")
        }
        val tired = game.players.filter { it.enough }
        if (tired.isNotEmpty() && game.playing && vm.me?.enough == false) Text(
            "${tired.joinToString { it.name }} befejezné a játékot. Ha te is: Menü, Fejezzük be.",
            fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE594)
        )
        Column(Modifier.heightIn(min = 38.dp)) {
            lines.forEach { Text(it, fontSize = 13.sp, lineHeight = 18.sp) }
        }
        Spacer(Modifier.height(8.dp))
        val enabled = !vm.busy
        when {
            vm.me?.away == true -> GoldButton({ vm.setAway(false) }, Modifier.fillMaxWidth(), enabled) {
                Text("Visszaveszem", fontWeight = FontWeight.Bold)
            }
            !mine || !ready -> Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.CenterStart) {
                if (ready && game.phase !in setOf(Phase.CHOOSE, Phase.REVEAL, Phase.AUCTION, Phase.PENALTY)) LineButton(onMarket, Modifier.fillMaxWidth()) { Text("Igazolási iroda") }
                if (game.phase == Phase.CHOOSE) Text(
                    "Még választ: ${game.players.filter { it.quest == null }.joinToString { it.name }}.", fontWeight = FontWeight.Bold
                )
                if (ready && game.phase == Phase.REVEAL) Text("Valaki teljesítette a küldetését. Vajon ki az?", fontWeight = FontWeight.Bold)
            }
            game.phase == Phase.REVEAL -> {
                Text("Teljesítetted a küldetésedet!", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                GoldButton({ vm.act(Rules::reveal) }, Modifier.fillMaxWidth(), enabled) {
                    Text("Felfedem!", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            game.phase == Phase.ROLL -> {
                var trading by remember { mutableStateOf(false) }
                val canTrade = !game.traded && game.owners.isNotEmpty()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canTrade) LineButton({ trading = true }, Modifier.weight(1f), enabled) { Text("Csere", maxLines = 1) }
                    LineButton(onMarket, Modifier.weight(1f)) { Text("Iroda", maxLines = 1) }
                    GoldButton({ vm.act { Rules.roll(it, Random.Default) } }, Modifier.weight(1.5f), enabled) {
                        Text("Dobok", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }
                if (trading) TradeDialog(game, { trading = false }) { trade ->
                    trading = false
                    vm.act { Rules.offer(it, trade) }
                }
            }
            game.phase == Phase.TROPHY -> TwoButtons(
                "Megveszem ($TROPHY_PRICE M)", { vm.act(Rules::buyTrophy) },
                "Kihagyom", { vm.act { Rules.pass(it) } }, enabled
            )
            game.phase == Phase.GRAND -> {
                var rival by remember { mutableStateOf<Int?>(null) }
                val choosing = game.settings.quest
                Text(
                    "Nagydöntő $FINAL_REWARD millióért! Kit hívsz ki? " +
                        if (choosing) "Az ő legerősebb klubja játszik, a tiédet te választod." else "A legerősebb klubjaitok játszanak.",
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    game.rivals().forEach { i ->
                        GoldButton({ if (choosing) rival = i else vm.act { Rules.grand(it, i, Random.Default) } }, Modifier.weight(1f), enabled) {
                            Text(
                                game.players[i].name, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                rival?.let { chosen ->
                    ClubPicker("Melyik klubod játssza a Nagydöntőt?", game, game.turn, { rival = null }, final = true) { code ->
                        rival = null
                        vm.act { Rules.grand(it, chosen, Random.Default, code) }
                    }
                }
            }
            game.phase == Phase.SELL -> SellButtons(vm, game, enabled)
            game.phase == Phase.TRADE_REPLY -> TradeAnswer(vm, game, enabled)
            game.phase == Phase.BUY -> {
                NeedNote(game, game.turn, game.field)
                TwoButtons(
                    "Megveszem (${money(game.price(game.field))})", { vm.act(Rules::buy) },
                    "Kihagyom", { vm.act { Rules.pass(it) } }, enabled
                )
            }
            game.phase == Phase.UPGRADE -> UpgradeButtons(vm, game, enabled, onMarket)
            game.phase == Phase.TRANSFER -> TransferButtons(vm, game, enabled)
            game.phase == Phase.DERBY -> DerbyButtons(vm, game, enabled)
            game.phase == Phase.DERBY_REPLY -> {
                var open by remember { mutableStateOf(true) }
                GoldButton({ open = true }, Modifier.fillMaxWidth(), enabled) {
                    Text("Válassz klubot a rangadóra", fontWeight = FontWeight.Bold)
                }
                val derby = game.derby
                if (open && derby != null) ClubPicker(
                    "${game.players[derby.by].name} kihívott: ${Board.clubs.getValue(derby.club).name}. Kivel állsz ki?",
                    game, game.actor, { open = false }, away = true
                ) { code -> open = false; vm.act { Rules.reply(it, code, Random.Default) } }
            }
        }
    }
}

private val Warn = Color(0xFFFFC46B)
private val Good = Color(0xFF7EE08F)

/** Csak a saját telefonon: kell-e a klub a titkos küldetéshez. */
@Composable
private fun NeedNote(game: Game, player: Int, club: Field) {
    val quest = game.players[player].quest
    if (quest != null) {
        val why = game.why(player, club)
        val needed = why != null
        val tickets = quest.tasks.any { it.kind in setOf(Kind.VISITS, Kind.PAYERS) && !it.done(game, player) }
        val same = game.sameHue(player, club)
        Text(
            when {
                same >= HUE_LIMIT && needed -> "⚠️ Már van $same ${club.hue?.label} klubod, ez a klubjaid számába nem számít, de szomszédpárnak jó."
                same >= HUE_LIMIT -> "⚠️ Már van $same ${club.hue?.label} klubod, ez nem számít a küldetésed klubjai közé. Biztosan megveszed?"
                needed -> "✅ Kell a küldetésedhez, $why"
                game.ringFull(player, club) -> "⚠️ Erről a körről már elég klubod van a küldetésedhez, más körről kell még. Biztosan megveszed?"
                tickets -> "⚠️ Ezt a klubot nem keresi a küldetésed, de a jegye bevételt hoz."
                else -> "⚠️ Ez nem kell a küldetésedhez. Biztosan megveszed?"
            },
            fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = if (needed && same < HUE_LIMIT) Good else Warn
        )
    }
    if (club.group == Group.ARANY) Text(
        "Ez lenne a ${game.goldOf(player) + 1}. aranyklubod, legfeljebb $MAX_GOLD lehet.", fontSize = 13.sp
    )
    if (quest != null || club.group == Group.ARANY) Spacer(Modifier.height(6.dp))
}

@Composable
private fun TwoButtons(yes: String, onYes: () -> Unit, no: String, onNo: () -> Unit, enabled: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LineButton(onNo, Modifier.weight(1f), enabled) { Text(no) }
        GoldButton(onYes, Modifier.weight(1.4f), enabled) { Text(yes, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun UpgradeButtons(vm: GameViewModel, game: Game, enabled: Boolean, onMarket: () -> Unit) {
    var open by remember(game.turn, game.round) { mutableStateOf(false) }
    if (game.built) {
        Text("Ebben a körben még egy szintet léphetsz.", fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
    }
    val builds = game.upgradable().isNotEmpty()
    if (game.sale && !game.signed) {
        Text("🛒 Ma a piacon minden lap féláron van!", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Good)
        Spacer(Modifier.height(6.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LineButton({ vm.act(Rules::endTurn) }, Modifier.weight(0.9f), enabled) { Text("Kör vége", fontSize = 14.sp, maxLines = 1) }
        if (game.canDeal && builds) LineButton(onMarket, Modifier.weight(0.7f), enabled) { Text("Piac", fontWeight = FontWeight.Bold, maxLines = 1) }
        if (builds) GoldButton({ open = true }, Modifier.weight(1.3f), enabled) {
            Text(if (game.freeUpgrade) "Ingyen építek!" else if (game.built) "Még egy szint" else "Fejlesztek", fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        } else GoldButton(onMarket, Modifier.weight(1.3f), enabled) { Text("Piac", fontWeight = FontWeight.Bold) }
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Melyik klubot fejleszted?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                game.upgradable().sortedByDescending { it.group!!.price }.forEach { club ->
                    val level = game.level(club.code)
                    LineButton({ open = false; vm.act { Rules.upgrade(it, club.code) } }, Modifier.fillMaxWidth(), enabled) {
                        Column(Modifier.weight(1f)) {
                            Text("${club.name}: ${level + 2}. ${levelNames[level + 1]}", fontWeight = FontWeight.Bold)
                            Text(
                                "Ára ${if (game.freeUpgrade) "most ingyen" else money(upgradePrice(club))} · jegy: ${money(game.ticketOf(club, level))} → ${money(game.ticketOf(club, level + 1))}",
                                fontSize = 12.sp
                            )
                            Text(perk(level + 1), fontSize = 12.sp, lineHeight = 16.sp, color = levelColor(level + 1))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Mégse") } }
    )
}

@Composable
private fun SellButtons(vm: GameViewModel, game: Game, enabled: Boolean) {
    val due = game.due ?: return
    var open by remember { mutableStateOf(true) }
    Text("Fizetned kell: ${money(due.amount)}, de csak ${money(game.current.money)} van nálad.", fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    GoldButton({ open = true }, Modifier.fillMaxWidth(), enabled) {
        Text("Válassz, mit adsz el", fontWeight = FontWeight.Bold)
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Melyik klubodat adod el?", fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Még hiányzik: ${money(due.amount - game.current.money)}. A bank féláron veszi meg.", fontSize = 13.sp)
                game.clubsOf(game.turn).sortedBy { game.value(it) }.forEach { club ->
                    LineButton({ vm.act { Rules.sell(it, club.code) } }, Modifier.fillMaxWidth(), enabled) {
                        Column(Modifier.weight(1f)) {
                            Text("${club.name}, ${levelNames[game.level(club.code)].lowercase()}")
                            if (game.misses(game.turn, club)) Text("⚠️ Vigyázz, ez kell a küldetésedhez!", fontSize = 12.sp, color = Warn)
                        }
                        Text("+${money(game.value(club) / 2)}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Megnézem a táblát") } }
    )
}

private fun clubLine(game: Game, code: String?): String =
    if (code != null && code[0] == '#') game.talent(code)?.let { "${it.name} (${talentLevels[it.level].lowercase()})" }.orEmpty()
    else code?.let { "${Board.clubs.getValue(it).name} (${levelNames[game.level(it)].lowercase()})" } ?: "Nincs klub"

@Composable
private fun TradeDialog(game: Game, onClose: () -> Unit, onOffer: (Trade) -> Unit) {
    val others = game.players.indices.filter { it != game.turn }
    var to by remember { mutableIntStateOf(others.first()) }
    var give by remember { mutableStateOf<String?>(null) }
    var want by remember { mutableStateOf<String?>(null) }
    // Millióban; pozitív, ha én fizetek
    var cash by remember { mutableIntStateOf(0) }
    val trade = Trade(to, give, want, million(cash))
    val name = game.players[to].name
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Csereajánlat") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    others.forEach { i ->
                        Choice(to == i, { to = i; want = null }, Modifier.weight(1f)) {
                            PawnImage(game.players[i], Modifier.height(40.dp))
                            Text(game.players[i].name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                TradeClubs("Ezt adom", game, game.turn, give) { give = it }
                give?.let { if (it in Board.clubs && game.misses(game.turn, Board.clubs.getValue(it))) Text("⚠️ Vigyázz, ez kell a küldetésedhez!", fontSize = 13.sp, color = Warn) }
                TradeClubs("Ezt kérem tőle: $name", game, to, want) { want = it }
                want?.takeIf { it in Board.clubs }?.let { NeedNote(game.copy(owners = game.owners - setOfNotNull(give)), game.turn, Board.clubs.getValue(it)) }
                Text(
                    when {
                        cash > 0 -> "Én fizetek: $cash M"
                        cash < 0 -> "$name fizet: ${-cash} M"
                        else -> "Pénz nélkül"
                    },
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-20, -5, 5, 20).forEach { step ->
                        LineButton({ cash += step }, Modifier.weight(1f)) {
                            Text(if (step > 0) "+$step" else "–${-step}", maxLines = 1, fontSize = 13.sp)
                        }
                    }
                }
                if ((give != null || want != null) && !game.canTrade(trade)) {
                    Text("Ez így nem megy: nincs rá elég pénz, vagy valakinek $MAX_GOLD-nál több aranyklubja lenne.", fontSize = 13.sp, color = Color(0xFFFF9A76))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onOffer(trade) }, enabled = game.canTrade(trade)) { Text("Elküldöm") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Mégse") } }
    )
}

@Composable
private fun TradeClubs(title: String, game: Game, player: Int, selected: String?, onPick: (String?) -> Unit) {
    var open by remember(player) { mutableStateOf(false) }
    Text(title, fontSize = 13.sp)
    LineButton({ open = !open }, Modifier.fillMaxWidth()) {
        Text(clubLine(game, selected), Modifier.weight(1f))
        Text(if (open) "▲" else "▼")
    }
    if (open) {
        val clubs = game.clubsOf(player).sortedByDescending { game.value(it) }
        (listOf(null) + clubs.map { it.code } + game.talentsOf(player).map { it.tag }).forEach { code ->
            Choice(code == selected, { onPick(code); open = false }, Modifier.fillMaxWidth()) {
                val value = code?.takeIf { it in Board.clubs }?.let { ", értéke ${money(game.value(Board.clubs.getValue(it)))}" }.orEmpty()
                Text(clubLine(game, code) + value, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun TradeAnswer(vm: GameViewModel, game: Game, enabled: Boolean) {
    val trade = game.trade ?: return
    val from = game.current.name
    val gets = listOfNotNull(
        trade.give?.let { clubLine(game, it) }, money(trade.cash).takeIf { trade.cash > 0 }
    ).joinToString(" + ").ifEmpty { "semmi" }
    val gives = listOfNotNull(
        trade.want?.let { clubLine(game, it) }, money(-trade.cash).takeIf { trade.cash < 0 }
    ).joinToString(" + ").ifEmpty { "semmi" }
    Text("$from cserét ajánl.", fontWeight = FontWeight.Bold, fontSize = 14.sp)
    Text("Te kapod: $gets", fontSize = 13.sp, color = Color(0xFF7EE08F))
    Text("Te adod: $gives", fontSize = 13.sp, color = Color(0xFFFF9A76))
    trade.want?.takeIf { it in Board.clubs }?.let { if (game.misses(game.actor, Board.clubs.getValue(it))) Text("⚠️ Vigyázz, amit adsz, az kell a küldetésedhez!", fontSize = 13.sp, color = Warn) }
    trade.give?.takeIf { it in Board.clubs }?.let { if (game.copy(owners = game.owners - setOfNotNull(trade.want)).needs(game.actor, Board.clubs.getValue(it))) Text("✅ Amit kapsz, az kell a küldetésedhez!", fontSize = 13.sp, color = Good) }
    Spacer(Modifier.height(6.dp))
    TwoButtons(
        "Elfogadom", { vm.act { Rules.answer(it, true) } },
        "Nem kell", { vm.act { Rules.answer(it, false) } }, enabled
    )
}

@Composable
private fun TransferButtons(vm: GameViewModel, game: Game, enabled: Boolean) {
    var open by remember(game.hireClub, game.freeHire) { mutableStateOf(true) }
    TwoButtons("Igazolok", { open = true }, if (game.hireOne) "Most nem" else "Kör vége", { vm.act(Rules::done) }, enabled)
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(if (game.freeHire) "Ingyen igazolás!" else if (game.hireClub != null) "Hazai pályán vagy!" else "IGAZ mező") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    (if (game.freeHire) "A kerék ajándéka: egy játékost ingyen igazolhatsz." else if (game.hireOne) "Egy játékost igazolhatsz ide a piacon kívül. Ára 3 M, +1 erő." else "Játékos féláron: ${money(game.hireCost)}, +1 erő. Eladás: ${money(game.releasePrice)}. Utána a köröd végén a piacon is minden féláron lesz!") +
                        " A pénzed: ${money(game.current.money)}",
                    fontSize = 13.sp
                )
                (if (game.hireOne) game.hireable() else game.clubsOf(game.turn)).sortedByDescending { game.power(it) }.forEach { club ->
                    Text("${club.name}, erő +${game.power(club)}", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffNames.forEachIndexed { role, name ->
                            val has = role in game.staffOf(club.code)
                            Choice(
                                has,
                                {
                                    vm.act {
                                        if (has) Rules.release(it, club.code, role) else Rules.hire(it, club.code, role)
                                    }
                                },
                                Modifier.weight(1f),
                                enabled && (if (has) !game.hireOne else game.current.money >= game.hireCost)
                            ) {
                                Text(name, fontSize = 13.sp)
                                Text(if (!has) (if (game.freeHire) "Ingyen" else "Veszem") else if (game.hireOne) "Megvan" else "Eladom", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false; vm.act(Rules::done) }, enabled = enabled) { Text("Kész") } }
    )
}

private fun starState(game: Game, code: String): String = when {
    game.isInjured(code) -> "Sérült a ${game.injured[code]}. körig"
    game.ace(code)?.own == true -> "Most a saját sztárod játszik"
    code in game.tired -> "Egy meccset pihen"
    else -> "Játékra kész"
}

@Composable
private fun DerbyButtons(vm: GameViewModel, game: Game, enabled: Boolean) {
    var rival by remember { mutableStateOf<Int?>(null) }
    val clash = game.clash
    Text(
        when {
            clash == null -> "Rangadó! Kit hívsz ki?"
            else -> "A kör rangadója! Bármelyik klubod jöhet, ami még nem játszott a körforgóban. Kit hívsz ki?"
        },
        fontSize = 13.sp
    )
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        game.rivals().forEach { i ->
            GoldButton({ rival = i }, Modifier.weight(1f), enabled) {
                Text(game.players[i].name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    rival?.let { chosen ->
        ClubPicker("Melyik klubod játsszon?", game, game.challenger, { rival = null }) { code ->
            rival = null
            vm.act { Rules.challenge(it, code, chosen) }
        }
    }
}

@Composable
private fun ClubPicker(title: String, game: Game, player: Int, onClose: () -> Unit, final: Boolean = false, away: Boolean = false, onPick: (String) -> Unit) {
    val resting = if (final) emptyList() else game.resting(player)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (final) Text("A Nagydöntőre bárkit vihetsz, a körforgó itt nem számít.", fontSize = 13.sp, lineHeight = 18.sp)
                (if (final) game.clubsOf(player) else game.derbyClubs(player)).sortedByDescending { game.power(it) }.forEach { club ->
                    LineButton({ onPick(club.code) }, Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(club.name, fontWeight = FontWeight.Bold)
                            game.starName(club.code)?.let { Text("★ $it: ${starState(game, club.code).lowercase()}", fontSize = 12.sp) }
                            game.grown(club.code)?.let { Text("★ ${it.name}: saját sztár, sosem fárad el", fontSize = 12.sp) }
                        }
                        Text("Erő +${game.derbyPower(club, player, away)}")
                    }
                }
                if (resting.isNotEmpty()) {
                    val left = game.derbyClubs(player).size
                    Text("😴 Már játszott, akkor jöhet újra, ha ${if (left == 1) "a másik klubod" else "a többi $left"} is sorra került:", fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFFB8B0A0))
                    resting.sortedByDescending { game.power(it) }.forEach { club ->
                        LineButton({}, Modifier.fillMaxWidth(), enabled = false) {
                            Text(club.name, Modifier.weight(1f))
                            Text("Erő +${game.derbyPower(club, player, away)}")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Mégse") } }
    )
}

/** Előbb egyenként felfordulnak a titkos küldetések, csak utána jön a sorrend. */
@Composable
private fun Results(vm: GameViewModel, game: Game) {
    val missions = game.report?.missions.orEmpty()
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(600)
        while (shown <= missions.size) {
            shown++
            delay(1_700)
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        if (shown <= missions.size) {
            GoldText("Titkos küldetések…", 20.sp)
            Spacer(Modifier.height(6.dp))
            missions.take(shown).forEach { MissionRow(game, it) }
            TextButton(onClick = { shown = missions.size + 1 }) { Text("Ugrás a végeredményre") }
            return@Panel
        }
        val ranking = game.ranking()
        GoldText("${game.players[ranking.first()].name} nyert!", 22.sp)
        Text(game.winReason(), fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier.heightIn(max = 270.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val awards = remember { game.awards() }
            if (awards.isNotEmpty()) GoldText("🏅 Díjkiosztó", 18.sp)
            awards.forEach { award ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    award.player?.let { PawnImage(game.players[it], Modifier.height(34.dp)) } ?: Spacer(Modifier.width(23.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(award.title + (award.player?.let { ": ${game.players[it].name}" }.orEmpty()), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(award.text, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
            val best = game.worth(ranking.first()).coerceAtLeast(1)
            if (game.settings.quest) ranking.forEachIndexed { place, index -> QuestResult(game, place, index) }
            else ranking.forEachIndexed { place, index -> ResultRow(game, place, index, best) }
            if (!game.settings.quest) missions.forEach { MissionRow(game, it) }
            game.players.maxBy { it.tickets }.takeIf { it.tickets > 0 }?.let {
                Text("Legtöbb jegybevétel: ${it.name}, ${money(it.tickets)}", fontSize = 12.sp)
            }
            game.income.maxByOrNull { it.value }?.let { (code, sum) ->
                Text("Legjobb klub: ${Board.clubs.getValue(code).name}, ${money(sum)}", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton({ vm.close(forget = true) }, Modifier.weight(1f)) { Text("Kilépés") }
            if (vm.isHost) GoldButton(vm::again, Modifier.weight(1.4f), !vm.busy) {
                Text("Új játék", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun QuestResult(game: Game, place: Int, index: Int) {
    val p = game.players[index]
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${place + 1}.", Modifier.width(24.dp), fontWeight = FontWeight.Bold)
            PawnImage(p, Modifier.height(28.dp))
            Spacer(Modifier.width(8.dp))
            Text("${p.name}: ${p.quest?.title.orEmpty()}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("${game.tasksDone(index)} / 4", fontWeight = FontWeight.Bold)
        }
        QuestTasks(game, index, bars = false)
    }
}

@Composable
private fun ResultRow(game: Game, place: Int, index: Int, best: Int) {
    val p = game.players[index]
    val parts = listOf(
        Color(0xFFF0CC6A) to p.money,
        Color(0xFF4C9DF5) to game.clubsWorth(index),
        Color(0xFF4CC468) to game.upgradesWorth(index),
        Color(0xFFFFFBE0) to game.trophiesWorth(index),
        Color(0xFFA47BFF) to p.bonus
    )
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${place + 1}.", Modifier.width(24.dp), fontWeight = FontWeight.Bold)
            PawnImage(p, Modifier.height(28.dp))
            Spacer(Modifier.width(8.dp))
            Text(p.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(money(game.worth(index)), fontWeight = FontWeight.Bold)
        }
        // A sávok a győztes birodalmához mérve látszanak
        val total = maxOf(best, parts.sumOf { it.second })
        Row(Modifier.fillMaxWidth().height(9.dp)) {
            parts.filter { it.second > 0 }.forEach { (color, value) ->
                Box(Modifier.weight(value.toFloat()).fillMaxHeight().background(color))
            }
            val rest = total - parts.sumOf { it.second }
            if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
        }
        val text = buildString {
            append("Pénz ${money(p.money)} · Klubok ${money(game.clubsWorth(index))}")
            append(" · Fejlesztés ${money(game.upgradesWorth(index))}")
            if (game.trophiesWorth(index) > 0) append(" · Trófeák ${money(game.trophiesWorth(index))}")
            if (p.bonus > 0) append(" · Küldetés ${money(p.bonus)}")
            if (game.debt(index) > 0) append(" · Kölcsön ${money(-game.debt(index))}")
        }
        Text(text, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun MissionRow(game: Game, result: MissionResult) {
    val settings = game.settings
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row {
            Text(
                "${game.players[result.player].name}: ${result.mission.title}",
                Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
            Text(
                if (result.done) "+${money(result.reward)}" else "Nem sikerült",
                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (result.done) Color(0xFF7EE08F) else Color(0xFFFF9A76)
            )
        }
        Text(
            "${result.mission.describe(settings)} (${result.progress}/${result.mission.target(settings)})",
            fontSize = 11.sp, lineHeight = 15.sp
        )
    }
}

@Composable
private fun MissionDialog(game: Game, index: Int, onClose: () -> Unit) {
    val mission = game.players[index].mission ?: return onClose()
    val settings = game.settings
    val progress = mission.progress(game, index)
    val target = mission.target(settings)
    AlertDialog(
        onDismissRequest = onClose,
        title = { GoldText("Titkos küldetésed", 20.sp) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(mission.title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(mission.describe(settings) + ".")
                LinearProgressIndicator(
                    progress = { (progress.toFloat() / target).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Line("Most", "$progress / $target" + if (progress >= target) ", megvan!" else "", true)
                Line(mission.difficulty.label, "Jutalom: ${mission.difficulty.reward} M")
                Text("Csak te látod. A végén derül ki a többieknek.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Rendben") } }
    )
}

@Composable
private fun SeasonDialog(game: Game, report: SeasonReport, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { GoldText("${report.season}. szezon vége", 20.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                report.ranking.forEachIndexed { place, index ->
                    val prize = seasonPrizes.getOrNull(place)
                    Line("${place + 1}. ${game.players[index].name}", if (prize != null) "+$prize M" else "")
                }
                Spacer(Modifier.height(4.dp))
                report.missions.forEach { MissionRow(game, it) }
                Text("Új szezon, új titkos küldetés! Újra lehet kölcsönt kapni.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Tovább") } }
    )
}

@Composable
private fun PauseOverlay(vm: GameViewModel, game: Game, onLeave: () -> Unit) {
    // Elnyeli az érintéseket, hogy szünetben ne lehessen a táblát nyomkodni
    Box(
        Modifier.fillMaxSize().background(Color(0xD9000000)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Panel(Modifier.padding(24.dp).fillMaxWidth()) {
            GoldText("Szünet", 26.sp)
            Text("${game.pausedBy} kérte. A játék el van mentve, másnap is innen folytatódik.")
            Spacer(Modifier.height(10.dp))
            game.players.filter { it.bot == null }.forEach { p ->
                val here = p.id in vm.online
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    PawnImage(p, Modifier.height(30.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(p.name, Modifier.weight(1f))
                    Text(
                        if (here) "Itt van" else "Még nincs itt", fontSize = 13.sp,
                        color = if (here) Color(0xFF7EE08F) else Color(0xFFFF9A76)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldButton(vm::resume, Modifier.fillMaxWidth(), !vm.busy) {
                Text("Folytatjuk!", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            LineButton(onLeave, Modifier.fillMaxWidth()) { Text("Kilépés, később folytatom") }
        }
    }
}

/** Nem fogja meg az érintéseket, így közben is lehet nyomni a gombokat. */
@Composable
private fun BannerOverlay(banner: Banner, crazy: Crazy?, race: Race?) {
    val pulse = rememberInfiniteTransition(label = "villanás")
    val alpha by pulse.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(300), RepeatMode.Reverse), label = "villanás"
    )
    val (label, color) = when (banner) {
        Banner.START -> "Kezdődik a meccs!" to Color(0xFFF0CC6A)
        Banner.TURN -> "Te jössz!" to Color(0xFFFF7A52)
        Banner.NEAR -> "Valaki közel jár!" to Color(0xFFFF7A52)
        Banner.TASK -> "Egy feladatod kész!" to Color(0xFF7EE08F)
        Banner.DONE -> "Teljesült egy küldetés!" to Color(0xFFFFE594)
        Banner.CRAZY -> "Őrült kör: ${crazy?.title.orEmpty()}!" to Color(0xFFED6FA3)
        Banner.RACE -> "🏁 Városi verseny! Aki először ${race?.text.orEmpty()}, $RACE_REWARD M-t kap!" to Color(0xFF7FD8FF)
    }
    Box(
        Modifier.fillMaxSize().border(8.dp, color.copy(alpha = alpha)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF017130D), shape = RoundedCornerShape(20.dp), border = BorderStroke(2.dp, color)
        ) {
            GoldText(
                label, if (banner == Banner.RACE) 17.sp else if (banner == Banner.START || banner == Banner.TURN) 28.sp else 20.sp,
                Modifier.padding(horizontal = 26.dp, vertical = 18.dp)
            )
        }
    }
}

@Composable
private fun FieldDialog(game: Game, cell: Int, me: Int, onName: (Field) -> Unit, onClose: () -> Unit) {
    val field = Board.field(cell)
    val holder = game.trophies[field.code]?.let { "\n\nA gazdája: ${game.players[it].name}." }.orEmpty()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(field.name) },
        text = {
            val group = field.group
            if (group == null) {
                Text(field.info + holder)
            } else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(color = field.hue!!.color, contentColor = Color.White, shape = RoundedCornerShape(8.dp)) {
                    Text("${group.label}, ${field.hue.label}", Modifier.padding(horizontal = 10.dp, vertical = 4.dp), fontWeight = FontWeight.Bold)
                }
                val owner = game.owners[field.code]
                Text(if (owner == null) "Szabad klub" else "Tulajdonos: ${game.players[owner].name}")
                if (owner != me && me in game.players.indices && game.needs(me, field)) Text("✅ Kell a küldetésedhez, ${game.why(me, field)}", color = Good, fontWeight = FontWeight.Bold)
                if (owner == me && game.misses(me, field)) Text("✅ Számít a küldetésedben", color = Good, fontWeight = FontWeight.Bold)
                Board.rivals.firstOrNull { it.first == field.code || it.second == field.code }?.let { (a, b) ->
                    Line("🔥 Ősi riválisa", Board.clubs.getValue(if (a == field.code) b else a).name)
                }
                Line(if (game.crazy == Crazy.AKCIO) "Ár (Akciónap)" else "Ár", money(game.price(field)))
                val level = game.level(field.code)
                if (owner != null) {
                    val called = game.stadiums[field.code]
                    val scene = remember(field.code, level, called) { StadiumScene.view(field.code, level, called) }
                    if (called != null) Text("🏟️ $called", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    StadiumView(scene, Modifier.fillMaxWidth().aspectRatio(1.15f).clip(RoundedCornerShape(14.dp)))
                    LevelDots(level, Modifier.align(Alignment.CenterHorizontally))
                    Text("${level + 1}. szint: ${levelNames[level]}", fontWeight = FontWeight.Bold, color = levelColor(level))
                    if (Rules.canName(game, me, field.code)) LineButton({ onClose(); onName(field) }, Modifier.fillMaxWidth()) {
                        Text(if (called == null) "✍️ Elnevezem a stadiont" else "✍️ Átnevezem a stadiont", fontWeight = FontWeight.Bold)
                    }
                    Line("Jegy most", money(game.ticketOf(field, level)), true)
                    if (level < MAX_LEVEL) {
                        Line("Következő: ${levelNames[level + 1]}", money(upgradePrice(field)))
                        Line("Jegy ott", money(game.ticketOf(field, level + 1)))
                        Text(perk(level + 1), fontSize = 12.sp, lineHeight = 16.sp, color = levelColor(level + 1))
                    }
                }
                Line("Férőhely", "%,d".format(capacity(field.code)).replace(',', ' '))
                var all by remember { mutableStateOf(false) }
                TextButton(onClick = { all = !all }) { Text(if (all) "Szintek elrejtése" else "Mind a 10 szint") }
                if (all) levelNames.forEachIndexed { i, name ->
                    val cost = if (i == 0) game.price(field) else upgradePrice(field)
                    Line("${i + 1}. $name", "${money(cost)} · jegy ${money(game.ticketOf(field, i))}", owner != null && level == i)
                }
                Line("Erő", "+${game.power(field)}")
                game.coaches[field.code]?.let { Line("Edző: ${it.label}", ""); Text(it.text + ".", fontSize = 12.sp, lineHeight = 16.sp) }
                game.talents.filter { it.club == field.code }.forEach { Line("${it.name}, ${talentLevels[it.level].lowercase()}", "+${talentPowers[it.level]} erő") }
                val staff = game.staffOf(field.code)
                if (staff.isNotEmpty()) Line("Igazolt", staff.sorted().joinToString { staffNames[it] })
                game.starOf(field.code)?.let { star ->
                    Line("★ ${star.name}", starNames[star.kind], true)
                    Text("${starState(game, field.code)}. A jegy másfélszeres." + (if (star.from == field.code) " 🏠 Hazatérő: +1 erő." else ""), fontSize = 13.sp, lineHeight = 18.sp)
                }
                Text("A klub hírességei: ${starsOf(field.code).joinToString()} (${money(starPrice(field))}). Itt eggyel erősebbek.", fontSize = 12.sp, lineHeight = 16.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Bezárás") } }
    )
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), fontWeight = weight)
        Text(value, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
}

@Composable
private fun PlayerDialog(game: Game, index: Int, onClub: (String) -> Unit, onClose: () -> Unit) {
    val p = game.players[index]
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(p.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Line("Pénz", money(p.money))
                if (game.debt(index) > 0) Line("Kölcsön", money(-game.debt(index)))
                Line("A birodalom értéke", money(game.worth(index)), true)
                game.trophiesOf(index).forEach { Line(it.name, "$TROPHY_WORTH M") }
                Line("Aranyklubok", "${game.goldOf(index)} / $MAX_GOLD")
                if (p.fullHouse) Text("Telt ház: a következő jegybevétele dupla.")
                if (p.derbyBonus) Text("A következő rangadóján +2 erő.")
                if (p.missesTurn) Text("A következő körből kimarad.")
                Spacer(Modifier.height(6.dp))
                val clubs = game.clubsOf(index).sortedByDescending { game.value(it) }
                if (clubs.isEmpty()) Text("Még nincs klubja.")
                else Text("Koppints egy klubra, és megnézheted a stadionját.", fontSize = 12.sp)
                clubs.forEach { club ->
                    val level = game.level(club.code)
                    Row(
                        Modifier.fillMaxWidth().clickable { onClub(club.code) }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(club.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text("${level + 1}. ${levelNames[level]}", color = levelColor(level), fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Bezárás") } }
    )
}

@Composable
private fun MenuDialog(vm: GameViewModel, room: Room, onLeave: () -> Unit, onClose: () -> Unit) {
    val away = vm.me?.away == true
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Szoba: ${room.code}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LineButton({ vm.setAway(!away); onClose() }, Modifier.fillMaxWidth(), !vm.busy) {
                    Text(if (away) "Visszaveszem a játékot" else "Játssz helyettem")
                }
                LineButton({ vm.pause(); onClose() }, Modifier.fillMaxWidth(), !vm.busy) {
                    Text("Szünet és mentés")
                }
                if (vm.isEnoughOffered) {
                    val wants = vm.me?.enough == true
                    val people = room.game.players.filter { it.bot == null }
                    LineButton({ vm.enough(!wants); onClose() }, Modifier.fillMaxWidth(), !vm.busy) {
                        Text(if (wants) "Mégis játsszunk tovább" else "Fejezzük be a játékot")
                    }
                    Text(
                        "Akkor ér véget, ha mindenki kéri (${people.count { it.enough }} / ${people.size}). Az nyer, aki a legtöbb feladattal kész.",
                        fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
                SignalSwitches(vm)
                Column { TempoPicker(room.game.settings.tempo, !vm.busy) { t -> vm.edit { it.copy(settings = it.settings.copy(tempo = t)) } } }
                Column { TalkSettings(vm) }
                if (vm.isHost) {
                    Column { SpeakerPicker(room.game, !vm.busy) { id -> vm.edit { it.copy(settings = it.settings.copy(speaker = id)) } } }
                    SettingsEditor(room.game.settings, !vm.busy) { s -> vm.edit { it.copy(settings = s) } }
                }
                Text("Tábla", fontWeight = FontWeight.Bold)
                LookPicker(vm)
                LineButton(onLeave, Modifier.fillMaxWidth()) { Text("Kilépés") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Bezárás") } }
    )
}
