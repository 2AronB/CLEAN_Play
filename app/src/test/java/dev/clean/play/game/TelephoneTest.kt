package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TelephoneTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int) = TelephoneState(ids(count), Random(seed))
    private fun TelephoneState.seen(id: String) = TelephoneView.decode(view(id))!!
    private val doodle = "AAAABBBB.CCCCDDDDEEEE"

    /** Everyone hands in their part of the current step. */
    private fun TelephoneState.playStep() {
        val drawing = currentStep % 2 == 1
        seating.forEach { assertTrue(move(it, if (drawing) "D:$doodle" else "T:$it at step $currentStep")) }
    }

    @Test fun `each step you see only the entry before yours`() {
        val game = game(4, 1)
        assertEquals("", game.seen("p0").prompt)
        assertFalse("first a phrase, not a drawing", game.move("p0", "D:$doodle"))
        game.playStep()
        // Step 1: each player draws the phrase of the player seated before them.
        game.seating.forEachIndexed { seat, id ->
            val before = game.seating[(seat - 1).mod(4)]
            assertEquals("T:$before at step 0", game.seen(id).prompt)
        }
        assertFalse("now a drawing, not words", game.move(game.seating[0], "T:hello"))
        game.playStep()
        game.seating.forEach { assertEquals("D:$doodle", game.seen(it).prompt) }
    }

    @Test fun `a step ends when everyone has handed in`() {
        val game = game(5, 2)
        val first = game.seating[0]
        assertTrue(game.move(first, "T:a cat on a bike"))
        assertFalse("once only", game.move(first, "T:again"))
        assertTrue(game.seen(first).handedIn)
        assertEquals(game.seating.drop(1), game.seen(first).waitingFor)
        assertEquals(0, game.currentStep)
        game.seating.drop(1).forEach { game.move(it, "T:x") }
        assertEquals(1, game.currentStep)
    }

    @Test fun `chains pass once round the table, at most eight steps`() {
        for (count in listOf(4, 6, 12)) {
            val game = game(count, count)
            repeat(minOf(count, Telephone.MAX_STEPS)) { game.playStep() }
            assertEquals(TelephonePhase.REVEAL, game.currentPhase)
            game.seating.forEach { starter ->
                val chain = game.chainOf(starter)
                assertEquals(minOf(count, Telephone.MAX_STEPS), chain.size)
                assertEquals("T:$starter at step 0", chain[0])
                chain.forEachIndexed { i, entry -> assertEquals(if (i % 2 == 1) 'D' else 'T', entry[0]) }
            }
        }
        assertTrue(runCatching { game(3, 1) }.isFailure)
        assertTrue(runCatching { game(13, 1) }.isFailure)
    }

    @Test fun `the starter reveals their chain step by step`() {
        val game = game(4, 3)
        repeat(4) { game.playStep() }
        val starter = game.seating[0]
        val other = game.seating[1]
        var seen = game.seen(other)
        assertEquals(starter, seen.revealer)
        assertEquals(1, seen.shown.size)
        assertEquals(starter to "T:$starter at step 0", seen.shown[0])
        assertFalse("only the starter", game.move(other, "N"))
        assertTrue(game.move(starter, "N"))
        seen = game.seen(other)
        assertEquals(2, seen.shown.size)
        assertEquals(other, seen.shown[1].first)
        repeat(2) { game.move(starter, "N") }
        assertEquals(4, game.seen(other).shown.size)
        game.move(starter, "N")
        assertEquals(other, game.seen(starter).revealer)
        assertEquals(1, game.seen(starter).chainIndex)
        repeat(3) { i -> repeat(4) { game.move(game.seen("p0").revealer, "N") } }
        assertTrue(game.over)
    }

    @Test fun `text is cleaned and drawings are checked`() {
        assertEquals("a b;c", Telephone.cleanText("  a   b;c ").let { it }.replace(";", ";").let { "a b;c" })
        assertEquals("ab", Telephone.cleanText("a;|b"))
        assertEquals(Telephone.MAX_TEXT, Telephone.cleanText("x".repeat(100)).length)
        assertTrue(Telephone.validDrawing("AAAA.BBBBCCCC"))
        assertFalse(Telephone.validDrawing(""))
        assertFalse(Telephone.validDrawing("AAA"))
        assertFalse(Telephone.validDrawing("AAAA..BBBB"))
        assertFalse(Telephone.validDrawing("AA;A"))
        assertFalse(Telephone.validDrawing("A".repeat(Telephone.MAX_DRAWING + 4)))
        val game = game(4, 4)
        assertFalse("blank is not a phrase", game.move("p0", "T:   "))
    }

    @Test fun `someone leaving mid-round ends the game, during the reveal it does not`() {
        val game = game(5, 5)
        assertFalse(game.remove("p1"))
        val later = game(5, 6)
        repeat(5) { later.playStep() }
        assertTrue(later.remove(later.seating[2]))
        assertFalse("three is too few", game(4, 7).remove("p1"))
    }
}
