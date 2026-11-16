package dev.clean.play

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import dev.clean.play.net.FoundHost
import dev.clean.play.net.NearbyClientTransport
import dev.clean.play.net.NearbyHostTransport
import dev.clean.play.session.ClientSession
import dev.clean.play.session.HostSession
import dev.clean.play.session.MAX_NAME_LENGTH
import dev.clean.play.session.Player
import dev.clean.play.session.RejectReason
import dev.clean.play.session.cleanName
import java.security.SecureRandom
import java.util.UUID
import kotlin.random.asKotlinRandom

/** What the screen should show right now. Rebuilt whenever a session changes. */
sealed interface Ui {
    data object Home : Ui
    data class Lobby(
        val isHost: Boolean,
        /** Only the host's phone knows the join code. */
        val joinCode: String?,
        val myId: String,
        val players: List<Player>,
        val pings: List<String>,
        val error: String?,
        /** Id of the game the host has picked. */
        val gameId: String,
        /** Host only: why the game cannot start yet; null when it can. */
        val startProblem: String?,
    ) : Ui
    data class Playing(
        val isHost: Boolean,
        val myId: String,
        val players: List<Player>,
        val gameId: String,
        /** This phone's own view of the game, in the game's text form. */
        val view: String,
        /** Host only: why "Play again" is not possible; null when it is. */
        val startProblem: String?,
    ) : Ui {
        fun nameOf(id: String): String = if (id == myId) "You" else players.firstOrNull { it.id == id }?.name ?: "Someone"
        val waitingFor: List<Player> get() = players.filter { !it.connected }
    }
    data class Finding(
        val status: ClientSession.Status,
        val hosts: List<FoundHost>,
        val rejectReason: RejectReason?,
        val error: String?,
    ) : Ui
}

/**
 * Holds the live session so it survives screen rotation. The only saved data is the
 * player's name (Q-7). The rejoin key is random, private to the host, and lasts only
 * while the app is open.
 */
class PlayViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val rejoinKey = UUID.randomUUID().toString()
    private var host: HostSession? = null
    private var client: ClientSession? = null
    private var pingCount = 0

    var name by mutableStateOf(prefs.getString("name", "") ?: ""); private set
    var ui by mutableStateOf<Ui>(Ui.Home); private set

    fun updateName(value: String) {
        name = value.filter { it >= ' ' }.take(MAX_NAME_LENGTH)
        prefs.edit { putString("name", name.trim()) }
    }

    fun host() {
        leave()
        host = HostSession(NearbyHostTransport(getApplication()), cleanName(name), SecureRandom().asKotlinRandom()).also {
            it.onChange = ::refresh
            it.start()
        }
        refresh()
    }

    fun find() {
        leave()
        client = ClientSession(NearbyClientTransport(getApplication()), cleanName(name), rejoinKey).also {
            it.onChange = ::refresh
            it.start()
        }
        refresh()
    }

    /** The last code typed, offered again so rejoining is one tap. */
    var lastCode by mutableStateOf(""); private set

    fun join(hostId: String, code: String) {
        lastCode = code
        client?.join(hostId, code)
    }

    fun resetCode() { host?.resetCode() }
    fun searchAgain() { client?.searchAgain() }
    fun setReady(ready: Boolean) { host?.setReady(ready); client?.setReady(ready) }
    fun remove(playerId: String) { host?.remove(playerId) }
    fun selectGame(id: String) { host?.selectGame(id) }
    fun startGame() { host?.startGame() }
    fun endGame() { host?.endGame() }
    fun move(data: String) { host?.move(data); client?.move(data) }

    fun ping() {
        val text = "Test ${++pingCount}"
        host?.ping(text)
        client?.ping(text)
    }

    fun leave() {
        host?.let { it.onChange = {}; it.close() }
        client?.let { it.onChange = {}; it.close() }
        host = null
        client = null
        refresh()
    }

    private fun refresh() {
        val h = host
        val c = client
        val hostView = h?.gameView
        val clientGame = c?.gameId
        val clientView = c?.gameView
        ui = when {
            h != null && hostView != null -> Ui.Playing(true, HostSession.HOST_ID, h.players, h.gameId, hostView, h.startProblem)
            h != null -> Ui.Lobby(true, h.joinCode, HostSession.HOST_ID, h.players, h.pings, h.error, h.gameId, h.startProblem)
            c != null && c.status == ClientSession.Status.IN_LOBBY && clientGame != null && clientView != null ->
                Ui.Playing(false, c.myId.orEmpty(), c.players, clientGame, clientView, null)
            c != null && c.status == ClientSession.Status.IN_LOBBY ->
                Ui.Lobby(false, null, c.myId.orEmpty(), c.players, c.pings, c.error, c.lobbyGame, null)
            c != null -> Ui.Finding(c.status, c.hosts, c.rejectReason, c.error)
            else -> Ui.Home
        }
    }

    override fun onCleared() = leave()
}
