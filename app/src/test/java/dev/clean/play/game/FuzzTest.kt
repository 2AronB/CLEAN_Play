package dev.clean.play.game

import dev.clean.play.net.LocalNetwork
import dev.clean.play.session.ClientSession
import dev.clean.play.session.HostSession
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Every game, every table size and setting, played by a mix of sensible players, near-miss
 * moves and junk, with clock ticks and players removed along the way. After every step it
 * checks the promises the shared code relies on:
 *
 * - no move, tick or removal ever throws;
 * - a refused move (false) changes nothing anyone can see; a tick that says "no fresh view"
 *   changed nothing anyone can see (the host only sends views when told to);
 * - every view fits the wire unchanged (printable ASCII, at most 16000 characters) and reads
 *   back the way the page reads it;
 * - a finished game stays finished, and a removed player can no longer move;
 * - the same seed and moves give the same game (randomness only from the seed);
 * - secret choices stay secret: whichever of two secret choices a player makes (a bid, a vote,
 *   a fake answer, passed cards...), every other phone gets exactly the same view, until the
 *   game itself reveals them. Some moves (skipping a Charades word, flipping a Defuse switch)
 *   must not change any other phone at all.
 *
 * Failures are collected, not stopped at, and each names the game, table, seed and step so
 * it can be replayed.
 */
class FuzzTest {
    private sealed interface Step {
        data class M(val p: String, val m: String) : Step
        data class T(val ms: Long) : Step
        data class R(val p: String) : Step
    }

    /** How one game is played and checked. */
    private class Spec(
        val type: GameType,
        /** A sensible move for [me], reading the views (and, for progress, the state); null if none. */
        val smart: (state: GameState, views: Map<String, String>, me: String, r: Random) -> String?,
        /** Reads a view back as the page would; returns it re-encoded, or null if unreadable. */
        val reread: ((String) -> String?)? = null,
        /** For games without a reader: how many ';' fields every view has. */
        val fields: Int = 0,
        /** Move kinds whose value other phones must not learn (compared two ways). */
        val secret: List<String> = emptyList(),
        /** Move kinds that must not change any other phone's view at all. */
        val invisible: List<String> = emptyList(),
        /** The part of a view that changes when the game moves on (and may then reveal choices). */
        val stage: (String) -> String = { it.split(';').take(2).joinToString(";") },
        /** Blanks a clock the page counts down by itself, so a tick need not resend it. */
        val clock: (String) -> String = { it },
        /** Both choices were taken the same way on the chooser's own phone (e.g. neither turned away). */
        val sameForMe: (String, String) -> Boolean = { _, _ -> true },
        /** What this phone must never be told (roles, other hands...); a problem, or null. */
        val audit: (state: GameState, id: String, view: String) -> String? = { _, _, _ -> null },
        val steps: Int = 300,
        val seeds: Int = 6,
    )

    private val failures = mutableListOf<String>()
    private val finished = mutableMapOf<String, Pair<Int, Int>>()
    private var compared = 0
    private var hidden = 0
    private val did = mutableMapOf<String, Int>()
    private fun count(what: String) { did[what] = (did[what] ?: 0) + 1 }

    @Before
    fun clean() = Hearts.forgetSeats()

    // ---------------- sensible players ----------------

    private fun <T> List<T>.pick(r: Random): T? = if (isEmpty()) null else this[r.nextInt(size)]
    private fun others(views: Map<String, String>, me: String) = views.keys.filter { it != me }
    private val words = listOf("cat", "Cats", "the dog", "dog", "red", "Red!", "pizza", "a pizza", "blue", "moon", "x")

    private fun drawing(r: Random): String = List(1 + r.nextInt(3)) {
        List(1 + r.nextInt(5)) { List(4) { Telephone.DIGITS[r.nextInt(Telephone.DIGITS.length)] }.joinToString("") }.joinToString("")
    }.joinToString(".")

    private val specs: List<Spec> = listOf(
        Spec(CrazyEights, smart = { _, v, me, r ->
            Bots.eights(v.getValue(me), me) ?: if (r.nextInt(4) == 0) "D" else null
        }, reread = { EightsView.decode(it)?.encode() }, audit = { s, id, v ->
            val view = EightsView.decode(v)!!
            if (view.hand != (s as EightsState).handOf(id)) "hand is not their own" else null
        }),

        Spec(LiarsDice, smart = { _, v, me, r ->
            val d = DiceView.decode(v.getValue(me))!!
            if (d.turn != me || d.winner != null) null
            else if (r.nextInt(3) == 0 && d.bid != null) "L"
            else {
                val b = d.bid
                val count = (b?.count ?: 1) + r.nextInt(2)
                val face = if (b != null && count == b.count) minOf(6, b.face + 1 + r.nextInt(2)) else 1 + r.nextInt(6)
                "B:$count:$face"
            }
        }, reread = { DiceView.decode(it)?.encode() }, audit = { s, id, v ->
            if (DiceView.decode(v)!!.mine != (s as DiceState).diceOf(id)) "dice are not their own" else null
        }),

        Spec(Defuse, smart = { _, v, me, r ->
            val next = runCatching { Bots.DefuseTable(v).next() }.getOrNull()
            if (next != null && next.first == me && r.nextInt(6) != 0) next.second
            else listOf("C${r.nextInt(7)}", "T${r.nextInt(7)}", "L", "P${"abcdefghijkl"[r.nextInt(12)]}", "K").pick(r)
        }, reread = { DefuseView.decode(it)?.encode() }, audit = { _, id, v ->
            val view = DefuseView.decode(v)!!
            when {
                view.lines.any { it.owner == id } -> "holds a rule for their own panel"
                view.panel != null && view.seats.firstOrNull { it.id == id }?.kind != view.panel.kind -> "panel is not their own"
                else -> null
            }
        }, invisible = listOf("T"), stage = { it.take(1) },
            clock = { v -> v.split(';').toMutableList().also { it[1] = "" }.joinToString(";") }),

        Spec(Impostor, smart = { _, v, me, r ->
            val view = ImpostorView.decode(v.getValue(me))!!
            when (view.phase) {
                ImpostorPhase.CLUES -> if (r.nextInt(5) == 0) "R:0" else "R:1"
                ImpostorPhase.VOTE -> "V:${others(v, me).pick(r)}"
                ImpostorPhase.GUESS -> "G:${r.nextInt(Impostor.CHOICES)}"
                ImpostorPhase.DONE -> null
            }
        }, reread = { ImpostorView.decode(it)?.encode() }, audit = { s, id, v ->
            val view = ImpostorView.decode(v)!!
            val st = s as ImpostorState
            val revealed = view.phase == ImpostorPhase.GUESS || view.phase == ImpostorPhase.DONE
            when {
                id == st.impostorId && view.phase != ImpostorPhase.DONE && (view.word.isNotEmpty() || v.contains(";${st.secretWord};")) -> "impostor is told the word"
                id != st.impostorId && view.youAreImpostor -> "told they are the impostor"
                !revealed && view.impostor.isNotEmpty() -> "told who the impostor is before the vote"
                id != st.impostorId && view.choices.isNotEmpty() -> "sees the impostor's choices"
                !revealed && view.votes.isNotEmpty() -> "sees votes before all are in"
                else -> null
            }
        }, secret = listOf("V:"), stage = { it.take(1) }),

        Spec(Vote, smart = { _, v, me, r ->
            val view = VoteView.decode(v.getValue(me))!!
            when (view.phase) {
                VotePhase.ANSWER -> if (view.kind == 'W') "A:${v.keys.toList().pick(r)}" else "A:${1 + r.nextInt(10)}"
                VotePhase.REVEAL -> "N"
                VotePhase.DONE -> null
            }
        }, reread = { VoteView.decode(it)?.encode() }, secret = listOf("A:")),

        Spec(Telephone, smart = { _, v, me, r ->
            val view = TelephoneView.decode(v.getValue(me))!!
            when (view.phase) {
                TelephonePhase.PLAY -> if (view.step % 2 == 1) "D:${drawing(r)}" else "T:${words.pick(r)} ${r.nextInt(100)}"
                TelephonePhase.REVEAL -> "N"
                TelephonePhase.DONE -> null
            }
        }, reread = { TelephoneView.decode(it)?.encode() }, secret = listOf("T:", "D:")),

        Spec(Bluff, smart = { s, v, me, r ->
            val view = BluffView.decode(v.getValue(me))!!
            when (view.phase) {
                BluffPhase.WRITE -> "F:" + when (r.nextInt(6)) {
                    0 -> (s as BluffState).answer
                    1 -> words.pick(r)
                    else -> "fake ${r.nextInt(1000)}"
                }
                BluffPhase.PICK -> "P:${r.nextInt(view.options.size.coerceAtLeast(1))}"
                BluffPhase.REVEAL -> "N"
                BluffPhase.DONE -> null
            }
        }, reread = { BluffView.decode(it)?.encode() }, secret = listOf("F:", "P:"),
            sameForMe = { a, b -> a.split(';')[7] == b.split(';')[7] }),

        Spec(BidGame, smart = { _, v, me, r ->
            val view = BidView.decode(v.getValue(me))!!
            when (view.phase) {
                BidPhase.BID -> view.hand.pick(r)?.let { "B:$it" }
                BidPhase.REVEAL -> "N"
                BidPhase.DONE -> null
            }
        }, reread = { BidView.decode(it)?.encode() }, audit = { s, id, v ->
            if (BidView.decode(v)!!.hand.toSet() != (s as BidState).handOf(id)) "hand is not their own" else null
        }, secret = listOf("B:")),

        Spec(Charades, smart = { _, v, me, r ->
            val view = CharadesView.decode(v.getValue(me))!!
            if (view.actor != me) null else when (view.phase) {
                CharadesPhase.WAIT -> "S"
                CharadesPhase.ACT -> listOf("K", "Y", "Y").pick(r)
                CharadesPhase.CHOOSE -> if (r.nextInt(5) == 0) "B" else "G:${others(v, me).pick(r)}"
                CharadesPhase.DONE -> null
            }
        }, reread = { CharadesView.decode(it)?.encode() }, audit = { s, id, v ->
            val view = CharadesView.decode(v)!!
            val word = (s as CharadesState).currentWord
            when {
                id != view.actor && (view.word.isNotEmpty() || view.category.isNotEmpty()) -> "sees the word while someone else acts"
                id != view.actor && word != null && view.phase != CharadesPhase.WAIT && view.guessed.none { it.first == word } && v.contains(word) -> "the current word is somewhere in their view"
                else -> null
            }
        }, invisible = listOf("K"), stage = { it.take(1) }),

        Spec(Heist, smart = { s, v, me, r ->
            val f = v.getValue(me).split(';')
            when (f[0]) {
                "B" -> "R:1"
                "D" -> if (r.nextInt(4) == 0) "V" else "R:1"
                "P" -> "S:" + if (r.nextInt(4) != 0) runCatching { (s as HeistState).answerOf(me) }.getOrDefault(0) else r.nextInt(Heist.SETTINGS)
                "V" -> if (r.nextInt(3) == 0) "A:-" else "A:${others(v, me).pick(r)}"
                "F" -> if (r.nextInt(3) == 0) "F:-" else "F:${others(v, me).pick(r)}"
                else -> null
            }
        }, fields = 22, audit = { s, id, v ->
            val f = v.split(';')
            val officer = (s as HeistState).officerId
            when {
                id != officer && (f[7] != "C" || f[8].isNotEmpty() || f[9].isNotEmpty()) -> "told they are the officer, or the officer's evidence"
                id == officer && f[7] != "O" -> "officer not told"
                f[0] != "E" && f[18].isNotEmpty() -> "sees the result before the end"
                f[0] != "E" && f[19].isNotEmpty() -> "sees the evidence log before the end"
                else -> null
            }
        }, secret = listOf("A:", "F:"), stage = { it.split(';').take(2).joinToString(";") }),

        Spec(Herd, smart = { _, v, me, r ->
            val view = HerdView.decode(v.getValue(me))!!
            when (view.phase) {
                HerdPhase.ANSWER -> "A:${words.pick(r)}"
                HerdPhase.REVEAL -> when (r.nextInt(5)) {
                    0 -> "J:${v.keys.toList().pick(r)}:${v.keys.toList().pick(r)}"
                    1 -> "S:${v.keys.toList().pick(r)}"
                    else -> "N"
                }
                HerdPhase.DONE -> null
            }
        }, reread = { HerdView.decode(it)?.encode() }, secret = listOf("A:")),

        Spec(Categories, smart = { _, v, me, r ->
            val view = CategoriesView.decode(v.getValue(me))!!
            when (view.phase) {
                CategoriesPhase.WRITE -> if (r.nextInt(4) == 0) "F" else {
                    val start = if (r.nextBoolean()) view.letter.toString() else "q"
                    "A:${r.nextInt(Categories.PER_ROUND)}:$start${words.pick(r)}"
                }
                CategoriesPhase.REVIEW -> if (r.nextInt(3) == 0) "X:${r.nextInt(Categories.PER_ROUND)}:${others(v, me).pick(r)}" else "N"
                CategoriesPhase.DONE -> null
            }
        }, reread = { CategoriesView.decode(it)?.encode() }, secret = listOf("A:")),

        Spec(Hearts, smart = { _, v, me, r ->
            val view = HeartsView.decode(v.getValue(me))!!
            when (view.phase) {
                // Mostly the circle in seat-id order (so it settles), sometimes anyone.
                HeartsPhase.SEATS -> {
                    val ring = v.keys.sorted()
                    if (r.nextInt(6) == 0) "L:${others(v, me).pick(r)}" else "L:${ring[(ring.indexOf(me) + 1) % ring.size]}"
                }
                HeartsPhase.PASS -> "P:" + view.hand.shuffled(r).take(view.passCount).joinToString(".") { it.code }
                HeartsPhase.PLAY -> view.legal.pick(r)?.let { "C:${it.code}" }
                HeartsPhase.ROUND -> "N"
                HeartsPhase.DONE -> if (r.nextInt(5) == 0) "S" else null
            }
        }, reread = { HeartsView.decode(it)?.encode() }, secret = listOf("L:", "P:"),
            stage = { f -> f.split(';').let { "${it[0]};${it[3]};${it[8]}" } }, seeds = 4, audit = { s, id, v ->
            val view = HeartsView.decode(v)!!
            when {
                view.hand.toSet() != (s as HeartsState).handOf(id).toSet() -> "hand is not their own"
                !view.hand.containsAll(view.myPass) -> "passing cards they do not hold"
                else -> null
            }
        }),

        Spec(Crew, smart = { _, v, me, r ->
            val f = v.getValue(me).split(';')
            when (f[0]) {
                "B", "L" -> "R:1"
                "P" -> {
                    val mine = f[4]
                    val options = buildList {
                        if ('H' in mine) { add("S:${1 + r.nextInt(3)}"); add("S:2"); add("P:${r.nextInt(3) - 1}"); add("U:${r.nextInt(3) - 1}") }
                        if ('B' in mine) add("T:${r.nextInt(2)}:${r.nextInt(3) - 1}")
                        if ('E' in mine) add("E:${CrewState.CHANNELS.pick(r)}:${r.nextInt(11) * 10}")
                        if ('L' in mine) { add("C:${r.nextInt(2)}"); add("F"); add("A") }
                        if ('S' in mine) add("G")
                        if ('D' in mine) { add("M:${r.nextInt(2)}"); add("H:${r.nextInt(2)}") }
                        if ('Y' in mine) { add("L:${r.nextInt(2)}"); add("D") }
                    }
                    options.pick(r)
                }
                else -> null
            }
        }, fields = 11, audit = { _, _, v ->
            val f = v.split(';')
            val mine = f[4]
            val parts = if (f[6].isEmpty()) emptyList() else f[6].split('|')
            val allowed = mine + if ('S' in mine) "N" else ""
            parts.firstOrNull { it[0] !in allowed }?.let { "sees ${it.take(12)} without that station (holds $mine)" }
                ?: if (f[0] == "P" && f[9].isNotEmpty()) "is sent the log while sailing (it names leaks and faults)" else null
        }, stage = { it.take(1) }, steps = 400, seeds = 4),
    )

    // ---------------- junk and near misses ----------------

    private val junk = listOf(
        "", ":", "::", "N", "S", "K", "L", "D", "F", "X", "V", "Y", "B", "G", "A", "H", "M", "T", "P", "R",
        "R:1", "R:0", "R:2", "A:", "B:", "P:", "C:", "F:", "J:", "G:", "V:", "X:", "T:", "D:", "H:1", "L:1", "M:1",
        "A:p0", "A:p99", "A:-1", "A:0", "A:11", "V:p0", "V:p99", "G:p0", "G:-1", "G:99", "B:0", "B:14", "B:1:7", "B:0:1",
        "P:2C.3C.4C", "P:QS.QS.QS", "C:QS", "C:2C", "C:ZZ", "P:8H", "P:8H:Z", "P:8H:S:S", "P:AS:", "L:p0", "L:p99",
        "T:0:-1", "T:2:1", "E:a:40", "E:x:40", "E:a:45", "E:a:-10", "E:e:110", "S:-1", "S:4", "S:99", "S:p0",
        "C0", "C-1", "C99", "T0", "T99", "Pa", "Pz", "P", "KK", "J:p0:p0", "J:p0:p99", "X:0:p0", "X:9:p1", "X:0:p1:p2",
        "A:0:", "A:6:apple", "A:-1:apple", "A:0:apple:pie", "D:AAAA", "D:AAA", "D:", "D:!!!!", "D:AAAA..BBBB",
        "T:;;;", "T:|", "T:   ", "F:;,=|", "F:   ", "F:the", "A:the", "A:!!!", "S:", "J:", "N:1", "R:1:1",
        "\u0001", "\u0000", "é", "A:é", "T:café", "F:\u001F", "A:a\nb",
    )

    private fun mutate(move: String, ids: List<String>, r: Random): String = when (r.nextInt(7)) {
        0 -> move.dropLast(1)
        1 -> "$move:${r.nextInt(5)}"
        2 -> move.replace(Regex("-?\\d+")) { (r.nextInt(30) - 5).toString() }
        3 -> move.replace(Regex("p\\d+")) { if (r.nextBoolean()) "p99" else ids.pick(r)!! }
        4 -> move + move
        5 -> move.substringBefore(':') + ":" + "x".repeat(r.nextInt(1, 300))
        else -> move.uppercase()
    }

    private fun bigJunk(r: Random): String = when (r.nextInt(3)) {
        0 -> "T:" + "y".repeat(5000)
        1 -> "D:" + "AAAA".repeat(800)
        else -> "A:0:" + "z".repeat(2000)
    }

    // ---------------- the checks ----------------

    private fun ids(n: Int) = (0 until n).map { "p$it" }

    private fun start(spec: Spec, ids: List<String>, seed: Long, option: Int): GameState {
        Hearts.forgetSeats()
        return spec.type.start(ids, Random(seed), option)
    }

    private fun replay(spec: Spec, ids: List<String>, seed: Long, option: Int, log: List<Step>): GameState {
        val s = start(spec, ids, seed, option)
        log.forEach { step ->
            when (step) {
                is Step.M -> s.move(step.p, step.m)
                is Step.T -> s.tick(step.ms)
                is Step.R -> s.remove(step.p)
            }
        }
        return s
    }

    private fun views(state: GameState, players: List<String>) = players.associateWith { state.view(it) }

    private fun fail(where: String, what: String) {
        if (failures.size < 400) failures += "$where: $what"
    }

    private fun checkView(spec: Spec, where: String, id: String, view: String, state: GameState? = null) {
        if (state != null) runCatching { spec.audit(state, id, view) }.getOrElse { "audit crashed: $it" }?.let { fail(where, "$id: $it") }
        if (view.length > 16000) fail(where, "view for $id is ${view.length} characters (the wire cuts at 16000)")
        val bad = view.firstOrNull { it !in ' '..'~' }
        if (bad != null) fail(where, "view for $id has character U+${bad.code.toString(16)} the wire drops: ${view.take(200)}")
        spec.reread?.let { reread ->
            val again = runCatching { reread(view) }.getOrNull()
            if (again == null) fail(where, "view for $id does not read back: ${view.take(300)}")
            else if (again != view) fail(where, "view for $id reads back differently:\n  sent ${view.take(300)}\n  read ${again.take(300)}")
        }
        if (spec.fields > 0) {
            val count = view.split(';').size
            if (count != spec.fields) fail(where, "view for $id has $count fields, not ${spec.fields}: ${view.take(300)}")
        }
    }

    /** With CLEAN_PAGE_CORPUS set, views are saved for app/src/test/js/page-check.mjs to draw. */
    private val corpus = System.getenv("CLEAN_PAGE_CORPUS")?.let { java.io.File(it).apply { mkdirs() } }

    private fun json(text: String) = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private fun runOne(spec: Spec, n: Int, option: Int, seed: Long) {
        val all = ids(n)
        val r = Random(seed * 7919 + n * 31 + option)
        val tag = "${spec.type.id} n=$n option=$option seed=$seed"
        var state = start(spec, all, seed, option)
        val log = mutableListOf<Step>()
        var players = all.toList()
        val gone = mutableListOf<String>()
        var before = views(state, players)
        before.forEach { (id, v) -> checkView(spec, "$tag start", id, v, state) }
        var wasOver = state.over
        val saver = if (corpus != null && seed == 1L) java.io.File(corpus, "${spec.type.id}.jsonl").let { java.io.FileWriter(it, true).buffered() } else null
        val saved = mutableMapOf<String, String>()
        fun save() {
            if (saver == null) return
            for (me in listOf(all.first(), all.last())) {
                val v = before[me] ?: continue
                if (saved[me] == v) continue
                saved[me] = v
                saver.write("{\"run\":${json(tag)},\"g\":${json(spec.type.id)},\"me\":${json(me)},\"players\":[${players.joinToString(",") { json(it) }}],\"v\":${json(v)}}\n")
            }
        }
        save()
        try {
            for (stepNo in 0 until spec.steps + 80 * n) {
                val where = "$tag step $stepNo"
                val roll = r.nextInt(100)
                try {
                    when {
                        // Time passes.
                        roll < 15 -> {
                            val ms = listOf(0L, -5L, 250L, 1000L, 1000L, 5000L, 20_000L, 60_000L).pick(r)!!
                            val fresh = state.tick(ms)
                            log += Step.T(ms)
                            val after = views(state, players)
                            if (!fresh && players.any { spec.clock(after.getValue(it)) != spec.clock(before.getValue(it)) }) {
                                val who = players.first { spec.clock(after.getValue(it)) != spec.clock(before.getValue(it)) }
                                fail(where, "tick($ms) said nothing changed but $who's view changed:\n  was ${before[who]!!.take(200)}\n  now ${after[who]!!.take(200)}")
                            }
                            after.forEach { (id, v) -> checkView(spec, where, id, v, state) }
                            before = after
                        }
                        // The host removes someone (rarely), or someone unknown.
                        roll == 15 && r.nextInt(4) == 0 -> {
                            val who = if (r.nextInt(5) == 0) "p99" else players.pick(r)!!
                            val goesOn = state.remove(who)
                            log += Step.R(who)
                            if (!goesOn) return
                            if (who in players) { players = players - who; gone += who }
                            if (players.isEmpty()) return
                            before = views(state, players)
                            before.forEach { (id, v) -> checkView(spec, where, id, v, state) }
                        }
                        else -> {
                            // A removed player still tapping.
                            val me = if (gone.isNotEmpty() && r.nextInt(20) == 0) gone.pick(r)!! else players.pick(r)!!
                            val good = if (me in gone) null else runCatching { spec.smart(state, before, me, r) }.getOrElse {
                                fail(where, "test player crashed reading $me's view: $it"); null
                            }
                            val move = when {
                                good != null && roll < 70 -> good
                                good != null && roll < 85 -> mutate(good, all, r)
                                r.nextInt(50) == 0 -> bigJunk(r)
                                else -> junk.pick(r)!!
                            }
                            secretCheck(spec, where, state, all, seed, option, log, players, before, me, move, r)
                            val ok = state.move(me, move)
                            log += Step.M(me, move)
                            val after = views(state, players)
                            if (!ok && after != before) {
                                val who = players.first { after[it] != before[it] }
                                fail(where, "refused move \"${move.take(60)}\" by $me changed $who's view:\n  was ${before[who]!!.take(200)}\n  now ${after[who]!!.take(200)}")
                            }
                            if (ok && me in gone) fail(where, "removed player $me made move \"${move.take(60)}\"")
                            if (ok && spec.invisible.any { move.startsWith(it) }) {
                                hidden++
                                players.filter { it != me && after[it] != before[it] }.forEach { who ->
                                    fail(where, "\"$move\" by $me should be invisible but changed $who's view:\n  was ${before[who]!!.take(200)}\n  now ${after[who]!!.take(200)}")
                                }
                            }
                            if (ok) after.forEach { (id, v) -> checkView(spec, where, id, v, state) }
                            before = after
                        }
                    }
                } catch (e: Throwable) {
                    fail(where, "threw ${e::class.simpleName}: ${e.message} (last step ${log.lastOrNull()})\n  ${e.stackTrace.take(4).joinToString("\n  ")}")
                    return
                }
                if (wasOver && !state.over) fail(where, "game was over and is now running again (${log.last()})")
                wasOver = state.over
                save()
            }
        } finally {
            saver?.close()
        }
        val (runs, done) = finished[spec.type.id] ?: (0 to 0)
        finished[spec.type.id] = (runs + 1) to (done + if (state.over) 1 else 0)

        // Same seed, same moves: same game.
        val again = replay(spec, all, seed, option, log)
        val a = views(state, players)
        val b = views(again, players)
        if (a != b || state.over != again.over) fail(tag, "replaying the same moves gave a different game")
    }

    /**
     * If [move] is a secret choice, makes a second copy of the game where [me] makes a
     * different choice of the same kind instead. While neither choice moves the game on,
     * every other phone must see exactly the same thing in both games.
     */
    private fun secretCheck(
        spec: Spec, where: String, state: GameState, all: List<String>, seed: Long, option: Int,
        log: List<Step>, players: List<String>, before: Map<String, String>, me: String, move: String, r: Random,
    ) {
        val kind = spec.secret.firstOrNull { move.startsWith(it) } ?: return
        if (r.nextInt(3) != 0) return
        val other = (0 until 30).asSequence()
            .mapNotNull { runCatching { spec.smart(state, before, me, r) }.getOrNull() }
            .firstOrNull { it.startsWith(kind) && it != move } ?: return
        val copyA = replay(spec, all, seed, option, log)
        val copyB = replay(spec, all, seed, option, log)
        if (views(copyA, players) != before) {
            fail(where, "replaying the moves so far gave a different game")
            return
        }
        if (!copyA.move(me, move) || !copyB.move(me, other)) return
        if (!spec.sameForMe(copyA.view(me), copyB.view(me))) return
        val rest = players.filter { it != me }
        val va = views(copyA, rest)
        val vb = views(copyB, rest)
        val moved = rest.any { spec.stage(va.getValue(it)) != spec.stage(before.getValue(it)) || spec.stage(vb.getValue(it)) != spec.stage(before.getValue(it)) }
        if (moved) return
        compared++
        rest.firstOrNull { va[it] != vb[it] }?.let { who ->
            fail(where, "$who can tell \"$move\" from \"$other\" by $me:\n  ${va[who]!!.take(300)}\n  ${vb[who]!!.take(300)}")
        }
    }

    private fun runGame(spec: Spec) {
        val options = spec.type.options.indices.toList().ifEmpty { listOf(0) }
        for (n in spec.type.players) for (option in options) for (seed in 1L..spec.seeds) runOne(spec, n, option, seed)
    }

    private fun report(vararg games: GameType) {
        games.forEach { g ->
            val spec = specs.single { it.type == g }
            runGame(spec)
            val (runs, done) = finished[g.id] ?: (0 to 0)
            println("${g.id}: $runs runs, $done finished, $compared secret choices compared, $hidden invisible moves checked")
        }
        val distinct = failures.distinctBy { it.substringAfter(": ").take(80) }
        assertTrue("${failures.size} problems, ${distinct.size} kinds:\n\n" + distinct.take(40).joinToString("\n\n"), failures.isEmpty())
    }

    // ---------------- whole sessions: phones drop, rejoin and get removed ----------------

    /**
     * A host and phones over the in-memory network, through the same messages real phones
     * use. Phones drop and come back, the host removes people, ends games and starts again,
     * the clock runs. After every step each connected phone must hold exactly the view the
     * host would send it now (no stale screens), a dropped phone holds none, and nothing moves
     * while anyone is away.
     */
    private fun session(spec: Spec, n: Int, seed: Long) {
        val tag = "session ${spec.type.id} n=$n seed=$seed"
        val r = Random(seed * 104729 + n)
        Hearts.forgetSeats()
        val net = LocalNetwork()
        val host = HostSession(net.host, "Host", Random(seed)).also { it.start() }
        host.selectGame(spec.type.id)
        if (spec.type.options.isNotEmpty()) host.selectOption(r.nextInt(spec.type.options.size))
        val radios = mutableListOf<LocalNetwork.Client>()
        val phones = (1 until n).map { i ->
            val radio = net.newClient()
            ClientSession(radio, "P$i", "key-$i").also { c ->
                radios += radio
                c.start()
                c.join(c.hosts.single().id, host.joinCode)
                c.setReady(true)
            }
        }
        val seatOf = phones.associateWith { it.myId!! }
        if (!host.startGame()) return fail(tag, "could not start: ${host.startProblem}")
        val field = HostSession::class.java.getDeclaredField("game").apply { isAccessible = true }
        fun game() = field.get(host) as GameState?
        val removed = mutableSetOf<ClientSession>()

        fun check(where: String) {
            val g = game()
            if (g == null) {
                if (host.gameView != null) fail(where, "host still shows a game after it ended")
                phones.filter { it !in removed && it.status == ClientSession.Status.IN_LOBBY && it.gameView != null }
                    .forEach { fail(where, "${it.myId} still shows a game after it ended") }
                return
            }
            if (host.gameView?.let(spec.clock) != spec.clock(g.view(HostSession.HOST_ID))) fail(where, "host's own view is stale")
            phones.filter { it !in removed }.forEach { phone ->
                when (phone.status) {
                    ClientSession.Status.IN_LOBBY -> {
                        val want = spec.clock(g.view(phone.myId!!))
                        if (phone.gameView?.let(spec.clock) != want) {
                            fail(where, "${phone.myId}'s screen is stale:\n  has  ${phone.gameView?.take(200)}\n  want ${want.take(200)}")
                        }
                    }
                    ClientSession.Status.LOST -> if (phone.gameView != null) fail(where, "dropped ${seatOf[phone]} still shows a game")
                    else -> Unit
                }
            }
        }

        for (stepNo in 0 until 500) {
            val where = "$tag step $stepNo"
            val g = game()
            val roll = r.nextInt(100)
            try {
                when {
                    g == null -> {
                        // Back in the lobby: everyone still here comes back and gets ready, then go again.
                        phones.filter { it !in removed && it.status == ClientSession.Status.LOST }.forEach { it.searchAgain(); it.join(it.hosts.single().id) }
                        phones.filter { it !in removed }.forEach { it.setReady(true) }
                        count("new games")
                        if (!host.startGame()) return
                    }
                    roll < 10 -> host.tick(listOf(250L, 1000L, 5000L, 30_000L).pick(r)!!)
                    roll < 13 -> phones.filter { it !in removed && it.status == ClientSession.Status.IN_LOBBY }.pick(r)?.let { count("drops"); radios[phones.indexOf(it)].dropConnection() }
                    roll < 24 && roll >= 13 -> phones.filter { it !in removed && it.status == ClientSession.Status.LOST }.pick(r)?.let { phone ->
                        count("rejoins")
                        phone.searchAgain()
                        phone.join(phone.hosts.single().id)
                        if (phone.myId != seatOf[phone]) fail(where, "${seatOf[phone]} came back as ${phone.myId}")
                    }
                    roll == 24 && r.nextInt(3) == 0 -> phones.filter { it !in removed }.pick(r)?.let { phone ->
                        count("removals")
                        removed += phone
                        host.remove(seatOf.getValue(phone))
                        if (phone.status != ClientSession.Status.REJECTED && phone.status != ClientSession.Status.LOST) fail(where, "removed ${seatOf[phone]} was not told")
                    }
                    roll == 25 && r.nextInt(3) == 0 -> host.endGame()
                    roll == 26 && g.over -> host.startGame()
                    else -> {
                        val ids = listOf(HostSession.HOST_ID) + phones.filter { it !in removed }.map { seatOf.getValue(it) }
                        val views = ids.associateWith { g.view(it) }
                        val me = ids.pick(r)!!
                        val move = runCatching { spec.smart(g, views, me, r) }.getOrNull()
                            ?: if (r.nextInt(3) == 0) junk.pick(r)!! else null
                        if (move != null) {
                            val paused = host.paused
                            val before = if (paused) views else null
                            count(if (paused) "moves while paused" else "moves")
                            if (me == HostSession.HOST_ID) host.move(move) else phones.first { seatOf[it] == me }.move(move)
                            if (before != null && ids.associateWith { g.view(it) } != before) fail(where, "\"$move\" by $me changed the game while it was paused")
                        }
                    }
                }
                check(where)
            } catch (e: Throwable) {
                return fail(where, "threw ${e::class.simpleName}: ${e.message}\n  ${e.stackTrace.take(5).joinToString("\n  ")}")
            }
        }
    }

    @Test fun sessions() {
        for (spec in specs) {
            val sizes = listOf(spec.type.players.first, (spec.type.players.first + spec.type.players.last) / 2, spec.type.players.last).distinct()
            for (n in sizes) for (seed in 1L..3) session(spec, n, seed)
        }
        println("sessions: $did")
        val distinct = failures.distinctBy { it.substringAfter(": ").take(60) }
        assertTrue("${failures.size} problems, ${distinct.size} kinds:\n\n" + distinct.take(40).joinToString("\n\n"), failures.isEmpty())
    }

    @Test fun eights() = report(CrazyEights)
    @Test fun dice() = report(LiarsDice)
    @Test fun defuse() = report(Defuse)
    @Test fun impostor() = report(Impostor)
    @Test fun vote() = report(Vote)
    @Test fun telephone() = report(Telephone)
    @Test fun bluff() = report(Bluff)
    @Test fun bid() = report(BidGame)
    @Test fun charades() = report(Charades)
    @Test fun heist() = report(Heist)
    @Test fun herd() = report(Herd)
    @Test fun categories() = report(Categories)
    @Test fun hearts() = report(Hearts)
    @Test fun crew() = report(Crew)
}
