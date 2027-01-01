package hu.csalad.golvaros

import hu.csalad.golvaros.game.Beat
import hu.csalad.golvaros.game.Board
import hu.csalad.golvaros.game.Derby
import hu.csalad.golvaros.game.FINAL_REWARD
import hu.csalad.golvaros.game.Field
import hu.csalad.golvaros.game.Game
import hu.csalad.golvaros.game.Match
import hu.csalad.golvaros.game.Phase
import hu.csalad.golvaros.game.Play
import hu.csalad.golvaros.game.Prize
import hu.csalad.golvaros.game.Scene
import hu.csalad.golvaros.game.Show
import hu.csalad.golvaros.game.classicStart
import hu.csalad.golvaros.game.isMilestone
import hu.csalad.golvaros.game.Ware
import kotlin.random.Random

/** A gólkiáltások és a síp helye egy mondat részei között. */
const val GOAL_MARK = "@gol"
const val WHISTLE_MARK = "@sip"
const val GOAL_CLIPS = 5

/** Egy mondat a részeivel, és hogy a változás után mikor hangzik el. */
data class Line(val at: Long, val parts: List<String>, val key: Boolean = false, val excited: Boolean = false) {
    val text: String
        get() = parts.mapNotNull {
            when {
                it.startsWith(GOAL_MARK) -> "Góóól!"
                it == WHISTLE_MARK -> null
                else -> it
            }
        }.joinToString(" ")
}

/**
 * A közvetítés szövege két állás különbségéből. Ugyanabból a sorszámból minden telefon
 * ugyanazt a mondatot választja, így a feliratok is egyeznek.
 */
class Commentary private constructor(
    private val phrases: Phrases, private val old: Game, private val new: Game, seed: Long,
    /** Igaz, ha ezen a telefonon a 3D-s rangadó látszik; annak más jelenetei vannak. */
    private val solid: Boolean
) {
    private val random = Random(seed)
    private val time = Timeline(old, new)
    private val lines = mutableListOf<Line>()
    private val used = mutableSetOf<List<String>>()
    private val news = added()

    private fun say(at: Long, event: String, key: Boolean = false, excited: Boolean = false, vararg values: Pair<String, String>) {
        val all = phrases.events[event] ?: return
        // Egy meccsen belül lehetőleg ne ismételjen
        val parts = all.filter { it !in used }.ifEmpty { all }.random(random)
        used += parts
        val map = values.toMap()
        lines += Line(at, parts.map { part ->
            if (part == GOAL_MARK) GOAL_MARK + random.nextInt(1, GOAL_CLIPS + 1)
            else HOLE.replace(part) { map[it.groupValues[1]] ?: it.value }
        }, key, excited)
    }

    /** A naplónak azok a sorai, amelyek most kerültek bele. */
    private fun added(): List<String> {
        val count = (0..new.log.size).first { a ->
            val kept = new.log.dropLast(a)
            old.log.size >= kept.size && old.log.takeLast(kept.size) == kept
        }
        return new.log.takeLast(count)
    }

    private fun name(player: Int) = "n" to new.players[player].name
    private fun other(player: Int) = "o" to new.players[player].name
    private fun club(field: Field) = "k" to field.name

    private fun script(): List<Line> {
        if (old.phase == Phase.LOBBY) {
            if (new.phase == Phase.CHOOSE) say(2_800, "valasztas", true)
            else if (new.playing) say(2_800, "kezdes", true, false, name(0))
            return lines
        }
        if (old.phase == Phase.CHOOSE) {
            if (new.phase != Phase.CHOOSE) say(200, "kezdes", true, false, name(0))
            return lines
        }
        moving()
        business()
        derby()
        penalty()
        transfers()
        wheel()
        milestones()
        clash()
        ending()
        return lines.sortedBy { it.at }
    }

    private fun moving() {
        val at = time.landed
        val me = name(old.turn)
        if (time.rolled && new.dice.size == 2 && new.dice[0] == new.dice[1]) say(time.diceEnd, "dupla")
        val move = time.move ?: return
        val field = Board.field(move.path.last())
        if (news.any { "a STARTon" in it }) say(at - 200, "start")
        if (news.any { "a KUPÁN" in it }) say(at - 200, "kupa")
        // A körváltást akkor mondja, amikor a bábu odaér
        val from = Board.cell(old.current.ring, old.current.pos) / 100
        move.path.indexOfFirst { it / 100 != from }.takeIf { it >= 0 }?.let { i ->
            val event = when (move.path[i] / 100) {
                Board.GOLD -> "arany_be"
                Board.INNER -> "kozep_be"
                else -> "kint"
            }
            say(time.diceEnd + i * time.tempo.step, event, move.path[i] / 100 == Board.GOLD, false, me)
        }
        val owner = old.owners[field.code]
        val ticket = ticketOf(me.second)
        when {
            ticket != null && owner != null -> {
                val big = (ticket.substringBefore(',').toIntOrNull() ?: 0) >= 60
                say(at, "jegy", big, big, me, other(owner), "m" to ticket)
            }
            news.any { "már" in it && "aranyklub gazdája" in it } -> say(at, "arany_tele", true)
            new.phase == Phase.BUY -> say(at, "elado", false, false, me, club(field))
            field.group != null && owner == old.turn ->
                if (new.phase == Phase.TRANSFER) say(at, "igazolas_otthon", false, false, me) else say(at, "hazai")
            field.group != null -> say(at, "kihagy")
            else -> special(field, at, me)
        }
    }

    /** A most vett jegy ára, millióban, szövegként. */
    private fun ticketOf(who: String): String? =
        news.firstOrNull { it.startsWith("$who jegyet vett") }?.let { Regex(", ([0-9,]+) M →").find(it)?.groupValues?.get(1) }

    private fun special(field: Field, at: Long, me: Pair<String, String>) {
        when (field.code) {
            "SZP", "KUPA", "KINCS", "VIP", "ARANY" ->
                news.firstNotNullOfOrNull { Regex("([0-9]+) M-t kapott").find(it)?.groupValues?.get(1) }
                    ?.let { say(at, "nyer_penz", field.code == "KINCS" || field.code == "ARANY", field.code == "ARANY", me, "m" to it) }
            "ÉPÍT" -> if (new.freeUpgrade) say(at, "epitonap", true)
            "ADÓ" -> say(at, "ado")
            "HÍR" -> new.card?.let { say(at, if (news.any { n -> "megvédte a tető" in n }) "teto_ved" else "kartya_${it.name}", true) }
            "IGAZ" -> if (new.sale) say(at, "igazolas_mezo")
            "RNG" -> if (new.phase == Phase.DERBY) say(at, "rangado_mezo", true, false, me)
            "DÖNTŐ" -> if (new.phase == Phase.GRAND) say(at, "dontohivas", true, true)
            "T1", "T2" -> if (new.phase == Phase.TROPHY) say(at, "trofea_mezo", true, false, me)
        }
    }

    private fun business() {
        val at = time.landed
        if (new.stadiums.any { (code, name) -> old.stadiums[code] != name } && old.phase != Phase.LOBBY) say(at, "stadionnev", true)
        val me = name(old.turn)
        for ((code, owner) in new.owners) if (code !in old.owners) {
            say(at, "vetel", true, false, name(owner), club(Board.clubs.getValue(code)))
        }
        for ((code, level) in new.levels) if (level > old.level(code) && old.owners[code] == new.owners[code]) {
            say(
                time.buildStart + 200, "szint_$level".takeIf { it in phrases.events } ?: "epites", isMilestone(level), isMilestone(level),
                name(new.owners.getValue(code)), club(Board.clubs.getValue(code))
            )
        }
        if (old.phase == Phase.SELL && news.any { "eladta:" in it }) say(at, "elad", true)
        if (new.players[old.turn].debts > old.players[old.turn].debts) say(at, "kolcson", true, false, me)
        if (new.phase == Phase.TRADE_REPLY) say(0, "ajanlat", true, false, other(new.actor))
        if (old.phase == Phase.TRADE_REPLY) {
            if (news.any { "Megvan a csere" in it }) say(0, "csere", true) else say(0, "kosar")
        }
        if (old.phase == Phase.TRANSFER && news.any { "igazolt:" in it }) say(0, "igazolt")
        for (code in new.trophies.keys - old.trophies.keys) say(at, "trofea", true, true, name(new.trophies.getValue(code)))
        if (news.any { "küldetést cserélt" in it }) say(0, "kuldetescsere", false, false, me)
    }

    private fun derby() {
        val d = new.derby ?: return
        if (new.phase == Phase.DERBY_REPLY && old.phase != Phase.DERBY_REPLY) {
            say(0, "kihivas", true, false, name(d.by), other(d.rival), club(Board.clubs.getValue(d.club)))
        }
        time.match?.let { match(it, d) }
    }

    private fun match(match: Match, d: Derby) {
        val home = Board.clubs.getValue(d.club)
        val away = Board.clubs.getValue(d.rivalClub ?: return)
        fun side(isHome: Boolean) = "ak" to Phrases.withArticle((if (isHome) home else away).name)
        fun star(isHome: Boolean) = "j" to d.nameOf(isHome).orEmpty()
        val start = time.matchStart
        if (d.eternal && d.prize != FINAL_REWARD) say(
            start + 100, "orokrangado", true, true,
            side(true), "ak2" to Phrases.withArticle(away.name)
        ) else say(
            start + 100, if (d.prize == FINAL_REWARD) "dontomeccs" else "meccs", true, false,
            side(true), "ak2" to Phrases.withArticle(away.name)
        )
        fun result(at: Long, scene: Scene) {
            val team = side(scene.home)
            when (scene.beat) {
                Beat.GOAL, Beat.GOLDEN -> if (scene.star) say(at, "gol_sztar", true, true, star(scene.home)) else say(at, "gol", true, true, team)
                Beat.CHANCE -> say(at, "melle")
                Beat.SAVE -> say(at, "vedes")
                Beat.POST -> say(at, "kapufa")
                Beat.CARD -> say(at, "sarga")
            }
        }
        val end: Long
        if (solid) {
            val show = Show.of(d) ?: return
            show.shots.forEach { shot ->
                val scene = match.film[shot.scene]
                val at = start + shot.start
                val hit = at + shot.hit
                val event = KINDS[shot.play]
                if (event != null) say(at + 100, event)
                else if (scene.beat != Beat.CARD) say(at + 100, "tamad", false, false, side(scene.home), "s" to score(match, shot.scene))
                when (shot.play) {
                    Play.RED -> say(hit, "piros", true)
                    Play.LINE -> say(hit, "golvonal")
                    else -> result(hit, scene)
                }
                if (shot.replays > 0) say(at + shot.length - shot.replays * Show.REPLAY, "ujra")
            }
            end = start + show.finale + 200
            if (show.cup && !show.open) say(start + show.finale + 3_600, "kupaemeles", true, true)
        } else {
            match.film.forEachIndexed { i, scene ->
                val at = start + d.classicStart(i)
                if (scene.beat != Beat.CARD) say(at + 100, "tamad", false, false, side(scene.home), "s" to score(match, i))
                result(if (scene.beat == Beat.CARD) at + 500 else at + Match.BUILD_UP, scene)
            }
            end = start + d.classicStart(match.film.size) + 200
        }
        if (match.reel >= 0) {
            say(end, if (match.spot != null) "tizenegyes_vegen" else "parbaj", true, true)
            return
        }
        winner(end, match, d)
    }

    private fun winner(end: Long, match: Match, d: Derby) {
        val home = Board.clubs.getValue(d.club)
        val away = Board.clubs.getValue(d.rivalClub ?: return)
        fun side(isHome: Boolean) = "ak" to Phrases.withArticle((if (isHome) home else away).name)
        val best = maxOf(match.score(true), match.score(false))
        val less = minOf(match.score(true), match.score(false))
        say(
            end, if (match.shootout) "vege_parbaj" else "vege", true, false, side(match.homeWon), name(if (match.homeWon) d.by else d.rival),
            "s" to "${NUMBERS[best]} ${NUMBERS[less]}"
        )
        if (news.any { "Három győzelem sorban" in it }) say(end + 100, "sorozat", true)
    }

    /** A játékosok által rúgott tizenegyes eredménye. */
    private fun penalty() {
        val kick = time.kick ?: return
        val d = new.derby ?: return
        say(
            time.landed + KICK_AT + flight(kick.ball.p),
            when (kick.beat) {
                Beat.GOAL, Beat.GOLDEN -> "pen_gol"
                Beat.SAVE -> "vedes"
                Beat.POST -> "kapufa"
                else -> "pen_melle"
            }, true, true
        )
        val match = d.match ?: return
        if (time.won) winner(time.kickEnd + 200, match, d)
        else if (kick.spot) say(time.kickEnd, "parbaj", true)
        else if (new.duel?.sudden == true && old.duel?.sudden == false) say(time.kickEnd - 400, "hirtelen", true, true)
    }

    private fun transfers() {
        time.signing?.let {
            val club = Board.clubs[it.club] ?: return@let
            val at = time.signingStart
            when {
                it.ware == Ware.STAR -> say(at, "sztar", true, true, "j" to it.name, club(club))
                it.ware == Ware.COACH -> say(at, "edzo", true, false, club(club))
                it.kind == 3 -> say(at, "sajat_sztar", true, true)
                else -> say(at, "akademia", true)
            }
        }
        if (new.phase == Phase.AUCTION && old.phase != Phase.AUCTION) say(time.end + 100, "licit", true, true)
        time.auction?.let { a ->
            val i = a.winners.indexOfFirst { it != null }
            if (i < 0) say(time.auctionStart + time.tempo.auction * 3 / 4, "licit_senki", true)
            else say(time.auctionStart + time.tempo.auction * 3 / 4, "licit_nyert", true, true, name(a.winners[i]!!), "j" to a.stars[i].name)
        }
    }

    private fun score(match: Match, upTo: Int): String = "${NUMBERS[match.score(true, upTo)]} ${NUMBERS[match.score(false, upTo)]}"

    private fun wheel() {
        val wheel = time.wheel ?: return
        say(time.wheelStart + 100, "kerek", false, false, name(wheel.player))
        say(time.wheelStart + time.tempo.spin, "kerek_${wheel.prize.name}", true, wheel.prize == Prize.M100)
    }

    private fun milestones() {
        if (new.players.count { it.near } > old.players.count { it.near }) say(time.end + 300, "kozel", true, true)
        if (new.round != old.round && new.playing) {
            new.crazy?.let { say(time.end, "orult_${it.name}", true, true) }
            new.race?.let { if (news.any { n -> "Városi verseny indul" in n }) say(time.end + 100, "verseny_${it.name}", true, true) }
            if (news.any { "Névadó szponzor" in it }) say(time.end + 200, "szponzor", true)
            if (new.settings.quest) Unit
            else if (new.round == new.settings.rounds) say(time.end + 200, "utolso", true)
            else if (new.round == new.settings.rounds / 2 + 1) say(time.end + 200, "felido")
        }
        news.firstNotNullOfOrNull { Regex("Városi verseny: (.+) megnyerte").find(it)?.groupValues?.get(1) }
            ?.let { say(time.end + 50, "verseny_nyert", true, false, "n" to it) }
        if (new.playing && news.any { it.startsWith("Részjutalom") }) say(time.end + 150, "reszjutalom", true)
        if (news.any { "lekéste a buszt" in it }) say(time.end + 200, "busz")
    }

    private fun clash() {
        val clash = time.clash ?: return
        say(time.clashStart + 100, "sorsolas")
        say(time.clashStart + time.tempo.clashStops + 200, "kihivo", true, false, name(clash.by))
    }

    private fun ending() {
        if (new.phase == Phase.REVEAL && old.phase != Phase.REVEAL) say(time.end + 200, "felfedes", true, true)
        if (new.phase == Phase.OVER && old.phase != Phase.OVER) {
            if (new.winner == null && new.settings.quest) say(time.end + 100, "kozos_vege", true)
            say(time.end + 400, "bajnok", true, true, name(new.ranking().first()))
            say(time.end + 450, "dijkioszto", true)
        }
    }

    companion object {
        /** A 3D-s jelenetek bevezető mondatai. */
        private val KINDS = mapOf(
            Play.FREE to "szabadrugas", Play.PENALTY to "tizenegyes", Play.HEAD to "szoglet", Play.SOLO to "szolo",
            Play.LONG to "tavoli", Play.CHIP to "emeles", Play.SCISSORS to "ollozas"
        )
        private val HOLE = Regex("\\{(\\w+)\\}")
        private val NUMBERS = listOf("nulla", "egy", "kettő", "három", "négy", "öt", "hat")

        fun script(phrases: Phrases, old: Game, new: Game, seed: Long, solid: Boolean = false): List<Line> =
            Commentary(phrases, old, new, seed, solid).script()

        /** A hangpróba mondata a beállításokban. */
        fun sample(phrases: Phrases): Line =
            Line(0, phrases.events.getValue("proba").first().map { if (it == GOAL_MARK) "${GOAL_MARK}4" else it }, key = true)
    }
}
