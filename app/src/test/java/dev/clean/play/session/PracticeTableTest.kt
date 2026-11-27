package dev.clean.play.session

import dev.clean.play.game.CrazyEights
import dev.clean.play.game.Defuse
import dev.clean.play.game.EightsView
import dev.clean.play.game.LiarsDice
import dev.clean.play.session.ClientSession.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The one-phone practice table: real sessions over the in-memory network. */
class PracticeTableTest {
    @Test fun `every seat is filled, ready and can start any game the app draws`() {
        for (players in 2..8) {
            val table = PracticeTable("Hana", players, Random(players))
            assertEquals(players, table.seats)
            assertEquals(players, table.host.players.size)
            assertTrue(table.clients.all { it.status == Status.IN_LOBBY })
            assertEquals(listOf("Hana") + (2..players).map { "Player $it" }, table.host.players.map { it.name })
            // Page-only games (Defuse since D-045) need real browsers; the table has none.
            table.host.selectGame(Defuse.id)
            assertNotNull(table.host.startProblem)
            table.host.selectGame(LiarsDice.id)
            assertNull(table.host.startProblem)
            assertTrue(table.host.startGame())
            assertTrue(table.clients.all { it.gameView != null })
        }
    }

    @Test fun `each seat still gets only its own view`() {
        val table = PracticeTable("Hana", 4, Random(1))
        table.host.selectGame(CrazyEights.id)
        assertTrue(table.host.startGame())
        val hands = (listOf(table.host.gameView!!) + table.clients.map { it.gameView!! }).map { EightsView.decode(it)!!.hand }
        assertEquals("four different hands", 20, hands.flatten().toSet().size)
        assertNull(table.client(0))
        assertEquals(table.clients[2], table.client(3))
        assertNull(table.client(4))
    }

    @Test fun `a seat can be dropped and brought back the way a real phone would`() {
        val table = PracticeTable("Hana", 3, Random(5))
        table.host.selectGame(LiarsDice.id)
        table.host.startGame()
        val before = table.clients[0].gameView
        table.drop(1)
        assertTrue(table.host.paused)
        assertEquals(Status.LOST, table.clients[0].status)
        table.clients[0].searchAgain()
        table.clients[0].join(table.clients[0].hosts.single().id)
        assertFalse(table.host.paused)
        assertEquals(before, table.clients[0].gameView)
        table.drop(0)    // the host's seat has no connection to drop
        table.drop(9)
        assertFalse(table.host.paused)
    }

    @Test fun `closing the table disconnects everyone`() {
        val table = PracticeTable("Hana", 3, Random(7))
        table.close()
        assertTrue(table.host.players.drop(1).none { it.connected })
    }
}
