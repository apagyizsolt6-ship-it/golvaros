package hu.csalad.golvaros

import hu.csalad.golvaros.game.Beat
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.FINAL_REWARD
import hu.csalad.golvaros.game.Field
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Group
import hu.csalad.golvaros.game.Match
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Prize
import hu.csalad.golvaros.game.levelNames
import kotlin.random.Random

/** Egy mondat, és hogy a változás után mikor hangzik el. */
data class Line(val at: Long, val text: String, val key: Boolean = false, val excited: Boolean = false)

/**
 * A közvetítés szövege két állás különbségéből. Ugyanabból a sorszámból minden telefon
 * ugyanazt a mondatot választja, így a feliratok is egyeznek.
 */
class Commentary private constructor(private val old: Game, private val new: Game, seed: Long) {
    private val random = Random(seed)
    private val time = Timeline(old, new)
    private val lines = mutableListOf<Line>()
    private val news = added()

    private fun add(at: Long, key: Boolean = false, excited: Boolean = false, vararg texts: String) {
        lines += Line(at, texts[random.nextInt(texts.size)], key, excited)
    }

    /** A naplónak azok a sorai, amelyek most kerültek bele. */
    private fun added(): List<String> {
        val count = (0..new.log.size).first { a ->
            val kept = new.log.dropLast(a)
            old.log.size >= kept.size && old.log.takeLast(kept.size) == kept
        }
        return new.log.takeLast(count)
    }

    private fun name(player: Int) = new.players[player].name

    private fun script(): List<Line> {
        if (old.phase == Phase.LOBBY) {
            if (new.playing) add(
                2_800, true, false,
                "Szeretettel köszöntöm Önöket Gólvárosban! A sorsolás szerint ${name(0)} kezd. Jó játékot!",
                "Megtelt a lelátó, gyepen a csapatok! ${name(0)} végzi el a kezdőrúgást.",
                "Jó napot kívánok a közvetítőállásból! Szotyi a kézben, ${name(0)} kezd."
            )
            return lines
        }
        moving()
        business()
        derby()
        wheel()
        milestones()
        clash()
        ending()
        return lines.sortedBy { it.at }
    }

    private fun moving() {
        val at = time.matchStart
        val who = name(old.turn)
        if (new.phase == Phase.VAR && new.review?.derby == false) add(
            DICE_MILLIS, true, false,
            "Várjunk csak! ${name(new.actor)} kérhet videóbírót.",
            "Megáll a játék. ${name(new.actor)} a képernyőt nézi."
        )
        if (time.rolled && new.dice.size == 2 && new.dice[0] == new.dice[1]) add(
            DICE_MILLIS, false, false, "Dupla! Ez pörgetést ér.", "Dupla ${new.dice[0]}! Jöhet a kerék is.", "Micsoda dobás, dupla!"
        )
        val move = time.move ?: return
        val field = Board.field(move.path.last())
        if (move.path.size > 1 && news.any { "áthaladt" in it }) {
            add(at - 200, false, false, "Ötvenmillió a házból!", "Kör megvan, ötvenmillió a kasszában.")
        }
        val group = field.group
        val owner = old.owners[field.code]
        val ticket = ticketOf(who)
        when {
            ticket != null && owner != null -> {
                val big = (ticket.toIntOrNull() ?: 0) >= 48
                add(
                    at, big, big,
                    "$who jegyet vesz, $ticket millió. ${name(owner)} mosolyog.",
                    "Fizetni kell! $ticket millió vándorol. A nyertes: ${name(owner)}.",
                    "${field.name}, telt ház. $who fizet $ticket milliót.",
                    "Drága este ez! $who pénztárcája $ticket millióval könnyebb.",
                    "${name(owner)} dörzsöli a kezét, $ticket millió a kasszában.",
                    "Büfé, sál, jegy: összesen $ticket millió. $who fizet.",
                    "$who páholyjegyet kért, $ticket millió lett belőle.",
                    "Kasszánál $who. A számla $ticket millió."
                )
            }
            new.phase == Phase.BUY -> add(
                at, false, false,
                "$who szabad klubnál jár: ${field.name}. Megveszi?",
                "Itt egy eladó klub: ${field.name}. $who gondolkodik.",
                "${field.name}! Gazdát keres. Mit lép $who?",
                "$who előveszi a csekkfüzetet. Cél: ${field.name}.",
                "Eladó: ${field.name}. Kérdés, van-e rá pénz.",
                "$who a kapuban áll. A klub neve: ${field.name}.",
                "Tárgyalóasztalnál $who, a téma: ${field.name}.",
                "${field.name} a kirakatban. $who már számol."
            )
            group != null && owner == old.turn -> add(
                at, false, false,
                "$who hazaért: ${field.name}. Itt ingyen a büfé.",
                "Saját pálya, ${field.name}. $who megpihen.",
                "Otthon, édes otthon. ${field.name}.",
                "$who a saját lelátóján szotyizik."
            )
            group != null -> add(at, false, false, "$who most nem vásárol. Klub: ${field.name}.", "${field.name}. Ez most kimarad.")
            else -> special(field, at, who)
        }
    }

    /** A most vett jegy ára, millióban, szövegként. */
    private fun ticketOf(who: String): String? =
        news.firstOrNull { it.startsWith("$who jegyet vett") }?.let { Regex(", ([0-9,]+) M →").find(it)?.groupValues?.get(1) }

    private fun special(field: Field, at: Long, who: String) {
        val gain = news.firstNotNullOfOrNull { Regex("([0-9]+) M-t kapott").find(it)?.groupValues?.get(1) }
        when (field.code) {
            "SZP", "KUPA", "KINCS", "VIP" -> if (gain != null) add(
                at, field.code == "KINCS", false,
                "${field.name}: $who $gain milliót kap!",
                "$gain millió érkezik. $who elégedett.",
                "Dőlt a pénz! $who $gain millióval gazdagabb.",
                "$who mosolyog a kamerába, $gain millió a zsebben.",
                "Szép summa, $gain millió. Címzett: $who."
            )
            "VB" -> add(at, false, false, "$who kapott egy videóbírót. Ez még jól jöhet!", "Videóbíró a zsebben. $who bármikor bevetheti.")
            "ADÓ" -> add(at, false, false, "Jaj, a Luxusadó! $who befizeti a pénze tizedét.", "Az adóhivatal is focirajongó. $who fizet.")
            "HÍR" -> new.card?.let {
                add(at, true, false, "Sporthír! ${it.title}. ${it.text}.", "Most érkezett a hír: ${it.title}! ${it.text}.")
            }
            "IGAZ" -> if (new.phase == Phase.TRANSFER) add(
                at, false, false, "Átigazolási időszak! $who bevásárolhat.", "$who menedzserekkel telefonál."
            )
            "RNG" -> if (new.phase == Phase.DERBY) add(
                at, true, false, "Rangadó következik! $who választ ellenfelet.", "Rangadómező! Kit hív ki $who?"
            )
            "DÖNTŐ" -> if (new.phase == Phase.GRAND) add(
                at, true, true, "Nagydöntő! Százmillió a tét!", "Hölgyeim és uraim, ez a Nagydöntő!"
            )
            "T1", "T2" -> if (new.phase == Phase.TROPHY) add(
                at, true, false, "Itt csillog a trófea: ${field.name}! Elviszi $who?", "$who a vitrin előtt áll: ${field.name}."
            )
        }
    }

    private fun business() {
        val at = time.matchStart
        for ((code, owner) in new.owners) if (code !in old.owners) {
            val club = Board.clubs.getValue(code).name
            add(
                at, Board.clubs.getValue(code).group == Group.ARANY, false,
                "${name(owner)} megvette! Új klubja: $club.",
                "Megszületett az üzlet. $club, tulajdonos: ${name(owner)}.",
                "Aláírták! $club mostantól új gazdánál.",
                "${name(owner)} sálat cserél: $club.",
                "Kézfogás, vaku, mosoly. $club elkelt.",
                "Bővül a birodalom! ${name(owner)}, $club.",
                "Bejelentés érkezett: $club új elnöke ${name(owner)}.",
                "${name(owner)} nem habozott. $club az övé."
            )
        }
        for ((code, level) in new.levels) if (level > old.level(code) && old.owners[code] == new.owners[code]) {
            val club = Board.clubs.getValue(code).name
            val who = name(new.owners.getValue(code))
            if (level == 3) add(
                at, true, false,
                "Kész az aréna! $club, építtető: $who.",
                "Micsoda stadion! $club arénát kapott.",
                "$who aréna átadón vág szalagot. $club!",
                "Fények, tűzijáték, aréna! $club."
            ) else add(
                at, false, false,
                "$who építkezik: $club, ${levelNames[level].lowercase()}.",
                "Jöhetnek a daruk! $club bővül.",
                "$club: elkészült az új ${levelNames[level].lowercase()}.",
                "$who sisakot vesz. Épül: $club.",
                "Drágább lesz a jegy! $club fejlődött.",
                "Beton, fű, lelátó. $club szépül.",
                "Fejlesztés: $club. A szurkolók tapsolnak.",
                "$who a jövőbe fektet. $club."
            )
        }
        news.firstOrNull { "eladta:" in it && old.phase == Phase.SELL }?.let {
            add(at, true, false, "Kényszereladás! ${name(old.turn)} megválik egy klubtól.", "Fájó búcsú, ${name(old.turn)} klubot ad el.")
        }
        if (new.players[old.turn].debts > old.players[old.turn].debts) add(
            at, true, false, "${name(old.turn)} kölcsönt vesz fel. Üres a kassza!", "Csörög a bank. ${name(old.turn)} ötvenmilliós kölcsönt kapott."
        )
        if (new.phase == Phase.TRADE_REPLY) add(
            0, true, false, "Csereajánlat! ${name(new.actor)} dönt.", "Suttogás a díszpáholyban. Ajánlat érkezett, ${name(new.actor)} dönt."
        )
        if (old.phase == Phase.TRADE_REPLY) {
            if (news.any { "Megvan a csere" in it }) add(0, true, false, "Megvan a csere! Kezet ráztak.", "Üzlet! Klub cserélt gazdát.")
            else add(0, false, false, "Nem lett belőle semmi, elutasították.", "Kosár! Az ajánlat a kukában landolt.")
        }
        if (old.phase == Phase.TRANSFER && news.any { "igazolt:" in it }) add(
            0, false, false, "Új igazolás! Erősödik a keret.", "Orvosi vizsgálat megvolt, aláírta.", "Friss mez, friss erő. Megvan az igazolás."
        )
        for (code in new.trophies.keys - old.trophies.keys) {
            val trophy = Board.trophies.first { it.code == code }.name
            add(at, true, true, "Trófea! ${name(new.trophies.getValue(code))} magasba emeli: $trophy!", "Repül a konfetti! $trophy elkelt!")
        }
        if (news.any { "küldetést cserélt" in it }) add(0, false, false, "${name(old.turn)} új taktikát kért. Küldetéscsere!", "Áttervezés! ${name(old.turn)} küldetést cserélt.")
    }

    private fun derby() {
        if (new.phase == Phase.DERBY_REPLY && old.phase != Phase.DERBY_REPLY) new.derby?.let { d ->
            val club = Board.clubs.getValue(d.club).name
            add(
                0, true, false,
                "Megvan a párosítás! ${name(d.by)} klubja: $club. Az ellenfél ${name(d.rival)}.",
                "${name(d.by)} kesztyűt dob: $club. Mit felel ${name(d.rival)}?",
                "$club pályára lép. ${name(d.rival)}, Ön következik!"
            )
        }
        val d = new.derby ?: return
        time.match?.let { match(it, d) }
    }

    private fun match(match: Match, d: Derby) {
        val home = Board.clubs.getValue(d.club).name
        val away = Board.clubs.getValue(d.rivalClub ?: return).name
        val start = time.matchStart
        if (match.from == 0) add(
            start + 200, true, false,
            (if (d.prize == FINAL_REWARD) "Nagydöntő! " else "") + "$home, $away. Kezdődik a meccs!",
            "Sípszó! $home, $away. Elindult a labda!",
            "Pályán a csapatok: $home, $away. Nagy meccs lesz!"
        ) else add(start, true, false, "Várjunk! Jön a videóbíró!")
        match.scenes.forEachIndexed { i, scene ->
            if (i < match.from) return@forEachIndexed
            val at = start + match.startOf(i) + 150
            val team = if (scene.home) home else away
            val other = if (scene.home) away else home
            when (scene.beat) {
                Beat.GOAL -> add(
                    at + 500, true, true,
                    "Góóól! $team!", "Bent van! $team!", "Gól! A kapus csak nézte! $team!", "Micsoda bomba! Gól, $team!",
                    "Góóól! Remeg a háló! $team!", "Ezt a nagymamám is bevágta volna! Gól, $team!", "Fejes, gól! $team!",
                    "Góóól! Felrobbant a lelátó! $team!", "Ollózva! Gól, $team!", "Pókhálózás a sarokban! $team!"
                )
                Beat.CHANCE -> add(
                    at, false, false,
                    "Mellé! Centik hiányoztak.", "Fölé! A labda a parkolóban landol.", "Nagy helyzet, de kimarad!", "$team támad… mellé!",
                    "Ezt ki kellett volna használni!", "Eltrafálta… a kamerást.", "$team lövése elszáll.", "Hű, ez közel volt!"
                )
                Beat.SAVE -> add(
                    at, false, false,
                    "Hatalmas védés!", "Véd a kapus! Micsoda macska!", "$team lő… kivédi!", "Kesztyűben a labda.",
                    "Bravúr! $other kapusa ma repül.", "Ezt hogy fogta meg?", "Kitornázza szögletre!", "A kapus ma falat épített."
                )
                Beat.POST -> add(
                    at, false, false,
                    "Kapufa!", "Kapufa! Még mindig rezeg.", "A léc ment!", "$team a kapufát találja el!", "Csattan a vason!", "Kapufa! A kapus megpuszilja."
                )
                Beat.CARD -> add(
                    at, false, false,
                    "Sárga lap! $team.", "Ez szabálytalan volt. Sárga!", "Repül a sárga lap.", "Kemény belépő, jogos a sárga.",
                    "Szerinte hozzá sem ért. Sárga.", "Elfogyott a bíró türelme. Sárga lap!"
                )
                Beat.OFF -> add(
                    at + 400, true, true, "Les volt! A gól nem ér!", "A videóbíró döntött: nincs gól! Újra döntetlen!", "Visszavonták! Ezt nem hiszem el!"
                )
                Beat.GOLDEN -> add(
                    at + 500, true, true, "Aranygól! $team megnyerte!", "Góóól! Aranygól! Vége, $team!", "Hosszabbítás… és gól! $team dönt!"
                )
            }
        }
        val won = if (match.homeWon) home else away
        val (a, b) = match.score(true) to match.score(false)
        val end = start + match.startOf(match.scenes.size) + 300
        if (new.phase == Phase.VAR) add(end, true, false, "Várjunk még! ${name(new.actor)} videóbírót kérhet.", "Még nincs vége! Kér videóbírót ${name(new.actor)}?")
        else add(
            end, true, false,
            "Vége: ${maxOf(a, b).word} ${minOf(a, b).word}, győztes: $won. Gratulálok, ${name(if (match.homeWon) d.by else d.rival)}!",
            "Hármas sípszó! $won nyert, ${maxOf(a, b).word} ${minOf(a, b).word}.",
            "Lefújták! $won örülhet. ${name(if (match.homeWon) d.by else d.rival)} viszi a pénzt."
        )
        if (news.any { "Három győzelem sorban" in it }) add(end + 100, true, false, "Három győzelem zsinórban! Ötvenmillió ráadás!", "Megállíthatatlan sorozat! Plusz ötvenmillió!")
    }

    private val Int.word: String get() = listOf("nulla", "egy", "kettő", "három", "négy", "öt", "hat").getOrElse(this) { "$this" }

    private fun wheel() {
        val wheel = time.wheel ?: return
        val who = name(wheel.player)
        add(time.wheelStart + 100, false, false, "Pörög a Szerencsekerék!", "$who megforgatja a kereket.", "Kerék, kerék, gurulj! $who pörget.", "Mindenki a kereket nézi!")
        val at = time.wheelStart + WHEEL_STOPS
        when (wheel.prize) {
            Prize.M50 -> add(at, true, false, "Ötvenmillió! $who örül.", "Szép pörgetés, ötvenmillió!")
            Prize.M100 -> add(at, true, true, "Főnyeremény! Százmillió!", "Százmillió! $who majd kiugrik a bőréből!")
            Prize.TAX -> add(at, true, false, "Aú! Mínusz húszmillió.", "Ez nem jött be. Húszmillió ugrott.")
            Prize.BUILD -> add(at, true, false, "Építkezés! $who ingyen fejleszthet.", "Ingyen beton! $who építkezhet.")
            Prize.AGAIN -> add(at, true, false, "Újra! $who még egyszer jön.", "Ráadás! $who megint dobhat.")
            Prize.WALK -> add(at, true, false, "Séta! $who oda megy, ahova akar.", "$who szabadon sétálhat a körében.")
            Prize.SWAP -> add(at, true, false, "Helycsere! Most mindenki keresi magát.", "Csere a pályán! Két bábu helyet cserélt.")
            Prize.VAR -> add(at, true, false, "Videóbíró a nyeremény!", "$who videóbírót nyert.")
        }
    }

    private fun milestones() {
        val at = time.matchStart
        new.players.forEachIndexed { i, p ->
            val before = old.players.getOrNull(i) ?: return@forEachIndexed
            if (p.unlocked && !before.unlocked) add(at + 200, true, false, "Megnyílt a középső kör! ${p.name} feljuthat.", "${p.name} feljutott az élvonalba! Nyitva a középső kör.")
            if (p.goldOpen && !before.goldOpen) add(at + 200, true, false, "Aranykapu nyílik! ${p.name} bemehet az Aranykörbe.", "${p.name} előtt megnyílt az Aranykör!")
            if (time.wheel?.prize != Prize.SWAP && p.ring != before.ring) when {
                p.ring == Board.GOLD -> add(at, true, false, "${p.name} belépett az Aranykörbe! Itt már minden csillog.", "Az elit között ${p.name}! Ez az Aranykör.")
                p.ring > before.ring -> add(0, false, false, "${p.name} feljebb lép, irány a középső kör!", "Feljutás! ${p.name} a középső körben.")
                else -> add(0, false, false, "${p.name} kijjebb lép.", "${p.name} más vizekre evez.")
            }
        }
        if (new.players.count { it.near } > old.players.count { it.near }) add(
            time.end + 300, true, true,
            "Figyelem! Valaki közel jár a küldetéséhez!", "Feszült a csend. Valakinek már csak egy lépés hiányzik!",
            "Riadó a kispadokon! Valaki mindjárt kész a küldetésével!"
        )
        if (new.round != old.round && new.playing) {
            new.crazy?.let { add(time.end, true, true, "Őrült kör! ${it.title}: ${it.text}!", "Kapaszkodjanak, Őrült kör! ${it.title}, ${it.text}.") }
            if (new.round == new.settings.rounds) add(time.end + 200, true, false, "Utolsó kör! Most vagy soha!", "Jön az utolsó kör. Mindent bele!")
            else if (new.round == new.settings.rounds / 2 + 1) add(time.end + 200, false, false, "Félidő! Aki szomjas, most igyon.", "A táv felénél járunk. Frissítőszünet?")
        }
        if (news.any { "lekéste a buszt" in it }) add(time.end + 200, false, false, "Valaki lekéste a buszt, kimarad!", "Elment a csapatbusz, valaki integet utána.")
    }

    private fun clash() {
        val clash = time.clash ?: return
        add(
            time.clashStart + 100, false, false,
            "Jön a kör rangadója! Mindenki dob.", "Kockák a kézben! Ki lesz a kihívó?", "Rangadóidő! Lássuk a dobásokat.", "Sorsolás! Pörögnek a kockák."
        )
        val group = clash.group?.let { "Szín: ${it.colour}." } ?: "Bármelyik klubbal játszhat."
        add(
            time.clashStart + CLASH_STOPS + 200, true, false,
            "${name(clash.by)} a kihívó! $group", "Megvan a kihívó: ${name(clash.by)}! $group", "${name(clash.by)} választhat ellenfelet. $group"
        )
    }

    private fun ending() {
        if (new.phase == Phase.REVEAL && old.phase != Phase.REVEAL) add(
            time.end + 200, true, true,
            "Álljon meg a játék! Valaki teljesítette a küldetését!", "Hármas sípszó! Megvan a győztes! De ki az?"
        )
        if (new.phase == Phase.OVER && old.phase != Phase.OVER) {
            val who = name(new.ranking().first())
            add(
                time.end + 400, true, true,
                "Vége! Gólváros bajnoka: $who! Gratulálunk!", "$who a bajnok! Zúg a taps, hull a konfetti!",
                "Óriási meccs volt! A győztes: $who! Köszönjük a figyelmet!"
            )
        }
    }

    companion object {
        fun script(old: Game, new: Game, seed: Long): List<Line> = Commentary(old, new, seed).script()
    }
}
