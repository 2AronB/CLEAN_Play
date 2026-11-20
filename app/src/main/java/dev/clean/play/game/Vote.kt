package dev.clean.play.game

import kotlin.random.Random

/**
 * Vote (F1, D-043): ten prompts, answered in secret, revealed together.
 * - "Who" prompts ("Who would survive longest on a desert island?"): everyone picks a
 *   player (themselves too). A point for everyone who picked the room's favourite
 *   (no points if nobody picked the same player as anyone else).
 * - "Scale" prompts ("From 1 to 10, how much do you love camping?"): everyone picks a
 *   number. A point for whoever is closest to the room's average.
 * Most points after the last prompt wins.
 *
 * Moves: "A:p2" or "A:7" answer (may change until everyone has answered);
 * "N" ready for the next prompt once the answers are shown.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Vote : GameType {
    override val id = "vote"
    override val title = "Vote"
    override val players = 3..12
    override val blurb = "Secret votes on silly questions about each other. Agree with the room to score."
    override val webOnly = true

    const val ROUNDS = 10
    const val SCALE_ROUNDS = 3
    val scale = 1..10

    override fun start(playerIds: List<String>, random: Random): GameState = VoteState(playerIds, random)
}

enum class VotePhase(val code: Char) { ANSWER('A'), REVEAL('R'), DONE('D') }

class VoteState(playerIds: List<String>, random: Random) : GameState {
    private val order = playerIds.toMutableList()

    /** "W" or "S" plus the prompt text, in play order. */
    private val prompts: List<Pair<Char, String>> =
        (VotePrompts.who.shuffled(random).take(Vote.ROUNDS - Vote.SCALE_ROUNDS).map { 'W' to it } +
            VotePrompts.scale.shuffled(random).take(Vote.SCALE_ROUNDS).map { 'S' to it }).shuffled(random)

    private var round = 0
    private var phase = VotePhase.ANSWER
    private val answers = mutableMapOf<String, String>()
    private val next = mutableSetOf<String>()
    private val scores = playerIds.associateWith { 0 }.toMutableMap()

    /** Who scored on the prompt just revealed. */
    private var scored: List<String> = emptyList()

    init {
        require(playerIds.size in Vote.players && playerIds.distinct().size == playerIds.size)
    }

    override val over: Boolean get() = phase == VotePhase.DONE
    private val kind: Char get() = prompts[round].first

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in order) return false
        return when {
            move.startsWith("A:") -> {
                val answer = move.removePrefix("A:")
                val valid = if (kind == 'W') answer in order else answer.toIntOrNull() in Vote.scale
                if (phase != VotePhase.ANSWER || !valid) return false
                answers[playerId] = answer
                if (answers.keys.containsAll(order)) reveal()
                true
            }
            move == "N" -> {
                if (phase != VotePhase.REVEAL) return false
                next += playerId
                if (next.containsAll(order)) advance()
                true
            }
            else -> false
        }
    }

    private fun reveal() {
        scored = if (kind == 'W') {
            val tally = answers.values.groupingBy { it }.eachCount()
            val top = tally.values.max()
            val favourites = tally.filterValues { it == top }.keys
            // Nobody agreeing with anybody is no favourite at all.
            if (top < 2) emptyList() else order.filter { answers[it] in favourites }
        } else {
            val numbers = order.associateWith { answers.getValue(it).toInt() }
            val average = numbers.values.average()
            val best = numbers.values.minOf { kotlin.math.abs(it - average) }
            order.filter { kotlin.math.abs(numbers.getValue(it) - average) == best }
        }
        scored.forEach { scores[it] = scores.getValue(it) + 1 }
        phase = VotePhase.REVEAL
    }

    private fun advance() {
        next.clear()
        answers.clear()
        scored = emptyList()
        if (round + 1 >= prompts.size) {
            phase = VotePhase.DONE
        } else {
            round++
            phase = VotePhase.ANSWER
        }
    }

    override fun remove(playerId: String): Boolean {
        if (playerId !in order || over) return true
        if (order.size - 1 < Vote.players.first) return false
        order -= playerId
        scores.remove(playerId)
        next -= playerId
        when (phase) {
            VotePhase.ANSWER -> {
                answers.remove(playerId)
                answers.entries.removeAll { it.value == playerId }
                if (answers.isNotEmpty() && answers.keys.containsAll(order)) reveal()
            }
            VotePhase.REVEAL -> if (next.containsAll(order)) advance()
            VotePhase.DONE -> Unit
        }
        return true
    }

    override fun view(playerId: String): String {
        val shown = phase != VotePhase.ANSWER
        return VoteView(
            phase = phase,
            round = round,
            rounds = prompts.size,
            kind = kind,
            prompt = prompts[round].second,
            order = order.toList(),
            answered = order.filter { it in answers },
            myAnswer = answers[playerId].orEmpty(),
            answers = if (shown) order.mapNotNull { id -> answers[id]?.let { id to it } } else emptyList(),
            scored = scored,
            scores = order.map { it to scores.getValue(it) },
            next = order.filter { it in next },
        ).encode()
    }

    // For tests only.
    internal val currentKind: Char get() = kind
    internal val currentRound: Int get() = round
    internal fun scoreOf(id: String): Int = scores.getValue(id)
}

/** What one phone is told. Prompts are plain ASCII without ";". */
data class VoteView(
    val phase: VotePhase,
    val round: Int,
    val rounds: Int,
    /** 'W' pick a player, 'S' pick a number from 1 to 10. */
    val kind: Char,
    val prompt: String,
    val order: List<String>,
    /** Who has answered (not what) while answers are still coming in. */
    val answered: List<String>,
    val myAnswer: String,
    /** Everyone's answer, once all are in. */
    val answers: List<Pair<String, String>>,
    /** Who scored a point on this prompt. */
    val scored: List<String>,
    val scores: List<Pair<String, Int>>,
    val next: List<String>,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        round.toString(),
        rounds.toString(),
        kind.toString(),
        prompt,
        order.joinToString(","),
        answered.joinToString(","),
        myAnswer,
        answers.joinToString(",") { "${it.first}=${it.second}" },
        scored.joinToString(","),
        scores.joinToString(",") { "${it.first}=${it.second}" },
        next.joinToString(","),
    ).joinToString(";")

    companion object {
        fun decode(text: String): VoteView? = try {
            val f = text.split(';')
            require(f.size == 12)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            fun pairs(s: String) = list(s).map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1] } }
            VoteView(
                phase = VotePhase.entries.first { it.code == f[0].single() },
                round = f[1].toInt(),
                rounds = f[2].toInt(),
                kind = f[3].single(),
                prompt = f[4],
                order = list(f[5]),
                answered = list(f[6]),
                myAnswer = f[7],
                answers = pairs(f[8]),
                scored = list(f[9]),
                scores = pairs(f[10]).map { it.first to it.second.toInt() },
                next = list(f[11]),
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
