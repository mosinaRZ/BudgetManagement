package ir.hamedan.budgetmanagement.ui.screens.goals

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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.SuccessBottomSheet
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.components.VoiceInputButton
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.screens.add.PrimaryActionButton
import ir.hamedan.budgetmanagement.domain.ledger.DepositSchedule
import ir.hamedan.budgetmanagement.domain.ledger.GoalSchedule
import ir.hamedan.budgetmanagement.utils.DueDay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

internal const val STEP_TITLE = 0

internal const val STEP_ICON = 1

internal const val STEP_AMOUNT = 2

internal const val STEP_REVIEW = 3

internal const val STEP_COUNT = 4

internal const val FIELD_TARGET = 0

internal const val FIELD_MONTHLY = 1

internal const val MAX_GOAL_TITLE_LENGTH = 25

// -----------------------------------------------------------------------------
// عنوان‌های پیشنهادی
// -----------------------------------------------------------------------------

internal class GoalSuggestion(@StringRes val labelRes: Int, val emoji: String)

/** هر پیشنهاد، آیکون مناسب خودش را هم همراه دارد (همه روی کره موجودند). */
internal val GOAL_SUGGESTIONS = listOf(
    GoalSuggestion(R.string.goal_editor_buy_a_car, "🚗"),
    GoalSuggestion(R.string.goal_editor_buy_a_home, "🏠"),
    GoalSuggestion(R.string.goal_editor_wedding, "💍"),
    GoalSuggestion(R.string.goal_editor_trip_abroad, "✈️"),
    GoalSuggestion(R.string.goal_editor_pilgrimage, "🕋"),
    GoalSuggestion(R.string.goal_editor_buy_a_laptop, "💻"),
    GoalSuggestion(R.string.goal_editor_buy_a_phone, "📱"),
    GoalSuggestion(R.string.goal_editor_tuition, "🎓"),
    GoalSuggestion(R.string.goal_editor_buy_a_scooter, "🛵"),
    GoalSuggestion(R.string.goal_editor_emergency_fund, "🏦"),
    GoalSuggestion(R.string.goal_editor_buy_gold, "🪙"),
    GoalSuggestion(R.string.goal_editor_home_renovation, "🛠️"),
    GoalSuggestion(R.string.goal_editor_home_appliances, "🧺"),
    GoalSuggestion(R.string.goal_editor_start_a_business, "💼"),
    GoalSuggestion(R.string.goal_editor_baby_fund, "👶"),
    GoalSuggestion(R.string.goal_editor_buy_a_gift, "🎁")
)

// -----------------------------------------------------------------------------
// وضعیت فرم
// -----------------------------------------------------------------------------

/**
 * وضعیت فرم ثبت/ویرایش قلک؛ با [Saver] در چرخش صفحه و بازگشت از پس‌زمینه حفظ می‌شود.
 * مبلغ‌ها فقط به‌صورت رقم‌های انگلیسی (بدون جداکننده) و **به واحد نمایشی** (تومان یا ریال) نگه‌داری می‌شوند.
 */
@Stable
internal class GoalFormState(
    title: String = "",
    icon: String = "",
    iconManual: Boolean = false,
    target: String = "",
    monthly: String = "",
    step: Int = STEP_TITLE,
    field: Int = FIELD_TARGET,
    returnToReview: Boolean = false,
    depositDay: Int = 0,
    depositMinute: Int = GoalSchedule.DEFAULT_MINUTE,
    scheduleChanged: Boolean = false
) {
    var title by mutableStateOf(title)
    var icon by mutableStateOf(icon)

    /** کاربر خودش روی کره آیکون انتخاب کرده؛ دیگر عنوان پیشنهادی آیکون را عوض نمی‌کند. */
    var iconManual by mutableStateOf(iconManual)
    var target by mutableStateOf(target)
    var monthly by mutableStateOf(monthly)
    var step by mutableStateOf(step)

    /** فیلد فعالِ مرحله‌ی مبلغ: هدف یا واریز ماهانه. */
    var field by mutableStateOf(field)

    /** بعد از پرش از مرور به یک مرحله، «ادامه» مستقیم به مرور برمی‌گردد. */
    var returnToReview by mutableStateOf(returnToReview)

    /** Encoded day of the automatic deposit; 0 while the user has not picked one. */
    var depositDay by mutableStateOf(depositDay)
    var depositMinute by mutableStateOf(depositMinute)

    /** The user confirmed a schedule on this form. */
    var scheduleChanged by mutableStateOf(scheduleChanged)

    val targetValue: Long get() = target.toLongOrNull() ?: 0L
    val monthlyValue: Long get() = monthly.toLongOrNull() ?: 0L
    val hasIcon: Boolean get() = icon.isNotBlank()

    companion object {
        val Saver = listSaver<GoalFormState, Any>(
            save = {
                listOf(
                    it.title, it.icon, it.iconManual, it.target,
                    it.monthly, it.step, it.field, it.returnToReview,
                    it.depositDay, it.depositMinute, it.scheduleChanged
                )
            },
            restore = {
                GoalFormState(
                    title = it[0] as String,
                    icon = it[1] as String,
                    iconManual = it[2] as Boolean,
                    target = it[3] as String,
                    monthly = it[4] as String,
                    step = it[5] as Int,
                    field = it[6] as Int,
                    returnToReview = it[7] as Boolean,
                    depositDay = it[8] as Int,
                    depositMinute = it[9] as Int,
                    scheduleChanged = it[10] as Boolean
                )
            }
        )
    }
}

internal fun displayRaw(storedToman: Long, currencyUnit: String): String =
    (if (currencyUnit == "IRR") storedToman * 10L else storedToman).toString()

internal fun toStoredToman(displayValue: Long, currencyUnit: String): Long =
    if (currencyUnit == "IRR") displayValue / 10L else displayValue

internal enum class TitleError { None, Blank, Duplicate }

// -----------------------------------------------------------------------------
// صفحه‌ی اصلی
// -----------------------------------------------------------------------------

/**
 * ثبت و ویرایش قلک به‌صورت جریان تمام‌صفحه‌ی مرحله‌ای (جایگزین دیالوگ قدیمی):
 * ۱) عنوان (با پیشنهادها) ← ۲) آیکون (کره‌ی سه‌بعدی) ← ۳) مبلغ هدف و واریز ماهانه ← ۴) مرور و ثبت با کشیدن.
 *
 * @param goalId null یعنی قلک جدید؛ در غیر این صورت ویرایش همان قلک (و شروع از مرحله‌ی مرور).
 * @param onClose خروج بدون ثبت
 * @param onFinished بعد از ثبت موفق و بسته شدن شیت موفقیت
 */
@Composable
fun GoalEditorScreen(
    goalId: String? = null,
    onClose: () -> Unit = {},
    onFinished: () -> Unit = {},
    viewModel: SavingGoalsViewModel = appViewModel()
) {
    // این ViewModel فقط وقتی لیست را می‌شناسد که کسی آن را بخواند؛ بررسی نام تکراری به آن وابسته است.
    val goals by viewModel.savingGoals.collectAsState()
    val loaded = goals

    if (goalId == null) {
        GoalEditorContent(
            goalId = null,
            original = null,
            goals = loaded.orEmpty(),
            viewModel = viewModel,
            onClose = onClose,
            onFinished = onFinished
        )
        return
    }

    val original = loaded?.firstOrNull { it.id == goalId }
    if (loaded != null && original == null) {
        // قلک حذف شده یا پیدا نشد (مثلاً بعد از همگام‌سازی)
        LaunchedEffect(Unit) { onClose() }
    }
    if (original == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) { AuroraBackground() }
        return
    }
    GoalEditorContent(
        goalId = goalId,
        original = original,
        goals = loaded.orEmpty(),
        viewModel = viewModel,
        onClose = onClose,
        onFinished = onFinished
    )
}

@Composable
internal fun GoalEditorContent(
    goalId: String?,
    original: SavingGoalEntity?,
    goals: List<SavingGoalEntity>,
    viewModel: SavingGoalsViewModel,
    onClose: () -> Unit,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val isPersian = remember { LocaleHelper.getLanguage(context) == "fa" }
    val focusManager = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme
    val currencyUnit by CurrencySharedPreferences.currencyFlow.collectAsState()
    val isEdit = original != null

    val form = rememberSaveable(goalId, saver = GoalFormState.Saver) {
        if (original == null) {
            GoalFormState()
        } else {
            GoalFormState(
                title = original.title,
                icon = original.icon,
                iconManual = true,
                target = displayRaw(original.targetAmount, currencyUnit),
                monthly = if (original.monthlyAmount > 0L) displayRaw(original.monthlyAmount, currencyUnit) else "",
                step = STEP_REVIEW,
                depositDay = original.depositDay,
                depositMinute = if (GoalSchedule.hasExplicitSchedule(original)) original.depositMinute
                else GoalSchedule.DEFAULT_MINUTE
            )
        }
    }

    val draft = rememberDraftSession(
        type = DraftType.SAVING_GOAL,
        enabled = !isEdit,
        snapshot = { DraftCodecs.goal(form, currencyUnit) },
        restore = { DraftCodecs.applyGoal(form, it, currencyUnit) }
    )

    var successSheet by remember { mutableStateOf<SuccessSheetContent?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.depositError.collect { message -> snackbarHostState.showError(message) }
    }

    // قلک قدیمی ممکن است آیکونی خارج از کاتالوگ داشته باشد (مثلاً همگام‌سازی از دستگاه دیگر)؛ آن را هم روی کره می‌گذاریم.
    val iconOptions = remember(original?.icon) {
        val own = original?.icon
        if (own.isNullOrBlank() || GOAL_ICON_OPTIONS.any { sameEmoji(it.emoji, own) }) {
            GOAL_ICON_OPTIONS
        } else {
            GOAL_ICON_OPTIONS + GoalIconOption(own, R.string.goal_editor_current)
        }
    }

    var showSchedule by rememberSaveable { mutableStateOf(false) }

    // A new automatic deposit always gets an explicit schedule. A goal that already had one running
    // without a schedule keeps its old behaviour until the user picks a day and time.
    val keepsLegacySchedule = original != null && original.monthlyAmount > 0L &&
        !GoalSchedule.hasExplicitSchedule(original) && !form.scheduleChanged

    /** The schedule that saving the form right now would store (null: leave the goal's as it is). */
    fun pendingSchedule(): DepositSchedule? {
        if (form.monthlyValue <= 0L || keepsLegacySchedule) return null
        val unchanged = original != null && original.monthlyAmount > 0L &&
            GoalSchedule.hasExplicitSchedule(original) &&
            original.depositDay == form.depositDay && original.depositMinute == form.depositMinute
        if (unchanged) return null
        val day = if (DueDay.isValid(form.depositDay)) form.depositDay else todayDepositDay(isPersian)
        return DepositSchedule(day, form.depositMinute, System.currentTimeMillis())
    }

    val accent = scheme.primary
    val onAccent = scheme.onPrimary

    val storedTarget = toStoredToman(form.targetValue, currencyUnit)
    val canSave = !isSaving && form.title.isNotBlank() && form.hasIcon && storedTarget > 0L

    fun goTo(step: Int) {
        focusManager.clearFocus()
        form.step = step.coerceIn(STEP_TITLE, STEP_REVIEW)
    }

    /** پرش از صفحه‌ی مرور به یک مرحله؛ «ادامه» در آن مرحله دوباره به مرور برمی‌گردد. */
    fun jumpTo(step: Int, field: Int = form.field) {
        form.returnToReview = true
        form.field = field
        goTo(step)
    }

    fun handleBack() {
        when {
            form.step != STEP_REVIEW && form.returnToReview -> goTo(STEP_REVIEW)
            form.step == STEP_REVIEW && isEdit -> onClose()
            form.step == STEP_TITLE -> draft.requestClose(onClose)
            form.step == STEP_AMOUNT && form.field == FIELD_MONTHLY -> form.field = FIELD_TARGET
            else -> goTo(form.step - 1)
        }
    }

    fun advanceFrom(step: Int) {
        goTo(if (form.returnToReview) STEP_REVIEW else step + 1)
    }

    fun save() {
        if (!canSave) return
        isSaving = true
        val title = form.title.trim()
        val target = storedTarget
        val monthly = toStoredToman(form.monthlyValue, currencyUnit)
        val icon = form.icon
        val schedule = pendingSchedule()
        if (original != null) {
            val edited = original.copy(title = title, targetAmount = target, monthlyAmount = monthly, icon = icon)
            viewModel.updateGoal(
                if (schedule == null) edited else edited.copy(
                    depositDay = schedule.day,
                    depositMinute = schedule.minuteOfDay,
                    depositScheduledAt = schedule.setAt
                )
            ) { saved ->
                // ناموفق: فرم سر جایش می‌ماند و اسنک‌بار خطا نشان داده می‌شود.
                if (saved) successSheet = goalUpdatedContent(title, isPersian) else isSaving = false
            }
        } else {
            viewModel.addGoal(title, target, monthly, icon, schedule) { saved ->
                if (saved) {
                    draft.markCompleted()
                    successSheet = goalCreatedContent(title, target, currencyUnit, isPersian)
                } else {
                    isSaving = false
                }
            }
        }
    }

    BackHandler(enabled = successSheet == null) { handleBack() }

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
                .imePadding()
        ) {
            GoalTopBar(
                step = form.step,
                showClose = if (isEdit) form.step == STEP_REVIEW else (form.step == STEP_TITLE && !form.returnToReview),
                accent = accent,
                isPersian = isPersian,
                onBack = ::handleBack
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
                label = "goalStep"
            ) { step ->
                when (step) {
                    STEP_TITLE -> GoalTitleStep(
                        form = form,
                        goals = goals,
                        ownId = original?.id,
                        accent = accent,
                        onAccent = onAccent,
                        isPersian = isPersian,
                        onContinue = { advanceFrom(STEP_TITLE) }
                    )

                    STEP_ICON -> GoalIconStep(
                        form = form,
                        options = iconOptions,
                        accent = accent,
                        onAccent = onAccent,
                        isPersian = isPersian,
                        onContinue = { advanceFrom(STEP_ICON) }
                    )

                    STEP_AMOUNT -> GoalAmountStep(
                        form = form,
                        original = original,
                        accent = accent,
                        onAccent = onAccent,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        onContinue = { advanceFrom(STEP_AMOUNT) }
                    )

                    else -> GoalReviewStep(
                        form = form,
                        original = original,
                        accent = accent,
                        currencyUnit = currencyUnit,
                        isPersian = isPersian,
                        isEdit = isEdit,
                        canSave = canSave,
                        onEditTitle = { jumpTo(STEP_TITLE) },
                        onEditIcon = { jumpTo(STEP_ICON) },
                        onEditTarget = { jumpTo(STEP_AMOUNT, FIELD_TARGET) },
                        onEditMonthly = { jumpTo(STEP_AMOUNT, FIELD_MONTHLY) },
                        keepsLegacySchedule = keepsLegacySchedule,
                        onEditSchedule = { showSchedule = true },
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

    if (showSchedule) {
        DepositScheduleSheet(
            day = when {
                DueDay.isValid(form.depositDay) -> form.depositDay
                original != null -> DueDay.encode(
                    DueDay.dayOfMonth(creationDate(original), isPersian), isPersian
                )
                else -> todayDepositDay(isPersian)
            },
            minuteOfDay = form.depositMinute,
            isPersian = isPersian,
            preview = { day, minute -> previewDeposit(original, day, minute) },
            onConfirm = { day, minute ->
                form.depositDay = day
                form.depositMinute = minute
                form.scheduleChanged = true
                showSchedule = false
            },
            onDismiss = { showSchedule = false }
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

internal fun todayDepositDay(isPersian: Boolean): Int =
    DueDay.encode(DueDay.dayOfMonth(LocalDate.now(), isPersian), isPersian)

internal fun creationDate(goal: SavingGoalEntity): LocalDate =
    Instant.ofEpochMilli(goal.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()

/** When the first deposit would happen if this day and time were saved now. */
internal fun previewDeposit(original: SavingGoalEntity?, day: Int, minuteOfDay: Int): LocalDateTime? {
    val now = System.currentTimeMillis()
    val base = original ?: SavingGoalEntity(title = "preview", targetAmount = 1L)
    return GoalSchedule.nextDue(
        base.copy(
            monthlyAmount = 1L, depositDay = day, depositMinute = minuteOfDay, depositScheduledAt = now
        ),
        Instant.ofEpochMilli(now),
        ZoneId.systemDefault()
    )
}

// -----------------------------------------------------------------------------
// نوار بالا
// -----------------------------------------------------------------------------

@Composable
internal fun GoalTopBar(
    step: Int,
    showClose: Boolean,
    accent: Color,
    isPersian: Boolean,
    onBack: () -> Unit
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
            if (showClose) {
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
            repeat(STEP_COUNT) { index ->
                val color by animateColorAsState(
                    targetValue = if (index <= step) accent else scheme.onSurface.copy(alpha = 0.12f),
                    animationSpec = tween(300),
                    label = "goalProgress$index"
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

// -----------------------------------------------------------------------------
// مرحله ۱: عنوان + پیشنهادها
// -----------------------------------------------------------------------------

@Composable
internal fun GoalTitleStep(
    form: GoalFormState,
    goals: List<SavingGoalEntity>,
    ownId: String?,
    accent: Color,
    onAccent: Color,
    isPersian: Boolean,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val titleFocus = remember { FocusRequester() }
    var error by remember { mutableStateOf(TitleError.None) }

    fun updateTitle(input: String) {
        form.title = input.take(MAX_GOAL_TITLE_LENGTH)
        if (input.isNotBlank()) error = TitleError.None
    }

    fun applySuggestion(suggestion: GoalSuggestion) {
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        updateTitle(resources.getString(suggestion.labelRes))
        // آیکونی که کاربر خودش انتخاب کرده با پیشنهاد عوض نمی‌شود.
        if (!form.iconManual || !form.hasIcon) {
            form.icon = suggestion.emoji
            form.iconManual = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Text(
            text = resources.getString(R.string.goal_editor_what_are_you_saving_for),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = form.title,
            onValueChange = ::updateTitle,
            label = { Text(resources.getString(R.string.goal_editor_goal_title)) },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(titleFocus),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            isError = error != TitleError.None,
            supportingText = when (error) {
                TitleError.Blank -> {
                    { Text(resources.getString(R.string.goal_editor_add_a_short_name_or)) }
                }

                TitleError.Duplicate -> {
                    { Text(resources.getString(R.string.goal_editor_a_goal_with_this_name)) }
                }

                TitleError.None -> null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                focusedLabelColor = accent,
                cursorColor = accent
            ),
            trailingIcon = {
                VoiceInputButton(
                    onResult = { spoken -> updateTitle(spoken) },
                    language = if (isPersian) "fa-IR" else "en-US"
                )
            }
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = resources.getString(R.string.goal_editor_suggestions),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GOAL_SUGGESTIONS.forEach { suggestion ->
                    val label = resources.getString(suggestion.labelRes)
                    GoalSuggestionChip(
                        emoji = suggestion.emoji,
                        label = label,
                        selected = form.title.trim().equals(label, ignoreCase = true),
                        accent = accent,
                        onClick = { applySuggestion(suggestion) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(8.dp))

        PrimaryActionButton(
            text = resources.getString(R.string.add_transaction_continue),
            enabled = true,
            accent = accent,
            onAccent = onAccent,
            onClick = {
                val trimmed = form.title.trim()
                when {
                    trimmed.isEmpty() -> {
                        error = TitleError.Blank
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        titleFocus.requestFocus()
                    }

                    goals.any { it.id != ownId && it.title.trim().equals(trimmed, ignoreCase = true) } -> {
                        error = TitleError.Duplicate
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        titleFocus.requestFocus()
                    }

                    else -> onContinue()
                }
            }
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun GoalSuggestionChip(
    emoji: String,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else scheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else scheme.outline.copy(alpha = 0.15f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = emoji, fontSize = 17.sp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else scheme.onSurface,
            maxLines = 1
        )
    }
}
