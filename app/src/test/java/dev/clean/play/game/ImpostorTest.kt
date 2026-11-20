package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ImpostorTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int) = ImpostorState(ids(count), Random(seed))
    private fun ImpostorState.seen(id: String) = ImpostorView.decode(view(id))!!
    private fun ImpostorState.allReady() = ids(order().size).forEach { assertTrue(move(it, "R:1")) }
    private fun ImpostorState.order() = seen("p0").order

    @Test fun `only the impostor is not told the word`() {
        for (count in 3..12) {
            val game = game(count, count)
            val impostor = game.impostorId
            for (id in ids(count)) {
                val view = game.seen(id)
                assertEquals(id == impostor, view.youAreImpostor)
                assertEquals(if (id == impostor) "" else game.secretWord, view.word)
                assertTrue("nobody learns who it is yet", view.impostor.isEmpty())
                assertFalse("the impostor's word is in no view", game.view(impostor).contains(game.secretWord))
            }
            assertEquals(ids(count).toSet(), game.seen("p0").order.toSet())
            assertTrue("someone who knows the word starts", game.seen("p0").order.first() != impostor)
        }
        assertTrue(runCatching { game(2, 1) }.isFailure)
        assertTrue(runCatching { game(13, 1) }.isFailure)
        assertEquals(game(5, 9).view("p3"), game(5, 9).view("p3"))
    }

    @Test fun `voting opens when everyone is ready, and votes stay secret until all are in`() {
        val game = game(4, 2)
        assertFalse("no voting yet", game.move("p0", "V:p1"))
        assertTrue(game.move("p0", "R:1"))
        assertTrue(game.move("p0", "R:0"))
        assertEquals(emptyList<String>(), game.seen("p1").ready)
        ids(4).forEach { game.move(it, "R:1") }
        assertEquals(ImpostorPhase.VOTE, game.currentPhase)
        assertFalse("not yourself", game.move("p0", "V:p0"))
        assertFalse("not a stranger", game.move("p0", "V:p9"))
        assertTrue(game.move("p0", "V:p1"))
        assertTrue("may change", game.move("p0", "V:p2"))
        val seen = game.seen("p3")
        assertEquals(listOf("p0"), seen.voted)
        assertTrue("whom is secret", seen.votes.isEmpty())
        assertEquals("p2", game.seen("p0").myVote)
        assertEquals("", seen.myVote)
    }

    @Test fun `the caught impostor can steal the win by guessing the word`() {
        val game = game(5, 3)
        val impostor = game.impostorId
        game.allReady()
        ids(5).forEach { voter -> game.move(voter, "V:" + if (voter == impostor) ids(5).first { it != impostor } else impostor) }
        assertEquals(ImpostorPhase.GUESS, game.currentPhase)
        val mine = game.seen(impostor)
        assertEquals(Impostor.CHOICES, mine.choices.size)
        assertTrue(game.secretWord in mine.choices)
        assertEquals("", mine.word)
        assertTrue("only the impostor gets the choices", game.seen(ids(5).first { it != impostor }).choices.isEmpty())
        assertFalse("only the impostor guesses", game.move(ids(5).first { it != impostor }, "G:0"))
        assertTrue(game.move(impostor, "G:${game.choiceIndex(game.secretWord)}"))
        assertTrue(game.over)
        assertEquals("I", game.seen("p0").winner)
        assertEquals(game.secretWord, game.seen(impostor).word)
    }

    @Test fun `a wrong guess means the players win`() {
        val game = game(3, 4)
        val impostor = game.impostorId
        game.allReady()
        ids(3).forEach { voter -> game.move(voter, "V:" + if (voter == impostor) ids(3).first { it != impostor } else impostor) }
        val wrong = game.seen(impostor).choices.first { it != game.secretWord }
        assertTrue(game.move(impostor, "G:${game.choiceIndex(wrong)}"))
        assertEquals("P", game.seen("p1").winner)
        assertEquals(wrong, game.seen("p1").guess)
    }

    @Test fun `a tie or the wrong person lets the impostor win`() {
        val game = game(4, 5)
        val impostor = game.impostorId
        val others = ids(4).filter { it != impostor }
        game.allReady()
        // Two votes each on two innocent players: a tie.
        game.move(impostor, "V:${others[0]}")
        game.move(others[0], "V:${others[1]}")
        game.move(others[1], "V:${others[0]}")
        game.move(others[2], "V:${others[1]}")
        assertTrue(game.over)
        assertEquals("I", game.seen("p0").winner)
        assertEquals(impostor, game.seen("p0").impostor)
        assertEquals(4, game.seen("p0").votes.size)
    }

    @Test fun `losing the impostor ends the game, losing someone else does not`() {
        val game = game(4, 6)
        val impostor = game.impostorId
        val other = ids(4).first { it != impostor }
        assertTrue(game.remove(other))
        assertEquals(3, game.seen(impostor).order.size)
        assertFalse(game.remove(impostor))
        val small = game(3, 7)
        assertFalse("two players is too few", small.remove(ids(3).first { it != small.impostorId }))
    }

    @Test fun `words never clash with the view's separators`() {
        val names = ImpostorWords.categories.map { it.name }
        assertEquals(names.size, names.distinct().size)
        for (category in ImpostorWords.categories) {
            assertTrue(category.name, category.words.size >= Impostor.CHOICES)
            assertEquals(category.name, category.words.size, category.words.distinct().size)
            (category.words + category.name).forEach { assertTrue(it, Regex("[A-Za-z ]+").matches(it)) }
        }
    }
}
