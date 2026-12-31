package ir.hamedan.budgetmanagement

import ir.hamedan.budgetmanagement.data.local.models.SyncIssueEntity
import ir.hamedan.budgetmanagement.data.notification.NotificationHelper
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import ir.hamedan.budgetmanagement.data.preferences.NotificationPreferences
import ir.hamedan.budgetmanagement.di.AppContainer
import ir.hamedan.budgetmanagement.data.notification.AppNotificationManager
import ir.hamedan.budgetmanagement.platform.locale.ShortcutsHelper
import ir.hamedan.budgetmanagement.worker.DebtDueReminderWorker
import ir.hamedan.budgetmanagement.worker.InactivityReminderWorker
import ir.hamedan.budgetmanagement.worker.MonthlyGoalDepositWorker
import ir.hamedan.budgetmanagement.worker.ProfileOccasionWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class BudgetApp : Application() {
    @Volatile
    var isAppInForeground: Boolean = false

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ir.hamedan.budgetmanagement.data.draft.DraftStore.init(this)
        NotificationPreferences.ensureDefaultsInitialized(this)
        AppNotificationManager.createChannel(this)
        // NOTE: "last opened" is deliberately NOT recorded here. Application.onCreate also runs when
        // WorkManager starts the process in the background for a worker; that is not user activity.
        // It is recorded in MainActivity.onStart() (see AppUsagePreferences.markOpened).
        // Launcher shortcuts follow the in-app language, not the system language.
        CoroutineScope(Dispatchers.IO).launch { ShortcutsHelper.update(this@BudgetApp) }
        CoroutineScope(Dispatchers.IO).launch { announceSyncConflicts() }
        // A build that is too old stays quiet until it is updated.
        if (container.authRepository.isAuthenticated() && !container.appUpdateManager.isBlocked()) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    // Synchronizes first, then seeds only a brand-new account.
                    seedDefaultCategoriesIfNeeded()
                }.onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    // Offline or a transient server problem is normal at startup; the periodic sync retries.
                    android.util.Log.w("BudgetApp", "Startup seed/sync failed", e)
                }
            }
        }
        scheduleWorkers()
        container.syncScheduler.schedulePeriodic()
        observeConnectivity()
    }

    /**
     * Runs a sync (which also validates the session) every time the device gets a working
     * internet connection. A device that was removed from the account while it was offline
     * therefore learns about it right away, instead of at the next periodic sync, and the
     * navigation guard sends it to the login screen from whatever screen it is on.
     */
    private fun observeConnectivity() {
        val connectivityManager = getSystemService(ConnectivityManager::class.java) ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                private var validatedNetwork: Network? = null

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (validated && validatedNetwork != network) {
                        validatedNetwork = network
                        if (container.authRepository.isAuthenticated()) {
                            container.syncScheduler.enqueueNow()
                        }
                    } else if (!validated && validatedNetwork == network) {
                        validatedNetwork = null
                    }
                }

                override fun onLost(network: Network) {
                    if (validatedNetwork == network) validatedNetwork = null
                }
            })
        }
    }

    /** Pulls the account's data, then creates the built-in categories if it never had any. */
    suspend fun seedDefaultCategoriesIfNeeded() = withContext(Dispatchers.IO) {
        container.defaultCategorySeeder.seedIfNeeded()
        // Guests never synchronize, so the duplicate-category repair also runs here.
        container.syncGate.exclusive { container.uncategorizedMerge.run() }
    }

    /** Tells the user when one of their edits was replaced; the tag makes each one appear once. */
    private suspend fun announceSyncConflicts() {
        runCatching {
            container.database.syncIssueDao().observeAll().collect { issues ->
                issues.filter { it.kind == SyncIssueEntity.CONFLICT }.forEach { issue ->
                    NotificationHelper.send(
                        context = this,
                        notificationType = NotificationType.TRANSACTION_EDIT,
                        type = "WARNING",
                        titleFa = "تغییر همزمان در دو دستگاه",
                        titleEn = "Changed on two devices",
                        descFa = "یک تغییر این دستگاه جایگزین شد. در تنظیمات بررسی کنید.",
                        descEn = "A change made on this device was replaced. Review it in Settings.",
                        tag = "SYNC_CONFLICT_${issue.id}_${issue.createdAt}"
                    )
                }
            }
        }
    }

    private fun scheduleWorkers() {
        val workManager = WorkManager.getInstance(this)

        // واریز خودکار ماهانه
        val monthlyWork = PeriodicWorkRequestBuilder<MonthlyGoalDepositWorker>(
            1, TimeUnit.DAYS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            "monthly_goal_deposit",
            ExistingPeriodicWorkPolicy.KEEP,
            monthlyWork
        )

        // یادآوری عدم فعالیت
        val inactivityWork = PeriodicWorkRequestBuilder<InactivityReminderWorker>(
            1, TimeUnit.DAYS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            "inactivity_reminder",
            ExistingPeriodicWorkPolicy.KEEP,
            inactivityWork
        )

        // یادآوری سررسید بدهی/طلب (اقساطی و غیراقساطی): ۷، ۳ و ۱ روز مانده به سررسید،
        // حتی وقتی برنامه بسته است. دو بار در روز اجرا می‌شود تا یک اجرای ازدست‌رفته
        // (گوشی خاموش/Doze) در اجرای بعدی جبران شود؛ تکرار اعلان با DebtDueReminderState جلوگیری می‌شود.
        val debtDueReminderWork = PeriodicWorkRequestBuilder<DebtDueReminderWorker>(
            12, TimeUnit.HOURS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            DebtDueReminderWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            debtDueReminderWork
        )

        // مناسبت‌های شخصی پروفایل: تولد و مناسبت‌های جنسیتی.
        val profileOccasionWork = PeriodicWorkRequestBuilder<ProfileOccasionWorker>(
            1, TimeUnit.DAYS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            "profile_occasion_notifications",
            ExistingPeriodicWorkPolicy.KEEP,
            profileOccasionWork
        )
    }
}