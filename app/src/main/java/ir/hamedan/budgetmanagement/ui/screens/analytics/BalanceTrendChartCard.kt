package ir.hamedan.budgetmanagement.ui.screens.analytics

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R






import ir.hamedan.budgetmanagement.ui.components.CountUpText
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.ui.screens.transactions.TimeFilter
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.StringMapper
import ir.hamedan.budgetmanagement.utils.SystemTransactionText
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun BalanceTrendChartCard(
    isPersian: Boolean,
    dataPoints: List<Float>,
    hasEnoughData: Boolean,
    selectedFilter: TimeFilter,
    currentTimeIndex: Int,
    isCustomRange: Boolean = false,
    isBucketSelected: Boolean = false
) {
    val resources = LocalResources.current
    val cardShape = RoundedCornerShape(24.dp)
    val lineColor = MaterialTheme.colorScheme.primary
    val averageColor = MaterialTheme.colorScheme.tertiary
    val isScrollable = hasEnoughData && dataPoints.size > 7
    val pointSpacing = 44.dp
    val chartWidth = if (isScrollable) pointSpacing * dataPoints.size.coerceAtLeast(1) else null
    val scrollState = rememberScrollState()
    val density = LocalDensity.current

    val subtitle = if (isCustomRange) {
        resources.getString(R.string.analytics_balance_trend_for_the_selected)
    } else when (selectedFilter) {
        TimeFilter.DAILY -> resources.getString(R.string.analytics_balance_trend_from_first_transaction)
        TimeFilter.WEEKLY -> resources.getString(R.string.analytics_balance_trend_for_5_periods)
        TimeFilter.MONTHLY -> resources.getString(R.string.analytics_month_by_month_balance_trend)
        TimeFilter.ALL -> resources.getString(R.string.analytics_balance_trend_per_transaction)
    }

    val defaultInsufficientTitle = resources.getString(R.string.analytics_not_enough_data_for_trend)
    val selectedBucketMode = isBucketSelected || isCustomRange
    val insufficientTitle = if (selectedBucketMode) {
        resources.getString(R.string.analytics_not_enough_transactions)
    } else defaultInsufficientTitle
    val insufficientMessage = if (selectedBucketMode) {
        val isDaySelection = selectedFilter == TimeFilter.DAILY && !isCustomRange
        val fa = if (isDaySelection) "باید تراکنش‌های این روز بیشتر از یکی باشند تا نمودار روند نمایش داده شود."
        else "باید تراکنش‌های این بازه بیشتر از یکی باشند تا نمودار روند نمایش داده شود."
        val en = if (isDaySelection) "This day needs more than one transaction for the trend chart to be shown."
        else "This period needs more than one transaction for the trend chart to be shown."
        if (isPersian) fa else en
    } else when (selectedFilter) {
        TimeFilter.MONTHLY -> resources.getString(R.string.analytics_monthly_trend_requires_transactions_in)
        TimeFilter.ALL -> resources.getString(R.string.analytics_at_least_two_transactions_are)
        TimeFilter.DAILY -> resources.getString(R.string.analytics_daily_trend_needs_transactions_on)
        else -> resources.getString(R.string.analytics_add_more_transactions_across_different)
    }

    LaunchedEffect(currentTimeIndex, dataPoints.size, selectedFilter, hasEnoughData) {
        if (hasEnoughData && isScrollable && currentTimeIndex in dataPoints.indices) {
            val spacingPx = with(density) { pointSpacing.toPx() }
            val targetScroll = ((currentTimeIndex * spacingPx) - spacingPx * 2)
                .coerceAtLeast(0f)
                .toInt()
            scrollState.animateScrollTo(
                value = targetScroll,
                animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), cardShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), cardShape)
            .clip(cardShape)
            .padding(20.dp)
    ) {
        Column {
            Text(
                text = resources.getString(R.string.analytics_balance_trend),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (!hasEnoughData) {
                TrendInsufficientDataView(
                    isPersian = isPersian,
                    title = insufficientTitle,
                    message = insufficientMessage
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_amount_2),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .rotate(-90f)
                            .padding(end = 4.dp)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            if (isScrollable) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .horizontalScroll(scrollState)
                                    ) {
                                        TrendLineCanvas(
                                            dataPoints = dataPoints,
                                            lineColor = lineColor,
                                            averageColor = averageColor,
                                            modifier = Modifier
                                                .width(chartWidth!!)
                                                .fillMaxHeight()
                                        )
                                    }
                                }
                            } else {
                                TrendLineCanvas(
                                    dataPoints = dataPoints,
                                    lineColor = lineColor,
                                    averageColor = averageColor,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Text(
                            text = resources.getString(R.string.analytics_time),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(top = 6.dp)
                        )
                    }
                }

                if (dataPoints.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Canvas(modifier = Modifier.size(20.dp, 2.dp)) {
                            drawLine(
                                color = averageColor.copy(alpha = 0.85f),
                                start = Offset(0f, size.height / 2),
                                end = Offset(size.width, size.height / 2),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            )
                        }
                        Text(
                            text = resources.getString(R.string.analytics_average),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrendInsufficientDataView(
    isPersian: Boolean,
    title: String,
    message: String
) {
    val contentShape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f), contentShape)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), contentShape)
            .clip(contentShape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ShowChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = MaterialTheme.typography.bodySmall.lineHeight * 1.3f
            )
        }
    }
}

@Composable
internal fun TrendLineCanvas(
    dataPoints: List<Float>,
    lineColor: Color,
    averageColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (dataPoints.isEmpty()) return@Canvas

        val horizontalInset = 8.dp.toPx()
        val verticalInset = 10.dp.toPx()
        val chartWidth = (size.width - horizontalInset * 2).coerceAtLeast(1f)
        val chartHeight = (size.height - verticalInset * 2).coerceAtLeast(1f)

        val rawMax = dataPoints.maxOrNull() ?: 0f
        val rawMin = dataPoints.minOrNull() ?: 0f
        val range = (rawMax - rawMin).let { if (it <= 0f) kotlin.math.abs(rawMax).coerceAtLeast(1f) else it }
        val padding = range * 0.15f
        val maxVal = rawMax + padding
        val minVal = rawMin - padding

        val distanceX = if (dataPoints.size > 1) chartWidth / (dataPoints.size - 1) else chartWidth

        val average = dataPoints.average().toFloat()
        val avgNormalizedY = if (maxVal != minVal) {
            (average - minVal) / (maxVal - minVal)
        } else {
            0.5f
        }
        val avgY = verticalInset + chartHeight - (avgNormalizedY * chartHeight)

        val dashPathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        drawLine(
            color = averageColor.copy(alpha = 0.85f),
            start = Offset(horizontalInset, avgY),
            end = Offset(horizontalInset + chartWidth, avgY),
            strokeWidth = 2.dp.toPx(),
            pathEffect = dashPathEffect
        )

        val strokePath = Path()
        val fillPath = Path()
        val chartBottom = verticalInset + chartHeight

        dataPoints.forEachIndexed { index, value ->
            val x = horizontalInset + index * distanceX
            val normalizedY = if (maxVal != minVal) {
                (value - minVal) / (maxVal - minVal)
            } else {
                0.5f
            }
            val y = chartBottom - (normalizedY * chartHeight)

            if (index == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, chartBottom)
                fillPath.lineTo(x, y)
            } else {
                val prevX = horizontalInset + (index - 1) * distanceX
                val prevNormalizedY = if (maxVal != minVal) {
                    (dataPoints[index - 1] - minVal) / (maxVal - minVal)
                } else {
                    0.5f
                }
                val prevY = chartBottom - (prevNormalizedY * chartHeight)

                val controlX1 = prevX + distanceX / 2f
                val controlX2 = x - distanceX / 2f

                strokePath.cubicTo(controlX1, prevY, controlX2, y, x, y)
                fillPath.cubicTo(controlX1, prevY, controlX2, y, x, y)
            }

            if (index == dataPoints.size - 1) {
                fillPath.lineTo(x, chartBottom)
                fillPath.close()
            }
        }

        clipRect(
            left = horizontalInset - 2.dp.toPx(),
            top = verticalInset - 2.dp.toPx(),
            right = horizontalInset + chartWidth + 2.dp.toPx(),
            bottom = chartBottom + 2.dp.toPx()
        ) {
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.35f),
                        lineColor.copy(alpha = 0.0f)
                    ),
                    startY = verticalInset,
                    endY = chartBottom
                )
            )

            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx())
            )

            dataPoints.forEachIndexed { index, value ->
                val x = horizontalInset + index * distanceX
                val normalizedY = if (maxVal != minVal) {
                    (value - minVal) / (maxVal - minVal)
                } else {
                    0.5f
                }
                val y = chartBottom - (normalizedY * chartHeight)

                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(x, y))
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(x, y))
            }
        }
    }
}

@Composable
internal fun ExpenseCategoryPieChartCard(
    isPersian: Boolean,
    categories: List<CategoryExpenseModel>,
    totalExpense: Double,
    currencyUnit: String
) {
    val resources = LocalResources.current
    val cardShape = RoundedCornerShape(24.dp)
    val numberFormatter = remember(isPersian) {
        NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US)
    }

    val displayTotal = if (currencyUnit == "IRR") (totalExpense * 10).toLong() else totalExpense.toLong()
    val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.xlsx_exporter_toman))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), cardShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), cardShape)
            .clip(cardShape)
            .padding(20.dp)
    ) {
        Column {
            Text(
                text = resources.getString(R.string.analytics_expenses_breakdown),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = resources.getString(R.string.analytics_expense_share_by_category),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (categories.isEmpty()) {
                Text(
                    text = resources.getString(R.string.analytics_no_expense_data_for_this),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier.size(130.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            var startAngle = -90f
                            val strokeWidth = 20.dp.toPx()

                            categories.forEach { category ->
                                val sweepAngle = if (totalExpense > 0) (category.totalAmount.toFloat() / totalExpense.toFloat()) * 360f else 0f

                                drawArc(
                                    color = category.color,
                                    startAngle = startAngle,
                                    sweepAngle = sweepAngle,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth)
                                )
                                startAngle += sweepAngle
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = resources.getString(R.string.analytics_total),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CountUpText(
                                target = displayTotal,
                                key = "analytics.donutTotal.$currencyUnit",
                                format = { numberFormatter.format(it) },
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = currencyText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { category ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(category.color, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = StringMapper.getCategoryName(category.categoryName, isPersian),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Text(
                                    text = "${category.percentage.toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TopExpensesCard(
    isPersian: Boolean,
    topExpenses: List<TransactionEntity>,
    currencyUnit: String
) {
    val resources = LocalResources.current
    val cardShape = RoundedCornerShape(24.dp)
    val numberFormatter = remember(isPersian) {
        NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US)
    }
    val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.xlsx_exporter_toman))

    val recommendation = when {
        topExpenses.isEmpty() -> {
            resources.getString(R.string.analytics_no_expense_currently_stands_out)
        }

        topExpenses.size == 1 -> {
            val title = SystemTransactionText.localizeTitle(topExpenses.first().title, isPersian)
                .takeIf { it.isNotBlank() }
                ?: StringMapper.getCategoryName(topExpenses.first().categoryId, isPersian)
            resources.getString(R.string.analytics_your_largest_expense_was_before, title)
        }

        else -> {
            resources.getString(R.string.analytics_these_expenses_account_for_the)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), cardShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), cardShape)
            .clip(cardShape)
            .padding(20.dp)
    ) {
        Column {
            Text(
                text = resources.getString(R.string.analytics_top_expenses),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = recommendation,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (topExpenses.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    topExpenses.forEach { item ->
                        val displayAmount = if (currencyUnit == "IRR") item.amount * 10L else item.amount

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = SystemTransactionText.localizeTitle(item.title, isPersian)
                                            .takeIf { it.isNotBlank() }
                                            ?.let { localizeInsightCategories(resources, it, isPersian) }
                                            ?: StringMapper.getCategoryName(item.categoryId, isPersian),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = DateUtils.formatTimestamp(item.timestamp, isPersian),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                CountUpText(
                                    target = displayAmount.toLong(),
                                    key = "analytics.item.${item.id}.$currencyUnit",
                                    format = { "${numberFormatter.format(it)} $currencyText" },
                                    durationScale = 0.8f,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
