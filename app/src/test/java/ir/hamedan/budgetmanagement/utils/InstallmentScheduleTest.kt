package ir.hamedan.budgetmanagement.utils

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InstallmentScheduleTest {
    private val zone = ZoneOffset.UTC
    private fun millis(date: LocalDate) = date.atStartOfDay().toInstant(zone).toEpochMilli()

    private fun item(total: Long = 1_000, monthly: Long = 300, paid: Long = 0, last: LocalDate? = LocalDate.of(2026, 4, 10)) =
        DebtCreditEntity(
            type = "DEBT", personName = "Ali", totalAmount = total, paidAmount = paid, isMonthly = true,
            monthlyAmount = monthly, dueDay = 10, createdAt = millis(LocalDate.of(2026, 1, 5)),
            dueDateMillis = last?.let { millis(it) } ?: 0L
        )

    private fun schedule(item: DebtCreditEntity, today: LocalDate = LocalDate.of(2026, 1, 6)) =
        InstallmentSchedule.of(item, today, zone)!!

    @Test fun `the last installment takes the remainder`() {
        val s = schedule(item())
        assertEquals(4, s.count)
        assertEquals(listOf(300L, 300L, 300L, 100L), (1..4).map { s.installment(it).amount })
        assertEquals(LocalDate.of(2026, 1, 10), s.installment(1).dueDate)
        assertEquals(LocalDate.of(2026, 4, 10), s.installment(4).dueDate)
    }

    @Test fun `payments fill installments in order, including a partial one`() {
        val s = schedule(item(paid = 450), today = LocalDate.of(2026, 3, 15))
        assertEquals(1, s.paidCount)
        assertEquals(150L, s.next!!.paid)
        assertEquals(2, s.next!!.number)
        assertEquals(2, s.overdueCount)
        assertEquals(450L, s.overdueAmount)
        assertEquals(InstallmentStatus.OVERDUE, s.next!!.status)
        assertEquals(550L, s.amountFor(10))
    }

    @Test fun `coverage says what an amount finishes and what it only touches`() {
        val s = schedule(item(paid = 150))
        assertEquals(InstallmentCoverage(1..1, null, 0L, 700L), s.coverage(150))
        assertEquals(InstallmentCoverage(1..2, 3, 200L, 200L), s.coverage(650))
        assertEquals(InstallmentCoverage(1..0, 1, 100L, 750L), s.coverage(100))
        assertEquals(InstallmentCoverage(1..4, null, 0L, 0L), s.coverage(5_000))
    }

    @Test fun `an exactly divisible plan and a settled one`() {
        val s = schedule(item(total = 900, paid = 900, last = LocalDate.of(2026, 3, 10)))
        assertEquals(3, s.count)
        assertEquals(3, s.paidCount)
        assertNull(s.next)
        assertEquals(0, s.overdueCount)
    }

    @Test fun `a postponed last date moves the open installments`() {
        val s = schedule(item(paid = 300, last = LocalDate.of(2026, 6, 10)))
        assertEquals(LocalDate.of(2026, 4, 10), s.next!!.dueDate)
    }

    @Test fun `an inconsistent stored date falls back to the natural schedule`() {
        val s = schedule(item(last = LocalDate.of(2026, 1, 12)))
        assertEquals(LocalDate.of(2026, 1, 10), s.next!!.dueDate)
    }

    @Test fun `paying ahead moves the reminder to the next open installment`() {
        val today = LocalDate.of(2026, 1, 6)
        assertEquals(LocalDate.of(2026, 1, 10), DebtDueReminders.nextDueDate(item(), today, zone))
        assertEquals(LocalDate.of(2026, 3, 10), DebtDueReminders.nextDueDate(item(paid = 600), today, zone))
    }
}
