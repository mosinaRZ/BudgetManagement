package ir.hamedan.budgetmanagement.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.hamedan.budgetmanagement.BudgetApp
import ir.hamedan.budgetmanagement.data.network.ApiException
import ir.hamedan.budgetmanagement.data.notification.DeviceSecurityNotifier
import ir.hamedan.budgetmanagement.data.sync.SyncEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as BudgetApp
        if (!app.container.authRepository.isAuthenticated()) return Result.success()

        return try {
            when (val result = app.container.syncEngine.sync()) {
                SyncEngine.SyncResult.NotAuthenticated,
                SyncEngine.SyncResult.ReauthenticationRequired -> Result.success()
                is SyncEngine.SyncResult.Incomplete -> resumeLater(result.retryAfterMs)
                is SyncEngine.SyncResult.Success -> {
                    // A new account whose first sync failed gets its categories now.
                    app.container.defaultCategorySeeder.seedAfterSync()
                    // Device alerts are best-effort and must never change the sync outcome.
                    runCatching {
                        withContext(Dispatchers.IO) { DeviceSecurityNotifier.pollAndNotify(applicationContext) }
                    }
                    if (app.container.syncStateRepository.get().syncRequired) Result.retry()
                    else Result.success()
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: ApiException) {
            when {
                e.statusCode == 429 -> resumeLater(e.retryAfterSeconds?.let { it * 1_000L })
                e.statusCode in 500..599 -> Result.retry()
                e.statusCode == 0 -> Result.retry()
                else -> Result.failure()
            }
        } catch (_: java.io.IOException) {
            Result.retry()
        } catch (_: Exception) {
            // No endless retry for a deterministic error, but never report it as success.
            // The engine has recorded it for the sync status screen.
            Result.failure()
        }
    }

    /** Waits exactly as long as the server asked; without a hint, WorkManager's backoff applies. */
    private fun resumeLater(retryAfterMs: Long?): Result {
        if (retryAfterMs == null) return Result.retry()
        SyncScheduler(applicationContext).enqueueAfter(retryAfterMs)
        return Result.success()
    }
}