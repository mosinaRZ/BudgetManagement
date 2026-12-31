package ir.hamedan.budgetmanagement.data.repository

import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {

    fun getAllCategories(): Flow<List<CategoryEntity>>

    suspend fun insertCategory(
        category: CategoryEntity
    )

    /** Inserts all of [categories] or none of them. */
    suspend fun insertCategories(categories: List<CategoryEntity>)

    suspend fun updateCategory(
        category: CategoryEntity,
        newTitle: String,
        newEmoji: String
    )

    fun getCategoriesByExpenseStatus(
        isExpense: Boolean
    ): Flow<List<CategoryEntity>>

    suspend fun getTransactionCount(
        categoryId: String
    ): Int

    suspend fun getTransactionTotal(
        categoryId: String
    ): Long

    suspend fun getBudgetLimitCount(
        categoryId: String
    ): Int

    suspend fun deleteCategoryWithReassignment(
        category: CategoryEntity
    ): Int
}