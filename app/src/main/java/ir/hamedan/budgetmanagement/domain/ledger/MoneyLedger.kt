package ir.hamedan.budgetmanagement.domain.ledger

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalOperationEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs

/**
 * The only writer of debts, saving goals, their ledgers and the transactions those produce.
 *
 * Invariants, true after every public call (each call is one database transaction):
 *  - debt.paidAmount = sum of its entries, goal.currentAmount = sum of its entries;
 *  - money that moved has exactly one transaction, linked from the entry that moved it;
 *  - reversing something removes the entry and its transaction together.
 */
class MoneyLedger(
    private val store: LedgerStore,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    private fun now() = clock.millis()
    private fun fail(error: LedgerError, balance: Long = 0L): Nothing = throw LedgerException(error, balance)
    private fun positive(amount: Long) { if (amount <= 0L) fail(LedgerError.INVALID_AMOUNT) }

    // ---------------------------------------------------------------- debts and receivables

    private fun isDebt(debt: DebtCreditEntity) = debt.type == "DEBT"
    private suspend fun categoryOf(debt: DebtCreditEntity) =
        store.systemCategoryId(if (isDebt(debt)) LinkedCategory.PAYABLE else LinkedCategory.RECEIVABLE)

    /** Borrowing brings money in, lending takes it out. Payments go the other way. */
    private fun openingType(debt: DebtCreditEntity) = if (isDebt(debt)) "INCOME" else "EXPENSE"
    private fun paymentType(debt: DebtCreditEntity) = if (isDebt(debt)) "EXPENSE" else "INCOME"

    private suspend fun requireDebt(id: String) = store.debt(id) ?: fail(LedgerError.NOT_FOUND)

    private suspend fun requireBalance(amount: Long) {
        val balance = store.balance()
        if (balance < amount) fail(LedgerError.INSUFFICIENT_BALANCE, balance)
    }

    /** Creates or edits the record itself; paid amount and settlement always come from the ledger. */
    suspend fun saveDebt(draft: DebtCreditEntity, addToBalance: Boolean, text: LedgerText): DebtCreditEntity =
        store.atomic {
            if (draft.totalAmount <= 0L) fail(LedgerError.INVALID_AMOUNT)
            val current = store.debt(draft.id)
            if (current == null) {
                val created = draft.copy(paidAmount = 0L, isSettled = false, createdAt = draft.createdAt.takeIf { it > 0L } ?: now())
                if (addToBalance) {
                    if (!isDebt(created)) requireBalance(created.totalAmount)
                    store.putDebt(created)
                    val tx = newTransaction(text, created.totalAmount, categoryOf(created), openingType(created))
                    store.putTransaction(tx)
                    store.putDebtEntry(entry(created.id, 0L, false, EntryType.OPENING, tx.id))
                } else {
                    store.putDebt(created)
                }
                created
            } else {
                val entries = store.debtEntries(current.id)
                val paid = current.paidAmount
                if (draft.totalAmount < paid) fail(LedgerError.TOTAL_BELOW_PAID)
                val opening = entries.firstOrNull { it.operationType == EntryType.OPENING }
                if (draft.type != current.type && (paid != 0L || opening != null)) fail(LedgerError.TYPE_LOCKED)
                opening?.transactionId?.let { store.transaction(it) }?.let { tx ->
                    if (tx.amount != draft.totalAmount) {
                        val increase = draft.totalAmount - tx.amount
                        // Lending more takes money out; correcting a loan downwards gives it back.
                        val outflow = if (isDebt(current)) -increase else increase
                        if (outflow > 0L) requireBalance(outflow)
                        store.putTransaction(tx.copy(amount = draft.totalAmount))
                    }
                }
                val edited = draft.copy(
                    createdAt = current.createdAt,
                    paidAmount = paid,
                    isSettled = current.isSettled && paid >= draft.totalAmount
                )
                store.putDebt(edited)
                edited
            }
        }

    suspend fun pay(debtId: String, amount: Long, text: LedgerText) = store.atomic {
        positive(amount)
        val debt = requireDebt(debtId)
        if (amount > debt.totalAmount - debt.paidAmount) fail(LedgerError.EXCEEDS_REMAINING)
        movePaid(debt, amount, EntryType.DELTA, text)
    }

    /** Takes back part of what was recorded as paid/received. */
    suspend fun adjust(debtId: String, amount: Long, text: LedgerText) = store.atomic {
        positive(amount)
        val debt = requireDebt(debtId)
        if (amount > debt.paidAmount) fail(LedgerError.EXCEEDS_PAID)
        movePaid(debt, -amount, EntryType.DELTA, text)
    }

    /**
     * Reverses the most recent payment together with its transaction. Only a payment that is linked
     * to its transaction (or a settlement) can be reversed; anything older has to be corrected with
     * [adjust].
     */
    suspend fun undoLastPayment(debtId: String) = store.atomic {
        val debt = requireDebt(debtId)
        val last = store.debtEntries(debt.id).lastOrNull() ?: fail(LedgerError.NOTHING_TO_UNSETTLE)
        val isPayment = last.operationType == EntryType.DELTA && last.deltaAmount > 0L && last.transactionId != null
        if (!isPayment && last.operationType != EntryType.SETTLE) fail(LedgerError.NOTHING_TO_UNSETTLE)
        val tx = last.transactionId?.let { store.transaction(it) }
        if (tx != null) {
            if (tx.type == "INCOME") requireBalance(tx.amount)
            store.removeTransaction(tx.id)
        }
        store.removeDebtEntry(last.id)
        refreshDebt(debt)
    }

    /** Marks as settled. With [recordMoney] the remainder is also booked into the balance. */
    suspend fun settle(debtId: String, recordMoney: Boolean, text: LedgerText) = store.atomic {
        val debt = requireDebt(debtId)
        if (debt.isSettled) return@atomic
        val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
        val txId = if (recordMoney && remaining > 0L) {
            if (isDebt(debt)) requireBalance(remaining)
            val tx = newTransaction(text, remaining, categoryOf(debt), paymentType(debt))
            store.putTransaction(tx)
            tx.id
        } else null
        store.putDebtEntry(entry(debt.id, remaining, true, EntryType.SETTLE, txId))
        refreshDebt(debt)
    }

    /**
     * Undoes the step that settled the record, together with its transaction. Earlier partial
     * payments stay.
     */
    suspend fun unsettle(debtId: String) = store.atomic {
        val debt = requireDebt(debtId)
        if (!debt.isSettled) return@atomic
        val last = store.debtEntries(debt.id).lastOrNull { it.isSettled } ?: fail(LedgerError.NOTHING_TO_UNSETTLE)
        val tx = last.transactionId?.let { store.transaction(it) } ?: legacyTransaction(debt, last)
        if (tx != null) {
            // Undoing money that came in must not leave the balance negative.
            if (tx.type == "INCOME") requireBalance(tx.amount)
            store.removeTransaction(tx.id)
        }
        store.removeDebtEntry(last.id)
        refreshDebt(debt)
    }

    /**
     * Releases up to 1.2.1 wrote a settlement from the due reminder and its transaction without a
     * link, within the same instant. Only an exact match is treated as that transaction.
     */
    private suspend fun legacyTransaction(debt: DebtCreditEntity, entry: DebtPaymentEntity): TransactionEntity? {
        if (entry.operationType != EntryType.DELTA || entry.deltaAmount <= 0L) return null
        return store.transactionsOfCategory(categoryOf(debt)).filter {
            it.amount == entry.deltaAmount && it.type == paymentType(debt) &&
                it.title.contains(debt.personName) && abs(it.createdAt - entry.createdAt) <= LEGACY_WINDOW_MS &&
                store.debtEntryOfTransaction(it.id) == null
        }.singleOrNull()
    }

    suspend fun deleteDebt(debtId: String): DebtSnapshot? = store.atomic {
        val debt = store.debt(debtId) ?: return@atomic null
        val entries = store.debtEntries(debtId)
        entries.forEach { store.removeDebtEntry(it.id) }
        store.removeDebt(debtId)
        // Transactions stay: the money did move. They are unlinked and can be edited freely.
        DebtSnapshot(debt, entries)
    }

    /** Undo of [deleteDebt]: the same ids come back, so links and other devices stay consistent. */
    suspend fun restoreDebt(snapshot: DebtSnapshot) = store.atomic {
        store.putDebt(snapshot.debt)
        snapshot.entries.forEach { store.putDebtEntry(it) }
    }

    private suspend fun movePaid(debt: DebtCreditEntity, delta: Long, type: String, text: LedgerText) {
        val money = abs(delta)
        val txType = if (delta > 0) paymentType(debt) else openingType(debt)
        if (txType == "EXPENSE") requireBalance(money)
        val tx = newTransaction(text, money, categoryOf(debt), txType)
        store.putTransaction(tx)
        val settles = debt.paidAmount + delta >= debt.totalAmount
        store.putDebtEntry(entry(debt.id, delta, settles, type, tx.id))
        refreshDebt(debt)
    }

    private suspend fun entry(debtId: String, delta: Long, settled: Boolean, type: String, txId: String?): DebtPaymentEntity {
        // Strictly increasing, so "the last entry" is well defined even within one millisecond.
        val last = store.debtEntries(debtId).lastOrNull()?.createdAt ?: 0L
        val at = maxOf(now(), last + 1)
        return DebtPaymentEntity(
            id = UUID.randomUUID().toString(), debtCreditId = debtId, deltaAmount = delta,
            isSettled = settled, operationType = type, createdAt = at, updatedAt = at, transactionId = txId
        )
    }

    private suspend fun refreshDebt(debt: DebtCreditEntity) {
        val entries = store.debtEntries(debt.id)
        store.putDebt(
            debt.copy(
                paidAmount = entries.sumOf { it.deltaAmount }.coerceIn(0L, debt.totalAmount),
                isSettled = entries.lastOrNull()?.isSettled ?: false
            )
        )
    }

    // ---------------------------------------------------------------- saving goals

    private suspend fun requireGoal(id: String) = store.goal(id) ?: fail(LedgerError.NOT_FOUND)

    suspend fun deposit(goalId: String, amount: Long, text: LedgerText) = store.atomic {
        positive(amount)
        val goal = requireGoal(goalId)
        requireBalance(amount)
        val tx = newTransaction(text, amount, store.systemCategoryId(LinkedCategory.SAVING), "EXPENSE")
        store.putTransaction(tx)
        addGoalEntry(goal, UUID.randomUUID().toString(), amount, EntryType.DELTA, tx.id)
    }

    suspend fun withdraw(goalId: String, amount: Long, text: LedgerText) = store.atomic {
        positive(amount)
        val goal = requireGoal(goalId)
        if (amount > goal.currentAmount) fail(LedgerError.EXCEEDS_SAVED)
        val tx = newTransaction(text, amount, store.systemCategoryId(LinkedCategory.SAVING), "INCOME")
        store.putTransaction(tx)
        addGoalEntry(goal, UUID.randomUUID().toString(), -amount, EntryType.DELTA, tx.id)
    }

    enum class AutoDeposit { DONE, NOT_DUE, ALREADY_DONE, INSUFFICIENT_BALANCE }

    data class AutoDepositResult(val status: AutoDeposit, val dueDate: LocalDate? = null)

    suspend fun autoDeposit(goalId: String, text: LedgerText): AutoDepositResult = store.atomic {
        val goal = requireGoal(goalId)
        val zone = clock.zone
        val moment = GoalSchedule.latestDue(goal, clock.instant(), zone)
        if (moment == null || goal.monthlyAmount <= 0L) return@atomic AutoDepositResult(AutoDeposit.NOT_DUE)
        val due = moment.toLocalDate()
        val period = GoalSchedule.period(due, goal.depositDay)
        val entryId = LedgerIds.autoDepositEntry(goalId, period)
        val txId = LedgerIds.autoDepositTransaction(goalId, period)
        if (GoalSchedule.isDone(goal, moment, zone) ||
            store.goalEntries(goalId).any { it.id == entryId } || store.transaction(txId) != null
        ) {
            return@atomic AutoDepositResult(AutoDeposit.ALREADY_DONE, due)
        }
        if (store.balance() < goal.monthlyAmount) {
            return@atomic AutoDepositResult(AutoDeposit.INSUFFICIENT_BALANCE, due)
        }
        // The scheduled moment, not "now": two devices write identical records.
        val at = moment.atZone(zone).toInstant().toEpochMilli()
        store.putTransaction(
            TransactionEntity(
                id = txId, title = text.title, amount = goal.monthlyAmount,
                categoryId = store.systemCategoryId(LinkedCategory.SAVING), type = "EXPENSE",
                timestamp = at, note = text.note, createdAt = at, updatedAt = at
            )
        )
        addGoalEntry(goal.copy(lastAutoDepositTimestamp = at), entryId, goal.monthlyAmount, EntryType.AUTO, txId)
        AutoDepositResult(AutoDeposit.DONE, due)
    }

    suspend fun deleteGoal(goalId: String, returnToBalance: Boolean, text: LedgerText): GoalSnapshot? =
        store.atomic {
            val goal = store.goal(goalId) ?: return@atomic null
            val entries = store.goalEntries(goalId)
            val refundId = if (returnToBalance && goal.currentAmount > 0L) {
                val tx = newTransaction(text, goal.currentAmount, store.systemCategoryId(LinkedCategory.SAVING), "INCOME")
                store.putTransaction(tx)
                tx.id
            } else null
            entries.forEach { store.removeGoalEntry(it.id) }
            store.removeGoal(goalId)
            GoalSnapshot(goal, entries, refundId)
        }

    suspend fun restoreGoal(snapshot: GoalSnapshot) = store.atomic {
        snapshot.refundTransactionId?.let { store.removeTransaction(it) }
        store.putGoal(snapshot.goal)
        snapshot.entries.forEach { store.putGoalEntry(it) }
    }

    private suspend fun addGoalEntry(goal: SavingGoalEntity, id: String, delta: Long, type: String, txId: String) {
        val at = now()
        store.putGoalEntry(
            SavingGoalOperationEntity(
                id = id, goalId = goal.id, deltaAmount = delta, operationType = type,
                createdAt = at, updatedAt = at, transactionId = txId
            )
        )
        refreshGoal(goal)
    }

    private suspend fun refreshGoal(goal: SavingGoalEntity) {
        store.putGoal(goal.copy(currentAmount = store.goalEntries(goal.id).sumOf { it.deltaAmount }.coerceAtLeast(0L)))
    }

    // ---------------------------------------------------------------- transactions

    /** Deleting a linked transaction reverses the ledger step that created it. */
    suspend fun deleteTransaction(id: String): TransactionSnapshot? = store.atomic {
        val tx = store.transaction(id) ?: return@atomic null
        val debtEntry = store.debtEntryOfTransaction(id)
        val goalEntry = store.goalEntryOfTransaction(id)
        store.removeTransaction(id)
        if (debtEntry != null) {
            val debt = requireDebt(debtEntry.debtCreditId)
            val after = store.debtEntries(debt.id).filter { it.id != debtEntry.id }.sumOf { it.deltaAmount }
            // A later correction depends on this payment; it has to be reversed first.
            if (after < 0L) fail(LedgerError.LINKED_TRANSACTION_LOCKED)
            store.removeDebtEntry(debtEntry.id)
            // Removing the opening record only unlinks the principal; payments are unaffected.
            if (debtEntry.operationType != EntryType.OPENING) refreshDebt(debt)
        }
        if (goalEntry != null) {
            val goal = requireGoal(goalEntry.goalId)
            val after = store.goalEntries(goal.id).filter { it.id != goalEntry.id }.sumOf { it.deltaAmount }
            if (after < 0L) fail(LedgerError.LINKED_TRANSACTION_LOCKED)
            store.removeGoalEntry(goalEntry.id)
            refreshGoal(goal)
        }
        TransactionSnapshot(tx, debtEntry, goalEntry)
    }

    suspend fun restoreTransaction(snapshot: TransactionSnapshot) = store.atomic {
        store.putTransaction(snapshot.transaction)
        snapshot.debtEntry?.let { entry ->
            val debt = store.debt(entry.debtCreditId) ?: return@let
            store.putDebtEntry(entry)
            if (entry.operationType != EntryType.OPENING) refreshDebt(debt)
        }
        snapshot.goalEntry?.let { entry ->
            val goal = store.goal(entry.goalId) ?: return@let
            store.putGoalEntry(entry)
            refreshGoal(goal)
        }
    }

    /** Title, note and date of a linked transaction are free; its money is owned by the ledger. */
    suspend fun updateTransaction(updated: TransactionEntity) = store.atomic {
        val current = store.transaction(updated.id)
        if (current != null &&
            (current.amount != updated.amount || current.type != updated.type || current.categoryId != updated.categoryId) &&
            (store.debtEntryOfTransaction(updated.id) != null || store.goalEntryOfTransaction(updated.id) != null)
        ) fail(LedgerError.LINKED_TRANSACTION_LOCKED)
        store.putTransaction(updated)
    }

    private fun newTransaction(text: LedgerText, amount: Long, categoryId: String, type: String): TransactionEntity {
        val at = now()
        return TransactionEntity(
            id = UUID.randomUUID().toString(), title = text.title, amount = amount, categoryId = categoryId,
            type = type, timestamp = at, note = text.note, createdAt = at, updatedAt = at
        )
    }

    private companion object {
        const val LEGACY_WINDOW_MS = 5_000L
    }
}
