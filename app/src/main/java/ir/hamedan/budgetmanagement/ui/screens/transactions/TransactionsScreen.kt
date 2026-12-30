package ir.hamedan.budgetmanagement.ui.screens.transactions

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade

import ir.hamedan.budgetmanagement.ui.theme.navigationBarBottom

import ir.hamedan.budgetmanagement.ui.theme.topBarWithFilterClearance

import ir.hamedan.budgetmanagement.ui.theme.AppSpacing

import ir.hamedan.budgetmanagement.ui.theme.AppDimens


import androidx.compose.ui.unit.Dp

import ir.hamedan.budgetmanagement.ui.components.TimeFilterBar
import ir.hamedan.budgetmanagement.ui.tour.TourController
import ir.hamedan.budgetmanagement.ui.tour.TourSampleData
import ir.hamedan.budgetmanagement.ui.tour.TourStepIds
import ir.hamedan.budgetmanagement.ui.tour.TourTarget
import ir.hamedan.budgetmanagement.ui.tour.tourTarget
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.components.showInfo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import ir.hamedan.budgetmanagement.ui.components.BottomBarHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.SuccessBottomSheet
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.components.VoiceInputButton
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import ir.hamedan.budgetmanagement.utils.StringMapper
import ir.hamedan.budgetmanagement.utils.SystemTransactionText
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
// ── فاصله‌های اختصاصی لایه‌ی جستجوی شناور بالای داک ──
/** فاصله‌ی پایین فیلد جستجو از نوار ناوبری سیستم: داک + ۱۲dp فاصله. */
internal val SearchBarBottomOffset = AppDimens.DockBlockHeight + AppSpacing.Md

/** وقتی کیبورد باز است لیست این‌قدر پایین‌تر شروع می‌شود. */
internal val KeyboardListTopExtra = 140.dp

/** ردیفی از داده‌ی نمونه که تور روی آن «کلیک» می‌کند. */
internal const val TOUR_ROW_ID = "tour_tx_1"

/** فضای پایین لیست تا آخرین آیتم زیر فیلد جستجو/داک پنهان نشود. */
@Composable
internal fun searchOverlayClearance(): Dp =
    navigationBarBottom() + SearchBarBottomOffset + AppDimens.DockHeight + AppSpacing.Lg

@Composable
fun TransactionsScreen(
    onAddTransactionClick: () -> Unit = {},
    // ویرایش در صفحه‌ی تمام‌صفحه‌ی جدا انجام می‌شود (شناسه‌ی تراکنش داده می‌شود).
    onEditTransaction: (String) -> Unit = {},
    viewModel: TransactionViewModel = appViewModel()
) {
    val resources = LocalResources.current
    val isPersian = isPersianLocale()
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.errorMessage.collect { message -> snackbarHostState.showError(message) }
    }

    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val keyboardVisible = imeBottom > 0

    val showScrollToTopButton by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    val isLoadingLive by viewModel.isLoading.collectAsState(initial = false)
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filterState by viewModel.filterState.collectAsState()
    val transactionsListLive by viewModel.filteredTransactions.collectAsState()

    val currencyUnit by viewModel.currencyUnit.collectAsState(initial = "IRT")
    val categoriesLive by viewModel.categories.collectAsState()

    // ===== تور معرفی: داده‌ی نمونه فقط در حافظه؛ دیتابیس دست‌نخورده می‌ماند =====
    val tourSample = TourController.sampleActive
    val tourTransactions = remember(isPersian) { TourSampleData.transactions(isPersian) }
    val tourCategories = remember(isPersian) { TourSampleData.categories(resources, isPersian) }
    val isLoading = !tourSample && isLoadingLive
    val transactionsList = if (tourSample) tourTransactions else transactionsListLive
    val categories = if (tourSample) tourCategories else categoriesLive

    // نمایش خودکارِ «کلیک روی تراکنش»: مرحله‌ی ردیف بعد از مکثی کوتاه ردیف را باز می‌کند و مرحله‌ی دکمه‌ها بازش نگه می‌دارد.
    val tourStepId = if (TourController.isRunning) TourController.currentStep.id else null
    var tourRowRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(tourStepId) {
        when (tourStepId) {
            TourStepIds.TX_ROW -> {
                tourRowRevealed = false
                listState.animateScrollToItem(0)
                kotlinx.coroutines.delay(1000)
                tourRowRevealed = true
            }
            TourStepIds.TX_ACTIONS -> tourRowRevealed = true
            else -> {
                tourRowRevealed = false
                if (tourStepId != null) listState.animateScrollToItem(0)
            }
        }
    }

    val categoryInfoById = remember(categories, isPersian) {
        categories.associate { category ->
            category.id to (
                    StringMapper.getCategoryName(category.title, isPersian) to category.iconEmoji
                    )
        }
    }

    var showFilterSheet by remember { mutableStateOf(false) }
    var transactionToDelete by remember { mutableStateOf<TransactionEntity?>(null) }
    // محتوای شیت موفقیت؛ null یعنی شیت نمایش داده نمی‌شود
    var successSheet by remember { mutableStateOf<SuccessSheetContent?>(null) }
    var transactionToShare by remember { mutableStateOf<TransactionEntity?>(null) }

    val numberFormatter = remember(isPersian) {
        NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US)
    }

    val groupedTransactions = remember(transactionsList, isPersian) {
        transactionsList.groupBy { transaction ->
            getRelativeDateHeader(resources, transaction.timestamp, isPersian)
        }
    }

    // Amount-based ordering has no meaningful chronological groups; keeping
    // "today/yesterday/..." above those rows makes the sorted result confusing.
    val showDateHeaders = filterState.sortOrder == SortOrder.NEWEST ||
            filterState.sortOrder == SortOrder.OLDEST

    val isTrulyEmpty = !isLoading && transactionsList.isEmpty() &&
            searchQuery.isBlank() &&
            !filterState.isCustomFilterActive &&
            filterState.timeFilter == TimeFilter.ALL

    val noSearchResults = !isLoading && searchQuery.isNotBlank() && transactionsList.isEmpty()

    val noFilterResults = !isLoading && transactionsList.isEmpty() &&
            searchQuery.isBlank() &&
            (filterState.isCustomFilterActive || filterState.timeFilter != TimeFilter.ALL)

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground()

        when {
            // حالت بارگذاری اسکلتون
            isLoading -> {
                TransactionsSkeletonScreen()
            }

            isTrulyEmpty -> {
                val emptyCardShape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 170.dp, start = 24.dp, end = 24.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), emptyCardShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), emptyCardShape)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(text = "💸", fontSize = 56.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = resources.getString(R.string.transactions_no_transactions_yet),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = resources.getString(R.string.transactions_start_tracking_your_finances_by),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { onAddTransactionClick() },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = resources.getString(R.string.analytics_add_first_transaction),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            noSearchResults -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 170.dp, start = 24.dp, end = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = resources.getString(R.string.transactions_nothing_found_for, searchQuery),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            noFilterResults -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 170.dp, start = 24.dp, end = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(text = "🔍", fontSize = 48.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = resources.getString(R.string.transactions_no_transactions_match_this_filter),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = resources.getString(R.string.transactions_try_adjusting_or_clearing_the),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEdgeFade()
                        .padding(horizontal = AppDimens.ScreenHorizontal),
                    contentPadding = PaddingValues(
                        // کیبورد باز: لیست کمی پایین‌تر شروع می‌شود تا فیلد جستجو روی آن نیفتد
                        top = topBarWithFilterClearance() + if (keyboardVisible) KeyboardListTopExtra else 0.dp,
                        bottom = searchOverlayClearance()
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.SectionSpacing)
                ) {
                    if (showDateHeaders) {
                        groupedTransactions.forEach { (dateHeader, items) ->
                            item(key = "header_$dateHeader") {
                                Text(
                                    text = dateHeader,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            items(items, key = { it.id }) { transaction ->
                                TransactionRow(
                                    transaction = transaction,
                                    isPersian = isPersian,
                                    currencyUnit = currencyUnit,
                                    numberFormatter = numberFormatter,
                                    categoryTitle = categoryInfoById[transaction.categoryId]?.first
                                        ?: StringMapper.getCategoryName(transaction.categoryId, isPersian),
                                    categoryIcon = categoryInfoById[transaction.categoryId]?.second ?: "📁",
                                    onEdit = { onEditTransaction(transaction.id) },
                                    onShare = { transactionToShare = transaction },
                                    onDelete = { transactionToDelete = transaction },
                                    isTourRow = tourSample && transaction.id == TOUR_ROW_ID,
                                    tourReveal = if (tourSample && transaction.id == TOUR_ROW_ID) tourRowRevealed else null
                                )
                            }
                        }
                    } else {
                        items(transactionsList, key = { it.id }) { transaction ->
                            TransactionRow(
                                transaction = transaction,
                                isPersian = isPersian,
                                currencyUnit = currencyUnit,
                                numberFormatter = numberFormatter,
                                categoryTitle = categoryInfoById[transaction.categoryId]?.first
                                    ?: StringMapper.getCategoryName(transaction.categoryId, isPersian),
                                categoryIcon = categoryInfoById[transaction.categoryId]?.second ?: "📁",
                                onEdit = { onEditTransaction(transaction.id) },
                                onShare = { transactionToShare = transaction },
                                onDelete = { transactionToDelete = transaction },
                                isTourRow = tourSample && transaction.id == TOUR_ROW_ID,
                                tourReveal = if (tourSample && transaction.id == TOUR_ROW_ID) tourRowRevealed else null
                            )
                        }
                    }
                }
            }
        }

        // بخش تاپ‌بار و فیلترها
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            TransactionsTopBar(isPersian = isPersian)

            if (!isTrulyEmpty && !isLoading) {
                TimeFilterBar(
                    labels = remember(isPersian) {
                        TimeFilter.values().map { resources.getString(it.titleRes) }
                    },
                    selectedIndex = if (filterState.isCustomFilterActive) -1 else filterState.timeFilter.ordinal,
                    isPersian = isPersian,
                    isFilterActive = filterState.isCustomFilterActive,
                    clearLabel = resources.getString(R.string.transactions_clear_filters),
                    onClear = if (filterState.isCustomFilterActive) ({ viewModel.clearFilter() }) else null,
                    onFilterClick = { showFilterSheet = true },
                    chipsModifier = Modifier.tourTarget(TourTarget.TX_TIME_CHIPS),
                    filterButtonModifier = Modifier.tourTarget(TourTarget.TX_FILTER),
                    onSelect = { index ->
                        val newTimeFilter = TimeFilter.values()[index]
                        val previousTimeFilter = filterState.timeFilter
                        if (newTimeFilter != previousTimeFilter) {
                            viewModel.setQuickTimeFilter(newTimeFilter)

                            coroutineScope.launch {
                                val newTitle = resources.getString(newTimeFilter.titleRes)
                                snackbarHostState.showInfo(
                                    message = resources.getString(R.string.transactions_filter_set_to, newTitle),
                                    duration = SnackbarDuration.Indefinite
                                )
                            }
                        }
                    }
                )
            }
        }

        // سرچ و دکمه بازگشت به بالا
        if (!isTrulyEmpty && !noFilterResults && !isLoading) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = AppDimens.ScreenHorizontal,
                        end = AppDimens.ScreenHorizontal,
                        bottom = SearchBarBottomOffset
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Md)
            ) {
                AnimatedVisibility(
                    visible = showScrollToTopButton,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                                CircleShape
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                CircleShape
                            )
                            .clip(CircleShape)
                            .clickable {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(0)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = resources.getString(R.string.transactions_scroll_to_top),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                val searchShape = RoundedCornerShape(percent = 50)
                val isDarkSearch = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val searchBackground = MaterialTheme.colorScheme.surfaceVariant
                    .copy(alpha = 0.55f)
                    .compositeOver(MaterialTheme.colorScheme.background)
                TextField(
                    value = searchQuery,
                    onValueChange = { newValue ->
                        if (newValue.length <= 40) {
                            viewModel.onSearchQueryChanged(newValue)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BottomBarHeight)
                        .shadow(
                            elevation = 18.dp,
                            shape = searchShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = if (isDarkSearch) 0.45f else 0.12f),
                            spotColor = Color.Black.copy(alpha = if (isDarkSearch) 0.55f else 0.18f)
                        )
                        .clip(searchShape)
                        .background(searchBackground)
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDarkSearch) 0.40f else 0.80f),
                                    Color.White.copy(alpha = if (isDarkSearch) 0.05f else 0.16f),
                                    Color.White.copy(alpha = if (isDarkSearch) 0.20f else 0.45f)
                                )
                            ),
                            shape = searchShape
                        ),
                    placeholder = {
                        Text(
                            text = resources.getString(R.string.transactions_search_in_list),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            textAlign = if (isPersian) TextAlign.Right else TextAlign.Left,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = resources.getString(R.string.settings_clear),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            VoiceInputButton(
                                onResult = { spokenText ->
                                    val query = spokenText.take(40)
                                    viewModel.onSearchQueryChanged(query)
                                },
                                language = if (isPersian) "fa-IR" else "en-US"
                            )
                        }
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    singleLine = true,
                    shape = searchShape
                )
            }
        }

        // اسنک‌بار پیام اختصاصی همراه با تایمر دایره‌ای معکوس برای Undo
        AppSnackbarHost(
            hostState = snackbarHostState,
            isPersian = isPersian,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = SearchBarBottomOffset + AppDimens.DockHeight + AppDimens.SnackbarGap,
                    start = AppDimens.SnackbarHorizontal,
                    end = AppDimens.SnackbarHorizontal
                )
        )

        // ۱. باتم شیت شناور فیلترینگ
        if (showFilterSheet) {
            FilterBottomSheet(
                currentFilterState = filterState,
                isPersian = isPersian,
                onDismiss = { showFilterSheet = false },
                onApply = { timeFilter, typeFilter, sortOrder, start, end ->
                    val isDefault = typeFilter == TransactionTypeFilter.ALL &&
                            sortOrder == SortOrder.NEWEST && start == null && end == null
                    if (isDefault) {
                        // هیچ فیلتر پیشرفته‌ای انتخاب نشده؛ به حالت چیپ‌های زمانی برگرد.
                        viewModel.setQuickTimeFilter(timeFilter)
                    } else {
                        viewModel.applyCustomFilter(timeFilter, typeFilter, sortOrder, start, end)
                    }
                    showFilterSheet = false
                }
            )
        }

        // شیت موفقیت (تمام‌صفحه)
        successSheet?.let { content ->
            SuccessBottomSheet(
                content = content,
                isPersian = isPersian,
                onDismiss = { successSheet = null }
            )
        }

        // Share-as-image sheet (preview, background picker, save / share)
        transactionToShare?.let { tx ->
            TransactionShareSheet(
                transaction = tx,
                categoryTitle = categoryInfoById[tx.categoryId]?.first
                    ?: StringMapper.getCategoryName(tx.categoryId, isPersian),
                categoryEmoji = categoryInfoById[tx.categoryId]?.second ?: "📁",
                currencyUnit = currencyUnit,
                isPersian = isPersian,
                onDismiss = { transactionToShare = null }
            )
        }

        // ۳. دیالوگ تایید حذف
        transactionToDelete?.let { tx ->
            // متغیرهای وضعیت برای تشخیص نگه‌داشتن دکمه و پر شدن انیمیشن
            var isPressed by remember { mutableStateOf(false) }

            // انیمیشن محو شدن و جمع شدن دکمه انصراف (تغییر وزن از ۱ به ۰)
            val cancelWeight by animateFloatAsState(
                targetValue = if (isPressed) 0.001f else 1f,
                animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                label = "CancelWeight"
            )

            // انیمیشن پر شدن دکمه حذف (از ۰ تا ۱ در طی ۱.۵ ثانیه)
            val progress by animateFloatAsState(
                targetValue = if (isPressed) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (isPressed) 1500 else 300, // زمان لازم برای نگه داشتن (۱.۵ ثانیه)
                    easing = LinearEasing
                ),
                label = "HoldProgress"
            )

            // وقتی انیمیشن پر شدن به ۱۰۰٪ رسید، عملیات حذف انجام می‌شود
            LaunchedEffect(progress) {
                if (progress >= 1f && isPressed) {
                    isPressed = false // ریست کردن وضعیت
                    val deletedTx = tx
                    viewModel.deleteTransaction(deletedTx)
                    transactionToDelete = null

                    coroutineScope.launch {
                        val displayTitle = SystemTransactionText.localizeTitle(deletedTx.title, isPersian).ifEmpty {
                            "تراکنش"
                        }
                        val result = snackbarHostState.showInfo(
                            message = resources.getString(R.string.transactions_transaction_deleted, displayTitle),
                            actionLabel = resources.getString(R.string.budget_limit_undo),
                            duration = SnackbarDuration.Indefinite
                        )

                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreTransaction(deletedTx)
                        } else {
                            viewModel.commitDeleteTransaction(deletedTx)
                        }
                    }
                }
            }

            val dialogShape = RoundedCornerShape(28.dp)
            Dialog(onDismissRequest = { transactionToDelete = null }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
                            shape = dialogShape
                        )
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                            shape = dialogShape
                        )
                        .clip(dialogShape)
                        .padding(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Text(
                            text = resources.getString(R.string.transactions_delete_transaction),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = resources.getString(R.string.transactions_are_you_sure_you_want),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // دکمه انصراف (با تغییر وزن و پدینگ نرم کنار می‌رود)
                            if (cancelWeight > 0.01f) {
                                OutlinedButton(
                                    onClick = { transactionToDelete = null },
                                    modifier = Modifier
                                        .weight(cancelWeight)
                                        .heightIn(min = 48.dp)
                                        .padding(end = (12 * cancelWeight).dp),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = resources.getString(R.string.biometric_reminder_sheet_cancel),
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }

                            // دکمه حذف سفارشی (تشخیص نگه داشتن انگشت و پر شدن پس‌زمینه)
                            Box(
                                modifier = Modifier
                                    .weight(1f) // همیشه فضای باقیمانده را پر می‌کند
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.error)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                isPressed = true // کاربر انگشت را گذاشت
                                                tryAwaitRelease() // منتظر برداشتن انگشت می‌مانیم
                                                isPressed = false // کاربر انگشت را برداشت
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                // لایه پر شونده سفید رنگ (از سمت چپ به راست)
                                if (progress > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(progress.coerceAtLeast(0.001f))
                                            .background(Color.White.copy(alpha = 0.25f))
                                    )
                                }

                                // محتوای دکمه (آیکون و متن)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onError
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isPressed) {
                                            resources.getString(R.string.budget_limit_deleting)
                                        } else {
                                            resources.getString(R.string.draft_components_delete)
                                        },
                                        color = MaterialTheme.colorScheme.onError,
                                        maxLines = 1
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
