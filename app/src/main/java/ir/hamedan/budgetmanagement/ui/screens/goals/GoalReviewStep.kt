package ir.hamedan.budgetmanagement.ui.screens.goals

import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.ui.components.SwipeToConfirmButton
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmount
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.screens.add.NumericKeypad
import ir.hamedan.budgetmanagement.ui.screens.add.PrimaryActionButton
import ir.hamedan.budgetmanagement.ui.screens.add.addToAmount
import ir.hamedan.budgetmanagement.ui.screens.add.amountInWords
import ir.hamedan.budgetmanagement.ui.screens.add.appendDigits
import ir.hamedan.budgetmanagement.ui.screens.add.formatNumber
import ir.hamedan.budgetmanagement.ui.screens.add.unitLabel
import ir.hamedan.budgetmanagement.utils.DueDay
import kotlin.math.ceil

// -----------------------------------------------------------------------------
// مرحله ۲: آیکون روی کره‌ی سه‌بعدی
// -----------------------------------------------------------------------------

@Composable
internal fun GoalIconStep(
    form: GoalFormState,
    options: List<GoalIconOption>,
    accent: Color,
    onAccent: Color,
    isPersian: Boolean,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var showError by remember { mutableStateOf(false) }
    val current = options.firstOrNull { sameEmoji(it.emoji, form.icon) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Text(
            text = resources.getString(R.string.goal_editor_pick_an_icon_for_your),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = resources.getString(R.string.goal_editor_spin_the_sphere_in_any),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            GoalIconSphere(
                options = options,
                selected = form.icon.ifBlank { null },
                onSelect = { emoji ->
                    form.icon = emoji
                    form.iconManual = true
                    showError = false
                },
                accent = accent,
                isPersian = isPersian,
                modifier = Modifier.fillMaxSize()
            )
        }

        // وضعیت انتخاب: نام آیکون، نشان «پیشنهادی» یا راهنما
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                showError && current == null -> Text(
                    text = resources.getString(R.string.category_editor_pick_an_icon_2),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.error
                )

                current != null -> {
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .background(accent.copy(alpha = 0.12f))
                            .border(1.dp, accent.copy(alpha = 0.3f), shape)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = current.emoji, fontSize = 18.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = current.label(resources),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        if (!form.iconManual) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = resources.getString(R.string.goal_editor_suggested_from_title),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> Text(
                    text = resources.getString(R.string.goal_editor_no_icon_selected_yet),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant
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
                if (!form.hasIcon) {
                    showError = true
                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                } else {
                    onContinue()
                }
            }
        )
        Spacer(Modifier.height(16.dp))
    }
}

// -----------------------------------------------------------------------------
// مرحله ۳: مبلغ هدف و واریز ماهانه
// -----------------------------------------------------------------------------

@Composable
internal fun GoalAmountStep(
    form: GoalFormState,
    original: SavingGoalEntity?,
    accent: Color,
    onAccent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var showTargetError by remember { mutableStateOf(false) }
    val isTarget = form.field == FIELD_TARGET
    val rawValue = if (isTarget) form.target else form.monthly

    // در ریال، میانبرها ده برابر می‌شوند تا همان ارزش را داشته باشند.
    val unitFactor = if (currencyUnit == "IRR") 10L else 1L
    val quickDeltas = remember(isTarget, unitFactor) {
        (if (isTarget) listOf(1_000_000L, 10_000_000L, 100_000_000L) else listOf(100_000L, 500_000L, 1_000_000L))
            .map { it * unitFactor }
    }

    fun setRaw(value: String) {
        if (isTarget) form.target = value else form.monthly = value
        if (form.targetValue > 0L) showTargetError = false
    }

    // برآورد زمان رسیدن به هدف؛ در ویرایش، موجودی فعلیِ قلک از مبلغ باقی‌مانده کم می‌شود.
    val ownedDisplay = original?.let { it.currentAmount * unitFactor } ?: 0L
    val remaining = form.targetValue - ownedDisplay
    val months = if (form.monthlyValue > 0L && remaining > 0L) {
        ceil(remaining.toDouble() / form.monthlyValue.toDouble()).toInt()
    } else {
        0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        GoalFieldToggle(
            field = form.field,
            isPersian = isPersian,
            onSelect = { field ->
                if (field != form.field) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    form.field = field
                }
            }
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = if (isTarget) {
                resources.getString(R.string.goal_editor_how_much_do_you_need)
            } else {
                resources.getString(R.string.goal_editor_how_much_per_month_optional)
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            GoalAmountHero(
                raw = rawValue,
                accent = accent,
                currencyUnit = currencyUnit,
                isPersian = isPersian,
                note = when {
                    showTargetError -> resources.getString(R.string.goal_editor_enter_the_target_amount_first)
                    !isTarget && months > 0 -> estimateText(resources, months, isPersian) + "\n" +
                        resources.getString(R.string.goal_schedule_next_step_hint)
                    !isTarget -> resources.getString(R.string.goal_editor_this_amount_moves_from_your) + "\n" +
                        resources.getString(R.string.goal_schedule_next_step_hint)

                    else -> null
                },
                noteIsError = showTargetError
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickDeltas.forEach { delta ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.10f))
                        .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            setRaw(addToAmount(rawValue, delta))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+" + formatNumber(delta, isPersian),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        NumericKeypad(
            isPersian = isPersian,
            onDigits = { digits -> setRaw(appendDigits(rawValue, digits)) },
            onBackspace = { setRaw(rawValue.dropLast(1)) },
            onClear = { setRaw("") }
        )

        Spacer(Modifier.height(12.dp))

        PrimaryActionButton(
            text = resources.getString(R.string.add_transaction_continue),
            enabled = true,
            accent = accent,
            onAccent = onAccent,
            onClick = {
                when {
                    form.targetValue <= 0L || (currencyUnit == "IRR" && form.targetValue < 10L) -> {
                        // مبلغ هدف اجباری است؛ اگر روی تب ماهانه هستیم برمی‌گردیم به هدف.
                        showTargetError = true
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        form.field = FIELD_TARGET
                    }

                    isTarget && !form.returnToReview -> {
                        // بعد از هدف، یک‌بار هم واریز ماهانه را نشان بده؛ خالی گذاشتنش مجاز است.
                        form.field = FIELD_MONTHLY
                    }

                    else -> onContinue()
                }
            }
        )
        Spacer(Modifier.height(16.dp))
    }
}

internal fun estimateText(resources: Resources, months: Int, isPersian: Boolean): String {
    fun n(v: Int) = if (isPersian) TransactionShareFormatter.toPersianDigits(v.toString()) else v.toString()
    val years = months / 12
    val rest = months % 12
    return when {
        months > 1200 -> resources.getString(R.string.goal_editor_at_this_pace_the_goal)
        years == 0 -> resources.getString(R.string.goal_editor_about_months_to_reach_your, n(months))
        rest == 0 -> resources.getString(R.string.goal_editor_about_years_to_reach_your, n(years))
        else -> resources.getString(R.string.goal_editor_about_years_and_months_to, n(years), n(rest))
    }
}

/** دو بخش «مبلغ هدف | واریز ماهانه»؛ هم‌سبک سوییچ هزینه/درآمد در ثبت تراکنش. */
@Composable
internal fun GoalFieldToggle(field: Int, isPersian: Boolean, onSelect: (Int) -> Unit) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, scheme.outline.copy(alpha = 0.15f), shape)
            .padding(4.dp)
    ) {
        FieldSegment(
            label = resources.getString(R.string.goal_editor_target),
            selected = field == FIELD_TARGET,
            onClick = { onSelect(FIELD_TARGET) },
            modifier = Modifier.weight(1f)
        )
        FieldSegment(
            label = resources.getString(R.string.goal_editor_monthly),
            selected = field == FIELD_MONTHLY,
            onClick = { onSelect(FIELD_MONTHLY) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun FieldSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = tween(250),
        label = "fieldSegmentBg"
    )
    val content by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = tween(250),
        label = "fieldSegmentFg"
    )
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = content, fontWeight = FontWeight.Bold)
    }
}

/** عدد بزرگ مبلغ، واحد، مبلغ به حروف و یک یادداشت اختیاری زیر آن. */
@Composable
internal fun GoalAmountHero(
    raw: String,
    accent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    note: String?,
    noteIsError: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val value = raw.toLongOrNull() ?: 0L
    val isEmpty = raw.isEmpty()
    val display = formatNumber(value, isPersian)
    // اندازه‌ی فونت با طول عدد کم می‌شود تا ۱۲ رقم هم در یک خط جا شود.
    val fontSize = when {
        display.length <= 8 -> 56.sp
        display.length <= 11 -> 46.sp
        display.length <= 14 -> 38.sp
        else -> 32.sp
    }

    val pop = remember { Animatable(1f) }
    LaunchedEffect(raw) {
        if (raw.isNotEmpty()) {
            pop.snapTo(1.05f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    val words = amountInWords(value, currencyUnit, isPersian)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = display,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = if (isEmpty) scheme.onSurface.copy(alpha = 0.25f) else accent,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = unitLabel(currencyUnit, isPersian),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
        AnimatedVisibility(
            visible = words.isNotEmpty(),
            enter = fadeIn(tween(200)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(120)) + slideOutVertically { it / 2 }
        ) {
            Text(
                text = words,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .padding(horizontal = 8.dp)
            )
        }
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.labelLarge,
                color = if (noteIsError) scheme.error else accent,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .padding(horizontal = 16.dp)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// مرحله ۴: مرور و ثبت
// -----------------------------------------------------------------------------

@Composable
internal fun GoalReviewStep(
    form: GoalFormState,
    original: SavingGoalEntity?,
    accent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    isEdit: Boolean,
    canSave: Boolean,
    onEditTitle: () -> Unit,
    onEditIcon: () -> Unit,
    onEditTarget: () -> Unit,
    onEditMonthly: () -> Unit,
    keepsLegacySchedule: Boolean,
    onEditSchedule: () -> Unit,
    onConfirm: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val words = amountInWords(form.targetValue, currencyUnit, isPersian)
    val iconLabel = GOAL_ICON_OPTIONS.firstOrNull { sameEmoji(it.emoji, form.icon) }?.label(resources).orEmpty()
    val unitFactor = if (currencyUnit == "IRR") 10L else 1L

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
                text = if (isEdit) {
                    resources.getString(R.string.goal_editor_edit_goal)
                } else {
                    resources.getString(R.string.add_transaction_look_good)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Spacer(Modifier.height(16.dp))

            // کارت خلاصه؛ لمس آن به ویرایش مبلغ هدف می‌رود.
            val cardShape = RoundedCornerShape(24.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(accent.copy(alpha = 0.10f))
                    .border(1.dp, accent.copy(alpha = 0.25f), cardShape)
                    .clickable(onClick = onEditTarget)
                    .padding(vertical = 22.dp, horizontal = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = form.icon, fontSize = 32.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = form.title.trim(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = formatSuccessAmount(form.targetValue, currencyUnit, isPersian),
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

            GoalReviewRow(
                label = resources.getString(R.string.add_transaction_title),
                value = form.title.trim(),
                onClick = onEditTitle
            )
            GoalReviewRow(
                label = resources.getString(R.string.category_editor_icon),
                value = iconLabel,
                leading = form.icon,
                onClick = onEditIcon
            )
            GoalReviewRow(
                label = resources.getString(R.string.goal_editor_target),
                value = formatSuccessAmount(form.targetValue, currencyUnit, isPersian),
                onClick = onEditTarget
            )
            GoalReviewRow(
                label = resources.getString(R.string.goal_editor_monthly),
                value = if (form.monthlyValue > 0L) {
                    formatSuccessAmount(form.monthlyValue, currencyUnit, isPersian)
                } else {
                    resources.getString(R.string.goal_editor_none)
                },
                dimmed = form.monthlyValue <= 0L,
                onClick = onEditMonthly
            )
            if (original != null) {
                GoalReviewRow(
                    label = resources.getString(R.string.goal_editor_saved_so_far),
                    value = formatSuccessAmount(original.currentAmount * unitFactor, currencyUnit, isPersian),
                    dimmed = true,
                    onClick = null
                )
            }

            if (form.monthlyValue > 0L) {
                // Day and time of the automatic deposit; tapping the row changes them.
                val day = if (DueDay.isValid(form.depositDay)) form.depositDay else todayDepositDay(isPersian)
                GoalReviewRow(
                    label = resources.getString(R.string.goal_schedule_row),
                    value = if (keepsLegacySchedule && original != null) {
                        resources.getString(
                            R.string.goal_schedule_legacy,
                            localDigits(creationDate(original).dayOfMonth.toString(), isPersian)
                        )
                    } else {
                        resources.getString(
                            if (DueDay.isJalali(day)) R.string.goal_schedule_summary_jalali
                            else R.string.goal_schedule_summary_gregorian,
                            localDigits(DueDay.dayOf(day).toString(), isPersian),
                            formatDepositTime(form.depositMinute, isPersian)
                        )
                    },
                    onClick = onEditSchedule
                )
                if (!keepsLegacySchedule) {
                    previewDeposit(original, day, form.depositMinute)?.let { first ->
                        Text(
                            text = resources.getString(
                                R.string.goal_schedule_first_deposit,
                                formatScheduleDate(first, isPersian),
                                formatDepositTime(form.depositMinute, isPersian)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.secondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(12.dp))

        SwipeToConfirmButton(
            text = if (isEdit) {
                resources.getString(R.string.budget_limit_editor_swipe_to_save)
            } else {
                resources.getString(R.string.goal_editor_swipe_to_create)
            },
            isPersian = isPersian,
            resetTrigger = canSave,
            onConfirm = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            enabled = canSave,
            accentColor = accent
        )
        Spacer(Modifier.height(16.dp))
    }
}
