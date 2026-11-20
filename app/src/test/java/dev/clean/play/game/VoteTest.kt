package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VoteTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int) = VoteState(ids(count), Random(seed))
    private fun VoteState.seen(id: String) = VoteView.decode(view(id))!!

    /** Plays prompts until one of [kind] comes up, everyone tapping Next through others. */
    private fun VoteState.skipTo(kind: Char, players: List<String>) {
        while (currentKind != kind) {
            players.forEach { move(it, if (currentKind == 'W') "A:${players[0]}" else "A:5") }
            players.forEach { move(it, "N") }
        }
    }

    @Test fun `ten prompts, three of them numbers`() {
        val game = game(4, 1)
        val kinds = mutableListOf<Char>()
        while (!game.over) {
            kinds += game.currentKind
            ids(4).forEach { game.move(it, if (game.currentKind == 'W') "A:p1" else "A:5") }
            ids(4).forEach { game.move(it, "N") }
        }
        assertEquals(Vote.ROUNDS, kinds.size)
        assertEquals(Vote.SCALE_ROUNDS, kinds.count { it == 'S' })
        assertTrue(runCatching { game(2, 1) }.isFailure)
        assertTrue(runCatching { game(13, 1) }.isFailure)
        assertEquals(game(5, 9).view("p3"), game(5, 9).view("p3"))
    }

    @Test fun `answers are secret until everyone has answered`() {
        val game = game(3, 2)
        game.skipTo('W', ids(3))
        assertFalse("not a player", game.move("p0", "A:p9"))
        assertFalse("not a number prompt", game.move("p0", "A:5"))
        assertTrue("yourself is fine", game.move("p0", "A:p0"))
        assertTrue("may change", game.move("p0", "A:p1"))
        assertTrue(game.move("p1", "A:p2"))
        val seen = game.seen("p2")
        assertEquals(listOf("p0", "p1"), seen.answered)
        assertTrue(seen.answers.isEmpty())
        assertEquals("", seen.myAnswer)
        assertEquals("p1", game.seen("p0").myAnswer)
        assertFalse("no next before the reveal", game.move("p0", "N"))
    }

    @Test fun `picking the room's favourite scores`() {
        val game = game(4, 3)
        game.skipTo('W', ids(4))
        val before = ids(4).associateWith { game.scoreOf(it) }
        game.move("p0", "A:p1"); game.move("p1", "A:p1"); game.move("p2", "A:p1"); game.move("p3", "A:p2")
        val seen = game.seen("p3")
        assertEquals(VotePhase.REVEAL, seen.phase)
        assertEquals(listOf("p0", "p1", "p2"), seen.scored)
        assertEquals(4, seen.answers.size)
        assertEquals(before.getValue("p0") + 1, game.scoreOf("p0"))
        assertEquals(before.getValue("p3"), game.scoreOf("p3"))
    }

    @Test fun `nobody agreeing scores nothing`() {
        val game = game(3, 8)
        game.skipTo('W', ids(3))
        game.move("p0", "A:p1"); game.move("p1", "A:p2"); game.move("p2", "A:p0")
        assertTrue(game.seen("p0").scored.isEmpty())
    }

    @Test fun `on a number prompt, closest to the average scores`() {
        val game = game(3, 4)
        game.skipTo('S', ids(3))
        assertFalse(game.move("p0", "A:0"))
        assertFalse(game.move("p0", "A:11"))
        assertFalse(game.move("p0", "A:p1"))
        // 2, 6, 7: average 5, so 6 is closest.
        game.move("p0", "A:2"); game.move("p1", "A:6"); game.move("p2", "A:7")
        assertEquals(listOf("p1"), game.seen("p0").scored)
    }

    @Test fun `everyone taps next to move on`() {
        val game = game(3, 5)
        val round = game.currentRound
        ids(3).forEach { game.move(it, if (game.currentKind == 'W') "A:p0" else "A:3") }
        game.move("p0", "N"); game.move("p1", "N")
        assertEquals(round, game.currentRound)
        assertEquals(listOf("p0", "p1"), game.seen("p2").next)
        game.move("p2", "N")
        assertEquals(round + 1, game.currentRound)
        assertEquals(VotePhase.ANSWER, game.seen("p0").phase)
    }

    @Test fun `a player leaving drops their answers and votes for them`() {
        val game = game(4, 6)
        game.skipTo('W', ids(4))
        game.move("p0", "A:p3"); game.move("p1", "A:p2"); game.move("p2", "A:p1")
        assertTrue(game.remove("p3"))
        assertEquals(listOf("p1", "p2"), game.seen("p1").answered)
        assertEquals(VotePhase.ANSWER, game.seen("p1").phase)
        game.move("p0", "A:p1")
        assertEquals(VotePhase.REVEAL, game.seen("p1").phase)
        assertFalse("two is too few", game(3, 7).remove("p2"))
    }

    @Test fun `prompts are plain ASCII without the separator`() {
        (VotePrompts.who + VotePrompts.scale).forEach { assertTrue(it, it.all { c -> c in ' '..'~' } && ';' !in it) }
        assertEquals(VotePrompts.who.size, VotePrompts.who.distinct().size)
        assertEquals(VotePrompts.scale.size, VotePrompts.scale.distinct().size)
        assertTrue(VotePrompts.who.size >= Vote.ROUNDS && VotePrompts.scale.size >= Vote.SCALE_ROUNDS)
    }
}
