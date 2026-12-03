package com.movievault.app.network

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.movievault.app.data.local.MovieDatabase
import com.movievault.app.data.preferences.PreferencesRepository
import com.movievault.app.repository.ApiMovieRepository
import com.movievault.app.repository.AuthenticationRequiredException
import com.movievault.app.repository.MovieApiException
import com.movievault.app.repository.RetryableSyncException
import com.movievault.app.data.local.PendingMovieOperation
import com.movievault.app.notifications.NotificationHelper
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MovieSyncWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = syncMutex.withLock {
        val preferences = PreferencesRepository(applicationContext)
        if (!preferences.hasUsableSession()) {
            // Keep the Room outbox intact. Periodic work will check again after the user signs in.
            val output = Data.Builder().putString(KEY_ERROR, "Sign in again to synchronize your movies.").build()
            return@withLock if (inputData.getBoolean(KEY_PERIODIC, false)) Result.success(output) else Result.failure(output)
        }
        val userId = preferences.userId.first() ?: return@withLock Result.success()
        val networkMonitor = NetworkMonitor(applicationContext)
        if (!networkMonitor.isOnline()) return@withLock Result.retry()
        val database = MovieDatabase.getInstance(applicationContext)
        val repository = ApiMovieRepository(
            api = NetworkModule.movieApi(preferences),
            movieDao = database.movieDao(),
            movieDatabase = database,
            tokenStore = preferences,
            connectivity = networkMonitor,
            scheduler = MovieSyncScheduler(applicationContext),
        )
        val notifications = NotificationHelper(applicationContext)
        notifications.createChannel()
        try {
            // A manual or periodic pass is an explicit safe retry point for retained failed rows.
            database.movieDao().retryFailedOperations(userId)
            repository.synchronizePendingChanges(userId)
            val operations = database.movieDao().getOperationsOnce(userId)
            val failures = operations.filter { it.status == PendingMovieOperation.FAILED }
            if (failures.isNotEmpty()) {
                val lastSync = preferences.lastSuccessfulSyncAt.first() ?: 0L
                val failedIds = failures.joinToString(",") { "${it.movieId}:${it.updatedAt}" }
                notifications.showSyncFailure(preferences, "$userId:$lastSync:$failedIds")
                return@withLock if (inputData.getBoolean(KEY_PERIODIC, false)) Result.success() else Result.failure(
                    Data.Builder().putString(KEY_ERROR, "Some movie changes could not be synchronized.").build(),
                )
            }
            if (operations.isEmpty()) {
                val completedAt = preferences.lastSuccessfulSyncAt.first() ?: System.currentTimeMillis()
                notifications.showSyncSuccess(preferences, "$userId:$completedAt")
            }
            Result.success()
        } catch (error: AuthenticationRequiredException) {
            val lastSync = preferences.lastSuccessfulSyncAt.first() ?: 0L
            notifications.showSyncFailure(preferences, "$userId:$lastSync:authentication")
            val result = Result.failure(Data.Builder().putString(KEY_ERROR, error.message).build())
            if (inputData.getBoolean(KEY_PERIODIC, false)) Result.success(Data.Builder().putString(KEY_ERROR, error.message).build()) else result
        } catch (error: RetryableSyncException) {
            handleNetworkFailure(preferences, notifications, userId, error.message)
        } catch (error: IOException) {
            handleNetworkFailure(preferences, notifications, userId, error.message)
        } catch (error: MovieApiException) {
            val lastSync = preferences.lastSuccessfulSyncAt.first() ?: 0L
            notifications.showSyncFailure(preferences, "$userId:$lastSync:${error.message}")
            if (inputData.getBoolean(KEY_PERIODIC, false)) Result.success() else Result.failure(
                Data.Builder().putString(KEY_ERROR, error.message).build(),
            )
        }
    }

    private suspend fun handleNetworkFailure(
        preferences: PreferencesRepository,
        notifications: NotificationHelper,
        userId: Long,
        detail: String?,
    ): Result {
        if (runAttemptCount < MAX_RETRIES) return Result.retry()
        val lastSync = preferences.lastSuccessfulSyncAt.first() ?: 0L
        notifications.showSyncFailure(preferences, "$userId:$lastSync:network")
        val output = Data.Builder()
            .putString(KEY_ERROR, detail ?: "Synchronization failed after several attempts.")
            .build()
        return if (inputData.getBoolean(KEY_PERIODIC, false)) Result.success(output) else Result.failure(output)
    }

    companion object {
        const val KEY_PERIODIC = "periodic_sync"
        const val KEY_MANUAL = "manual_sync"
        const val KEY_ERROR = "sync_error"
        private const val MAX_RETRIES = 5
        private val syncMutex = Mutex()
    }
}
