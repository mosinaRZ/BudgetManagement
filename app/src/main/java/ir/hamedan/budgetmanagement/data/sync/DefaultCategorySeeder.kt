package ir.hamedan.budgetmanagement.data.sync

import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.repository.CategoryRepository
import ir.hamedan.budgetmanagement.utils.CategoryRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Creates the built-in categories ONCE, in a workspace that has never had any.
 *
 * After that the categories belong to the user: a renamed or deleted built-in one is never
 * restored. No flag is needed to remember this, because the system categories cannot be
 * deleted, so an initialized workspace is never empty again.
 *
 * Startup, sign-in and guest entry can all ask at the same moment; the check and the insert
 * happen under [gate].
 */
class DefaultCategorySeeder(
    private val gate: SyncGate,
    private val categoryRepository: CategoryRepository,
    private val isAuthenticated: () -> Boolean,
    /** Synchronizes; true only when the whole account was pulled. */
    private val sync: suspend () -> Boolean,
    /** True when the server already holds data of this account, deletions included. */
    private val accountHasHistory: suspend () -> Boolean
) {
    suspend fun seedIfNeeded() {
        val signedIn = isAuthenticated()
        // Pull the account's existing data first so a second device reuses its categories.
        val pulled = signedIn && try {
            sync()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        seedIfUntouched(signedIn, pulled)
    }

    /** For a background sync that just succeeded: finishes a seeding that had to wait. */
    suspend fun seedAfterSync() = seedIfUntouched(signedIn = true, pulled = true)

    private suspend fun seedIfUntouched(signedIn: Boolean, pulled: Boolean) = gate.exclusive {
        // The session changed while we were synchronizing: whoever changed it seeds again.
        if (signedIn != isAuthenticated()) return@exclusive
        if (categoryRepository.getAllCategories().first().isNotEmpty()) return@exclusive
        // Signed in but the account is unknown or already used: never guess, never overwrite.
        if (signedIn && (!pulled || accountHasHistory())) return@exclusive

        categoryRepository.insertCategories(
            DEFAULTS.map { definition ->
                CategoryEntity(
                    // Stable ids make simultaneous first sign-ins on different devices converge.
                    id = CategoryRules.stableDefaultId(definition.title),
                    title = definition.title,
                    iconEmoji = definition.emoji,
                    isExpense = definition.isExpense,
                    isSystem = definition.isSystem
                )
            }
        )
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