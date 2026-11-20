package dev.clean.play.net

import dev.clean.play.game.Games

/**
 * The boundary between game logic and radios. The real implementation is
 * NearbyTransport; tests use an in-memory fake. Game and lobby code must only
 * ever talk to these interfaces.
 */

data class FoundHost(val id: String, val name: String)

/** Host side: lets nearby phones find this game and exchanges bytes with each of them. */
interface HostTransport {
    fun start(hostName: String, listener: HostListener)
    fun send(peerId: String, bytes: ByteArray)
    fun disconnect(peerId: String)
    fun stop()

    /**
     * Whether the player connected as [peerId] can play the game [gameId] there. Phones
     * with the app can play everything; a web browser only the games its page can draw.
     */
    fun supports(peerId: String, gameId: String): Boolean = Games.byId(gameId)?.webOnly != true
}

interface HostListener {
    fun onPeerConnected(peerId: String)
    fun onPeerDisconnected(peerId: String)
    fun onMessage(peerId: String, bytes: ByteArray)
    fun onError(message: String)
}

/** Player side: finds nearby hosts and exchanges bytes with the one it joins. */
interface ClientTransport {
    fun startDiscovery(listener: ClientListener)
    fun stopDiscovery()
    fun connect(hostId: String, myName: String)
    fun send(bytes: ByteArray)
    fun disconnect()
    fun stop()
}

interface ClientListener {
    fun onHostFound(host: FoundHost)
    fun onHostLost(hostId: String)
    fun onConnected()
    fun onConnectFailed(message: String)
    /** The connection dropped without this phone asking for it. */
    fun onDisconnected()
    fun onMessage(bytes: ByteArray)
    fun onError(message: String)
}
