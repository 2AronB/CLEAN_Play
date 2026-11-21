package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CharadesTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int) = CharadesState(ids(count), Random(seed))
    private fun CharadesState.seen(id: String) = CharadesView.decode(view(id))!!
    private fun CharadesState.others() = ids(12).filter { it != currentActor && runCatching { scoreOf(it) }.isSuccess }

    /** Runs the clock out on the current turn. */
    private fun CharadesState.timeUp() {
        while (seen(currentActor.ifEmpty { "p0" }).phase == CharadesPhase.ACT) tick(1_000)
    }

    @Test fun `turns per player and player range`() {
        assertEquals(2, Charades.turnsEach(3))
        assertEquals(2, Charades.turnsEach(5))
        assertEquals(1, Charades.turnsEach(6))
        assertEquals(1, Charades.turnsEach(12))
        assertTrue(runCatching { game(2, 1) }.isFailure)
        assertTrue(runCatching { game(13, 1) }.isFailure)
        assertEquals(game(5, 9).view("p3"), game(5, 9).view("p3"))
        assertEquals(10, game(5, 1).seen("p0").turns)
        assertEquals(7, game(7, 1).seen("p0").turns)
    }

    @Test fun `every player acts the right number of times, then the game ends`() {
        listOf(4, 6).forEach { n ->
            val game = game(n, n)
            val acted = mutableListOf<String>()
            while (!game.over) {
                val actor = game.currentActor
                acted += actor
                assertTrue(game.move(actor, "S"))
                game.timeUp()
            }
            assertEquals(n * Charades.turnsEach(n), acted.size)
            ids(n).forEach { id -> assertEquals(Charades.turnsEach(n), acted.count { it == id }) }
            assertEquals(CharadesPhase.DONE, game.seen("p0").phase)
        }
    }

    @Test fun `guessers never see the word, the actor does`() {
        val game = game(5, 2)
        val actor = game.currentActor
        assertEquals("", game.seen(actor).word)
        game.move(actor, "S")
        val word = game.currentWord!!
        assertEquals(word, game.seen(actor).word)
        assertTrue(game.seen(actor).category.isNotEmpty())
        fun checkGuessers() = game.others().forEach { id ->
            val v = game.seen(id)
            assertEquals("", v.word)
            assertEquals("", v.category)
            assertFalse("word leaked to $id", game.view(id).contains(game.currentWord!!))
        }
        checkGuessers()
        game.move(actor, "K")
        checkGuessers()
        game.move(actor, "Y")
        assertEquals(CharadesPhase.CHOOSE, game.seen(actor).phase)
        checkGuessers()
    }

    @Test fun `the clock ends a turn and stops while the guesser is picked`() {
        val game = game(3, 3)
        val actor = game.currentActor
        assertFalse("no clock before the turn starts", game.tick(5_000))
        game.move(actor, "S")
        assertEquals(60, game.seen(actor).seconds)
        assertFalse("same second", game.tick(400))
        assertTrue("new second", game.tick(700))
        assertEquals(59, game.seen(actor).seconds)
        game.move(actor, "Y")
        assertFalse("stopped while picking", game.tick(30_000))
        assertEquals(59, game.seen(actor).seconds)
        game.move(actor, "B")
        assertTrue(game.tick(58_900))
        assertEquals(CharadesPhase.WAIT, game.seen(actor).phase)
        assertEquals(0, game.seen(actor).seconds)
        assertEquals(actor, game.seen("p0").lastActor)
        assertTrue(game.currentActor != actor)
        assertFalse("turn is over", game.move(actor, "K"))
        game.move(game.currentActor, "S")
        assertEquals("a fresh clock", 60, game.seen(actor).seconds)
    }

    @Test fun `got it scores the actor and the guesser`() {
        val game = game(4, 4)
        val actor = game.currentActor
        val guesser = game.others().first()
        val bystander = game.others().last()
        game.move(actor, "S")
        val word = game.currentWord!!
        assertTrue(game.move(actor, "Y"))
        assertFalse("not yourself", game.move(actor, "G:$actor"))
        assertFalse("not a player", game.move(actor, "G:p9"))
        assertTrue(game.move(actor, "G:$guesser"))
        assertEquals(1, game.scoreOf(actor))
        assertEquals(1, game.scoreOf(guesser))
        assertEquals(0, game.scoreOf(bystander))
        assertEquals(CharadesPhase.ACT, game.seen(actor).phase)
        assertTrue("next word shows", game.currentWord != null)
        assertEquals(listOf(word to guesser), game.seen(bystander).guessed)
        // Skipping scores nothing.
        game.move(actor, "K")
        assertEquals(1, game.scoreOf(actor))
        // The guessed list stays up while waiting, and clears when the next turn starts.
        game.timeUp()
        assertEquals(listOf(word to guesser), game.seen(bystander).guessed)
        game.move(game.currentActor, "S")
        assertTrue(game.seen(bystander).guessed.isEmpty())
    }

    @Test fun `bad moves are refused`() {
        val game = game(3, 5)
        val actor = game.currentActor
        val other = game.others().first()
        assertFalse("not your turn", game.move(other, "S"))
        assertFalse("not started", game.move(actor, "K"))
        assertFalse("not started", game.move(actor, "Y"))
        assertFalse("nothing to pick", game.move(actor, "G:$other"))
        game.move(actor, "S")
        assertFalse("already started", game.move(actor, "S"))
        assertFalse("guessers don't tap", game.move(other, "K"))
        assertFalse("pick only after Got it", game.move(actor, "G:$other"))
        assertFalse("not in the game", game.move("p9", "K"))
        assertFalse(game.move(actor, "X"))
        assertFalse("back only while picking", game.move(actor, "B"))
    }

    @Test fun `the actor leaving mid-turn ends their turn and drops their turns`() {
        val game = game(4, 6)
        val actor = game.currentActor
        game.move(actor, "S")
        game.move(actor, "Y")
        game.move(actor, "G:${game.others().first()}")
        val turnsBefore = game.seen("p0").turns
        assertTrue(game.remove(actor))
        val left = game.others() + game.currentActor
        val v = game.seen(left.first())
        assertEquals(CharadesPhase.WAIT, v.phase)
        assertTrue(game.currentActor != actor)
        assertTrue("their last turn is gone", v.turns == turnsBefore - 1)
        assertTrue(v.scores.none { it.first == actor })
        var turns = 0
        while (!game.over) {
            assertTrue(game.currentActor != actor)
            game.move(game.currentActor, "S"); game.timeUp(); turns++
        }
        assertEquals(6, turns) // three players left, two turns each
    }

    @Test fun `a guesser leaving mid-turn, or while picking, keeps the turn going`() {
        val game = game(3, 7)
        val actor = game.currentActor
        val (a, b) = game.others()
        game.move(actor, "S")
        game.move(actor, "Y")
        game.move(actor, "G:$a")
        game.move(actor, "Y")
        assertTrue(game.remove(a))
        assertEquals(CharadesPhase.CHOOSE, game.seen(actor).phase)
        assertTrue("their guesses go with them", game.seen(actor).guessed.isEmpty())
        assertFalse("gone", game.move(actor, "G:$a"))
        assertTrue(game.move(actor, "G:$b"))
        assertEquals(listOf(b), game.seen(b).scores.map { it.first }.filter { it != actor })
        // Two left can still play; one more and the game cannot.
        assertFalse(game.remove(b))
    }

    @Test fun `the next actor leaving while waiting passes the turn on`() {
        val game = game(4, 8)
        game.move(game.currentActor, "S"); game.timeUp()
        val next = game.currentActor
        assertTrue(game.remove(next))
        assertEquals(CharadesPhase.WAIT, game.seen(game.currentActor).phase)
        assertTrue(game.currentActor != next)
        assertTrue(game.move(game.currentActor, "S"))
    }

    @Test fun `views decode in every phase`() {
        val game = game(3, 9)
        val actor = game.currentActor
        assertNotNull(CharadesView.decode(game.view(actor)))
        game.move(actor, "S"); assertNotNull(CharadesView.decode(game.view(actor)))
        game.move(actor, "Y"); assertNotNull(CharadesView.decode(game.view(actor)))
        assertTrue(game.move(actor, "B")) // back to acting, so the clock can run out
        var guard = 0
        while (!game.over && guard++ < 100) { game.move(game.currentActor, "S"); game.timeUp() }
        val done = game.seen(actor)
        assertEquals(CharadesPhase.DONE, done.phase)
        assertEquals("", done.actor)
        assertEquals(3, done.scores.size)
        game.view(actor).forEach { assertTrue(it in ' '..'~') }
    }

    @Test fun `words are plain ASCII without separators, and unique`() {
        val words = CharadesWords.all.map { it.second }
        assertTrue(words.size in 180..240)
        assertEquals(words.size, words.map { it.lowercase() }.distinct().size)
        (words + CharadesWords.categories.map { it.name }).forEach {
            assertTrue(it, it.isNotBlank() && it.all { c -> c in ' '..'~' } && it.none { c -> c in ";,=|" } && it.length <= 30)
        }
    }
}
