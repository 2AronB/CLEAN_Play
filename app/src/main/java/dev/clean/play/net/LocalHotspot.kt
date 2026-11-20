package dev.clean.play.net

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.SoftApConfiguration
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper

/**
 * A private Wi-Fi network made by the host phone, for rooms with no shared Wi-Fi (D-041).
 * Android's "local-only hotspot": no internet through it and no mobile data used; Android
 * picks the name and password. Needs the nearby-devices permission the app already asks
 * for when hosting, and no location.
 */
class LocalHotspot(context: Context) {
    sealed interface State {
        data object Off : State
        data object Starting : State
        /** [address] is this phone's address on the new network, once it is known. */
        data class On(val name: String, val password: String?, val address: String?) : State
        data class Failed(val reason: String) : State
    }

    var state: State = State.Off; private set
    var onChange: () -> Unit = {}

    private val app = context.applicationContext
    private val wifi = app.getSystemService(WifiManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var before: Set<String> = emptySet()
    private var polls = 0

    fun start() {
        if (state is State.Starting || state is State.On) return
        if (app.checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
            return set(State.Failed("CLEAN Play needs the nearby-devices permission for this."))
        }
        before = WebHostTransport.localAddresses().map { it.second }.toSet()
        set(State.Starting)
        try {
            wifi.startLocalOnlyHotspot(callback, main)
        } catch (e: RuntimeException) {
            set(State.Failed("This phone would not make a network: ${e.message ?: e.javaClass.simpleName}"))
        }
    }

    fun stop() {
        main.removeCallbacks(findAddress)
        reservation?.close()
        reservation = null
        if (state !is State.Off) set(State.Off)
    }

    private val callback = object : WifiManager.LocalOnlyHotspotCallback() {
        override fun onStarted(res: WifiManager.LocalOnlyHotspotReservation) {
            reservation = res
            val config = res.softApConfiguration
            val name = config.wifiSsid?.toString()?.removeSurrounding("\"").orEmpty()
            val password = config.passphrase.takeIf { config.securityType != SoftApConfiguration.SECURITY_TYPE_OPEN }
            set(State.On(name, password, null))
            polls = 0
            main.post(findAddress)
        }

        override fun onStopped() {
            // Android stopped it (for example when Wi-Fi was switched back on). The request
            // stays registered until the reservation is closed, and a new start would fail.
            main.removeCallbacks(findAddress)
            reservation?.close()
            reservation = null
            set(State.Off)
        }

        override fun onFailed(reason: Int) {
            set(State.Failed(when (reason) {
                ERROR_INCOMPATIBLE_MODE -> "Turn off this phone's normal hotspot first."
                ERROR_TETHERING_DISALLOWED -> "This phone does not allow it."
                ERROR_NO_CHANNEL -> "No free Wi-Fi channel. Try again in a moment."
                else -> "This phone could not make a network."
            }))
        }
    }

    // The new network's address appears a moment after it starts: it is the one that was not there before.
    private val findAddress = object : Runnable {
        override fun run() {
            val on = state as? State.On ?: return
            val all = WebHostTransport.localAddresses()
            val fresh = all.firstOrNull { it.second !in before }
                ?: all.firstOrNull { (nic, _) -> nic.startsWith("ap") || nic.startsWith("swlan") || nic == "wlan1" }.takeIf { polls >= MAX_POLLS }
            if (fresh != null) return set(on.copy(address = fresh.second))
            if (++polls <= MAX_POLLS) main.postDelayed(this, 500)
        }
    }

    private fun set(value: State) {
        state = value
        onChange()
    }

    private companion object { const val MAX_POLLS = 20 }
}
