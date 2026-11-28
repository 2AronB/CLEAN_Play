package dev.clean.play.game

import kotlin.random.Random

/**
 * Hearts for 3–8 players (C1, D-050). Lowest score wins.
 * - Seats first: everyone names who sits on their left, so passing and turns follow the real
 *   table. The circle is remembered on the host for the next game with the same players.
 * - One deck with just enough low cards taken out to deal evenly (never hearts, the Q♠ or
 *   the 2♣). Before each round everyone passes 3 cards (2 at 7–8 players); the direction
 *   cycles left, right, across, hold (no across with an odd number of players).
 * - The 2♣ leads the first trick. Follow suit if you can. No hearts or Q♠ on the first trick
 *   unless you hold nothing else. Hearts are not led until one has been played, unless you
 *   hold only hearts. Highest card of the led suit takes the trick and leads next.
 * - Each heart 1 point, the Q♠ 13. Take all 26 ("shoot the moon") and everyone else gets 26.
 * - The game ends after the round in which someone reaches the target (the lobby setting).
 *   Lowest total wins; ties share.
 *
 * Moves: "L:p2" (p2 sits on my left; may change until the circle is agreed), "P:2C.QS.AH"
 * (the cards I pass; may change until everyone has passed), "C:QS" (play a card), "N" (ready
 * for the next round), "S" (after the game: ask for seats again next time).
 */
object Hearts : GameType {
    override val id = "hearts"
    override val title = "Hearts"
    override val players = 3..8
    override val blurb = "Pass three, follow suit, dodge the hearts and the queen of spades. Lowest score wins."
    override val options = listOf("25", "50", "75", "100")
    override val defaultOption = 3
    override val optionLabel = "Play to"

    const val QUEEN_OF_SPADES = "QS"
    const val TWO_OF_CLUBS = "2C"
    const val ROUND_POINTS = 26

    fun target(option: Int): Int = options.getOrNull(option)?.toInt() ?: 100

    /** Cards taken out so the deck deals evenly. */
    fun removed(players: Int): List<Card> = when (players) {
        3 -> listOf("2D")
        5 -> listOf("2D", "2S")
        6, 8 -> listOf("2D", "2S", "3D", "3S")
        7 -> listOf("2D", "2S", "3D")
        else -> emptyList()
    }.map(Card::of)

    fun deck(players: Int): List<Card> = Card.deck() - removed(players).toSet()
    fun passCount(players: Int): Int = if (players >= 7) 2 else 3
    fun passCycle(players: Int): List<Pass> =
        if (players % 2 == 0) listOf(Pass.LEFT, Pass.RIGHT, Pass.ACROSS, Pass.HOLD) else listOf(Pass.LEFT, Pass.RIGHT, Pass.HOLD)

    fun points(card: Card): Int = when {
        card.suit == Suit.HEARTS -> 1
        card.code == QUEEN_OF_SPADES -> 13
        else -> 0
    }

    /** Ace high. */
    fun strength(card: Card): Int = if (card.rank == 1) 14 else card.rank

    // The last circle agreed, so Play again with the same players skips the seat question.
    // Session-only: it lives as long as this lobby (a new lobby gives seat ids to new people).
    private var remembered: List<String>? = null

    override fun newTable() = forgetSeats()
    internal fun forgetSeats() { remembered = null }
    internal fun rememberSeats(circle: List<String>) { remembered = circle.toList() }
    internal fun seatsFor(playerIds: List<String>): List<String>? =
        remembered?.takeIf { it.size == playerIds.size && it.toSet() == playerIds.toSet() }

    override fun start(playerIds: List<String>, random: Random): GameState = start(playerIds, random, defaultOption)
    override fun start(playerIds: List<String>, random: Random, option: Int): GameState =
        HeartsState(playerIds, random, target(option), seatsFor(playerIds))
}

enum class Pass(val code: Char) { LEFT('L'), RIGHT('R'), ACROSS('A'), HOLD('H') }

enum class HeartsPhase(val code: Char) { SEATS('S'), PASS('P'), PLAY('T'), ROUND('R'), DONE('D') }

/** Why some cards are dimmed for the player whose turn it is. */
enum class HeartsHint(val code: Char) {
    NONE('-'), LEAD_TWO('2'), FOLLOW('F'), NOT_BROKEN('B'), FIRST_TRICK('1');

    companion object {
        fun of(code: Char) = entries.first { it.code == code }
    }
}

class HeartsState(
    playerIds: List<String>,
    private val random: Random,
    private val target: Int,
    seats: List<String>? = null,
) : GameState {
    private val lobby = playerIds.toList()

    /** Everyone in seat order: each player's left neighbour is the next one. */
    private var circle: List<String> = seats ?: lobby
    private val n = lobby.size
    private val passCount = Hearts.passCount(n)
    private val cycle = Hearts.passCycle(n)

    private var phase = HeartsPhase.SEATS
    private var round = 0

    // Seat question.
    private val picks = mutableMapOf<String, String>()
    private var seatNote = ""

    private val hands = mutableMapOf<String, MutableList<Card>>()
    private val passing = mutableMapOf<String, List<Card>>()
    private val received = mutableMapOf<String, Pair<String, List<Card>>>()
    private val trick = mutableListOf<Pair<String, Card>>()
    private var lastTrick: List<Pair<String, Card>> = emptyList()
    private var lastWinner = ""
    private var turn = ""
    private var broken = false
    private var tricksPlayed = 0
    private val taken = lobby.associateWith { 0 }.toMutableMap()
    private val totals = lobby.associateWith { 0 }.toMutableMap()
    private var moon = ""
    private val ready = mutableSetOf<String>()
    private var winners: List<String> = emptyList()
    private var stopped = false
    private var gone = ""
    /** Everyone the host removed, even after the game ended; they can no longer move. */
    private val removedIds = mutableSetOf<String>()
    private var askSeats = false

    init {
        require(n in Hearts.players && lobby.distinct().size == n && target > 0)
        require(seats == null || seats.toSet() == lobby.toSet())
        if (seats != null) deal()
    }

    override val over: Boolean get() = phase == HeartsPhase.DONE

    private val direction: Pass get() = cycle[round % cycle.size]

    private fun seatOf(id: String) = circle.indexOf(id)
    private fun leftOf(id: String) = circle[(seatOf(id) + 1) % n]

    /** Who [id] passes to this round. */
    private fun passTarget(id: String): String = when (direction) {
        Pass.LEFT -> circle[(seatOf(id) + 1) % n]
        Pass.RIGHT -> circle[(seatOf(id) + n - 1) % n]
        Pass.ACROSS -> circle[(seatOf(id) + n / 2) % n]
        Pass.HOLD -> id
    }

    private fun deal() {
        val deck = Hearts.deck(n).shuffled(random)
        val each = deck.size / n
        circle.forEachIndexed { i, id -> hands[id] = deck.subList(i * each, (i + 1) * each).toMutableList() }
        passing.clear()
        received.clear()
        trick.clear()
        lastTrick = emptyList()
        lastWinner = ""
        broken = false
        tricksPlayed = 0
        moon = ""
        lobby.forEach { taken[it] = 0 }
        if (direction == Pass.HOLD) startPlay() else phase = HeartsPhase.PASS
    }

    private fun startPlay() {
        phase = HeartsPhase.PLAY
        turn = circle.first { id -> hands.getValue(id).any { it.code == Hearts.TWO_OF_CLUBS } }
    }

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in lobby || playerId in removedIds) return false
        val arg = move.substringAfter(':', "")
        return when {
            move.startsWith("L:") -> pickLeft(playerId, arg)
            move.startsWith("P:") -> pass(playerId, arg)
            move.startsWith("C:") -> play(playerId, arg)
            move == "N" -> next(playerId)
            move == "S" -> {
                if (phase != HeartsPhase.DONE) return false
                askSeats = true
                Hearts.forgetSeats()
                true
            }
            else -> false
        }
    }

    private fun pickLeft(playerId: String, left: String): Boolean {
        if (phase != HeartsPhase.SEATS || left == playerId || left !in lobby) return false
        picks[playerId] = left
        seatNote = ""
        if (picks.size == n) settleSeats()
        return true
    }

    /** Everyone has answered: make the circle, or say what clashes and ask again. */
    private fun settleSeats() {
        val clashes = picks.entries.groupBy { it.value }.filterValues { it.size > 1 }
        if (clashes.isNotEmpty()) {
            // "D:<who was named>:<who named them>" for the first clash; those players answer again.
            val (named, by) = clashes.entries.first()
            seatNote = "D:$named:${by.joinToString(".") { it.key }}"
            clashes.values.flatten().forEach { picks.remove(it.key) }
            return
        }
        val order = generateSequence(lobby.first()) { picks.getValue(it) }.take(n).toList()
        if (order.distinct().size < n) {
            seatNote = "C"
            picks.clear()
            return
        }
        circle = order
        Hearts.rememberSeats(order)
        deal()
    }

    private fun pass(playerId: String, arg: String): Boolean {
        if (phase != HeartsPhase.PASS) return false
        val cards = runCatching { arg.split('.').map(Card::of) }.getOrNull() ?: return false
        val hand = hands.getValue(playerId)
        if (cards.size != passCount || cards.distinct().size != passCount || !hand.containsAll(cards)) return false
        passing[playerId] = cards
        if (passing.size == n) {
            lobby.forEach { hands.getValue(it).removeAll(passing.getValue(it)) }
            lobby.forEach { from ->
                val to = passTarget(from)
                hands.getValue(to).addAll(passing.getValue(from))
                received[to] = from to passing.getValue(from)
            }
            passing.clear()
            startPlay()
        }
        return true
    }

    /** The cards [playerId] may play now, and why the others are dimmed. */
    private fun legal(playerId: String): Pair<List<Card>, HeartsHint> {
        if (phase != HeartsPhase.PLAY || turn != playerId) return emptyList<Card>() to HeartsHint.NONE
        val hand = hands.getValue(playerId)
        val first = tricksPlayed == 0
        if (trick.isEmpty()) {
            if (first) return hand.filter { it.code == Hearts.TWO_OF_CLUBS } to HeartsHint.LEAD_TWO
            if (broken || hand.all { it.suit == Suit.HEARTS }) return hand.toList() to HeartsHint.NONE
            return hand.filter { it.suit != Suit.HEARTS } to HeartsHint.NOT_BROKEN
        }
        val led = trick.first().second.suit
        val follow = hand.filter { it.suit == led }
        if (follow.isNotEmpty()) return follow to HeartsHint.FOLLOW
        if (first) {
            val safe = hand.filter { Hearts.points(it) == 0 }
            if (safe.isNotEmpty()) return safe to HeartsHint.FIRST_TRICK
        }
        return hand.toList() to HeartsHint.NONE
    }

    private fun play(playerId: String, arg: String): Boolean {
        val card = runCatching { Card.of(arg) }.getOrNull() ?: return false
        if (card !in legal(playerId).first) return false
        hands.getValue(playerId).remove(card)
        trick += playerId to card
        if (card.suit == Suit.HEARTS) broken = true
        if (trick.size < n) {
            turn = leftOf(playerId)
            return true
        }
        val led = trick.first().second.suit
        val winner = trick.filter { it.second.suit == led }.maxBy { Hearts.strength(it.second) }.first
        taken[winner] = taken.getValue(winner) + trick.sumOf { Hearts.points(it.second) }
        lastTrick = trick.toList()
        lastWinner = winner
        trick.clear()
        tricksPlayed++
        turn = winner
        if (hands.getValue(winner).isEmpty()) endRound()
        return true
    }

    private fun endRound() {
        val shooter = lobby.firstOrNull { taken.getValue(it) == Hearts.ROUND_POINTS }
        if (shooter != null) {
            moon = shooter
            lobby.forEach { taken[it] = if (it == shooter) 0 else Hearts.ROUND_POINTS }
        }
        lobby.forEach { totals[it] = totals.getValue(it) + taken.getValue(it) }
        turn = ""
        ready.clear()
        if (totals.values.any { it >= target }) finish() else phase = HeartsPhase.ROUND
    }

    private fun finish() {
        val low = lobby.minOf { totals.getValue(it) }
        winners = circle.filter { totals.getValue(it) == low }
        phase = HeartsPhase.DONE
    }

    private fun next(playerId: String): Boolean {
        if (phase != HeartsPhase.ROUND) return false
        ready += playerId
        if (ready.size == n) {
            ready.clear()
            round++
            deal()
        }
        return true
    }

    /** Hearts cannot go on with a player gone mid-round: it stops and shows the totals so far. */
    override fun remove(playerId: String): Boolean {
        if (playerId !in lobby) return true
        removedIds += playerId
        if (over) return true
        stopped = true
        gone = playerId
        winners = emptyList()
        phase = HeartsPhase.DONE
        return true
    }

    override fun view(playerId: String): String {
        val (legal, hint) = legal(playerId)
        val seated = circle.filter { it != gone }
        return HeartsView(
            phase = phase,
            circle = seated,
            target = target,
            round = round,
            pass = direction,
            passCount = passCount,
            removed = Hearts.removed(n),
            hand = hands[playerId].orEmpty().sortedWith(HeartsView.ORDER),
            done = when (phase) {
                HeartsPhase.SEATS -> lobby.filter { it in picks }
                HeartsPhase.PASS -> lobby.filter { it in passing }
                HeartsPhase.ROUND -> lobby.filter { it in ready }
                else -> emptyList()
            },
            myPick = if (phase == HeartsPhase.SEATS) picks[playerId].orEmpty() else "",
            myPass = if (phase == HeartsPhase.PASS) passing[playerId].orEmpty() else emptyList(),
            received = if (phase == HeartsPhase.PLAY) received[playerId] else null,
            trick = trick.toList(),
            lastTrick = lastTrick,
            lastWinner = lastWinner,
            turn = turn,
            broken = broken,
            counts = seated.map { it to hands[it].orEmpty().size },
            taken = seated.map { it to taken.getValue(it) },
            totals = seated.map { it to totals.getValue(it) },
            moon = moon,
            winners = winners,
            seatNote = seatNote,
            stopped = stopped,
            askSeats = askSeats,
            legal = legal,
            hint = hint,
        ).encode()
    }

    // For tests only.
    internal val currentPhase: HeartsPhase get() = phase
    internal val seatOrder: List<String> get() = circle
    internal val currentTurn: String get() = turn
    internal val passDirection: Pass get() = direction
    internal fun handOf(id: String): List<Card> = hands[id].orEmpty().toList()
    internal fun totalOf(id: String): Int = totals.getValue(id)
    internal fun takenOf(id: String): Int = taken.getValue(id)
    internal fun legalFor(id: String): List<Card> = legal(id).first
    internal fun setTotals(values: Map<String, Int>) = totals.putAll(values)
    internal fun setHands(cards: Map<String, List<Card>>) {
        cards.forEach { (id, h) -> hands[id] = h.toMutableList() }
        if (phase == HeartsPhase.PLAY) startPlay()
    }
}

/** What one phone is told about a Hearts game: its own hand and passed cards, and public facts. */
data class HeartsView(
    val phase: HeartsPhase,
    /** Seat order (lobby order until seats are agreed); each player's left neighbour is next. */
    val circle: List<String>,
    val target: Int,
    /** 0-based. */
    val round: Int,
    val pass: Pass,
    val passCount: Int,
    val removed: List<Card>,
    val hand: List<Card>,
    /** Who has answered the seat question / passed / is ready for the next round. */
    val done: List<String>,
    /** Who this player named as their left neighbour (seat question only). */
    val myPick: String,
    /** The cards this player has picked to pass (pass phase only). */
    val myPass: List<Card>,
    /** Who passed this player which cards, during play. */
    val received: Pair<String, List<Card>>?,
    val trick: List<Pair<String, Card>>,
    val lastTrick: List<Pair<String, Card>>,
    val lastWinner: String,
    val turn: String,
    val broken: Boolean,
    val counts: List<Pair<String, Int>>,
    /** Points taken this round (after the moon, once the round is over). */
    val taken: List<Pair<String, Int>>,
    val totals: List<Pair<String, Int>>,
    /** Who shot the moon in the round just played. */
    val moon: String,
    val winners: List<String>,
    /** "" or "D:<named>:<a.b>" (two named the same player) or "C" (answers made two circles). */
    val seatNote: String,
    /** A player was removed and the game stopped. */
    val stopped: Boolean,
    /** Someone asked for the seat question again next game. */
    val askSeats: Boolean,
    /** Cards this player may play now (their turn only). */
    val legal: List<Card>,
    val hint: HeartsHint,
) {
    fun encode(): String {
        fun cards(c: List<Card>) = c.joinToString(".") { it.code }
        fun pairs(p: List<Pair<String, Int>>) = p.joinToString(",") { "${it.first}=${it.second}" }
        fun played(p: List<Pair<String, Card>>) = p.joinToString(",") { "${it.first}=${it.second.code}" }
        return listOf(
            phase.code.toString(), circle.joinToString(","), target.toString(), round.toString(), pass.code.toString(),
            passCount.toString(), cards(removed), cards(hand), done.joinToString(","), myPick, cards(myPass),
            received?.let { "${it.first}=${cards(it.second)}" }.orEmpty(), played(trick), played(lastTrick), lastWinner, turn,
            if (broken) "1" else "0", pairs(counts), pairs(taken), pairs(totals), moon, winners.joinToString(","), seatNote,
            if (stopped) "1" else "0", if (askSeats) "1" else "0", cards(legal), hint.code.toString(),
        ).joinToString(";")
    }

    companion object {
        /** Clubs, diamonds, spades, hearts; low to high (ace high). */
        val ORDER: Comparator<Card> = compareBy<Card>({ "CDSH".indexOf(it.suit.letter) }, { Hearts.strength(it) })
        const val FIELDS = 27

        fun decode(text: String): HeartsView? = try {
            val f = text.split(';')
            require(f.size == FIELDS)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            fun cards(s: String) = if (s.isEmpty()) emptyList() else s.split('.').map(Card::of)
            fun pairs(s: String) = list(s).map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1].toInt() } }
            fun played(s: String) = list(s).map { it.split('=').let { p -> require(p.size == 2); p[0] to Card.of(p[1]) } }
            HeartsView(
                phase = HeartsPhase.entries.first { it.code == f[0].single() },
                circle = list(f[1]),
                target = f[2].toInt(),
                round = f[3].toInt(),
                pass = Pass.entries.first { it.code == f[4].single() },
                passCount = f[5].toInt(),
                removed = cards(f[6]),
                hand = cards(f[7]),
                done = list(f[8]),
                myPick = f[9],
                myPass = cards(f[10]),
                received = if (f[11].isEmpty()) null else f[11].split('=').let { require(it.size == 2); it[0] to cards(it[1]) },
                trick = played(f[12]),
                lastTrick = played(f[13]),
                lastWinner = f[14],
                turn = f[15],
                broken = f[16] == "1",
                counts = pairs(f[17]),
                taken = pairs(f[18]),
                totals = pairs(f[19]),
                moon = f[20],
                winners = list(f[21]),
                seatNote = f[22],
                stopped = f[23] == "1",
                askSeats = f[24] == "1",
                legal = cards(f[25]),
                hint = HeartsHint.of(f[26].single()),
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
