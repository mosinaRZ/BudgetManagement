package ir.hamedan.budgetmanagement.data.sync

import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.SyncLocalDataSource
import ir.hamedan.budgetmanagement.utils.CategoryRules

/**
 * Releases up to 1.2.1 created the UNCATEGORIZED fallback with a random id on every device.
 * Moves everything onto the one stable id and removes the copies. Safe to run at any time.
 */
class UncategorizedMerge(
    private val database: AppDatabase,
    private val local: SyncLocalDataSource
) {
    suspend fun run() = local.transaction {
        val categories = database.categoryDao()
        val all = categories.getAllSnapshot().filter { it.title == TITLE }
        val stableId = CategoryRules.stableDefaultId(TITLE)
        val duplicates = all.filter { it.id != stableId }
        if (duplicates.isEmpty()) return@transaction

        val now = System.currentTimeMillis()
        if (all.none { it.id == stableId }) {
            categories.insert(duplicates.minBy { it.createdAt }.copy(id = stableId, isSystem = true, updatedAt = now))
            local.recordMutationInTransaction(SyncEntityType.CATEGORY, stableId, now, false)
        }
        duplicates.forEach { duplicate ->
            database.transactionDao().getByCategoryId(duplicate.id).forEach { transaction ->
                database.transactionDao().insertTransaction(transaction.copy(categoryId = stableId, updatedAt = now))
                local.recordMutationInTransaction(SyncEntityType.TRANSACTION, transaction.id, now, false)
            }
            database.budgetLimitDao().getAllSnapshot().filter { it.categoryId == duplicate.id }.forEach { limit ->
                database.budgetLimitDao().insertOrUpdate(limit.copy(categoryId = stableId, updatedAt = now))
                local.recordMutationInTransaction(SyncEntityType.BUDGET_LIMIT, limit.id, now, false)
            }
            categories.delete(duplicate)
            local.recordMutationInTransaction(SyncEntityType.CATEGORY, duplicate.id, now, true)
        }
    }

    private companion object {
        const val TITLE = "UNCATEGORIZED"
    }
}
