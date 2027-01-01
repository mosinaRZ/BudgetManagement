package ir.hamedan.budgetmanagement.ui.screens.transactions

import ir.hamedan.budgetmanagement.platform.environment.AppEnvironment
import androidx.annotation.StringRes
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.domain.ledger.LedgerException
import ir.hamedan.budgetmanagement.domain.ledger.MoneyLedger
import ir.hamedan.budgetmanagement.domain.ledger.TransactionSnapshot
import ir.hamedan.budgetmanagement.utils.message
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import ir.hamedan.budgetmanagement.utils.viewModelErrorHandler
import ir.hamedan.budgetmanagement.utils.ErrorMessages
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.utils.CategoryRules
import kotlinx.coroutines.flow.first
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import ir.hamedan.budgetmanagement.data.repository.CategoryRepository
import ir.hamedan.budgetmanagement.data.repository.NotificationRepository
import ir.hamedan.budgetmanagement.data.repository.TransactionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class TimeFilter(@StringRes val titleRes: Int) {
    DAILY(R.string.transactions_view_model_daily),
    WEEKLY(R.string.transactions_view_model_weekly),
    MONTHLY(R.string.transactions_view_model_monthly),
    ALL(R.string.transactions_view_model_all)
}

enum class TransactionTypeFilter(@StringRes val titleRes: Int) {
    ALL(R.string.transactions_view_model_all_2),
    INCOME(R.string.transactions_view_model_income),
    EXPENSE(R.string.transactions_view_model_expense),
    UNCATEGORIZED(R.string.transactions_view_model_uncategorized)
}

enum class SortOrder(@StringRes val titleRes: Int) {
    NEWEST(R.string.transactions_view_model_newest),
    OLDEST(R.string.transactions_view_model_oldest),
    HIGHEST_AMOUNT(R.string.transactions_view_model_highest_amount),
    LOWEST_AMOUNT(R.string.transactions_view_model_lowest_amount)
}

data class FilterState(
    val timeFilter: TimeFilter = TimeFilter.ALL,
    val typeFilter: TransactionTypeFilter = TransactionTypeFilter.ALL,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val isCustomFilterActive: Boolean = false
)

class TransactionViewModel(
    private val environment: AppEnvironment,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val notificationRepository: NotificationRepository,
    private val ledger: MoneyLedger
) : ViewModel() {

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    /** Whether anything at all is recorded, regardless of the active search and filters. */
    private val _hasAnyTransaction = MutableStateFlow(false)
    val hasAnyTransaction: StateFlow<Boolean> = _hasAnyTransaction

    private val _errorMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val errorMessage: SharedFlow<String> = _errorMessage.asSharedFlow()

    private val isPersian: Boolean get() = environment.isPersian

    /** Last line of defence: an unexpected failure becomes a localized message, never a crash. */
    private val errorHandler = viewModelErrorHandler({ environment.isPersian }, "TransactionVM") { _errorMessage.tryEmit(it) }

    val currencyUnit: StateFlow<String> = CurrencySharedPreferences.currencyFlow

    val categories: StateFlow<List<CategoryEntity>> =
        categoryRepository.getAllCategories()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val expenseCategories: StateFlow<List<CategoryEntity>> =
        categoryRepository.getCategoriesByExpenseStatus(isExpense = true)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val incomeCategories: StateFlow<List<CategoryEntity>> =
        categoryRepository.getCategoriesByExpenseStatus(isExpense = false)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val searchQuery = MutableStateFlow("")
    val filterState = MutableStateFlow(FilterState())

    val filteredTransactions: StateFlow<List<TransactionEntity>> = combine(
        transactionRepository.getAllTransactions()
            // A failing database stream must end the loading state and report once, not crash the screen.
            .catch { e ->
                _errorMessage.tryEmit(ErrorMessages.of(e, isPersian))
                emit(emptyList())
            }
            .onEach {
                _hasAnyTransaction.value = it.isNotEmpty()
                _isLoading.value = false
            },
        searchQuery,
        filterState
    ) { transactions, query, filter ->
        var list = transactions.filter { transaction ->
            val matchesType = when (filter.typeFilter) {
                TransactionTypeFilter.ALL -> true
                TransactionTypeFilter.INCOME -> transaction.type == "INCOME"
                TransactionTypeFilter.EXPENSE -> transaction.type == "EXPENSE"
                TransactionTypeFilter.UNCATEGORIZED -> {
                    val category = transaction.categoryId.trim()
                    category.equals("UNCATEGORIZED", ignoreCase = true) ||
                            category == "دسته‌بندی نشده" ||
                            category == "دسته بندی نشده"
                }
            }

            val matchesTime = if (filter.startDate != null && filter.endDate != null) {
                transaction.timestamp in filter.startDate..filter.endDate
            } else {
                isWithinTimeFilter(transaction.timestamp, filter.timeFilter)
            }

            val matchesSearch = query.isBlank() ||
                    transaction.title.contains(query, ignoreCase = true) ||
                    transaction.categoryId.contains(query, ignoreCase = true)

            matchesType && matchesTime && matchesSearch
        }

        list = when (filter.sortOrder) {
            SortOrder.NEWEST -> list.sortedByDescending { it.timestamp }
            SortOrder.OLDEST -> list.sortedBy { it.timestamp }
            SortOrder.HIGHEST_AMOUNT -> list.sortedByDescending { it.amount }
            SortOrder.LOWEST_AMOUNT -> list.sortedBy { it.amount }
        }

        list
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onSearchQueryChanged(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun setQuickTimeFilter(timeFilter: TimeFilter) {
        filterState.value = filterState.value.copy(
            timeFilter = timeFilter,
            startDate = null,
            endDate = null,
            isCustomFilterActive = false
        )
    }

    fun applyCustomFilter(
        timeFilter: TimeFilter,
        typeFilter: TransactionTypeFilter,
        sortOrder: SortOrder,
        startDate: Long?,
        endDate: Long?
    ) {
        filterState.value = FilterState(
            timeFilter = timeFilter,
            typeFilter = typeFilter,
            sortOrder = sortOrder,
            startDate = startDate,
            endDate = endDate,
            isCustomFilterActive = true
        )
    }

    fun clearFilter() {
        filterState.value = FilterState()
    }

    /** What each deletion reversed, for undo. */
    private val deleted = java.util.concurrent.ConcurrentHashMap<String, TransactionSnapshot>()

    fun deleteTransaction(transaction: TransactionEntity) = deleteTransaction(transaction.id)

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch(errorHandler) {
            try {
                ledger.deleteTransaction(transactionId)?.let { deleted[transactionId] = it }
            } catch (e: LedgerException) {
                _errorMessage.emit(environment.ledgerMessage(e))
            }
            environment.refreshBalanceWidget()
        }
    }

    fun commitDeleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch(errorHandler) {
            val txTitle = transaction.title.ifEmpty { "تراکنش" }
            environment.notify(
                notificationType = NotificationType.TRANSACTION_DELETE,
                type = "ERROR",
                titleFa = "حذف تراکنش",
                titleEn = "Transaction Deleted",
                descFa = "تراکنش «$txTitle» با موفقیت حذف شد.",
                descEn = "Transaction \"$txTitle\" was successfully deleted.",
                tag = "TX_DELETE_${transaction.id}_${System.currentTimeMillis()}"
            )
        }
    }

    fun restoreTransaction(transaction: TransactionEntity) {
        viewModelScope.launch(errorHandler) {
            val snapshot = deleted.remove(transaction.id)
            if (snapshot != null) ledger.restoreTransaction(snapshot)
            else transactionRepository.insertTransaction(transaction)
            environment.refreshBalanceWidget()
        }
    }

    /** یک تراکنش را با شناسه می‌خواند (برای صفحه‌ی ویرایش)؛ اگر پیدا نشد null. */
    suspend fun findTransaction(transactionId: String): TransactionEntity? =
        transactionRepository.getAllTransactions().first().firstOrNull { it.id == transactionId }

    /** [onResult] با `true` فقط بعد از ذخیره‌ی واقعی ویرایش صدا زده می‌شود (برای شیت موفقیت). */
    fun updateTransaction(transaction: TransactionEntity, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(errorHandler) {
            // انتقال تراکنش به دسته‌ی «قلک» ممنوع است؛ فقط تراکنش‌های خودِ قلک می‌توانند در آن بمانند.
            val target = categoryRepository.getAllCategories().first()
                .firstOrNull { it.id == transaction.categoryId }
            if (target != null && !CategoryRules.isUserSelectable(target)) {
                val existing = transactionRepository.getAllTransactions().first()
                    .firstOrNull { it.id == transaction.id }
                if (existing?.categoryId != transaction.categoryId) {
                    onResult(false)
                    return@launch
                }
            }

            try {
                ledger.updateTransaction(transaction)
            } catch (e: LedgerException) {
                _errorMessage.emit(environment.ledgerMessage(e))
                onResult(false)
                return@launch
            }
            onResult(true)
            environment.refreshBalanceWidget()

            environment.notify(
                notificationType = NotificationType.TRANSACTION_EDIT,
                type = "WARNING",
                titleFa = "ویرایش تراکنش",
                titleEn = "Transaction Updated",
                descFa = "تراکنش «${transaction.title}» به‌روزرسانی شد.",
                descEn = "Transaction \"${transaction.title}\" was updated.",
                tag = "TX_EDIT_${transaction.id}_${System.currentTimeMillis()}"
            )
        }
    }

    private fun isWithinTimeFilter(timestamp: Long, filter: TimeFilter): Boolean {
        if (filter == TimeFilter.ALL) return true

        val txCalendar = Calendar.getInstance().apply { timeInMillis = timestamp }
        val now = Calendar.getInstance()

        return when (filter) {
            TimeFilter.DAILY -> {
                txCalendar.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                        txCalendar.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
            }

            TimeFilter.WEEKLY -> {
                txCalendar.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                        txCalendar.get(Calendar.WEEK_OF_YEAR) == now.get(Calendar.WEEK_OF_YEAR)
            }

            TimeFilter.MONTHLY -> {
                txCalendar.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                        txCalendar.get(Calendar.MONTH) == now.get(Calendar.MONTH)
            }

            TimeFilter.ALL -> true
        }
    }
}