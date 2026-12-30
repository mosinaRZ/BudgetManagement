package ir.hamedan.budgetmanagement.ui.screens.add

import androidx.compose.foundation.layout.heightIn
import android.content.res.Resources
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import ir.hamedan.budgetmanagement.ui.screens.transactions.TransactionShareSheet
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.SuccessBottomSheet
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmount
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.utils.AmountInWords
import ir.hamedan.budgetmanagement.utils.CategoryRules
import ir.hamedan.budgetmanagement.utils.SpokenTransactionParser
import ir.hamedan.budgetmanagement.utils.CategorySuggestionHelper
import ir.hamedan.budgetmanagement.utils.StringMapper
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch
import java.util.Locale

internal const val MAX_AMOUNT_DIGITS = 12

internal const val STEP_AMOUNT = 0

internal const val STEP_CATEGORY = 1

internal const val STEP_REVIEW = 2

/**
 * وضعیت فرم ثبت تراکنش. با [Saver] در چرخش صفحه و بازگشت از صفحه‌ی «مدیریت دسته‌ها» حفظ می‌شود.
 * مبلغ فقط به‌صورت رقم‌های انگلیسی (بدون جداکننده) نگه‌داری می‌شود.
 */
@Stable
class AddTransactionFormState(
    isExpense: Boolean,
    amount: String = "",
    categoryKey: String = "",
    title: String = "",
    note: String = "",
    manualCategory: Boolean = false,
    autoSuggested: Boolean = false,
    step: Int = STEP_AMOUNT,
    dayOffset: Int = 0
) {
    var isExpense by mutableStateOf(isExpense)
    var amount by mutableStateOf(amount)
    var categoryKey by mutableStateOf(categoryKey)
    var title by mutableStateOf(title)
    var note by mutableStateOf(note)

    /** کاربر خودش دسته را انتخاب کرده؛ پیشنهاد خودکار دیگر آن را عوض نمی‌کند. */
    var manualCategory by mutableStateOf(manualCategory)

    /** دسته‌ی فعلی از پیشنهاد خودکار آمده (برای نمایش نشان ✨). */
    var autoSuggested by mutableStateOf(autoSuggested)
    var step by mutableStateOf(step)

    /** تاریخ تراکنش به‌صورت «چند روز قبل از امروز»؛ ۰ یعنی همین الان. */
    var dayOffset by mutableStateOf(dayOffset)

    val amountValue: Long get() = amount.toLongOrNull() ?: 0L
    val hasAmount: Boolean get() = amountValue > 0L
    val hasCategory: Boolean get() = categoryKey.isNotBlank()

    companion object {
        val Saver = listSaver<AddTransactionFormState, Any>(
            save = {
                listOf(
                    it.isExpense, it.amount, it.categoryKey, it.title,
                    it.note, it.manualCategory, it.autoSuggested, it.step, it.dayOffset
                )
            },
            restore = {
                AddTransactionFormState(
                    isExpense = it[0] as Boolean,
                    amount = it[1] as String,
                    categoryKey = it[2] as String,
                    title = it[3] as String,
                    note = it[4] as String,
                    manualCategory = it[5] as Boolean,
                    autoSuggested = it[6] as Boolean,
                    step = it[7] as Int,
                    dayOffset = it[8] as Int
                )
            }
        )
    }
}

internal fun tr(isPersian: Boolean, fa: String, en: String) = if (isPersian) fa else en

internal fun formatNumber(value: Long, isPersian: Boolean): String =
    NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US).format(value)

internal fun unitLabel(currencyUnit: String, isPersian: Boolean): String = when {
    currencyUnit == "IRR" && isPersian -> "ریال"
    currencyUnit == "IRR" -> "Rial"
    isPersian -> "تومان"
    else -> "Toman"
}

internal fun amountInWords(value: Long, currencyUnit: String, isPersian: Boolean): String {
    val words = if (isPersian) AmountInWords.persian(value) else AmountInWords.englishCompact(value)
    return if (words.isEmpty()) "" else "$words ${unitLabel(currencyUnit, isPersian)}"
}

internal fun appendDigits(current: String, add: String): String {
    val next = if (current.isEmpty()) add.trimStart('0') else current + add
    return if (next.length <= MAX_AMOUNT_DIGITS) next else current
}

internal fun addToAmount(current: String, delta: Long): String {
    val next = ((current.toLongOrNull() ?: 0L) + delta).toString()
    return if (next.length <= MAX_AMOUNT_DIGITS) next else current
}

// -----------------------------------------------------------------------------
// صفحه‌ی اصلی
// -----------------------------------------------------------------------------

/**
 * ثبت تراکنش به‌صورت جریان تمام‌صفحه‌ی سه‌مرحله‌ای:
 * ۱) مبلغ (با کیبورد اختصاصی) ← ۲) دسته‌بندی ← ۳) مرور و ثبت با کشیدن.
 *
 * @param onClose خروج بدون ثبت (برگشت به صفحه‌ی قبل)
 * @param onFinished بعد از ثبت موفق و بسته شدن شیت موفقیت
 */
@Composable
fun AddTransactionScreen(
    initialIsExpense: Boolean = true,
    onClose: () -> Unit = {},
    onFinished: () -> Unit = {},
    onManageCategories: () -> Unit = {},
    viewModel: AddViewModel = appViewModel()
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val isPersian = remember { LocaleHelper.getLanguage(context) == "fa" }
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme

    val currencyUnit by CurrencySharedPreferences.currencyFlow.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val usage by viewModel.categoryUsage.collectAsState()
    val scope = rememberCoroutineScope()

    val form = rememberSaveable(saver = AddTransactionFormState.Saver) {
        AddTransactionFormState(isExpense = initialIsExpense)
    }
    val draft = rememberDraftSession(
        type = DraftType.TRANSACTION,
        snapshot = { DraftCodecs.transaction(form, currencyUnit) },
        restore = { DraftCodecs.applyTransaction(form, it, currencyUnit) }
    )
    var successSheet by remember { mutableStateOf<SuccessSheetContent?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var insight by remember { mutableStateOf(SaveInsight()) }
    var sharePayload by remember { mutableStateOf<SharePayload?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.errorMessage.collect { message -> snackbarHostState.showError(message) }
    }

    val accent by animateColorAsState(
        targetValue = if (form.isExpense) scheme.tertiary else scheme.primary,
        animationSpec = tween(300),
        label = "accent"
    )
    val onAccent by animateColorAsState(
        targetValue = if (form.isExpense) scheme.onTertiary else scheme.onPrimary,
        animationSpec = tween(300),
        label = "onAccent"
    )

    // پرکاربردترین دسته‌های خودِ کاربر اول می‌آیند؛ در تساوی، ترتیب اصلی حفظ می‌شود.
    val selectable = remember(categories, form.isExpense, usage) {
        categories
            .filter { it.isExpense == form.isExpense && CategoryRules.isUserSelectable(it) }
            .sortedByDescending { usage[it.id] ?: 0 }
    }
    val selectedCategory = categories.find { it.title == form.categoryKey }

    fun goTo(step: Int) {
        focusManager.clearFocus()
        form.step = step.coerceIn(STEP_AMOUNT, STEP_REVIEW)
    }

    fun suggestFor(title: String, expense: Boolean = form.isExpense) {
        if (form.manualCategory) return
        val available = categories.filter { it.isExpense == expense && CategoryRules.isUserSelectable(it) }
        val suggested = CategorySuggestionHelper.suggestCategory(
            title = title,
            availableCategories = available,
            isPersian = isPersian
        )
        if (suggested != null) {
            form.categoryKey = suggested
            form.autoSuggested = true
        }
    }

    fun setType(expense: Boolean) {
        if (form.isExpense == expense) return
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        form.isExpense = expense
        // دسته‌های هزینه و درآمد جدا هستند؛ انتخاب قبلی معتبر نیست.
        form.categoryKey = ""
        form.manualCategory = false
        form.autoSuggested = false
    }

    /** یک جمله‌ی گفتاری را به مبلغ، عنوان و نوع تبدیل می‌کند و فرم را تا جای ممکن جلو می‌برد. */
    fun applyVoice(spoken: String) {
        val parsed = SpokenTransactionParser.parse(spoken)
        val expense = parsed.isExpense ?: form.isExpense
        if (expense != form.isExpense) {
            form.isExpense = expense
            form.categoryKey = ""
            form.autoSuggested = false
        }
        val display = SpokenTransactionParser.displayAmount(parsed, currencyUnit == "IRR")
        if (display != null && display > 0L && display.toString().length <= MAX_AMOUNT_DIGITS) {
            form.amount = display.toString()
        }
        if (parsed.title.isNotBlank()) {
            form.title = parsed.title
            form.manualCategory = false
            suggestFor(parsed.title, expense)
        }
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        when {
            form.hasAmount && form.hasCategory && form.title.isNotBlank() -> goTo(STEP_REVIEW)
            form.hasAmount -> goTo(STEP_CATEGORY)
            else -> scope.launch {
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.add_transaction_i_couldn_t_catch_the)
                )
            }
        }
    }

    fun save() {
        if (isSaving || !form.hasAmount || !form.hasCategory || form.title.isBlank()) return
        val parsed = form.amount.toDoubleOrNull() ?: return
        val amount = if (currencyUnit == "IRR") parsed / 10.0 else parsed
        val savedTitle = form.title.trim()
        val savedDisplayAmount = parsed.toLong()
        val savedIsExpense = form.isExpense
        val savedCategoryName = StringMapper.getCategoryName(form.categoryKey, isPersian)
        val savedNote = form.note.trim()
        // تاریخِ انتخابی با ساعتِ همین لحظه ذخیره می‌شود تا ترتیب تراکنش‌های یک روز طبیعی بماند.
        val timestamp = if (form.dayOffset <= 0) {
            System.currentTimeMillis()
        } else {
            LocalDate.now().minusDays(form.dayOffset.toLong())
                .atTime(LocalTime.now())
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }
        isSaving = true
        viewModel.addTransaction(
            title = savedTitle,
            amount = amount,
            categoryKey = form.categoryKey,
            isExpense = savedIsExpense,
            note = form.note.trim(),
            timestamp = timestamp,
            onSaved = { insight = it },
            onResult = { saved ->
                // ثبت ناموفق: فرم و ورودی کاربر سر جایش می‌ماند و اسنک‌بار خطا نشان داده می‌شود.
                if (saved) {
                    draft.markCompleted()
                    // کارتِ قابل‌اشتراک از همین مقادیر ساخته می‌شود (فقط برای تصویر؛ در دیتابیس نمی‌رود).
                    sharePayload = SharePayload(
                        transaction = TransactionEntity(
                            title = savedTitle,
                            amount = MoneyContract.inputToStorage(parsed, currencyUnit),
                            categoryId = selectedCategory?.id ?: form.categoryKey,
                            type = if (savedIsExpense) "EXPENSE" else "INCOME",
                            timestamp = timestamp,
                            note = savedNote
                        ),
                        categoryTitle = savedCategoryName,
                        categoryEmoji = selectedCategory?.iconEmoji ?: "📁"
                    )
                    successSheet = transactionSavedContent(
                        resources,
                        title = savedTitle,
                        displayAmount = savedDisplayAmount,
                        isExpense = savedIsExpense,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        categoryName = savedCategoryName,
                        insight = insight
                    )
                } else {
                    isSaving = false
                }
            }
        )
    }

    BackHandler(enabled = form.step > STEP_AMOUNT && successSheet == null) {
        goTo(form.step - 1)
    }

    BackHandler(enabled = draft.shouldInterceptBack && form.step == STEP_AMOUNT && successSheet == null) {
        draft.requestClose(onClose)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        AuroraBackground()

        // هاله‌ی رنگیِ بالای صفحه که با نوع تراکنش عوض می‌شود.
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
                .imePadding()
        ) {
            StepTopBar(
                step = form.step,
                accent = accent,
                isPersian = isPersian,
                onBack = { if (form.step == STEP_AMOUNT) draft.requestClose(onClose) else goTo(form.step - 1) }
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
                label = "step"
            ) { step ->
                when (step) {
                    STEP_AMOUNT -> AmountStep(
                        form = form,
                        accent = accent,
                        onAccent = onAccent,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        onSetType = ::setType,
                        onVoiceResult = ::applyVoice,
                        onContinue = { goTo(STEP_CATEGORY) }
                    )

                    STEP_CATEGORY -> CategoryStep(
                        form = form,
                        categories = selectable,
                        accent = accent,
                        onAccent = onAccent,
                        isPersian = isPersian,
                        onTitleChanged = { input ->
                            if (input.length <= 40) {
                                form.title = input
                                suggestFor(input)
                            }
                        },
                        onCategoryPicked = { category ->
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            form.categoryKey = category.title
                            form.manualCategory = true
                            form.autoSuggested = false
                        },
                        onManage = onManageCategories,
                        onContinue = { goTo(STEP_REVIEW) }
                    )

                    else -> ReviewStep(
                        form = form,
                        category = selectedCategory,
                        accent = accent,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        canSave = !isSaving && form.hasAmount && form.hasCategory && form.title.isNotBlank(),
                        onEditAmount = { goTo(STEP_AMOUNT) },
                        onEditCategory = { goTo(STEP_CATEGORY) },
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
            },
            onShare = sharePayload?.let { { showShareSheet = true } }
        )
    }

    if (showShareSheet) {
        sharePayload?.let { payload ->
            TransactionShareSheet(
                transaction = payload.transaction,
                categoryTitle = payload.categoryTitle,
                categoryEmoji = payload.categoryEmoji,
                currencyUnit = currencyUnit,
                isPersian = isPersian,
                onDismiss = { showShareSheet = false }
            )
        }
    }
}

/** داده‌ی لازم برای ساخت کارت اشتراک‌گذاریِ تراکنشِ تازه ثبت‌شده. */
internal class SharePayload(
    val transaction: TransactionEntity,
    val categoryTitle: String,
    val categoryEmoji: String
)

/** متن شیت موفقیتِ ثبت تراکنش؛ با درصد مصرف بودجه‌ی دسته و streak روزهای پشت‌سرهم. */
internal fun transactionSavedContent(
    resources: Resources,
    title: String,
    displayAmount: Long,
    isExpense: Boolean,
    currencyUnit: String,
    isPersian: Boolean,
    categoryName: String = "",
    insight: SaveInsight = SaveInsight()
): SuccessSheetContent {
    val amountText = formatSuccessAmount(displayAmount, currencyUnit, isPersian)
    val budgetLine = budgetLine(resources, insight.budgetPercent, categoryName, isPersian)
    val streakLine = if (insight.streakDays >= 2) {
        val days = if (isPersian) {
            TransactionShareFormatter.toPersianDigits(insight.streakDays.toString())
        } else {
            insight.streakDays.toString()
        }
        resources.getString(R.string.add_transaction_you_ve_logged_transactions_days, days)
    } else {
        null
    }
    return if (isPersian) {
        SuccessSheetContent(
            title = "تراکنش ثبت شد",
            message = "${if (isExpense) "هزینه" else "درآمد"} «$title» به مبلغ $amountText با موفقیت ثبت شد." +
                    (budgetLine?.let { " $it" } ?: ""),
            hint = streakLine ?: "موجودی و گزارش‌های شما به‌روز است."
        )
    } else {
        SuccessSheetContent(
            title = "Transaction recorded",
            message = "Your ${if (isExpense) "expense" else "income"} “$title” of $amountText was recorded successfully." +
                    (budgetLine?.let { " $it" } ?: ""),
            hint = streakLine ?: "Your balance and reports are up to date."
        )
    }
}

internal fun budgetLine(resources: Resources, percent: Int?, categoryName: String, isPersian: Boolean): String? {
    if (percent == null || categoryName.isBlank()) return null
    val p = if (isPersian) TransactionShareFormatter.toPersianDigits("$percent") + "٪" else "$percent%"
    return when {
        percent >= 100 -> resources.getString(R.string.add_transaction_you_ve_passed_the_budget, categoryName, p)
        percent >= 80 -> resources.getString(R.string.add_transaction_you_ve_used_of_your, p, categoryName)
        else -> resources.getString(R.string.add_transaction_of_your_budget_is_used, p, categoryName)
    }
}

// -----------------------------------------------------------------------------
// نوار بالا
// -----------------------------------------------------------------------------

/** نوار بالای جریان‌های مرحله‌ای: دکمه‌ی بستن/برگشت و نوار پیشرفت با [totalSteps] قطعه. */
@Composable
internal fun StepTopBar(
    step: Int,
    accent: Color,
    isPersian: Boolean,
    onBack: () -> Unit,
    totalSteps: Int = 3
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            if (step == STEP_AMOUNT) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = resources.getString(R.string.add_transaction_close),
                    tint = scheme.onSurface
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = resources.getString(R.string.add_transaction_previous_step),
                    tint = scheme.onSurface
                )
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(totalSteps) { index ->
                val color by animateColorAsState(
                    targetValue = if (index <= step) accent else scheme.onSurface.copy(alpha = 0.12f),
                    animationSpec = tween(300),
                    label = "progress$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
            }
        }
        // هم‌وزن با دکمه‌ی سمت مقابل تا نوار پیشرفت وسط بماند.
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
internal fun PrimaryActionButton(
    text: String,
    enabled: Boolean,
    accent: Color,
    onAccent: Color,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = onAccent,
            disabledContainerColor = scheme.surfaceVariant.copy(alpha = 0.7f),
            disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
