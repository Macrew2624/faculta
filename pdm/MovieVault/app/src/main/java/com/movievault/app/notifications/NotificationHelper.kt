package com.movievault.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.movievault.app.R
import com.movievault.app.data.preferences.PreferencesRepository
import kotlinx.coroutines.flow.first

/** Creates MovieVault notifications and safely checks both app preference and OS permission. */
class NotificationHelper(context: Context) {
    private val appContext = context.applicationContext
    private val notificationManager = NotificationManagerCompat.from(appContext)

    fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MovieVault updates",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Movie collection synchronization and connectivity updates"
            }
            appContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    suspend fun showSyncSuccess(preferences: PreferencesRepository, eventId: String) {
        postIfEnabled(
            preferences = preferences,
            category = "sync",
            eventId = "success:$eventId",
            notificationId = SYNC_NOTIFICATION_ID,
            title = "MovieVault",
            message = "Your movie collection has been synchronized.",
        )
    }

    suspend fun showSyncFailure(preferences: PreferencesRepository, eventId: String) {
        postIfEnabled(
            preferences = preferences,
            category = "sync",
            eventId = "failure:$eventId",
            notificationId = SYNC_NOTIFICATION_ID,
            title = "MovieVault",
            message = "Synchronization failed. We will try again later.",
        )
    }

    suspend fun showConnectionRestored(preferences: PreferencesRepository, eventId: String) {
        postIfEnabled(
            preferences = preferences,
            category = "connection",
            eventId = eventId,
            notificationId = CONNECTION_NOTIFICATION_ID,
            title = "MovieVault",
            message = "Internet connection restored. Your movies can now synchronize.",
        )
    }

    private suspend fun postIfEnabled(
        preferences: PreferencesRepository,
        category: String,
        eventId: String,
        notificationId: Int,
        title: String,
        message: String,
    ) {
        if (!preferences.notificationsEnabled.first() || !hasNotificationPermission()) return
        if (!preferences.claimNotificationEvent(category, eventId)) return

        createChannel()
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_movievault_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()

        // Android 13 can revoke permission while background work is running.
        runCatching { notificationManager.notify(notificationId, notification) }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            notificationManager.areNotificationsEnabled()
    }

    companion object {
        private const val CHANNEL_ID = "movievault_updates"
        private const val SYNC_NOTIFICATION_ID = 1_001
        private const val CONNECTION_NOTIFICATION_ID = 1_002
    }
}
