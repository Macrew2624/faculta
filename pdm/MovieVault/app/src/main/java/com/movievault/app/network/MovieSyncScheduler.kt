package com.movievault.app.network

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import androidx.lifecycle.Observer

data class SyncWorkState(
    val isRunning: Boolean = false,
    val isQueued: Boolean = false,
    val lastError: String? = null,
)

/** Schedules durable connected-network syncs without creating duplicate jobs. */
class MovieSyncScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Called on application launch; KEEP preserves the existing periodic schedule. */
    fun schedulePeriodicSync() {
        val request = PeriodicWorkRequestBuilder<MovieSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setInputData(workDataOf(MovieSyncWorker.KEY_PERIODIC to true))
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Triggered after local edits; APPEND_OR_REPLACE coalesces with durable work sequencing. */
    fun enqueue() {
        val request = OneTimeWorkRequestBuilder<MovieSyncWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** User initiated one-time synchronization from Settings. */
    fun enqueueNow() {
        val request = OneTimeWorkRequestBuilder<MovieSyncWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(MovieSyncWorker.KEY_MANUAL to true))
            .build()
        workManager.enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    /** A connectivity transition should request one sync, while duplicate callbacks are ignored. */
    fun enqueueOnConnectivity() {
        val request = OneTimeWorkRequestBuilder<MovieSyncWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun observeWorkState(): Flow<SyncWorkState> = combine(
        observeWorkInfos(ONE_TIME_WORK_NAME),
        observeWorkInfos(PERIODIC_WORK_NAME),
    ) { oneTime, periodic ->
            val workInfos = oneTime + periodic
            SyncWorkState(
                isRunning = workInfos.any { it.state == WorkInfo.State.RUNNING },
                isQueued = oneTime.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED },
                lastError = workInfos.asReversed().firstNotNullOfOrNull { info ->
                    info.outputData.getString(MovieSyncWorker.KEY_ERROR)
                },
            )
        }

    private fun observeWorkInfos(name: String): Flow<List<WorkInfo>> = callbackFlow {
        val liveData = workManager.getWorkInfosForUniqueWorkLiveData(name)
        val observer = Observer<List<WorkInfo>> { workInfos -> trySend(workInfos) }
        liveData.observeForever(observer)
        awaitClose { liveData.removeObserver(observer) }
    }

    companion object {
        const val ONE_TIME_WORK_NAME = "movievault-one-time-sync"
        const val PERIODIC_WORK_NAME = "movievault-periodic-sync"
    }
}
