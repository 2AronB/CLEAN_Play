package dev.clean.play.session

import dev.clean.play.game.GameState
import dev.clean.play.game.Games
import dev.clean.play.net.HostListener
import dev.clean.play.net.HostTransport
import kotlin.random.Random

/**
 * The host phone's lobby and game table. It owns the one true list of players and the
 * one true game state (D-008); every other phone just displays what the host sends, and
 * is only ever sent its own view of a game. No Android code here, so it is
 * tested without phones.
 */
class HostSession(
    private val transport: HostTransport,
    hostName: String,
    private val random: Random,
    /** A code to keep from the host's last game, so players can come straight back. */
    code: String? = null,
) {
    /**
     * [id] is public and shown to everyone. [token] is the private key a phone uses to get
     * its seat back after a drop; it is never sent to any other phone, so knowing who is
     * in the lobby is not enough to take someone's seat.
     */
    private class Seat(val id: String, val token: String?, val name: String, var ready: Boolean, var peerId: String?, val isHost: Boolean)

    /**
     * The host's own private key. The page inside the host's app (D-043) introduces itself
     * with it to play the host's seat; it never leaves this phone.
     */
    val hostKey: String = (1..32).joinToString("") { "0123456789abcdef"[random.nextInt(16)].toString() }

    private val seats = mutableListOf(Seat(HOST_ID, token = hostKey, cleanName(hostName), ready = false, peerId = null, isHost = true))

    init {
        // Seat ids start again from p1 in every lobby, so games forget what they kept by id.
        Games.all.forEach { it.newTable() }
    }

    /** Whether the host's own phone can show a game (a page-only game needs the page running). */
    var hostCanShow: (String) -> Boolean = { true }
    private var nextSeat = 1
    private var wrongCodes = 0

    /**
     * Shown on the host's screen; a new phone must send it to get a seat, so only people
     * who can see or hear the host can join. Replaced after [MAX_WRONG_CODES] bad guesses.
     */
    var joinCode: String = code?.takeIf { c -> c.length == JOIN_CODE_LENGTH && c.all { it.isDigit() } } ?: newCode(); private set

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

    /** The game the host has picked in the lobby. */
    var gameId: String = Games.all.first().id; private set

    /** The host's pick from the game's own setting (difficulty in Defuse); 0 for games without one. */
    var option: Int = Games.all.first().defaultOption; private set
    private var game: GameState? = null

    /** The host player's own view of the running game; null while in the lobby. */
    var gameView: String? = null; private set
    val gameOver: Boolean get() = game?.over == true

    /** A game stops while any of its players is disconnected (D-022). */
    val paused: Boolean get() = game != null && seats.any { !it.isHost && it.peerId == null }

    fun selectGame(id: String) {
        if (game != null || Games.byId(id) == null) return
        if (id != gameId) option = Games.byId(id)?.defaultOption ?: 0
        gameId = id
        publish()
    }

    fun selectOption(index: Int) {
        if (game != null || index !in Games.byId(gameId)?.options.orEmpty().indices) return
        option = index
        publish()
    }

    /**
     * Tells the running game that [ms] of real time has passed. The clock stands still
     * while the game is paused. Whoever owns this session calls it about once a second.
     */
    fun tick(ms: Long) {
        val current = game ?: return
        if (!paused && current.tick(ms)) sendViews()
    }

    /** Why the game cannot start yet, in words for the host; null when it can. */
    val startProblem: String?
        get() {
            val type = Games.byId(gameId) ?: return "Pick a game."
            val away = seats.filter { !it.isHost && it.peerId == null }
            // A player in a web browser can only be dealt into games the page can draw (D-041).
            val browserOnly = seats.filter { seat -> seat.peerId?.let { !transport.supports(it, type.id) } == true }
            return when {
                game != null && !gameOver -> "A game is already running."
                seats.size < type.players.first -> "${type.title} needs at least ${type.players.first} players."
                seats.size > type.players.last -> "${type.title} is for up to ${type.players.last} players."
                !hostCanShow(type.id) -> "This phone can't show ${type.title} right now."
                away.isNotEmpty() -> "Waiting for ${away.joinToString { it.name }} to rejoin."
                browserOnly.isNotEmpty() -> "${browserOnly.joinToString { it.name }} ${if (browserOnly.size == 1) "plays" else "play"} in a browser, which can't show ${type.title} yet."
                game == null && seats.any { !it.isHost && !it.ready } -> "Waiting for everyone to be ready."
                else -> null
            }
        }

    /** Starts the picked game from the lobby, or a fresh one after a game has finished. */
    fun startGame(): Boolean {
        if (startProblem != null) return false
        val type = Games.byId(gameId) ?: return false
        game = type.start(seats.map { it.id }, Random(random.nextLong()), option)
        seats.forEach { it.ready = false }
        publish()
        sendViews()
        return true
    }

    /** The host player's own move. */
    fun move(data: String) = applyMove(HOST_ID, data)

    /** Back to the lobby, whether or not the game had finished. */
    fun endGame() {
        if (game == null) return
        game = null
        gameView = null
        seats.forEach { seat -> seat.peerId?.let { send(it, Message.End) } }
        publish()
    }

    private fun applyMove(playerId: String, data: String) {
        val current = game ?: return
        if (paused || !current.move(playerId, data)) return
        sendViews()
    }

    /** Each phone gets its own view and nobody else's (R-004). */
    private fun sendViews() {
        val current = game ?: return
        gameView = current.view(HOST_ID)
        seats.forEach { seat -> seat.peerId?.let { send(it, Message.Game(gameId, current.view(seat.id))) } }
        onChange()
    }

    /**
     * Host removes a player. Their seat and rejoin key are discarded and the join code
     * changes, so they can only come back if someone tells them the new code. Mid-game,
     * the game carries on without them if its rules allow, otherwise it ends.
     */
    fun remove(playerId: String) {
        val seat = seats.firstOrNull { it.id == playerId && !it.isHost } ?: return
        seats.remove(seat)
        seat.peerId?.let { send(it, Message.Rejected(RejectReason.REMOVED)) }
        joinCode = differentCode()
        wrongCodes = 0
        val current = game
        if (current != null && !current.remove(playerId)) return endGame()
        publish()
        sendViews()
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
            // Everyone's view carries the game clock, so they all stop at the same moment.
            sendViews()
        }

        override fun onMessage(peerId: String, bytes: ByteArray) {
            when (val message = Codec.decode(bytes)) {
                is Message.Hello -> hello(peerId, message)
                is Message.SetReady -> seatOf(peerId)?.let { if (game == null) { it.ready = message.ready; publish() } }
                is Message.Move -> seatOf(peerId)?.let { applyMove(it.id, message.data) }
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
            // For the host's key, it is the page inside the host's own app.
            seat.peerId = peerId
            if (!seat.isHost) seat.ready = false
        } else {
            // Nobody new can sit down in the middle of a game.
            if (game != null) return send(peerId, Message.Rejected(RejectReason.IN_GAME))
            if (hello.code != joinCode) {
                if (++wrongCodes >= MAX_WRONG_CODES) resetCode()
                return send(peerId, Message.Rejected(RejectReason.WRONG_CODE))
            }
            if (seats.size >= MAX_PLAYERS) return send(peerId, Message.Rejected(RejectReason.FULL))
            seat = Seat("p${nextSeat++}", hello.token, uniqueName(cleanName(hello.name)), ready = false, peerId = peerId, isHost = false)
            seats += seat
        }
        send(peerId, Message.Welcome(seat.id))
        // A player who dropped mid-game may have missed the End: tell them no game is running,
        // or their page stays on the old game's screen after coming back.
        if (game == null) send(peerId, Message.End)
        publish()
        // A returning player gets their own view back, and the game resumes. Everyone is
        // sent their own view again so that clocks restart together.
        sendViews()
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
        val message = Message.Lobby(players, gameId, option)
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
