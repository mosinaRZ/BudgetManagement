package ir.hamedan.budgetmanagement.ui.screens.analytics

import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.ui.components.FilterChipGrid
import ir.hamedan.budgetmanagement.ui.components.FilterChoice
import ir.hamedan.budgetmanagement.ui.components.FilterDateRangeGroup
import ir.hamedan.budgetmanagement.ui.components.FilterSheetHeader
import ir.hamedan.budgetmanagement.ui.components.FilterSheetBody
import ir.hamedan.budgetmanagement.ui.components.filterStartOfDay
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade

import ir.hamedan.budgetmanagement.ui.theme.dockClearance

import ir.hamedan.budgetmanagement.ui.theme.topBarWithFilterClearance
import ir.hamedan.budgetmanagement.ui.tour.TourController
import ir.hamedan.budgetmanagement.ui.tour.TourSampleData
import ir.hamedan.budgetmanagement.ui.tour.TourStepIds
import ir.hamedan.budgetmanagement.ui.tour.TourTarget
import ir.hamedan.budgetmanagement.ui.tour.tourTarget
import androidx.compose.foundation.gestures.animateScrollBy

import ir.hamedan.budgetmanagement.ui.theme.AppSpacing

import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import ir.hamedan.budgetmanagement.ui.components.AppTitleTopBar

import ir.hamedan.budgetmanagement.ui.components.TimeFilterBar
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.showInfo
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.BarChartEntry
import ir.hamedan.budgetmanagement.ui.components.ColumnBarChartCard
import ir.hamedan.budgetmanagement.ui.components.appSkeletonShimmer
import ir.hamedan.budgetmanagement.ui.screens.settings.SettingsFloatingSheet
import ir.hamedan.budgetmanagement.ui.screens.settings.SettingsSectionHeader
import ir.hamedan.budgetmanagement.ui.screens.settings.SettingsSheetActions
import ir.hamedan.budgetmanagement.ui.screens.transactions.TimeFilter
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.utils.StringMapper
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    onAddScreenClick: () -> Unit = {},
    analyticsViewModel: AnalyticsViewModel = appViewModel()
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val isPersian = remember { LocaleHelper.getLanguage(context) == "fa" }

    LaunchedEffect(isPersian) {
        analyticsViewModel.updateLocale(isPersian)
    }

    // هر بار که وارد صفحه‌ی آمار می‌شویم، فیلتر زمانی روی «هفتگی» است. این کار پیش از اولین خواندن state
    // انجام می‌شود تا پیام «فیلتر زمانی تغییر کرد» برای این بازنشانیِ خودکار نمایش داده نشود.
    remember(analyticsViewModel) {
        analyticsViewModel.onTimeFilterChanged(TimeFilter.WEEKLY)
        true
    }

    val uiStateLive by analyticsViewModel.uiState.collectAsState()

    // ===== تور معرفی: وضعیت نمونه (فقط در حافظه) + «کلیک» خودکار روی یک ستون نمودار =====
    val tourSample = TourController.sampleActive
    var tourBucket by remember { mutableStateOf<Int?>(null) }
    val tourStepId = if (TourController.isRunning) TourController.currentStep.id else null
    val scrollState = rememberScrollState()
    val tourClearancePx = with(LocalDensity.current) { topBarWithFilterClearance().roundToPx() }
    LaunchedEffect(tourStepId) {
        tourBucket = null
        if (tourStepId == null) return@LaunchedEffect
        if (tourStepId == TourStepIds.AN_BARS) {
            // کارت نمودار را زیر نوار فیلتر می‌آوریم، کمی مکث می‌کنیم و ستون را «می‌زنیم».
            val rect = snapshotFlow { TourController.targets[TourTarget.AN_BARS] }
                .filterNotNull()
                .first()
            scrollState.animateScrollBy(rect.top - tourClearancePx)
            kotlinx.coroutines.delay(900)
            tourBucket = TourSampleData.demoBucket(isPersian)
        } else {
            scrollState.animateScrollTo(0)
        }
    }
    val uiState = if (tourSample) {
        remember(isPersian, tourBucket) { TourSampleData.analyticsState(resources, isPersian, tourBucket) }
    } else uiStateLive
    val selectedFilter by analyticsViewModel.selectedTimeFilter.collectAsState()
    val currencyUnit by CurrencySharedPreferences.currencyFlow.collectAsState(initial = "IRT")

    val snackbarHostState = remember { SnackbarHostState() }
    var isFirstFilterEmission by remember { mutableStateOf(true) }
    var showAnalyticsInteractionHint by remember { mutableStateOf(true) }
    var showAnalyticsFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(selectedFilter) {
        if (isFirstFilterEmission) {
            isFirstFilterEmission = false
        } else {
            val filterTitle = resources.getString(selectedFilter.titleRes)
            snackbarHostState.showInfo(
                message = resources.getString(R.string.analytics_filter_changed_to, filterTitle)
            )
        }
    }

    // استفاده از Box به جای Scaffold برای جلوگیری از تداخل لایه‌ها
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // پس‌زمینه کاستوم شما
        AuroraBackground()

        if (uiState.isLoading) {
            AnalyticsSkeletonScreen()
        } else if (!uiState.hasAnyTransactionInDb) {
            EmptyAnalyticsView(
                isPersian = isPersian,
                onAddTransactionClick = onAddScreenClick
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdgeFade()
                    .verticalScroll(scrollState)
            ) {
                // فاصله‌ی واقعی تا زیر تاپ‌بار و نوار فیلتر (status bar را هم حساب می‌کند)
                Spacer(modifier = Modifier.height(topBarWithFilterClearance()))

                FinancialIndicatorsSection(
                    isPersian = isPersian,
                    currencyUnit = currencyUnit,
                    indicators = uiState.indicators,
                    targetModifier = Modifier.tourTarget(TourTarget.AN_INDICATORS)
                )

                Spacer(modifier = Modifier.height(16.dp))

                BalanceTrendChartCard(
                    isPersian = isPersian,
                    dataPoints = uiState.trendPoints,
                    hasEnoughData = uiState.trendHasEnoughData,
                    selectedFilter = selectedFilter,
                    currentTimeIndex = uiState.trendCurrentIndex,
                    isCustomRange = uiState.isCustomRange,
                    isBucketSelected = uiState.selectedTimeBucketIndex != null
                )

                Spacer(modifier = Modifier.height(16.dp))

                // چارت آپدیت شده همراه با قابلیت انتخاب درآمد/هزینه
                ExpenseTimeBarChartCard(
                    isPersian = isPersian,
                    timeExpenses = uiState.timeExpenses,
                    currentIndex = uiState.currentTimeIndex,
                    selectedFilter = selectedFilter,
                    currencyUnit = currencyUnit,
                    isCustomRange = uiState.isCustomRange,
                    isIncome = uiState.isIncomeChartSelected,
                    onIncomeChange = { analyticsViewModel.setIncomeChartSelected(it) },
                    selectedIndex = uiState.selectedTimeBucketIndex,
                    onEntryClick = { if (!tourSample) analyticsViewModel.onTimeBucketSelected(it) },
                    targetModifier = Modifier.tourTarget(TourTarget.AN_BARS)
                )

                Spacer(modifier = Modifier.height(16.dp))

                ExpenseCategoryPieChartCard(
                    isPersian = isPersian,
                    categories = uiState.categoryExpenses,
                    totalExpense = uiState.totalExpense,
                    currencyUnit = currencyUnit
                )

                Spacer(modifier = Modifier.height(16.dp))

                TopExpensesCard(
                    isPersian = isPersian,
                    topExpenses = uiState.topExpenses,
                    currencyUnit = currencyUnit
                )

                Spacer(modifier = Modifier.height(dockClearance()))
            }

            // تاپ‌بار شناور بدون نیاز به Scaffold
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                AnalyticsTopBar(isPersian = isPersian)

                TimeFilterBar(
                    barModifier = Modifier.tourTarget(TourTarget.AN_FILTER_BAR),
                    labels = remember(isPersian) {
                        TimeFilter.values().map { resources.getString(it.titleRes) }
                    },
                    selectedIndex = if (uiState.isCustomRange) -1 else selectedFilter.ordinal,
                    isPersian = isPersian,
                    isFilterActive = uiState.isCustomRange,
                    onSelect = { analyticsViewModel.onTimeFilterChanged(TimeFilter.values()[it]) },
                    onFilterClick = { showAnalyticsFilterSheet = true }
                )
            }

            // قرارگیری بعد از تاپ‌بار و فیلتر تا روی آن‌ها رسم شود
            AnalyticsInteractionHint(
                isPersian = isPersian,
                visible = showAnalyticsInteractionHint && !tourSample && !uiState.isLoading && uiState.hasAnyTransactionInDb,
                onDismiss = { showAnalyticsInteractionHint = false },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
                    .statusBarsPadding()
                    .padding(
                        top = AppDimens.TopBarBlockHeight + AppSpacing.Sm,
                        start = AppDimens.ScreenHorizontal,
                        end = AppDimens.ScreenHorizontal
                    )
            )
        }

        if (showAnalyticsFilterSheet) {
            AnalyticsFilterBottomSheet(
                isPersian = isPersian,
                isCustomRange = uiState.isCustomRange,
                customStartMillis = uiState.customStartMillis,
                customEndMillis = uiState.customEndMillis,
                onDismiss = { showAnalyticsFilterSheet = false },
                onCustomRangeSelected = { start, end ->
                    analyticsViewModel.setCustomDateRange(start, end)
                    showAnalyticsFilterSheet = false
                },
                onClearCustomRange = {
                    analyticsViewModel.clearCustomDateRange()
                    showAnalyticsFilterSheet = false
                }
            )
        }

        // نمایش اسنک‌بارها روی Box
        AppSnackbarHost(
            hostState = snackbarHostState,
            isPersian = isPersian,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = AppDimens.DockBlockHeight + AppDimens.SnackbarGap,
                    start = AppDimens.SnackbarHorizontal,
                    end = AppDimens.SnackbarHorizontal
                )
        )
    }
}

@Composable
fun ChartTypeSwitch(
    isIncome: Boolean,
    isPersian: Boolean,
    onIncomeChange: (Boolean) -> Unit
) {
    val resources = LocalResources.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), shape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChartTypeTab(
            text = resources.getString(R.string.balance_widget_expense),
            isSelected = !isIncome,
            onClick = { onIncomeChange(false) }
        )
        ChartTypeTab(
            text = resources.getString(R.string.balance_widget_income),
            isSelected = isIncome,
            onClick = { onIncomeChange(true) }
        )
    }
}

@Composable
fun ChartTypeTab(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        label = "SwitchBgAlpha"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = backgroundAlpha * 0.15f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun ExpenseTimeBarChartCard(
    isPersian: Boolean,
    timeExpenses: List<TimeExpenseModel>,
    currentIndex: Int,
    selectedFilter: TimeFilter,
    currencyUnit: String,
    isCustomRange: Boolean = false,
    isIncome: Boolean,
    onIncomeChange: (Boolean) -> Unit,
    selectedIndex: Int? = null,
    onEntryClick: ((Int) -> Unit)? = null,
    targetModifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    val numberFormatter = remember(isPersian) {
        NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US)
    }

    val entries = timeExpenses.mapIndexed { index, model ->
        BarChartEntry(
            label = if (isPersian) model.labelFa else model.labelEn,
            value = model.totalAmount.roundToLong(),
            isCurrent = model.isCurrent || index == currentIndex
        )
    }

    val typeTextFa = if (isIncome) "درآمدها" else "هزینه‌ها"
    val typeTextEn = if (isIncome) "income" else "expense"

    val title = resources.getString(R.string.analytics_time_comparison, if (isIncome) "Income" else "Expense", typeTextFa)

    val subtitle = if (isCustomRange) {
        resources.getString(R.string.analytics_breakdown_for_the_selected_range, typeTextEn, typeTextFa)
    } else when (selectedFilter) {
        TimeFilter.DAILY -> resources.getString(R.string.analytics_daily_breakdown_for_current_month, typeTextEn, typeTextFa)
        TimeFilter.WEEKLY -> resources.getString(R.string.analytics_weekly_breakdown_for_current_month, typeTextEn, typeTextFa)
        TimeFilter.MONTHLY -> resources.getString(R.string.analytics_monthly_breakdown_for_current_year, typeTextEn, typeTextFa)
        TimeFilter.ALL -> resources.getString(R.string.analytics_yearly_breakdown, typeTextEn, typeTextFa)
    }

    val emptyText = resources.getString(R.string.analytics_no_data_for_this_period, typeTextEn)

    ColumnBarChartCard(
        title = title,
        subtitle = subtitle,
        entries = entries,
        emptyStateText = emptyText,
        averageLabel = resources.getString(R.string.analytics_avg),
        yAxisLabel = resources.getString(R.string.analytics_amount, currencyUnit),
        xAxisLabel = resources.getString(R.string.analytics_time),
        scrollToIndex = currentIndex,
        selectedIndex = selectedIndex,
        onEntryClick = onEntryClick,
        targetModifier = targetModifier,
        valueFormatter = { value ->
            val displayValue = BigDecimal.valueOf(value).let {
                if (currencyUnit == "IRR") it.multiply(BigDecimal.TEN) else it
            }
            numberFormatter.format(displayValue)
        },
        actionContent = {
            ChartTypeSwitch(
                isIncome = isIncome,
                isPersian = isPersian,
                onIncomeChange = onIncomeChange
            )
        }
    )
}

@Composable
internal fun AnalyticsSkeletonScreen() {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .scrollEdgeFade()
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(topBarWithFilterClearance()))

            listOf(230.dp, 190.dp, 120.dp).forEachIndexed { index, cardHeight ->
                if (index > 0) Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight)
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .appSkeletonShimmer()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .appSkeletonShimmer()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .appSkeletonShimmer()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .appSkeletonShimmer()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .appSkeletonShimmer()
            )

            Spacer(modifier = Modifier.height(dockClearance()))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Spacer(modifier = Modifier.statusBarsPadding().padding(top = 12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .appSkeletonShimmer()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .appSkeletonShimmer()
            )
        }
    }
}

@Composable
internal fun EmptyAnalyticsView(
    isPersian: Boolean,
    onAddTransactionClick: () -> Unit
) {
    val resources = LocalResources.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Analytics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = resources.getString(R.string.analytics_no_transactions_yet),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = resources.getString(R.string.analytics_add_your_first_income_or),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onAddTransactionClick,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = resources.getString(R.string.analytics_add_first_transaction),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun AnalyticsTopBar(isPersian: Boolean) {
    val resources = LocalResources.current
    AppTitleTopBar(title = resources.getString(R.string.analytics_financial_analytics))
}

internal fun localizeInsightCategories(resources: Resources, text: String, isPersian: Boolean): String {
    val categoryKeys = listOf(
        "FOOD",
        "TRANSPORT",
        "SHOPPING",
        "BILL",
        "SALARY",
        "INVESTMENT",
        "UNCATEGORIZED",
        "DEBT_CREDIT_PAYABLE",
        "DEBT_CREDIT_RECEIVABLE",
        "SAVING_GOAL",
        "SAVING_GOAL_RETURN"
    )

    return categoryKeys.fold(text) { result, key ->
        result.replace(Regex("(?<![A-Za-z_])${Regex.escape(key)}(?![A-Za-z_])"), StringMapper.getCategoryName(key, isPersian))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AnalyticsFilterBottomSheet(
    isPersian: Boolean,
    isCustomRange: Boolean,
    customStartMillis: Long?,
    customEndMillis: Long?,
    onDismiss: () -> Unit,
    onCustomRangeSelected: (Long, Long) -> Unit,
    onClearCustomRange: () -> Unit
) {
    val resources = LocalResources.current
    var pendingStart by remember(customStartMillis) { mutableStateOf(customStartMillis) }
    var pendingEnd by remember(customEndMillis) { mutableStateOf(customEndMillis) }

    fun localDateMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    // هر بازه‌ی سریع: تعداد روز (برای محاسبه‌ی بازه) و عنوان
    val quickRanges: List<Pair<Long, String>> = listOf(
        1L to (resources.getString(R.string.analytics_today)),
        7L to (resources.getString(R.string.analytics_last_7_days)),
        30L to (resources.getString(R.string.analytics_last_30_days)),
        90L to (resources.getString(R.string.analytics_last_90_days))
    )
    val quickChoices = remember(isPersian) {
        quickRanges.map { (days, title) ->
            FilterChoice(
                id = days.toString(),
                title = title
            )
        }
    }

    // چیپ سریع فقط وقتی انتخاب است که بازه‌ی فعلی دقیقاً «N روز اخیر تا امروز» باشد.
    val selectedQuickId = run {
        val start = pendingStart
        val end = pendingEnd
        if (start == null || end == null) {
            null
        } else {
            val today = LocalDate.now()
            quickRanges.firstOrNull { (days, _) ->
                filterStartOfDay(start) == localDateMillis(today.minusDays(days - 1)) &&
                        filterStartOfDay(end) == localDateMillis(today)
            }?.first?.toString()
        }
    }

    val hasChanges = pendingStart != null || pendingEnd != null || isCustomRange

    SettingsFloatingSheet(onDismiss = onDismiss) {
        FilterSheetHeader(
            title = resources.getString(R.string.analytics_advanced_filter),
            subtitle = resources.getString(R.string.analytics_choose_the_analytics_range),
            icon = null,
            resetLabel = resources.getString(R.string.analytics_reset),
            showReset = hasChanges,
            onReset = {
                pendingStart = null
                pendingEnd = null
            }
        )

        FilterSheetBody {
            SettingsSectionHeader(text = resources.getString(R.string.analytics_quick_ranges))
            FilterChipGrid(
                choices = quickChoices,
                selectedId = selectedQuickId,
                useIcons = false,
                onSelect = { id ->
                    val days = id.toLong()
                    val end = LocalDate.now()
                    pendingStart = localDateMillis(end.minusDays(days - 1))
                    pendingEnd = localDateMillis(end)
                }
            )

            FilterDateRangeGroup(
                isPersian = isPersian,
                title = resources.getString(R.string.analytics_custom_range),
                useIcons = false,
                startMillis = pendingStart,
                endMillis = pendingEnd,
                onRangeChange = { s, e ->
                    pendingStart = s
                    pendingEnd = e
                }
            )
        }

        SettingsSheetActions(
            cancelText = resources.getString(R.string.biometric_reminder_sheet_cancel),
            applyText = resources.getString(R.string.analytics_apply_filter),
            onCancel = onDismiss,
            onApply = {
                val start = pendingStart
                val end = pendingEnd
                if (start != null && end != null) {
                    onCustomRangeSelected(start, end)
                } else {
                    onClearCustomRange()
                }
            }
        )
    }
}
