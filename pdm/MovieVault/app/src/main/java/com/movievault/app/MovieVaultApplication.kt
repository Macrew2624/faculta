package com.movievault.app

import android.app.Application
import com.movievault.app.data.preferences.PreferencesRepository
import com.movievault.app.network.MovieSyncScheduler
import com.movievault.app.network.NetworkMonitor
import com.movievault.app.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Keeps network transition monitoring active while activities are in the background. */
class MovieVaultApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val preferences = PreferencesRepository(applicationContext)
        val scheduler = MovieSyncScheduler(applicationContext)
        val notifications = NotificationHelper(applicationContext)
        val networkMonitor = NetworkMonitor(applicationContext)

        scheduler.schedulePeriodicSync()
        notifications.createChannel()

        applicationScope.launch {
            var previousOnline = preferences.lastKnownNetworkOnline.first()
            networkMonitor.observe().collect { isOnline ->
                if (previousOnline == false && isOnline) {
                    scheduler.enqueueOnConnectivity()
                    notifications.showConnectionRestored(preferences, System.currentTimeMillis().toString())
                }
                if (previousOnline != isOnline) preferences.setLastKnownNetworkOnline(isOnline)
                previousOnline = isOnline
            }
        }
    }

    override fun onTerminate() {
        applicationScope.cancel()
        super.onTerminate()
    }
}
