package dev.clean.play.net

import android.content.Context
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy

/**
 * The real radios, via Google Nearby Connections (D-012). Star layout: the host is the
 * hub and every other phone connects only to it. Works with no internet and no router.
 * This is the only file that touches the Nearby library.
 *
 * Connections are accepted automatically on both sides; anyone nearby with the app can
 * join a lobby, and the host can remove them. A matching-code check is a later option.
 */
private const val SERVICE_ID = "dev.clean.play"
private val STRATEGY = Strategy.P2P_STAR

private fun describe(e: Exception): String =
    if (e is ApiException) "${ConnectionsStatusCodes.getStatusCodeString(e.statusCode)} (code ${e.statusCode})"
    else e.message ?: e.javaClass.simpleName

/**
 * [gentle]: Nearby may not switch this phone's Wi-Fi around to speed up links. Used while
 * this phone runs its own network for browser players, which a Wi-Fi switch would end
 * (seen on the emulator, 2026-11-20). Phones then talk over Bluetooth, which is enough
 * for these small messages.
 */
class NearbyHostTransport(context: Context, private val gentle: Boolean = false) : HostTransport {
    private val nearby = Nearby.getConnectionsClient(context.applicationContext)
    private var listener: HostListener? = null

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            payload.asBytes()?.let { listener?.onMessage(endpointId, it) }
        }
        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    private val lifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            nearby.acceptConnection(endpointId, payloads)
        }
        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) listener?.onPeerConnected(endpointId)
        }
        override fun onDisconnected(endpointId: String) {
            listener?.onPeerDisconnected(endpointId)
        }
    }

    override fun start(hostName: String, listener: HostListener) {
        this.listener = listener
        val options = AdvertisingOptions.Builder().setStrategy(STRATEGY).setDisruptiveUpgrade(!gentle).build()
        nearby.startAdvertising(hostName, SERVICE_ID, lifecycle, options)
            .addOnFailureListener { this.listener?.onError("Could not start hosting: ${describe(it)}") }
    }

    override fun send(peerId: String, bytes: ByteArray) {
        nearby.sendPayload(peerId, Payload.fromBytes(bytes))
    }

    override fun disconnect(peerId: String) = nearby.disconnectFromEndpoint(peerId)

    override fun stop() {
        listener = null
        nearby.stopAdvertising()
        nearby.stopAllEndpoints()
    }
}

class NearbyClientTransport(context: Context) : ClientTransport {
    private val nearby = Nearby.getConnectionsClient(context.applicationContext)
    private var listener: ClientListener? = null
    private var connectedHost: String? = null

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            payload.asBytes()?.let { listener?.onMessage(it) }
        }
        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId == SERVICE_ID) listener?.onHostFound(FoundHost(endpointId, info.endpointName))
        }
        override fun onEndpointLost(endpointId: String) {
            listener?.onHostLost(endpointId)
        }
    }

    private val lifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            nearby.acceptConnection(endpointId, payloads)
        }
        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                connectedHost = endpointId
                listener?.onConnected()
            } else {
                listener?.onConnectFailed("Could not join: ${ConnectionsStatusCodes.getStatusCodeString(result.status.statusCode)}")
            }
        }
        override fun onDisconnected(endpointId: String) {
            if (connectedHost == endpointId) {
                connectedHost = null
                listener?.onDisconnected()
            }
        }
    }

    override fun startDiscovery(listener: ClientListener) {
        this.listener = listener
        val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        nearby.startDiscovery(SERVICE_ID, discovery, options)
            .addOnFailureListener { this.listener?.onError("Could not search for games: ${describe(it)}") }
    }

    override fun stopDiscovery() = nearby.stopDiscovery()

    override fun connect(hostId: String, myName: String) {
        nearby.requestConnection(myName, hostId, lifecycle)
            .addOnFailureListener { listener?.onConnectFailed("Could not join: ${describe(it)}") }
    }

    override fun send(bytes: ByteArray) {
        connectedHost?.let { nearby.sendPayload(it, Payload.fromBytes(bytes)) }
    }

    /** Leaving on purpose: Nearby tells the host, and this phone gets no callback. */
    override fun disconnect() {
        connectedHost?.let { nearby.disconnectFromEndpoint(it) }
        connectedHost = null
    }

    override fun stop() {
        listener = null
        connectedHost = null
        nearby.stopDiscovery()
        nearby.stopAllEndpoints()
    }
}
