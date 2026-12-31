package ir.hamedan.budgetmanagement.testing

import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.repository.CategoryRepository
import ir.hamedan.budgetmanagement.data.repository.DebtCreditRepository
import ir.hamedan.budgetmanagement.data.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.yield

class FakeCategoryRepository(vararg initial: CategoryEntity) : CategoryRepository {
    val inserted = mutableListOf<CategoryEntity>()
    private val items = initial.toMutableList()

    override fun getAllCategories(): Flow<List<CategoryEntity>> = flow {
        val snapshot = items.toList()
        yield() // lets a second caller interleave, as a real query does
        emit(snapshot)
    }

    override suspend fun insertCategory(category: CategoryEntity) {
        yield()
        items += category
        inserted += category
    }

    override suspend fun insertCategories(categories: List<CategoryEntity>) =
        categories.forEach { insertCategory(it) }

    override suspend fun updateCategory(category: CategoryEntity, newTitle: String, newEmoji: String) = Unit
    override fun getCategoriesByExpenseStatus(isExpense: Boolean): Flow<List<CategoryEntity>> = flowOf(emptyList())
    override suspend fun getTransactionCount(categoryId: String) = 0
    override suspend fun getTransactionTotal(categoryId: String) = 0L
    override suspend fun getBudgetLimitCount(categoryId: String) = 0
    override suspend fun deleteCategoryWithReassignment(category: CategoryEntity) = 0
}

class FakeDebtCreditRepository : DebtCreditRepository {
    val items = mutableMapOf<String, DebtCreditEntity>()
    override fun getAllDebtCredits(): Flow<List<DebtCreditEntity>> = flowOf(items.values.toList())
    override suspend fun insertOrUpdate(debtCredit: DebtCreditEntity) { items[debtCredit.id] = debtCredit }
    override suspend fun update(debtCredit: DebtCreditEntity) { items[debtCredit.id] = debtCredit }
    override suspend fun deleteById(id: String) { items.remove(id) }
    override suspend fun updateSettledStatus(id: String, isSettled: Boolean, paidAmount: Long) = Unit
    override suspend fun getById(id: String) = items[id]
}

class FakeTransactionRepository : TransactionRepository {
    override fun getAllTransactions(): Flow<List<TransactionEntity>> = flowOf(emptyList())
    override suspend fun insertTransaction(transaction: TransactionEntity) = Unit
    override suspend fun deleteTransactionById(id: String) = Unit
    override suspend fun getTransactionCountForCategory(categoryId: String) = 0
    override suspend fun reassignCategoryForTransactions(oldCategoryId: String, newCategoryId: String) = Unit
    override suspend fun getTransactionsBetween(start: Long, end: Long): List<TransactionEntity> = emptyList()
    override suspend fun getBalanceBefore(beforeDate: Long) = 0L
    override suspend fun getCurrentBalance() = 0L
}