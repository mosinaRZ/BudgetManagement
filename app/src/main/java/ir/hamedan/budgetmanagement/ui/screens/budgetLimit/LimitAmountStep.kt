package ir.hamedan.budgetmanagement.ui.screens.budgetLimit

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.data.local.models.BudgetLimitEntity
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.ui.components.SwipeToConfirmButton
import ir.hamedan.budgetmanagement.ui.components.WheelDatePickerDialog
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmount
import ir.hamedan.budgetmanagement.ui.screens.add.AmountHero
import ir.hamedan.budgetmanagement.ui.screens.add.MAX_AMOUNT_DIGITS
import ir.hamedan.budgetmanagement.ui.screens.add.NumericKeypad
import ir.hamedan.budgetmanagement.ui.screens.add.PrimaryActionButton
import ir.hamedan.budgetmanagement.ui.screens.add.addToAmount
import ir.hamedan.budgetmanagement.ui.screens.add.amountInWords
import ir.hamedan.budgetmanagement.ui.screens.add.appendDigits
import ir.hamedan.budgetmanagement.ui.screens.add.formatNumber
import ir.hamedan.budgetmanagement.utils.StringMapper
import java.time.LocalDate

// -----------------------------------------------------------------------------
// مرحله ۲: سقف مبلغ
// -----------------------------------------------------------------------------

@Composable
internal fun LimitAmountStep(
    amount: String,
    category: CategoryEntity?,
    recentSpendDisplay: Long,
    accent: Color,
    onAccent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    onAmountChange: (String) -> Unit,
    onChangeCategory: () -> Unit,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    // در ریال، میانبرها ده برابر می‌شوند تا همان ارزش را داشته باشند.
    val unitFactor = if (currencyUnit == MoneyContract.DISPLAY_RIAL) 10L else 1L
    val quickDeltas = remember(unitFactor) { listOf(100_000L, 500_000L, 1_000_000L).map { it * unitFactor } }
    val suggestion = remember(recentSpendDisplay) { roundUpNice(recentSpendDisplay) }
    val amountValue = amount.toLongOrNull() ?: 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Text(
            text = resources.getString(R.string.budget_limit_editor_what_s_your_spending_cap),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface
        )
        Spacer(Modifier.height(10.dp))

        if (category != null) {
            // دسته‌ی انتخاب‌شده؛ لمسش به مرحله‌ی دسته برمی‌گردد.
            val shape = RoundedCornerShape(16.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(shape)
                    .background(accent.copy(alpha = 0.10f))
                    .border(1.dp, accent.copy(alpha = 0.25f), shape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = resources.getString(R.string.budget_limit_editor_change_category),
                        onClick = onChangeCategory
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(text = category.iconEmoji, fontSize = 18.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = StringMapper.getCategoryName(category.title, isPersian),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            AmountHero(amount = amount, accent = accent, currencyUnit = currencyUnit, isPersian = isPersian)
        }

        if (suggestion > 0L) {
            SuggestionPill(
                text = resources.getString(R.string.budget_limit_editor_last_30_days_in_this, formatSuccessAmount(recentSpendDisplay, currencyUnit, false), formatSuccessAmount(recentSpendDisplay, currencyUnit, true)),
                actionLabel = resources.getString(R.string.budget_limit_editor_use),
                accent = accent,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (suggestion.toString().length <= MAX_AMOUNT_DIGITS) onAmountChange(suggestion.toString())
                }
            )
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickDeltas.forEach { delta ->
                val chipShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(chipShape)
                        .background(accent.copy(alpha = 0.10f))
                        .border(1.dp, accent.copy(alpha = 0.25f), chipShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAmountChange(addToAmount(amount, delta))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+" + formatNumber(delta, isPersian),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        NumericKeypad(
            isPersian = isPersian,
            onDigits = { digits -> onAmountChange(appendDigits(amount, digits)) },
            onBackspace = { onAmountChange(amount.dropLast(1)) },
            onClear = { onAmountChange("") }
        )

        Spacer(Modifier.height(12.dp))

        PrimaryActionButton(
            text = resources.getString(R.string.add_transaction_continue),
            enabled = amountValue > 0L,
            accent = accent,
            onAccent = onAccent,
            onClick = onContinue
        )
        Spacer(Modifier.height(16.dp))
    }
}

/** پیشنهاد کوچک و لمس‌پذیر بالای کیبورد؛ کل ردیف کلیک می‌شود، نه فقط برچسب. */
@Composable
internal fun SuggestionPill(text: String, actionLabel: String, accent: Color, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.2f), shape)
            .clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(text = "💡", fontSize = 16.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

// -----------------------------------------------------------------------------
// مرحله ۳: بازه‌ی زمانی
// -----------------------------------------------------------------------------

@Composable
internal fun LimitPeriodStep(
    form: LimitFormState,
    presets: List<PeriodPreset>,
    today: Long,
    conflict: BudgetLimitEntity?,
    categoryName: String,
    accent: Color,
    onAccent: Color,
    isPersian: Boolean,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme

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
            Text(
                text = resources.getString(R.string.budget_limit_editor_for_which_period),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = resources.getString(R.string.budget_limit_editor_only_spending_inside_this_period),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            PeriodEditor(
                startDay = form.startDay,
                endDay = form.endDay,
                minStartDay = today,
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
        }

        Spacer(Modifier.height(8.dp))

        PrimaryActionButton(
            text = resources.getString(R.string.add_transaction_continue),
            enabled = form.isPeriodValid && conflict == null,
            accent = accent,
            onAccent = onAccent,
            onClick = onContinue
        )
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * ویرایشگر بازه: میانبرها + تاریخ شروع و پایان + مدت + هشدار هم‌پوشانی.
 * در صفحه‌ی ثبت و صفحه‌ی ویرایش یکسان استفاده می‌شود.
 */
@Composable
internal fun PeriodEditor(
    startDay: Long,
    endDay: Long,
    minStartDay: Long,
    presets: List<PeriodPreset>,
    accent: Color,
    isPersian: Boolean,
    conflict: BudgetLimitEntity?,
    conflictCategoryName: String,
    onPreset: (PeriodPreset) -> Unit,
    onStartChange: (Long) -> Unit,
    onEndChange: (Long) -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    // ۰ = انتخاب تاریخ شروع، ۱ = تاریخ پایان؛ null = بسته.
    var picker by remember { mutableStateOf<Int?>(null) }
    val days = (endDay - startDay + 1L).coerceAtLeast(0L).toInt()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        presets.chunked(2).forEach { rowPresets ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowPresets.forEach { preset ->
                    LimitChip(
                        label = resources.getString(preset.labelRes),
                        selected = preset.startDay == startDay && preset.endDay == endDay,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = { onPreset(preset) }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            DateCard(
                label = resources.getString(R.string.budget_limit_editor_from),
                value = dayLabel(startDay, isPersian),
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { picker = 0 }
            )
            DateCard(
                label = resources.getString(R.string.budget_limit_editor_to),
                value = dayLabel(endDay, isPersian),
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = { picker = 1 }
            )
        }

        Text(
            text = resources.getString(R.string.budget_limit_editor_duration, daysText(days, false), daysText(days, true)),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (conflict != null) {
            InfoBanner(
                text = resources.getString(R.string.budget_limit_editor_already_has_a_limit_from, conflictCategoryName, dayLabel(millisToDay(conflict.startDate), false), dayLabel(millisToDay(conflict.endDate), false), dayLabel(millisToDay(conflict.startDate), true), dayLabel(millisToDay(conflict.endDate), true)),
                color = scheme.error,
                showWarningIcon = true
            )
        }
    }

    when (picker) {
        0 -> WheelDatePickerDialog(
            isPersian = isPersian,
            title = resources.getString(R.string.budget_limit_editor_start_date),
            initialMillis = dayToMillis(startDay),
            minDate = LocalDate.ofEpochDay(minOf(minStartDay, startDay)),
            onConfirm = { millis ->
                onStartChange(millisToDay(millis))
                picker = null
            },
            onDismiss = { picker = null }
        )

        1 -> WheelDatePickerDialog(
            isPersian = isPersian,
            title = resources.getString(R.string.budget_limit_editor_end_date),
            initialMillis = dayToMillis(endDay),
            minDate = LocalDate.ofEpochDay(startDay),
            onConfirm = { millis ->
                onEndChange(millisToDay(millis))
                picker = null
            },
            onDismiss = { picker = null }
        )
    }
}

@Composable
internal fun LimitChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else scheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else scheme.outline.copy(alpha = 0.15f),
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DateCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(scheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, scheme.outline.copy(alpha = 0.15f), shape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CalendarToday,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/** نوار اطلاعات/هشدار کوچک؛ با [showWarningIcon] برای خطا و هم‌پوشانی. */
@Composable
internal fun InfoBanner(text: String, color: Color, showWarningIcon: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.30f), shape)
            .padding(12.dp)
    ) {
        if (showWarningIcon) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

// -----------------------------------------------------------------------------
// مرحله ۴: مرور و ثبت
// -----------------------------------------------------------------------------

@Composable
internal fun LimitReviewStep(
    form: LimitFormState,
    category: CategoryEntity?,
    periodSpentToman: Long,
    accent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    canSave: Boolean,
    resetKey: Int,
    onEditAmount: () -> Unit,
    onEditCategory: () -> Unit,
    onEditPeriod: () -> Unit,
    onConfirm: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val categoryName = category?.let { StringMapper.getCategoryName(it.title, isPersian) }.orEmpty()
    val words = amountInWords(form.amountValue, currencyUnit, isPersian)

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
            Text(
                text = resources.getString(R.string.add_transaction_look_good),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Spacer(Modifier.height(16.dp))

            // کارت خلاصه؛ لمس آن به ویرایش مبلغ می‌رود.
            val cardShape = RoundedCornerShape(24.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(accent.copy(alpha = 0.10f))
                    .border(1.dp, accent.copy(alpha = 0.25f), cardShape)
                    .clickable(onClick = onEditAmount)
                    .padding(vertical = 24.dp, horizontal = 16.dp)
            ) {
                Text(
                    text = resources.getString(R.string.budget_limit_editor_spending_cap),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = formatSuccessAmount(form.amountValue, currencyUnit, isPersian),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    textAlign = TextAlign.Center
                )
                if (words.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = words,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LimitReviewRow(
                label = resources.getString(R.string.add_transaction_category),
                value = categoryName,
                leading = category?.iconEmoji,
                onClick = onEditCategory
            )
            LimitReviewRow(
                label = resources.getString(R.string.budget_limit_editor_period),
                value = "${dayLabel(form.startDay, isPersian)}  ${resources.getString(R.string.budget_limit_editor_text)}  ${dayLabel(form.endDay, isPersian)}",
                onClick = onEditPeriod
            )
            LimitInsightRows(
                days = form.dayCount,
                capDisplay = form.amountValue,
                periodSpentToman = periodSpentToman,
                currencyUnit = currencyUnit,
                isPersian = isPersian
            )
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(12.dp))

        SwipeToConfirmButton(
            text = resources.getString(R.string.budget_limit_editor_swipe_to_set_the_limit),
            isPersian = isPersian,
            resetTrigger = resetKey,
            onConfirm = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            enabled = canSave,
            accentColor = accent
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun LimitReviewRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    leading: String? = null,
    valueColor: Color = Color.Unspecified
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.width(88.dp)
            )
            if (leading != null) {
                Text(text = leading, fontSize = 20.sp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (valueColor == Color.Unspecified) scheme.onSurface else valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
    }
}
