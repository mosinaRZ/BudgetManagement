package ir.hamedan.budgetmanagement.domain.ledger

import java.time.LocalDate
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

/**
 * Monthly saving-goal schedule. The calendar is Gregorian ON PURPOSE, whatever the app
 * language: a goal carries no calendar of its own, two devices with different languages must
 * agree on the period, and releases up to 1.2.1 already counted Gregorian months.
 */
object GoalSchedule {
    /** The due date of the current month once it has arrived, otherwise null. */
    fun dueDate(createdOn: LocalDate, today: LocalDate): LocalDate? {
        val day = createdOn.dayOfMonth.coerceAtMost(today.lengthOfMonth())
        return if (today.dayOfMonth >= day) today.withDayOfMonth(day) else null
    }

    fun period(date: LocalDate): String =
        "${date.year}-${date.monthValue.toString().padStart(2, '0')}"
}
