package dev.clean.play.game

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HeartsTest {
    private fun ids(n: Int) = (0 until n).map { "p$it" }
    private fun cards(vararg codes: String) = codes.map(Card::of)
    private fun view(state: GameState, id: String) = HeartsView.decode(state.view(id))!!

    @Before
    fun clean() = Hearts.forgetSeats()

    /** Everyone names their left neighbour in [table] (a list in seat order). */
    private fun seat(state: GameState, table: List<String>) {
        table.forEachIndexed { i, id -> assertTrue(state.move(id, "L:${table[(i + 1) % table.size]}")) }
    }

    /** A bot for one phone: it only reads that phone's view. */
    private fun botMove(text: String, me: String, random: Random): String? {
        val v = HeartsView.decode(text) ?: error("unreadable view: $text")
        return when (v.phase) {
            HeartsPhase.SEATS -> null
            HeartsPhase.PASS -> if (me in v.done) null else "P:" + v.hand.shuffled(random).take(v.passCount).joinToString(".") { it.code }
            HeartsPhase.PLAY -> if (v.turn == me) "C:" + v.legal.random(random).code else null
            HeartsPhase.ROUND -> if (me in v.done) null else "N"
            HeartsPhase.DONE -> null
        }
    }

    /** Plays until the game is over or [stopAt] says stop; returns rounds played and cards played. */
    private fun play(state: GameState, players: List<String>, random: Random, stopAt: (GameState) -> Boolean = { it.over }): Pair<Int, Int> {
        var cardsPlayed = 0
        var rounds = 0
        repeat(100_000) {
            if (stopAt(state)) return rounds to cardsPlayed
            val moved = players.firstNotNullOfOrNull { id -> botMove(state.view(id), id, random)?.let { id to it } } ?: error("stuck: ${state.view(players[0])}")
            assertTrue("refused ${moved.second} from ${moved.first}", state.move(moved.first, moved.second))
            if (moved.second.startsWith("C:")) cardsPlayed++
            if (moved.second == "N" && view(state, players[0]).let { it.phase != HeartsPhase.ROUND }) rounds++
        }
        error("game did not end")
    }

    @Test
    fun registered() {
        assertTrue(Hearts in Games.all)
        assertEquals(3..8, Hearts.players)
        assertEquals(listOf("25", "50", "75", "100"), Hearts.options)
        assertEquals(100, Hearts.target(Hearts.defaultOption))
        assertEquals(25, Hearts.target(0))
    }

    @Test
    fun deckDealsEvenlyAndKeepsAllPoints() {
        val expected = mapOf(3 to 17, 4 to 13, 5 to 10, 6 to 8, 7 to 7, 8 to 6)
        for (n in 3..8) {
            val deck = Hearts.deck(n)
            assertEquals(0, deck.size % n)
            assertEquals(expected.getValue(n), deck.size / n)
            assertEquals(26, deck.sumOf(Hearts::points))
            assertTrue(Card.of("2C") in deck && Card.of("QS") in deck)
            assertTrue(Hearts.removed(n).none { it.suit == Suit.HEARTS || it.suit == Suit.CLUBS })
        }
        assertEquals(listOf(3, 3, 3, 3, 2, 2), (3..8).map(Hearts::passCount))
        assertEquals(listOf(Pass.LEFT, Pass.RIGHT, Pass.HOLD), Hearts.passCycle(5))
        assertEquals(listOf(Pass.LEFT, Pass.RIGHT, Pass.ACROSS, Pass.HOLD), Hearts.passCycle(6))
    }

    @Test
    fun seatsMakeTheCircleAndDealEveryoneTheSame() {
        val players = ids(5)
        val state = Hearts.start(players, Random(1), 3) as HeartsState
        assertEquals(HeartsPhase.SEATS, state.currentPhase)
        assertTrue(view(state, "p0").hand.isEmpty())
        val table = listOf("p0", "p3", "p1", "p4", "p2")
        assertFalse(state.move("p0", "L:p0"))
        seat(state, table)
        assertEquals(table, state.seatOrder)
        assertEquals(HeartsPhase.PASS, state.currentPhase)
        players.forEach { assertEquals(10, state.handOf(it).size) }
        assertEquals(cards("2D", "2S"), view(state, "p0").removed)
    }

    @Test
    fun twoPeopleNamingTheSamePlayerAnswerAgain() {
        val state = Hearts.start(ids(4), Random(1), 3) as HeartsState
        state.move("p0", "L:p1")
        state.move("p1", "L:p2")
        state.move("p2", "L:p1")
        state.move("p3", "L:p0")
        val v = view(state, "p3")
        assertEquals(HeartsPhase.SEATS, v.phase)
        assertEquals("D:p1:p0.p2", v.seatNote)
        assertEquals(listOf("p1", "p3"), v.done) // only the two who clashed answer again
        assertEquals("p2", view(state, "p1").myPick)
        assertEquals("", view(state, "p0").myPick)
        state.move("p0", "L:p1")
        state.move("p2", "L:p3")
        assertEquals(listOf("p0", "p1", "p2", "p3"), state.seatOrder)
        assertEquals(HeartsPhase.PASS, state.currentPhase)
    }

    @Test
    fun twoSmallCirclesMeanEveryoneAnswersAgain() {
        val state = Hearts.start(ids(4), Random(1), 3) as HeartsState
        state.move("p0", "L:p1"); state.move("p1", "L:p0"); state.move("p2", "L:p3"); state.move("p3", "L:p2")
        val v = view(state, "p0")
        assertEquals("C", v.seatNote)
        assertTrue(v.done.isEmpty())
    }

    @Test
    fun playAgainKeepsSeatsUntilSomeoneAsks() {
        val players = ids(4)
        val table = listOf("p2", "p0", "p3", "p1")
        val first = Hearts.start(players, Random(2), 0) as HeartsState
        seat(first, table)
        play(first, players, Random(3))
        val again = Hearts.start(players, Random(4), 0) as HeartsState
        assertEquals(HeartsPhase.PASS, again.currentPhase)
        assertEquals(first.seatOrder, again.seatOrder)
        assertEquals(listOf("p0", "p3", "p1", "p2"), first.seatOrder) // the same circle, starting from the first player
        // Different players: ask again.
        assertEquals(HeartsPhase.SEATS, (Hearts.start(ids(5), Random(4), 0) as HeartsState).currentPhase)
        play(again, players, Random(5))
        assertTrue(again.move("p1", "S"))
        assertTrue(view(again, "p0").askSeats)
        assertEquals(HeartsPhase.SEATS, (Hearts.start(players, Random(6), 0) as HeartsState).currentPhase)
    }

    @Test
    fun passGoesToTheRightNeighbourAndStaysSecret() {
        val players = ids(4)
        val state = Hearts.start(players, Random(7), 3) as HeartsState
        val table = listOf("p0", "p2", "p1", "p3") // p2 sits on p0's left
        seat(state, table)
        assertEquals(Pass.LEFT, state.passDirection)
        val give = state.handOf("p0").take(3)
        val code = give.joinToString(".") { it.code }
        assertFalse(state.move("p0", "P:" + give.take(2).joinToString(".") { it.code }))
        assertTrue(state.move("p0", "P:$code"))
        assertEquals(give, view(state, "p0").myPass)
        assertTrue(view(state, "p2").myPass.isEmpty())
        assertEquals(listOf("p0"), view(state, "p1").done)
        players.filter { it != "p0" }.forEach { assertTrue(state.move(it, "P:" + state.handOf(it).take(3).joinToString(".") { c -> c.code })) }
        assertEquals(HeartsPhase.PLAY, state.currentPhase)
        assertTrue(state.handOf("p2").containsAll(give))
        assertEquals("p0" to give, view(state, "p2").received)
        assertNull(view(state, "p1").received?.takeIf { it.first == "p0" })
        players.forEach { assertEquals(13, state.handOf(it).size) }
        assertTrue(state.handOf(state.currentTurn).contains(Card.of("2C")))
    }

    @Test
    fun noPhoneSeesAnotherHand() {
        val players = ids(6)
        val state = Hearts.start(players, Random(8), 3) as HeartsState
        seat(state, players)
        play(state, players, Random(9)) { (it as HeartsState).currentPhase == HeartsPhase.PLAY }
        players.forEach { me ->
            val v = view(state, me)
            assertEquals(state.handOf(me).sortedWith(HeartsView.ORDER), v.hand)
            val others = players.filter { it != me }.flatMap { state.handOf(it) }.map { it.code }.toSet()
            val tokens = state.view(me).split(';', '.', ',', '=').toSet()
            assertTrue("$me sees another hand", (others intersect tokens).isEmpty())
        }
    }

    /** Three players with hands set by the test, in play with p0 → p1 → p2 going left. */
    private fun table(p0: List<String>, p1: List<String>, p2: List<String>, target: Int = 0): HeartsState {
        val state = Hearts.start(ids(3), Random(1), target) as HeartsState
        seat(state, ids(3))
        // Round 1 passes left; pass anything, then replace the hands.
        ids(3).forEach { state.move(it, "P:" + state.handOf(it).take(3).joinToString(".") { c -> c.code }) }
        state.setHands(mapOf("p0" to cards(*p0.toTypedArray()), "p1" to cards(*p1.toTypedArray()), "p2" to cards(*p2.toTypedArray())))
        return state
    }

    @Test
    fun firstTrickRules() {
        val state = table(listOf("2C", "5H", "QS"), listOf("3C", "4D", "6H"), listOf("9H", "QH", "KS"))
        assertEquals("p0", state.currentTurn)
        assertEquals(cards("2C"), state.legalFor("p0"))
        assertFalse(state.move("p0", "C:5H"))
        assertTrue(state.move("p0", "C:2C"))
        assertEquals(cards("3C"), state.legalFor("p1")) // follow suit
        assertTrue(state.move("p1", "C:3C"))
        // p2 has no clubs: no points on the first trick while a safe card is held.
        assertEquals(cards("KS"), state.legalFor("p2"))
        assertEquals(HeartsHint.FIRST_TRICK, view(state, "p2").hint)
        assertTrue(state.move("p2", "C:KS"))
        assertEquals("p1", state.currentTurn) // 3♣ was the highest club
        assertEquals("p1", view(state, "p0").lastWinner)
    }

    @Test
    fun onlyPointCardsMayBePlayedOnTheFirstTrick() {
        val state = table(listOf("2C", "4D"), listOf("3C", "5D"), listOf("QS", "9H"))
        state.move("p0", "C:2C"); state.move("p1", "C:3C")
        assertEquals(cards("QS", "9H").toSet(), state.legalFor("p2").toSet())
    }

    @Test
    fun heartsAreNotLedUntilBroken() {
        val state = table(listOf("2C", "4H", "5D"), listOf("AC", "3H", "6D"), listOf("3D", "9H", "KD"))
        state.move("p0", "C:2C"); state.move("p1", "C:AC"); state.move("p2", "C:3D")
        assertEquals("p1", state.currentTurn)
        assertEquals(cards("6D"), state.legalFor("p1"))
        assertEquals(HeartsHint.NOT_BROKEN, view(state, "p1").hint)
        state.move("p1", "C:6D"); state.move("p2", "C:KD"); state.move("p0", "C:5D")
        assertEquals("p2", state.currentTurn) // K♦ wins
        assertEquals(cards("9H"), state.legalFor("p2")) // only hearts left: may lead one
    }

    @Test
    fun aceIsHighAndPointsGoToTheTrickWinner() {
        val state = table(listOf("2C", "KH", "QS"), listOf("3C", "AH", "4S"), listOf("4C", "2H", "AS"))
        state.move("p0", "C:2C"); state.move("p1", "C:3C"); state.move("p2", "C:4C")
        assertEquals("p2", state.currentTurn)
        state.move("p2", "C:AS"); state.move("p0", "C:QS"); state.move("p1", "C:4S")
        assertEquals(13, state.takenOf("p2"))
        state.move("p2", "C:2H"); state.move("p0", "C:KH"); state.move("p1", "C:AH")
        assertEquals(3, state.takenOf("p1"))
        // Round over: 3 + 0 + 13 + 0, not a moon.
        assertEquals(HeartsPhase.ROUND, state.currentPhase)
        assertEquals(listOf(0, 3, 13), ids(3).map(state::totalOf))
    }

    private val allHearts = Suit.HEARTS.let { (1..13).map { r -> Card(r, it).code } }

    @Test
    fun shootingTheMoonGivesEveryoneElse26() {
        val state = table(
            listOf("AC") + allHearts,
            listOf("2C", "3S", "4S", "5S", "6S", "7S", "8S", "9S", "TS", "JS", "KS", "AS", "2D", "3D"),
            listOf("3C", "QS", "4D", "5D", "6D", "7D", "8D", "9D", "TD", "JD", "QD", "KD", "AD", "4C"),
            target = 3,
        )
        val random = Random(1)
        play(state, ids(3), random) { (it as HeartsState).currentPhase != HeartsPhase.PLAY }
        assertEquals(listOf(0, 26, 26), ids(3).map(state::totalOf))
        val v = view(state, "p1")
        assertEquals("p0", v.moon)
        assertEquals(HeartsPhase.ROUND, v.phase)
    }

    @Test
    fun gameEndsAtTheTargetAndLowestWins() {
        val state = table(
            listOf("AC") + allHearts,
            listOf("2C", "3S", "4S", "5S", "6S", "7S", "8S", "9S", "TS", "JS", "KS", "AS", "2D", "3D"),
            listOf("3C", "QS", "4D", "5D", "6D", "7D", "8D", "9D", "TD", "JD", "QD", "KD", "AD", "4C"),
            target = 0, // play to 25
        )
        play(state, ids(3), Random(1))
        val v = view(state, "p2")
        assertEquals(HeartsPhase.DONE, v.phase)
        assertEquals(listOf("p0"), v.winners)
    }

    @Test
    fun aTieForLowestIsShared() {
        val state = table(listOf("2C", "KH", "QS"), listOf("3C", "AH", "4S"), listOf("4C", "2H", "AS"), target = 0)
        state.setTotals(mapOf("p0" to 10, "p1" to 7, "p2" to 20))
        play(state, ids(3), Random(1))
        assertEquals(listOf(10, 10, 33), ids(3).map(state::totalOf))
        assertEquals(listOf("p0", "p1"), view(state, "p2").winners)
    }

    @Test
    fun removingAPlayerStopsTheGameWithTheTotals() {
        val players = ids(4)
        val state = Hearts.start(players, Random(10), 3) as HeartsState
        seat(state, players)
        assertTrue(state.remove("p3"))
        assertTrue(state.over)
        val v = view(state, "p0")
        assertTrue(v.stopped)
        assertEquals(listOf("p0", "p1", "p2"), v.circle)
        assertFalse(state.move("p0", "N"))
    }

    @Test
    fun movesOutOfTurnOrNonsenseAreRefused() {
        val players = ids(4)
        val state = Hearts.start(players, Random(11), 3) as HeartsState
        assertFalse(state.move("p0", "C:2C"))
        assertFalse(state.move("p0", "P:2C.3C.4C"))
        assertFalse(state.move("p0", "L:p9"))
        assertFalse(state.move("p9", "L:p0"))
        assertFalse(state.move("p0", "N"))
        assertFalse(state.move("p0", "S"))
        seat(state, players)
        assertFalse(state.move("p0", "P:xx.yy.zz"))
        assertFalse(state.move("p0", "L:p1"))
    }

    @Test
    fun sameSeedSameGame() {
        fun run(): List<String> {
            Hearts.forgetSeats()
            val players = ids(5)
            val state = Hearts.start(players, Random(42), 1)
            seat(state, players)
            play(state, players, Random(43))
            return players.map { state.view(it) }
        }
        assertEquals(run(), run())
    }

    @Test
    fun holdRoundsSkipThePass() {
        val players = ids(3)
        val state = Hearts.start(players, Random(12), 3) as HeartsState
        seat(state, players)
        var seen = false
        play(state, players, Random(13)) {
            val s = it as HeartsState
            if (s.passDirection == Pass.HOLD && s.currentPhase == HeartsPhase.PLAY) seen = true
            seen || it.over
        }
        assertTrue(seen)
    }

    @Test
    fun viewsRoundTrip() {
        val players = ids(4)
        val state = Hearts.start(players, Random(14), 3)
        seat(state, players)
        play(state, players, Random(15)) { (it as HeartsState).let { s -> s.currentPhase == HeartsPhase.PLAY && s.handOf("p0").size < 13 } }
        players.forEach { assertNotNull(HeartsView.decode(state.view(it))) }
        assertEquals(state.view("p1"), HeartsView.decode(state.view("p1"))!!.encode())
    }

    /** Bots with random legal play, every table size and target: games finish; prints how long. */
    @Test
    fun botGamesFinishAtEverySize() {
        val report = StringBuilder("Hearts bot games (random legal play), average rounds / cards played per game:\n")
        for (n in 3..8) {
            val line = StringBuilder("$n players:")
            for (option in Hearts.options.indices) {
                var rounds = 0
                var cards = 0
                val games = 40
                repeat(games) { g ->
                    Hearts.forgetSeats()
                    val players = ids(n)
                    val state = Hearts.start(players, Random(n * 1000 + option * 100 + g), option)
                    seat(state, players)
                    val (r, c) = play(state, players, Random(g.toLong()))
                    assertTrue(state.over)
                    rounds += r + 1
                    cards += c
                }
                line.append("  to ${Hearts.options[option]}: ${"%.1f".format(rounds / games.toDouble())} rounds, ${cards / games} cards")
            }
            report.appendLine(line)
        }
        println(report)
    }
}
