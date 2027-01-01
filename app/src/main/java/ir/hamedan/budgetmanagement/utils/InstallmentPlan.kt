package ir.hamedan.budgetmanagement.utils

import java.time.LocalDate

/**
 * Schedule of a monthly debt/receivable. The result is the date of the LAST installment (what
 * `dueDateMillis` stores for plans).
 *
 * A plan is a row of monthly slots that starts after the record was created. Editing a plan keeps
 * that starting point and the slots already used up by payments; only the money still owed is
 * re-spread. Today's date matters only when there is no plan yet.
 */
object InstallmentPlan {

    /** The stored plan of a record that is being edited. */
    data class Previous(
        val dueDay: Int,
        val totalAmount: Long,
        val monthlyAmount: Long,
        val lastDueDate: LocalDate
    )

    fun lastDueDate(
        dueDay: Int,
        totalAmount: Long,
        monthlyAmount: Long,
        paidAmount: Long,
        createdOn: LocalDate,
        today: LocalDate,
        previous: Previous?
    ): LocalDate {
        require(DueDay.isValid(dueDay)) { "Due day must be between 1 and 31." }
        require(totalAmount > 0L) { "Total amount must be greater than zero." }
        require(monthlyAmount > 0L) { "Monthly amount must be greater than zero." }
        val remaining = (totalAmount - paidAmount).coerceAtLeast(0L)

        if (previous == null || !DueDay.isValid(previous.dueDay) || previous.monthlyAmount <= 0L) {
            val first = DueDay.firstDueDate(dueDay, today)
            val count = installments(remaining, monthlyAmount).coerceAtLeast(1)
            return DueDay.dateInMonth(dueDay, first, count - 1)
        }

        // Nothing about the plan changed: keep the stored date (it may have been moved by hand).
        if (previous.dueDay == dueDay &&
            previous.totalAmount == totalAmount &&
            previous.monthlyAmount == monthlyAmount
        ) return previous.lastDueDate

        val oldFirst = DueDay.firstDueDate(previous.dueDay, createdOn)
        val oldSlots = monthsBetween(previous.dueDay, oldFirst, previous.lastDueDate) + 1
        val oldRemaining = installments(
            (previous.totalAmount - paidAmount).coerceAtLeast(0L),
            previous.monthlyAmount
        )
        val usedSlots = (oldSlots - oldRemaining).coerceAtLeast(0)
        val slots = (usedSlots + installments(remaining, monthlyAmount)).coerceAtLeast(1)
        // Same starting month; a new due day (or calendar) only moves the day inside it.
        return DueDay.dateInMonth(dueDay, oldFirst, slots - 1)
    }

    private fun installments(amount: Long, monthly: Long): Int =
        Math.toIntExact(amount / monthly + if (amount % monthly == 0L) 0L else 1L)

    /** Calendar months from [from] to [to], counted in the calendar of [dueDay]. */
    internal fun monthsBetween(dueDay: Int, from: LocalDate, to: LocalDate): Int {
        fun index(date: LocalDate): Int =
            if (DueDay.isJalali(dueDay)) DateUtils.toJalali(date).let { it.first * 12 + it.second }
            else date.year * 12 + date.monthValue
        return index(to) - index(from)
    }
}
