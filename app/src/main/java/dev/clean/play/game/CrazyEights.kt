package dev.clean.play.game

import kotlin.random.Random

enum class Suit(val letter: Char, val symbol: String, val label: String) {
    CLUBS('C', "♣", "Clubs"), DIAMONDS('D', "♦", "Diamonds"), HEARTS('H', "♥", "Hearts"), SPADES('S', "♠", "Spades");

    companion object {
        fun of(letter: Char): Suit = entries.first { it.letter == letter }
    }
}

/** [rank] is 1 (ace) to 13 (king). */
data class Card(val rank: Int, val suit: Suit) {
    val rankLabel: String get() = RANKS[rank - 1].let { if (it == 'T') "10" else it.toString() }
    val code: String get() = "${RANKS[rank - 1]}${suit.letter}"

    companion object {
        private const val RANKS = "A23456789TJQK"

        fun of(code: String): Card {
            require(code.length == 2)
            val rank = RANKS.indexOf(code[0])
            require(rank >= 0)
            return Card(rank + 1, Suit.of(code[1]))
        }

        fun deck(): List<Card> = Suit.entries.flatMap { suit -> (1..13).map { Card(it, suit) } }
    }
}

/**
 * Crazy Eights, the plain version (D-031):
 * match the top card's suit or rank; eights go on anything and name a suit; if you
 * cannot play, draw one card and play it if it fits, otherwise your turn ends.
 *
 * Moves: "P:8H:S" (play a card; the last part names the suit and is needed for eights
 * only), "D" (draw), "X" (keep the drawn card and end the turn).
 */
object CrazyEights : GameType {
    override val id = "eights"
    override val title = "Crazy Eights"
    override val players = 2..8
    override val blurb = "Match the suit or number. Eights are wild. First to play every card wins."

    override fun start(playerIds: List<String>, random: Random): GameState = EightsState(playerIds, random)

    fun handSize(playerCount: Int) = if (playerCount == 2) 7 else 5
}

class EightsState(playerIds: List<String>, private val random: Random) : GameState {
    private val order = playerIds.toMutableList()
    private val hands = mutableMapOf<String, MutableList<Card>>()

    /** Draw pile; the next card to draw is the last one. */
    private val stock = Card.deck().shuffled(random).toMutableList()

    /** Played cards; the top card is the last one. */
    private val pile = mutableListOf<Card>()
    private var suit: Suit
    private var turn = 0

    /** The card the current player just drew and may still play. */
    private var drawn: Card? = null
    private var winners: List<String> = emptyList()
    private var last = ""
    private var passesInARow = 0

    init {
        require(playerIds.size in CrazyEights.players && playerIds.distinct().size == playerIds.size)
        val size = CrazyEights.handSize(order.size)
        order.forEach { id -> hands[id] = MutableList(size) { stock.removeAt(stock.lastIndex) } }
        // The starter may not be an eight: put eights back at the bottom and turn another.
        while (stock.last().rank == 8) stock.add(0, stock.removeAt(stock.lastIndex))
        pile += stock.removeAt(stock.lastIndex)
        suit = pile.last().suit
    }

    override val over: Boolean get() = winners.isNotEmpty()

    private fun fits(card: Card) = card.rank == 8 || card.suit == suit || card.rank == pile.last().rank

    override fun move(playerId: String, move: String): Boolean {
        if (over || order.getOrNull(turn) != playerId) return false
        val hand = hands.getValue(playerId)
        val parts = move.split(':')
        return when (parts[0]) {
            "P" -> {
                val card = runCatching { Card.of(parts[1]) }.getOrNull() ?: return false
                if (parts.size !in 2..3 || card !in hand || !fits(card)) return false
                if (drawn != null && card != drawn) return false
                val named = if (card.rank == 8) {
                    Suit.entries.firstOrNull { parts.getOrNull(2) == it.letter.toString() } ?: return false
                } else {
                    if (parts.size != 2) return false
                    card.suit
                }
                hand -= card
                pile += card
                suit = named
                passesInARow = 0
                last = "$playerId:P:${card.code}:${named.letter}"
                if (hand.isEmpty()) winners = listOf(playerId) else nextTurn()
                true
            }
            "D" -> {
                if (parts.size != 1 || drawn != null || hand.any(::fits)) return false
                if (stock.isEmpty()) refillStock()
                if (stock.isEmpty()) {
                    // Every card is in someone's hand: nothing to draw, so the turn just ends.
                    last = "$playerId:N"
                    if (++passesInARow >= order.size) finishBlocked() else nextTurn()
                    return true
                }
                val card = stock.removeAt(stock.lastIndex)
                hand += card
                passesInARow = 0
                last = "$playerId:D"
                if (fits(card)) drawn = card else nextTurn()
                true
            }
            "X" -> {
                if (parts.size != 1 || drawn == null) return false
                nextTurn()
                true
            }
            else -> false
        }
    }

    private fun nextTurn() {
        drawn = null
        turn = (turn + 1) % order.size
    }

    /** The pile under the top card is shuffled to make a new draw pile. */
    private fun refillStock() {
        if (pile.size < 2) return
        val top = pile.removeAt(pile.lastIndex)
        stock += pile.shuffled(random)
        pile.clear()
        pile += top
    }

    /** Nobody can play and nothing can be drawn: fewest cards wins (a tie is shared). */
    private fun finishBlocked() {
        val fewest = order.minOf { hands.getValue(it).size }
        winners = order.filter { hands.getValue(it).size == fewest }
    }

    override fun remove(playerId: String): Boolean {
        val index = order.indexOf(playerId)
        if (index < 0) return true
        if (over) return true
        // Their cards go to the bottom of the draw pile.
        stock.addAll(0, hands.remove(playerId).orEmpty())
        order.removeAt(index)
        if (order.size < 2) return false
        if (index < turn) turn--
        else if (index == turn) { drawn = null; turn %= order.size }
        passesInARow = 0
        return true
    }

    override fun view(playerId: String): String = EightsView(
        players = order.map { it to hands.getValue(it).size },
        turn = order[turn],
        top = pile.last(),
        suit = suit,
        stock = stock.size,
        hand = hands[playerId].orEmpty().toList(),
        drawn = drawn.takeIf { order[turn] == playerId },
        winners = winners,
        last = last,
    ).encode()

    // For tests only: the rules never expose these to a phone.
    internal fun handOf(playerId: String): List<Card> = hands[playerId].orEmpty().toList()
    internal val topCard: Card get() = pile.last()
    internal val currentSuit: Suit get() = suit
    internal val currentPlayer: String get() = order[turn]
    internal val stockSize: Int get() = stock.size
    internal val pileSize: Int get() = pile.size
}

/** What one phone is told about a Crazy Eights game: its own hand and public facts only. */
data class EightsView(
    /** Seat id and number of cards held, in turn order. */
    val players: List<Pair<String, Int>>,
    val turn: String,
    val top: Card,
    val suit: Suit,
    val stock: Int,
    val hand: List<Card>,
    /** Set only on the current player's phone, after they drew a card they may play. */
    val drawn: Card?,
    val winners: List<String>,
    /** Last thing that happened: "p1:P:8H:S" played, "p1:D" drew, "p1:N" could not draw. */
    val last: String,
) {
    val over: Boolean get() = winners.isNotEmpty()

    fun canPlay(card: Card): Boolean =
        if (drawn != null) card == drawn else card.rank == 8 || card.suit == suit || card.rank == top.rank

    fun encode(): String = listOf(
        players.joinToString(",") { "${it.first}=${it.second}" },
        turn,
        top.code,
        suit.letter.toString(),
        stock.toString(),
        hand.joinToString(",") { it.code },
        drawn?.code.orEmpty(),
        winners.joinToString(","),
        last,
    ).joinToString(";")

    companion object {
        fun decode(text: String): EightsView? = try {
            val f = text.split(';')
            require(f.size == 9)
            EightsView(
                players = f[0].split(',').map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1].toInt() } },
                turn = f[1],
                top = Card.of(f[2]),
                suit = Suit.of(f[3].single()),
                stock = f[4].toInt(),
                hand = if (f[5].isEmpty()) emptyList() else f[5].split(',').map(Card::of),
                drawn = if (f[6].isEmpty()) null else Card.of(f[6]),
                winners = if (f[7].isEmpty()) emptyList() else f[7].split(','),
                last = f[8],
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
