package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HerdTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int = 1) = HerdState(ids(count), Random(seed))
    private fun HerdState.seen(id: String) = HerdView.decode(view(id))!!
    private fun HerdState.answerAll(vararg answers: String) =
        answers.forEachIndexed { i, a -> assertTrue(a, move("p$i", "A:$a")) }
    private fun HerdState.nextAll(count: Int) = ids(count).forEach { move(it, "N") }

    @Test fun `eight prompts, then the game is over`() {
        val game = game(3)
        var rounds = 0
        while (!game.over) { game.answerAll("cat", "cat", "dog"); game.nextAll(3); rounds++ }
        assertEquals(Herd.ROUNDS, rounds)
        assertEquals(HerdPhase.DONE, game.seen("p0").phase)
        assertEquals(listOf(8, 8, 0), ids(3).map { game.scoreOf(it) })
        assertEquals("last prompt's scorers are shown at the end", listOf("p0", "p1"), game.seen("p2").scoring)
        assertTrue(runCatching { game(2) }.isFailure)
        assertTrue(runCatching { game(13) }.isFailure)
        assertEquals("same seed, same game", game(5, 9).view("p3"), game(5, 9).view("p3"))
    }

    @Test fun `answers stay secret until all are in`() {
        val game = game(3)
        assertTrue(game.move("p0", "A:Pepperoni"))
        val other = game.seen("p1")
        assertEquals(listOf("p0"), other.answered)
        assertEquals("", other.myAnswer)
        assertTrue(other.groups.isEmpty())
        assertFalse("Pepperoni" in game.view("p1"))
        assertEquals("Pepperoni", game.seen("p0").myAnswer)
        assertTrue("may change", game.move("p0", "A:Mushroom"))
        assertEquals("Mushroom", game.seen("p0").myAnswer)
        assertFalse("no joining yet", game.move("p0", "J:p0:p1"))
        assertFalse("no next yet", game.move("p0", "N"))
    }

    @Test fun `answers are cleaned and refused when empty`() {
        val game = game(3)
        assertTrue(game.move("p0", "A:  a;b,c=d|e   f\u0001é  "))
        assertEquals("abcde f", game.seen("p0").myAnswer)
        assertTrue(game.move("p1", "A:" + "x".repeat(100)))
        assertEquals(Herd.MAX_ANSWER, game.seen("p1").myAnswer.length)
        assertFalse(game.move("p2", "A:   "))
        assertFalse(game.move("p2", "A:?!"))
        assertFalse(game.move("p2", "X:hi"))
        assertFalse(game.move("p9", "A:hello"))
    }

    @Test fun `matching ignores case, spaces, articles and plurals`() {
        listOf("Cats" to "cat", "the Cherries" to "cherry", "A dog" to "dogs", "Ice-Cream" to "ice cream", "boxes" to "box", "pies" to "pie")
            .forEach { (a, b) -> assertEquals("$a / $b", Herd.key(a), Herd.key(b)) }
        listOf("bus" to "bu", "glass" to "glas", "horse" to "house").forEach { (a, b) -> assertFalse("$a / $b", Herd.key(a) == Herd.key(b)) }
    }

    @Test fun `the biggest group scores, ties all score, no match scores nobody`() {
        val biggest = game(5)
        biggest.answerAll("cat", "Cats", "the cat", "dog", "dog")
        val seen = biggest.seen("p4")
        assertEquals(HerdPhase.REVEAL, seen.phase)
        assertEquals(listOf("p0", "p1", "p2"), seen.groups[0].map { it.first })
        assertEquals("each player's own words are shown", "Cats", seen.groups[0][1].second)
        assertEquals(listOf("p0", "p1", "p2"), seen.scoring)
        assertTrue("matched by the game, not by hand", seen.joined.isEmpty())
        biggest.nextAll(5)
        assertEquals(listOf(1, 1, 1, 0, 0), ids(5).map { biggest.scoreOf(it) })

        val tie = game(4)
        tie.answerAll("cat", "cat", "dog", "dog")
        tie.nextAll(4)
        assertEquals(listOf(1, 1, 1, 1), ids(4).map { tie.scoreOf(it) })

        val none = game(3)
        none.answerAll("cat", "dog", "fish")
        assertTrue(none.seen("p0").scoring.isEmpty())
        none.nextAll(3)
        assertEquals(listOf(0, 0, 0), ids(3).map { none.scoreOf(it) })
    }

    @Test fun `players join and split groups by hand before points are counted`() {
        val game = game(4)
        game.answerAll("pepperoni", "peperoni", "ham", "pepperoni")
        assertEquals(listOf("p0", "p3"), game.seen("p0").scoring)
        assertTrue(game.move("p2", "J:p0:p1"))
        assertEquals(listOf("p0", "p1", "p3"), game.seen("p0").scoring)
        assertEquals(3, game.seen("p2").groups[0].size)
        assertEquals("hand-joined groups are marked", listOf(0), game.seen("p2").joined)
        assertFalse("already together", game.move("p2", "J:p3:p1"))
        assertFalse("not a player", game.move("p2", "J:p0:p9"))
        assertFalse("bad move", game.move("p2", "J:p0"))
        assertTrue("split it again", game.move("p1", "S:p1"))
        assertEquals(listOf("p0", "p3"), game.seen("p0").scoring)
        assertFalse("a lone answer cannot be split", game.move("p1", "S:p2"))
        assertTrue(game.move("p1", "J:p1:p0"))
        game.nextAll(4)
        assertEquals(listOf(1, 1, 0, 1), ids(4).map { game.scoreOf(it) })
        assertEquals("joins reset each prompt", HerdPhase.ANSWER, game.currentPhase)
    }

    @Test fun `a player leaving keeps the game going while three remain`() {
        val game = game(5)
        game.answerAll("cat", "cat", "dog", "dog")
        assertTrue(game.remove("p4"))
        assertEquals("the rest had answered: reveal", HerdPhase.REVEAL, game.currentPhase)
        assertFalse("p4" in game.seen("p0").order)
        game.move("p0", "N"); game.move("p1", "N"); game.move("p2", "N")
        assertTrue(game.remove("p3"))
        assertEquals("p3 was the last to tap next", HerdPhase.ANSWER, game.currentPhase)
        assertEquals("p3's group no longer ties", listOf(1, 1, 0), listOf("p0", "p1", "p2").map { game.scoreOf(it) })
        assertFalse("two is too few", game.remove("p2"))
    }

    @Test fun `prompts are safe to send`() {
        assertTrue(HerdPrompts.all.size >= 60)
        assertEquals(HerdPrompts.all.size, HerdPrompts.all.distinct().size)
        HerdPrompts.all.forEach { p ->
            assertTrue(p, p.all { it in ' '..'~' } && p.none { it in ";,=|" } && p.length <= 80)
        }
    }
}
