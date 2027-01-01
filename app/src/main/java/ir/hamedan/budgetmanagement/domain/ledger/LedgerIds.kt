package ir.hamedan.budgetmanagement.domain.ledger

import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.DueDay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/**
 * Ids every device derives identically, so the same real-world event recorded twice
 * (two phones running the same monthly job) stays one record.
 */
object LedgerIds {
    private fun of(key: String): String =
        UUID.nameUUIDFromBytes("budget-management:$key".toByteArray(Charsets.UTF_8)).toString()

    fun autoDepositEntry(goalId: String, period: String) = of("goal-auto:$goalId:$period")
    fun autoDepositTransaction(goalId: String, period: String) = of("goal-auto-tx:$goalId:$period")
}

/** The automatic-deposit time the user chose for a goal. */
data class DepositSchedule(
    /** Encoded day of month, see [DueDay]. */
    val day: Int,
    /** Minutes after local midnight. */
    val minuteOfDay: Int,
    /** When it was chosen. */
    val setAt: Long
)

/**
 * Monthly saving-goal schedule.
 *
 * A goal with an explicit schedule ([SavingGoalEntity.depositDay] set) is deposited on that day of
 * the month, in the calendar the day was picked in, at the chosen time of day. The calendar is
 * stored inside the day, so two devices with different languages still agree on the period.
 *
 * A goal without one keeps the behaviour of releases up to 1.2.1: the Gregorian day of month on
 * which it was created, at any time of that day.
 */
object GoalSchedule {
    /** Offered when the user has not picked a time: 09:00. */
    const val DEFAULT_MINUTE = 9 * 60

    /** Time of day recorded for goals without an explicit schedule. */
    private val LEGACY_TIME: LocalTime = LocalTime.NOON

    fun hasExplicitSchedule(goal: SavingGoalEntity): Boolean = DueDay.isValid(goal.depositDay)

    /** The legacy due date of the current month once it has arrived, otherwise null. */
    fun dueDate(createdOn: LocalDate, today: LocalDate): LocalDate? {
        val day = createdOn.dayOfMonth.coerceAtMost(today.lengthOfMonth())
        return if (today.dayOfMonth >= day) today.withDayOfMonth(day) else null
    }

    fun period(date: LocalDate): String =
        "${date.year}-${date.monthValue.toString().padStart(2, '0')}"

    /** The month [date] belongs to, in the calendar of [day]. One deposit is made per period. */
    fun period(date: LocalDate, day: Int): String {
        if (!DueDay.isValid(day) || !DueDay.isJalali(day)) return period(date)
        val (year, month, _) = DateUtils.toJalali(date)
        return "J$year-${month.toString().padStart(2, '0')}"
    }

    /**
     * The newest due moment that has arrived by [now], or null when there is none. With an explicit
     * schedule this may belong to the previous month (the phone was off, or the balance was too low),
     * but never to a moment before the schedule was chosen.
     */
    fun latestDue(goal: SavingGoalEntity, now: Instant, zone: ZoneId): LocalDateTime? {
        val today = now.atZone(zone).toLocalDate()
        if (!hasExplicitSchedule(goal)) {
            return dueDate(localDate(goal.createdAt, zone), today)?.atTime(LEGACY_TIME)
        }
        val due = (0 downTo -1).asSequence()
            .map { DueDay.dateInMonth(goal.depositDay, today, it).atTime(timeOf(goal.depositMinute)) }
            .firstOrNull { !it.atZone(zone).toInstant().isAfter(now) }
            ?: return null
        return due.takeIf { isAfterScheduling(goal, it, zone) }
    }

    /** True when the month of [due] already has its automatic deposit. */
    fun isDone(goal: SavingGoalEntity, due: LocalDateTime, zone: ZoneId): Boolean {
        if (goal.lastAutoDepositTimestamp <= 0L) return false
        val last = localDate(goal.lastAutoDepositTimestamp, zone)
        return period(last, goal.depositDay) >= period(due.toLocalDate(), goal.depositDay)
    }

    /**
     * The moment of the next automatic deposit: a moment in the past when one is waiting to be made,
     * otherwise the next one in the future. Null when the goal has no automatic deposit.
     */
    fun nextDue(goal: SavingGoalEntity, now: Instant, zone: ZoneId): LocalDateTime? {
        if (goal.monthlyAmount <= 0L) return null
        latestDue(goal, now, zone)?.let { if (!isDone(goal, it, zone)) return it }
        val today = now.atZone(zone).toLocalDate()
        val createdOn = localDate(goal.createdAt, zone)
        return (0..2).asSequence()
            .map { ahead ->
                if (hasExplicitSchedule(goal)) {
                    DueDay.dateInMonth(goal.depositDay, today, ahead).atTime(timeOf(goal.depositMinute))
                } else {
                    val month = today.withDayOfMonth(1).plusMonths(ahead.toLong())
                    month.withDayOfMonth(createdOn.dayOfMonth.coerceAtMost(month.lengthOfMonth())).atTime(LEGACY_TIME)
                }
            }
            .firstOrNull {
                it.atZone(zone).toInstant().isAfter(now) &&
                    isAfterScheduling(goal, it, zone) && !isDone(goal, it, zone)
            }
    }

    private fun isAfterScheduling(goal: SavingGoalEntity, due: LocalDateTime, zone: ZoneId): Boolean {
        if (!hasExplicitSchedule(goal)) return true
        // Picking "now" must count, so the comparison ignores seconds.
        val setAtMinute = goal.depositScheduledAt - Math.floorMod(goal.depositScheduledAt, 60_000L)
        return due.atZone(zone).toInstant().toEpochMilli() >= setAtMinute
    }

    private fun timeOf(minuteOfDay: Int): LocalTime =
        minuteOfDay.coerceIn(0, 24 * 60 - 1).let { LocalTime.of(it / 60, it % 60) }

    private fun localDate(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
