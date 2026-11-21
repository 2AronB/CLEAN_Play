package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BluffTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int) = BluffState(ids(count), Random(seed))
    private fun BluffState.seen(id: String) = BluffView.decode(view(id))!!

    /** Everyone writes a different fake ("fake p0", ...). */
    private fun BluffState.writeAll(players: List<String>) = players.forEach { assertTrue(move(it, "F:fake $it")) }

    /** Plays a whole round: fakes, everyone picks the truth, everyone taps Next. */
    private fun BluffState.playRound(players: List<String>) {
        writeAll(players)
        players.forEach { move(it, "P:${optionOf(null)}") }
        players.forEach { move(it, "N") }
    }

    @Test fun `seven rounds, then the game is over`() {
        val game = game(3, 1)
        var rounds = 0
        while (!game.over) { game.playRound(ids(3)); rounds++ }
        assertEquals(Bluff.ROUNDS, rounds)
        assertEquals(BluffPhase.DONE, game.seen("p0").phase)
        assertEquals(listOf(14, 14, 14), ids(3).map { game.scoreOf(it) })
        assertTrue(runCatching { game(2, 1) }.isFailure)
        assertTrue(runCatching { game(11, 1) }.isFailure)
        assertTrue(runCatching { BluffState(listOf("a", "a", "b"), Random(1)) }.isFailure)
        assertEquals("same seed, same game", game(5, 9).view("p3"), game(5, 9).view("p3"))
    }

    @Test fun `nobody sees another fake or the truth while writing`() {
        val game = game(3, 2)
        assertTrue(game.move("p0", "F:a purple cow"))
        val other = game.seen("p1")
        assertEquals(BluffPhase.WRITE, other.phase)
        assertEquals(listOf("p0"), other.written)
        assertEquals("", other.myFake)
        assertTrue(other.options.isEmpty())
        assertEquals(-1, other.truth)
        assertFalse("the answer is not sent", game.answer in game.view("p1").split(';').drop(4).joinToString(";"))
        assertEquals("a purple cow", game.seen("p0").myFake)
        assertTrue("may rewrite", game.move("p0", "F:a green cow"))
        assertEquals("a green cow", game.seen("p0").myFake)
        assertFalse("no picking yet", game.move("p0", "P:0"))
        assertFalse("no next yet", game.move("p0", "N"))
    }

    @Test fun `fakes are cleaned and capped on the host`() {
        val game = game(3, 3)
        assertTrue(game.move("p0", "F:  a;b,c=d|e   f\u0001é  "))
        assertEquals("abcde f", game.seen("p0").myFake)
        assertTrue(game.move("p1", "F:" + "x".repeat(100)))
        assertEquals(Bluff.MAX_FAKE, game.seen("p1").myFake.length)
        assertFalse("empty", game.move("p2", "F:   "))
        assertFalse("nothing left after cleaning", game.move("p2", "F:;;,,"))
        assertFalse("no letters at all", game.move("p2", "F:?!"))
        assertFalse("not a move", game.move("p2", "X:hi"))
        assertFalse("not a player", game.move("p9", "F:hello"))
    }

    @Test fun `the real answer is turned away with a note for that player only`() {
        val game = game(3, 4)
        val answer = game.answer
        listOf(answer, answer.uppercase(), "  the ${answer.lowercase()} ", "A ${answer.replace(" ", "  ")}").forEach {
            assertTrue(it, game.move("p0", "F:$it"))
            val seen = game.seen("p0")
            assertEquals(BluffNotice.TRUTH, seen.notice)
            assertEquals("", seen.myFake)
        }
        assertEquals(BluffNotice.NONE, game.seen("p1").notice)
        assertTrue(game.seen("p1").written.isEmpty())
        assertTrue(game.move("p0", "F:something else entirely"))
        assertEquals(BluffNotice.NONE, game.seen("p0").notice)
    }

    @Test fun `a duplicate of another player's fake is turned away`() {
        val game = game(3, 5)
        assertTrue(game.move("p0", "F:Banana Bread"))
        assertTrue(game.move("p1", "F:banana bread"))
        assertEquals(BluffNotice.TAKEN, game.seen("p1").notice)
        assertEquals("", game.seen("p1").myFake)
        assertTrue("rewriting your own the same is fine", game.move("p0", "F:banana bread"))
        assertEquals(BluffNotice.NONE, game.seen("p0").notice)
    }

    @Test fun `when all fakes are in everyone sees them shuffled with the truth`() {
        val game = game(4, 6)
        game.writeAll(ids(4))
        val seen = ids(4).map { game.seen(it) }
        seen.forEach { assertEquals(BluffPhase.PICK, it.phase) }
        val options = seen[0].options
        assertEquals(5, options.size)
        assertEquals(ids(4).map { "fake $it" }.toSet() + game.answer, options.toSet())
        seen.forEach { assertEquals("same order on every phone", options, it.options) }
        ids(4).forEachIndexed { i, id -> assertEquals("fake $id", options[seen[i].myOption]) }
        seen.forEach {
            assertEquals("truth not told yet", -1, it.truth)
            assertTrue("authors not told yet", it.authors.isEmpty())
            assertTrue(it.picks.isEmpty())
        }
        // Different seeds shuffle differently somewhere.
        val places = (1..8).map { s -> game(4, s).also { it.writeAll(ids(4)) }.seen("p0").myOption }
        assertTrue(places.distinct().size > 1)
    }

    @Test fun `picking is not your own, may change, and is secret until all have picked`() {
        val game = game(3, 7)
        game.writeAll(ids(3))
        assertFalse("own fake", game.move("p0", "P:${game.optionOf("p0")}"))
        assertFalse("out of range", game.move("p0", "P:4"))
        assertFalse("not a number", game.move("p0", "P:x"))
        assertTrue(game.move("p0", "P:${game.optionOf("p1")}"))
        assertTrue("may change", game.move("p0", "P:${game.optionOf(null)}"))
        assertFalse("no writing now", game.move("p1", "F:late"))
        val other = game.seen("p1")
        assertEquals(listOf("p0"), other.picked)
        assertEquals(-1, other.myPick)
        assertTrue(other.picks.isEmpty())
        assertEquals(game.optionOf(null), game.seen("p0").myPick)
    }

    @Test fun `scoring and the reveal`() {
        val game = game(4, 8)
        game.writeAll(ids(4))
        val truth = game.optionOf(null)
        game.move("p0", "P:$truth")              // +2 to p0
        game.move("p1", "P:${game.optionOf("p0")}") // +1 to p0
        game.move("p2", "P:${game.optionOf("p0")}") // +1 to p0
        game.move("p3", "P:${game.optionOf("p2")}") // +1 to p2
        assertEquals(4, game.scoreOf("p0"))
        assertEquals(0, game.scoreOf("p1"))
        assertEquals(1, game.scoreOf("p2"))
        assertEquals(0, game.scoreOf("p3"))
        val seen = game.seen("p3")
        assertEquals(BluffPhase.REVEAL, seen.phase)
        assertEquals(truth, seen.truth)
        assertEquals(game.answer, seen.options[seen.truth])
        assertEquals(BluffView.TRUTH, seen.authors[truth])
        assertEquals("p2", seen.authors[game.optionOf("p2")])
        assertEquals(4, seen.picks.size)
        assertEquals(listOf("p0" to 4, "p1" to 0, "p2" to 1, "p3" to 0), seen.gained)
        assertEquals(listOf("p0" to 4, "p1" to 0, "p2" to 1, "p3" to 0), seen.scores)
        assertFalse("no picking after the reveal", game.move("p0", "P:$truth"))
    }

    @Test fun `everyone taps next to move on`() {
        val game = game(3, 9)
        game.writeAll(ids(3))
        ids(3).forEach { game.move(it, "P:${game.optionOf(null)}") }
        game.move("p0", "N"); game.move("p1", "N")
        assertEquals(0, game.currentRound)
        assertEquals(listOf("p0", "p1"), game.seen("p2").next)
        game.move("p2", "N")
        assertEquals(1, game.currentRound)
        val seen = game.seen("p0")
        assertEquals(BluffPhase.WRITE, seen.phase)
        assertEquals("", seen.myFake)
        assertTrue(seen.gained.isEmpty())
        assertEquals(listOf("p0" to 2, "p1" to 2, "p2" to 2), seen.scores)
    }

    @Test fun `a player leaving while fakes are written`() {
        val game = game(4, 10)
        game.move("p0", "F:one"); game.move("p1", "F:two"); game.move("p2", "F:three")
        assertTrue(game.remove("p2"))
        assertEquals(listOf("p0", "p1"), game.seen("p0").written)
        assertEquals(BluffPhase.WRITE, game.currentPhase)
        game.move("p3", "F:four")
        val seen = game.seen("p3")
        assertEquals(BluffPhase.PICK, seen.phase)
        assertEquals(listOf("one", "two", "four", game.answer).sorted(), seen.options.sorted())
    }

    @Test fun `a player leaving finishes the step if everyone else is done`() {
        val game = game(4, 11)
        game.move("p0", "F:one"); game.move("p1", "F:two"); game.move("p2", "F:three")
        assertTrue(game.remove("p3"))
        assertEquals(BluffPhase.PICK, game.currentPhase)
        assertEquals(4, game.seen("p0").options.size)

        val picking = game(4, 12)
        picking.writeAll(ids(4))
        val p3fake = picking.optionOf("p3")
        picking.move("p0", "P:$p3fake"); picking.move("p1", "P:$p3fake"); picking.move("p2", "P:${picking.optionOf(null)}")
        assertTrue(picking.remove("p3"))
        val seen = picking.seen("p0")
        assertEquals(BluffPhase.REVEAL, seen.phase)
        assertEquals("their fake stays", 5, seen.options.size)
        assertEquals(listOf("p0" to 0, "p1" to 0, "p2" to 2), seen.gained)

        val revealing = game(4, 13)
        revealing.writeAll(ids(4))
        ids(4).forEach { revealing.move(it, "P:${revealing.optionOf(null)}") }
        ids(3).forEach { revealing.move(it, "N") }
        assertTrue(revealing.remove("p3"))
        assertEquals(1, revealing.currentRound)
        assertEquals(listOf("p0", "p1", "p2"), revealing.seen("p0").order)

        assertFalse("two is too few", game(3, 14).remove("p2"))
        assertTrue("unknown player is fine", game(3, 14).remove("p9"))
    }

    @Test fun `views decode and stay within the wire limits`() {
        val game = game(10, 15)
        game.writeAll(ids(10))
        val text = game.view("p0")
        assertTrue(text.length <= 2000)
        assertTrue(text.all { it in ' '..'~' })
        assertNull(BluffView.decode("nonsense"))
        assertEquals(text, BluffView.decode(text)!!.encode())
    }

    @Test fun `facts are plain, short and well formed`() {
        assertTrue(BluffFacts.all.size >= 70)
        BluffFacts.all.forEach { fact ->
            assertTrue(fact.text, fact.text.all { it in ' '..'~' } && ';' !in fact.text)
            assertEquals(fact.text, 1, fact.text.split("___").size - 1)
            assertEquals(fact.answer, Bluff.clean(fact.answer), fact.answer)
            assertTrue(fact.answer, fact.answer.split(' ').size in 1..3 && fact.answer.length <= Bluff.MAX_FAKE)
            assertTrue(fact.answer, Bluff.key(fact.answer).isNotEmpty())
        }
        assertEquals(BluffFacts.all.size, BluffFacts.all.map { it.text }.distinct().size)
    }
}
