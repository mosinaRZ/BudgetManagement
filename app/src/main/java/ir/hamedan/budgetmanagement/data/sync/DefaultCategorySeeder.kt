package ir.hamedan.budgetmanagement.data.sync

import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.repository.CategoryRepository
import ir.hamedan.budgetmanagement.utils.CategoryRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Creates the built-in categories that are missing. Startup, sign-in and guest entry can all ask
 * at the same moment; the check and the inserts happen under [gate] so each category is created
 * once and no synchronization sees a half-seeded set.
 */
class DefaultCategorySeeder(
    private val gate: SyncGate,
    private val categoryRepository: CategoryRepository,
    private val isAuthenticated: () -> Boolean,
    private val sync: suspend () -> Unit
) {
    suspend fun seedIfNeeded() {
        // Pull the account's existing data first so a second device reuses its categories.
        if (isAuthenticated()) {
            try {
                sync()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline: stable ids make a later merge converge.
            }
        }
        gate.exclusive {
            val existing = categoryRepository.getAllCategories().first().map { it.title }.toSet()
            DEFAULTS.filterNot { it.title in existing }.forEach { definition ->
                categoryRepository.insertCategory(
                    CategoryEntity(
                        // Stable ids make simultaneous first sign-ins on different devices converge.
                        id = CategoryRules.stableDefaultId(definition.title),
                        title = definition.title,
                        iconEmoji = definition.emoji,
                        isExpense = definition.isExpense,
                        isSystem = definition.isSystem
                    )
                )
            }
        }
    }

    private class Definition(val title: String, val emoji: String, val isExpense: Boolean, val isSystem: Boolean = false)

    private companion object {
        val DEFAULTS = listOf(
            Definition("FOOD", "🍕", true),
            Definition("TRANSPORT", "🚗", true),
            Definition("SHOPPING", "🛍️", true),
            Definition("BILL", "📄", true),
            Definition("DEBT_CREDIT_PAYABLE", "💸", true, isSystem = true),
            Definition("SALARY", "💰", false),
            Definition("INVESTMENT", "📈", false),
            Definition("DEBT_CREDIT_RECEIVABLE", "📥", false, isSystem = true),
            Definition("SAVING_GOAL", "🐷", true, isSystem = true)
        )
    }
}
