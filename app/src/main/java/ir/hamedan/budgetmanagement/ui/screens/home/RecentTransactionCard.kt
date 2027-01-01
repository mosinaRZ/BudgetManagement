package ir.hamedan.budgetmanagement.ui.screens.home

import androidx.compose.ui.platform.LocalResources






import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.ui.components.appSkeletonShimmer
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.DebtDueReminders
import ir.hamedan.budgetmanagement.utils.DueDay
import ir.hamedan.budgetmanagement.utils.SystemTransactionText
import androidx.compose.foundation.layout.Box
import ir.hamedan.budgetmanagement.ui.components.CountUpText
import java.text.NumberFormat
import java.util.*

/**
 * کامپوننت SkeletonScreen برای آیتم‌های لیست تراکنش
 */
/** Recent-transaction card on Home: the same card as the Transactions list (without its swipe actions). */
@Composable
internal fun RecentTransactionCard(
    transaction: TransactionEntity,
    isPersian: Boolean,
    currencyUnit: String,
    numberFormatter: java.text.NumberFormat,
    categoryTitle: String,
    categoryIcon: String,
    onClick: () -> Unit
) {
    val resources = LocalResources.current
    val rowShape = RoundedCornerShape(20.dp)
    val isExpense = transaction.type == "EXPENSE"
    val accent = if (isExpense) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    // \u200E (LRM) keeps the sign on the left of the digits in both RTL and LTR layouts.
    val displayedAmount = if (currencyUnit == "IRR") transaction.amount.toLong() * 10 else transaction.amount.toLong()
    val amountSign = if (isExpense) "-" else "+"
    val currencySuffix = if (currencyUnit == "IRR") (resources.getString(R.string.home_irr)) else (resources.getString(R.string.home_irt))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), rowShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), rowShape)
            .clip(rowShape)
            .clickable(onClick = onClick)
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
                Text(text = categoryIcon.ifBlank { "📁" }, fontSize = 22.sp)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = DateUtils.formatTimestamp(transaction.timestamp, isPersian),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun RecentTransactionSkeletonItem() {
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
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .appSkeletonShimmer()
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .height(16.dp)
                    .fillMaxWidth(0.55f)
                    .clip(RoundedCornerShape(6.dp))
                    .appSkeletonShimmer()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .height(12.dp)
                    .fillMaxWidth(0.35f)
                    .clip(RoundedCornerShape(4.dp))
                    .appSkeletonShimmer()
            )
        }
        Box(
            modifier = Modifier
                .height(18.dp)
                .width(75.dp)
                .clip(RoundedCornerShape(6.dp))
                .appSkeletonShimmer()
        )
    }
}

/**
 * تعداد روز تا سررسید بعدیِ یک بدهی/طلب (مقدار منفی یعنی از سررسید گذشته).
 * برای موارد ماهانه همیشه سررسید بعدی محاسبه می‌شود؛ برای موارد تک‌بار، تاریخ ثبت‌شده.
 */
internal fun daysUntilDue(item: DebtCreditEntity): Int {
    if (item.isMonthly && DueDay.isValid(item.dueDay)) {
        // Follows the calendar the installment day was saved in (Jalali or Gregorian), and skips
        // installments that were paid ahead of time.
        val today = java.time.LocalDate.now()
        val next = DebtDueReminders.nextDueDate(item, today) ?: DueDay.nextDueDate(item.dueDay, today)
        return java.time.temporal.ChronoUnit.DAYS.between(today, next).toInt()
    }
    fun Calendar.clearTime(): Calendar = apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val now = Calendar.getInstance().clearTime()
    val due = Calendar.getInstance().apply {
        if (item.isMonthly) {
            set(Calendar.DAY_OF_MONTH, 1)
            clearTime()
            set(Calendar.DAY_OF_MONTH, item.dueDay.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            if (before(now)) {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, item.dueDay.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        } else {
            timeInMillis = item.dueDateMillis
            clearTime()
        }
    }
    return Math.round((due.timeInMillis - now.timeInMillis) / 86_400_000.0).toInt()
}
