package ir.hamedan.budgetmanagement.ui.screens.home

import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import java.time.ZoneId
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources






import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.ui.screens.profile.MissingProfileField
import ir.hamedan.budgetmanagement.ui.screens.profile.ProfileCompletion
import ir.hamedan.budgetmanagement.ui.components.SwipeToConfirmButton
import ir.hamedan.budgetmanagement.utils.DateUtils
import androidx.compose.foundation.layout.Box
import ir.hamedan.budgetmanagement.ui.components.rememberCountUpAmount
import java.text.NumberFormat
import java.util.*

/**
 * دیالوگ یادآوری سررسید بدهی/طلب؛ هم‌زبان با کارت «بدهی و طلب‌ها» در صفحه‌ی خانه:
 * همان نوار رنگی نوع در بالا، کاشی‌های خلاصه‌ی رنگی، نوار پیشرفت پرداخت و نشان وضعیت سررسید.
 * برای هر آیتمِ سررسیدگذشته یا نزدیک به سررسید (یکی‌یکی) نمایش داده می‌شود و دو اقدام اصلی
 * دارد: «ثبت پرداخت» (کشیدن) و «تغییر تاریخ سررسید».
 */
@Composable
internal fun DueDateReminderDialog(
    isPersian: Boolean,
    item: DebtCreditEntity,
    position: Int,
    total: Int,
    currencyUnit: String,
    numberFormatter: NumberFormat,
    onMarkAsPaid: () -> Unit,
    onChangeDueDate: () -> Unit,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val isDebt = item.type == "DEBT"
    val curr = if (currencyUnit == "IRR") 10L else 1L
    val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.home_t))

    val remaining = (item.totalAmount - item.paidAmount).coerceAtLeast(0L)
    val paidFraction = if (item.totalAmount > 0L)
        (item.paidAmount.toDouble() / item.totalAmount.toDouble()).toFloat().coerceIn(0f, 1f)
    else 0f
    val paidPercent = (paidFraction * 100).toInt()

    val daysLeft = daysUntilDue(item)
    // For a plan the dialog is about one installment, not the whole record.
    val installment = InstallmentSchedule.of(item)?.next
    val isOverdue = daysLeft < 0
    val isToday = daysLeft == 0

    val typeColor = if (isDebt) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val statusColor = when {
        isOverdue -> MaterialTheme.colorScheme.error
        daysLeft <= 1 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    val title = when {
        isOverdue -> resources.getString(R.string.home_payment_overdue)
        isToday -> resources.getString(R.string.home_due_today_2)
        else -> resources.getString(R.string.home_due_soon)
    }
    val subtitle = if (isDebt) (resources.getString(R.string.home_you_owe, item.personName)) else (resources.getString(R.string.home_owes_you, item.personName))
    val dueText = when {
        isOverdue -> resources.getString(R.string.home_d_overdue, -daysLeft, numberFormatter.format((-daysLeft).toLong()))
        isToday -> resources.getString(R.string.home_due_today)
        else -> resources.getString(R.string.home_d_left_2, daysLeft, numberFormatter.format(daysLeft.toLong()))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // کلید روی آیتم: با رفتن به یادآوری بعدی، ورود کارت دوباره انیمیت می‌شود.
        key(item.id) {
            val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.92f, animationSpec = tween(240))
            ) {
                val cardShape = RoundedCornerShape(28.dp)
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, cardShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), cardShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), cardShape)
                        .clip(cardShape)
                ) {
                    // نوار رنگی نوع (بدهی/طلب) در لبه‌ی بالا، مثل کارت‌های صفحه‌ی خانه
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(typeColor.copy(alpha = 0.7f))
                    )

                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        // ===== سربرگ =====
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(statusColor.copy(alpha = 0.12f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isOverdue) Icons.Default.Warning else Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (total > 1) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CircleShape)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = resources.getString(R.string.home_of_2, position, total, numberFormatter.format(position.toLong()), numberFormatter.format(total.toLong())),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // ===== نشان‌ها: نوع، وضعیت سررسید، ماهانه =====
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .background(typeColor.copy(alpha = 0.12f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = (if (isDebt) "💸 " else "💰 ") +
                                            if (isDebt) (resources.getString(R.string.home_debt)) else (resources.getString(R.string.home_credit)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = typeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(statusColor.copy(alpha = if (isOverdue || daysLeft <= 1) 0.12f else 0.08f), CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "⏳ $dueText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (item.isMonthly) {
                                Spacer(Modifier.width(6.dp))
                                Text(text = "🔁", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // ===== کاشی‌های خلاصه: باقی‌مانده و مبلغ کل =====
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DueReminderTile(
                                emoji = "🧾",
                                label = resources.getString(R.string.home_remaining),
                                amount = remaining * curr,
                                currencyText = currencyText,
                                isPersian = isPersian,
                                numberFormatter = numberFormatter,
                                color = typeColor,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            DueReminderTile(
                                emoji = "💼",
                                label = resources.getString(R.string.home_total),
                                amount = item.totalAmount * curr,
                                currencyText = currencyText,
                                isPersian = isPersian,
                                numberFormatter = numberFormatter,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        // ===== پیشرفت پرداخت =====
                        LinearProgressIndicator(
                            progress = { paidFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = typeColor,
                            trackColor = typeColor.copy(alpha = 0.1f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = resources.getString(R.string.home_text_2, paidPercent, if (isDebt) "paid" else "received", numberFormatter.format(paidPercent.toLong()), if (isDebt) "پرداخت شده" else "دریافت شده"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(14.dp))

                        // ===== تاریخ سررسید و یادداشت =====
                        val infoShape = RoundedCornerShape(16.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f), infoShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), infoShape)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DueReminderInfoRow(
                                label = resources.getString(R.string.home_due_date),
                                value = DateUtils.formatTimestamp(
                                    installment?.dueDate?.atStartOfDay(ZoneId.systemDefault())?.toInstant()
                                        ?.toEpochMilli() ?: item.dueDateMillis,
                                    isPersian
                                )
                            )
                            if (installment != null) {
                                DueReminderInfoRow(
                                    label = resources.getString(
                                        R.string.installment_number,
                                        numberFormatter.format(installment.number.toLong())
                                    ),
                                    value = "${numberFormatter.format(installment.remaining * curr)} $currencyText"
                                )
                            }
                            val noteText = item.note
                            if (!noteText.isNullOrBlank()) {
                                DueReminderInfoRow(
                                    label = resources.getString(R.string.home_note),
                                    value = noteText
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        SwipeToConfirmButton(
                            text = when {
                                installment != null -> resources.getString(
                                    R.string.installment_swipe_reminder,
                                    numberFormatter.format(installment.number.toLong())
                                )
                                isDebt -> resources.getString(R.string.home_swipe_to_confirm_payment)
                                else -> resources.getString(R.string.home_swipe_to_confirm_receipt)
                            },
                            isPersian = isPersian,
                            resetTrigger = false,
                            onConfirm = onMarkAsPaid,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // The stored date of a plan is its last installment, so "change due date"
                        // would silently rewrite the plan; it is offered for one-time records only.
                        if (installment == null) {
                            Spacer(Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = onChangeDueDate,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(text = "📅", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = resources.getString(R.string.home_change_due_date),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = if (total > 1 && position < total) {
                                    resources.getString(R.string.home_later_next_reminder)
                                } else {
                                    resources.getString(R.string.home_remind_me_later)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** کاشی‌ی خلاصه‌ی رنگی (هم‌سبک کاشی‌های «مانده بدهی / مانده طلب» صفحه‌ی خانه). */
@Composable
internal fun DueReminderTile(
    emoji: String,
    label: String,
    amount: Long,
    currencyText: String,
    isPersian: Boolean,
    numberFormatter: NumberFormat,
    color: Color,
    modifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    val tileShape = RoundedCornerShape(16.dp)
    val formatted = numberFormatter.format(amount)
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.08f), tileShape)
            .border(1.dp, color.copy(alpha = 0.18f), tileShape)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = emoji, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        val tileCount = rememberCountUpAmount(amount, "home.dueTile.$label.$currencyText")
        AutoFitAmountText(
            countUp = tileCount,
            formatFull = { v -> numberFormatter.format(v) },
            formatCompact = { v -> compactAmount(resources, v, isPersian) },
            text = formatted,
            fallbackText = compactAmount(resources, amount, isPersian),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxFontSize = 16f,
            minFontSize = 10f,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start
        )
        Text(
            text = currencyText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun DueReminderInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 12.dp).weight(1f, fill = false)
        )
    }
}

/**
 * دیالوگ انتخاب تاریخ سررسید جدید (دکمه «تغییر تاریخ سررسید» در DueDateReminderDialog).
 * دقیقاً هم‌سبک با DatePickerDialog موجود در صفحه‌ی افزودن/ویرایش بدهی و طلب.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChangeDueDateDialog(
    isPersian: Boolean,
    initialDueDateMillis: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val todayStartMillis = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDueDateMillis.coerceAtLeast(todayStartMillis),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis >= todayStartMillis
            }
        }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let { onConfirm(it) }
            }) {
                Text(resources.getString(R.string.home_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(resources.getString(R.string.biometric_reminder_sheet_cancel))
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

internal fun missingFieldLabel(resources: Resources, field: MissingProfileField, isPersian: Boolean): String = when (field) {
    MissingProfileField.FIRST_NAME -> resources.getString(R.string.home_first_name)
    MissingProfileField.LAST_NAME -> resources.getString(R.string.home_last_name)
    MissingProfileField.GENDER -> resources.getString(R.string.home_gender)
    MissingProfileField.BIRTH_DATE -> resources.getString(R.string.home_date_of_birth)
}

/**
 * Non-dismissible but unobtrusive profile-completion prompt: it scrolls with the content (never
 * pinned over it), takes one compact row, and disappears on its own once the profile is complete.
 */
@Composable
internal fun ProfileCompletionCard(
    completion: ProfileCompletion,
    isPersian: Boolean,
    numberFormatter: NumberFormat,
    onClick: () -> Unit
) {
    val resources = LocalResources.current
    val shape = RoundedCornerShape(24.dp)
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(
        targetValue = completion.percent / 100f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "profile_completion_progress"
    )
    val percentText = numberFormatter.format(completion.percent) + resources.getString(R.string.home_text)
    val next = completion.missing.firstOrNull()?.let { missingFieldLabel(resources, it, isPersian) }
    val remaining = completion.missing.size - 1

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.primaryContainer.copy(alpha = 0.35f), shape)
            .border(1.dp, colors.primary.copy(alpha = 0.25f), shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.15f),
                strokeWidth = 5.dp
            )
            Text(
                text = percentText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = resources.getString(R.string.home_complete_your_profile),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            if (next != null) {
                val extra = if (remaining > 0) {
                    resources.getString(R.string.home_and_more, remaining, numberFormatter.format(remaining))
                } else ""
                Text(
                    text = resources.getString(R.string.home_next, next, extra),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * دریافت ایموجی مرتبط با دسته‌بندی با جستجو در لیست دسته‌بندی‌های پویا یا Fallback
 */
internal fun getCategoryEmoji(categoryName: String, categoriesList: List<CategoryEntity>?): String {
    val matchedCategory = categoriesList?.firstOrNull {
        it.title.equals(categoryName, ignoreCase = true)
    }
    if (matchedCategory != null && matchedCategory.iconEmoji.isNotBlank()) {
        return matchedCategory.iconEmoji
    }

    return when (categoryName.uppercase()) {
        "FOOD", "RESTAURANT", "خوراکی", "غذا" -> "🍔"
        "TRANSPORT", "CAR", "حمل و نقل", "خودرو" -> "⛽"
        "SHOPPING", "خرید" -> "🛍️"
        "BILL", "قبوض" -> "📄"
        "SALARY", "حقوق" -> "💰"
        "INVESTMENT", "سرمایه گذاری" -> "📈"
        else -> "📌"
    }
}
