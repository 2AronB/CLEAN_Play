package dev.clean.play.session

import dev.clean.play.net.HostListener
import dev.clean.play.net.HostTransport

/**
 * The host phone's lobby. It owns the one true list of players (D-008); every
 * other phone just displays what the host sends. No Android code here, so it is
 * tested without phones.
 */
class HostSession(
    private val transport: HostTransport,
    hostName: String,
    private val hostId: String,
) {
    private class Seat(val id: String, val name: String, var ready: Boolean, var peerId: String?, val isHost: Boolean)

    private val seats = mutableListOf(Seat(hostId, cleanName(hostName), ready = false, peerId = null, isHost = true))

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

    /** Host removes a player from the lobby; their seat is freed. */
    fun remove(playerId: String) {
        val seat = seats.firstOrNull { it.id == playerId && !it.isHost } ?: return
        seats.remove(seat)
        seat.peerId?.let { send(it, Message.Rejected(RejectReason.REMOVED)) }
        publish()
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
        if (hello.playerId == hostId) return send(peerId, Message.Rejected(RejectReason.FULL))
        val returning = seats.firstOrNull { it.id == hello.playerId }
        if (returning != null) {
            // Same player coming back after a drop (or on a fresh connection): same seat.
            returning.peerId = peerId
            returning.ready = false
        } else {
            if (seats.size >= MAX_PLAYERS) return send(peerId, Message.Rejected(RejectReason.FULL))
            seats += Seat(hello.playerId, uniqueName(cleanName(hello.name)), ready = false, peerId = peerId, isHost = false)
        }
        send(peerId, Message.Welcome(hello.playerId))
        publish()
    }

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

    companion object { const val MAX_LOG = 20 }
}
