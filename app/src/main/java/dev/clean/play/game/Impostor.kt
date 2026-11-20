package dev.clean.play.game

import kotlin.random.Random

/**
 * Impostor (F1, D-043). Every phone shows the same secret word, except one: the impostor
 * sees only the category. Going round in the order shown, everyone says one word about
 * the secret out loud, twice. Then everyone votes on their phone at once. If the impostor
 * gets the most votes, they get one guess at the word to steal the win.
 *
 * Moves: "R:1" / "R:0" ready (or not) to vote; "V:p2" vote for a player (may change until
 * everyone has voted); "G:3" the caught impostor's guess, an index into the choices.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Impostor : GameType {
    override val id = "impostor"
    override val title = "Impostor"
    override val players = 3..12
    override val blurb = "Everyone knows the secret word but one. Talk, then vote out the impostor."
    override val webOnly = true

    /** How many words the caught impostor chooses from. */
    const val CHOICES = 8

    override fun start(playerIds: List<String>, random: Random): GameState = ImpostorState(playerIds, random)
}

enum class ImpostorPhase(val code: Char) { CLUES('C'), VOTE('V'), GUESS('G'), DONE('D') }

class ImpostorState(playerIds: List<String>, random: Random) : GameState {
    private val category = ImpostorWords.categories.random(random)
    private val word = category.words.random(random)
    private val impostor = playerIds.random(random)

    /** Speaking order: starts with someone who knows the word. */
    private val order = playerIds.toMutableList().also { list ->
        val first = list.filter { it != impostor }.random(random)
        while (list.first() != first) list.add(list.removeAt(0))
    }
    private val choices = (category.words.filter { it != word }.shuffled(random).take(Impostor.CHOICES - 1) + word).shuffled(random)

    private var phase = ImpostorPhase.CLUES
    private val ready = mutableSetOf<String>()
    private val votes = mutableMapOf<String, String>()
    private var guess: String? = null

    /** "I" the impostor won, "P" the players did; empty while playing. */
    private var winner = ""

    init {
        require(playerIds.size in Impostor.players && playerIds.distinct().size == playerIds.size)
    }

    override val over: Boolean get() = phase == ImpostorPhase.DONE

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in order) return false
        val parts = move.split(':')
        if (parts.size != 2) return false
        return when (parts[0]) {
            "R" -> {
                if (phase != ImpostorPhase.CLUES || parts[1] !in setOf("0", "1")) return false
                if (parts[1] == "1") ready += playerId else ready -= playerId
                if (ready.containsAll(order)) phase = ImpostorPhase.VOTE
                true
            }
            "V" -> {
                val target = parts[1]
                if (phase != ImpostorPhase.VOTE || target == playerId || target !in order) return false
                votes[playerId] = target
                if (votes.keys.containsAll(order)) count()
                true
            }
            "G" -> {
                val pick = parts[1].toIntOrNull()?.let { choices.getOrNull(it) } ?: return false
                if (phase != ImpostorPhase.GUESS || playerId != impostor) return false
                guess = pick
                winner = if (pick == word) "I" else "P"
                phase = ImpostorPhase.DONE
                true
            }
            else -> false
        }
    }

    /** Everyone has voted: the impostor is caught only with more votes than anyone else. */
    private fun count() {
        val tally = votes.values.groupingBy { it }.eachCount()
        val top = tally.values.max()
        val leaders = tally.filterValues { it == top }.keys
        if (leaders.singleOrNull() == impostor) {
            phase = ImpostorPhase.GUESS
        } else {
            winner = "I"
            phase = ImpostorPhase.DONE
        }
    }

    override fun remove(playerId: String): Boolean {
        if (playerId !in order) return true
        if (over) return true
        if (playerId == impostor || order.size - 1 < Impostor.players.first) return false
        order -= playerId
        ready -= playerId
        votes.remove(playerId)
        votes.entries.removeAll { it.value == playerId }
        when (phase) {
            ImpostorPhase.CLUES -> if (ready.containsAll(order)) phase = ImpostorPhase.VOTE
            ImpostorPhase.VOTE -> if (votes.keys.containsAll(order)) count()
            else -> Unit
        }
        return true
    }

    override fun view(playerId: String): String {
        val revealed = phase == ImpostorPhase.GUESS || phase == ImpostorPhase.DONE
        val isImpostor = playerId == impostor
        return ImpostorView(
            phase = phase,
            order = order.toList(),
            category = category.name,
            // The impostor never learns the word from the game until it is over.
            word = if (isImpostor && phase != ImpostorPhase.DONE) "" else word,
            youAreImpostor = isImpostor,
            ready = order.filter { it in ready },
            voted = order.filter { it in votes },
            myVote = votes[playerId].orEmpty(),
            votes = if (revealed) order.mapNotNull { v -> votes[v]?.let { v to it } } else emptyList(),
            impostor = if (revealed) impostor else "",
            choices = if (phase == ImpostorPhase.GUESS && isImpostor) choices else emptyList(),
            guess = guess.orEmpty(),
            winner = winner,
        ).encode()
    }

    // For tests only.
    internal val secretWord: String get() = word
    internal val impostorId: String get() = impostor
    internal val currentPhase: ImpostorPhase get() = phase
    internal fun choiceIndex(text: String): Int = choices.indexOf(text)
}

/** What one phone is told. Words are plain letters and spaces, so they never clash with the separators. */
data class ImpostorView(
    val phase: ImpostorPhase,
    val order: List<String>,
    val category: String,
    /** Empty on the impostor's phone until the game is over. */
    val word: String,
    val youAreImpostor: Boolean,
    val ready: List<String>,
    /** Who has voted (not for whom) while voting is open. */
    val voted: List<String>,
    val myVote: String,
    /** Voter to target, once the votes are in. */
    val votes: List<Pair<String, String>>,
    /** Shown once the votes are in. */
    val impostor: String,
    /** Only on the caught impostor's phone. */
    val choices: List<String>,
    val guess: String,
    /** "I" impostor won, "P" players won, empty while playing. */
    val winner: String,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        order.joinToString(","),
        category,
        word,
        if (youAreImpostor) "1" else "0",
        ready.joinToString(","),
        voted.joinToString(","),
        myVote,
        votes.joinToString(",") { "${it.first}=${it.second}" },
        impostor,
        choices.joinToString(","),
        guess,
        winner,
    ).joinToString(";")

    companion object {
        fun decode(text: String): ImpostorView? = try {
            val f = text.split(';')
            require(f.size == 13)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            ImpostorView(
                phase = ImpostorPhase.entries.first { it.code == f[0].single() },
                order = list(f[1]),
                category = f[2],
                word = f[3],
                youAreImpostor = f[4] == "1",
                ready = list(f[5]),
                voted = list(f[6]),
                myVote = f[7],
                votes = list(f[8]).map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1] } },
                impostor = f[9],
                choices = list(f[10]),
                guess = f[11],
                winner = f[12],
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
