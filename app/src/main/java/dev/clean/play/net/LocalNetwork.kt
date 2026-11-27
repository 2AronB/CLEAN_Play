package dev.clean.play.net

import dev.clean.play.game.Games

/**
 * An in-memory stand-in for the radios: one host and any number of player phones,
 * with messages delivered instantly. The practice table (R-011) uses it to seat several
 * players on one phone, and the tests use it to play with 8 "phones". Everything
 * still travels as the same encoded messages real phones exchange. Single thread only.
 *
 * With [pages] on, its players stand in for browser players, who may also be dealt the
 * page-only games (D-043, D-045). Tests use that to play those games through real sessions.
 */
class LocalNetwork(private val record: Boolean = false, private val pages: Boolean = false) {
    private var hostListener: HostListener? = null
    private var hostName: String? = null
    private val clients = mutableListOf<Client>()
    private var nextPeer = 1

    /** With [record] on: every byte array the host was asked to send, per peer — so tests can check what a phone could see. */
    val sentToPeer = mutableMapOf<String, MutableList<ByteArray>>()

    val host: HostTransport = object : HostTransport {
        override fun supports(peerId: String, gameId: String): Boolean = pages || Games.byId(gameId)?.webOnly != true

        override fun start(hostName: String, listener: HostListener) {
            this@LocalNetwork.hostName = hostName
            hostListener = listener
            clients.filter { it.discovering }.forEach { it.listener?.onHostFound(FoundHost(HOST_ENDPOINT, hostName)) }
        }

        override fun send(peerId: String, bytes: ByteArray) {
            if (record) sentToPeer.getOrPut(peerId) { mutableListOf() } += bytes
            clients.firstOrNull { it.peerId == peerId }?.listener?.onMessage(bytes)
        }

        override fun disconnect(peerId: String) {
            clients.firstOrNull { it.peerId == peerId }?.let { it.peerId = null; it.listener?.onDisconnected() }
        }

        override fun stop() {
            hostListener = null
            hostName = null
            clients.forEach { client ->
                if (client.peerId != null) { client.peerId = null; client.listener?.onDisconnected() }
                if (client.discovering) client.listener?.onHostLost(HOST_ENDPOINT)
            }
        }
    }

    fun newClient(): Client = Client().also { clients += it }

    inner class Client : ClientTransport {
        var listener: ClientListener? = null
        var discovering = false
        var peerId: String? = null

        override fun startDiscovery(listener: ClientListener) {
            this.listener = listener
            discovering = true
            hostName?.let { listener.onHostFound(FoundHost(HOST_ENDPOINT, it)) }
        }

        override fun stopDiscovery() { discovering = false }

        override fun connect(hostId: String, myName: String) {
            val host = hostListener
            if (host == null || hostId != HOST_ENDPOINT) { listener?.onConnectFailed("No game there"); return }
            val peer = "peer-${nextPeer++}"
            peerId = peer
            host.onPeerConnected(peer)
            listener?.onConnected()
        }

        override fun send(bytes: ByteArray) {
            val peer = peerId ?: return
            hostListener?.onMessage(peer, bytes)
        }

        /** This phone chose to leave: the host notices, this phone gets no callback. */
        override fun disconnect() {
            val peer = peerId ?: return
            peerId = null
            hostListener?.onPeerDisconnected(peer)
        }

        override fun stop() { disconnect(); discovering = false; listener = null }

        /** Simulates the radio link breaking: both sides are told. */
        fun dropConnection() {
            val peer = peerId ?: return
            peerId = null
            hostListener?.onPeerDisconnected(peer)
            listener?.onDisconnected()
        }

        /** Sends raw bytes, as a broken or hostile phone might. */
        fun sendRaw(bytes: ByteArray) = send(bytes)
    }

    companion object { const val HOST_ENDPOINT = "host-endpoint" }
}
