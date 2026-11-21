package dev.clean.play.net

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Players without the app (D-041): the host phone serves one web page on the local
 * network, and each browser that opens it talks to the host over a WebSocket, carrying
 * exactly the same messages a phone with the app sends over Nearby. Written with Java's
 * own network classes; no library, and nothing here ever connects out.
 *
 * Network work happens on background threads. Everything the [HostListener] is told is
 * handed to [post] first, so the session only ever runs on one thread (the main thread
 * in the app).
 */
class WebHostTransport(
    private val page: ByteArray,
    private val post: (Runnable) -> Unit,
    /** Ids of the games the page can draw. Browser players cannot be dealt into the others. */
    private val games: Set<String>,
    private val preferredPort: Int = DEFAULT_PORT,
) : HostTransport {

    sealed interface Status {
        data object Starting : Status
        data class Running(val port: Int) : Status
        /** The server could not open, e.g. because this phone blocks the app's network access. */
        data class Failed(val reason: String) : Status
    }

    @Volatile var status: Status = Status.Starting; private set

    /** Called (through [post]) when [status] changes. */
    var onStatus: () -> Unit = {}

    @Volatile private var listener: HostListener? = null
    @Volatile private var server: ServerSocket? = null
    @Volatile private var stopped = false
    private val connections = ConcurrentHashMap<String, Connection>()
    private val nextId = AtomicInteger(1)

    override fun start(hostName: String, listener: HostListener) {
        this.listener = listener
        thread("web-accept") { acceptLoop() }
    }

    override fun send(peerId: String, bytes: ByteArray) {
        connections[peerId]?.enqueue(frame(OP_TEXT, bytes))
    }

    override fun disconnect(peerId: String) {
        connections[peerId]?.close(byUs = true)
    }

    override fun stop() {
        stopped = true
        listener = null
        try { server?.close() } catch (_: IOException) {}
        connections.values.forEach { it.close(byUs = true) }
    }

    override fun supports(peerId: String, gameId: String): Boolean =
        !peerId.startsWith(PEER_PREFIX) || gameId in games

    private fun setStatus(value: Status) {
        status = value
        post(Runnable { onStatus() })
    }

    private fun acceptLoop() {
        val socket = try {
            open(preferredPort)
        } catch (e: IOException) {
            try { open(0) } catch (e2: Exception) { null }
        } catch (e: SecurityException) {
            null
        }
        if (socket == null) {
            setStatus(Status.Failed("This phone does not let the app open a network connection."))
            return
        }
        server = socket
        if (stopped) { socket.close(); return }
        setStatus(Status.Running(socket.localPort))
        while (!stopped) {
            val client = try { socket.accept() } catch (e: IOException) { break }
            if (connections.size >= MAX_CONNECTIONS) { quietly { client.close() }; continue }
            thread("web-peer") { serve(client) }
        }
    }

    private fun open(port: Int) = ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress(port))
    }

    /** One browser connection: a page request, or a WebSocket that lasts the evening. */
    private fun serve(socket: Socket) {
        try {
            socket.soTimeout = REQUEST_TIMEOUT_MS
            socket.tcpNoDelay = true
            val input = socket.getInputStream()
            val output = socket.getOutputStream()
            val request = readRequest(input) ?: return socket.close()
            val path = request.path.substringBefore('?').substringBefore('#')
            when {
                request.method != "GET" -> respond(output, "405 Method Not Allowed", "text/plain", "Only GET".toByteArray())
                path == "/ws" && request.header("upgrade").equals("websocket", ignoreCase = true) -> {
                    val key = request.header("sec-websocket-key")
                    val origin = request.header("origin")
                    if (key == null || (origin != null && origin != "http://${request.header("host")}")) {
                        respond(output, "403 Forbidden", "text/plain", "Forbidden".toByteArray())
                    } else {
                        upgrade(socket, input, output, key)
                        return
                    }
                }
                path == "/" || path == "/index.html" -> respond(output, "200 OK", "text/html; charset=utf-8", page)
                else -> respond(output, "404 Not Found", "text/plain", "Not here".toByteArray())
            }
            socket.close()
        } catch (_: IOException) {
            quietly { socket.close() }
        }
    }

    private fun respond(output: OutputStream, status: String, type: String, body: ByteArray) {
        val head = "HTTP/1.1 $status\r\n" +
            "Content-Type: $type\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            // The page may load nothing from anywhere: no fonts, scripts or images from outside.
            "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; connect-src ws:\r\n" +
            "X-Content-Type-Options: nosniff\r\n" +
            "Referrer-Policy: no-referrer\r\n" +
            "Connection: close\r\n\r\n"
        output.write(head.toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    private fun upgrade(socket: Socket, input: InputStream, output: OutputStream, key: String) {
        output.write(
            ("HTTP/1.1 101 Switching Protocols\r\n" +
                "Upgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Accept: ${acceptKey(key)}\r\n\r\n").toByteArray(Charsets.US_ASCII),
        )
        output.flush()
        val id = "$PEER_PREFIX${nextId.getAndIncrement()}"
        val connection = Connection(id, socket, output)
        connections[id] = connection
        socket.soTimeout = IDLE_TIMEOUT_MS
        thread("web-write") { connection.writeLoop() }
        post(Runnable { listener?.onPeerConnected(id) })
        try {
            while (true) {
                val (opcode, payload) = readFrame(input) ?: break
                when (opcode) {
                    OP_TEXT, OP_BINARY -> post(Runnable { listener?.onMessage(id, payload) })
                    OP_PING -> connection.enqueue(frame(OP_PONG, payload))
                    OP_PONG -> Unit // the browser is still there; reading it reset the idle timer
                    else -> break // OP_CLOSE, or something this server does not speak
                }
            }
        } catch (_: IOException) {
            // Dropped, timed out (a locked phone stops answering pings), or sent nonsense.
        }
        connection.close(byUs = false)
    }

    private inner class Connection(val id: String, val socket: Socket, val output: OutputStream) {
        private val queue = LinkedBlockingQueue<ByteArray>()
        @Volatile private var closed = false
        @Volatile private var byUs = false

        fun enqueue(frame: ByteArray) { if (!closed) queue.offer(frame) }

        fun writeLoop() {
            try {
                while (!closed) {
                    // Nothing to say for a while: ping, so a phone that went away is noticed.
                    val next = queue.poll(PING_EVERY_MS, TimeUnit.MILLISECONDS) ?: frame(OP_PING, ByteArray(0))
                    if (next === CLOSE_SIGNAL) break
                    output.write(next)
                    output.flush()
                }
                if (byUs) quietly { output.write(frame(OP_CLOSE, ByteArray(0))); output.flush() }
            } catch (_: IOException) {
            } catch (_: InterruptedException) {
            }
            quietly { socket.close() }
        }

        fun close(byUs: Boolean) {
            synchronized(this) {
                if (closed) return
                this.byUs = byUs
                closed = true
            }
            queue.offer(CLOSE_SIGNAL)
            if (!byUs) quietly { socket.close() }
            connections.remove(id, this)
            // Leaving on purpose (stop, disconnect) gets no callback, as with Nearby.
            if (!byUs) post(Runnable { listener?.onPeerDisconnected(id) })
        }
    }

    companion object {
        const val DEFAULT_PORT = 8080
        /** Every browser player's connection id starts with this; Nearby ids never do. */
        const val PEER_PREFIX = "web-"
        const val MAX_CONNECTIONS = 16
        const val MAX_FRAME_BYTES = 24 * 1024
        private const val MAX_REQUEST_BYTES = 8 * 1024
        private const val REQUEST_TIMEOUT_MS = 10_000
        private const val PING_EVERY_MS = 8_000L
        private const val IDLE_TIMEOUT_MS = 25_000
        const val OP_TEXT = 0x1
        const val OP_BINARY = 0x2
        const val OP_CLOSE = 0x8
        const val OP_PING = 0x9
        const val OP_PONG = 0xA
        private val CLOSE_SIGNAL = ByteArray(0)

        /** The handshake answer every browser checks (RFC 6455). */
        fun acceptKey(key: String): String {
            val sha1 = MessageDigest.getInstance("SHA-1").digest((key.trim() + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.US_ASCII))
            return Base64.getEncoder().encodeToString(sha1)
        }

        /** A frame from this server: never masked, never split. */
        fun frame(opcode: Int, payload: ByteArray): ByteArray {
            val size = payload.size
            val head = when {
                size < 126 -> byteArrayOf((0x80 or opcode).toByte(), size.toByte())
                size < 65536 -> byteArrayOf((0x80 or opcode).toByte(), 126, (size shr 8).toByte(), size.toByte())
                else -> ByteArray(10).also { h ->
                    h[0] = (0x80 or opcode).toByte(); h[1] = 127
                    for (i in 0 until 8) h[9 - i] = (size.toLong() shr (8 * i)).toByte()
                }
            }
            return head + payload
        }

        /**
         * One frame from a browser, unmasked; null when the stream ends. Browsers must mask
         * what they send, and must not send anything larger than a game message.
         * Split messages are not supported (browsers do not split messages this small).
         */
        fun readFrame(input: InputStream): Pair<Int, ByteArray>? {
            val b0 = input.read()
            if (b0 < 0) return null
            val b1 = readByte(input)
            val fin = b0 and 0x80 != 0
            val opcode = b0 and 0x0F
            if (!fin || opcode == 0) throw IOException("split frame")
            if (b1 and 0x80 == 0) throw IOException("unmasked frame")
            var size = (b1 and 0x7F).toLong()
            if (size == 126L) size = ((readByte(input) shl 8) or readByte(input)).toLong()
            else if (size == 127L) { size = 0; repeat(8) { size = (size shl 8) or readByte(input).toLong() } }
            if (size > MAX_FRAME_BYTES) throw IOException("frame too large")
            val mask = ByteArray(4).also { readFully(input, it) }
            val payload = ByteArray(size.toInt()).also { readFully(input, it) }
            for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            return opcode to payload
        }

        private fun readByte(input: InputStream): Int = input.read().also { if (it < 0) throw EOFException() }

        private fun readFully(input: InputStream, into: ByteArray) {
            var at = 0
            while (at < into.size) {
                val n = input.read(into, at, into.size - at)
                if (n < 0) throw EOFException()
                at += n
            }
        }

        class Request(val method: String, val path: String, private val headers: Map<String, String>) {
            fun header(name: String): String? = headers[name.lowercase()]
        }

        /** Reads an HTTP request head; null if it is malformed or too long. */
        fun readRequest(input: InputStream): Request? {
            val bytes = StringBuilder()
            try {
                while (!bytes.endsWith("\r\n\r\n")) {
                    val b = input.read()
                    if (b < 0 || bytes.length >= MAX_REQUEST_BYTES) return null
                    bytes.append(b.toChar())
                }
            } catch (_: SocketTimeoutException) {
                return null
            }
            val lines = bytes.split("\r\n").filter { it.isNotEmpty() }
            val first = lines.firstOrNull()?.split(' ') ?: return null
            if (first.size != 3) return null
            val headers = lines.drop(1).mapNotNull { line ->
                val colon = line.indexOf(':')
                if (colon <= 0) null else line.substring(0, colon).trim().lowercase() to line.substring(colon + 1).trim()
            }.toMap()
            return Request(first[0], first[1], headers)
        }

        /**
         * This phone's addresses on local networks, best guess first: Wi-Fi before anything
         * else. Mobile-data, VPN and Wi-Fi Direct links are left out, because other phones
         * in the room cannot reach the host through them.
         */
        fun localAddresses(): List<Pair<String, String>> = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && SKIPPED.none { prefix -> it.name.startsWith(prefix) } }
                .flatMap { nic -> nic.inetAddresses.toList().filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }.map { nic.name to it.hostAddress.orEmpty() } }
                .sortedBy { if (it.first.startsWith("wlan")) 0 else 1 }
        } catch (_: Exception) {
            emptyList()
        }

        private val SKIPPED = listOf("rmnet", "ccmni", "v4-", "tun", "p2p", "dummy", "ppp", "ipsec", "clat", "radio")

        private fun thread(name: String, body: () -> Unit) = Thread(body, name).apply { isDaemon = true; start() }
        private inline fun quietly(body: () -> Unit) { try { body() } catch (_: Exception) {} }
    }
}

/**
 * Several ways in to one host: Nearby for phones with the app, the web page for the rest.
 * The session sees one transport; each player is answered on the way they came in.
 */
class CombinedHostTransport(private val parts: List<HostTransport>) : HostTransport {
    private val owner = mutableMapOf<String, HostTransport>()

    override fun start(hostName: String, listener: HostListener) {
        parts.forEach { part ->
            part.start(hostName, object : HostListener {
                override fun onPeerConnected(peerId: String) { owner[peerId] = part; listener.onPeerConnected(peerId) }
                override fun onPeerDisconnected(peerId: String) = listener.onPeerDisconnected(peerId)
                override fun onMessage(peerId: String, bytes: ByteArray) { owner.getOrPut(peerId) { part }; listener.onMessage(peerId, bytes) }
                override fun onError(message: String) = listener.onError(message)
            })
        }
    }

    override fun send(peerId: String, bytes: ByteArray) { owner[peerId]?.send(peerId, bytes) }
    override fun disconnect(peerId: String) { owner[peerId]?.disconnect(peerId) }
    override fun stop() = parts.forEach { it.stop() }
    override fun supports(peerId: String, gameId: String): Boolean = owner[peerId]?.supports(peerId, gameId) ?: true
}
