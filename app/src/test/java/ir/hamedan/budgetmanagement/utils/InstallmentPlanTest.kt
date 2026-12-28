package ir.hamedan.budgetmanagement.utils

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class InstallmentPlanTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)
    private fun jalali(y: Int, m: Int, d: Int) = DateUtils.fromJalali(y, m, d)
    private fun previous(dueDay: Int, total: Long, monthly: Long, last: LocalDate) =
        InstallmentPlan.Previous(dueDay, total, monthly, last)

    private fun last(
        dueDay: Int, total: Long, monthly: Long, paid: Long = 0L,
        created: LocalDate, today: LocalDate = created, previous: InstallmentPlan.Previous? = null
    ) = InstallmentPlan.lastDueDate(dueDay, total, monthly, paid, created, today, previous)

    @Test fun `a new plan counts a partial last installment`() {
        assertEquals(day(2026, 4, 15), last(15, 100, 30, created = day(2026, 1, 10)))
    }

    @Test fun `day 31 ends on the last day of a short month and does not drift`() {
        assertEquals(day(2026, 2, 28), last(31, 2, 1, created = day(2026, 1, 5)))
        assertEquals(day(2028, 2, 29), last(31, 2, 1, created = day(2028, 1, 5)))
        assertEquals(day(2026, 3, 31), last(31, 3, 1, created = day(2026, 1, 5)))
        assertEquals(day(2026, 4, 30), last(31, 4, 1, created = day(2026, 1, 5)))
    }

    @Test fun `jalali day 30 and 31 in Esfand of common and leap years`() {
        val day30 = DueDay.encode(30, jalali = true)
        val day31 = DueDay.encode(31, jalali = true)
        // 1403 is leap (Esfand has 30 days), 1404 is not.
        assertEquals(jalali(1403, 12, 30), last(day30, 3, 1, created = jalali(1403, 10, 1)))
        assertEquals(jalali(1403, 12, 30), last(day31, 3, 1, created = jalali(1403, 10, 1)))
        assertEquals(jalali(1404, 12, 29), last(day30, 3, 1, created = jalali(1404, 10, 1)))
        // Farvardin after a clamped Esfand returns to day 31.
        assertEquals(jalali(1405, 1, 31), last(day31, 4, 1, created = jalali(1404, 10, 1)))
        // 1408 is leap as well; the old conversion reported 1407.
        assertEquals(30, DateUtils.getDaysInJalaliMonth(1408, 12))
        assertEquals(29, DateUtils.getDaysInJalaliMonth(1407, 12))
    }

    @Test fun `an unchanged plan keeps its stored date however late the edit is`() {
        val stored = day(2026, 12, 15)
        assertEquals(
            stored,
            last(15, 12, 1, paid = 3, created = day(2025, 12, 20), today = day(2031, 1, 1),
                previous = previous(15, 12, 1, stored))
        )
    }

    @Test fun `changing the total starts from the original schedule, not from today`() {
        // Created Jan 10: Jan 15 .. Dec 15. Edited in August.
        assertEquals(
            day(2027, 3, 15),
            last(15, 15, 1, paid = 7, created = day(2026, 1, 10), today = day(2026, 8, 1),
                previous = previous(15, 12, 1, day(2026, 12, 15)))
        )
    }

    @Test fun `changing the installment re-spreads only what is still owed`() {
        // 3 of 12 paid; the remaining 9 at 3 each take 3 more slots.
        val faster = last(15, 12, 3, paid = 3, created = day(2026, 1, 10),
            previous = previous(15, 12, 1, day(2026, 12, 15)))
        assertEquals(day(2026, 6, 15), faster)
        // Undoing the edit gives the original schedule back.
        assertEquals(
            day(2026, 12, 15),
            last(15, 12, 1, paid = 3, created = day(2026, 1, 10), previous = previous(15, 12, 3, faster))
        )
    }

    @Test fun `a new due day moves the day but not the months`() {
        assertEquals(
            day(2026, 6, 20),
            last(20, 3, 1, created = day(2026, 3, 10), previous = previous(5, 3, 1, day(2026, 6, 5)))
        )
    }

    @Test fun `a one-time record turned into installments starts now with the unpaid amount`() {
        assertEquals(day(2026, 9, 5), last(5, 10, 3, paid = 4, created = day(2025, 1, 1), today = day(2026, 8, 1)))
    }
}
