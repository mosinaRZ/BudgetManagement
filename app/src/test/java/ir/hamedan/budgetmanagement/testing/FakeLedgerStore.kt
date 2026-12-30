package ir.hamedan.budgetmanagement.testing

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalOperationEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.domain.ledger.LedgerStore

/** In-memory store with real rollback; [failOn] injects a crash at a chosen write. */
class FakeLedgerStore : LedgerStore {
    var debts = mapOf<String, DebtCreditEntity>()
    var debtEntryRows = mapOf<String, DebtPaymentEntity>()
    var goals = mapOf<String, SavingGoalEntity>()
    var goalEntryRows = mapOf<String, SavingGoalOperationEntity>()
    var transactions = mapOf<String, TransactionEntity>()
    var openingBalance = 0L
    var failOn: String? = null

    private fun write(name: String) { if (name == failOn) throw IllegalStateException("injected: $name") }
    private fun snapshot(): List<Any> = listOf(debts, debtEntryRows, goals, goalEntryRows, transactions)

    @Suppress("UNCHECKED_CAST")
    override suspend fun <T> atomic(block: suspend () -> T): T {
        val before = snapshot()
        return try {
            block()
        } catch (e: Exception) {
            debts = before[0] as Map<String, DebtCreditEntity>
            debtEntryRows = before[1] as Map<String, DebtPaymentEntity>
            goals = before[2] as Map<String, SavingGoalEntity>
            goalEntryRows = before[3] as Map<String, SavingGoalOperationEntity>
            transactions = before[4] as Map<String, TransactionEntity>
            throw e
        }
    }

    override suspend fun debt(id: String) = debts[id]
    override suspend fun putDebt(debt: DebtCreditEntity) { write("debt"); debts = debts + (debt.id to debt) }
    override suspend fun removeDebt(id: String) { debts = debts - id }
    override suspend fun debtEntries(debtId: String) =
        debtEntryRows.values.filter { it.debtCreditId == debtId }.sortedBy { it.createdAt }
    override suspend fun debtEntryOfTransaction(transactionId: String) =
        debtEntryRows.values.firstOrNull { it.transactionId == transactionId }
    override suspend fun putDebtEntry(entry: DebtPaymentEntity) {
        write("debtEntry"); debtEntryRows = debtEntryRows + (entry.id to entry)
    }
    override suspend fun removeDebtEntry(id: String) { debtEntryRows = debtEntryRows - id }
    override suspend fun goal(id: String) = goals[id]
    override suspend fun putGoal(goal: SavingGoalEntity) { write("goal"); goals = goals + (goal.id to goal) }
    override suspend fun removeGoal(id: String) { goals = goals - id }
    override suspend fun goalEntries(goalId: String) =
        goalEntryRows.values.filter { it.goalId == goalId }.sortedBy { it.createdAt }
    override suspend fun goalEntryOfTransaction(transactionId: String) =
        goalEntryRows.values.firstOrNull { it.transactionId == transactionId }
    override suspend fun putGoalEntry(entry: SavingGoalOperationEntity) {
        write("goalEntry"); goalEntryRows = goalEntryRows + (entry.id to entry)
    }
    override suspend fun removeGoalEntry(id: String) { goalEntryRows = goalEntryRows - id }
    override suspend fun transaction(id: String) = transactions[id]
    override suspend fun transactionsOfCategory(categoryId: String) =
        transactions.values.filter { it.categoryId == categoryId }
    override suspend fun putTransaction(transaction: TransactionEntity) {
        write("transaction"); transactions = transactions + (transaction.id to transaction)
    }
    override suspend fun removeTransaction(id: String) { transactions = transactions - id }
    override suspend fun balance() = openingBalance +
        transactions.values.sumOf { if (it.type == "INCOME") it.amount else -it.amount }
    override suspend fun systemCategoryId(title: String) = title
}
