package ir.hamedan.budgetmanagement.domain.ledger

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.testing.FakeLedgerStore
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyLedgerTest {
    private val store = FakeLedgerStore().apply { openingBalance = 1_000 }
    private fun at(date: LocalDate) = date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun ledger(today: LocalDate = LocalDate.of(2026, 3, 20), on: FakeLedgerStore = store) =
        MoneyLedger(on, Clock.fixed(today.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC))
    private val text = LedgerText("t", "n")
    private val draft = DebtCreditEntity(id = "d", type = "DEBT", personName = "Ali", totalAmount = 500)

    private suspend fun assertBalanced(on: FakeLedgerStore = store) {
        on.debts.values.forEach { d -> assertEquals(on.debtEntries(d.id).sumOf { it.deltaAmount }, d.paidAmount) }
        on.goals.values.forEach { g -> assertEquals(on.goalEntries(g.id).sumOf { it.deltaAmount }, g.currentAmount) }
    }

    private fun failure(block: suspend () -> Unit): LedgerError? = runBlocking {
        try { block(); null } catch (e: LedgerException) { e.error }
    }

    @Test fun `unticking settled reverses the settlement and keeps earlier payments`() = runBlocking {
        val l = ledger()
        l.saveDebt(draft, addToBalance = true, text = text)
        l.pay("d", 100, text)
        l.settle("d", recordMoney = true, text = text)
        assertEquals(1_000L + 500 - 100 - 400, store.balance())
        l.unsettle("d")
        assertEquals(100L, store.debts.getValue("d").paidAmount)
        assertFalse(store.debts.getValue("d").isSettled)
        assertEquals(1_000L + 500 - 100, store.balance())
        assertBalanced()
    }

    @Test fun `a crash in the middle leaves nothing behind`() {
        runBlocking { ledger().saveDebt(draft, false, text) }
        for (point in listOf("transaction", "debtEntry", "debt")) {
            store.failOn = point
            runCatching { runBlocking { ledger().pay("d", 100, text) } }
            assertEquals(point, 0, store.transactions.size)
            assertEquals(point, 0, store.debtEntryRows.size)
        }
    }

    @Test fun `deleting a linked transaction reverses the payment and undo brings both back`() = runBlocking {
        val l = ledger()
        l.saveDebt(draft, false, text)
        l.pay("d", 100, text)
        val id = store.transactions.keys.single()
        val snapshot = l.deleteTransaction(id)!!
        assertEquals(0L, store.debts.getValue("d").paidAmount)
        l.restoreTransaction(snapshot)
        assertEquals(100L, store.debts.getValue("d").paidAmount)
        assertEquals(900L, store.balance())
        assertBalanced()
    }

    @Test fun `a linked amount cannot be edited behind the ledger's back`() {
        runBlocking { ledger().saveDebt(draft, false, text); ledger().pay("d", 100, text) }
        val tx = store.transactions.values.single()
        assertEquals(
            LedgerError.LINKED_TRANSACTION_LOCKED,
            failure { ledger().updateTransaction(tx.copy(amount = 1)) }
        )
        assertEquals(null, failure { ledger().updateTransaction(tx.copy(note = "x")) })
    }

    @Test fun `delete and undo of a debt keep the same ids`() = runBlocking {
        val l = ledger()
        l.saveDebt(draft, true, text)
        l.pay("d", 50, text)
        val rows = store.debtEntryRows.keys
        val snapshot = l.deleteDebt("d")!!
        assertEquals(2, store.transactions.size)
        l.restoreDebt(snapshot)
        assertEquals(rows, store.debtEntryRows.keys)
        assertBalanced()
    }

    @Test fun `a settlement written by 1_2_1 is reversed with its unlinked transaction`() = runBlocking {
        val l = ledger()
        l.saveDebt(draft, false, text)
        l.settle("d", recordMoney = true, text = LedgerText("Ali", "n"))
        val entry = store.debtEntryRows.values.single()
        // As 1.2.1 stored it: a plain DELTA with no link.
        store.debtEntryRows = mapOf(entry.id to entry.copy(operationType = EntryType.DELTA, transactionId = null))
        l.unsettle("d")
        assertEquals(0, store.transactions.size)
        assertEquals(1_000L, store.balance())
    }

    private fun goal(created: LocalDate) =
        SavingGoalEntity(id = "g", title = "car", targetAmount = 900, monthlyAmount = 100, createdAt = at(created))

    @Test fun `two devices create the identical monthly deposit`() = runBlocking {
        val other = FakeLedgerStore().apply { openingBalance = 1_000 }
        listOf(store, other).forEach { it.goals = mapOf("g" to goal(LocalDate.of(2026, 1, 15))) }
        ledger(LocalDate.of(2026, 3, 16)).autoDeposit("g", text)
        ledger(LocalDate.of(2026, 3, 29), other).autoDeposit("g", text)
        assertEquals(store.transactions.keys, other.transactions.keys)
        assertEquals(store.goalEntryRows.keys, other.goalEntryRows.keys)
        assertEquals(store.transactions.values.single().timestamp, other.transactions.values.single().timestamp)
    }

    @Test fun `a month is deposited once, also after it was reversed by hand`() = runBlocking {
        store.goals = mapOf("g" to goal(LocalDate.of(2026, 1, 31)))
        // 31st in February falls on the 28th.
        assertEquals(MoneyLedger.AutoDeposit.NOT_DUE, ledger(LocalDate.of(2026, 2, 27)).autoDeposit("g", text).status)
        assertEquals(MoneyLedger.AutoDeposit.DONE, ledger(LocalDate.of(2026, 2, 28)).autoDeposit("g", text).status)
        ledger().deleteTransaction(store.transactions.keys.single())
        assertEquals(
            MoneyLedger.AutoDeposit.ALREADY_DONE,
            ledger(LocalDate.of(2026, 2, 28)).autoDeposit("g", text).status
        )
        assertBalanced()
    }

    @Test fun `removing a goal with a refund can be undone completely`() = runBlocking {
        store.goals = mapOf("g" to goal(LocalDate.of(2026, 1, 1)))
        val l = ledger()
        l.deposit("g", 300, text)
        val snapshot = l.deleteGoal("g", returnToBalance = true, text = text)!!
        assertEquals(1_000L, store.balance())
        l.restoreGoal(snapshot)
        assertEquals(700L, store.balance())
        assertTrue(store.goals.containsKey("g"))
        assertBalanced()
    }

    @Test fun `undoing the last payment removes it together with its transaction`() = runBlocking {
        val l = ledger()
        l.saveDebt(draft, false, text)
        l.pay("d", 100, text)
        l.pay("d", 400, text)
        assertTrue(store.debts.getValue("d").isSettled)
        l.undoLastPayment("d")
        assertEquals(100L, store.debts.getValue("d").paidAmount)
        assertFalse(store.debts.getValue("d").isSettled)
        assertEquals(900L, store.balance())
        assertBalanced()
        l.undoLastPayment("d")
        assertEquals(LedgerError.NOTHING_TO_UNSETTLE, failure { l.undoLastPayment("d") })
    }

    @Test fun `a correction cannot be undone as a payment`() {
        runBlocking {
            ledger().saveDebt(draft, false, text)
            ledger().pay("d", 100, text)
            ledger().adjust("d", 40, text)
        }
        assertEquals(LedgerError.NOTHING_TO_UNSETTLE, failure { ledger().undoLastPayment("d") })
    }
}
