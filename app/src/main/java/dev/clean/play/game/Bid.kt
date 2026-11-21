package dev.clean.play.game

import kotlin.random.Random

/**
 * Bid (F2): a sealed-bid card game in the style of the traditional "Game of Pure Strategy".
 * - Everyone holds cards 1 to 13. A prize deck of 13 cards (1 to 13) is shuffled, and one
 *   prize is turned up each round.
 * - Everyone secretly picks one card from their hand to bid (changeable until all are in).
 * - When all bids are in, every bid is shown. The highest bid nobody else matched wins the
 *   prize (plus anything carried over). No unmatched bid: the prize carries over to the next.
 * - Used cards are gone. After 13 rounds the highest score wins; ties are shared. A prize
 *   still carried over at the end is lost.
 *
 * Moves: "B:7" bid the 7 (may change until everyone has bid); "N" ready for the next round
 * once the bids are shown.
 *
 * Played in the browser only, the host too (no app screen).
 */
object BidGame : GameType {
    override val id = "bid"
    override val title = "Bid"
    override val players = 2..10
    override val blurb = "Secret card bids for the prize on the table. Highest bid nobody matched wins it."
    override val webOnly = true

    const val CARDS = 13

    override fun start(playerIds: List<String>, random: Random): GameState = BidState(playerIds, random)
}

enum class BidPhase(val code: Char) { BID('B'), REVEAL('R'), DONE('D') }

class BidState(playerIds: List<String>, random: Random) : GameState {
    private val order = playerIds.toMutableList()
    private val prizes: List<Int> = (1..BidGame.CARDS).shuffled(random)
    private val hands = playerIds.associateWith { (1..BidGame.CARDS).toMutableSet() }.toMutableMap()
    private val scores = playerIds.associateWith { 0 }.toMutableMap()

    private var round = 0
    private var phase = BidPhase.BID

    /** Prize value carried into this round from rounds nobody won. */
    private var carry = 0
    private val bids = mutableMapOf<String, Int>()
    private val next = mutableSetOf<String>()

    // The round just revealed.
    private var shown: List<Pair<String, Int>> = emptyList()
    private var winner: String? = null
    private var pot = 0

    init {
        require(playerIds.size in BidGame.players && playerIds.distinct().size == playerIds.size)
    }

    override val over: Boolean get() = phase == BidPhase.DONE

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in order) return false
        return when {
            move.startsWith("B:") -> {
                val card = move.removePrefix("B:").toIntOrNull() ?: return false
                if (phase != BidPhase.BID || card !in hands.getValue(playerId)) return false
                bids[playerId] = card
                if (bids.keys.containsAll(order)) reveal()
                true
            }
            move == "N" -> {
                if (phase != BidPhase.REVEAL) return false
                next += playerId
                if (next.containsAll(order)) advance()
                true
            }
            else -> false
        }
    }

    private fun reveal() {
        shown = order.map { it to bids.getValue(it) }
        val counts = shown.groupingBy { it.second }.eachCount()
        val best = shown.filter { counts.getValue(it.second) == 1 }.maxByOrNull { it.second }
        pot = prizes[round] + carry
        winner = best?.first
        if (best != null) {
            scores[best.first] = scores.getValue(best.first) + pot
            carry = 0
        } else {
            carry = pot
        }
        shown.forEach { (id, card) -> hands.getValue(id).remove(card) }
        bids.clear()
        phase = BidPhase.REVEAL
    }

    private fun advance() {
        next.clear()
        if (round + 1 >= prizes.size) {
            // Whatever is still carried over is lost.
            phase = BidPhase.DONE
        } else {
            round++
            phase = BidPhase.BID
        }
    }

    override fun remove(playerId: String): Boolean {
        if (playerId !in order || over) return true
        if (order.size - 1 < BidGame.players.first) return false
        // Their cards simply leave the game with them.
        order -= playerId
        hands.remove(playerId)
        scores.remove(playerId)
        bids.remove(playerId)
        next -= playerId
        when (phase) {
            BidPhase.BID -> if (bids.keys.containsAll(order)) reveal()
            BidPhase.REVEAL -> if (next.containsAll(order)) advance()
            BidPhase.DONE -> Unit
        }
        return true
    }

    override fun view(playerId: String): String {
        val bidding = phase == BidPhase.BID
        return BidView(
            phase = phase,
            round = round,
            rounds = prizes.size,
            prize = if (phase == BidPhase.DONE) 0 else prizes[round],
            carry = if (phase == BidPhase.REVEAL) pot - prizes[round] else carry,
            order = order.toList(),
            bidders = if (bidding) order.filter { it in bids } else emptyList(),
            myBid = if (bidding) bids[playerId] ?: 0 else 0,
            hand = hands[playerId].orEmpty().sorted(),
            scores = order.map { it to scores.getValue(it) },
            left = order.map { it to hands.getValue(it).size },
            bids = if (phase == BidPhase.REVEAL) shown else emptyList(),
            winner = if (phase == BidPhase.REVEAL) winner.orEmpty() else "",
            next = order.filter { it in next },
        ).encode()
    }

    // For tests only.
    internal val currentRound: Int get() = round
    internal val currentPrize: Int get() = prizes[round]
    internal val carried: Int get() = carry
    internal fun scoreOf(id: String): Int = scores.getValue(id)
    internal fun handOf(id: String): Set<Int> = hands.getValue(id).toSet()
}

/** What one phone is told. */
data class BidView(
    val phase: BidPhase,
    /** 0-based; during the reveal, the round just revealed. */
    val round: Int,
    val rounds: Int,
    /** The prize card turned up this round (0 when the game is over). */
    val prize: Int,
    /**
     * Value carried over from earlier rounds and added to this prize. During the reveal, what
     * was in the pot with it; once the game is over, what was left unwon and lost.
     */
    val carry: Int,
    val order: List<String>,
    /** Who has bid (not what) while bids are still coming in. */
    val bidders: List<String>,
    /** This player's own bid this round; 0 if none. */
    val myBid: Int,
    /** This player's cards still in hand. */
    val hand: List<Int>,
    val scores: List<Pair<String, Int>>,
    /** Cards left in each player's hand. */
    val left: List<Pair<String, Int>>,
    /** Everyone's bid, once all are in. */
    val bids: List<Pair<String, Int>>,
    /** Who won the prize just revealed; empty if it carried over. */
    val winner: String,
    val next: List<String>,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        round.toString(),
        rounds.toString(),
        prize.toString(),
        carry.toString(),
        order.joinToString(","),
        bidders.joinToString(","),
        myBid.toString(),
        hand.joinToString(","),
        scores.joinToString(",") { "${it.first}=${it.second}" },
        left.joinToString(",") { "${it.first}=${it.second}" },
        bids.joinToString(",") { "${it.first}=${it.second}" },
        winner,
        next.joinToString(","),
    ).joinToString(";")

    companion object {
        fun decode(text: String): BidView? = try {
            val f = text.split(';')
            require(f.size == 14)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            fun pairs(s: String) = list(s).map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1].toInt() } }
            BidView(
                phase = BidPhase.entries.first { it.code == f[0].single() },
                round = f[1].toInt(),
                rounds = f[2].toInt(),
                prize = f[3].toInt(),
                carry = f[4].toInt(),
                order = list(f[5]),
                bidders = list(f[6]),
                myBid = f[7].toInt(),
                hand = list(f[8]).map { it.toInt() },
                scores = pairs(f[9]),
                left = pairs(f[10]),
                bids = pairs(f[11]),
                winner = f[12],
                next = list(f[13]),
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
