package ir.hamedan.budgetmanagement.domain.ledger

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalOperationEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity

/**
 * Storage used by [MoneyLedger]. Every call made inside [atomic] commits or rolls back as one
 * unit, and every put/remove is queued for synchronization in that same unit.
 */
interface LedgerStore {
    suspend fun <T> atomic(block: suspend () -> T): T

    suspend fun debt(id: String): DebtCreditEntity?
    suspend fun putDebt(debt: DebtCreditEntity)
    suspend fun removeDebt(id: String)
    /** Oldest first. */
    suspend fun debtEntries(debtId: String): List<DebtPaymentEntity>
    suspend fun debtEntryOfTransaction(transactionId: String): DebtPaymentEntity?
    suspend fun putDebtEntry(entry: DebtPaymentEntity)
    suspend fun removeDebtEntry(id: String)

    suspend fun goal(id: String): SavingGoalEntity?
    suspend fun putGoal(goal: SavingGoalEntity)
    suspend fun removeGoal(id: String)
    suspend fun goalEntries(goalId: String): List<SavingGoalOperationEntity>
    suspend fun goalEntryOfTransaction(transactionId: String): SavingGoalOperationEntity?
    suspend fun putGoalEntry(entry: SavingGoalOperationEntity)
    suspend fun removeGoalEntry(id: String)

    suspend fun transaction(id: String): TransactionEntity?
    /** Transactions of one category; used only to find the ones releases up to 1.2.1 did not link. */
    suspend fun transactionsOfCategory(categoryId: String): List<TransactionEntity>
    suspend fun putTransaction(transaction: TransactionEntity)
    suspend fun removeTransaction(id: String)
    suspend fun balance(): Long

    /** Id of a built-in category, creating it if it is missing. */
    suspend fun systemCategoryId(title: String): String
}
