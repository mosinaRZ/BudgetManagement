package ir.hamedan.budgetmanagement.data.repository

import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.SyncLocalDataSource
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalOperationEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.sync.SyncEntityType
import ir.hamedan.budgetmanagement.domain.ledger.LedgerStore
import ir.hamedan.budgetmanagement.utils.CategoryRules

class RoomLedgerStore(
    private val database: AppDatabase,
    private val sync: SyncLocalDataSource
) : LedgerStore {
    override suspend fun <T> atomic(block: suspend () -> T): T = sync.transaction(block)

    private suspend fun changed(type: String, id: String) =
        sync.recordMutationInTransaction(type, id, System.currentTimeMillis(), false)

    private suspend fun removed(type: String, id: String) =
        sync.recordMutationInTransaction(type, id, System.currentTimeMillis(), true)

    override suspend fun debt(id: String) = database.debtCreditDao().getById(id)

    override suspend fun putDebt(debt: DebtCreditEntity) {
        database.debtCreditDao().insertOrUpdate(debt.copy(updatedAt = System.currentTimeMillis()))
        changed(SyncEntityType.DEBT_CREDIT, debt.id)
    }

    override suspend fun removeDebt(id: String) {
        database.debtCreditDao().deleteById(id)
        removed(SyncEntityType.DEBT_CREDIT, id)
    }

    override suspend fun debtEntries(debtId: String) = database.debtPaymentDao().getByDebtCreditId(debtId)
    override suspend fun debtEntryOfTransaction(transactionId: String) =
        database.debtPaymentDao().getByTransactionId(transactionId)

    override suspend fun putDebtEntry(entry: DebtPaymentEntity) {
        database.debtPaymentDao().upsert(entry)
        changed(SyncEntityType.DEBT_PAYMENT, entry.id)
    }

    override suspend fun removeDebtEntry(id: String) {
        database.debtPaymentDao().deleteById(id)
        removed(SyncEntityType.DEBT_PAYMENT, id)
    }

    override suspend fun goal(id: String) = database.savingGoalDao().getById(id)

    override suspend fun putGoal(goal: SavingGoalEntity) {
        database.savingGoalDao().insertGoal(goal.copy(updatedAt = System.currentTimeMillis()))
        changed(SyncEntityType.SAVING_GOAL, goal.id)
    }

    override suspend fun removeGoal(id: String) {
        database.savingGoalDao().getById(id)?.let { database.savingGoalDao().deleteGoal(it) }
        removed(SyncEntityType.SAVING_GOAL, id)
    }

    override suspend fun goalEntries(goalId: String) = database.savingGoalOperationDao().getByGoalId(goalId)
    override suspend fun goalEntryOfTransaction(transactionId: String) =
        database.savingGoalOperationDao().getByTransactionId(transactionId)

    override suspend fun putGoalEntry(entry: SavingGoalOperationEntity) {
        database.savingGoalOperationDao().upsert(entry)
        changed(SyncEntityType.SAVING_GOAL_OPERATION, entry.id)
    }

    override suspend fun removeGoalEntry(id: String) {
        database.savingGoalOperationDao().deleteById(id)
        removed(SyncEntityType.SAVING_GOAL_OPERATION, id)
    }

    override suspend fun transaction(id: String) = database.transactionDao().getById(id)
    override suspend fun transactionsOfCategory(categoryId: String) =
        database.transactionDao().getByCategoryId(categoryId)

    override suspend fun putTransaction(transaction: TransactionEntity) {
        database.transactionDao().insertTransaction(transaction.copy(updatedAt = System.currentTimeMillis()))
        changed(SyncEntityType.TRANSACTION, transaction.id)
    }

    override suspend fun removeTransaction(id: String) {
        database.transactionDao().deleteTransactionById(id)
        removed(SyncEntityType.TRANSACTION, id)
    }

    override suspend fun balance() = database.transactionDao().getCurrentBalance()

    override suspend fun systemCategoryId(title: String): String {
        database.categoryDao().getCategoryByTitle(title)?.let { return it.id }
        val id = CategoryRules.stableDefaultId(title)
        database.categoryDao().insert(
            CategoryEntity(
                id = id, title = title, isSystem = true,
                iconEmoji = when (title) { "SAVING_GOAL" -> "🐷"; "DEBT_CREDIT_PAYABLE" -> "💸"; else -> "📥" },
                isExpense = title != "DEBT_CREDIT_RECEIVABLE"
            )
        )
        changed(SyncEntityType.CATEGORY, id)
        return id
    }
}
