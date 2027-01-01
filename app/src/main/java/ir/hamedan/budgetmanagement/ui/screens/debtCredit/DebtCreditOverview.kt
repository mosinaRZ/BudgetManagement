package ir.hamedan.budgetmanagement.ui.screens.debtCredit

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import java.time.Instant
import java.time.ZoneId

internal enum class DebtFilter { ALL, DEBT, CREDIT }

/** What is still open on each side, over records that are not settled. */
internal data class DebtTotals(val debt: Long, val credit: Long) {
    val net: Long get() = credit - debt
}

internal fun debtTotals(list: List<DebtCreditEntity>): DebtTotals {
    var debt = 0L
    var credit = 0L
    list.filterNot { it.isSettled }.forEach {
        val left = (it.totalAmount - it.paidAmount).coerceAtLeast(0L)
        if (it.type == "DEBT") debt += left else credit += left
    }
    return DebtTotals(debt, credit)
}

/** The date that needs attention next: the next installment, or the single due date. */
internal fun nextDueEpochDay(item: DebtCreditEntity, zone: ZoneId = ZoneId.systemDefault()): Long? {
    val schedule = InstallmentSchedule.of(item)
    if (schedule != null) return schedule.next?.dueDate?.toEpochDay()
    if (item.dueDateMillis <= 0L) return null
    return Instant.ofEpochMilli(item.dueDateMillis).atZone(zone).toLocalDate().toEpochDay()
}

/** Filtered records split into open (nearest date first, undated last) and settled. */
internal fun arrangeDebts(
    list: List<DebtCreditEntity>,
    filter: DebtFilter,
    query: String
): Pair<List<DebtCreditEntity>, List<DebtCreditEntity>> {
    val text = query.trim()
    val visible = list.filter {
        (filter == DebtFilter.ALL || (it.type == "DEBT") == (filter == DebtFilter.DEBT)) &&
            it.personName.contains(text, ignoreCase = true)
    }
    val (settled, open) = visible.partition { it.isSettled }
    return open.sortedBy { nextDueEpochDay(it) ?: Long.MAX_VALUE } to settled
}
