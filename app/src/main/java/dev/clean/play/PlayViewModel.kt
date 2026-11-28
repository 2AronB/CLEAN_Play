package dev.clean.play

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import dev.clean.play.game.Games
import dev.clean.play.net.LocalHotspot
import dev.clean.play.net.WebHostTransport
import dev.clean.play.session.HostSession
import dev.clean.play.session.MAX_NAME_LENGTH
import dev.clean.play.session.Player
import dev.clean.play.session.cleanName
import java.security.SecureRandom
import kotlin.random.asKotlinRandom

/**
 * What the screen should show right now. Rebuilt whenever the session changes.
 * Since D-047 this phone is always the host: everyone else plays in a browser.
 */
sealed interface Ui {
    data object Home : Ui
    data class Lobby(
        val joinCode: String,
        val myId: String,
        val players: List<Player>,
        val error: String?,
        /** Id of the game the host has picked. */
        val gameId: String,
        /** The host's pick from the game's setting, e.g. difficulty. */
        val option: Int,
        /** Why the game cannot start yet; null when it can. */
        val startProblem: String?,
        /** How the other players get in (D-041). */
        val browser: Browser,
    ) : Ui

    /**
     * [pageUrl] goes in the QR code and carries the join code; [address] is the same
     * without it, short enough to read out. Both are null while [problem] says why.
     */
    data class Browser(
        val pageUrl: String?,
        val address: String?,
        val problem: String?,
        val hotspot: LocalHotspot.State,
        /** A VPN app covers CLEAN Play: Android then drops connections from other phones. */
        val vpn: Boolean = false,
    )
    data class Playing(
        val myId: String,
        val players: List<Player>,
        val gameId: String,
        /** Why "Play again" is not possible; null when it is. */
        val startProblem: String?,
        /** The game has finished. */
        val over: Boolean,
        /** The page inside the app that plays the host's seat (D-043); null while it can't be shown. */
        val pageUrl: String?,
    ) : Ui {
        val waitingFor: List<Player> get() = players.filter { !it.connected }
    }
}

/**
 * Holds the live session so it survives screen rotation. The only saved data is the
 * player's name and last-used settings (Q-7).
 */
class PlayViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private var host: HostSession? = null
    /** The web server every other player joins through (D-041, D-047); only while hosting. */
    private var web: WebHostTransport? = null

    /**
     * Kept from one hosted game to the next until the app is closed, so the address and
     * code browser players have stay good: their page finds the new lobby by itself.
     */
    private var keptPort: Int? = null
    private var keptCode: String? = null
    private var hotspot: LocalHotspot? = null
    private var addresses: List<String> = emptyList()
    private var vpn = false
    private var ticks = 0

    var name by mutableStateOf(prefs.getString("name", "") ?: ""); private set
    var ui by mutableStateOf<Ui>(Ui.Home); private set

    /** Sound and vibration cues on the host's own page (D-054); on unless turned off. Kept on this phone only. */
    var cues by mutableStateOf(prefs.getBoolean("cues", true)); private set

    fun updateCues(on: Boolean) {
        cues = on
        prefs.edit { putBoolean("cues", on) }
    }

    fun updateName(value: String) {
        name = value.filter { it >= ' ' }.take(MAX_NAME_LENGTH)
        prefs.edit { putString("name", name.trim()) }
    }

    // The host phone keeps time for games with a clock. Real elapsed time is measured, so
    // a late callback does not slow the clock down.
    private val clock = Handler(Looper.getMainLooper())
    private var lastTick = 0L
    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            host?.tick(now - lastTick)
            lastTick = now
            // Wi-Fi can come and go while the lobby is open; keep the address on screen right.
            if (web != null && ++ticks % ADDRESS_CHECK_TICKS == 0) {
                val fresh = WebHostTransport.localAddresses().map { it.second }
                val vpnNow = vpnOn()
                if (fresh != addresses || vpnNow != vpn) { addresses = fresh; vpn = vpnNow; refresh() }
            }
            clock.postDelayed(this, TICK_MS)
        }
    }

    fun host() {
        leave()
        val page = getApplication<Application>().assets.open("web/index.html").use { it.readBytes() }
        val browser = WebHostTransport(page, post = { clock.post(it) }, games = Games.all.map { it.id }.toSet(), preferredPort = keptPort ?: WebHostTransport.DEFAULT_PORT)
        browser.onStatus = {
            (browser.status as? WebHostTransport.Status.Running)?.let { keptPort = it.port }
            refresh()
        }
        web = browser
        hotspot?.onChange = ::refresh
        addresses = WebHostTransport.localAddresses().map { it.second }
        vpn = vpnOn()
        host = HostSession(browser, cleanName(name), SecureRandom().asKotlinRandom(), code = keptCode).also {
            it.onChange = ::refresh
            // Every game is drawn by this phone's page, for the host's own seat too.
            it.hostCanShow = { browser.status is WebHostTransport.Status.Running }
            it.start()
        }
        // Last-used settings: the game and difficulty picked last time.
        selectGame(prefs.getString("game", null) ?: Games.all.first().id)
        lastTick = SystemClock.elapsedRealtime()
        clock.postDelayed(tick, TICK_MS)
        HostService.start(getApplication())
        refresh()
    }

    fun resetCode() { host?.resetCode() }

    /** Make a private Wi-Fi network on this phone for the other players, or stop it. */
    fun startHotspot() {
        if (web == null) return
        val spot = hotspot ?: LocalHotspot(getApplication()).also { it.onChange = ::refresh; hotspot = it }
        spot.start()
    }

    fun stopHotspot() { hotspot?.stop() }
    fun setReady(ready: Boolean) { host?.setReady(ready) }
    fun remove(playerId: String) { host?.remove(playerId) }
    fun selectGame(id: String) {
        val h = host ?: return
        h.selectGame(id)
        if (h.gameId != id) return
        prefs.edit { putString("game", id) }
        h.selectOption(prefs.getInt("option-$id", h.option))
    }

    fun selectOption(index: Int) {
        val h = host ?: return
        h.selectOption(index)
        prefs.edit { putInt("option-${h.gameId}", h.option) }
    }

    fun startGame() { host?.startGame() }
    fun endGame() { host?.endGame() }

    /**
     * Leaves the current game. A network this phone made for the other players stays on
     * (owner, 2026-11-20) so they need not rejoin it for the next game; it ends when the
     * host turns it off or closes the app.
     */
    fun leave() {
        clock.removeCallbacks(tick)
        host?.onChange = {}
        host?.close()
        hotspot?.onChange = {}
        web?.onStatus = {}
        if (web != null) {
            keptCode = host?.joinCode
            HostService.stop(getApplication())
        }
        host = null
        web = null
        refresh()
    }

    private fun refresh() {
        val h = host
        ui = when {
            h == null -> Ui.Home
            h.gameView != null -> Ui.Playing(HostSession.HOST_ID, h.players, h.gameId, h.startProblem, h.gameOver, hostPage(h))
            else -> Ui.Lobby(h.joinCode, HostSession.HOST_ID, h.players, h.error, h.gameId, h.option, h.startProblem, browser(h.joinCode))
        }
    }

    /** The page on this phone's own server, with the host's private key (never shown or sent anywhere). */
    private fun hostPage(h: HostSession): String? {
        val port = (web?.status as? WebHostTransport.Status.Running)?.port ?: return null
        return "http://127.0.0.1:$port/#host=${h.hostKey}"
    }

    private fun browser(code: String): Ui.Browser {
        val spot = hotspot?.state ?: LocalHotspot.State.Off
        val status = web?.status
        val address = if (spot is LocalHotspot.State.On) spot.address else addresses.firstOrNull()
        val problem = when {
            status is WebHostTransport.Status.Failed -> "${status.reason} Other players can't join this game."
            status !is WebHostTransport.Status.Running -> "Starting…"
            spot is LocalHotspot.State.On && address == null -> "Waiting for this phone's network to start…"
            address == null -> "This phone isn't on Wi-Fi. Join the room's Wi-Fi, or make a network from this phone."
            else -> null
        }
        val port = (status as? WebHostTransport.Status.Running)?.port
        val base = if (problem == null) "http://$address:$port" else null
        return Ui.Browser(base?.let { "$it/#$code" }, base, problem, spot, vpn)
    }

    /**
     * Whether a VPN app (Tailscale, a privacy VPN…) covers this app. Android then drops
     * every connection another phone makes to it, on any network; only the phone itself
     * can open the page. Found on the owner's phone, 2026-11-20.
     */
    private fun vpnOn(): Boolean {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java) ?: return false
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    }

    private fun dropHotspot() {
        hotspot?.onChange = {}
        hotspot?.stop()
        hotspot = null
    }

    override fun onCleared() {
        leave()
        dropHotspot()
    }

    private companion object {
        const val TICK_MS = 250L
        const val ADDRESS_CHECK_TICKS = 12
    }
}
