package dev.clean.play.session

import dev.clean.play.net.ClientListener
import dev.clean.play.net.ClientTransport
import dev.clean.play.net.FoundHost

/**
 * A joining phone's side of the lobby. It finds hosts, joins one, and then just
 * mirrors whatever the host says. [token] is a private key that stays the same for as
 * long as the app is open; the host uses it to give a returning player their seat back
 * and never shares it. [myId] is the public id the host assigns.
 */
class ClientSession(
    private val transport: ClientTransport,
    name: String,
    private val token: String,
) {
    enum class Status { SEARCHING, CONNECTING, IN_LOBBY, REJECTED, LOST }

    private val name = cleanName(name)
    private var code = ""

    var status = Status.SEARCHING; private set
    var myId: String? = null; private set
    var hosts: List<FoundHost> = emptyList(); private set
    var players: List<Player> = emptyList(); private set
    var pings: List<String> = emptyList(); private set

    /** The game the host has picked. */
    var lobbyGame: String = ""; private set
    var lobbyOption: Int = 0; private set

    /** Id of the running game and this phone's own view of it; null while in the lobby. */
    var gameId: String? = null; private set
    var gameView: String? = null; private set
    var rejectReason: RejectReason? = null; private set
    var error: String? = null; private set
    var onChange: () -> Unit = {}

    fun start() = transport.startDiscovery(listener)

    fun close() = transport.stop()

    /** [code] is the join code from the host's screen; a returning player may leave it empty. */
    fun join(hostId: String, code: String = "") {
        if (status != Status.SEARCHING) return
        this.code = code
        status = Status.CONNECTING
        error = null
        onChange()
        transport.connect(hostId, name)
    }

    /** Back to the list of nearby games, e.g. after the connection was lost. */
    fun searchAgain() {
        transport.disconnect()
        status = Status.SEARCHING
        hosts = emptyList()
        players = emptyList()
        clearGame()
        rejectReason = null
        error = null
        onChange()
        transport.startDiscovery(listener)
    }

    fun setReady(ready: Boolean) {
        if (status == Status.IN_LOBBY) send(Message.SetReady(ready))
    }

    fun ping(text: String) {
        if (status == Status.IN_LOBBY) send(Message.Ping(text))
    }

    /** Asks the host to make a game move; the host decides whether the rules allow it. */
    fun move(data: String) {
        if (status == Status.IN_LOBBY && gameId != null) send(Message.Move(data))
    }

    private fun clearGame() {
        gameId = null
        gameView = null
    }

    private val listener = object : ClientListener {
        override fun onHostFound(host: FoundHost) {
            hosts = hosts.filter { it.id != host.id } + host
            onChange()
        }

        override fun onHostLost(hostId: String) {
            hosts = hosts.filter { it.id != hostId }
            onChange()
        }

        override fun onConnected() {
            // Google's guidance: searching can break live connections, so stop once joined.
            transport.stopDiscovery()
            send(Message.Hello(PROTOCOL_VERSION, token, name, code))
        }

        override fun onConnectFailed(message: String) {
            if (status != Status.CONNECTING) return
            status = Status.SEARCHING
            error = message
            onChange()
        }

        override fun onDisconnected() {
            if (status == Status.REJECTED) return
            status = Status.LOST
            players = emptyList()
            clearGame()
            onChange()
        }

        override fun onMessage(bytes: ByteArray) {
            when (val message = Codec.decode(bytes)) {
                is Message.Welcome -> { myId = message.playerId; status = Status.IN_LOBBY; onChange() }
                is Message.Lobby -> { players = message.players; lobbyGame = message.game; lobbyOption = message.option; onChange() }
                is Message.Game -> { gameId = message.game; gameView = message.view; onChange() }
                Message.End -> { clearGame(); onChange() }
                is Message.PingFrom -> {
                    pings = (pings + "${message.fromName}: ${message.text}").takeLast(HostSession.MAX_LOG)
                    onChange()
                }
                is Message.Rejected -> {
                    status = Status.REJECTED
                    rejectReason = message.reason
                    players = emptyList()
                    clearGame()
                    onChange()
                    transport.disconnect()
                }
                else -> Unit // malformed, or a message only players send: ignore
            }
        }

        override fun onError(message: String) {
            error = message
            onChange()
        }
    }

    private fun send(message: Message) = transport.send(Codec.encode(message))
}
