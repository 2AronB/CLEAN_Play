package dev.clean.play.game

import kotlin.random.Random

/**
 * Herd (D-049): think like the room. Eight prompts ("Name a pizza topping"). Everyone
 * types an answer in secret. When all are in, matching answers are grouped and shown.
 * Everyone in the biggest group scores a point (several biggest groups all score; if
 * nobody matched anyone, nobody scores).
 *
 * Answers match when they are the same apart from case, spaces, punctuation, a leading
 * a/an/the and a plural "s". Anything else ("peperoni" and "pepperoni") the players
 * join by hand during the reveal: any phone may put two answers together, or split a
 * group back apart. Points are counted when everyone taps Next.
 *
 * Moves: "A:text" answer (may change until all are in); "J:p1:p3" put p3's answer with
 * p1's; "S:p3" split the group holding p3's answer back into automatic matches;
 * "N" ready for the next prompt.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Herd : GameType {
    override val id = "herd"
    override val title = "Herd"
    override val players = 3..12
    override val blurb = "Answer a simple question the way you think everyone else will. Match the crowd to score."

    const val ROUNDS = 8
    const val MAX_ANSWER = 30

    override fun start(playerIds: List<String>, random: Random): GameState = HerdState(playerIds, random)

    /** Host-side cleaning of typed text: printable ASCII, no separators, single spaces, capped. */
    fun clean(text: String): String =
        text.filter { it in ' '..'~' && it !in ";,=|" }
            .replace(Regex(" +"), " ")
            .trim()
            .take(MAX_ANSWER)
            .trim()

    /** For "is this the same answer?": no case, no leading a/an/the, letters and digits only, no plural s. */
    fun key(text: String): String {
        val plain = text.lowercase().trim()
            .replace(Regex("^(a|an|the)\\s+"), "")
            .filter { it.isLetterOrDigit() }
        return when {
            plain.length > 4 && plain.endsWith("ies") -> plain.dropLast(3) + "y"
            plain.length > 4 && plain.endsWith("es") && plain.dropLast(2).last() in "sxz" -> plain.dropLast(2)
            plain.length > 3 && plain.endsWith("s") && !plain.endsWith("ss") -> plain.dropLast(1)
            else -> plain
        }
    }
}

enum class HerdPhase(val code: Char) { ANSWER('A'), REVEAL('R'), DONE('D') }

class HerdState(playerIds: List<String>, random: Random) : GameState {
    private val order = playerIds.toMutableList()
    private val prompts: List<String> = HerdPrompts.all.shuffled(random).take(Herd.ROUNDS)

    private var round = 0
    private var phase = HerdPhase.ANSWER
    private val answers = mutableMapOf<String, String>()

    /** Joins made by hand during the reveal: answer key -> the key it was joined to. */
    private val joinedTo = mutableMapOf<String, String>()
    private val next = mutableSetOf<String>()
    private val scores = playerIds.associateWith { 0 }.toMutableMap()

    /** Who scored on the prompt just counted (shown with the next prompt's reveal cleared). */
    private var lastScored: List<String> = emptyList()

    init {
        require(playerIds.size in Herd.players && playerIds.distinct().size == playerIds.size)
        require(HerdPrompts.all.size >= Herd.ROUNDS)
    }

    override val over: Boolean get() = phase == HerdPhase.DONE

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in order) return false
        return when {
            move.startsWith("A:") -> {
                val answer = Herd.clean(move.removePrefix("A:"))
                if (phase != HerdPhase.ANSWER || Herd.key(answer).isEmpty()) return false
                answers[playerId] = answer
                if (answers.keys.containsAll(order)) phase = HerdPhase.REVEAL
                true
            }
            move.startsWith("J:") -> {
                val parts = move.removePrefix("J:").split(':')
                if (phase != HerdPhase.REVEAL || parts.size != 2) return false
                val a = answers[parts[0]]?.let { root(Herd.key(it)) } ?: return false
                val b = answers[parts[1]]?.let { root(Herd.key(it)) } ?: return false
                if (a == b) return false
                joinedTo[b] = a
                true
            }
            move.startsWith("S:") -> {
                if (phase != HerdPhase.REVEAL) return false
                val target = answers[move.removePrefix("S:")]?.let { root(Herd.key(it)) } ?: return false
                val members = answers.values.map { Herd.key(it) }.filter { root(it) == target }.toSet()
                if (members.size < 2) return false
                (members + joinedTo.filterValues { it in members }.keys).forEach { joinedTo.remove(it) }
                true
            }
            move == "N" -> {
                if (phase != HerdPhase.REVEAL) return false
                next += playerId
                if (next.containsAll(order)) advance()
                true
            }
            else -> false
        }
    }

    private fun root(key: String): String {
        var k = key
        // Joins never form a loop (a key is only ever joined to a root), but stay safe.
        repeat(64) { k = joinedTo[k] ?: return k }
        return k
    }

    /** Players' answers grouped, biggest group first; each group in seat order. */
    private fun groups(): List<List<String>> =
        order.filter { it in answers }
            .groupBy { root(Herd.key(answers.getValue(it))) }
            .values
            .sortedByDescending { it.size }

    /** Everyone in the biggest group(s), if that group has more than one player. */
    private fun scorers(): List<String> {
        val groups = groups()
        val top = groups.firstOrNull()?.size ?: 0
        if (top < 2) return emptyList()
        return groups.filter { it.size == top }.flatten()
    }

    private fun advance() {
        lastScored = scorers()
        lastScored.forEach { scores[it] = scores.getValue(it) + 1 }
        next.clear()
        answers.clear()
        joinedTo.clear()
        if (round + 1 >= prompts.size) {
            phase = HerdPhase.DONE
        } else {
            round++
            phase = HerdPhase.ANSWER
        }
    }

    override fun remove(playerId: String): Boolean {
        if (playerId !in order || over) return true
        if (order.size - 1 < Herd.players.first) return false
        order -= playerId
        scores.remove(playerId)
        next -= playerId
        answers.remove(playerId)
        when (phase) {
            HerdPhase.ANSWER -> if (answers.isNotEmpty() && answers.keys.containsAll(order)) phase = HerdPhase.REVEAL
            HerdPhase.REVEAL -> if (next.containsAll(order)) advance()
            HerdPhase.DONE -> Unit
        }
        return true
    }

    override fun view(playerId: String): String {
        val reveal = phase == HerdPhase.REVEAL
        val groups = if (reveal) groups() else emptyList()
        return HerdView(
            phase = phase,
            round = round,
            rounds = prompts.size,
            prompt = prompts[round],
            order = order.toList(),
            answered = if (phase == HerdPhase.ANSWER) order.filter { it in answers } else emptyList(),
            myAnswer = answers[playerId].orEmpty(),
            groups = groups.map { g -> g.map { it to answers.getValue(it) } },
            joined = groups.indices.filter { i -> groups[i].map { Herd.key(answers.getValue(it)) }.distinct().size > 1 },
            scoring = if (reveal) scorers() else lastScored,
            scores = order.map { it to scores.getValue(it) },
            next = order.filter { it in next },
        ).encode()
    }

    // For tests only.
    internal val currentPhase: HerdPhase get() = phase
    internal fun scoreOf(id: String): Int = scores.getValue(id)
}

/**
 * What one phone is told. Answers are cleaned (no ";" "," "=" "|"). Lists are joined with
 * ",", pairs with "=", groups with "|".
 */
data class HerdView(
    val phase: HerdPhase,
    val round: Int,
    val rounds: Int,
    val prompt: String,
    val order: List<String>,
    /** Who has answered (not what) while answers are coming in. */
    val answered: List<String>,
    val myAnswer: String,
    /** At the reveal: the answers grouped, biggest first, as (player, answer). */
    val groups: List<List<Pair<String, String>>>,
    /** Indexes of [groups] that players joined by hand (these can be split again). */
    val joined: List<Int>,
    /** At the reveal: who would score now. At the end: who scored on the last prompt. */
    val scoring: List<String>,
    val scores: List<Pair<String, Int>>,
    val next: List<String>,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        round.toString(),
        rounds.toString(),
        prompt,
        order.joinToString(","),
        answered.joinToString(","),
        myAnswer,
        groups.joinToString("|") { g -> g.joinToString(",") { "${it.first}=${it.second}" } },
        joined.joinToString(","),
        scoring.joinToString(","),
        scores.joinToString(",") { "${it.first}=${it.second}" },
        next.joinToString(","),
    ).joinToString(";")

    companion object {
        const val FIELDS = 12

        fun decode(text: String): HerdView? = try {
            val f = text.split(';')
            require(f.size == FIELDS)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            fun pair(s: String) = s.split('=').let { p -> require(p.size == 2); p[0] to p[1] }
            HerdView(
                phase = HerdPhase.entries.first { it.code == f[0].single() },
                round = f[1].toInt(),
                rounds = f[2].toInt(),
                prompt = f[3],
                order = list(f[4]),
                answered = list(f[5]),
                myAnswer = f[6],
                groups = if (f[7].isEmpty()) emptyList() else f[7].split('|').map { g -> list(g).map(::pair) },
                joined = list(f[8]).map { it.toInt() },
                scoring = list(f[9]),
                scores = list(f[10]).map { pair(it).let { (a, b) -> a to b.toInt() } },
                next = list(f[11]),
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
