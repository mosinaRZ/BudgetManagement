package ir.hamedan.budgetmanagement.ui.screens.budgetLimit

import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.draft.DraftType
import ir.hamedan.budgetmanagement.ui.components.DraftExitSheet
import ir.hamedan.budgetmanagement.ui.components.DraftResumeSheet
import ir.hamedan.budgetmanagement.ui.components.rememberDraftSession
import ir.hamedan.budgetmanagement.ui.screens.draft.DraftCodecs
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.local.models.BudgetLimitEntity
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.SuccessBottomSheet
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.screens.add.CategoryTile
import ir.hamedan.budgetmanagement.ui.screens.add.ManageCategoriesTile
import ir.hamedan.budgetmanagement.ui.screens.add.PrimaryActionButton
import ir.hamedan.budgetmanagement.ui.screens.add.StepTopBar
import ir.hamedan.budgetmanagement.ui.screens.budget.BudgetLimitViewModel
import ir.hamedan.budgetmanagement.ui.screens.budget.endOfDayMillis
import ir.hamedan.budgetmanagement.ui.screens.budget.findOverlappingLimit
import ir.hamedan.budgetmanagement.utils.CategoryRules
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.StringMapper
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

// -----------------------------------------------------------------------------
// ثبت و ویرایش سقف بودجه
//
// ثبت: جریان تمام‌صفحه‌ی چهار‌مرحله‌ای، با همان زبان طراحی ثبت تراکنش
//      ۱) دسته‌بندی ← ۲) سقف مبلغ ← ۳) بازه‌ی زمانی ← ۴) مرور و ثبت با کشیدن.
// ویرایش: صفحه‌ی تمام‌صفحه‌ی تک‌پنل، با همان زبان طراحی ویرایش تراکنش
//      (مبلغ لمس‌پذیر با کیبورد اختصاصی، ردیف افقی دسته‌ها، دکمه‌ی سوایپ که تا زمان
//      تغییر غیرفعال است).
//
// سقف بودجه همیشه برای «هزینه» است؛ پس رنگ تأکید همان رنگ هزینه (tertiary) است.
// -----------------------------------------------------------------------------

internal const val STEP_CATEGORY = 0

internal const val STEP_AMOUNT = 1

internal const val STEP_PERIOD = 2

internal const val STEP_REVIEW = 3

internal const val STEP_COUNT = 4

internal const val DEFAULT_PERIOD_DAYS = 30

// -----------------------------------------------------------------------------
// وضعیت فرم
// -----------------------------------------------------------------------------

/**
 * وضعیت فرم سقف بودجه. با [Saver] در چرخش صفحه و بازگشت از «مدیریت دسته‌ها» حفظ می‌شود.
 *
 * - [amount] فقط رقم‌های انگلیسی و بدون جداکننده است، به واحد نمایشی (تومان یا ریال).
 * - روزها به‌صورت «روز از epoch» نگه‌داری می‌شوند (نه میلی‌ثانیه) تا ساعت و منطقه‌ی زمانی
 *   در مقایسه‌ی بازه‌ها دخالت نکند. هر دو سر بازه «شامل» است؛ یعنی شروع و پایانِ یکسان = ۱ روز.
 */
@Stable
class LimitFormState(
    categoryId: String = "",
    amount: String = "",
    startDay: Long,
    endDay: Long,
    step: Int = STEP_CATEGORY
) {
    var categoryId by mutableStateOf(categoryId)
    var amount by mutableStateOf(amount)
    var startDay by mutableLongStateOf(startDay)
    var endDay by mutableLongStateOf(endDay)
    var step by mutableIntStateOf(step)

    val amountValue: Long get() = amount.toLongOrNull() ?: 0L
    val hasAmount: Boolean get() = amountValue > 0L
    val hasCategory: Boolean get() = categoryId.isNotBlank()
    val isPeriodValid: Boolean get() = endDay >= startDay
    val dayCount: Int get() = (endDay - startDay + 1L).coerceAtLeast(0L).toInt()

    /** با عوض‌شدن شروع، اگر پایان از آن عقب‌تر شد همراهش جلو می‌آید. */
    fun setStart(day: Long) {
        startDay = day
        if (endDay < day) endDay = day
    }

    fun setEnd(day: Long) {
        endDay = day.coerceAtLeast(startDay)
    }

    companion object {
        val Saver = listSaver<LimitFormState, Any>(
            save = { listOf(it.categoryId, it.amount, it.startDay, it.endDay, it.step) },
            restore = {
                LimitFormState(
                    categoryId = it[0] as String,
                    amount = it[1] as String,
                    startDay = it[2] as Long,
                    endDay = it[3] as Long,
                    step = it[4] as Int
                )
            }
        )
    }
}

// -----------------------------------------------------------------------------
// کمک‌های تاریخ، دسته و مبلغ
// -----------------------------------------------------------------------------

internal fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

internal fun dayToMillis(day: Long): Long =
    LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

internal fun millisToDay(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

/** پایان (۲۳:۵۹:۵۹.۹۹۹) روزِ [day]؛ همان چیزی که در دیتابیس برای پایان بازه ذخیره می‌شود. */
internal fun dayEndMillis(day: Long): Long = endOfDayMillis(dayToMillis(day))

internal fun dayLabel(day: Long, isPersian: Boolean): String {
    val text = DateUtils.formatTimestamp(dayToMillis(day), isPersian)
    return if (isPersian) TransactionShareFormatter.toPersianDigits(text) else text
}

internal fun localizedCount(value: Int, isPersian: Boolean): String =
    if (isPersian) TransactionShareFormatter.toPersianDigits(value.toString()) else value.toString()

internal fun daysText(days: Int, isPersian: Boolean): String =
    if (isPersian) "${localizedCount(days, true)} روز" else if (days == 1) "1 day" else "$days days"

internal fun percentText(percent: Int, isPersian: Boolean): String =
    if (isPersian) TransactionShareFormatter.toPersianDigits("$percent") + "٪" else "$percent%"

/** دسته‌هایی که کاربر می‌تواند برایشان سقف بگذارد (بدون «قلک» و «دسته‌بندی نشده»). */
internal fun selectableLimitCategories(all: List<CategoryEntity>): List<CategoryEntity> =
    all.filter { category ->
        CategoryRules.isUserSelectable(category) &&
                !category.title.trim().equals("UNCATEGORIZED", ignoreCase = true) &&
                category.title != "دسته‌بندی نشده" &&
                category.title != "دسته بندی نشده"
    }

/** مبلغ نمایشی (تومان یا ریال) ← تومانِ ذخیره‌شده. */
internal fun displayToStored(displayAmount: Long, currencyUnit: String): Long =
    MoneyContract.inputToStorage(displayAmount.toDouble(), currencyUnit)

/** پیشنهاد سقف را تا دو رقم بامعنا گرد می‌کند (۱٬۲۳۴٬۵۶۷ ← ۱٬۳۰۰٬۰۰۰). */
internal fun roundUpNice(value: Long): Long {
    if (value <= 0L) return 0L
    val digits = value.toString().length
    if (digits <= 2) return value
    var magnitude = 1L
    repeat(digits - 2) { magnitude *= 10L }
    return ((value + magnitude - 1L) / magnitude) * magnitude
}

internal class PeriodPreset(
    @StringRes val labelRes: Int,
    val startDay: Long,
    val endDay: Long
)

/** میانبرهای بازه؛ ماه‌ها در فارسی شمسی و در انگلیسی میلادی حساب می‌شوند. */
internal fun buildPresets(today: Long, isPersian: Boolean): List<PeriodPreset> {
    val todayDate = LocalDate.ofEpochDay(today)
    val thisMonthEnd: LocalDate
    val nextMonthStart: LocalDate
    val nextMonthEnd: LocalDate
    if (isPersian) {
        val (year, month, _) = DateUtils.toJalali(todayDate)
        val nextYear = if (month == 12) year + 1 else year
        val nextMonth = if (month == 12) 1 else month + 1
        thisMonthEnd = DateUtils.fromJalali(year, month, DateUtils.getDaysInJalaliMonth(year, month))
        nextMonthStart = DateUtils.fromJalali(nextYear, nextMonth, 1)
        nextMonthEnd = DateUtils.fromJalali(nextYear, nextMonth, DateUtils.getDaysInJalaliMonth(nextYear, nextMonth))
    } else {
        val month = YearMonth.from(todayDate)
        thisMonthEnd = month.atEndOfMonth()
        nextMonthStart = month.plusMonths(1).atDay(1)
        nextMonthEnd = month.plusMonths(1).atEndOfMonth()
    }
    return listOf(
        PeriodPreset(R.string.budget_limit_editor_7_days, today, today + 6L),
        PeriodPreset(R.string.budget_limit_editor_30_days, today, today + 29L),
        PeriodPreset(R.string.budget_limit_editor_rest_of_month, today, thisMonthEnd.toEpochDay()),
        PeriodPreset(R.string.budget_limit_editor_next_month, nextMonthStart.toEpochDay(), nextMonthEnd.toEpochDay())
    )
}

/** متن شیت موفقیت برای ثبت یا ویرایش سقف. */
internal fun budgetLimitSavedContent(
    isEdit: Boolean,
    categoryTitle: String,
    maxLimitToman: Long,
    currencyUnit: String,
    isPersian: Boolean
): SuccessSheetContent {
    val limit = formatSuccessAmountFromToman(maxLimitToman, currencyUnit, isPersian)
    return if (isPersian) {
        if (isEdit) {
            SuccessSheetContent(
                title = "محدودیت مالی به‌روزرسانی شد",
                message = "تغییرات محدودیت دسته‌بندی «$categoryTitle» با سقف $limit با موفقیت ذخیره شد."
            )
        } else {
            SuccessSheetContent(
                title = "محدودیت مالی ثبت شد",
                message = "سقف $limit برای دسته‌بندی «$categoryTitle» با موفقیت تعیین شد.",
                hint = "پیشرفت خرج خود را در همین صفحه دنبال کنید."
            )
        }
    } else {
        if (isEdit) {
            SuccessSheetContent(
                title = "Budget limit updated",
                message = "Your changes to the “$categoryTitle” limit (now $limit) were saved successfully."
            )
        } else {
            SuccessSheetContent(
                title = "Budget limit set",
                message = "A limit of $limit was set for “$categoryTitle” successfully.",
                hint = "Track your spending against it right on this page."
            )
        }
    }
}

// -----------------------------------------------------------------------------
// ثبت سقف جدید (جریان مرحله‌ای)
// -----------------------------------------------------------------------------

/**
 * @param onClose خروج بدون ثبت
 * @param onFinished بعد از ثبت موفق و بسته شدن شیت موفقیت
 * @param onManageCategories رفتن به صفحه‌ی مدیریت دسته‌ها (فرم هنگام بازگشت حفظ می‌شود)
 */
@Composable
fun AddBudgetLimitScreen(
    onClose: () -> Unit = {},
    onFinished: () -> Unit = {},
    onManageCategories: () -> Unit = {},
    viewModel: BudgetLimitViewModel = appViewModel()
) {
    val context = LocalContext.current
    val isPersian = remember { LocaleHelper.getLanguage(context) == "fa" }
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme

    val currencyUnit by CurrencySharedPreferences.currencyFlow.collectAsState()
    val rawCategories by viewModel.expenseCategories.collectAsState()
    val limits by viewModel.allLimits.collectAsState()
    val categories = remember(rawCategories) { selectableLimitCategories(rawCategories) }

    val today = remember { todayEpochDay() }
    val form = rememberSaveable(saver = LimitFormState.Saver) {
        LimitFormState(startDay = today, endDay = today + (DEFAULT_PERIOD_DAYS - 1).toLong())
    }
    val draft = rememberDraftSession(
        type = DraftType.BUDGET_LIMIT,
        snapshot = { DraftCodecs.limit(form, currencyUnit) },
        restore = { DraftCodecs.applyLimit(form, it, currencyUnit) }
    )
    val presets = remember(today, isPersian) { buildPresets(today, isPersian) }

    var successSheet by remember { mutableStateOf<SuccessSheetContent?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var resetKey by remember { mutableIntStateOf(0) }
    var recentSpendToman by remember { mutableLongStateOf(0L) }
    var periodSpentToman by remember { mutableLongStateOf(0L) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.errorMessage.collect { message -> snackbarHostState.showError(message) }
    }

    val accent = scheme.tertiary
    val onAccent = scheme.onTertiary

    val selectedCategory = categories.find { it.id == form.categoryId }

    // دسته‌ای که بعد از بازگشت از «مدیریت دسته‌ها» حذف شده باشد، از فرم هم پاک می‌شود
    // (فقط بعد از رسیدن فهرست؛ در لحظه‌ی اول فهرست خالی است و نباید انتخاب بازیابی‌شده را پاک کند).
    LaunchedEffect(categories) {
        if (categories.isNotEmpty() && form.hasCategory && categories.none { it.id == form.categoryId }) {
            form.categoryId = ""
        }
    }

    LaunchedEffect(form.categoryId) {
        recentSpendToman = if (form.hasCategory) viewModel.recentMonthlySpending(form.categoryId) else 0L
    }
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
            endMillis = dayEndMillis(form.endDay)
        )
    }
    // سقفِ جاری یا آینده‌ی همین دسته؛ فقط برای هشدار زودهنگام در مرحله‌ی دسته.
    val existingForCategory = remember(limits, form.categoryId) {
        val now = System.currentTimeMillis()
        limits.filter { it.categoryId == form.categoryId && it.endDate >= now }
            .minByOrNull { it.startDate }
    }

    fun goTo(step: Int) {
        form.step = step.coerceIn(STEP_CATEGORY, STEP_REVIEW)
    }

    val canSave = !isSaving && form.hasAmount && selectedCategory != null &&
            form.isPeriodValid && conflict == null

    fun save() {
        val category = selectedCategory
        if (!canSave || category == null) {
            resetKey++
            return
        }
        isSaving = true
        val storedToman = displayToStored(form.amountValue, currencyUnit)
        val categoryTitle = StringMapper.getCategoryName(category.title, isPersian)
        viewModel.saveBudgetLimit(
            categoryName = category.id,
            maxLimit = storedToman.toDouble(),
            startDate = dayToMillis(form.startDay),
            endDate = dayToMillis(form.endDay),
            onResult = { saved ->
                if (saved) {
                    draft.markCompleted()
                    successSheet = budgetLimitSavedContent(
                        isEdit = false,
                        categoryTitle = categoryTitle,
                        maxLimitToman = storedToman,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian
                    )
                } else {
                    // ثبت ناموفق: فرم سر جایش می‌ماند و خطا در اسنک‌بار نشان داده شده است.
                    isSaving = false
                    resetKey++
                }
            }
        )
    }

    BackHandler(enabled = form.step > STEP_CATEGORY && successSheet == null) {
        goTo(form.step - 1)
    }

    BackHandler(enabled = draft.shouldInterceptBack && form.step == STEP_CATEGORY && successSheet == null) {
        draft.requestClose(onClose)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        AuroraBackground()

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
            StepTopBar(
                step = form.step,
                accent = accent,
                isPersian = isPersian,
                onBack = { if (form.step == STEP_CATEGORY) draft.requestClose(onClose) else goTo(form.step - 1) },
                totalSteps = STEP_COUNT
            )

            AnimatedContent(
                targetState = form.step,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val dir = if (targetState > initialState) {
                        AnimatedContentTransitionScope.SlideDirection.Start
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.End
                    }
                    (slideIntoContainer(dir, tween(260), initialOffset = { it / 4 }) + fadeIn(tween(260)))
                        .togetherWith(
                            slideOutOfContainer(dir, tween(260), targetOffset = { it / 4 }) + fadeOut(tween(160))
                        )
                },
                label = "limitStep"
            ) { step ->
                when (step) {
                    STEP_CATEGORY -> LimitCategoryStep(
                        categories = categories,
                        selectedId = form.categoryId,
                        existingLimit = existingForCategory,
                        accent = accent,
                        onAccent = onAccent,
                        isPersian = isPersian,
                        onPick = { category ->
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            form.categoryId = category.id
                        },
                        onManage = onManageCategories,
                        onContinue = { goTo(STEP_AMOUNT) }
                    )

                    STEP_AMOUNT -> LimitAmountStep(
                        amount = form.amount,
                        category = selectedCategory,
                        recentSpendDisplay = MoneyContract.displayFromStorage(recentSpendToman, currencyUnit),
                        accent = accent,
                        onAccent = onAccent,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        onAmountChange = { form.amount = it },
                        onChangeCategory = { goTo(STEP_CATEGORY) },
                        onContinue = { goTo(STEP_PERIOD) }
                    )

                    STEP_PERIOD -> LimitPeriodStep(
                        form = form,
                        presets = presets,
                        today = today,
                        conflict = conflict,
                        categoryName = selectedCategory?.let { StringMapper.getCategoryName(it.title, isPersian) }.orEmpty(),
                        accent = accent,
                        onAccent = onAccent,
                        isPersian = isPersian,
                        onContinue = { goTo(STEP_REVIEW) }
                    )

                    else -> LimitReviewStep(
                        form = form,
                        category = selectedCategory,
                        periodSpentToman = periodSpentToman,
                        accent = accent,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        canSave = canSave,
                        resetKey = resetKey,
                        onEditAmount = { goTo(STEP_AMOUNT) },
                        onEditCategory = { goTo(STEP_CATEGORY) },
                        onEditPeriod = { goTo(STEP_PERIOD) },
                        onConfirm = ::save
                    )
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

    DraftResumeSheet(session = draft, isPersian = isPersian, currencyUnit = currencyUnit, onExit = onClose)
    DraftExitSheet(session = draft, isPersian = isPersian)

    successSheet?.let { content ->
        SuccessBottomSheet(
            content = content,
            isPersian = isPersian,
            onDismiss = {
                successSheet = null
                onFinished()
            }
        )
    }
}

// -----------------------------------------------------------------------------
// مرحله ۱: دسته‌بندی
// -----------------------------------------------------------------------------

@Composable
internal fun LimitCategoryStep(
    categories: List<CategoryEntity>,
    selectedId: String,
    existingLimit: BudgetLimitEntity?,
    accent: Color,
    onAccent: Color,
    isPersian: Boolean,
    onPick: (CategoryEntity) -> Unit,
    onManage: () -> Unit,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    // خطا فقط بعد از زدن «ادامه» بدون انتخاب نشان داده می‌شود، نه از همان اول.
    var showPickError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Text(
            text = resources.getString(R.string.budget_limit_editor_which_category_is_this_limit),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = resources.getString(R.string.budget_limit_editor_spending_in_this_category_will),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant
        )

        if (showPickError) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = resources.getString(R.string.add_transaction_pick_a_category),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.error
            )
        }

        if (existingLimit != null) {
            Spacer(Modifier.height(10.dp))
            InfoBanner(
                text = resources.getString(R.string.budget_limit_editor_this_category_already_has_a, dayLabel(millisToDay(existingLimit.startDate), false), dayLabel(millisToDay(existingLimit.endDate), false), dayLabel(millisToDay(existingLimit.startDate), true), dayLabel(millisToDay(existingLimit.endDate), true)),
                color = accent
            )
        }

        Spacer(Modifier.height(8.dp))

        if (categories.isEmpty()) {
            Text(
                text = resources.getString(R.string.budget_limit_editor_you_have_no_expense_categories),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            // فاصله‌ی اطراف جای بزرگ‌شدنِ کارتِ انتخاب‌شده است تا بریده نشود.
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(items = categories, key = { it.id }) { category ->
                CategoryTile(
                    emoji = category.iconEmoji,
                    name = StringMapper.getCategoryName(category.title, isPersian),
                    selected = category.id == selectedId,
                    suggested = false,
                    accent = accent,
                    onAccent = onAccent,
                    suggestedLabel = "",
                    onClick = {
                        showPickError = false
                        onPick(category)
                    }
                )
            }
            item(key = "manage") {
                ManageCategoriesTile(
                    label = resources.getString(R.string.add_transaction_manage),
                    onClick = onManage
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        PrimaryActionButton(
            text = resources.getString(R.string.add_transaction_continue),
            enabled = true,
            accent = accent,
            onAccent = onAccent,
            onClick = {
                if (selectedId.isBlank()) {
                    showPickError = true
                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                } else {
                    onContinue()
                }
            }
        )
        Spacer(Modifier.height(16.dp))
    }
}
