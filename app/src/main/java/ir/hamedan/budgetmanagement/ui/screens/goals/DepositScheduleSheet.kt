package ir.hamedan.budgetmanagement.ui.screens.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.ui.screens.profile.WheelPicker
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.DueDay
import java.time.LocalDateTime
import java.time.ZoneId

/** Digits in the script of the interface. */
internal fun localDigits(value: String, isPersian: Boolean): String =
    if (isPersian) TransactionShareFormatter.toPersianDigits(value) else value

/** "09:05" in the interface's digits. */
internal fun formatDepositTime(minuteOfDay: Int, isPersian: Boolean): String =
    localDigits("%02d:%02d".format(java.util.Locale.US, minuteOfDay / 60, minuteOfDay % 60), isPersian)

/** A date in the interface's calendar and digits. */
internal fun formatScheduleDate(moment: LocalDateTime, isPersian: Boolean): String =
    localDigits(
        DateUtils.formatTimestamp(moment.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), isPersian),
        isPersian
    )

/**
 * Picks the day of month and the time of the automatic deposit.
 *
 * @param day encoded day (see [DueDay]); the grid keeps the calendar it was saved in.
 * @param preview the first date that would be used for a choice, shown before confirming.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DepositScheduleSheet(
    day: Int,
    minuteOfDay: Int,
    isPersian: Boolean,
    preview: (day: Int, minuteOfDay: Int) -> LocalDateTime?,
    onConfirm: (day: Int, minuteOfDay: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val jalali = DueDay.isJalali(day)
    var selectedDay by remember { mutableIntStateOf(DueDay.dayOf(day)) }
    var hour by remember { mutableIntStateOf(minuteOfDay / 60) }
    var minute by remember { mutableIntStateOf(minuteOfDay % 60) }

    val encoded = DueDay.encode(selectedDay, jalali)
    val first = preview(encoded, hour * 60 + minute)
    val hours = remember(isPersian) { (0..23).map { localDigits("%02d".format(java.util.Locale.US, it), isPersian) } }
    val minutes = remember(isPersian) { (0..59).map { localDigits("%02d".format(java.util.Locale.US, it), isPersian) } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = scheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                resources.getString(R.string.goal_schedule_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(16.dp))
            Text(
                resources.getString(
                    if (jalali) R.string.goal_schedule_day_jalali else R.string.goal_schedule_day_gregorian
                ),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            (1..31).chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { number ->
                        val selected = number == selectedDay
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(if (selected) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.45f))
                                .selectable(selected = selected, role = Role.RadioButton) { selectedDay = number },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                localDigits(number.toString(), isPersian),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) scheme.onPrimary else scheme.onSurface
                            )
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (selectedDay > 29) {
                Text(
                    resources.getString(R.string.goal_schedule_short_month),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                resources.getString(R.string.goal_schedule_time),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )

            // A clock reads hour:minute from left to right in both languages.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val itemHeight = 36.dp
                Box(Modifier.width(200.dp).height(itemHeight * 5)) {
                    val band = RoundedCornerShape(14.dp)
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .height(itemHeight)
                            .background(scheme.primary.copy(alpha = 0.12f), band)
                            .border(1.dp, scheme.primary.copy(alpha = 0.3f), band)
                    )
                    Row(Modifier.fillMaxSize()) {
                        WheelPicker(hours, hour, { hour = it }, itemHeight, Modifier.weight(1f))
                        Box(Modifier.width(16.dp).height(itemHeight * 5), contentAlignment = Alignment.Center) {
                            Text(":", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        WheelPicker(minutes, minute, { minute = it }, itemHeight, Modifier.weight(1f))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (first != null) {
                Text(
                    resources.getString(
                        R.string.goal_schedule_first_deposit,
                        formatScheduleDate(first, isPersian),
                        formatDepositTime(hour * 60 + minute, isPersian)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                resources.getString(R.string.goal_schedule_delay_note),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onConfirm(encoded, hour * 60 + minute) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(resources.getString(R.string.goal_schedule_confirm), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
