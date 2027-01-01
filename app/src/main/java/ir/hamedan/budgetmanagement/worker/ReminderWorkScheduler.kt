package ir.hamedan.budgetmanagement.worker

import androidx.work.OutOfQuotaPolicy
import androidx.work.Operation
import androidx.work.OneTimeWorkRequest
import androidx.work.ExistingWorkPolicy
import android.os.Build
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * The periodic local jobs. UPDATE (not KEEP) so a changed interval or setting also reaches
 * installs that already have the work enqueued, without resetting its schedule. The unique names
 * must stay as they are, or existing installs would run each job twice.
 */
object ReminderWorkScheduler {

    fun schedule(context: Context) {
        ReminderAlarms.armReminders(context)
        val workManager = WorkManager.getInstance(context)
        periodic<MonthlyGoalDepositWorker>(workManager, "monthly_goal_deposit", 12)
        periodic<InactivityReminderWorker>(workManager, "inactivity_reminder", 12)
        // Several runs a day: a run delayed by Doze is caught up the same day.
        periodic<DebtDueReminderWorker>(workManager, DebtDueReminderWorker.UNIQUE_WORK_NAME, 6)
        periodic<ProfileOccasionWorker>(workManager, "profile_occasion_notifications", 6)
    }

    /** Runs the due checks now; each one is safe to repeat. Inactivity is skipped while the app is opening. */
    fun runDue(context: Context, includeInactivity: Boolean = false): List<Operation> = buildList {
        add(runGoalDeposits(context))
        add(once<DebtDueReminderWorker>(context, "debt_due_now"))
        add(once<ProfileOccasionWorker>(context, "profile_occasion_now"))
        if (includeInactivity) add(once<InactivityReminderWorker>(context, "inactivity_now"))
    }

    fun runGoalDeposits(context: Context): Operation =
        once<MonthlyGoalDepositWorker>(context, GoalDepositScheduler.DUE_NOW)

    private inline fun <reified W : ListenableWorker> once(context: Context, name: String): Operation {
        val request = OneTimeWorkRequest.Builder(W::class.java)
        // Expedited work starts even when an alarm woke an idle device. Before Android 12 it
        // would need a foreground notification, so older versions use ordinary work.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            request.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
        return WorkManager.getInstance(context)
            .enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, request.build())
    }

    private inline fun <reified W : ListenableWorker> periodic(workManager: WorkManager, name: String, hours: Long) {
        workManager.enqueueUniquePeriodicWork(
            name,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequest.Builder(W::class.java, hours, TimeUnit.HOURS).build()
        )
    }
}
