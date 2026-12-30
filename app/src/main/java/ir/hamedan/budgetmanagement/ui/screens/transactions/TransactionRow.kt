package ir.hamedan.budgetmanagement.ui.screens.transactions

import androidx.compose.material3.minimumInteractiveComponentSize
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import ir.hamedan.budgetmanagement.ui.components.FilterChipGrid
import ir.hamedan.budgetmanagement.ui.components.FilterChoice
import ir.hamedan.budgetmanagement.ui.components.FilterDateRangeGroup
import ir.hamedan.budgetmanagement.ui.components.FilterSheetHeader
import ir.hamedan.budgetmanagement.ui.components.FilterSheetBody
import ir.hamedan.budgetmanagement.ui.components.filterEndOfDay
import ir.hamedan.budgetmanagement.ui.components.filterStartOfDay
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade


import ir.hamedan.budgetmanagement.ui.theme.topBarWithFilterClearance


import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import ir.hamedan.budgetmanagement.ui.components.AppTitleTopBar


import ir.hamedan.budgetmanagement.ui.tour.TourTarget
import ir.hamedan.budgetmanagement.ui.tour.tourTarget
import ir.hamedan.budgetmanagement.ui.components.CountUpText

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.ui.components.appSkeletonShimmer
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.screens.settings.SettingsFloatingSheet
import ir.hamedan.budgetmanagement.ui.screens.settings.SettingsSectionHeader
import ir.hamedan.budgetmanagement.ui.screens.settings.SettingsSheetActions
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.SystemTransactionText
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// -----------------------------------------------------------------------------
// کامپوننت‌ها و انیمیشن‌های Skeleton Loading (Shimmer Effect)
// -----------------------------------------------------------------------------

@Composable
internal fun TransactionsSkeletonScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEdgeFade()
            .padding(horizontal = AppDimens.ScreenHorizontal),
        contentPadding = PaddingValues(
            top = topBarWithFilterClearance(),
            bottom = searchOverlayClearance()
        ),
        verticalArrangement = Arrangement.spacedBy(AppDimens.SectionSpacing)
    ) {
        // بخش ۱: هدر اسکلتون
        item {
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .height(14.dp)
                    .width(70.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .appSkeletonShimmer()
            )
        }
        items(3) {
            TransactionSkeletonRow()
        }

        // بخش ۲: هدر اسکلتون دوم
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .height(14.dp)
                    .width(90.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .appSkeletonShimmer()
            )
        }
        items(2) {
            TransactionSkeletonRow()
        }
    }
}

@Composable
internal fun TransactionSkeletonRow() {
    val rowShape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), rowShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f), rowShape)
            .clip(rowShape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // آیکون دایره‌ای
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .appSkeletonShimmer()
        )

        Spacer(modifier = Modifier.width(12.dp))

        // عنوان و دسته‌بندی
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .height(16.dp)
                    .fillMaxWidth(0.55f)
                    .clip(RoundedCornerShape(6.dp))
                    .appSkeletonShimmer()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .height(12.dp)
                    .fillMaxWidth(0.35f)
                    .clip(RoundedCornerShape(4.dp))
                    .appSkeletonShimmer()
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // مبلغ
        Box(
            modifier = Modifier
                .height(18.dp)
                .width(75.dp)
                .clip(RoundedCornerShape(6.dp))
                .appSkeletonShimmer()
        )
    }
}

// -----------------------------------------------------------------------------
// سایر کامپوننت‌های کمکی
// -----------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterBottomSheet(
    currentFilterState: FilterState,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onApply: (TimeFilter, TransactionTypeFilter, SortOrder, Long?, Long?) -> Unit
) {
    val resources = LocalResources.current
    val selectedTime = currentFilterState.timeFilter
    var selectedType by remember { mutableStateOf(currentFilterState.typeFilter) }
    var selectedSort by remember { mutableStateOf(currentFilterState.sortOrder) }
    var startDate by remember { mutableStateOf(currentFilterState.startDate) }
    var endDate by remember { mutableStateOf(currentFilterState.endDate) }

    // آیکون‌های برداری (بدون ایموجی) برای کاشی‌های فیلتر
    fun typeIcon(type: TransactionTypeFilter) = when (type) {
        TransactionTypeFilter.ALL -> Icons.Default.AllInclusive
        TransactionTypeFilter.INCOME -> Icons.Default.ArrowUpward
        TransactionTypeFilter.EXPENSE -> Icons.Default.ArrowDownward
        TransactionTypeFilter.UNCATEGORIZED -> null // از R.drawable.ic_category استفاده می‌شود (typeIconRes)
    }

    // «دسته‌بندی نشده» همان آیکونِ «مدیریت دسته‌بندی‌ها» را دارد
    fun typeIconRes(type: TransactionTypeFilter): Int? =
        if (type == TransactionTypeFilter.UNCATEGORIZED) R.drawable.ic_category else null

    fun sortIcon(sort: SortOrder) = when (sort) {
        SortOrder.NEWEST -> Icons.Default.Schedule
        SortOrder.OLDEST -> Icons.Default.History
        SortOrder.HIGHEST_AMOUNT -> Icons.AutoMirrored.Filled.TrendingUp
        SortOrder.LOWEST_AMOUNT -> Icons.AutoMirrored.Filled.TrendingDown
    }

    val typeChoices = remember(isPersian) {
        TransactionTypeFilter.values().map {
            FilterChoice(id = it.name, title = resources.getString(it.titleRes), icon = typeIcon(it), iconRes = typeIconRes(it))
        }
    }
    val sortChoices = remember(isPersian) {
        SortOrder.values().map {
            FilterChoice(id = it.name, title = resources.getString(it.titleRes), icon = sortIcon(it))
        }
    }

    val hasChanges = selectedType != TransactionTypeFilter.ALL ||
            selectedSort != SortOrder.NEWEST ||
            startDate != null || endDate != null

    SettingsFloatingSheet(onDismiss = onDismiss) {
        FilterSheetHeader(
            title = resources.getString(R.string.analytics_advanced_filter),
            subtitle = resources.getString(R.string.transactions_find_transactions_more_precisely),
            resetLabel = resources.getString(R.string.analytics_reset),
            showReset = hasChanges,
            onReset = {
                selectedType = TransactionTypeFilter.ALL
                selectedSort = SortOrder.NEWEST
                startDate = null
                endDate = null
            }
        )

        FilterSheetBody {
            SettingsSectionHeader(text = resources.getString(R.string.transactions_type))
            FilterChipGrid(
                choices = typeChoices,
                selectedId = selectedType.name,
                onSelect = { selectedType = TransactionTypeFilter.valueOf(it) }
            )

            SettingsSectionHeader(text = resources.getString(R.string.transactions_sort_by))
            FilterChipGrid(
                choices = sortChoices,
                selectedId = selectedSort.name,
                onSelect = { selectedSort = SortOrder.valueOf(it) }
            )

            FilterDateRangeGroup(
                isPersian = isPersian,
                title = resources.getString(R.string.transactions_custom_date_range),
                startMillis = startDate,
                endMillis = endDate,
                maxDate = LocalDate.now().plusYears(1),
                onRangeChange = { s, e ->
                    startDate = s
                    endDate = e
                }
            )
        }

        SettingsSheetActions(
            cancelText = resources.getString(R.string.biometric_reminder_sheet_cancel),
            applyText = resources.getString(R.string.transactions_apply),
            onCancel = onDismiss,
            onApply = {
                // بازه فقط وقتی معتبر است که هر دو سر آن انتخاب شده باشد؛ پایان تا آخرِ همان روز حساب می‌شود.
                val hasRange = startDate != null && endDate != null
                onApply(
                    selectedTime,
                    selectedType,
                    selectedSort,
                    if (hasRange) filterStartOfDay(startDate!!) else null,
                    if (hasRange) filterEndOfDay(endDate!!) else null
                )
            }
        )
    }
}

class ThousandsSeparatorVisualTransformation : VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): TransformedText {
        val originalText = text.text
        if (originalText.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

        val formattedText = StringBuilder()
        val length = originalText.length

        for (i in 0 until length) {
            formattedText.append(originalText[i])
            if ((length - 1 - i) % 3 == 0 && i != length - 1) {
                formattedText.append(",")
            }
        }

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                val commas = (offset - 1) / 3
                return (offset + commas).coerceAtMost(formattedText.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 0) return 0
                val commas = (offset - 1) / 4
                return (offset - commas).coerceAtMost(originalText.length)
            }
        }

        return TransformedText(
            androidx.compose.ui.text.AnnotatedString(formattedText.toString()),
            offsetMapping
        )
    }
}

@Composable
internal fun TransactionRow(
    transaction: TransactionEntity,
    isPersian: Boolean,
    currencyUnit: String,
    numberFormatter: NumberFormat,
    categoryTitle: String,
    categoryIcon: String,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    isTourRow: Boolean = false,
    tourReveal: Boolean? = null
) {
    val resources = LocalResources.current
    val rowShape = RoundedCornerShape(20.dp)
    val isExpense = transaction.type == "EXPENSE"
    val accent = if (isExpense) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    var isRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(tourReveal) { if (tourReveal != null) isRevealed = tourReveal }

    // Three action buttons (share / edit / delete) need a wider reveal than the old two.
    val revealOffsetDp = if (isPersian) 164.dp else (-164).dp
    val animatedOffset by animateDpAsState(
        targetValue = if (isRevealed) revealOffsetDp else 0.dp,
        label = "RevealAnimation"
    )

    val animatedAlpha by animateFloatAsState(
        targetValue = if (isRevealed) 1f else 0f,
        label = "AlphaAnimation"
    )

    // \u200E (LRM) keeps the sign on the left of the digits in both RTL and LTR layouts
    val displayedAmount = if (currencyUnit == "IRR") transaction.amount.toLong() * 10 else transaction.amount.toLong()
    val amountSign = if (isExpense) "-" else "+"

    val currencySuffix = if (currencyUnit == "IRR") (resources.getString(R.string.home_irr)) else (resources.getString(R.string.home_irt))

    Box(
        modifier = Modifier
            .then(if (isTourRow) Modifier.tourTarget(TourTarget.TX_ROW) else Modifier)
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .alpha(animatedAlpha)
                .background(Color.Transparent, rowShape)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            Row(
                modifier = if (isTourRow) Modifier.tourTarget(TourTarget.TX_ACTIONS) else Modifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        onShare()
                        isRevealed = false
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = resources.getString(R.string.success_bottom_sheet_share),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                IconButton(
                    onClick = {
                        onEdit()
                        isRevealed = false
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = resources.getString(R.string.transactions_edit),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                IconButton(
                    onClick = {
                        onDelete()
                        isRevealed = false
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = resources.getString(R.string.draft_components_delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
        }

        Row(
            modifier = Modifier
                .graphicsLayer { translationX = animatedOffset.toPx() }
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), rowShape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), rowShape)
                .clip(rowShape)
                .clickable { isRevealed = !isRevealed }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category emoji tile + small direction badge (income / expense)
            Box(modifier = Modifier.size(48.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(accent.copy(alpha = 0.12f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = categoryIcon.ifBlank { "📁" },
                        fontSize = 22.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp)
                        .background(accent, CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpense) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Title / note / category chip
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = SystemTransactionText.localizeTitle(transaction.title, isPersian).ifEmpty { categoryTitle },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!transaction.note.isNullOrBlank()) {
                    Text(
                        text = SystemTransactionText.localizeNote(transaction.note, isPersian).orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .background(accent.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = categoryTitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Amount / currency / date
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CountUpText(
                    target = displayedAmount,
                    key = "tx.${transaction.id}.$currencyUnit",
                    format = { v -> "\u200E$amountSign${numberFormatter.format(v)}" },
                    durationScale = 0.75f,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = currencySuffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.copy(alpha = 0.75f),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                TransactionMetaInfo(
                    vectorIcon = Icons.Default.CalendarToday,
                    text = DateUtils.formatTimestamp(transaction.timestamp, isPersian)
                )
            }

            IconButton(
                onClick = { isRevealed = !isRevealed },
                modifier = Modifier.minimumInteractiveComponentSize().size(24.dp)
            ) {
                Icon(
                    imageVector = if (isRevealed) Icons.Default.Close else Icons.Default.MoreVert,
                    contentDescription = resources.getString(R.string.transactions_options),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun TransactionMetaInfo(
    icon: String? = null,
    vectorIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Text(
                text = icon.ifBlank { "📁" },
                fontSize = 12.sp
            )
        } else if (vectorIcon != null) {
            Icon(
                imageVector = vectorIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun TransactionsTopBar(isPersian: Boolean) {
    val resources = LocalResources.current
    AppTitleTopBar(title = resources.getString(R.string.transactions_transaction_details))
}

internal fun getRelativeDateHeader(resources: Resources, timestamp: Long, isPersian: Boolean): String {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
    val diffDays = ChronoUnit.DAYS.between(date, today)

    if (diffDays < 0) {
        return DateUtils.formatTimestamp(timestamp, isPersian)
    }

    if (diffDays == 0L) return resources.getString(R.string.analytics_today)
    if (diffDays == 1L) return resources.getString(R.string.transactions_yesterday)

    if (diffDays in 2..6) {
        return resources.getQuantityString(R.plurals.time_days_ago, diffDays.toInt(), localizedCount(resources, diffDays.toString()))
    }

    val monthDifference = if (isPersian) {
        val (todayYear, todayMonth, _) = DateUtils.toJalali(today)
        val (dateYear, dateMonth, _) = DateUtils.toJalali(date)
        (todayYear * 12 + (todayMonth - 1)) - (dateYear * 12 + (dateMonth - 1))
    } else {
        (today.year * 12 + (today.monthValue - 1)) -
                (date.year * 12 + (date.monthValue - 1))
    }

    return when {
        monthDifference <= 0L -> {
            resources.getString(R.string.transactions_this_month)
        }

        monthDifference < 12 -> {
            if (isPersian) {
                "${toPersianDigits(monthDifference.toString())} ماه پیش"
            } else {
                if (monthDifference == 1) {
                    "1 month ago"
                } else {
                    "$monthDifference months ago"
                }
            }
        }

        else -> {
            val years = monthDifference / 12L
            resources.getQuantityString(R.plurals.time_years_ago, years.toInt(), localizedCount(resources, years.toString()))
        }
    }
}

internal fun toPersianDigits(value: String): String {
    val latin = "0123456789"
    val persian = "۰۱۲۳۴۵۶۷۸۹"
    return buildString(value.length) {
        value.forEach { char ->
            val index = latin.indexOf(char)
            append(if (index >= 0) persian[index] else char)
        }
    }
}

/** متن شیت موفقیتِ ویرایش تراکنش. */
internal fun transactionUpdatedContent(
    title: String,
    amountToman: Long,
    currencyUnit: String,
    isPersian: Boolean
): SuccessSheetContent {
    val amount = formatSuccessAmountFromToman(amountToman, currencyUnit, isPersian)
    return if (isPersian) {
        SuccessSheetContent(
            title = "تغییرات ذخیره شد",
            message = "تراکنش «$title» با مبلغ $amount با موفقیت به‌روزرسانی شد.",
            hint = "موجودی و گزارش‌های شما به‌روز است."
        )
    } else {
        SuccessSheetContent(
            title = "Changes saved",
            message = "Your transaction “$title” of $amount was updated successfully.",
            hint = "Your balance and reports are up to date."
        )
    }
}

internal fun localizedCount(resources: Resources, number: String): String =
    if (resources.configuration.locales[0].language == "fa") toPersianDigits(number) else number
