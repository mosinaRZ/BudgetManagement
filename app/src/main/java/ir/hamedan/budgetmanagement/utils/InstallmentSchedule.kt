package ir.hamedan.budgetmanagement.utils

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class InstallmentStatus {
    PAID,
    /** Not fully paid and its date has passed. */
    OVERDUE,
    /** The first unpaid installment, not yet late. */
    NEXT,
    UPCOMING
}

data class Installment(
    /** 1-based. */
    val number: Int,
    /** Null only for a paid installment whose date can no longer be told (the plan was edited). */
    val dueDate: LocalDate?,
    val amount: Long,
    /** How much of [amount] has been covered by payments. */
    val paid: Long,
    val status: InstallmentStatus
) {
    val remaining: Long get() = amount - paid
}

/** What a payment of a given size would cover. */
data class InstallmentCoverage(
    /** Installments that become fully paid; empty when the payment does not finish any. */
    val completed: IntRange,
    /** The installment that ends up partly paid, or null. */
    val partialNumber: Int?,
    /** How much of this payment goes into [partialNumber]. */
    val partialAmount: Long,
    val remainingAfter: Long
)

/**
 * A monthly debt or receivable seen as a list of installments. Nothing is stored: payments fill the
 * installments in order, and the dates follow [InstallmentPlan] (the record's due day, starting
 * with the first one after it was created, ending at the stored last date).
 */
class InstallmentSchedule private constructor(
    val count: Int,
    private val monthly: Long,
    private val total: Long,
    private val paid: Long,
    private val dueDay: Int,
    private val firstDate: LocalDate,
    private val firstUnpaidSlot: Int,
    private val today: LocalDate
) {
    /** Installments that are fully covered. */
    val paidCount: Int = if (paid >= total) count else (paid / monthly).toInt().coerceAtMost(count - 1)
    val unpaidCount: Int get() = count - paidCount
    val remainingAmount: Long get() = total - paid

    /** The first installment that still needs money, or null when everything is paid. */
    val next: Installment? get() = if (unpaidCount > 0) installment(paidCount + 1) else null

    val overdueCount: Int = run {
        var number = paidCount + 1
        while (number <= count && dateOf(number - 1)!!.isBefore(today)) number++
        number - paidCount - 1
    }

    val overdueAmount: Long get() = amountFor(overdueCount)

    fun installment(number: Int): Installment {
        require(number in 1..count) { "No installment $number." }
        val amount = if (number == count) total - monthly * (count - 1) else monthly
        val covered = (paid - monthly * (number - 1)).coerceIn(0L, amount)
        val date = dateOf(number - 1)
        val status = when {
            covered >= amount -> InstallmentStatus.PAID
            date != null && date.isBefore(today) -> InstallmentStatus.OVERDUE
            number == paidCount + 1 -> InstallmentStatus.NEXT
            else -> InstallmentStatus.UPCOMING
        }
        return Installment(number, date, amount, covered, status)
    }

    /** What has to be paid to finish the next [installments] unpaid installments. */
    fun amountFor(installments: Int): Long {
        val wanted = installments.coerceIn(0, unpaidCount)
        if (wanted == 0) return 0L
        val upTo = paidCount + wanted
        return (if (upTo >= count) total else monthly * upTo) - paid
    }

    fun coverage(amount: Long): InstallmentCoverage {
        val after = (paid + amount.coerceAtLeast(0L)).coerceAtMost(total)
        val completedCount = if (after >= total) count else (after / monthly).toInt().coerceAtMost(count - 1)
        val completed = (paidCount + 1)..completedCount
        val partial = if (after >= total) 0L else after - monthly * completedCount
        // Money already sitting in that installment before this payment is not part of it.
        val fromThisPayment = if (completedCount == paidCount) after - paid else partial
        return InstallmentCoverage(
            completed = completed,
            partialNumber = if (fromThisPayment > 0L && partial > 0L) completedCount + 1 else null,
            partialAmount = if (partial > 0L) fromThisPayment else 0L,
            remainingAfter = total - after
        )
    }

    private fun dateOf(index: Int): LocalDate? {
        val slot = when {
            index >= paidCount -> firstUnpaidSlot + (index - paidCount)
            index < firstUnpaidSlot -> index
            else -> return null
        }
        return DueDay.dateInMonth(dueDay, firstDate, slot)
    }

    companion object {
        /** A plan longer than this is a data-entry mistake; the list stays bounded. */
        private const val MAX_INSTALLMENTS = 100_000L

        /** Null when [item] is not a usable monthly plan. */
        fun of(
            item: DebtCreditEntity,
            today: LocalDate = LocalDate.now(),
            zone: ZoneId = ZoneId.systemDefault()
        ): InstallmentSchedule? {
            val monthly = item.monthlyAmount
            val total = item.totalAmount
            if (!item.isMonthly || monthly <= 0L || total <= 0L || !DueDay.isValid(item.dueDay)) return null
            val count = (total / monthly + if (total % monthly == 0L) 0 else 1)
                .coerceAtMost(MAX_INSTALLMENTS).toInt()
            val paid = if (item.isSettled) total else item.paidAmount.coerceIn(0L, total)

            fun local(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            val createdOn = if (item.createdAt > 0L) local(item.createdAt) else today
            val first = DueDay.firstDueDate(item.dueDay, createdOn)

            val paidCount = if (paid >= total) count else (paid / monthly).toInt().coerceAtMost(count - 1)
            val unpaid = count - paidCount
            // The stored last date wins when it is consistent with the plan (it reflects edits and
            // postponements). Otherwise the natural schedule from the first date is used.
            val storedSlots = if (item.dueDateMillis > 0L) {
                InstallmentPlan.monthsBetween(item.dueDay, first, local(item.dueDateMillis)) + 1
            } else 0
            val firstUnpaidSlot = if (storedSlots >= unpaid) storedSlots - unpaid else paidCount

            return InstallmentSchedule(count, monthly, total, paid, item.dueDay, first, firstUnpaidSlot, today)
        }
    }
}
