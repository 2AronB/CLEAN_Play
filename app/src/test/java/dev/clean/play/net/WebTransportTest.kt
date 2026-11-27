package dev.clean.play.net

import dev.clean.play.game.Bots
import dev.clean.play.game.CrazyEights
import dev.clean.play.game.Defuse
import dev.clean.play.game.DefuseView
import dev.clean.play.game.DiceView
import dev.clean.play.game.LiarsDice
import org.junit.Assert.assertFalse
import dev.clean.play.game.ImpostorView
import dev.clean.play.game.Impostor
import dev.clean.play.session.Codec
import dev.clean.play.session.HostSession
import dev.clean.play.session.Message
import dev.clean.play.session.PROTOCOL_VERSION
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.net.Socket
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random

/**
 * The web server for browser players (D-041), over real sockets on this computer. A tiny
 * WebSocket client stands in for Safari. The session runs on one thread, as in the app.
 */
class WebTransportTest {
    private val main = Executors.newSingleThreadExecutor()
    private val page = "<!doctype html><title>CLEAN Play</title>".toByteArray()
    private lateinit var web: WebHostTransport
    private lateinit var host: HostSession
    private val open = mutableListOf<Closeable>()

    private fun <T> onMain(block: () -> T): T = main.submit(Callable { block() }).get()

    private fun startHost(port: Int = 0, code: String? = null, games: Set<String> = setOf(LiarsDice.id, Impostor.id)): Int {
        web = WebHostTransport(page, post = { main.execute(it) }, games = games, preferredPort = port)
        onMain {
            host = HostSession(CombinedHostTransport(listOf(web)), "Ana", Random(7), code = code)
            host.start()
        }
        eventually { web.status is WebHostTransport.Status.Running }
        return (web.status as WebHostTransport.Status.Running).port
    }

    @After
    fun tearDown() {
        open.forEach { runCatching { it.close() } }
        if (::host.isInitialized) onMain { host.close() }
        main.shutdownNow()
    }

    @Test
    fun handshakeAnswerMatchesTheStandardsExample() {
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", WebHostTransport.acceptKey("dGhlIHNhbXBsZSBub25jZQ=="))
    }

    @Test
    fun servesThePageAndNothingElse() {
        val port = startHost()
        val response = get(port, "/")
        assertTrue(response, response.startsWith("HTTP/1.1 200"))
        assertTrue(response.contains("Content-Security-Policy: default-src 'none'"))
        assertTrue(response.endsWith("<!doctype html><title>CLEAN Play</title>"))
        assertTrue(get(port, "/#1234").startsWith("HTTP/1.1 200"))
        assertTrue(get(port, "/secrets").startsWith("HTTP/1.1 404"))
    }

    @Test
    fun aWebSocketFromAnotherSiteIsRefused() {
        val port = startHost()
        val browser = TestBrowser(port, origin = "http://evil.example")
        assertTrue(browser.status.startsWith("HTTP/1.1 403"))
    }

    @Test
    fun aBrowserJoinsReadiesAndPlaysLiarsDice() {
        val port = startHost()
        val code = onMain { host.joinCode }
        val browser = TestBrowser(port)
        assertTrue(browser.status, browser.status.startsWith("HTTP/1.1 101"))
        browser.send(Message.Hello(PROTOCOL_VERSION, "browser-key-1", "Bea", code))
        assertEquals(Message.Welcome("p1"), browser.next())
        assertEquals(listOf("Ana", "Bea"), (browser.next() as Message.Lobby).players.map { it.name })

        onMain { host.selectGame(LiarsDice.id) }
        browser.next() // lobby with the new game
        browser.send(Message.SetReady(true))
        eventually { onMain { host.players.last().ready } }
        assertTrue(onMain { host.startGame() })

        val game = browser.nextOf<Message.Game>()
        assertEquals(LiarsDice.id, game.game)
        val view = DiceView.decode(game.view)!!
        assertEquals(5, view.mine.size)
        assertEquals("p0", view.turn)

        onMain { host.move("B:2:3") }
        browser.nextOf<Message.Game>()
        browser.send(Message.Move("B:3:3"))
        val after = DiceView.decode(browser.nextOf<Message.Game>().view)!!
        assertEquals(3, after.bid?.count)
        assertEquals("p1", after.bid?.by)
    }

    @Test
    fun aBrowserPlayerCannotBeDealtIntoAGameThePageCannotDraw() {
        val port = startHost()
        val code = onMain { host.joinCode }
        val browser = TestBrowser(port)
        browser.send(Message.Hello(PROTOCOL_VERSION, "browser-key-2", "Bea", code))
        browser.nextOf<Message.Welcome>()
        browser.send(Message.SetReady(true))
        eventually { onMain { host.players.last().ready } }
        onMain { host.selectGame(CrazyEights.id) }
        assertEquals("Bea plays in a browser, which can't show Crazy Eights yet.", onMain { host.startProblem })
        onMain { host.selectGame(LiarsDice.id) }
        assertNull(onMain { host.startProblem })
    }

    @Test
    fun aDroppedBrowserPausesTheGameAndGetsItsSeatBack() {
        val port = startHost()
        val code = onMain { host.joinCode }
        val first = TestBrowser(port)
        first.send(Message.Hello(PROTOCOL_VERSION, "browser-key-3", "Bea", code))
        first.nextOf<Message.Welcome>()
        first.send(Message.SetReady(true))
        eventually { onMain { host.players.last().ready } }
        onMain { host.selectGame(LiarsDice.id); host.startGame() }
        val mine = DiceView.decode(first.nextOf<Message.Game>().view)!!.mine

        first.close() // the phone locked, or Safari was closed
        eventually { onMain { host.paused } }

        // Same browser key, no code needed: same seat, same dice.
        val again = TestBrowser(port)
        again.send(Message.Hello(PROTOCOL_VERSION, "browser-key-3", "Bea", ""))
        assertEquals(Message.Welcome("p1"), again.next())
        assertEquals(mine, DiceView.decode(again.nextOf<Message.Game>().view)!!.mine)
        eventually { onMain { !host.paused } }
    }

    @Test
    fun anUnmaskedFrameEndsTheConnection() {
        val port = startHost()
        val browser = TestBrowser(port)
        browser.raw(WebHostTransport.frame(WebHostTransport.OP_TEXT, "E".toByteArray()))
        // The host hangs up: the stream ends, or the connection is reset.
        assertNull(runCatching { browser.nextFrame() }.getOrNull())
    }

    @Test
    fun malformedRequestsAndFramesAreRejected() {
        assertNull(WebHostTransport.readRequest(ByteArrayInputStream("nonsense\r\n\r\n".toByteArray())))
        val huge = byteArrayOf(0x81.toByte(), (0x80 or 127).toByte(), 0, 0, 0, 0, 0, 1, 0, 0)
        val error = runCatching { WebHostTransport.readFrame(ByteArrayInputStream(huge)) }.exceptionOrNull()
        assertNotNull(error)
    }

    @Test
    fun stoppingClosesBrowsersWithoutReportingThemAsDropped() {
        val port = startHost()
        val code = onMain { host.joinCode }
        val browser = TestBrowser(port)
        browser.send(Message.Hello(PROTOCOL_VERSION, "browser-key-4", "Bea", code))
        browser.nextOf<Message.Welcome>()
        onMain { host.close() }
        // The server says goodbye with a close frame, then the connection ends.
        var frame = browser.nextFrame()
        while (frame != null && frame.first != WebHostTransport.OP_CLOSE) frame = browser.nextFrame()
        assertEquals(WebHostTransport.OP_CLOSE, frame?.first)
    }

    @Test
    fun aNewGameOnTheKeptPortAndCodeTakesTheBrowserBack() {
        val port = startHost()
        val code = onMain { host.joinCode }
        TestBrowser(port).use { first ->
            first.send(Message.Hello(PROTOCOL_VERSION, "browser-key-5", "Bea", code))
            first.nextOf<Message.Welcome>()
            onMain { host.close() }
        }
        // The host starts a new game; the page's next retry sends the same Hello.
        assertEquals(port, startHost(port, code))
        assertEquals(code, onMain { host.joinCode })
        val again = TestBrowser(port)
        again.send(Message.Hello(PROTOCOL_VERSION, "browser-key-5", "Bea", code))
        assertEquals(Message.Welcome("p1"), again.next())
        assertEquals(listOf("Ana", "Bea"), (again.next() as Message.Lobby).players.map { it.name })
    }

    @Test
    fun aKeptCodeThatIsNotFourDigitsIsReplaced() {
        startHost(code = "12a4")
        val code = onMain { host.joinCode }
        assertTrue(code, code != "12a4" && code.length == 4 && code.all { it.isDigit() })
    }

    @Test
    fun theHostsOwnPagePlaysTheHostSeatInAPageOnlyGame() {
        val port = startHost()
        val code = onMain { host.joinCode }
        val key = onMain { host.hostKey }
        val page = TestBrowser(port)
        page.send(Message.Hello(PROTOCOL_VERSION, key, "anything", "0000"))
        assertEquals("the host's key gets the host's seat, without the code", Message.Welcome(HostSession.HOST_ID), page.next())
        val guests = List(2) { i ->
            TestBrowser(port).also {
                it.send(Message.Hello(PROTOCOL_VERSION, "guest-key-$i", "Guest $i", code))
                it.nextOf<Message.Welcome>()
                it.send(Message.SetReady(true))
            }
        }
        eventually { onMain { host.players.size == 3 && host.players.drop(1).all { it.ready } } }
        onMain { host.selectGame(Impostor.id) }
        assertTrue(onMain { host.startProblem }.toString(), onMain { host.startGame() })
        val view = ImpostorView.decode(page.nextOf<Message.Game>().view)!!
        assertEquals(3, view.order.size)
        page.send(Message.Move("R:1"))
        eventually { HostSession.HOST_ID in ImpostorView.decode(onMain { host.gameView }!!)!!.ready }
        guests.forEach { it.close() }
    }

    @Test
    fun aWholeDefuseMissionIsPlayedInBrowsersOverRealSockets() {
        // D-045: the host's own page plus two guests, every move and view over the WebSocket.
        val port = startHost(games = setOf(Defuse.id))
        val code = onMain { host.joinCode }
        val seats = listOf(HostSession.HOST_ID to TestBrowser(port).also { it.send(Message.Hello(PROTOCOL_VERSION, onMain { host.hostKey }, "Ana", "0000")) }) +
            List(2) { i ->
                val b = TestBrowser(port)
                b.send(Message.Hello(PROTOCOL_VERSION, "defuse-key-$i", "Guest $i", code))
                (b.nextOf<Message.Welcome>().playerId) to b
            }
        seats.drop(1).forEach { it.second.send(Message.SetReady(true)) }
        eventually { onMain { host.players.size == 3 && host.players.drop(1).all { it.ready } } }
        onMain { host.selectGame(Defuse.id) }
        assertTrue(onMain { host.startProblem }.toString(), onMain { host.startGame() })

        // Each browser keeps the last view it was sent, as the page does.
        val latest = java.util.concurrent.ConcurrentHashMap<String, String>()
        val counts = java.util.concurrent.ConcurrentHashMap<String, Int>()
        val readers = Executors.newFixedThreadPool(seats.size)
        seats.forEach { (id, browser) ->
            readers.execute {
                while (true) {
                    val m = runCatching { browser.next() }.getOrNull() ?: break
                    if (m is Message.Game) { latest[id] = m.view; counts.merge(id, 1, Int::plus) }
                }
            }
        }
        try {
            eventually { latest.size == 3 }
            seats.forEach { (id, _) ->
                val view = DefuseView.decode(latest.getValue(id))!!
                assertTrue("a phone is never sent rules for its own panel", view.lines.none { it.owner == id })
            }
            repeat(200) {
                val (id, move) = Bots.DefuseTable(latest.toMap()).next() ?: return@repeat
                val before = counts.toMap()
                seats.first { it.first == id }.second.send(Message.Move(move))
                eventually { seats.all { (seat, _) -> (counts[seat] ?: 0) > (before[seat] ?: 0) } }
            }
            assertEquals(DefuseView.Phase.WON, DefuseView.decode(latest.getValue(seats[1].first))!!.phase)
        } finally {
            seats.forEach { it.second.close() }
            readers.shutdownNow()
        }
    }

    @Test
    fun aPageOnlyGameCannotBeDealtToAPhoneThatJoinedWithTheApp() {
        // Any transport other than the web page says no to page-only games.
        val app = object : HostTransport {
            override fun start(hostName: String, listener: HostListener) {}
            override fun send(peerId: String, bytes: ByteArray) {}
            override fun disconnect(peerId: String) {}
            override fun stop() {}
        }
        assertFalse(app.supports("nearby-1", Impostor.id))
        assertFalse(app.supports("nearby-1", Defuse.id))
        assertTrue(app.supports("nearby-1", LiarsDice.id))
    }

    // ---- helpers ----

    private fun eventually(check: () -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!check()) {
            if (System.currentTimeMillis() > until) throw AssertionError("timed out")
            Thread.sleep(10)
        }
    }

    private fun get(port: Int, path: String): String = Socket("127.0.0.1", port).use { s ->
        s.soTimeout = 5_000
        s.getOutputStream().write("GET $path HTTP/1.1\r\nHost: 127.0.0.1:$port\r\n\r\n".toByteArray())
        String(s.getInputStream().readBytes())
    }

    /** Just enough of a browser's WebSocket to talk to the host. */
    private inner class TestBrowser(port: Int, origin: String = "http://127.0.0.1:$port") : Closeable {
        private val socket = Socket("127.0.0.1", port).apply { soTimeout = 5_000 }
        private val input = socket.getInputStream()
        private val output = socket.getOutputStream()
        val status: String
        private val random = SecureRandom()

        init {
            open += this
            val key = Base64.getEncoder().encodeToString(ByteArray(16).also { random.nextBytes(it) })
            output.write(
                ("GET /ws HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                    "Sec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\nOrigin: $origin\r\n\r\n").toByteArray(),
            )
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) { val b = input.read(); if (b < 0) break; head.append(b.toChar()) }
            status = head.toString()
            if (status.startsWith("HTTP/1.1 101")) assertTrue(status.contains("Sec-WebSocket-Accept: ${WebHostTransport.acceptKey(key)}"))
        }

        fun send(message: Message) {
            val payload = Codec.encode(message)
            val mask = ByteArray(4).also { random.nextBytes(it) }
            val head = if (payload.size < 126) byteArrayOf(0x81.toByte(), (0x80 or payload.size).toByte())
            else byteArrayOf(0x81.toByte(), (0x80 or 126).toByte(), (payload.size shr 8).toByte(), payload.size.toByte())
            raw(head + mask + ByteArray(payload.size) { (payload[it].toInt() xor mask[it % 4].toInt()).toByte() })
        }

        fun raw(bytes: ByteArray) { output.write(bytes); output.flush() }

        /** Next frame from the host (never masked); null when the connection ends. */
        fun nextFrame(): Pair<Int, ByteArray>? {
            val b0 = input.read()
            if (b0 < 0) return null
            var size = input.read() and 0x7F
            if (size == 126) size = (input.read() shl 8) or input.read()
            val payload = input.readNBytes(size)
            return (b0 and 0x0F) to payload
        }

        /** Next game message, skipping pings. */
        fun next(): Message? {
            while (true) {
                val (op, payload) = nextFrame() ?: return null
                if (op == WebHostTransport.OP_TEXT) return Codec.decode(payload)
            }
        }

        inline fun <reified T : Message> nextOf(): T {
            while (true) { val m = next() ?: throw AssertionError("connection ended"); if (m is T) return m }
        }

        override fun close() = socket.close()
    }
}
