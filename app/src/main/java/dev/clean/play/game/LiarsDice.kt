package dev.clean.play.game

import kotlin.random.Random

/**
 * Liar's Dice, the plain version (D-033). Everyone rolls in secret. Players take turns
 * bidding how many dice of one face there are on the whole table ("four 3s"); each bid
 * must be higher than the last. Instead of bidding you may call "Liar": all dice are
 * shown, and whoever was wrong loses a die. Last player with dice wins. No wild ones.
 * Dice each is the lobby setting (D-048): Auto gives bigger tables fewer dice, so a game
 * stays short and whoever is out first does not wait long.
 *
 * Moves: "B:4:3" (bid four 3s), "L" (call liar).
 */
object LiarsDice : GameType {
    override val id = "dice"
    override val title = "Liar's Dice"
    override val players = 2..8
    override val blurb = "Roll in secret, bid on everyone's dice, and call the bluff."
    override val options = listOf("Auto", "3", "4", "5")
    override val optionLabel = "Dice each"

    /** Auto: 5 dice each for 2–3 players, 4 for 4–5, 3 for 6–8. */
    fun startDice(players: Int, option: Int): Int = when (option) {
        1 -> 3
        2 -> 4
        3 -> 5
        else -> if (players <= 3) 5 else if (players <= 5) 4 else 3
    }

    override fun start(playerIds: List<String>, random: Random): GameState = start(playerIds, random, defaultOption)
    override fun start(playerIds: List<String>, random: Random, option: Int): GameState =
        DiceState(playerIds, random, startDice(playerIds.size, option))
}

data class Bid(val count: Int, val face: Int, val by: String) {
    fun beats(other: Bid?) = other == null || count > other.count || (count == other.count && face > other.face)
}

/** What happened when someone last called "Liar". Dice are public once revealed. */
data class Reveal(val bid: Bid, val caller: String, val loser: String, val actual: Int, val dice: List<Pair<String, List<Int>>>)

class DiceState(playerIds: List<String>, private val random: Random, startDice: Int = 5) : GameState {
    private val order = playerIds.toMutableList()
    private val counts = playerIds.associateWith { startDice }.toMutableMap()
    private var dice = mapOf<String, List<Int>>()
    private var turn = order[0]
    private var bid: Bid? = null
    private var reveal: Reveal? = null
    private var winner: String? = null

    init {
        require(playerIds.size in LiarsDice.players && playerIds.distinct().size == playerIds.size && startDice in 1..5)
        roll()
    }

    override val over: Boolean get() = winner != null

    private fun active() = order.filter { counts.getValue(it) > 0 }
    private fun total() = counts.values.sum()

    private fun roll() {
        bid = null
        dice = order.associateWith { id -> List(counts.getValue(id)) { random.nextInt(1, 7) }.sorted() }
    }

    private fun after(playerId: String): String {
        val start = order.indexOf(playerId)
        return (1..order.size).map { order[(start + it) % order.size] }.first { counts.getValue(it) > 0 }
    }

    override fun move(playerId: String, move: String): Boolean {
        if (over || turn != playerId) return false
        val parts = move.split(':')
        return when (parts[0]) {
            "B" -> {
                if (parts.size != 3) return false
                val count = parts[1].toIntOrNull() ?: return false
                val face = parts[2].toIntOrNull() ?: return false
                val next = Bid(count, face, playerId)
                if (count !in 1..total() || face !in 1..6 || !next.beats(bid)) return false
                bid = next
                turn = after(playerId)
                true
            }
            "L" -> {
                val called = bid ?: return false
                if (parts.size != 1) return false
                val actual = dice.values.sumOf { hand -> hand.count { it == called.face } }
                val loser = if (actual >= called.count) playerId else called.by
                reveal = Reveal(called, playerId, loser, actual, order.filter { dice.getValue(it).isNotEmpty() }.map { it to dice.getValue(it) })
                counts[loser] = counts.getValue(loser) - 1
                if (active().size == 1) {
                    winner = active().single()
                    bid = null
                } else {
                    // The loser starts the next round; if they are out, the next player does.
                    turn = if (counts.getValue(loser) > 0) loser else after(loser)
                    roll()
                }
                true
            }
            else -> false
        }
    }

    override fun remove(playerId: String): Boolean {
        if (playerId !in order || over) return true
        val wasActive = counts.getValue(playerId) > 0
        val next = if (turn == playerId && active().size > 1) after(playerId) else turn
        order -= playerId
        counts -= playerId
        if (active().size < 2) return false
        turn = next
        // Their dice were part of the round, so the round starts again with a fresh roll.
        if (wasActive) roll()
        return true
    }

    override fun view(playerId: String): String = DiceView(
        players = order.map { it to counts.getValue(it) },
        turn = turn,
        bid = bid,
        mine = dice[playerId].orEmpty(),
        reveal = reveal,
        winner = winner,
    ).encode()

    // For tests only.
    internal fun diceOf(playerId: String): List<Int> = dice[playerId].orEmpty()
    internal val currentPlayer: String get() = turn
    internal fun countOf(playerId: String): Int = counts[playerId] ?: 0
}

/** What one phone is told: its own dice, everyone's dice counts, the bid, and the last reveal. */
data class DiceView(
    /** Seat id and dice left, in turn order. Zero means out of the game. */
    val players: List<Pair<String, Int>>,
    val turn: String,
    val bid: Bid?,
    val mine: List<Int>,
    val reveal: Reveal?,
    val winner: String?,
) {
    val total: Int get() = players.sumOf { it.second }

    fun encode(): String = listOf(
        players.joinToString(",") { "${it.first}=${it.second}" },
        turn,
        bid?.let { "${it.count},${it.face},${it.by}" }.orEmpty(),
        mine.joinToString("."),
        reveal?.let { r ->
            (listOf("${r.bid.count},${r.bid.face},${r.bid.by},${r.caller},${r.loser},${r.actual}") +
                r.dice.map { "${it.first}=${it.second.joinToString(".")}" }).joinToString("/")
        }.orEmpty(),
        winner.orEmpty(),
    ).joinToString(";")

    companion object {
        private fun faces(text: String) = if (text.isEmpty()) emptyList() else text.split('.').map { it.toInt().also { n -> require(n in 1..6) } }

        fun decode(text: String): DiceView? = try {
            val f = text.split(';')
            require(f.size == 6)
            DiceView(
                players = f[0].split(',').map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1].toInt() } },
                turn = f[1],
                bid = if (f[2].isEmpty()) null else f[2].split(',').let { require(it.size == 3); Bid(it[0].toInt(), it[1].toInt(), it[2]) },
                mine = faces(f[3]),
                reveal = if (f[4].isEmpty()) null else f[4].split('/').let { parts ->
                    val h = parts[0].split(',')
                    require(h.size == 6)
                    Reveal(
                        Bid(h[0].toInt(), h[1].toInt(), h[2]), h[3], h[4], h[5].toInt(),
                        parts.drop(1).map { it.split('=').let { p -> require(p.size == 2); p[0] to faces(p[1]) } },
                    )
                },
                winner = f[5].ifEmpty { null },
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
