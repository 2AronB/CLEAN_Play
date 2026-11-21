package dev.clean.play.game

import kotlin.random.Random

/**
 * Bluff (F2). Seven rounds. Each round shows a true fact with a blank. Everyone types a
 * fake answer meant to sound true. When all fakes are in, every phone shows the fakes
 * plus the real answer, shuffled, and everyone picks the one they think is true (not
 * their own). +2 for picking the truth; +1 to a fake's author for each player fooled.
 *
 * Moves: "F:text" write (or rewrite) your fake until all are in; "P:3" pick option 3
 * (may change until everyone has picked); "N" ready for the next round after the reveal.
 *
 * A fake that is the real answer, or that another player already wrote, is turned away
 * with a note on that player's phone only. That move returns true (nothing else changes)
 * so the host sends the player a fresh view carrying the note.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Bluff : GameType {
    override val id = "bluff"
    override val title = "Bluff"
    override val players = 3..10
    override val blurb = "Write a fake answer that sounds true. Fool the others, then spot the real one."
    override val webOnly = true

    const val ROUNDS = 7
    const val MAX_FAKE = 40
    const val TRUTH_POINTS = 2
    const val FOOL_POINTS = 1

    override fun start(playerIds: List<String>, random: Random): GameState = BluffState(playerIds, random)

    /** Host-side cleaning of typed text: printable ASCII, no separators, single spaces, capped. */
    fun clean(text: String): String =
        text.filter { it in ' '..'~' && it !in ";,=|" }
            .replace(Regex(" +"), " ")
            .trim()
            .take(MAX_FAKE)
            .trim()

    /** For "is this the same answer?": no case, no leading a/an/the, letters and digits only. */
    fun key(text: String): String =
        text.lowercase().trim()
            .replace(Regex("^(a|an|the)\\s+"), "")
            .filter { it.isLetterOrDigit() }
}

enum class BluffPhase(val code: Char) { WRITE('W'), PICK('P'), REVEAL('R'), DONE('D') }

/** Why a fake was turned away: it is the real answer, or someone else's fake. */
enum class BluffNotice(val code: String) { NONE(""), TRUTH("T"), TAKEN("D") }

class BluffState(playerIds: List<String>, private val random: Random) : GameState {
    private val order = playerIds.toMutableList()
    private val facts: List<BluffFact> = BluffFacts.all.shuffled(random).take(Bluff.ROUNDS)

    private var round = 0
    private var phase = BluffPhase.WRITE
    private val fakes = mutableMapOf<String, String>()
    private val notices = mutableMapOf<String, BluffNotice>()

    /** The shuffled answers of this round: author id, or null for the truth. */
    private var options: List<Pair<String?, String>> = emptyList()
    private val picks = mutableMapOf<String, Int>()
    private val next = mutableSetOf<String>()
    private val scores = playerIds.associateWith { 0 }.toMutableMap()

    /** Points earned in the round just revealed. */
    private var gained: Map<String, Int> = emptyMap()

    init {
        require(playerIds.size in Bluff.players && playerIds.distinct().size == playerIds.size)
        require(BluffFacts.all.size >= Bluff.ROUNDS)
    }

    override val over: Boolean get() = phase == BluffPhase.DONE
    private val fact: BluffFact get() = facts[round]

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in order) return false
        return when {
            move.startsWith("F:") -> write(playerId, Bluff.clean(move.removePrefix("F:")))
            move.startsWith("P:") -> {
                val index = move.removePrefix("P:").toIntOrNull() ?: return false
                if (phase != BluffPhase.PICK || index !in options.indices || options[index].first == playerId) return false
                picks[playerId] = index
                if (picks.keys.containsAll(order)) reveal()
                true
            }
            move == "N" -> {
                if (phase != BluffPhase.REVEAL) return false
                next += playerId
                if (next.containsAll(order)) advance()
                true
            }
            else -> false
        }
    }

    private fun write(playerId: String, fake: String): Boolean {
        if (phase != BluffPhase.WRITE || fake.isEmpty()) return false
        val key = Bluff.key(fake)
        val notice = when {
            key.isEmpty() -> return false
            key == Bluff.key(fact.answer) -> BluffNotice.TRUTH
            fakes.any { (id, other) -> id != playerId && Bluff.key(other) == key } -> BluffNotice.TAKEN
            else -> BluffNotice.NONE
        }
        notices[playerId] = notice
        if (notice != BluffNotice.NONE) return true
        fakes[playerId] = fake
        if (fakes.keys.containsAll(order)) startPicking()
        return true
    }

    private fun startPicking() {
        options = (order.map { it to fakes.getValue(it) } + (null to fact.answer)).shuffled(random)
        notices.clear()
        phase = BluffPhase.PICK
    }

    private fun reveal() {
        val earned = order.associateWith { 0 }.toMutableMap()
        picks.forEach { (picker, index) ->
            val author = options[index].first
            if (author == null) {
                earned[picker] = earned.getValue(picker) + Bluff.TRUTH_POINTS
            } else if (author in earned && author != picker) {
                earned[author] = earned.getValue(author) + Bluff.FOOL_POINTS
            }
        }
        earned.forEach { (id, points) -> scores[id] = scores.getValue(id) + points }
        gained = earned
        phase = BluffPhase.REVEAL
    }

    private fun advance() {
        next.clear()
        fakes.clear()
        notices.clear()
        picks.clear()
        options = emptyList()
        gained = emptyMap()
        if (round + 1 >= facts.size) {
            phase = BluffPhase.DONE
        } else {
            round++
            phase = BluffPhase.WRITE
        }
    }

    override fun remove(playerId: String): Boolean {
        if (playerId !in order || over) return true
        if (order.size - 1 < Bluff.players.first) return false
        order -= playerId
        scores.remove(playerId)
        notices.remove(playerId)
        next -= playerId
        picks.remove(playerId)
        when (phase) {
            BluffPhase.WRITE -> {
                fakes.remove(playerId)
                if (fakes.isNotEmpty() && fakes.keys.containsAll(order)) startPicking()
            }
            // Their fake stays on everyone's screen (indexes must not move); fooling
            // others with it no longer scores for anyone.
            BluffPhase.PICK -> if (picks.keys.containsAll(order)) reveal()
            BluffPhase.REVEAL -> {
                gained = gained - playerId
                if (next.containsAll(order)) advance()
            }
            BluffPhase.DONE -> Unit
        }
        return true
    }

    override fun view(playerId: String): String {
        val shown = phase == BluffPhase.REVEAL || phase == BluffPhase.DONE
        val picking = phase == BluffPhase.PICK || phase == BluffPhase.REVEAL
        return BluffView(
            phase = phase,
            round = round,
            rounds = facts.size,
            fact = fact.text,
            order = order.toList(),
            written = order.filter { it in fakes },
            myFake = fakes[playerId].orEmpty(),
            notice = notices[playerId] ?: BluffNotice.NONE,
            options = if (picking) options.map { it.second } else emptyList(),
            myOption = if (picking) options.indexOfFirst { it.first == playerId } else -1,
            picked = if (phase == BluffPhase.PICK) order.filter { it in picks } else emptyList(),
            myPick = picks[playerId] ?: -1,
            truth = if (phase == BluffPhase.REVEAL) options.indexOfFirst { it.first == null } else -1,
            authors = if (phase == BluffPhase.REVEAL) options.map { it.first ?: BluffView.TRUTH } else emptyList(),
            picks = if (phase == BluffPhase.REVEAL) order.mapNotNull { id -> picks[id]?.let { id to it } } else emptyList(),
            gained = if (shown) order.map { it to (gained[it] ?: 0) } else emptyList(),
            scores = order.map { it to scores.getValue(it) },
            next = order.filter { it in next },
        ).encode()
    }

    // For tests only.
    internal val currentPhase: BluffPhase get() = phase
    internal val currentRound: Int get() = round
    internal val answer: String get() = fact.answer
    internal fun scoreOf(id: String): Int = scores.getValue(id)
    internal fun optionOf(author: String?): Int = options.indexOfFirst { it.first == author }
}

/**
 * What one phone is told. Answer texts are cleaned (no ";" "," "=" "|"), so they never
 * clash with the separators. Lists are joined with ",", pairs with "=".
 */
data class BluffView(
    val phase: BluffPhase,
    val round: Int,
    val rounds: Int,
    /** The fact, with "___" for the blank. */
    val fact: String,
    val order: List<String>,
    /** Who has written a fake (not what) while fakes are coming in. */
    val written: List<String>,
    val myFake: String,
    /** Why this player's last fake was turned away. */
    val notice: BluffNotice,
    /** The shuffled answers, from the pick on; who wrote which is hidden until the reveal. */
    val options: List<String>,
    /** Index of this player's own fake in [options] (not pickable); -1 if none. */
    val myOption: Int,
    /** Who has picked (not what) while picks are coming in. */
    val picked: List<String>,
    val myPick: Int,
    /** Index of the real answer: only at the reveal. */
    val truth: Int,
    /** Author of each option ([TRUTH] for the real answer): only at the reveal. */
    val authors: List<String>,
    /** Who picked which option: only at the reveal. */
    val picks: List<Pair<String, Int>>,
    /** Points each player earned this round: at the reveal. */
    val gained: List<Pair<String, Int>>,
    val scores: List<Pair<String, Int>>,
    val next: List<String>,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        round.toString(),
        rounds.toString(),
        fact,
        order.joinToString(","),
        written.joinToString(","),
        myFake,
        notice.code,
        options.joinToString(","),
        myOption.toString(),
        picked.joinToString(","),
        myPick.toString(),
        truth.toString(),
        authors.joinToString(","),
        picks.joinToString(",") { "${it.first}=${it.second}" },
        gained.joinToString(",") { "${it.first}=${it.second}" },
        scores.joinToString(",") { "${it.first}=${it.second}" },
        next.joinToString(","),
    ).joinToString(";")

    companion object {
        const val FIELDS = 18

        /** Marks the real answer in [authors]. */
        const val TRUTH = "*"

        fun decode(text: String): BluffView? = try {
            val f = text.split(';')
            require(f.size == FIELDS)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            fun pairs(s: String) = list(s).map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1].toInt() } }
            BluffView(
                phase = BluffPhase.entries.first { it.code == f[0].single() },
                round = f[1].toInt(),
                rounds = f[2].toInt(),
                fact = f[3],
                order = list(f[4]),
                written = list(f[5]),
                myFake = f[6],
                notice = BluffNotice.entries.first { it.code == f[7] },
                options = list(f[8]),
                myOption = f[9].toInt(),
                picked = list(f[10]),
                myPick = f[11].toInt(),
                truth = f[12].toInt(),
                authors = list(f[13]),
                picks = pairs(f[14]),
                gained = pairs(f[15]),
                scores = pairs(f[16]),
                next = list(f[17]),
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
