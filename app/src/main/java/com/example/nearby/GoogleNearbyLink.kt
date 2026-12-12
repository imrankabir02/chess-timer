package com.example.nearby

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Two-phone play over Google's Nearby Connections. It finds the other phone over Bluetooth Low
 * Energy, connects over Bluetooth, and moves the connection up to Wi-Fi Direct or a hotspot when it
 * can, all without an internet connection or a shared Wi-Fi network. Chess messages are tiny, so
 * Bluetooth alone is plenty; the upgrade just makes the link steadier.
 *
 * Needs Google Play services on both phones.
 */
class GoogleNearbyLink(context: Context) : NearbyLink {

    private val client: ConnectionsClient = Nearby.getConnectionsClient(context.applicationContext)
    private val channel = Channel<LinkEvent>(Channel.UNLIMITED)
    override val events: Flow<LinkEvent> = channel.receiveAsFlow()

    private var localName: String = "Player"
    private var connectedId: String? = null
    private val pendingNames = mutableMapOf<String, String>()

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            channel.trySend(LinkEvent.Received(bytes.toString(Charsets.UTF_8)))
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val connections = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            pendingNames[endpointId] = info.endpointName
            channel.trySend(LinkEvent.Authenticating(info.endpointName, info.authenticationDigits))
            // Only one game at a time: a second phone knocking while we are busy is turned away.
            if (connectedId != null) {
                client.rejectConnection(endpointId)
                return
            }
            client.acceptConnection(endpointId, payloads)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val name = pendingNames.remove(endpointId) ?: "Opponent"
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    connectedId = endpointId
                    // Nobody else should find or join this phone once the game is on.
                    client.stopAdvertising()
                    client.stopDiscovery()
                    channel.trySend(LinkEvent.Connected(endpointId, name))
                }
                ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED ->
                    channel.trySend(LinkEvent.Failed("$name is already in a game."))
                else ->
                    channel.trySend(LinkEvent.Failed("Couldn't connect to $name. Try again."))
            }
        }

        override fun onDisconnected(endpointId: String) {
            if (endpointId == connectedId) connectedId = null
            channel.trySend(LinkEvent.Disconnected(endpointId))
        }
    }

    private val discovery = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId == SERVICE_ID) {
                channel.trySend(LinkEvent.Found(endpointId, info.endpointName))
            }
        }

        override fun onEndpointLost(endpointId: String) {
            channel.trySend(LinkEvent.Lost(endpointId))
        }
    }

    override fun startHosting(localName: String) {
        this.localName = localName
        val options = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
        client.startAdvertising(localName, SERVICE_ID, connections, options)
            .addOnFailureListener { error -> channel.trySend(LinkEvent.Failed(explain(error))) }
    }

    override fun startDiscovering(localName: String) {
        this.localName = localName
        val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        client.startDiscovery(SERVICE_ID, discovery, options)
            .addOnFailureListener { error -> channel.trySend(LinkEvent.Failed(explain(error))) }
    }

    override fun connect(endpointId: String) {
        client.requestConnection(localName, endpointId, connections)
            .addOnFailureListener { error -> channel.trySend(LinkEvent.Failed(explain(error))) }
    }

    override fun send(text: String) {
        val target = connectedId ?: return
        client.sendPayload(target, Payload.fromBytes(text.toByteArray(Charsets.UTF_8)))
    }

    override fun stop() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        connectedId = null
        pendingNames.clear()
    }

    private fun explain(error: Exception): String {
        val code = (error as? com.google.android.gms.common.api.ApiException)?.statusCode
        if (code != null &&
            ConnectionsStatusCodes.getStatusCodeString(code).startsWith("MISSING_PERMISSION")
        ) {
            return "Allow nearby devices for this app, then try again."
        }
        return when (code) {
            ConnectionsStatusCodes.STATUS_ALREADY_ADVERTISING,
            ConnectionsStatusCodes.STATUS_ALREADY_DISCOVERING -> "Already searching."
            ConnectionsStatusCodes.STATUS_BLUETOOTH_ERROR ->
                "Bluetooth isn't working. Turn it off and on, then try again."
            else -> "Nearby play isn't available on this phone right now."
        }
    }

    companion object {
        /** Both phones must use the same id to see each other; it never changes between versions. */
        const val SERVICE_ID = "com.example.chesstimer.nearby"

        /** Exactly two phones, connected straight to each other, with the fastest link they share. */
        private val STRATEGY = Strategy.P2P_POINT_TO_POINT
    }
}
