package ir.hamedan.budgetmanagement.ui.screens.debtCredit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import ir.hamedan.budgetmanagement.ui.screens.goals.localDigits
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.Installment
import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import ir.hamedan.budgetmanagement.utils.InstallmentStatus
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal fun installmentDate(date: LocalDate, isPersian: Boolean): String = localDigits(
    DateUtils.formatTimestamp(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), isPersian),
    isPersian
)

/** "3 days left", "Due today", "2 days late". */
@Composable
internal fun dueDistance(date: LocalDate, isPersian: Boolean): String {
    val resources = LocalResources.current
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
    return when {
        days < 0 -> resources.getString(R.string.installment_days_late, localDigits((-days).toString(), isPersian))
        days == 0L -> resources.getString(R.string.installment_due_today)
        else -> resources.getString(R.string.installment_days_left, localDigits(days.toString(), isPersian))
    }
}

@Composable
internal fun statusColor(status: InstallmentStatus): Color = when (status) {
    InstallmentStatus.PAID -> MaterialTheme.colorScheme.primary
    InstallmentStatus.OVERDUE -> MaterialTheme.colorScheme.error
    InstallmentStatus.NEXT -> MaterialTheme.colorScheme.tertiary
    InstallmentStatus.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** One segment per installment while they stay readable, a plain bar for long plans. */
@Composable
internal fun InstallmentProgress(schedule: InstallmentSchedule, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val track = scheme.onSurface.copy(alpha = 0.10f)
    if (schedule.count <= 24) {
        Row(modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (number in 1..schedule.count) {
                val row = schedule.installment(number)
                Box(
                    Modifier.weight(1f).height(8.dp).clip(CircleShape).background(
                        when {
                            row.status == InstallmentStatus.PAID -> scheme.primary
                            row.status == InstallmentStatus.OVERDUE -> scheme.error.copy(alpha = 0.7f)
                            row.paid > 0L -> scheme.primary.copy(alpha = 0.45f)
                            else -> track
                        }
                    )
                )
            }
        }
    } else {
        LinearProgressIndicator(
            progress = { schedule.paidCount.toFloat() / schedule.count },
            modifier = modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = scheme.primary,
            trackColor = track
        )
    }
}

/** The next installment in one box: number, date, distance and amount. */
@Composable
internal fun NextInstallmentBox(
    next: Installment,
    currencyUnit: String,
    isPersian: Boolean,
    modifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val color = statusColor(next.status)
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.09f), shape)
            .border(1.dp, color.copy(alpha = 0.28f), shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                resources.getString(R.string.installment_number, localDigits(next.number.toString(), isPersian)),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            next.dueDate?.let { date ->
                Text(
                    installmentDate(date, isPersian),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
                Text(
                    dueDistance(date, isPersian),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatSuccessAmountFromToman(next.remaining, currencyUnit, isPersian),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onSurface
            )
            if (next.paid > 0L) {
                Text(
                    resources.getString(
                        R.string.installment_already_paid,
                        formatSuccessAmountFromToman(next.paid, currencyUnit, isPersian)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary
                )
            }
        }
    }
}
