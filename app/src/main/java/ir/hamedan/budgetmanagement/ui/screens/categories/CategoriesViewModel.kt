package ir.hamedan.budgetmanagement.ui.screens.categories

import ir.hamedan.budgetmanagement.platform.environment.AppEnvironment
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.utils.viewModelErrorHandler
import ir.hamedan.budgetmanagement.utils.StringMapper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.repository.CategoryRepository
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoriesViewModel(
    private val categoryRepository: CategoryRepository,
    private val environment: AppEnvironment
) : ViewModel() {
    val categories: StateFlow<List<CategoryEntity>?> = categoryRepository.getAllCategories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _errorMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val errorMessage = _errorMessage

    /** Last line of defence: an unexpected failure becomes a localized message, never a crash. */
    private val errorHandler = viewModelErrorHandler({ environment.isPersian }, "CategoriesVM") { _errorMessage.tryEmit(it) }


    private val _transactionCountsMap = MutableStateFlow<Map<String, Int>>(emptyMap())
    val transactionCountsMap: StateFlow<Map<String, Int>> = _transactionCountsMap.asStateFlow()

    private val _transactionTotalsMap = MutableStateFlow<Map<String, Long>>(emptyMap())
    val transactionTotalsMap: StateFlow<Map<String, Long>> = _transactionTotalsMap.asStateFlow()

    // استیت برای نگهداری شناسه (String) دسته‌بندی‌هایی که موقتاً در UI مخفی شده‌اند[cite: 10, 19]
    private val _hiddenCategories = MutableStateFlow<Set<String>>(emptySet())
    val hiddenCategories: StateFlow<Set<String>> = _hiddenCategories.asStateFlow()

    init {
        observeCategoryTransactionCounts()
    }

    private fun observeCategoryTransactionCounts() {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            categories.collectLatest { categoryList ->
                if (categoryList != null) {
                    val countsMap = mutableMapOf<String, Int>()
                    val totalsMap = mutableMapOf<String, Long>()
                    for (category in categoryList) {
                        // Transactions are linked by the stable category ID, not the title.
                        countsMap[category.id] = categoryRepository.getTransactionCount(category.id)
                        totalsMap[category.id] = categoryRepository.getTransactionTotal(category.id)
                    }
                    _transactionCountsMap.value = countsMap
                    _transactionTotalsMap.value = totalsMap
                }
            }
        }
    }

    /** [onResult] با `true` فقط بعد از ذخیره‌ی واقعی دسته‌بندی صدا زده می‌شود (برای شیت موفقیت). */
    fun addCategory(
        title: String,
        iconEmoji: String,
        isExpense: Boolean,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            val normalizedTitle = title.trim()
            if (categories.value.orEmpty().any { it.title.trim().equals(normalizedTitle, ignoreCase = true) }) {
                _errorMessage.emit(environment.text(R.string.categories_name_in_use))
                onResult(false)
                return@launch
            }
            categoryRepository.insertCategory(
                CategoryEntity(
                    title = normalizedTitle,
                    iconEmoji = iconEmoji,
                    isExpense = isExpense
                )
            )
            onResult(true)

            val typeTextFa = if (isExpense) "هزینه" else "درآمد"
            val typeTextEn = if (isExpense) "expense" else "income"

            environment.notify(
                notificationType = NotificationType.CATEGORY_ADD,
                type = "SUCCESS",
                titleFa = "دسته بندی جدید اضافه شد",
                titleEn = "New Category Added",
                descFa = "دسته‌بندی «$title» به عنوان $typeTextFa اضافه شد.",
                descEn = "Category \"$title\" was added as $typeTextEn.",
                tag = "CATEGORY_ADD_${title}_${System.currentTimeMillis()}"
            )
        }
    }

    /** [onResult] مثل [addCategory]: `true` فقط بعد از ذخیره‌ی واقعی تغییرات. */
    fun updateCategory(
        category: CategoryEntity,
        newTitle: String,
        newEmoji: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            val normalizedTitle = newTitle.trim()
            val renamed = normalizedTitle != category.title.trim()
            if (renamed && categories.value.orEmpty().any { it.id != category.id && it.title.trim().equals(normalizedTitle, ignoreCase = true) }) {
                _errorMessage.emit(environment.text(R.string.categories_name_in_use))
                onResult(false)
                return@launch
            }
            categoryRepository.updateCategory(category, normalizedTitle, newEmoji)
            onResult(true)

            environment.notify(
                notificationType = NotificationType.CATEGORY_UPDATE,
                type = "WARNING",
                titleFa = "دسته بندی ویرایش شد",
                titleEn = "Category Updated",
                descFa = if (renamed) "دسته‌بندی «${StringMapper.getCategoryName(category.title, true)}» به «$normalizedTitle» تغییر یافت."
                else "دسته‌بندی «${StringMapper.getCategoryName(category.title, true)}» ویرایش شد.",
                descEn = if (renamed) "Category \"${StringMapper.getCategoryName(category.title, false)}\" was updated to \"$normalizedTitle\"."
                else "Category \"${StringMapper.getCategoryName(category.title, false)}\" was updated.",
                tag = "CATEGORY_UPDATE_${newTitle}_${System.currentTimeMillis()}"
            )
        }
    }

    suspend fun getTransactionCount(categoryTitle: String): Int {
        return categoryRepository.getTransactionCount(categoryTitle)
    }

    suspend fun getBudgetLimitCount(categoryTitle: String): Int {
        return categoryRepository.getBudgetLimitCount(categoryTitle)
    }

    fun softDeleteCategory(category: CategoryEntity) {
        _hiddenCategories.value = _hiddenCategories.value + category.id
    }

    fun restoreCategory(category: CategoryEntity) {
        _hiddenCategories.value = _hiddenCategories.value - category.id
    }

    fun commitDeleteCategory(category: CategoryEntity) {
        _hiddenCategories.value = _hiddenCategories.value - category.id
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            categoryRepository.deleteCategoryWithReassignment(category)

            environment.notify(
                notificationType = NotificationType.CATEGORY_DELETE,
                type = "ERROR",
                titleFa = "دسته بندی حذف شد",
                titleEn = "Category Deleted",
                descFa = "دسته بندی دسته‌بندی «${category.title}» حذف شد.",
                descEn = "Category ${category.title} was deleted.",
                tag = "Category_DELETE_${category.id}_${System.currentTimeMillis()}"
            )
        }
    }
}