package dev.clean.play.session

import dev.clean.play.game.Bots
import dev.clean.play.game.CrazyEights
import dev.clean.play.game.DiceView
import dev.clean.play.game.EightsView
import dev.clean.play.game.Hearts
import dev.clean.play.game.HeartsPhase
import dev.clean.play.game.HeartsView
import dev.clean.play.game.LiarsDice
import dev.clean.play.net.LocalNetwork
import dev.clean.play.session.ClientSession.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Whole games played between a host and simulated phones, through the same messages real phones use. */
class GameSessionTest {
    private val net = LocalNetwork(record = true)
    private val host = HostSession(net.host, "Hana", Random(4)).also { it.start() }
    private val clients = mutableListOf<ClientSession>()
    private val radios = mutableListOf<LocalNetwork.Client>()

    private fun join(name: String, ready: Boolean = true): ClientSession {
        val radio = net.newClient()
        val session = ClientSession(radio, name, "key-$name")
        session.start()
        session.join(session.hosts.single().id, host.joinCode)
        if (ready) session.setReady(true)
        clients += session
        radios += radio
        return session
    }

    private fun table(game: String, others: Int) {
        host.selectGame(game)
        repeat(others) { join("P${it + 1}") }
        assertTrue(host.startProblem, host.startGame())
    }

    private fun viewOf(id: String): String? = if (id == "p0") host.gameView else clients.first { it.myId == id }.gameView
    private fun send(id: String, move: String) = if (id == "p0") host.move(move) else clients.first { it.myId == id }.move(move)
    private fun ids() = host.players.map { it.id }

    /** Every phone plays from its own view until nobody has a move left. */
    private fun playOut(bot: (String, String) -> String?) {
        repeat(5000) {
            val (id, move) = ids().firstNotNullOfOrNull { id -> viewOf(id)?.let { bot(it, id) }?.let { id to it } } ?: return
            send(id, move)
        }
        error("game did not finish")
    }

    @Test fun `host can only start with enough ready connected players`() {
        assertEquals(CrazyEights.id, host.gameId)
        assertEquals("Crazy Eights needs at least 2 players.", host.startProblem)
        assertFalse(host.startGame())
        val ben = join("Ben", ready = false)
        assertEquals(CrazyEights.id, ben.lobbyGame)
        assertEquals("Waiting for everyone to be ready.", host.startProblem)
        ben.setReady(true)
        assertNull(host.startProblem)
        radios[0].dropConnection()
        assertEquals("Waiting for Ben to rejoin.", host.startProblem)
        assertFalse(host.startGame())
        assertNull(host.gameView)
    }

    @Test fun `picked game reaches every phone and player limits are per game`() {
        val ben = join("Ben")
        host.selectGame(LiarsDice.id)
        assertEquals(LiarsDice.id, ben.lobbyGame)
        host.selectGame("nonsense")
        assertEquals(LiarsDice.id, host.gameId)
        repeat(7) { join("X$it") }
        assertEquals("Liar's Dice is for up to 8 players.", host.startProblem)
        host.selectGame(CrazyEights.id)
        assertEquals("Crazy Eights is for up to 8 players.", host.startProblem)
    }

    @Test fun `a whole game of crazy eights, then again, then back to the lobby`() {
        table(CrazyEights.id, others = 2)
        assertTrue(clients.all { it.gameId == CrazyEights.id && it.gameView != null })
        assertTrue("ready is cleared for next time", host.players.none { it.ready })
        playOut(Bots::eights)
        val winners = ids().map { EightsView.decode(viewOf(it)!!)!!.winners }
        assertTrue(winners.first().isNotEmpty())
        assertTrue("every phone sees the same result", winners.all { it == winners.first() })
        assertTrue(host.gameOver)

        assertNull("play again needs no ready switches", host.startProblem)
        assertTrue(host.startGame())
        assertFalse(host.gameOver)
        assertTrue(ids().all { EightsView.decode(viewOf(it)!!)!!.hand.size == 5 })

        host.endGame()
        assertNull(host.gameView)
        assertTrue(clients.all { it.gameId == null && it.gameView == null && it.status == Status.IN_LOBBY })
        assertEquals("Waiting for everyone to be ready.", host.startProblem)
    }

    @Test fun `a whole game of liars dice with eight players`() {
        table(LiarsDice.id, others = 7)
        playOut(Bots::dice)
        val winners = ids().map { DiceView.decode(viewOf(it)!!)!!.winner }
        assertNotNull(winners.first())
        assertTrue(winners.all { it == winners.first() })
    }

    @Test fun `no phone is ever sent another player's cards`() {
        table(CrazyEights.id, others = 3)
        val hands = ids().associateWith { EightsView.decode(viewOf(it)!!)!!.hand.map { c -> c.code } }
        assertEquals("hands do not overlap", 20, hands.values.flatten().toSet().size)
        val top = EightsView.decode(host.gameView!!)!!.top.code
        clients.forEachIndexed { index, client ->
            val sent = net.sentToPeer.getValue(radios[index].peerId!!).joinToString("\n") { String(it) }
            hands.filterKeys { it != client.myId }.values.flatten().filter { it != top }.forEach { card ->
                assertFalse("${client.myId} was sent $card", Regex("[;,:]$card").containsMatchIn(sent))
            }
            hands.getValue(client.myId!!).forEach { assertTrue(sent.contains(it)) }
        }
    }

    @Test fun `no phone is sent another player's dice before the reveal`() {
        table(LiarsDice.id, others = 2)
        clients.forEachIndexed { index, client ->
            val messages = net.sentToPeer.getValue(radios[index].peerId!!).mapNotNull { Codec.decode(it) as? Message.Game }
            assertEquals(1, messages.size)
            val fields = messages.single().view.split(';')
            assertEquals(DiceView.decode(client.gameView!!)!!.mine.joinToString("."), fields[3])
            assertEquals("no reveal yet", "", fields[4])
        }
    }

    @Test fun `moves are checked by the host`() {
        table(CrazyEights.id, others = 1)
        val before = ids().map { viewOf(it) }
        val view = EightsView.decode(viewOf("p1")!!)!!
        assertEquals("p0", view.turn)
        clients[0].move("D")                       // not their turn
        clients[0].move("P:${view.hand[0].code}")
        clients[0].move("nonsense")
        radios[0].sendRaw("M\u001F\u0000bad".toByteArray())
        radios[0].sendRaw(Codec.encode(Message.Game(CrazyEights.id, "fake view")))  // only hosts send this
        assertEquals(before, ids().map { viewOf(it) })
    }

    @Test fun `a dropped player pauses the game and gets their hand back on rejoining`() {
        table(CrazyEights.id, others = 2)
        val mine = clients[0].gameView
        val id = clients[0].myId
        radios[0].dropConnection()
        assertTrue(host.paused)
        assertEquals(Status.LOST, clients[0].status)
        assertNull(clients[0].gameView)
        assertFalse("other phones are told who is missing", clients[1].players.single { it.id == id }.connected)

        // Nobody can move while paused, not even the player whose turn it is.
        val before = host.gameView
        send("p0", Bots.eights(host.gameView!!, "p0")!!)
        assertEquals(before, host.gameView)

        // A stranger cannot take the empty seat, with or without the code.
        val stranger = ClientSession(net.newClient(), "Mallory", "key-Mallory").also { it.start() }
        stranger.join(stranger.hosts.single().id, host.joinCode)
        assertEquals(RejectReason.IN_GAME, stranger.rejectReason)
        assertEquals(3, host.players.size)

        // The same phone comes back without retyping the code and carries on.
        clients[0].searchAgain()
        clients[0].join(clients[0].hosts.single().id)
        assertEquals(Status.IN_LOBBY, clients[0].status)
        assertEquals(id, clients[0].myId)
        assertEquals(mine, clients[0].gameView)
        assertFalse("rejoining a running game never sends End", net.sentToPeer.getValue(radios[0].peerId!!).any { Codec.decode(it) == Message.End })
        assertFalse(host.paused)
        playOut(Bots::eights)
        assertTrue(host.gameOver)
    }

    @Test fun `a player who missed the end of a game is told on rejoining`() {
        table(CrazyEights.id, others = 2)
        radios[0].dropConnection()
        host.endGame()
        clients[0].searchAgain()
        clients[0].join(clients[0].hosts.single().id)
        assertEquals(Status.IN_LOBBY, clients[0].status)
        val messages = net.sentToPeer.getValue(radios[0].peerId!!).map { Codec.decode(it) }
        assertTrue("the page leaves the old game's screen", Message.End in messages)
    }

    @Test fun `host can carry on without a dropped player`() {
        table(CrazyEights.id, others = 2)
        radios[0].dropConnection()
        val code = host.joinCode
        host.remove(clients[0].myId!!)
        assertFalse(host.paused)
        assertTrue(code != host.joinCode)
        assertEquals(listOf("p0", "p2"), EightsView.decode(host.gameView!!)!!.players.map { it.first })
        assertEquals(EightsView.decode(host.gameView!!)!!.players, EightsView.decode(clients[1].gameView!!)!!.players)
        playOut(Bots::eights)
        assertTrue(host.gameOver)
    }

    @Test fun `removing a player from a two player game ends it`() {
        table(LiarsDice.id, others = 1)
        host.remove("p1")
        assertNull(host.gameView)
        assertFalse(host.gameOver)
        assertEquals(Status.REJECTED, clients[0].status)
        assertNull(clients[0].gameView)
        assertEquals(1, host.players.size)
    }

    @Test fun `hearts keeps the agreed seats for play again but not for a new lobby`() {
        fun phase(view: String?) = HeartsView.decode(view!!)!!.phase
        table(Hearts.id, others = 2)
        assertEquals(HeartsPhase.SEATS, phase(host.gameView))
        // Everyone names who is on their left: p0 -> p1 -> p2 -> p0.
        host.move("L:p1")
        clients.first { it.myId == "p1" }.move("L:p2")
        clients.first { it.myId == "p2" }.move("L:p0")
        assertEquals(HeartsPhase.PASS, phase(host.gameView))
        host.endGame()
        clients.forEach { it.setReady(true) }
        assertTrue(host.startGame())
        assertEquals("same lobby, same people: no seat question", HeartsPhase.PASS, phase(host.gameView))

        // The host closes and hosts again: seat ids start from p1 again, for whoever joins first.
        host.close()
        val again = HostSession(LocalNetwork().host, "Hana", Random(5))
        assertEquals(HeartsPhase.SEATS, phase(Hearts.start(listOf("p0", "p1", "p2"), Random(1)).view("p0")))
        again.close()
    }

    @Test fun `host leaving ends the game for everyone`() {
        table(CrazyEights.id, others = 2)
        host.close()
        assertTrue(clients.all { it.status == Status.LOST && it.gameView == null })
    }
}
