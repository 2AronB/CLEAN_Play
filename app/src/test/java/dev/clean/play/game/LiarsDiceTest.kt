package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LiarsDiceTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int) = DiceState(ids(count), Random(seed))
    private fun DiceState.seen(id: String) = DiceView.decode(view(id))!!

    @Test fun `everyone starts with five secret dice`() {
        for (count in 2..8) {
            val game = game(count, count)
            for (id in ids(count)) {
                assertEquals(5, game.diceOf(id).size)
                assertTrue(game.diceOf(id).all { it in 1..6 })
                assertEquals(game.diceOf(id), game.seen(id).mine)
            }
            assertEquals(count * 5, game.seen("p0").total)
            assertEquals("p0", game.currentPlayer)
        }
        assertTrue(runCatching { game(1, 1) }.isFailure)
        assertTrue(runCatching { game(9, 1) }.isFailure)
        assertEquals(game(4, 9).view("p3"), game(4, 9).view("p3"))
    }

    @Test fun `dice each follows the lobby setting, and Auto gives big tables fewer`() {
        val auto = mapOf(2 to 5, 3 to 5, 4 to 4, 5 to 4, 6 to 3, 7 to 3, 8 to 3)
        for ((count, expected) in auto) {
            val game = LiarsDice.start(ids(count), Random(count), 0) as DiceState
            assertTrue(ids(count).all { game.diceOf(it).size == expected })
            assertEquals(count * expected, game.seen("p0").total)
        }
        assertEquals("Auto is the default", 0, LiarsDice.defaultOption)
        assertEquals(4, (LiarsDice.start(ids(4), Random(1)) as DiceState).diceOf("p0").size)
        for ((option, dice) in listOf(1 to 3, 2 to 4, 3 to 5)) {
            val game = LiarsDice.start(ids(7), Random(2), option) as DiceState
            assertTrue(ids(7).all { game.diceOf(it).size == dice })
        }
    }

    @Test fun `every game with three dice each still ends with one winner`() {
        for (count in 2..8) for (seed in 1..30) {
            val game = DiceState(ids(count), Random(seed), startDice = 3)
            var moves = 0
            while (!game.over && moves++ < 1000) {
                val me = game.currentPlayer
                val v = game.seen(me)
                // Raise once, then call: every round ends quickly.
                if (v.bid == null) assertTrue(game.move(me, "B:1:2")) else assertTrue(game.move(me, "L"))
            }
            assertTrue("players=$count seed=$seed", game.over)
        }
    }

    @Test fun `bids must go up and stay possible`() {
        val game = game(3, 1)
        assertFalse("nothing to call yet", game.move("p0", "L"))
        assertFalse("not their turn", game.move("p1", "B:1:2"))
        for (bad in listOf("B:0:3", "B:16:3", "B:2:0", "B:2:7", "B:2", "B:x:2", "B:2:3:4", "", "Z")) assertFalse(bad, game.move("p0", bad))
        assertTrue(game.move("p0", "B:2:3"))
        assertEquals("p1", game.currentPlayer)
        for (low in listOf("B:2:3", "B:2:2", "B:1:6")) assertFalse(low, game.move("p1", low))
        assertTrue("same count, higher face", game.move("p1", "B:2:4"))
        assertTrue("more dice, any face", game.move("p2", "B:3:1"))
        assertEquals(Bid(3, 1, "p2"), game.seen("p0").bid)
        assertEquals("p0", game.currentPlayer)
    }

    @Test fun `calling liar shows the dice and the wrong player loses one`() {
        for (seed in 1..40) {
            val game = game(3, seed)
            val all = ids(3).associateWith { game.diceOf(it) }
            val threes = all.values.sumOf { d -> d.count { it == 3 } }
            assertTrue(game.move("p0", "B:4:3"))
            assertTrue(game.move("p1", "L"))
            val loser = if (threes >= 4) "p1" else "p0"
            val reveal = game.seen("p2").reveal!!
            assertEquals(Reveal(Bid(4, 3, "p0"), "p1", loser, threes, ids(3).map { it to all.getValue(it) }), reveal)
            assertEquals(4, game.countOf(loser))
            assertEquals(14, game.seen("p0").total)
            assertEquals("the loser starts the next round", loser, game.currentPlayer)
            assertNull(game.seen("p0").bid)
            assertEquals(4, game.diceOf(loser).size)
        }
    }

    @Test fun `every game ends with one player left for every number of players`() {
        for (count in 2..8) for (seed in 1..60) {
            val game = game(count, seed)
            var steps = 0
            while (!game.over) {
                val who = game.currentPlayer
                assertTrue(game.countOf(who) > 0)
                assertTrue(game.move(who, Bots.dice(game.view(who), who)!!))
                check(++steps < 5000)
            }
            val view = game.seen("p0")
            assertNotNull(view.winner)
            assertEquals(listOf(view.winner), view.players.filter { it.second > 0 }.map { it.first })
            ids(count).forEach { assertFalse(game.move(it, "B:1:1")); assertFalse(game.move(it, "L")) }
        }
    }

    @Test fun `a phone is told its own dice and public facts only`() {
        for (count in 2..8) {
            val game = game(count, 3)
            var steps = 0
            while (!game.over && steps++ < 400) {
                for (id in ids(count)) {
                    val text = game.view(id)
                    val view = DiceView.decode(text)!!
                    assertEquals(game.diceOf(id), view.mine)
                    // Everything except "mine" is identical on every phone, so it holds no private dice.
                    assertEquals(view.copy(mine = emptyList()), DiceView.decode(game.view(ids(count).first { it != id }))!!.copy(mine = emptyList()))
                    assertEquals(view.encode(), text)
                    if (view.reveal == null) {
                        // Before any reveal, the only dice in the message are this player's own.
                        assertEquals(view.mine.joinToString("."), text.split(';')[3])
                        assertEquals("", text.split(';')[4])
                    }
                }
                val who = game.currentPlayer
                game.move(who, Bots.dice(game.view(who), who)!!)
            }
        }
    }

    @Test fun `removing a player rerolls the round and keeps the game going`() {
        val game = game(4, 6)
        assertTrue(game.move("p0", "B:2:2"))
        assertTrue(game.remove("p1"))
        assertEquals("p2", game.currentPlayer)
        assertNull("the old bid counted dice that are gone", game.seen("p0").bid)
        assertEquals(15, game.seen("p0").total)
        assertTrue(game.seen("p1").mine.isEmpty())
        assertFalse(game.move("p1", "B:1:1"))
        assertTrue(game.remove("p3"))
        assertFalse("one player cannot carry on alone", game.remove("p2"))
    }

    @Test fun `unreadable views decode to nothing`() {
        listOf("", "x", "p0=5;p0;;1.2;;;", "p0=5;p0;1,2;1.2;;", "p0=5;p0;;1.7;;", "p0=5;p0;;;1,2,p0,p1/p0=1;")
            .forEach { assertNull(it, DiceView.decode(it)) }
    }
}
