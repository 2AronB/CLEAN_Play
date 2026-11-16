package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CrazyEightsTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int) = EightsState(ids(count), Random(seed))
    private fun EightsState.seen(id: String) = EightsView.decode(view(id))!!
    private fun EightsState.fits(card: Card) = card.rank == 8 || card.suit == currentSuit || card.rank == topCard.rank
    private fun EightsState.cardsInGame(players: List<String>) = players.sumOf { handOf(it).size } + stockSize + pileSize

    /** Plays bot moves until [stop] is true or the game ends; returns false if it never happened. */
    private fun EightsState.playUntil(players: List<String>, stop: (EightsState) -> Boolean): Boolean {
        repeat(5000) {
            if (stop(this)) return true
            if (over) return false
            val who = currentPlayer
            assertTrue(move(who, Bots.eights(view(who), who)!!))
            assertEquals(52, cardsInGame(players))
        }
        return false
    }

    /** Finds a seeded game that reaches the wanted situation, so tests do not depend on one lucky shuffle. */
    private fun situation(count: Int = 3, stop: (EightsState) -> Boolean): EightsState {
        for (seed in 1..300) game(count, seed).let { if (it.playUntil(ids(count), stop)) return it }
        error("no seed reached the situation")
    }

    @Test fun `deal is right for every number of players`() {
        for (count in 2..5) for (seed in 1..50) {
            val game = game(count, seed)
            val expected = if (count == 2) 7 else 5
            assertTrue(ids(count).all { game.handOf(it).size == expected })
            assertFalse("starter must not be an eight", game.topCard.rank == 8)
            assertEquals(game.topCard.suit, game.currentSuit)
            assertEquals(1, game.pileSize)
            assertEquals(52, game.cardsInGame(ids(count)))
            assertEquals(52, (ids(count).flatMap { game.handOf(it) } + game.topCard).toSet().size + game.stockSize)
            assertEquals("p0", game.currentPlayer)
        }
    }

    @Test fun `too few or too many players cannot start`() {
        for (count in listOf(1, 6)) {
            assertTrue(runCatching { game(count, 1) }.isFailure)
        }
    }

    @Test fun `same seed deals the same game`() {
        assertEquals(game(4, 7).view("p2"), game(4, 7).view("p2"))
    }

    @Test fun `a matching card can be played and the turn moves on`() {
        val game = situation { g -> g.handOf(g.currentPlayer).any { it.rank != 8 && g.fits(it) } }
        val who = game.currentPlayer
        val card = game.handOf(who).first { it.rank != 8 && game.fits(it) }
        val before = game.handOf(who).size
        assertTrue(game.move(who, "P:${card.code}"))
        assertEquals(card, game.topCard)
        assertEquals(card.suit, game.currentSuit)
        assertEquals(before - 1, game.handOf(who).size)
        assertTrue(game.over || game.currentPlayer != who)
    }

    @Test fun `moves that break the rules are refused and change nothing`() {
        val game = situation { g -> g.handOf(g.currentPlayer).let { hand -> hand.any { c -> !g.fits(c) } && hand.any { c -> c.rank != 8 && g.fits(c) } } }
        val who = game.currentPlayer
        val other = ids(3).first { it != who }
        val before = ids(3).map { game.view(it) }
        val wrong = game.handOf(who).first { !game.fits(it) }
        val good = game.handOf(who).first { it.rank != 8 && game.fits(it) }
        val notMine = Card.deck().first { it !in game.handOf(who) && game.fits(it) && it.rank != 8 }
        val otherCard = game.handOf(other).first()
        val moves = listOf(
            who to "P:${wrong.code}",          // does not match
            who to "P:${notMine.code}",        // not in hand
            who to "D",                        // may not draw while able to play
            who to "X",                        // nothing drawn to keep
            who to "P:${good.code}:S",         // only eights name a suit
            who to "", who to "P", who to "P:ZZ", who to "P:${good.code}:S:S", who to "Q", who to "D:1",
            other to "P:${otherCard.code}",    // not their turn
            other to "D",
            "stranger" to "D",
        )
        for ((player, move) in moves) assertFalse("$player $move", game.move(player, move))
        assertEquals(before, ids(3).map { game.view(it) })
    }

    @Test fun `an eight goes on anything and names the suit to follow`() {
        val game = situation { g -> g.handOf(g.currentPlayer).let { hand -> hand.size > 1 && hand.any { it.rank == 8 } } }
        val who = game.currentPlayer
        val eight = game.handOf(who).first { it.rank == 8 }
        assertFalse("an eight needs a suit", game.move(who, "P:${eight.code}"))
        assertFalse(game.move(who, "P:${eight.code}:X"))
        val named = Suit.entries.first { it != eight.suit }
        assertTrue(game.move(who, "P:${eight.code}:${named.letter}"))
        assertEquals(eight, game.topCard)
        assertEquals(named, game.currentSuit)
        // The next player must follow the named suit (or play another eight), not the eight's own suit.
        val next = game.currentPlayer
        val seen = game.seen(next)
        assertEquals(named, seen.suit)
        game.handOf(next).forEach { card ->
            assertEquals(card.rank == 8 || card.suit == named, seen.canPlay(card))
        }
    }

    @Test fun `with nothing to play you draw one card and may only play that card`() {
        // A drawn card that fits: the turn stays, and only that card or keeping it is allowed.
        var game = situation { g -> g.seen(g.currentPlayer).drawn != null }
        var who = game.currentPlayer
        val drawn = game.seen(who).drawn!!
        assertTrue(drawn in game.handOf(who))
        assertNull("other phones are not told the drawn card", game.seen(ids(3).first { it != who }).drawn)
        assertFalse("cannot draw twice", game.move(who, "D"))
        assertTrue(game.move(who, "X"))
        assertTrue(drawn in game.handOf(who))
        assertTrue(game.currentPlayer != who)

        // A drawn card that does not fit: the turn ends by itself.
        for (seed in 1..300) {
            game = game(3, seed)
            if (!game.playUntil(ids(3)) { g -> g.stockSize > 0 && g.handOf(g.currentPlayer).none { c -> g.fits(c) } }) continue
            who = game.currentPlayer
            val size = game.handOf(who).size
            assertTrue(game.move(who, "D"))
            assertEquals(size + 1, game.handOf(who).size)
            if (game.currentPlayer == who) { assertNotNull(game.seen(who).drawn); continue }
            assertFalse(game.move(who, "X"))
            return
        }
        error("never drew an unplayable card")
    }

    @Test fun `empty draw pile is refilled from the played cards`() {
        var refills = 0
        for (seed in 1..200) {
            val game = game(5, seed)
            var lastStock = game.stockSize
            game.playUntil(ids(5)) { g ->
                if (g.stockSize > lastStock) {
                    refills++
                    assertEquals("only the top card stays on the pile", 1, g.pileSize)
                }
                lastStock = g.stockSize
                false
            }
        }
        assertTrue("expected some games to run out of draw cards", refills > 0)
    }

    @Test fun `every game ends with a winner for every number of players`() {
        for (count in 2..5) for (seed in 1..200) {
            val game = game(count, seed)
            game.playUntil(ids(count)) { it.over }
            assertTrue("players=$count seed=$seed did not finish", game.over)
            val view = game.seen("p0")
            assertTrue(view.winners.isNotEmpty())
            if (view.winners.size == 1) assertEquals(0, game.handOf(view.winners.single()).size)
            // Nothing more can happen after the end.
            ids(count).forEach { id -> assertFalse(game.move(id, "D")); assertFalse(game.move(id, "X")) }
        }
    }

    @Test fun `a phone is told its own hand and public facts only`() {
        val cardCode = Regex("[A2-9TJQK][CDHS]")
        for (count in 2..5) for (seed in 1..30) {
            val game = game(count, seed)
            var lastPlayed: Card? = null
            game.playUntil(ids(count)) { g ->
                for (id in ids(count)) {
                    val text = g.view(id)
                    val view = EightsView.decode(text)!!
                    assertEquals(g.handOf(id), view.hand)
                    assertEquals(ids(count).map { it to g.handOf(it).size }, view.players)
                    // Rebuild the view from public facts plus this player's own hand: nothing else may be in it.
                    assertEquals(view.copy(hand = g.handOf(id)).encode(), text)
                    val allowed = (g.handOf(id) + g.topCard + listOfNotNull(lastPlayed)).map { it.code }.toSet()
                    val mentioned = cardCode.findAll(text).map { it.value }.toSet()
                    assertTrue("view for $id mentions ${mentioned - allowed}", allowed.containsAll(mentioned))
                }
                lastPlayed = g.topCard
                false
            }
        }
    }

    @Test fun `removing a player keeps the game going with their cards back in the draw pile`() {
        val game = game(3, 5)
        val who = game.currentPlayer
        assertTrue(game.remove(who))
        assertEquals(52, game.cardsInGame(listOf("p1", "p2")))
        assertEquals("p1", game.currentPlayer)
        assertEquals(listOf("p1", "p2"), game.seen("p1").players.map { it.first })
        assertTrue(game.seen(who).hand.isEmpty())
        assertFalse(game.move(who, "D"))
        // Removing someone who is waiting does not skip anyone.
        val four = game(4, 5)
        assertTrue(four.remove("p2"))
        assertEquals("p0", four.currentPlayer)
        four.playUntil(listOf("p0", "p1", "p3")) { it.over }
        assertTrue(four.over)
        // Two players cannot carry on as one.
        assertFalse(game(2, 5).remove("p1"))
    }

    @Test fun `unreadable views decode to nothing`() {
        listOf("", "x", "p0=5;p0;8H;S;3;;;", "p0=5;p0;8H;S;3;;;;;", "p0=x;p0;8H;S;3;;;;", "p0=5;p0;1H;S;3;;;;", "p0=5;p0;8H;Z;3;;;;", "p0=5;p0;8H;S;3;8;;;")
            .forEach { assertNull(it, EightsView.decode(it)) }
    }
}
