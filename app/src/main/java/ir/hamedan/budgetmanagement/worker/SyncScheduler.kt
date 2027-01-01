package ir.hamedan.budgetmanagement.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class SyncScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    private val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun enqueueNow() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                androidx.work.BackoffPolicy.EXPONENTIAL,
                30,
                TimeUnit.SECONDS
            )
            .build()
        // KEEP alone let a sync that was backing off (up to hours) swallow every new request.
        scope.launch {
            lock.withLock {
                val infos = runCatching { workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_ONE_TIME).first() }
                    .getOrDefault(emptyList())
                workManager.enqueueUniqueWork(UNIQUE_ONE_TIME, policyFor(infos.map { it.state to it.runAttemptCount }), request)
            }
        }
    }

    /** Continues a sync the server asked to wait for. */
    fun enqueueAfter(delayMs: Long) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(UNIQUE_RESUME, ExistingWorkPolicy.REPLACE, request)
    }

    fun schedulePeriodic() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    companion object {
        /**
         * Waiting for a retry: start over now. Running: queue one follow-up, because the run may
         * already be past the change that asked for this sync. Otherwise one request is enough.
         */
        internal fun policyFor(unique: List<Pair<WorkInfo.State, Int>>): ExistingWorkPolicy = when {
            unique.any { it.first == WorkInfo.State.ENQUEUED && it.second > 0 } -> ExistingWorkPolicy.REPLACE
            unique.any { it.first == WorkInfo.State.BLOCKED } -> ExistingWorkPolicy.KEEP
            unique.any { it.first == WorkInfo.State.RUNNING } -> ExistingWorkPolicy.APPEND_OR_REPLACE
            else -> ExistingWorkPolicy.KEEP
        }

        private const val UNIQUE_ONE_TIME = "account_sync_now"
        private const val UNIQUE_RESUME = "account_sync_resume"
        private const val UNIQUE_PERIODIC = "account_sync_periodic"
    }
}