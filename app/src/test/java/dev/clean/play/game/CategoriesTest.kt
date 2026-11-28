package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CategoriesTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int = 1, option: Int = Categories.defaultOption) =
        Categories.start(ids(count), Random(seed), option) as CategoriesState
    private fun CategoriesState.seen(id: String) = CategoriesView.decode(view(id))!!
    private fun CategoriesState.allDone(count: Int) = ids(count).forEach { assertTrue(move(it, "F")) }
    private fun CategoriesState.nextAll(count: Int) = ids(count).forEach { move(it, "N") }

    @Test fun `three rounds with different letters, then the game is over`() {
        val game = game(3)
        val letters = mutableListOf<Char>()
        while (!game.over) {
            val seen = game.seen("p0")
            assertEquals(Categories.PER_ROUND, seen.categories.size)
            assertEquals(Categories.PER_ROUND, seen.categories.distinct().size)
            assertTrue(seen.letter in Categories.LETTERS)
            letters += seen.letter
            game.allDone(3)
            game.nextAll(3)
        }
        assertEquals(Categories.ROUNDS, letters.distinct().size)
        assertEquals(CategoriesPhase.DONE, game.seen("p1").phase)
        assertTrue(runCatching { game(1) }.isFailure)
        assertTrue(runCatching { game(13) }.isFailure)
        assertEquals("same seed, same game", game(5, 9).view("p3"), game(5, 9).view("p3"))
    }

    @Test fun `answers stay on their own phone while writing`() {
        val game = game(3)
        val word = "${game.currentLetter}ingaling"
        assertTrue(game.move("p0", "A:0:$word"))
        assertEquals(word, game.seen("p0").mine[0])
        assertEquals("", game.seen("p1").mine[0])
        assertFalse(word in game.view("p1"))
        assertTrue(game.seen("p1").board.isEmpty())
        assertTrue("may change", game.move("p0", "A:0:"))
        assertEquals("", game.seen("p0").mine[0])
        assertFalse("bad index", game.move("p0", "A:6:x"))
        assertFalse("bad move", game.move("p0", "A:x"))
        assertFalse("no voting yet", game.move("p0", "X:0:p1"))
        assertFalse("no next yet", game.move("p0", "N"))
        assertFalse("not a player", game.move("p9", "F"))
    }

    @Test fun `answers are cleaned and capped on the host`() {
        val game = game(2)
        assertTrue(game.move("p0", "A:1:  a;b,c=d|e   f\u0001é:x  "))
        assertEquals("abcde f:x", game.seen("p0").mine[1])
        assertTrue(game.move("p0", "A:2:" + "x".repeat(100)))
        assertEquals(Categories.MAX_ANSWER, game.seen("p0").mine[2].length)
    }

    @Test fun `done by everyone, or the clock, ends writing, and typing undoes done`() {
        val game = game(3)
        assertTrue(game.move("p0", "F"))
        assertEquals(listOf("p0"), game.seen("p2").done)
        assertTrue(game.move("p0", "A:0:something"))
        assertTrue("typing undoes done", game.seen("p2").done.isEmpty())
        game.allDone(3)
        assertEquals(CategoriesPhase.REVIEW, game.currentPhase)
        assertFalse("no more typing", game.move("p0", "A:0:late"))

        val timed = game(3, option = 0)
        assertEquals(90, timed.seen("p0").secondsLeft)
        assertEquals(90, timed.seen("p0").seconds)
        assertFalse("under a second: no new view", timed.tick(400))
        assertTrue("a second passed", timed.tick(600))
        assertEquals(89, timed.seen("p0").secondsLeft)
        assertTrue(timed.tick(89_000))
        assertEquals(CategoriesPhase.REVIEW, timed.currentPhase)
        assertFalse("the clock stops at the review", timed.tick(1000))
        assertEquals(180, game(2, option = 2).seen("p0").seconds)
    }

    @Test fun `scoring - wrong letter, the same answer and votes score nothing`() {
        val game = game(4)
        val l = game.currentLetter
        val other = if (l == 'Z') 'Y' else 'Z'
        game.move("p0", "A:0:${l}ox")          // unique, scores
        game.move("p1", "A:0:the ${l}oxes")    // same as p0 after article and plural: neither scores
        game.move("p2", "A:0:${other}ebra")    // wrong letter
        game.move("p3", "A:0:${l}umble")       // unique, scores
        game.move("p0", "A:1:${l}ig")          // unique, scores (category 1)
        game.allDone(4)
        val seen = game.seen("p0")
        val row = seen.board[0].associateBy { it.id }
        assertEquals(CategoriesMark.SAME, row.getValue("p0").mark)
        assertEquals(CategoriesMark.SAME, row.getValue("p1").mark)
        assertEquals(CategoriesMark.LETTER, row.getValue("p2").mark)
        assertEquals(CategoriesMark.OK, row.getValue("p3").mark)
        assertEquals(1, seen.board[1].size)
        assertTrue("blank categories have no entries", seen.board[2].isEmpty())
        assertEquals(listOf("p0" to 1, "p1" to 0, "p2" to 0, "p3" to 1), seen.gained)

        // Votes: two of the three others is more than half.
        assertFalse("not your own", game.move("p3", "X:0:p3"))
        assertFalse("a wrong letter needs no vote", game.move("p0", "X:0:p2"))
        assertTrue(game.move("p0", "X:0:p3"))
        assertEquals(CategoriesMark.OK, game.seen("p1").board[0].first { it.id == "p3" }.mark)
        assertEquals(listOf(0 to "p3"), game.seen("p0").myVotes)
        assertTrue(game.seen("p1").myVotes.isEmpty())
        assertTrue(game.move("p1", "X:0:p3"))
        val voted = game.seen("p2").board[0].first { it.id == "p3" }
        assertEquals(CategoriesMark.VOTED, voted.mark)
        assertEquals(2, voted.votes)
        assertTrue("take a vote back", game.move("p1", "X:0:p3"))
        assertEquals(CategoriesMark.OK, game.seen("p2").board[0].first { it.id == "p3" }.mark)
        assertTrue(game.move("p1", "X:0:p3"))

        game.nextAll(4)
        assertEquals(listOf(1, 0, 0, 0), ids(4).map { game.scoreOf(it) })
        assertEquals(CategoriesPhase.WRITE, game.currentPhase)
        assertTrue("answers clear for the new round", game.seen("p0").mine.all { it.isEmpty() })
    }

    @Test fun `with two players one vote is enough`() {
        val game = game(2)
        game.move("p0", "A:0:${game.currentLetter}xyz")
        game.allDone(2)
        assertTrue(game.move("p1", "X:0:p0"))
        assertEquals(CategoriesMark.VOTED, game.seen("p0").board[0].single().mark)
    }

    @Test fun `a player leaving keeps the game going while two remain`() {
        val game = game(3)
        game.move("p0", "F"); game.move("p1", "F")
        assertTrue(game.remove("p2"))
        assertEquals("the rest were done: review", CategoriesPhase.REVIEW, game.currentPhase)
        assertFalse("p2" in game.seen("p0").order)
        assertFalse("one is too few", game.remove("p1"))
    }

    @Test fun `categories are safe to send`() {
        assertTrue(CategoriesLists.all.size >= Categories.ROUNDS * Categories.PER_ROUND)
        assertEquals(CategoriesLists.all.size, CategoriesLists.all.distinct().size)
        CategoriesLists.all.forEach { c -> assertTrue(c, c.all { it in ' '..'~' } && c.none { it in ";,=|" } && c.length <= 40) }
        assertEquals(Categories.LETTERS.length, Categories.LETTERS.toSet().size)
    }
}
