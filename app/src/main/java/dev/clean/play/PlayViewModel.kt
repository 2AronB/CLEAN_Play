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
import dev.clean.play.game.BidGame
import dev.clean.play.game.Bluff
import dev.clean.play.game.Charades
import dev.clean.play.game.CrazyEights
import dev.clean.play.game.Games
import dev.clean.play.game.Impostor
import dev.clean.play.game.LiarsDice
import dev.clean.play.game.Telephone
import dev.clean.play.game.Vote
import dev.clean.play.net.CombinedHostTransport
import dev.clean.play.net.FoundHost
import dev.clean.play.net.LocalHotspot
import dev.clean.play.net.NearbyClientTransport
import dev.clean.play.net.NearbyHostTransport
import dev.clean.play.net.WebHostTransport
import dev.clean.play.session.ClientSession
import dev.clean.play.session.HostSession
import dev.clean.play.session.MAX_NAME_LENGTH
import dev.clean.play.session.Player
import dev.clean.play.session.PracticeTable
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
        /** The host's pick from the game's setting, e.g. difficulty. */
        val option: Int,
        /** Host only: why the game cannot start yet; null when it can. */
        val startProblem: String?,
        /** Host only, real games only: how players without the app get in (D-041). */
        val browser: Browser? = null,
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
        val isHost: Boolean,
        val myId: String,
        val players: List<Player>,
        val gameId: String,
        /** This phone's own view of the game, in the game's text form. */
        val view: String,
        /** When this view arrived (SystemClock.elapsedRealtime), so a game clock can count on from it. */
        val viewAt: Long,
        /** Host only: why "Play again" is not possible; null when it is. */
        val startProblem: String?,
        /** Host only: the game has finished (used for games the app does not read itself). */
        val over: Boolean = false,
        /** Host only, page-only games (D-043): the page inside the app that plays the host's seat. */
        val pageUrl: String? = null,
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
 * player's name and last-used settings (Q-7). The rejoin key is random, private to the host, and lasts only
 * while the app is open.
 */
class PlayViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val rejoinKey = UUID.randomUUID().toString()
    private var host: HostSession? = null
    /** Players in a web browser (D-041); only while hosting a real game. */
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
    private var client: ClientSession? = null

    /** Set while a practice table is open: every player is on this phone (R-011). */
    private var table: PracticeTable? = null
    private var seat = 0

    /** What the seat switcher shows. [seat] 0 is the host. */
    data class Practice(val names: List<String>, val seat: Int, val canDisconnect: Boolean)
    var practice by mutableStateOf<Practice?>(null); private set

    // Which session the person holding the phone is acting as right now.
    private val actingHost: HostSession? get() = host.takeIf { table == null || seat == 0 }
    private val actingClient: ClientSession? get() = table?.let { it.client(seat) } ?: client.takeIf { table == null }
    private var pingCount = 0

    var name by mutableStateOf(prefs.getString("name", "") ?: ""); private set
    var ui by mutableStateOf<Ui>(Ui.Home); private set

    fun updateName(value: String) {
        name = value.filter { it >= ' ' }.take(MAX_NAME_LENGTH)
        prefs.edit { putString("name", name.trim()) }
    }

    /** Per-phone display setting (D-019); never sent to other phones. */
    var colourblind by mutableStateOf(prefs.getBoolean("colourblind", false)); private set

    fun updateColourblind(on: Boolean) {
        colourblind = on
        prefs.edit { putBoolean("colourblind", on) }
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
        val browser = WebHostTransport(page, post = { clock.post(it) }, games = WEB_GAMES, preferredPort = keptPort ?: WebHostTransport.DEFAULT_PORT)
        browser.onStatus = {
            (browser.status as? WebHostTransport.Status.Running)?.let { keptPort = it.port }
            refresh()
        }
        web = browser
        hotspot?.onChange = ::refresh
        addresses = WebHostTransport.localAddresses().map { it.second }
        vpn = vpnOn()
        val transport = CombinedHostTransport(listOf(NearbyHostTransport(getApplication(), gentle = hotspot?.state is LocalHotspot.State.On), browser))
        host = HostSession(transport, cleanName(name), SecureRandom().asKotlinRandom(), code = keptCode).also {
            it.onChange = ::refresh
            // A page-only game needs this phone's page running, for the host's own seat.
            it.hostCanShow = { id -> Games.byId(id)?.webOnly != true || browser.status is WebHostTransport.Status.Running }
            it.start()
        }
        // Last-used settings: the game and difficulty picked last time.
        selectGame(prefs.getString("game", null) ?: Games.all.first().id)
        lastTick = SystemClock.elapsedRealtime()
        clock.postDelayed(tick, TICK_MS)
        HostService.start(getApplication())
        refresh()
    }

    /** Opens a table with [players] seats, all on this phone. Needs no permission and no radio. */
    fun practice(players: Int) {
        leave()
        val opened = PracticeTable(cleanName(name), players, SecureRandom().asKotlinRandom())
        table = opened
        seat = 0
        host = opened.host
        lastCode = opened.host.joinCode
        opened.host.onChange = ::refresh
        opened.clients.forEach { it.onChange = ::refresh }
        selectGame(prefs.getString("game", null) ?: Games.all.first().id)
        lastTick = SystemClock.elapsedRealtime()
        clock.postDelayed(tick, TICK_MS)
        refresh()
    }

    /** Practice table: look at (and act as) another seat. */
    fun showSeat(index: Int) {
        if (index !in 0 until (table?.seats ?: 0)) return
        seat = index
        refresh()
    }

    /** Practice table: break the shown player's connection, as if their phone dropped out. */
    fun disconnectSeat() { table?.drop(seat) }

    fun find() {
        leave()
        dropHotspot() // joining someone else's game: this phone's own network would get in the way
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
        actingClient?.join(hostId, code)
    }

    fun resetCode() { host?.resetCode() }

    /** Host: make a private Wi-Fi network on this phone for browser players, or stop it. */
    fun startHotspot() {
        if (web == null) return
        val spot = hotspot ?: LocalHotspot(getApplication()).also { it.onChange = ::refresh; hotspot = it }
        spot.start()
    }

    fun stopHotspot() { hotspot?.stop() }
    fun searchAgain() { actingClient?.searchAgain() }
    fun setReady(ready: Boolean) { actingHost?.setReady(ready); actingClient?.setReady(ready) }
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
    fun endGame() {
        host?.endGame()
        // Practice table: the simulated players are always ready for the next game.
        table?.let { open -> open.clients.forEach { it.setReady(true) } }
    }
    fun move(data: String) { actingHost?.move(data); actingClient?.move(data) }

    fun ping() {
        val text = "Test ${++pingCount}"
        actingHost?.ping(text)
        actingClient?.ping(text)
    }

    /**
     * Leaves the current game. A network this phone made for browser players stays on
     * (owner, 2026-11-20) so they need not rejoin it for the next game; it ends when the
     * host turns it off, joins someone else's game, or closes the app.
     */
    fun leave() {
        clock.removeCallbacks(tick)
        host?.onChange = {}
        client?.onChange = {}
        table?.let { open -> open.clients.forEach { it.onChange = {} } }
        table?.close() ?: host?.close()
        hotspot?.onChange = {}
        web?.onStatus = {}
        if (web != null) {
            keptCode = host?.joinCode
            HostService.stop(getApplication())
        }
        client?.close()
        host = null
        web = null
        client = null
        table = null
        seat = 0
        stamps.clear()
        refresh()
    }

    /** Per seat: the last view and when it arrived, so a game clock can count on from it. */
    private val stamps = mutableMapOf<Int, Pair<String?, Long>>()

    private fun stamp(seat: Int, view: String?): Long {
        val old = stamps[seat]
        if (old != null && old.first == view) return old.second
        return SystemClock.elapsedRealtime().also { stamps[seat] = view to it }
    }

    private fun refresh() {
        val open = table
        if (open != null) {
            stamp(0, open.host.gameView)
            open.clients.forEachIndexed { i, session -> stamp(i + 1, session.gameView) }
        }
        val h = actingHost
        val c = actingClient
        val hostView = h?.gameView
        val clientGame = c?.gameId
        val clientView = c?.gameView
        val viewAt = stamp(seat, hostView ?: clientView)
        practice = open?.let { t ->
            Practice(
                names = listOf(t.host.players.first().name) + (2..t.seats).map { "Player $it" },
                seat = seat,
                canDisconnect = c?.status == ClientSession.Status.IN_LOBBY,
            )
        }
        ui = when {
            h != null && hostView != null -> Ui.Playing(true, HostSession.HOST_ID, h.players, h.gameId, hostView, viewAt, h.startProblem, h.gameOver, hostPage(h))
            h != null -> Ui.Lobby(true, h.joinCode, HostSession.HOST_ID, h.players, h.pings, h.error, h.gameId, h.option, h.startProblem, browser(h.joinCode))
            c != null && c.status == ClientSession.Status.IN_LOBBY && clientGame != null && clientView != null ->
                Ui.Playing(false, c.myId.orEmpty(), c.players, clientGame, clientView, viewAt, null)
            c != null && c.status == ClientSession.Status.IN_LOBBY ->
                Ui.Lobby(false, null, c.myId.orEmpty(), c.players, c.pings, c.error, c.lobbyGame, c.lobbyOption, null)
            c != null -> Ui.Finding(c.status, c.hosts, c.rejectReason, c.error)
            else -> Ui.Home
        }
    }

    /** The page on this phone's own server, with the host's private key (never shown or sent anywhere). */
    private fun hostPage(h: HostSession): String? {
        if (Games.byId(h.gameId)?.webOnly != true) return null
        val port = (web?.status as? WebHostTransport.Status.Running)?.port ?: return null
        return "http://127.0.0.1:$port/#host=${h.hostKey}"
    }

    private fun browser(code: String): Ui.Browser? {
        val server = web ?: return null
        val spot = hotspot?.state ?: LocalHotspot.State.Off
        val status = server.status
        val address = if (spot is LocalHotspot.State.On) spot.address else addresses.firstOrNull()
        val problem = when {
            status is WebHostTransport.Status.Failed -> "${status.reason} Players without the app can't join this game."
            status is WebHostTransport.Status.Starting -> "Starting…"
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
        /** The games the browser page can draw so far (W1 prototype: Liar's Dice only). */
        val WEB_GAMES = setOf(LiarsDice.id, CrazyEights.id, Impostor.id, Vote.id, Telephone.id, Bluff.id, BidGame.id, Charades.id)
    }
}
