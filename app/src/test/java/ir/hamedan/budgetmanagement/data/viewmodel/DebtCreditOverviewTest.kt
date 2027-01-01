package ir.hamedan.budgetmanagement.ui.screens.debtCredit

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class DebtCreditOverviewTest {
    private fun record(id: String, type: String, paid: Long = 0, due: Long = 0, settled: Boolean = false) =
        DebtCreditEntity(
            id = id, type = type, personName = id, totalAmount = 100, paidAmount = paid,
            dueDateMillis = due, isSettled = settled
        )

    private val list = listOf(
        record("undated", "DEBT", paid = 40),
        record("later", "CREDIT", due = 900_000_000_000),
        record("soon", "DEBT", due = 100_000_000_000),
        record("done", "CREDIT", paid = 100, settled = true)
    )

    @Test fun totalsCountOnlyOpenRemainders() = assertEquals(DebtTotals(160, 100), debtTotals(list))

    @Test fun openRecordsSortByDateAndSettledAreSeparate() {
        val (open, settled) = arrangeDebts(list, DebtFilter.ALL, "")
        assertEquals(listOf("soon", "later", "undated"), open.map { it.id })
        assertEquals(listOf("done"), settled.map { it.id })
    }

    @Test fun filterAndSearchNarrowTheList() =
        assertEquals(listOf("soon"), arrangeDebts(list, DebtFilter.DEBT, " SOO ").first.map { it.id })
}
