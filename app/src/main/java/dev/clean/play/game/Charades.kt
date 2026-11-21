package dev.clean.play.game

import kotlin.random.Random

/**
 * Charades (F2, D-043). Turns rotate through the players: 2 each for 3–5 players, 1 each
 * for 6 or more. On your turn your phone shows a word to act out, without talking, and a
 * 60-second clock starts. Everyone else guesses out loud.
 * - "Skip": next word, no points.
 * - "Got it": the clock stops while the actor picks who guessed it. The actor and that
 *   guesser score 1 each and the next word shows. ("Back" if Got it was a slip.)
 * When the clock runs out, the next actor taps "Start my turn". Most points wins.
 *
 * Other phones never receive the word being acted, only the words already guessed.
 *
 * Moves: "S" start my turn; "K" skip; "Y" got it; "G:p2" p2 guessed it; "B" back to acting.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Charades : GameType {
    override val id = "charades"
    override val title = "Charades"
    override val players = 3..12
    override val blurb = "Act out the word on your phone, no talking. Everyone else shouts guesses."
    override val webOnly = true

    const val TURN_MS = 60_000L

    /** Turns each player gets. */
    fun turnsEach(players: Int): Int = if (players <= 5) 2 else 1

    override fun start(playerIds: List<String>, random: Random): GameState = CharadesState(playerIds, random)
}

enum class CharadesPhase(val code: Char) {
    /** Waiting for the next actor to tap "Start my turn". */
    WAIT('W'),
    /** The clock is running. */
    ACT('A'),
    /** The actor tapped "Got it" and is picking who guessed it; the clock is stopped. */
    CHOOSE('C'),
    DONE('D'),
}

class CharadesState(playerIds: List<String>, private val random: Random) : GameState {
    /** Everyone still playing, in seat order. */
    private val players = playerIds.toMutableList()
    private val scores = playerIds.associateWith { 0 }.toMutableMap()

    /** Who acts next, turn by turn: one shuffled round, repeated. */
    private val queue: MutableList<String> = playerIds.shuffled(random).let { round ->
        MutableList(Charades.turnsEach(playerIds.size)) { round }.flatten().toMutableList()
    }
    private var turnsDone = 0

    private val deck = mutableListOf<Pair<String, String>>()
    private var card: Pair<String, String>? = null

    private var phase = CharadesPhase.WAIT
    private var actor = queue.first()
    private var leftMs = Charades.TURN_MS

    /** Words guessed this turn (or the last turn, while waiting), with who guessed each. */
    private val guessed = mutableListOf<Pair<String, String>>()
    private var lastActor = ""

    init {
        require(playerIds.size in Charades.players && playerIds.distinct().size == playerIds.size)
    }

    override val over: Boolean get() = phase == CharadesPhase.DONE

    private fun draw() {
        if (deck.isEmpty()) deck += CharadesWords.all.shuffled(random)
        card = deck.removeAt(deck.size - 1)
    }

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in players || playerId != actor) return false
        when {
            move == "S" && phase == CharadesPhase.WAIT -> {
                queue.removeAt(0)
                guessed.clear()
                lastActor = ""
                leftMs = Charades.TURN_MS
                phase = CharadesPhase.ACT
                draw()
            }
            move == "K" && phase == CharadesPhase.ACT -> draw()
            move == "Y" && phase == CharadesPhase.ACT -> phase = CharadesPhase.CHOOSE
            move == "B" && phase == CharadesPhase.CHOOSE -> phase = CharadesPhase.ACT
            move.startsWith("G:") && phase == CharadesPhase.CHOOSE -> {
                val guesser = move.removePrefix("G:")
                if (guesser == actor || guesser !in players) return false
                scores[actor] = scores.getValue(actor) + 1
                scores[guesser] = scores.getValue(guesser) + 1
                guessed += card!!.second to guesser
                phase = CharadesPhase.ACT
                draw()
            }
            else -> return false
        }
        return true
    }

    /** The turn is over (time ran out, or the actor left). */
    private fun endTurn() {
        turnsDone++
        card = null
        lastActor = actor
        if (queue.isEmpty()) {
            phase = CharadesPhase.DONE
            actor = ""
        } else {
            phase = CharadesPhase.WAIT
            actor = queue.first()
        }
    }

    override fun tick(ms: Long): Boolean {
        if (phase != CharadesPhase.ACT || ms <= 0) return false
        val before = seconds()
        leftMs -= ms
        if (leftMs <= 0) {
            leftMs = 0
            endTurn()
            return true
        }
        return seconds() != before
    }

    private fun seconds(): Int = ((leftMs + 999) / 1000).toInt()

    override fun remove(playerId: String): Boolean {
        if (playerId !in players || over) return true
        // Two people can still play: one acts, one guesses.
        if (players.size - 1 < 2) return false
        players -= playerId
        scores.remove(playerId)
        val wasActing = playerId == actor && phase != CharadesPhase.WAIT
        // While waiting, the leaver is still at the head of the queue: take them out too.
        queue.removeAll { it == playerId }
        guessed.removeAll { it.second == playerId }
        when {
            wasActing -> {
                guessed.clear()
                endTurn()
            }
            phase == CharadesPhase.WAIT && actor == playerId -> {
                lastActor = ""
                if (queue.isEmpty()) {
                    phase = CharadesPhase.DONE
                    actor = ""
                } else {
                    actor = queue.first()
                }
            }
        }
        if (lastActor == playerId) lastActor = ""
        return true
    }

    override fun view(playerId: String): String {
        val acting = playerId == actor && (phase == CharadesPhase.ACT || phase == CharadesPhase.CHOOSE)
        return CharadesView(
            phase = phase,
            turn = turnsDone + 1,
            turns = turnsDone + queue.size + if (phase == CharadesPhase.ACT || phase == CharadesPhase.CHOOSE) 1 else 0,
            actor = actor,
            seconds = seconds(),
            category = if (acting) card!!.first else "",
            word = if (acting) card!!.second else "",
            guessed = guessed.toList(),
            lastActor = lastActor,
            scores = players.map { it to scores.getValue(it) },
        ).encode()
    }

    // For tests only.
    internal val currentActor: String get() = actor
    internal val currentWord: String? get() = card?.second
    internal fun scoreOf(id: String): Int = scores.getValue(id)
}

/** What one phone is told. Words and categories are plain ASCII without ";", "," or "=". */
data class CharadesView(
    val phase: CharadesPhase,
    /** 1-based number of the turn being played or about to start. */
    val turn: Int,
    val turns: Int,
    /** Who is acting, or who acts next while waiting; empty when the game is over. */
    val actor: String,
    val seconds: Int,
    /** The actor's phone only, while acting. */
    val category: String,
    /** The actor's phone only, while acting. */
    val word: String,
    /** Words guessed this turn (or the last one, while waiting) and who guessed each. */
    val guessed: List<Pair<String, String>>,
    /** Whose turn [guessed] belongs to while waiting; empty otherwise. */
    val lastActor: String,
    val scores: List<Pair<String, Int>>,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        turn.toString(),
        turns.toString(),
        actor,
        seconds.toString(),
        category,
        word,
        guessed.joinToString(",") { "${it.first}=${it.second}" },
        lastActor,
        scores.joinToString(",") { "${it.first}=${it.second}" },
    ).joinToString(";")

    companion object {
        fun decode(text: String): CharadesView? = try {
            val f = text.split(';')
            require(f.size == 10)
            fun pairs(s: String) = if (s.isEmpty()) emptyList() else s.split(',').map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1] } }
            CharadesView(
                phase = CharadesPhase.entries.first { it.code == f[0].single() },
                turn = f[1].toInt(),
                turns = f[2].toInt(),
                actor = f[3],
                seconds = f[4].toInt(),
                category = f[5],
                word = f[6],
                guessed = pairs(f[7]),
                lastActor = f[8],
                scores = pairs(f[9]).map { it.first to it.second.toInt() },
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
