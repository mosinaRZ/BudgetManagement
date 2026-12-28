package ir.hamedan.budgetmanagement.domain.usecase

import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.testing.FakeCategoryRepository
import ir.hamedan.budgetmanagement.testing.FakeDebtCreditRepository
import ir.hamedan.budgetmanagement.testing.FakeTransactionRepository
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DebtCreditEditTest {
    private val debts = FakeDebtCreditRepository()
    private val categories = FakeCategoryRepository(
        CategoryEntity(id = "debt", title = "DEBT_CREDIT_PAYABLE", isExpense = true)
    )

    private fun millis(date: LocalDate) = date.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun useCase(today: LocalDate) = DebtCreditUseCase(
        debts, FakeTransactionRepository(), categories,
        Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    )

    private val original = DebtCreditEntity(
        id = "d", type = "DEBT", personName = "Ali", totalAmount = 12, paidAmount = 3,
        isMonthly = true, monthlyAmount = 1, dueDay = 15,
        dueDateMillis = millis(LocalDate.of(2026, 12, 15)),
        createdAt = millis(LocalDate.of(2026, 1, 10))
    )

    private fun edit(name: String = "Ali", total: Double = 12.0) = runBlocking {
        debts.items["d"] = original
        useCase(today = LocalDate.of(2026, 8, 1)).saveOrUpdate(
            "d", "DEBT", name, total, true, 1.0, 15, 0L, null, false
        )
    }

    @Test fun `editing keeps the creation time`() {
        assertEquals(original.createdAt, edit(name = "Reza").createdAt)
    }

    @Test fun `renaming does not move the schedule`() {
        assertEquals(original.dueDateMillis, edit(name = "Reza").dueDateMillis)
    }

    @Test fun `raising the total extends the original schedule`() {
        assertEquals(millis(LocalDate.of(2027, 2, 15)), edit(total = 14.0).dueDateMillis)
    }
}
