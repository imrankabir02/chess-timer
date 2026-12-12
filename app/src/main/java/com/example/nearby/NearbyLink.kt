package com.example.nearby

import android.Manifest
import android.os.Build
import kotlinx.coroutines.flow.Flow

/**
 * A two-phone connection. The game code only ever talks to this interface, so the radio layer can
 * be swapped out, and replaced by a fake in tests.
 */
interface NearbyLink {
    val events: Flow<LinkEvent>

    /** Makes this phone visible to others as a game they can join. */
    fun startHosting(localName: String)

    /** Starts looking for phones that are hosting a game. */
    fun startDiscovering(localName: String)

    /** Asks a found phone to connect. */
    fun connect(endpointId: String)

    /** Sends one line of text to the connected phone. Does nothing when not connected. */
    fun send(text: String)

    /** Drops every connection and stops advertising and discovery. */
    fun stop()
}

sealed interface LinkEvent {
    data class Found(val endpointId: String, val name: String) : LinkEvent
    data class Lost(val endpointId: String) : LinkEvent

    /** A connection is being set up; both phones show the same [digits] so players can check. */
    data class Authenticating(val name: String, val digits: String) : LinkEvent
    data class Connected(val endpointId: String, val name: String) : LinkEvent
    data class Disconnected(val endpointId: String) : LinkEvent
    data class Received(val text: String) : LinkEvent
    data class Failed(val reason: String) : LinkEvent
}

/** The runtime permissions nearby play needs on this version of Android. */
object NearbyPermissions {
    fun required(sdk: Int = Build.VERSION.SDK_INT): List<String> = buildList {
        if (sdk >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            // Before Android 13, finding Bluetooth and Wi-Fi devices counts as a location request.
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
}
