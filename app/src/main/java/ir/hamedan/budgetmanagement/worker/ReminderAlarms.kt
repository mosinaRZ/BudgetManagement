package ir.hamedan.budgetmanagement.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/**
 * Wakes the app at wall-clock times. WorkManager alone only promises "some time later": in Doze
 * and low standby buckets periodic and delayed work can slip by many hours.
 *
 * Alarms are inexact-while-idle, which needs no exact-alarm permission.
 */
object ReminderAlarms {
    const val ACTION_REMINDERS = "ir.hamedan.budgetmanagement.action.REMINDERS"
    const val ACTION_GOAL = "ir.hamedan.budgetmanagement.action.GOAL_DEPOSIT"

    private val HOURS = listOf(9, 18)

    internal fun nextSlot(now: ZonedDateTime): ZonedDateTime =
        sequenceOf(0L, 1L)
            .flatMap { day -> HOURS.asSequence().map { now.toLocalDate().plusDays(day).atTime(it, 0).atZone(now.zone) } }
            .first { it.isAfter(now) }

    fun armReminders(context: Context) =
        set(context, ACTION_REMINDERS, nextSlot(ZonedDateTime.now()).toInstant().toEpochMilli())

    fun armGoalDeposit(context: Context, atMillis: Long) = set(context, ACTION_GOAL, atMillis)

    private fun set(context: Context, action: String, atMillis: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).setAction(action)
        val pending = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
    }
}
