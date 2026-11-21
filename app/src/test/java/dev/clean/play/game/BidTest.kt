package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BidTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int = 1) = BidState(ids(count), Random(seed))
    private fun BidState.seen(id: String) = BidView.decode(view(id))!!

    /** Everyone bids [cards] (in seat order), then everyone taps Next. */
    private fun BidState.playRound(vararg cards: Int) {
        cards.forEachIndexed { i, c -> assertTrue("p$i bids $c", move("p$i", "B:$c")) }
        cards.indices.forEach { move("p$it", "N") }
    }

    @Test fun `a fresh game deals 1 to 13 to everyone and turns up one prize`() {
        val game = game(3)
        val seen = game.seen("p1")
        assertEquals(BidPhase.BID, seen.phase)
        assertEquals((1..13).toList(), seen.hand)
        assertEquals(game.currentPrize, seen.prize)
        assertEquals(0, seen.carry)
        assertEquals(13, seen.rounds)
        assertEquals(ids(3).map { it to 13 }, seen.left)
        assertEquals(ids(3).map { it to 0 }, seen.scores)
        assertTrue(runCatching { game(1) }.isFailure)
        assertTrue(runCatching { game(11) }.isFailure)
        assertEquals(game(5, 9).view("p3"), game(5, 9).view("p3"))
        assertEquals(seen, BidView.decode(seen.encode()))
    }

    @Test fun `the prize deck is all thirteen values in a seeded order`() {
        val prizes = mutableListOf<Int>()
        val game = game(2, 4)
        repeat(13) { r ->
            prizes += game.currentPrize
            game.playRound(r + 1, r + 1) // always matched: nobody wins
        }
        assertEquals((1..13).toList(), prizes.sorted())
        assertTrue(game.over)
    }

    @Test fun `bids are hidden until all are in`() {
        val game = game(3)
        assertTrue(game.move("p0", "B:5"))
        assertTrue("may change", game.move("p0", "B:9"))
        assertTrue(game.move("p1", "B:2"))
        val other = game.seen("p2")
        assertEquals(listOf("p0", "p1"), other.bidders)
        assertEquals(0, other.myBid)
        assertTrue(other.bids.isEmpty())
        assertFalse("p1's 2 is nowhere in p2's view", game.view("p2").contains("p1=2"))
        val before = game.view("p2")
        assertTrue(game.move("p0", "B:4"))
        assertEquals("p0 changing their bid changes nothing on p2's phone", before, game.view("p2"))
        assertTrue(game.move("p0", "B:9"))
        assertEquals(9, game.seen("p0").myBid)
        assertEquals("a bid is not used until the reveal", 13, game.seen("p0").hand.size)
        assertFalse("no next before the reveal", game.move("p0", "N"))

        assertTrue(game.move("p2", "B:7"))
        val shown = game.seen("p2")
        assertEquals(BidPhase.REVEAL, shown.phase)
        assertEquals(listOf("p0" to 9, "p1" to 2, "p2" to 7), shown.bids)
        assertEquals(shown.bids, game.seen("p1").bids)
        assertTrue(shown.bidders.isEmpty())
    }

    @Test fun `bad moves are refused`() {
        val game = game(2)
        assertFalse(game.move("p0", "B:0"))
        assertFalse(game.move("p0", "B:14"))
        assertFalse(game.move("p0", "B:x"))
        assertFalse(game.move("p0", "X"))
        assertFalse(game.move("p9", "B:3"))
        game.playRound(3, 4)
        assertFalse("the 3 is used up", game.move("p0", "B:3"))
        assertTrue(game.move("p0", "B:4"))
        game.move("p1", "B:5")
        assertFalse("no bidding during the reveal", game.move("p0", "B:6"))
    }

    @Test fun `the highest unmatched bid wins the prize`() {
        val game = game(4, 2)
        val prize = game.currentPrize
        // 13 and 13 cancel out; 10 is the highest bid nobody matched.
        game.move("p0", "B:13"); game.move("p1", "B:13"); game.move("p2", "B:10"); game.move("p3", "B:4")
        val seen = game.seen("p3")
        assertEquals("p2", seen.winner)
        assertEquals(prize, game.scoreOf("p2"))
        assertEquals(0, game.scoreOf("p0") + game.scoreOf("p1") + game.scoreOf("p3"))
        assertEquals(0, game.carried)
        assertEquals(listOf("p0" to 0, "p1" to 0, "p2" to prize, "p3" to 0), seen.scores)
    }

    @Test fun `no unmatched bid carries the prize to the next round`() {
        val game = game(2, 3)
        val first = game.currentPrize
        game.move("p0", "B:6"); game.move("p1", "B:6")
        assertEquals("", game.seen("p0").winner)
        assertEquals(first, game.carried)
        game.move("p0", "N"); game.move("p1", "N")
        val second = game.currentPrize
        val seen = game.seen("p1")
        assertEquals(second, seen.prize)
        assertEquals(first, seen.carry)
        // Matched again: it keeps growing.
        game.playRound(2, 2)
        assertEquals(first + second, game.carried)
        val third = game.currentPrize
        game.move("p0", "B:1"); game.move("p1", "B:12")
        val shown = game.seen("p0")
        assertEquals("p1", shown.winner)
        assertEquals(third, shown.prize)
        assertEquals(first + second, shown.carry)
        assertEquals(first + second + third, game.scoreOf("p1"))
        assertEquals(0, game.carried)
    }

    @Test fun `used cards are removed from the hand`() {
        val game = game(3)
        game.playRound(5, 7, 13)
        assertEquals((1..13).toSet() - 5, game.handOf("p0"))
        assertEquals((1..13).toList() - 7, game.seen("p1").hand)
        assertEquals(ids(3).map { it to 12 }, game.seen("p2").left)
        assertFalse(game.move("p2", "B:13"))
    }

    @Test fun `everyone taps next to move on`() {
        val game = game(3)
        game.move("p0", "B:1"); game.move("p1", "B:2"); game.move("p2", "B:3")
        game.move("p0", "N"); game.move("p1", "N")
        assertEquals(0, game.currentRound)
        assertEquals(listOf("p0", "p1"), game.seen("p2").next)
        game.move("p2", "N")
        assertEquals(1, game.currentRound)
        assertEquals(BidPhase.BID, game.seen("p0").phase)
    }

    @Test fun `after thirteen rounds the highest score wins and a final carry is lost`() {
        val game = game(2, 5)
        // p0 bids 13, 12, ... and p1 bids 1, 2, ...: they only match on the 7s (seventh round),
        // whose prize carries into the eighth.
        repeat(12) { r -> game.playRound(13 - r, 1 + r) }
        assertEquals(12, game.currentRound)
        assertEquals(listOf(1), game.seen("p0").hand)
        assertEquals(listOf(13), game.seen("p1").hand)
        assertEquals(0, game.carried)
        game.move("p0", "B:1"); game.move("p1", "B:13")
        assertEquals("p1", game.seen("p0").winner)
        game.move("p0", "N"); game.move("p1", "N")
        assertTrue(game.over)
        val done = game.seen("p0")
        assertEquals(BidPhase.DONE, done.phase)
        assertTrue(done.hand.isEmpty())
        assertEquals(0, done.carry)
        assertFalse(game.move("p0", "B:1"))
        assertFalse(game.move("p0", "N"))
        // Every prize point was won by someone, the carried one included.
        assertEquals((1..13).sum(), game.scoreOf("p0") + game.scoreOf("p1"))
    }

    @Test fun `a prize still carried over at the end is lost`() {
        val game = game(2, 6)
        repeat(13) { r -> game.playRound(r + 1, r + 1) }
        assertTrue(game.over)
        val done = game.seen("p1")
        assertEquals((1..13).sum(), done.carry)
        assertEquals(listOf("p0" to 0, "p1" to 0), done.scores)
    }

    @Test fun `ties at the end are shared`() {
        val game = game(3, 7)
        repeat(13) { r -> game.playRound(r + 1, r + 1, r + 1) }
        assertEquals(listOf(0, 0, 0), ids(3).map { game.scoreOf(it) })
    }

    @Test fun `a player leaving takes their cards with them`() {
        val game = game(3)
        game.move("p0", "B:8"); game.move("p1", "B:3")
        assertTrue(game.remove("p2"))
        // The two left had both bid, so the round reveals without p2.
        val seen = game.seen("p0")
        assertEquals(BidPhase.REVEAL, seen.phase)
        assertEquals(listOf("p0", "p1"), seen.order)
        assertEquals(listOf("p0" to 8, "p1" to 3), seen.bids)
        assertEquals(listOf("p0" to 12, "p1" to 12), seen.left)
        assertNull(seen.scores.firstOrNull { it.first == "p2" })
        assertFalse(game.move("p2", "N"))
        game.move("p0", "N"); game.move("p1", "N")
        assertEquals(1, game.currentRound)
        assertFalse("one is too few", game(2).remove("p1"))
    }

    @Test fun `a player leaving during the reveal does not hold up the next round`() {
        val game = game(3)
        game.playRoundPartly()
        assertTrue(game.remove("p2"))
        assertEquals(1, game.currentRound)
        assertEquals(BidPhase.BID, game.seen("p0").phase)
    }

    private fun BidState.playRoundPartly() {
        move("p0", "B:1"); move("p1", "B:2"); move("p2", "B:3")
        move("p0", "N"); move("p1", "N")
    }

    @Test fun `views are printable ASCII without stray separators`() {
        val game = game(10, 8)
        fun check() = ids(10).forEach { id ->
            val v = game.view(id)
            assertTrue(v, v.all { it in ' '..'~' } && v.length <= 2000)
            assertTrue(v, BidView.decode(v) != null)
        }
        repeat(13) { r ->
            check()
            ids(10).forEachIndexed { i, id -> assertTrue(game.move(id, "B:${(r + i) % 13 + 1}")) }
            check()
            ids(10).forEach { game.move(it, "N") }
        }
        assertTrue(game.over)
        check()
    }
}
