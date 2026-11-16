package dev.clean.play.session

import dev.clean.play.net.HostListener
import dev.clean.play.net.HostTransport
import kotlin.random.Random

/**
 * The host phone's lobby. It owns the one true list of players (D-008); every
 * other phone just displays what the host sends. No Android code here, so it is
 * tested without phones.
 */
class HostSession(
    private val transport: HostTransport,
    hostName: String,
    private val random: Random,
) {
    /**
     * [id] is public and shown to everyone. [token] is the private key a phone uses to get
     * its seat back after a drop; it is never sent to any other phone, so knowing who is
     * in the lobby is not enough to take someone's seat.
     */
    private class Seat(val id: String, val token: String?, val name: String, var ready: Boolean, var peerId: String?, val isHost: Boolean)

    private val seats = mutableListOf(Seat(HOST_ID, token = null, cleanName(hostName), ready = false, peerId = null, isHost = true))
    private var nextSeat = 1
    private var wrongCodes = 0

    /**
     * Shown on the host's screen; a new phone must send it to get a seat, so only people
     * who can see or hear the host can join. Replaced after [MAX_WRONG_CODES] bad guesses.
     */
    var joinCode: String = newCode(); private set

    var players: List<Player> = snapshot(); private set
    var pings: List<String> = emptyList(); private set
    var error: String? = null; private set
    var onChange: () -> Unit = {}

    fun start() = transport.start(seats[0].name, listener)

    fun close() = transport.stop()

    fun setReady(ready: Boolean) {
        seats[0].ready = ready
        publish()
    }

    fun ping(text: String) = deliverPing(seats[0].name, text)

    /**
     * Host removes a player from the lobby. Their seat and rejoin key are discarded and
     * the join code changes, so they can only come back if someone tells them the new code.
     */
    fun remove(playerId: String) {
        val seat = seats.firstOrNull { it.id == playerId && !it.isHost } ?: return
        seats.remove(seat)
        seat.peerId?.let { send(it, Message.Rejected(RejectReason.REMOVED)) }
        joinCode = differentCode()
        wrongCodes = 0
        publish()
    }

    /** Host asks for a fresh join code. Players already in the lobby are not affected. */
    fun resetCode() {
        joinCode = differentCode()
        wrongCodes = 0
        onChange()
    }

    private val listener = object : HostListener {
        override fun onPeerConnected(peerId: String) {
            // Nothing yet: the phone gets a seat when it introduces itself with Hello.
        }

        override fun onPeerDisconnected(peerId: String) {
            val seat = seatOf(peerId) ?: return
            // Keep the seat so the player can rejoin (Q-5), but they are no longer ready.
            seat.peerId = null
            seat.ready = false
            publish()
        }

        override fun onMessage(peerId: String, bytes: ByteArray) {
            when (val message = Codec.decode(bytes)) {
                is Message.Hello -> hello(peerId, message)
                is Message.SetReady -> seatOf(peerId)?.let { it.ready = message.ready; publish() }
                is Message.Ping -> seatOf(peerId)?.let { deliverPing(it.name, message.text) }
                else -> Unit // malformed, or a message only hosts send: ignore
            }
        }

        override fun onError(message: String) {
            error = message
            onChange()
        }
    }

    private fun hello(peerId: String, hello: Message.Hello) {
        if (hello.version != PROTOCOL_VERSION) return send(peerId, Message.Rejected(RejectReason.VERSION))
        var seat = seats.firstOrNull { it.token == hello.token }
        if (seat != null) {
            // Same player coming back after a drop (or on a fresh connection): same seat.
            seat.peerId = peerId
            seat.ready = false
        } else {
            if (hello.code != joinCode) {
                if (++wrongCodes >= MAX_WRONG_CODES) resetCode()
                return send(peerId, Message.Rejected(RejectReason.WRONG_CODE))
            }
            if (seats.size >= MAX_PLAYERS) return send(peerId, Message.Rejected(RejectReason.FULL))
            seat = Seat("p${nextSeat++}", hello.token, uniqueName(cleanName(hello.name)), ready = false, peerId = peerId, isHost = false)
            seats += seat
        }
        send(peerId, Message.Welcome(seat.id))
        publish()
    }

    private fun differentCode(): String {
        while (true) newCode().let { if (it != joinCode) return it }
    }

    private fun newCode() = (1..JOIN_CODE_LENGTH).joinToString("") { random.nextInt(10).toString() }

    private fun uniqueName(name: String): String {
        if (seats.none { it.name == name }) return name
        var n = 2
        while (true) {
            val suffix = " $n"
            val candidate = name.take(MAX_NAME_LENGTH - suffix.length).trim() + suffix
            if (seats.none { it.name == candidate }) return candidate
            n++
        }
    }

    private fun deliverPing(fromName: String, text: String) {
        val message = Message.PingFrom(fromName, text)
        pings = (pings + "$fromName: $text").takeLast(MAX_LOG)
        seats.forEach { seat -> seat.peerId?.let { send(it, message) } }
        onChange()
    }

    private fun publish() {
        players = snapshot()
        val message = Message.Lobby(players)
        seats.forEach { seat -> seat.peerId?.let { send(it, message) } }
        onChange()
    }

    private fun snapshot() = seats.map { Player(it.id, it.name, it.ready, connected = it.isHost || it.peerId != null, isHost = it.isHost) }
    private fun seatOf(peerId: String) = seats.firstOrNull { it.peerId == peerId }
    private fun send(peerId: String, message: Message) = transport.send(peerId, Codec.encode(message))

    companion object {
        const val MAX_LOG = 20
        const val HOST_ID = "p0"
        const val MAX_WRONG_CODES = 5
    }
}
