package com.movievault.app.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

/** Observes the active default network and requires both internet capability and validation. */
class NetworkMonitor(context: Context) {
    private val connectivityManager = context.applicationContext
        .getSystemService(ConnectivityManager::class.java)

    fun isOnline(): Boolean = connectivityManager.activeNetwork
        ?.let(connectivityManager::getNetworkCapabilities)
        ?.hasInternetAccess() == true

    fun observe(): Flow<Boolean> = callbackFlow {
        fun sendActiveNetworkState() {
            trySend(isOnline())
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = sendActiveNetworkState()

            override fun onLost(network: Network) = sendActiveNetworkState()

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val isActiveNetwork = connectivityManager.activeNetwork == network
                trySend(if (isActiveNetwork) capabilities.hasInternetAccess() else isOnline())
            }
        }

        sendActiveNetworkState()
        connectivityManager.registerDefaultNetworkCallback(callback)
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    private fun NetworkCapabilities.hasInternetAccess(): Boolean =
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** Kept as an alias for repository/worker call sites while the app adopts the NetworkMonitor name. */
typealias ConnectivityMonitor = NetworkMonitor
