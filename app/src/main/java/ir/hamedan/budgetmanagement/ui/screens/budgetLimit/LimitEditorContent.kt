package ir.hamedan.budgetmanagement.ui.screens.budgetLimit

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.local.models.BudgetLimitEntity
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.SuccessBottomSheet
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.components.SwipeToConfirmButton
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmount
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.screens.add.AmountHero
import ir.hamedan.budgetmanagement.ui.screens.add.CategoryTile
import ir.hamedan.budgetmanagement.ui.screens.add.MAX_AMOUNT_DIGITS
import ir.hamedan.budgetmanagement.ui.screens.add.NumericKeypad
import ir.hamedan.budgetmanagement.ui.screens.add.PrimaryActionButton
import ir.hamedan.budgetmanagement.ui.screens.add.appendDigits
import ir.hamedan.budgetmanagement.ui.screens.budget.BudgetLimitViewModel
import ir.hamedan.budgetmanagement.ui.screens.budget.findOverlappingLimit
import ir.hamedan.budgetmanagement.utils.StringMapper
import kotlinx.coroutines.launch

/**
 * جزئیات مخصوص سقف: مدت، سقف روزانه و مصرف تا امروز در همین بازه.
 * اگر هم‌اکنون از سقف جدید گذشته باشی، همان‌جا هشدار داده می‌شود.
 */
@Composable
internal fun LimitInsightRows(
    days: Int,
    capDisplay: Long,
    periodSpentToman: Long,
    currencyUnit: String,
    isPersian: Boolean
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val capStored = displayToStored(capDisplay, currencyUnit)
    val perDay = if (days > 0) capDisplay / days else 0L
    val spentDisplay = MoneyContract.displayFromStorage(periodSpentToman, currencyUnit)
    val isOver = capStored > 0L && periodSpentToman > capStored
    val percent = if (capStored > 0L) (periodSpentToman * 100L / capStored).toInt() else 0

    LimitReviewRow(
        label = resources.getString(R.string.budget_limit_editor_duration_2),
        value = daysText(days, isPersian)
    )
    if (perDay > 0L) {
        LimitReviewRow(
            label = resources.getString(R.string.budget_limit_editor_daily_allowance),
            value = resources.getString(R.string.budget_limit_editor_about, formatSuccessAmount(perDay, currencyUnit, false), formatSuccessAmount(perDay, currencyUnit, true))
        )
    }
    if (periodSpentToman > 0L) {
        LimitReviewRow(
            label = resources.getString(R.string.budget_limit_editor_spent_so_far),
            value = "${formatSuccessAmount(spentDisplay, currencyUnit, isPersian)} (${percentText(percent, isPersian)})",
            valueColor = if (isOver) scheme.error else Color.Unspecified
        )
    }
    if (isOver) {
        Spacer(Modifier.height(8.dp))
        InfoBanner(
            text = resources.getString(R.string.budget_limit_editor_you_re_already_over_this),
            color = scheme.error,
            showWarningIcon = true
        )
    }
}

// -----------------------------------------------------------------------------
// ویرایش سقف (صفحه‌ی تک‌پنل)
// -----------------------------------------------------------------------------

/**
 * ویرایش تمام‌صفحه‌ی یک سقف، با همان زبان طراحی ویرایش تراکنش:
 * مبلغ بزرگ و لمس‌پذیر (با لمس، کیبورد اختصاصی باز می‌شود)، ردیف افقی دسته‌ها،
 * ویرایشگر بازه و دکمه‌ی سوایپ که تا زمان ایجاد تغییر غیرفعال است.
 */
@Composable
fun EditBudgetLimitScreen(
    limitId: String,
    onClose: () -> Unit = {},
    viewModel: BudgetLimitViewModel = appViewModel()
) {
    val context = LocalContext.current
    val isPersian = remember { LocaleHelper.getLanguage(context) == "fa" }
    var original by remember { mutableStateOf<BudgetLimitEntity?>(null) }

    LaunchedEffect(limitId) {
        val found = viewModel.findLimit(limitId)
        // سقف (مثلاً بین دو صفحه) حذف یا منقضی شده؛ بی‌صدا برمی‌گردیم.
        if (found == null || System.currentTimeMillis() > found.endDate) onClose() else original = found
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AuroraBackground()
        val limit = original
        if (limit == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LimitEditorContent(limit = limit, isPersian = isPersian, viewModel = viewModel, onClose = onClose)
        }
    }
}

@Composable
internal fun LimitEditorContent(
    limit: BudgetLimitEntity,
    isPersian: Boolean,
    viewModel: BudgetLimitViewModel,
    onClose: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val currencyUnit by CurrencySharedPreferences.currencyFlow.collectAsState()
    val rawCategories by viewModel.expenseCategories.collectAsState()
    val limits by viewModel.allLimits.collectAsState()
    val categories = remember(rawCategories) { selectableLimitCategories(rawCategories) }

    val today = remember { todayEpochDay() }
    val initialStartDay = remember(limit.id) { millisToDay(limit.startDate) }
    val initialEndDay = remember(limit.id) { millisToDay(limit.endDate) }
    val initialAmount = remember(limit.id, currencyUnit) {
        MoneyContract.displayFromStorage(limit.maxLimit, currencyUnit).toString().take(MAX_AMOUNT_DIGITS)
    }
    val presets = remember(today, isPersian) { buildPresets(today, isPersian) }

    val form = rememberSaveable(limit.id, saver = LimitFormState.Saver) {
        LimitFormState(
            categoryId = limit.categoryId,
            amount = initialAmount,
            startDay = initialStartDay,
            endDay = initialEndDay
        )
    }
    var editingAmount by rememberSaveable { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var resetKey by remember { mutableIntStateOf(0) }
    var successSheet by remember { mutableStateOf<SuccessSheetContent?>(null) }
    var periodSpentToman by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        viewModel.errorMessage.collect { message -> snackbarHostState.showError(message) }
    }

    val accent = scheme.tertiary
    val onAccent = scheme.onTertiary
    val selectedCategory = categories.find { it.id == form.categoryId }

    LaunchedEffect(form.categoryId, form.startDay, form.endDay) {
        periodSpentToman = if (form.hasCategory && form.isPeriodValid) {
            viewModel.spentBetween(form.categoryId, dayToMillis(form.startDay), dayEndMillis(form.endDay))
        } else 0L
    }

    val conflict = remember(limits, form.categoryId, form.startDay, form.endDay) {
        if (!form.hasCategory || !form.isPeriodValid) null
        else findOverlappingLimit(
            limits = limits,
            categoryId = form.categoryId,
            startMillis = dayToMillis(form.startDay),
            endMillis = dayEndMillis(form.endDay),
            excludeId = limit.id
        )
    }

    // مقادیر نهایی و تشخیص تغییر
    val newStoredAmount = displayToStored(form.amountValue, currencyUnit)
    val hasChanges = form.categoryId != limit.categoryId ||
            newStoredAmount != limit.maxLimit ||
            form.startDay != initialStartDay ||
            form.endDay != initialEndDay

    fun toast(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun save() {
        val category = selectedCategory
        // دستگیره‌ی سوایپ به ابتدا برمی‌گردد و مشکل نشان داده می‌شود.
        if (!form.hasAmount || category == null || !form.isPeriodValid || conflict != null) {
            resetKey++
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            when {
                !form.hasAmount -> {
                    editingAmount = true
                    toast(resources.getString(R.string.budget_limit_editor_enter_an_amount))
                }

                category == null -> toast(resources.getString(R.string.add_transaction_pick_a_category))
                conflict != null -> toast(
                    resources.getString(R.string.budget_limit_editor_the_period_overlaps_another_limit)
                )

                else -> toast(resources.getString(R.string.budget_limit_editor_the_date_range_isn_t))
            }
            return
        }
        isSaving = true
        val categoryTitle = StringMapper.getCategoryName(category.title, isPersian)
        viewModel.saveBudgetLimit(
            categoryName = category.id,
            maxLimit = newStoredAmount.toDouble(),
            startDate = dayToMillis(form.startDay),
            endDate = dayToMillis(form.endDay),
            limitId = limit.id,
            onResult = { saved ->
                if (saved) {
                    successSheet = budgetLimitSavedContent(
                        isEdit = true,
                        categoryTitle = categoryTitle,
                        maxLimitToman = newStoredAmount,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian
                    )
                } else {
                    isSaving = false
                    resetKey++
                }
            }
        )
    }

    BackHandler(enabled = editingAmount && successSheet == null) { editingAmount = false }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent)))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            LimitEditTopBar(
                title = resources.getString(R.string.budget_limit_editor_edit_budget_limit),
                closeLabel = resources.getString(R.string.add_transaction_close),
                onClose = { if (editingAmount) editingAmount = false else onClose() }
            )

            // مبلغ: لمس‌پذیر؛ با لمس، کیبورد اختصاصی جای فیلدها را می‌گیرد.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(enabled = !editingAmount) { editingAmount = true }
                    .padding(vertical = 8.dp)
            ) {
                AmountHero(amount = form.amount, accent = accent, currencyUnit = currencyUnit, isPersian = isPersian)
                if (!editingAmount) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = resources.getString(R.string.budget_limit_editor_tap_to_change_the_cap),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }

            AnimatedContent(
                targetState = editingAmount,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    (slideInVertically(tween(260)) { it / 6 } + fadeIn(tween(260)))
                        .togetherWith(slideOutVertically(tween(200)) { it / 6 } + fadeOut(tween(160)))
                },
                label = "limitEditorPanel"
            ) { editing ->
                if (editing) {
                    Column(
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp)
                    ) {
                        NumericKeypad(
                            isPersian = isPersian,
                            onDigits = { digits -> form.amount = appendDigits(form.amount, digits) },
                            onBackspace = { form.amount = form.amount.dropLast(1) },
                            onClear = { form.amount = "" }
                        )
                        Spacer(Modifier.height(12.dp))
                        PrimaryActionButton(
                            text = resources.getString(R.string.budget_limit_editor_confirm_amount),
                            enabled = form.hasAmount && form.amount.length <= MAX_AMOUNT_DIGITS,
                            accent = accent,
                            onAccent = onAccent,
                            onClick = { editingAmount = false }
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                } else {
                    LimitDetailsPanel(
                        form = form,
                        categories = categories,
                        presets = presets,
                        minStartDay = today,
                        conflict = conflict,
                        categoryName = selectedCategory?.let { StringMapper.getCategoryName(it.title, isPersian) }.orEmpty(),
                        periodSpentToman = periodSpentToman,
                        accent = accent,
                        onAccent = onAccent,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        onCategoryPicked = { category ->
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            form.categoryId = category.id
                        }
                    ) {
                        SwipeToConfirmButton(
                            text = resources.getString(R.string.budget_limit_editor_swipe_to_save),
                            isPersian = isPersian,
                            resetTrigger = resetKey,
                            onConfirm = ::save,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = hasChanges && !isSaving,
                            accentColor = accent,
                            onBlockedAttempt = {
                                if (!isSaving) {
                                    toast(resources.getString(R.string.budget_limit_editor_nothing_has_changed_yet))
                                }
                            }
                        )
                    }
                }
            }
        }

        AppSnackbarHost(
            hostState = snackbarHostState,
            isPersian = isPersian,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 96.dp)
        )
    }

    successSheet?.let { content ->
        SuccessBottomSheet(
            content = content,
            isPersian = isPersian,
            onDismiss = {
                successSheet = null
                onClose()
            }
        )
    }
}

@Composable
internal fun LimitEditTopBar(title: String, closeLabel: String, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = closeLabel, tint = scheme.onSurface)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        // هم‌وزن دکمه‌ی بستن تا عنوان وسط بماند.
        Spacer(Modifier.width(48.dp))
    }
}

/** فیلدهای قابل‌ویرایش؛ دکمه‌ی ذخیره از بیرون در [action] داده می‌شود تا زیر اسکرول ثابت بماند. */
@Composable
internal fun LimitDetailsPanel(
    form: LimitFormState,
    categories: List<CategoryEntity>,
    presets: List<PeriodPreset>,
    minStartDay: Long,
    conflict: BudgetLimitEntity?,
    categoryName: String,
    periodSpentToman: Long,
    accent: Color,
    onAccent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    onCategoryPicked: (CategoryEntity) -> Unit,
    action: @Composable () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()

    // دسته‌ی فعلی در ردیف افقی بیرون از دید نماند.
    LaunchedEffect(categories.size) {
        val index = categories.indexOfFirst { it.id == form.categoryId }
        if (index > 0) listState.scrollToItem(index)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(8.dp))

            Text(
                text = resources.getString(R.string.add_transaction_category),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                // فاصله‌ی اطراف جای بزرگ‌شدنِ کارتِ انتخاب‌شده است تا بریده نشود.
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) {
                items(items = categories, key = { it.id }) { category ->
                    Box(modifier = Modifier.width(100.dp)) {
                        CategoryTile(
                            emoji = category.iconEmoji,
                            name = StringMapper.getCategoryName(category.title, isPersian),
                            selected = category.id == form.categoryId,
                            suggested = false,
                            accent = accent,
                            onAccent = onAccent,
                            suggestedLabel = "",
                            onClick = { onCategoryPicked(category) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = resources.getString(R.string.budget_limit_editor_period_2),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            PeriodEditor(
                startDay = form.startDay,
                endDay = form.endDay,
                minStartDay = minStartDay,
                presets = presets,
                accent = accent,
                isPersian = isPersian,
                conflict = conflict,
                conflictCategoryName = categoryName,
                onPreset = { preset ->
                    form.setStart(preset.startDay)
                    form.setEnd(preset.endDay)
                },
                onStartChange = form::setStart,
                onEndChange = form::setEnd
            )

            Spacer(Modifier.height(8.dp))

            LimitInsightRows(
                days = form.dayCount,
                capDisplay = form.amountValue,
                periodSpentToman = periodSpentToman,
                currencyUnit = currencyUnit,
                isPersian = isPersian
            )

            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(8.dp))
        action()
        Spacer(Modifier.height(16.dp))
    }
}
