package ir.hamedan.budgetmanagement.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

/** Alarms, reboot, app update and clock changes: run what is due and arm the next alarm. */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val operations = when (intent.action) {
            ReminderAlarms.ACTION_GOAL -> listOf(ReminderWorkScheduler.runGoalDeposits(context))
            ReminderAlarms.ACTION_REMINDERS,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> ReminderWorkScheduler.runDue(context, includeInactivity = true)
            else -> return
        }
        ReminderAlarms.armReminders(context)
        // Keeps the process alive until the work is stored.
        val pending = goAsync()
        val executor = Executors.newSingleThreadExecutor()
        executor.execute {
            runCatching { operations.forEach { it.result.get() } }
            pending.finish()
            executor.shutdown()
        }
    }
}
