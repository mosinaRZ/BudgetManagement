package ir.hamedan.budgetmanagement.ui.screens.home

import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import androidx.compose.material3.minimumInteractiveComponentSize
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade

import ir.hamedan.budgetmanagement.ui.theme.dockClearance

import ir.hamedan.budgetmanagement.ui.theme.AppSpacing

import ir.hamedan.budgetmanagement.ui.theme.AppShapes

import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import ir.hamedan.budgetmanagement.ui.components.AppSnackbarDefaults

import android.app.Activity
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import androidx.compose.material3.SnackbarHostState
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.preferences.AmountPrivacyPreferences
import ir.hamedan.budgetmanagement.data.preferences.DueReminderPreferences
import ir.hamedan.budgetmanagement.data.preferences.WidgetPromptPreferences
import ir.hamedan.budgetmanagement.di.appViewModel
import androidx.compose.ui.platform.LocalDensity
import ir.hamedan.budgetmanagement.ui.tour.TourController
import ir.hamedan.budgetmanagement.ui.tour.TourSampleData
import ir.hamedan.budgetmanagement.ui.tour.TourTarget
import ir.hamedan.budgetmanagement.ui.tour.tourTarget
import ir.hamedan.budgetmanagement.ui.theme.topBarClearance
import androidx.compose.foundation.lazy.rememberLazyListState
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.appSkeletonShimmer
import ir.hamedan.budgetmanagement.ui.components.BalanceWidgetReceiver
import ir.hamedan.budgetmanagement.ui.screens.budget.BudgetLimitViewModel
import ir.hamedan.budgetmanagement.ui.screens.categories.CategoriesViewModel
import ir.hamedan.budgetmanagement.ui.screens.goals.SavingGoalsViewModel
import ir.hamedan.budgetmanagement.ui.screens.notification.NotificationViewModel
import ir.hamedan.budgetmanagement.ui.screens.transactions.TransactionViewModel
import ir.hamedan.budgetmanagement.utils.AppHapticType
import ir.hamedan.budgetmanagement.utils.rememberAppHaptics
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.ui.screens.debtCredit.DebtCreditViewModel
import ir.hamedan.budgetmanagement.utils.StringMapper
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import ir.hamedan.budgetmanagement.ui.components.CountUpPairText
import ir.hamedan.budgetmanagement.ui.components.amountFontFeatures
import ir.hamedan.budgetmanagement.ui.components.widestAmountText
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import ir.hamedan.budgetmanagement.ui.components.CountUpState
import ir.hamedan.budgetmanagement.ui.components.CountUpText
import ir.hamedan.budgetmanagement.ui.components.countUpEffect
import ir.hamedan.budgetmanagement.ui.components.rememberCountUpAmount
import java.text.NumberFormat
import java.util.*
import kotlin.math.abs

data class HomeDueItem(
    val id: String,
    val title: String,
    val amount: Long,
    val daysLeft: Int,
    val type: String
)

/**
 * جایگزینی مبلغ نمایشی با الگوی ستاره‌ای هنگام فعال بودن حالت حریم خصوصی.
 * تعداد ستاره‌ها بر اساس تعداد ارقام مبلغ واقعی تنظیم می‌شود تا حس طبیعی حفظ شود.
 */
internal fun maskedStars(realLength: Int): String {
    val starCount = realLength.coerceIn(4, 9)
    return "●".repeat(starCount)
}

/**
 * فرمت فشرده‌ی مبلغ برای زمانی که عدد کامل حتی با کوچک‌ترین اندازه‌ی فونت هم در کارت جا نمی‌شود.
 * مثال: ۱۲۵٬۰۰۰٬۰۰۰٬۰۰۰ ← «۱۲۵ میلیارد» / "125 B"
 */
internal fun compactAmount(resources: Resources, value: Long, isPersian: Boolean): String {
    val absValue = abs(value).toDouble()
    val locale = if (isPersian) Locale("fa", "IR") else Locale.US
    val formatter = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }
    val (divisor, suffix) = when {
        absValue >= 1e12 -> 1e12 to (resources.getString(R.string.balance_widget_tn))
        absValue >= 1e9 -> 1e9 to (resources.getString(R.string.balance_widget_b))
        absValue >= 1e6 -> 1e6 to (resources.getString(R.string.balance_widget_m))
        absValue >= 1e3 -> 1e3 to (resources.getString(R.string.balance_widget_k))
        else -> return formatter.format(absValue)
    }
    return "${formatter.format(absValue / divisor)} $suffix"
}

/** ارتفاع کپسول پیشنهاد افزودن ویجت زیر هدر خانه. */
internal val WidgetPromptHeight = 44.dp

/**
 * متن مبلغِ تک‌خطی که خودش را با عرض موجود تنظیم می‌کند:
 * ۱) اندازه‌ی فونت تا حداقل مجاز کوچک می‌شود،
 * ۲) اگر هنوز جا نشد، متن فشرده (fallbackText) نمایش داده می‌شود.
 *
 * اندازه‌گیری با TextMeasurer و روی «متن نهایی» انجام می‌شود، نه متن در حال شمارش؛
 * پس هنگام شمارش اندازه‌ی فونت ثابت می‌ماند و هیچ پرش/چشمکی دیده نمی‌شود.
 * اگر [countUp] داده شود، متن نمایشی از روی مقدار لحظه‌ای با [formatFull]/[formatCompact] ساخته می‌شود.
 */
@Composable
internal fun AutoFitAmountText(
    text: String,
    fallbackText: String?,
    style: TextStyle,
    color: Color,
    maxFontSize: Float,
    minFontSize: Float,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    countUp: CountUpState? = null,
    formatFull: ((Long) -> String)? = null,
    formatCompact: ((Long) -> String)? = null
) {
    val measurer = rememberTextMeasurer()
    val live = countUp != null && formatFull != null
    val isPersian = isPersianLocale()
    // tnum فقط برای ارقام لاتین؛ در فارسی ارقام را بیش از حد باز می‌کند.
    val features = if (live) amountFontFeatures(isPersian) else style.fontFeatureSettings

    // عریض‌ترین حالت (مقدار شروع یا نهایی) مبنای اندازه‌گیری است تا در شمارش رو به پایین هم برش نخورد.
    val fitText = remember(text, isPersian) {
        val base = if (live) {
            val start = Snapshot.withoutReadObservation { formatFull!!(countUp!!.value) }
            if (start.length > text.length) start else text
        } else text
        if (live) widestAmountText(base, isPersian) else base
    }
    val fitFallback = remember(fallbackText, text, isPersian) {
        val base = if (live && fallbackText != null && formatCompact != null) {
            val start = Snapshot.withoutReadObservation { formatCompact(countUp!!.value) }
            if (start.length > fallbackText.length) start else fallbackText
        } else fallbackText
        if (live && base != null) widestAmountText(base, isPersian) else base
    }

    // BoxWithConstraints (SubcomposeLayout) داخل IntrinsicSize.Max کرش می‌کند؛ پس عرض را با onSizeChanged می‌گیریم.
    var maxWidthPx by remember { mutableIntStateOf(0) }
    Box(modifier = modifier.onSizeChanged { maxWidthPx = it.width }) {
        val fit = remember(fitText, fitFallback, maxFontSize, minFontSize, style, letterSpacing, maxWidthPx, features) {
            fun widthOf(t: String, fs: Float): Int = measurer.measure(
                text = t,
                // دقیقاً همان ویژگی‌های فونتی که هنگام رسم استفاده می‌شود؛ وگرنه عرض کمتر از واقع سنجیده و متن بریده می‌شود.
                style = style.copy(fontSize = fs.sp, letterSpacing = letterSpacing, fontFeatureSettings = features),
                softWrap = false,
                maxLines = 1
            ).size.width

            var fontSize = maxFontSize
            var useFallback = false
            while (true) {
                val current = if (useFallback && fitFallback != null) fitFallback else fitText
                // ۲ پیکسل حاشیهٔ اطمینان برای گرد شدن‌های اندازه‌گیری
                if (maxWidthPx <= 0 || widthOf(current, fontSize) + 2 <= maxWidthPx) break
                if (fontSize > minFontSize + 0.1f) {
                    fontSize = maxOf(minFontSize, fontSize * 0.92f)
                } else if (!useFallback && fitFallback != null) {
                    useFallback = true
                    fontSize = maxFontSize
                } else break
            }
            fontSize to useFallback
        }
        val (fontSize, useFallback) = fit

        val shown = if (live) {
            val v = countUp!!.value
            if (useFallback && formatCompact != null) formatCompact(v) else formatFull!!(v)
        } else {
            if (useFallback && fallbackText != null) fallbackText else text
        }
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val pivot = when (textAlign) {
            TextAlign.Center -> TransformOrigin(0.5f, 0.5f)
            else -> TransformOrigin(if (isRtl) 1f else 0f, 0.5f)
        }

        Text(
            text = shown,
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent { if (maxWidthPx > 0) drawContent() }
                .then(if (countUp != null) Modifier.countUpEffect(countUp, pivot) else Modifier),
            style = style.copy(fontSize = fontSize.sp, letterSpacing = letterSpacing, fontFeatureSettings = features),
            color = color,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onTransactionClick: (TransactionEntity) -> Unit = {},
    onThemeToggle: () -> Unit = {},
    onSeeAllTransactionsClick: () -> Unit = {},
    onAddScreenClickDebt: () -> Unit = {},
    onAddScreenClickPiggy: () -> Unit = {},
    onAddScreenClickLimit: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onCreateAccountClick: () -> Unit = {},
    allowUpdatePrompt: Boolean = false,
    transactionViewModel: TransactionViewModel = appViewModel(),
    goalsViewModel: SavingGoalsViewModel = appViewModel(),
    budgetViewModel: BudgetLimitViewModel = appViewModel(),
    notificationViewModel: NotificationViewModel = appViewModel(),
    debtCreditViewModel: DebtCreditViewModel = appViewModel(),
    categoriesViewModel: CategoriesViewModel = appViewModel(),
    profileCompletionViewModel: ProfileCompletionViewModel = appViewModel()
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val isPersian = LocaleHelper.getLanguage(context) == "fa"
    val haptic = rememberAppHaptics()

    // A guest has no account: the home screen then shows a card inviting them to create one.
    // Read once per visit; ending the guest session navigates away, so it must not flicker.
    val isGuest = remember(context) {
        (context.applicationContext as ir.hamedan.budgetmanagement.BudgetApp)
            .container.guestModeStore.isSessionActive
    }

    // One snackbar for every failure raised by actions started on the home screen.
    val errorSnackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        transactionViewModel.errorMessage.collect { errorSnackbarHostState.showError(it) }
    }
    LaunchedEffect(Unit) {
        debtCreditViewModel.errorMessage.collect { errorSnackbarHostState.showError(it) }
    }

    // ===== وضعیت مخفی/نمایان بودن مبالغ (تراز کلی) — منبع واحد مشترک با ویجت =====
    AmountPrivacyPreferences.init(context)
    val isAmountsHidden by AmountPrivacyPreferences.hiddenFlow.collectAsState()
// یک انیمیشن کوچک «چشمک» روی آیکون به هنگام هر تغییر وضعیت
    var eyeToggleTrigger by remember { mutableIntStateOf(0) }
    val eyeBlinkScale = remember { Animatable(1f) }

    fun toggleAmountsVisibility() {
        haptic.perform(AppHapticType.LongPress)
        AmountPrivacyPreferences.toggle(context)   // ذخیره + آپدیت ویجت
        eyeToggleTrigger++
    }

    LaunchedEffect(eyeToggleTrigger) {
        if (eyeToggleTrigger > 0) {
            // شبیه‌سازی «چشمک زدن» چشم: جمع شدن سریع و باز شدن دوباره
            eyeBlinkScale.animateTo(0.55f, animationSpec = tween(90, easing = FastOutSlowInEasing))
            eyeBlinkScale.animateTo(1f, animationSpec = tween(140, easing = FastOutSlowInEasing))
        }
    }

    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    BackHandler {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastBackPressTime < 2500) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressTime = currentTime
            Toast.makeText(
                context,
                resources.getString(R.string.login_press_back_again_to_exit),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val numberFormatter = remember(isPersian) {
        NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US)
    }

    val transactionsListLive by transactionViewModel.filteredTransactions.collectAsState()
    val goalsListLive by goalsViewModel.savingGoals.collectAsState(initial = null)
    val limitsListLive by budgetViewModel.budgetLimitsWithSpent.collectAsState(initial = null)
    val categoriesListLive by categoriesViewModel.categories.collectAsState()
    val debtCreditListLive by debtCreditViewModel.debtCreditList.collectAsState()

    // ===== تور معرفی: تا وقتی تور در جریان است داده‌ی نمونه نشان داده می‌شود (فقط در حافظه) =====
    val tourSample = TourController.sampleActive
    val tourTransactions = remember(isPersian) { TourSampleData.transactions(isPersian) }
    val tourGoals = remember(isPersian) { TourSampleData.goals(resources, isPersian) }
    val tourLimits = remember { TourSampleData.limits() }
    val tourCategories = remember(isPersian) { TourSampleData.categories(resources, isPersian) }
    val tourDebts = remember(isPersian) { TourSampleData.debts(resources, isPersian) }
    val transactionsList = if (tourSample) tourTransactions else transactionsListLive
    val goalsList = if (tourSample) tourGoals else goalsListLive
    val limitsList = if (tourSample) tourLimits else limitsListLive
    val categoriesList = if (tourSample) tourCategories else categoriesListLive
    val debtCreditList = if (tourSample) tourDebts else debtCreditListLive

    val currencyUnit by transactionViewModel.currencyUnit.collectAsState(initial = "IRT")

    val notifications by notificationViewModel.notifications.collectAsState()
    val unreadCountLive by notificationViewModel.unreadCount.collectAsState()
    val unreadCount = if (tourSample) TourSampleData.SAMPLE_UNREAD_COUNT else unreadCountLive

    // بررسی وضعیت بارگذاری کلی (اگر یکی از لیست‌های اصلی null باشد، در حالت Loading قرار می‌گیرد)
    val isLoading = categoriesList == null || goalsList == null || limitsList == null

    var isWidgetAdded by remember {
        mutableStateOf(
            run {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val widgetIds = appWidgetManager.getAppWidgetIds(
                    ComponentName(context, BalanceWidgetReceiver::class.java)
                )
                widgetIds.isNotEmpty()
            }
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val widgetIds = appWidgetManager.getAppWidgetIds(
                    ComponentName(context, BalanceWidgetReceiver::class.java)
                )
                isWidgetAdded = widgetIds.isNotEmpty()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // ===== ریمایندر ویجت: قابل بستن، با پیشنهاد مجدد زمان‌بندی‌شده =====
    // اهلیت فقط یک بار هنگام ورود به صفحه سنجیده می‌شود؛ با بستن، فوراً مخفی می‌شود و
    // زمان‌بندی بعدی (۳ → ۷ → ۱۴ → ۳۰ روز) ذخیره می‌شود.
    var widgetPromptEligible by remember { mutableStateOf(WidgetPromptPreferences.shouldShow(context)) }
    val showWidgetPrompt = !isWidgetAdded && widgetPromptEligible && !TourController.isRunning

    // ===== CTA تکمیل پروفایل (غیرقابل بستن؛ با کامل شدن پروفایل خودبه‌خود حذف می‌شود) =====
    val profileCompletion by profileCompletionViewModel.completion.collectAsState()

    // تراز کلی حساب
    val totalAllIncome = transactionsList.filter { it.type == "INCOME" }.sumOf { it.amount }
    val totalAllExpense = transactionsList.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    val totalBalance = totalAllIncome - totalAllExpense

    val recentTransactions = remember(transactionsList) {
        transactionsList.sortedByDescending { it.timestamp }.take(3)
    }

    // فقط موارد فعال در داشبورد خانه نمایش داده می‌شوند:
    // قلک‌های تکمیل‌نشده، محدودیت‌های فعالِ داخل بازه و بدهی/طلب‌های تسویه‌نشده.
    val now = System.currentTimeMillis()
    val allGoals = remember(goalsList) {
        (goalsList ?: emptyList()).filter { it.currentAmount < it.targetAmount }
    }
    val allLimits = remember(limitsList, now) {
        (limitsList ?: emptyList()).filter { limit ->
            limit.entity.isActive && now in limit.entity.startDate..limit.entity.endDate
        }
    }
    val activeDebtCreditList = remember(debtCreditList) {
        debtCreditList.filter { it.paidAmount < it.totalAmount && !it.isSettled }
    }

    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    // ===== یادآوری سررسید بدهی/طلب =====
    // به محض ورود کاربر به این صفحه، هر آیتم بدهی/طلبی که سررسیدش گذشته و هنوز
    // تسویه نشده، صف می‌شود تا دیالوگ یادآوری برایش نمایش داده شود (یکی‌یکی).
    var hasCapturedDueReminders by remember { mutableStateOf(false) }
    var currentDueReminder by remember { mutableStateOf<DebtCreditEntity?>(null) }
    var pendingDueReminders by remember { mutableStateOf<List<DebtCreditEntity>>(emptyList()) }
    var dueReminderTotal by remember { mutableIntStateOf(0) }
    var showChangeDueDateDialog by remember { mutableStateOf(false) }

    fun goToNextDueReminder() {
        currentDueReminder = pendingDueReminders.firstOrNull()
        pendingDueReminders = pendingDueReminders.drop(1)
    }

    LaunchedEffect(debtCreditListLive) {
        val debtCreditList = debtCreditListLive
        if (!hasCapturedDueReminders && debtCreditList.isNotEmpty() && !DueReminderPreferences.hasShownOnce(context)) {
            hasCapturedDueReminders = true
            DueReminderPreferences.markShownOnce(context)

            val now = System.currentTimeMillis()
            val threeDaysAheadMillis = now + 3 * 24 * 60 * 60 * 1000L
            // شامل هم بدهی/طلب‌های سررسیدگذشته و هم آن‌هایی که تا ۳ روز آینده سررسید می‌شوند
            val relevant = debtCreditList
                // For installment plans dueDateMillis is the LAST installment, so the next one decides.
                .filter {
                    !it.isSettled && it.paidAmount < it.totalAmount && if (it.isMonthly) {
                        daysUntilDue(it) <= 3
                    } else {
                        it.dueDateMillis > 0 && it.dueDateMillis <= threeDaysAheadMillis
                    }
                }
                .sortedBy { daysUntilDue(it) }
            if (relevant.isNotEmpty()) {
                dueReminderTotal = relevant.size
                currentDueReminder = relevant.first()
                pendingDueReminders = relevant.drop(1)
            }
        }
    }

    val headerSpacerHeight by animateDpAsState(
        // مقدار اول = فاصله‌ی بین آیتم‌های لیست (۲۰) از قبل بعد از این Spacer اضافه می‌شود؛
        // پس برای رسیدن به فاصله‌ی استاندارد زیر هدر، آن را کم می‌کنیم.
        targetValue = AppDimens.TopBarBlockHeight - AppSpacing.Xl + AppDimens.ContentGap +
                if (showWidgetPrompt) WidgetPromptHeight + AppSpacing.Sm else 0.dp,
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "header_spacer"
    )

    val homeListState = rememberLazyListState()
    val tourTopClearancePx = with(LocalDensity.current) { topBarClearance().roundToPx() }
    val tourStepId = if (TourController.isRunning) TourController.currentStep.id else null
    LaunchedEffect(tourStepId) {
        if (tourStepId != null && TourController.currentScreen == ir.hamedan.budgetmanagement.ui.tour.TourScreen.HOME) {
            // ایندکس‌ها ثابت‌اند چون در تور کارت تکمیل پروفایل و کارت مهمان نمایش داده نمی‌شوند.
            val index = when (TourController.currentStep.target) {
                TourTarget.HOME_GOALS -> 2
                TourTarget.HOME_LIMITS -> 3
                TourTarget.HOME_DEBTS -> 4
                else -> 0
            }
            if (index == 0) homeListState.animateScrollToItem(0)
            else homeListState.animateScrollToItem(index, -tourTopClearancePx)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground()

        LazyColumn(
            state = homeListState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEdgeFade()
                .padding(horizontal = AppDimens.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Xl)
        ) {
            item {
                Spacer(
                    modifier = Modifier
                        .statusBarsPadding()
                        .height(headerSpacerHeight)
                )
            }

            if (isLoading) {
                // =============== نمایش حالت Skeleton کامل صفحه ===============

                // 1. کارت بالانس اصلی
                item {
                    val balanceShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), balanceShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), balanceShape)
                            .clip(balanceShape)
                            .padding(20.dp)
                    ) {
                        Column {
                            Box(modifier = Modifier.width(100.dp).height(12.dp).clip(RoundedCornerShape(4.dp)).appSkeletonShimmer())
                            Spacer(Modifier.height(28.dp))
                            Box(modifier = Modifier.width(180.dp).height(28.dp).clip(RoundedCornerShape(6.dp)).appSkeletonShimmer())
                        }
                    }
                }


                // 2. قلک‌ها
                item {
                    val cardShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), cardShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), cardShape)
                            .padding(20.dp)
                    ) {
                        Column {
                            Box(modifier = Modifier.width(120.dp).height(16.dp).clip(RoundedCornerShape(4.dp)).appSkeletonShimmer())
                            Spacer(Modifier.height(20.dp))
                            repeat(2) {
                                Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).appSkeletonShimmer())
                                Spacer(Modifier.height(16.dp))
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp)).appSkeletonShimmer())
                        }
                    }
                }

                // 3. بدهی‌ها
                item {
                    val cardShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), cardShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), cardShape)
                            .padding(20.dp)
                    ) {
                        Column {
                            Box(modifier = Modifier.width(100.dp).height(16.dp).clip(RoundedCornerShape(4.dp)).appSkeletonShimmer())
                            Spacer(Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                repeat(2) {
                                    Box(modifier = Modifier.width(140.dp).height(80.dp).clip(RoundedCornerShape(16.dp)).appSkeletonShimmer())
                                }
                            }
                        }
                    }
                }

                // 4. جمله‌های انگیزشی
                item {
                    val quoteShape = RoundedCornerShape(28.dp)
                    Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .height(130.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f), quoteShape)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(150.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), quoteShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), quoteShape)
                                .clip(quoteShape)
                                .padding(22.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(modifier = Modifier.fillMaxWidth(0.85f).height(14.dp).clip(RoundedCornerShape(6.dp)).appSkeletonShimmer())
                                Spacer(Modifier.height(10.dp))
                                Box(modifier = Modifier.fillMaxWidth(0.65f).height(14.dp).clip(RoundedCornerShape(6.dp)).appSkeletonShimmer())
                            }
                        }
                    }
                }

                // 5. آخرین تراکنش‌ها
                item {
                    Box(modifier = Modifier.width(130.dp).height(16.dp).clip(RoundedCornerShape(4.dp)).appSkeletonShimmer())
                }
                items(3) {
                    RecentTransactionSkeletonItem()
                }

            } else {
                // =============== نمایش محتوای اصلی بعد از بارگذاری کامل ===============

                // کارت بالانس اصلی
                item {
                    val balanceShape = RoundedCornerShape(24.dp)
                    val periodLabel = resources.getString(R.string.balance_widget_total_account_balance)

                    Box(
                        modifier = Modifier
                            .tourTarget(TourTarget.HOME_BALANCE)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), balanceShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), balanceShape)
                            .clip(balanceShape)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = periodLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )

                                // آیکون چشمی برای مخفی/نمایان‌سازی مبالغ (ذخیره در SharedPreferences)
                                IconButton(
                                    onClick = { toggleAmountsVisibility() },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize().size(32.dp)
                                        .scale(eyeBlinkScale.value)
                                ) {
                                    AnimatedContent(
                                        targetState = isAmountsHidden,
                                        transitionSpec = {
                                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.6f, animationSpec = tween(180)))
                                                .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.6f, animationSpec = tween(120)))
                                        },
                                        label = "eye_icon"
                                    ) { hidden ->
                                        Icon(
                                            imageVector = if (hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (hidden) (resources.getString(R.string.balance_widget_show_amounts)) else (resources.getString(R.string.balance_widget_hide_amounts)),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(24.dp))

                            val displayBalance = if (currencyUnit == "IRR") totalBalance * 10L else totalBalance
                            val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.xlsx_exporter_toman))

                            val formattedAmount = numberFormatter.format(abs(displayBalance))
                            // \u200E (LRM) قبل از «-» باعث می‌شود در RTL هم منفی سمت چپِ ارقام بماند (مثل لیست تراکنش‌ها)
                            val sign = if (totalBalance < 0) "\u200E-" else ""
                            val fullBalanceText = "$sign$formattedAmount $currencyText"
                            val balanceColor = if (totalBalance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error

                            val compactBalanceText = "$sign${compactAmount(resources, displayBalance, isPersian)} $currencyText"

                            val balanceCount = rememberCountUpAmount(displayBalance, "home.balance.$currencyUnit")
                            AnimatedContent(
                                targetState = isAmountsHidden,
                                modifier = Modifier.fillMaxWidth(),
                                transitionSpec = {
                                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)))
                                        .togetherWith(fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(160)))
                                },
                                label = "balance_amount"
                            ) { hidden ->
                                AutoFitAmountText(
                                    text = if (hidden) "${maskedStars(formattedAmount.length)} $currencyText" else fullBalanceText,
                                    fallbackText = if (hidden) null else compactBalanceText,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = balanceColor,
                                    maxFontSize = 28f,
                                    minFontSize = 16f,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                    letterSpacing = if (hidden) 2.sp else 0.sp,
                                    countUp = if (hidden) null else balanceCount,
                                    formatFull = { v -> "${if (v < 0) "\u200E-" else ""}${numberFormatter.format(abs(v))} $currencyText" },
                                    formatCompact = { v -> "${if (v < 0) "\u200E-" else ""}${compactAmount(resources, v, isPersian)} $currencyText" }
                                )
                            }
                        }
                    }
                }

                // CTA تکمیل پروفایل
                profileCompletion?.takeIf { !tourSample }?.let { completion ->
                    item(key = "profile_completion_cta") {
                        ProfileCompletionCard(
                            completion = completion,
                            isPersian = isPersian,
                            numberFormatter = numberFormatter,
                            onClick = {
                                haptic.perform(AppHapticType.Click)
                                onProfileClick()
                            }
                        )
                    }
                }

                // CTA ساخت حساب برای مهمان (غیرقابل بستن؛ با خروج از حالت مهمان حذف می‌شود)
                if (isGuest && !tourSample) {
                    item(key = "guest_account_cta") {
                        GuestAccountCtaCard(
                            isPersian = isPersian,
                            entryCount = transactionsList.size,
                            numberFormatter = numberFormatter,
                            onClick = {
                                haptic.perform(AppHapticType.Click)
                                onCreateAccountClick()
                            }
                        )
                    }
                }

                // قلک‌های پس‌انداز
                item {
                    val piggyShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .tourTarget(TourTarget.HOME_GOALS)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), piggyShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), piggyShape)
                            .clip(piggyShape)
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_goal), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(text = resources.getString(R.string.home_savings_goals), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(text = resources.getString(R.string.home_your_financial_targets_progress), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            Spacer(Modifier.height(20.dp))

                            allGoals.forEach { goal ->
                                val progress = if (goal.targetAmount > 0L) (goal.currentAmount.toDouble() / goal.targetAmount.toDouble()).toFloat() else 0f
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(text = "${goal.icon} ${goal.title} (${(progress * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                                        val curr = if (currencyUnit == "IRR") 10L else 1L
                                        val goalUnit = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.home_t))
                                        CountUpPairText(
                                            first = goal.currentAmount * curr, firstKey = "home.goal.${goal.id}.cur.$currencyUnit",
                                            second = goal.targetAmount * curr, secondKey = "home.goal.${goal.id}.tgt.$currencyUnit",
                                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                                            format = { a, b -> "${numberFormatter.format(a)} / ${numberFormatter.format(b)} $goalUnit" }
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { progress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                            }

                            if (allGoals.isEmpty()) {
                                Text(
                                    text = resources.getString(R.string.home_no_active_savings_goals),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                            }

                            Button(
                                onClick = onAddScreenClickPiggy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = resources.getString(R.string.home_create_a_new_goal), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // محدودیت‌های خرج‌کرد
                item {
                    val budgetShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .tourTarget(TourTarget.HOME_LIMITS)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), budgetShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), budgetShape)
                            .clip(budgetShape)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_limit), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(text = resources.getString(R.string.home_expense_limits), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(text = resources.getString(R.string.home_manage_category_budget_ceilings), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            Spacer(Modifier.height(20.dp))

                            allLimits.forEach { limit ->
                                val progress = if (limit.entity.maxLimit > 0L) (limit.currentSpent.toDouble() / limit.entity.maxLimit.toDouble()).toFloat() else 0f
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val categories = categoriesList.orEmpty()

                                        val categoryTitle = categories
                                            .find { it.id == limit.entity.categoryId }
                                            ?.title
                                            .orEmpty()

                                        val categoryName = StringMapper.getCategoryName(
                                            categoryTitle,
                                            isPersian
                                        )
                                        Text(
                                            text = "${limit.categoryEmoji} $categoryName (${(progress * 100).toInt()}%)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Medium
                                        )
                                        val curr = if (currencyUnit == "IRR") 10L else 1L
                                        val limitUnit = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.home_t))
                                        CountUpPairText(
                                            first = (limit.currentSpent * curr).toLong(), firstKey = "home.limit.${limit.entity.id}.cur.$currencyUnit",
                                            second = limit.entity.maxLimit * curr, secondKey = "home.limit.${limit.entity.id}.max.$currencyUnit",
                                            style = MaterialTheme.typography.labelMedium, color = if (progress > 0.8f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                                            format = { a, b -> "${numberFormatter.format(a)} / ${numberFormatter.format(b)} $limitUnit" }
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { progress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                        color = if (progress > 0.8f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        trackColor = (if (progress > 0.8f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary).copy(alpha = 0.1f)
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                            }

                            if (allLimits.isEmpty()) {
                                Text(
                                    text = resources.getString(R.string.home_no_active_expense_limits),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                            }

                            Button(
                                onClick = onAddScreenClickLimit,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = resources.getString(R.string.home_set_a_new_budget_limit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // بخش بدهی و طلب‌ها
                item {
                    val dueShape = RoundedCornerShape(24.dp)

                    // فقط موارد فعال، مرتب‌شده بر اساس نزدیک‌ترین سررسید
                    val dueSorted = remember(activeDebtCreditList) {
                        activeDebtCreditList.sortedBy { daysUntilDue(it) }
                    }
                    val debtRemaining = remember(activeDebtCreditList) {
                        activeDebtCreditList.filter { it.type == "DEBT" }
                            .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }
                    }
                    val creditRemaining = remember(activeDebtCreditList) {
                        activeDebtCreditList.filter { it.type != "DEBT" }
                            .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }
                    }
                    val debtCount = activeDebtCreditList.count { it.type == "DEBT" }
                    val creditCount = activeDebtCreditList.size - debtCount
                    val curr = if (currencyUnit == "IRR") 10L else 1L
                    val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.home_t))

                    Box(
                        modifier = Modifier
                            .tourTarget(TourTarget.HOME_DEBTS)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), dueShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), dueShape)
                            .clip(dueShape)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_debtcredit), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(text = resources.getString(R.string.home_debts_credits), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(text = resources.getString(R.string.home_manage_personal_debts_and_credits), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            Spacer(Modifier.height(20.dp))

                            if (dueSorted.isNotEmpty()) {
                                // خلاصه: مجموع مانده‌ی بدهی‌ها و طلب‌ها
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    listOf(
                                        Triple(true, debtRemaining, debtCount),
                                        Triple(false, creditRemaining, creditCount)
                                    ).forEach { (isDebtTile, remaining, count) ->
                                        val tileColor = if (isDebtTile) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        val tileShape = RoundedCornerShape(16.dp)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(tileColor.copy(alpha = 0.08f), tileShape)
                                                .border(1.dp, tileColor.copy(alpha = 0.18f), tileShape)
                                                .padding(12.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(text = if (isDebtTile) "💸" else "💰", style = MaterialTheme.typography.labelLarge)
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = if (isDebtTile) (resources.getString(R.string.home_debt_left)) else (resources.getString(R.string.home_credit_left)),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            CountUpText(
                                                target = remaining * curr,
                                                key = "home.debtTile.${if (isDebtTile) "debt" else "credit"}.$currencyUnit",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = tileColor,
                                                overflow = TextOverflow.Ellipsis,
                                                pivot = TransformOrigin(0.5f, 0.5f),
                                                format = { numberFormatter.format(it) }
                                            )
                                            Text(
                                                text = resources.getQuantityString(R.plurals.home_item_count, count, currencyText, numberFormatter.format(count.toLong())),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(16.dp))

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(dueSorted, key = { it.id }) { debt ->
                                        val daysLeft = daysUntilDue(debt)
                                        val isDebt = debt.type == "DEBT"
                                        val typeColor = if (isDebt) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        val icon = if (isDebt) "💸" else "💰"
                                        val typeFa = if (isDebt) "بدهی" else "طلب"
                                        val typeEn = if (isDebt) "Debt" else "Credit"

                                        val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
                                        val paidFraction = if (debt.totalAmount > 0L)
                                            (debt.paidAmount.toDouble() / debt.totalAmount.toDouble()).toFloat().coerceIn(0f, 1f)
                                        else 0f
                                        val paidPercent = (paidFraction * 100).toInt()

                                        val isUrgent = daysLeft <= 7
                                        val dueColor = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        val dueText = when {
                                            daysLeft < 0 -> resources.getString(R.string.home_d_overdue, -daysLeft, numberFormatter.format((-daysLeft).toLong()))
                                            daysLeft == 0 -> resources.getString(R.string.home_due_today)
                                            else -> resources.getString(R.string.home_d_left, daysLeft, numberFormatter.format(daysLeft.toLong()))
                                        }

                                        val cardShape = RoundedCornerShape(16.dp)
                                        Box(
                                            modifier = Modifier
                                                .width(190.dp)
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f), cardShape)
                                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), cardShape)
                                                .clip(cardShape)
                                        ) {
                                            // نوار رنگی نوع (بدهی/طلب) در لبه‌ی بالای کارت
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .background(typeColor.copy(alpha = 0.7f))
                                            )
                                            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 15.dp, bottom = 12.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(text = icon, fontSize = MaterialTheme.typography.titleMedium.fontSize)

                                                    Box(
                                                        modifier = Modifier
                                                            .background(typeColor.copy(alpha = 0.12f), CircleShape)
                                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(text = if (isPersian) typeFa else typeEn, style = MaterialTheme.typography.labelSmall, color = typeColor, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                Spacer(Modifier.height(10.dp))

                                                Text(text = debt.personName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)

                                                Spacer(Modifier.height(8.dp))

                                                Text(text = resources.getString(R.string.home_remaining), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                CountUpText(
                                                    target = remaining * curr, key = "home.debt.${debt.id}.rem.$currencyUnit",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = typeColor,
                                                    fontWeight = FontWeight.Bold,
                                                    overflow = TextOverflow.Ellipsis,
                                                    format = { v -> "${numberFormatter.format(v)} $currencyText" }
                                                )
                                                CountUpText(
                                                    target = debt.totalAmount * curr, key = "home.debt.${debt.id}.tot.$currencyUnit",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    overflow = TextOverflow.Ellipsis,
                                                    format = { v -> resources.getString(R.string.home_of, numberFormatter.format(v)) }
                                                )

                                                Spacer(Modifier.height(10.dp))

                                                LinearProgressIndicator(
                                                    progress = { paidFraction },
                                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                                    color = typeColor,
                                                    trackColor = typeColor.copy(alpha = 0.1f)
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = resources.getString(R.string.home_text_2, paidPercent, if (isDebt) "paid" else "received", numberFormatter.format(paidPercent.toLong()), if (isDebt) "پرداخت شده" else "دریافت شده"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )

                                                Spacer(Modifier.height(10.dp))

                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .background(dueColor.copy(alpha = if (isUrgent) 0.12f else 0.08f), CircleShape)
                                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                                    ) {
                                                        Text(text = "⏳ $dueText", style = MaterialTheme.typography.labelSmall, color = dueColor, fontWeight = FontWeight.Bold)
                                                    }
                                                    if (debt.isMonthly) {
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(text = "🔁", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(20.dp))
                            } else {
                                Text(
                                    text = resources.getString(R.string.home_no_active_debts_or_credits),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                            }

                            Button(
                                onClick = onAddScreenClickDebt,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = resources.getString(R.string.home_add_new_debt_or_credit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // جمله‌های انگیزشی و انضباطی (کارت‌های پشته‌ای؛ کشیدن یا تعویض خودکار)
                item(key = "motivation_quotes") {
                    MotivationQuoteStack(
                        quotes = resources.getStringArray(R.array.motivation_quotes).toList(),
                        isPersian = isPersian,
                        numberFormatter = numberFormatter,
                        onSwipeHaptic = { haptic.perform(AppHapticType.Tick) }
                    )
                }

                // آخرین تراکنش‌ها (اگر هیچ تراکنشی ثبت نشده باشد، کل این بخش نمایش داده نمی‌شود)
                if (recentTransactions.isNotEmpty()) {
                    item {
                        Text(
                            text = resources.getString(R.string.home_recent_transactions),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    items(recentTransactions, key = { it.id }) { transaction ->
                        val categories = categoriesList.orEmpty()
                        val category = categories.find { it.id == transaction.categoryId }
                        RecentTransactionCard(
                            transaction = transaction,
                            isPersian = isPersian,
                            currencyUnit = currencyUnit,
                            numberFormatter = numberFormatter,
                            categoryTitle = category?.let { StringMapper.getCategoryName(it.title, isPersian) }
                                ?: StringMapper.getCategoryName(transaction.categoryId, isPersian),
                            categoryIcon = category?.iconEmoji.orEmpty(),
                            // Every card opens the Transactions screen, like "See all".
                            onClick = onSeeAllTransactionsClick
                        )
                    }

                    item {
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = onSeeAllTransactionsClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(text = resources.getString(R.string.home_see_all_transactions), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(8.dp))
                                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(dockClearance() - AppSpacing.Xl)) }
        }

        // هدر بالای صفحه
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(
                    horizontal = AppDimens.ScreenHorizontal,
                    vertical = AppDimens.TopBarVerticalPadding
                )
        ) {
            val smallShape = AppShapes.TopBar
            val centerShape = AppShapes.TopBar

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppDimens.TopBarHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f), smallShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), smallShape)
                        .clip(smallShape),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(onClick = onThemeToggle) {
                        Icon(imageVector = Icons.Default.Brightness6, contentDescription = resources.getString(R.string.home_toggle_theme), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f), centerShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), centerShape)
                        .clip(centerShape)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = resources.getString(R.string.home_cidna), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .tourTarget(TourTarget.HOME_NOTIFICATIONS)
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f), smallShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), smallShape)
                        .clip(smallShape),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(onClick = { showBottomSheet = true }) {
                        Icon(imageVector = Icons.Default.Notifications, contentDescription = resources.getString(R.string.home_notifications), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(18.dp)
                                .background(MaterialTheme.colorScheme.error, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = if (unreadCount > 9) "9+" else unreadCount.toString(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // CTA ویجت
        AnimatedVisibility(
            visible = showWidgetPrompt,
            enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.96f, animationSpec = tween(250)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = AppDimens.TopBarBlockHeight)
                .padding(horizontal = AppDimens.ScreenHorizontal)
        ) {
            val capsuleShape = RoundedCornerShape(50)
            val widgetHint = resources.getString(R.string.home_please_add_cidna_widget_from)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WidgetPromptHeight)
                    .background(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f), shape = capsuleShape)
                    .border(width = 1.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), shape = capsuleShape)
                    .clip(capsuleShape),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ناحیهٔ اصلی: افزودن ویجت
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val appWidgetManager = AppWidgetManager.getInstance(context)
                                val provider = ComponentName(context, BalanceWidgetReceiver::class.java)

                                if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                    appWidgetManager.requestPinAppWidget(provider, null, null)
                                } else {
                                    Toast.makeText(context, widgetHint, Toast.LENGTH_LONG).show()
                                }
                            } else {
                                Toast.makeText(context, widgetHint, Toast.LENGTH_LONG).show()
                            }
                        }
                        .padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(painterResource(R.drawable.ic_widget), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = resources.getString(R.string.home_add_balance_widget), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }

                // ضربدر: بستن و پیشنهاد مجدد در زمان بعدی
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable {
                            haptic.perform(AppHapticType.Tick)
                            WidgetPromptPreferences.dismiss(context)
                            widgetPromptEligible = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = resources.getString(R.string.home_dismiss),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Bottom Sheet اعلان‌ها
        if (showBottomSheet) {
            // زمان نسبی اعلان‌ها؛ کوچک و داخل کادر هر اعلان نمایش داده می‌شود.
            var notificationNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(showBottomSheet) {
                while (showBottomSheet) {
                    notificationNow = System.currentTimeMillis()
                    kotlinx.coroutines.delay(30_000L)
                }
            }

            fun relativeNotificationTime(timestamp: Long): String {
                val elapsed = (notificationNow - timestamp).coerceAtLeast(0L)
                val minute = 60_000L
                val hour = 60L * minute
                val day = 24L * hour
                val week = 7L * day
                return when {
                    elapsed < minute -> resources.getString(R.string.home_just_now)
                    elapsed < hour -> {
                        val n = elapsed / minute
                        resources.getString(R.string.draft_components_min_ago, n)
                    }
                    elapsed < day -> {
                        val n = elapsed / hour
                        resources.getString(R.string.home_hr_ago, n)
                    }
                    elapsed < week -> {
                        val n = elapsed / day
                        resources.getQuantityString(R.plurals.time_days_ago, n.toInt(), n.toString())
                    }
                    else -> {
                        val n = elapsed / week
                        resources.getQuantityString(R.plurals.time_weeks_ago, n.toInt(), n.toString())
                    }
                }
            }

            ModalBottomSheet(
                onDismissRequest = { showBottomSheet = false },
                sheetState = sheetState,
                containerColor = Color.Transparent,
                scrimColor = Color.Black.copy(alpha = 0.4f),
                dragHandle = null
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 36.dp)
                        .background(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f), shape = RoundedCornerShape(32.dp))
                        .border(width = 1.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), shape = RoundedCornerShape(32.dp))
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .background(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f), shape = RoundedCornerShape(2.dp))
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = resources.getString(R.string.home_system_activity), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (unreadCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(text = resources.getString(R.string.home_new, unreadCount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (unreadCount > 0) {
                                    TextButton(
                                        onClick = { notificationViewModel.markAllAsRead() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(text = resources.getString(R.string.home_mark_all), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        if (notifications.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(imageVector = Icons.Default.NotificationsNone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.size(48.dp))
                                    Spacer(Modifier.height(12.dp))
                                    Text(text = resources.getString(R.string.home_no_notifications_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
                            ) {
                                items(notifications, key = { it.id }) { item ->
                                    LaunchedEffect(item.id, item.isRead) {
                                        if (!item.isRead) notificationViewModel.markAsRead(item.id)
                                    }

                                    val itemShape = RoundedCornerShape(16.dp)
                                    val (icon, iconColor) = when (item.type.uppercase()) {
                                        "SUCCESS" -> Icons.Default.CheckCircle to Color(0xFF4CAF50)
                                        "ERROR" -> Icons.Default.Error to Color(0xFFF44336)
                                        "WARNING" -> Icons.Default.Warning to Color(0xFFFF9800)
                                        "REWARD" -> Icons.Default.CardGiftcard to Color(0xFF9C27B0)
                                        else -> Icons.Default.Info to MaterialTheme.colorScheme.primary
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (!item.isRead) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                                itemShape
                                            )
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f), itemShape)
                                            .clip(itemShape)
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(iconColor.copy(alpha = 0.12f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
                                        }

                                        Spacer(Modifier.width(12.dp))

                                        Box(modifier = Modifier.weight(1f)) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(end = 62.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(text = StringMapper.localizeCategoryKeysInText(if (isPersian) item.titleFa else item.titleEn, isPersian), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))

                                                    if (!item.isRead) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                                        )
                                                    }
                                                }

                                                Spacer(Modifier.height(4.dp))

                                                Text(text = StringMapper.localizeCategoryKeysInText(if (isPersian) item.descFa else item.descEn, isPersian), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f), lineHeight = MaterialTheme.typography.bodySmall.lineHeight * 1.2)
                                            }

                                            Surface(
                                                modifier = Modifier.align(Alignment.TopEnd),
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                                            ) {
                                                Text(
                                                    text = relativeNotificationTime(item.timestamp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                    fontSize = 9.sp,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Waits its turn: never on top of a due-date reminder.
        if (allowUpdatePrompt && currentDueReminder == null) {
            ir.hamedan.budgetmanagement.ui.components.OptionalUpdatePrompt()
        }

        currentDueReminder?.let { reminder ->
            if (!showChangeDueDateDialog) {
                DueDateReminderDialog(
                    isPersian = isPersian,
                    item = reminder,
                    position = dueReminderTotal - pendingDueReminders.size,
                    total = dueReminderTotal,
                    currencyUnit = currencyUnit,
                    numberFormatter = numberFormatter,
                    onMarkAsPaid = {
                        // A plan's reminder pays one installment, never the whole balance.
                        if (InstallmentSchedule.of(reminder) != null) {
                            debtCreditViewModel.payNextInstallment(reminder.id)
                        } else {
                            debtCreditViewModel.settleDueReminder(reminder.id)
                        }
                        goToNextDueReminder()
                    },
                    onChangeDueDate = { showChangeDueDateDialog = true },
                    onDismiss = { goToNextDueReminder() }
                )
            }
        }

        if (showChangeDueDateDialog) {
            currentDueReminder?.let { reminder ->
                ChangeDueDateDialog(
                    isPersian = isPersian,
                    initialDueDateMillis = reminder.dueDateMillis,
                    onConfirm = { newDateMillis ->
                        debtCreditViewModel.updateDueDate(reminder.id, newDateMillis)
                        showChangeDueDateDialog = false
                        goToNextDueReminder()
                    },
                    onDismiss = { showChangeDueDateDialog = false }
                )
            }
        }

        AppSnackbarHost(
            hostState = errorSnackbarHostState,
            isPersian = isPersian,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = AppSnackbarDefaults.AboveBottomBar,
                    start = AppDimens.SnackbarHorizontal,
                    end = AppDimens.SnackbarHorizontal
                )
        )
    }
}
