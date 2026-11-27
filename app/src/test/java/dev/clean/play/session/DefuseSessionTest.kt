package dev.clean.play.session

import dev.clean.play.game.Bots
import dev.clean.play.game.Defuse
import dev.clean.play.game.DefuseView
import dev.clean.play.game.DefuseView.Phase
import dev.clean.play.net.LocalNetwork
import dev.clean.play.session.ClientSession.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Whole Defuse missions between a host and simulated phones, over the same messages real phones use. */
class DefuseSessionTest {
    private val net = LocalNetwork(record = true, pages = true) // Defuse is page-only: these players stand in for browsers
    private val host = HostSession(net.host, "Hana", Random(21)).also { it.start() }
    private val clients = mutableListOf<ClientSession>()
    private val radios = mutableListOf<LocalNetwork.Client>()

    private fun table(others: Int, option: Int = 1) {
        host.selectGame(Defuse.id)
        host.selectOption(option)
        repeat(others) {
            val radio = net.newClient()
            val session = ClientSession(radio, "P${it + 1}", "key-$it")
            session.start()
            session.join(session.hosts.single().id, host.joinCode)
            session.setReady(true)
            clients += session
            radios += radio
        }
        assertTrue(host.startProblem, host.startGame())
    }

    private fun texts(): Map<String, String> =
        mapOf("p0" to host.gameView!!) + clients.filter { it.gameView != null }.associate { it.myId!! to it.gameView!! }

    private fun viewOf(id: String) = DefuseView.decode(texts().getValue(id))!!
    private fun send(id: String, move: String) = if (id == "p0") host.move(move) else clients.first { it.myId == id }.move(move)

    /** The phones talk it through (pooling only their own views) and play correct moves. */
    private fun play(maxMoves: Int = 500) {
        repeat(maxMoves) {
            val (id, move) = Bots.DefuseTable(texts()).next() ?: return
            send(id, move)
        }
    }

    /** Every game message the host ever sent to client [index]. */
    private fun sentTo(index: Int): List<DefuseView> =
        net.sentToPeer.getValue(radios[index].peerId!!).mapNotNull { Codec.decode(it) as? Message.Game }.map { DefuseView.decode(it.view)!! }

    @Test fun `difficulty is picked in the lobby and reaches every phone`() {
        host.selectGame(Defuse.id)
        assertEquals("Normal by default", 1, host.option)
        table(others = 2, option = 2)
        assertTrue(clients.all { it.lobbyOption == 2 && it.lobbyGame == Defuse.id })
        assertTrue(texts().values.all { DefuseView.decode(it)!!.option == 2 })
        assertEquals(240_000L, viewOf("p1").leftMs)
        host.selectOption(0)
        assertEquals("not while a mission is running", 2, host.option)
        host.endGame()
        host.selectOption(7)
        assertEquals(2, host.option)
        host.selectGame("eights")
        assertEquals("other games have no setting", 0, host.option)
        host.selectOption(1)
        assertEquals(0, host.option)
        assertTrue(clients.all { it.lobbyOption == 0 })
    }

    @Test fun `eight phones defuse the device, see the result, and play again with a fresh shuffle`() {
        table(others = 7)
        val first = texts()
        host.tick(120_000)   // the surprise arrives on the way
        play()
        assertTrue(host.gameOver)
        val ends = texts().values.map { DefuseView.decode(it)!! }
        assertEquals(8, ends.size)
        assertTrue("every phone sees the same result", ends.all { it.phase == Phase.WON && it.mistakes == 0 && it.leftMs == ends[0].leftMs })

        assertNull("play again needs no ready switches", host.startProblem)
        assertTrue(host.startGame())
        assertFalse(host.gameOver)
        assertTrue(texts().values.all { DefuseView.decode(it)!!.phase == Phase.PLAY })
        assertTrue("a different mission", texts().entries.none { first[it.key] == it.value })
        play()
        assertEquals(Phase.WON, viewOf("p3").phase)
    }

    @Test fun `no phone is ever sent its own rules, anyone else's panel, or a rule another phone holds`() {
        for (others in listOf(1, 3, 7)) {
            val test = DefuseSessionTest()
            test.table(others)
            test.host.tick(100_000)
            test.play()
            assertTrue(test.host.gameOver)
            val all = test.clients.indices.associate { test.clients[it].myId!! to test.sentTo(it) }
            all.forEach { (id, views) ->
                assertTrue("$id was sent a rule for its own panel", views.none { v -> v.lines.any { it.owner == id } })
                assertTrue("$id's panel is always the same one", views.map { it.panel!!.kind to it.panel!!.row + it.panel!!.grid }.toSet().size == 1)
                assertTrue("only one lamp, its own", views.map { it.lamp }.toSet().size == 1)
            }
            // A rule line is on one phone only, for the whole game: nobody else is sent it.
            val heldBy = all.mapValues { (_, views) -> views.flatMap { v -> v.lines.map { it.owner to it.number } }.toSet() } +
                ("p0" to DefuseView.decode(test.host.gameView!!)!!.lines.map { it.owner to it.number }.toSet())
            val seen = mutableSetOf<Pair<String, Int>>()
            heldBy.values.forEach { lines -> lines.forEach { assertTrue("rule $it is on two phones", seen.add(it)) } }
            // And nobody holds a whole serial code.
            assertTrue(all.values.all { views -> views.flatMap { it.serial }.toSet().size <= 1 })
        }
    }

    @Test fun `a move only ever changes the mover's own panel`() {
        table(others = 3)
        repeat(500) {
            val before = texts().mapValues { DefuseView.decode(it.value)!!.panel }
            val (id, move) = Bots.DefuseTable(texts()).next() ?: return
            send(id, move)
            texts().filterKeys { it != id }.forEach { (other, text) -> assertEquals(before[other], DefuseView.decode(text)!!.panel) }
        }
    }

    @Test fun `moves are checked by the host and a third mistake ends the mission for everyone`() {
        table(others = 2)
        val before = texts()
        clients[0].move("nonsense")
        clients[0].move("K")
        radios[0].sendRaw(Codec.encode(Message.Game(Defuse.id, "fake view")))
        assertEquals(before, texts())

        // p1 keeps doing something that is allowed but wrong.
        val panel = viewOf("p1").panel!!
        val answer = Bots.DefuseTable(texts()).answer("p1")
        val wrong = when (panel.kind.code) {
            'W' -> "C" + panel.row.indices.first { it != answer[0].digitToInt() }
            'S' -> "L"
            else -> "P" + panel.grid.first { it.code != answer[0] }.code
        }
        repeat(3) { clients[0].move(wrong) }
        assertTrue(host.gameOver)
        assertTrue(texts().values.all { DefuseView.decode(it)!!.phase == Phase.LOST_MISTAKES })
        assertNull(host.startProblem)
    }

    @Test fun `the host keeps the clock and time running out ends the mission on every phone`() {
        table(others = 2)
        val sentBefore = sentTo(0).size
        host.tick(60_000)
        assertEquals("phones count down by themselves between messages", sentBefore, sentTo(0).size)
        play(maxMoves = 2)
        assertEquals(240_000L, viewOf("p2").leftMs)
        host.tick(239_000)
        assertFalse(host.gameOver)
        host.tick(1_000)
        assertTrue(host.gameOver)
        assertTrue(texts().values.all { DefuseView.decode(it)!!.phase == Phase.LOST_TIME })
        val after = texts()
        send("p1", "L")
        host.tick(5_000)
        assertEquals(after, texts())
        assertTrue("play again works after losing", host.startGame())
        assertEquals(300_000L, viewOf("p1").leftMs)
    }

    @Test fun `a dropped player stops the clock and gets the same panel and rules back`() {
        table(others = 3)
        host.tick(30_000)
        play(maxMoves = 3)
        val mine = viewOf("p1")
        radios[0].dropConnection()
        assertTrue(host.paused)
        assertNull(clients[0].gameView)
        assertEquals("the others are told the time at which the clock stopped", 270_000L, viewOf("p2").leftMs)

        // Time does not pass and nobody can move while paused.
        val before = texts()
        host.tick(400_000)
        Bots.DefuseTable(texts() + ("p1" to mine.encode())).next()!!.let { (id, move) -> if (id != "p1") send(id, move) }
        send("p0", "K")
        assertEquals(before, texts())
        assertFalse(host.gameOver)

        clients[0].searchAgain()
        clients[0].join(clients[0].hosts.single().id)
        assertEquals(Status.IN_LOBBY, clients[0].status)
        assertFalse(host.paused)
        assertEquals(mine, viewOf("p1"))
        host.tick(10_000)
        play()
        assertEquals(Phase.WON, viewOf("p1").phase)
        assertEquals(260_000L, viewOf("p0").leftMs)
    }

    @Test fun `the host carries on without a dropped player and the rest still win`() {
        for (others in 2..7) {
            val test = DefuseSessionTest()
            test.table(others)
            test.host.tick(150_000)
            test.play(maxMoves = 4)
            test.radios[1].dropConnection()
            assertTrue(test.host.paused)
            test.host.remove("p2")
            assertFalse(test.host.paused)
            assertNotNull(test.host.gameView)
            assertTrue(test.texts().values.all { text -> DefuseView.decode(text)!!.seats.none { it.id == "p2" } })
            assertEquals(others, test.texts().size)
            test.play()
            assertTrue("$others others", test.host.gameOver)
            assertTrue(test.texts().values.all { DefuseView.decode(it)!!.phase == Phase.WON })
        }
    }

    @Test fun `carrying on without the only other player ends the mission`() {
        table(others = 1)
        radios[0].dropConnection()
        host.remove("p1")
        assertNull(host.gameView)
        assertEquals(1, host.players.size)
        host.tick(1_000)   // harmless with no game
    }

    @Test fun `the older games ignore the clock`() {
        host.selectGame("dice")
        repeat(2) {
            val radio = net.newClient()
            ClientSession(radio, "D$it", "k$it").also { s -> s.start(); s.join(s.hosts.single().id, host.joinCode); s.setReady(true); clients += s }
        }
        assertTrue(host.startGame())
        val before = host.gameView
        host.tick(10_000_000)
        assertEquals(before, host.gameView)
        assertFalse(host.gameOver)
    }
}
