package ir.hamedan.budgetmanagement.domain.ledger

import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.testing.FakeLedgerStore
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.DueDay
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Automatic deposits at the day and time the user chose. */
class GoalScheduleTest {
    private val zone = ZoneOffset.UTC
    private val store = FakeLedgerStore().apply { openingBalance = 10_000 }
    private val text = LedgerText("t", "n")

    private fun millis(at: LocalDateTime) = at.toInstant(zone).toEpochMilli()
    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) = LocalDateTime.of(y, m, d, h, min)

    private fun goal(day: Int, minute: Int, setAt: LocalDateTime) = SavingGoalEntity(
        id = "g", title = "g", targetAmount = 100_000, monthlyAmount = 100,
        createdAt = millis(at(2026, 1, 2)), depositDay = day, depositMinute = minute,
        depositScheduledAt = millis(setAt)
    )

    private fun run(now: LocalDateTime) = runBlocking {
        MoneyLedger(store, Clock.fixed(now.toInstant(zone), zone)).autoDeposit("g", text)
    }

    @Test fun `nothing happens before the chosen time and the record carries it`() {
        store.goals = mapOf("g" to goal(10, 18 * 60 + 30, at(2026, 3, 1)))
        assertEquals(MoneyLedger.AutoDeposit.NOT_DUE, run(at(2026, 3, 10, 18, 29)).status)
        assertEquals(MoneyLedger.AutoDeposit.DONE, run(at(2026, 3, 10, 21, 0)).status)
        assertEquals(millis(at(2026, 3, 10, 18, 30)), store.transactions.values.single().timestamp)
        assertEquals(MoneyLedger.AutoDeposit.ALREADY_DONE, run(at(2026, 3, 11)).status)
        assertEquals(100L, store.goals.getValue("g").currentAmount)
    }

    @Test fun `a time that had passed when it was chosen waits for the next month`() {
        store.goals = mapOf("g" to goal(10, 9 * 60, at(2026, 3, 10, 12, 0)))
        assertEquals(MoneyLedger.AutoDeposit.NOT_DUE, run(at(2026, 3, 10, 13, 0)).status)
        assertEquals(
            at(2026, 4, 10, 9, 0),
            GoalSchedule.nextDue(store.goals.getValue("g"), at(2026, 3, 10, 13, 0).toInstant(zone), zone)
        )
    }

    @Test fun `a missed month is caught up once, also after the month has turned`() {
        store.goals = mapOf("g" to goal(30, 9 * 60, at(2026, 4, 1)))
        assertEquals(MoneyLedger.AutoDeposit.DONE, run(at(2026, 5, 2)).status)
        assertEquals(millis(at(2026, 4, 30, 9, 0)), store.transactions.values.single().timestamp)
        assertEquals(MoneyLedger.AutoDeposit.ALREADY_DONE, run(at(2026, 5, 3)).status)
    }

    @Test fun `a Jalali day is counted in Jalali months`() {
        val day = DueDay.encode(10, jalali = true)
        store.goals = mapOf("g" to goal(day, 9 * 60, at(2026, 1, 1)))
        // 10 Esfand and 10 Farvardin both fall in March 2027: one deposit each.
        val esfand = DateUtils.fromJalali(1405, 12, 10)
        val farvardin = DateUtils.fromJalali(1406, 1, 10)
        assertEquals(esfand.month, farvardin.month)
        assertEquals(MoneyLedger.AutoDeposit.DONE, run(esfand.atTime(10, 0)).status)
        assertEquals(MoneyLedger.AutoDeposit.DONE, run(farvardin.atTime(10, 0)).status)
        assertEquals(200L, store.goals.getValue("g").currentAmount)
    }

    @Test fun `changing the day in a month that already has its deposit does not deposit twice`() {
        store.goals = mapOf("g" to goal(5, 9 * 60, at(2026, 3, 1)))
        assertEquals(MoneyLedger.AutoDeposit.DONE, run(at(2026, 3, 5, 10)).status)
        store.goals = mapOf("g" to store.goals.getValue("g").copy(depositDay = 20, depositScheduledAt = millis(at(2026, 3, 6))))
        assertEquals(MoneyLedger.AutoDeposit.ALREADY_DONE, run(at(2026, 3, 20, 10)).status)
        assertEquals(1, store.transactions.size)
    }

    @Test fun `a goal without a schedule keeps the day it was created on`() {
        store.goals = mapOf("g" to goal(0, 0, at(2026, 1, 1)))
        assertEquals(MoneyLedger.AutoDeposit.NOT_DUE, run(at(2026, 3, 1, 23)).status)
        assertEquals(MoneyLedger.AutoDeposit.DONE, run(at(2026, 3, 2, 1)).status)
        assertNull(GoalSchedule.latestDue(store.goals.getValue("g"), at(2026, 4, 1).toInstant(zone), zone))
        assertEquals(LocalDate.of(2026, 4, 2), GoalSchedule.nextDue(
            store.goals.getValue("g"), at(2026, 3, 3).toInstant(zone), zone)!!.toLocalDate())
    }
}
