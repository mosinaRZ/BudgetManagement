package ir.hamedan.budgetmanagement.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.domain.ledger.GoalSchedule
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Wakes [MonthlyGoalDepositWorker] at the time the user chose. The daily periodic run stays as a
 * safety net (for example when the balance was too low at the scheduled moment).
 *
 * WorkManager survives reboots and needs no permission, but it is not an exact alarm: Android may
 * delay the run by some minutes while the phone is idle. The recorded transaction always carries
 * the scheduled time.
 */
object GoalDepositScheduler {
    internal const val DUE_NOW = "goal_deposit_due_now"
    private const val AT_PREFIX = "goal_deposit_at_"

    fun schedule(context: Context, goals: List<SavingGoalEntity>) {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val moments = goals.mapNotNull { GoalSchedule.nextDue(it, now, zone)?.atZone(zone)?.toInstant() }
        val workManager = WorkManager.getInstance(context)

        if (moments.any { !it.isAfter(now) }) {
            workManager.enqueueUniqueWork(
                DUE_NOW, ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<MonthlyGoalDepositWorker>().build()
            )
        }
        val next = moments.filter { it.isAfter(now) }.minOrNull() ?: return
        ReminderAlarms.armGoalDeposit(context, next.toEpochMilli() + 1_000L)
        // One name per instant: a running worker can schedule its successor without cancelling itself.
        workManager.enqueueUniqueWork(
            AT_PREFIX + next.toEpochMilli() / 60_000L, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<MonthlyGoalDepositWorker>()
                .setInitialDelay(next.toEpochMilli() - now.toEpochMilli() + 1_000L, TimeUnit.MILLISECONDS)
                .build()
        )
    }

    /** The fields that decide when the next run is needed. */
    fun key(goals: List<SavingGoalEntity>): List<Any> = goals.map {
        listOf(it.id, it.monthlyAmount, it.depositDay, it.depositMinute, it.depositScheduledAt, it.lastAutoDepositTimestamp)
    }
}
