package ir.hamedan.budgetmanagement.ui.screens.debtCredit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.ui.components.CountUpText
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import ir.hamedan.budgetmanagement.ui.screens.goals.localDigits
import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import java.time.LocalDate
import kotlin.math.abs

private val CardShape = RoundedCornerShape(24.dp)
private val ButtonShape = RoundedCornerShape(14.dp)

@Composable
private fun sideColor(isDebt: Boolean): Color =
    if (isDebt) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

/** Net position, with a two-sided bar weighing what is owed to you against what you owe. */
@Composable
internal fun DebtBalanceHero(totals: DebtTotals, currencyUnit: String, isPersian: Boolean) {
    val res = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    fun money(v: Long) = formatSuccessAmountFromToman(v, currencyUnit, isPersian)
    Column(
        Modifier
            .fillMaxWidth()
            .background(scheme.primaryContainer.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text(
                res.getString(
                    when {
                        totals.net > 0 -> R.string.debt_list_net_positive
                        totals.net < 0 -> R.string.debt_list_net_negative
                        else -> R.string.debt_list_net_even
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onPrimaryContainer
            )
            CountUpText(
                target = abs(totals.net),
                key = "debt.hero.net.$currencyUnit",
                format = { money(it) },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onPrimaryContainer
            )
        }
        val sum = totals.credit + totals.debt
        val share = if (sum > 0L) (totals.credit.toFloat() / sum).coerceIn(0.04f, 0.96f) else 0.5f
        Row(Modifier.fillMaxWidth().height(12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(share).fillMaxHeight().clip(CircleShape).background(scheme.primary))
            Box(Modifier.weight(1f - share).fillMaxHeight().clip(CircleShape).background(scheme.error))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(false to totals.credit, true to totals.debt).forEach { (isDebt, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = if (isDebt) Alignment.End else Alignment.Start) {
                    Text(
                        res.getString(if (isDebt) R.string.debt_list_i_owe else R.string.debt_list_owed_to_me),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onPrimaryContainer
                    )
                    Text(
                        money(value),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
internal fun DebtFilterTabs(selected: DebtFilter, onSelect: (DebtFilter) -> Unit) {
    val res = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(scheme.surfaceVariant.copy(alpha = 0.45f), CircleShape).padding(4.dp)
    ) {
        DebtFilter.entries.forEach { filter ->
            val active = filter == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(if (active) scheme.primary else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab) { onSelect(filter) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    res.getString(
                        when (filter) {
                            DebtFilter.ALL -> R.string.debt_list_all
                            DebtFilter.DEBT -> R.string.debt_list_debts
                            DebtFilter.CREDIT -> R.string.debt_list_credits
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (active) scheme.onPrimary else scheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun SettledHeader(count: String, expanded: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(ButtonShape).clickable(onClick = onToggle).padding(8.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            LocalResources.current.getString(R.string.debt_list_settled, count),
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Icon(
            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RecordCard(settled: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(scheme.surfaceVariant.copy(alpha = if (settled) 0.22f else 0.45f), CardShape)
            .border(1.dp, scheme.outline.copy(alpha = 0.14f), CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/** Initial inside a ring that fills as the record gets paid, then name, type and the menu. */
@Composable
private fun RecordHeader(item: DebtCreditEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    val res = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val isDebt = item.type == "DEBT"
    val color = sideColor(isDebt)
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = {
                    if (item.totalAmount > 0L) (item.paidAmount.toFloat() / item.totalAmount).coerceIn(0f, 1f) else 0f
                },
                modifier = Modifier.fillMaxSize(),
                color = color,
                trackColor = color.copy(alpha = 0.15f),
                strokeWidth = 3.dp
            )
            Text(
                item.personName.trim().take(1),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.personName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                res.getString(if (isDebt) R.string.debt_credit_debt_to else R.string.debt_credit_credit_from),
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = res.getString(R.string.debt_list_more),
                    tint = scheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(res.getString(R.string.installment_edit)) },
                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                    onClick = { menu = false; onEdit() }
                )
                DropdownMenuItem(
                    text = { Text(res.getString(R.string.draft_components_delete), color = scheme.error) },
                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = scheme.error) },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
    item.note?.takeIf { it.isNotBlank() }?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RemainingBlock(item: DebtCreditEntity, currencyUnit: String, isPersian: Boolean) {
    val res = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    fun money(v: Long) = formatSuccessAmountFromToman(v, currencyUnit, isPersian)
    val remaining = (item.totalAmount - item.paidAmount).coerceAtLeast(0L)
    Column {
        Text(
            res.getString(R.string.debt_credit_remaining),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant
        )
        CountUpText(
            target = remaining,
            key = "debt.${item.id}.remaining.$currencyUnit",
            format = { money(it) },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = if (remaining > 0L) scheme.onSurface else scheme.primary
        )
        Text(
            res.getString(R.string.debt_list_paid_of, money(item.paidAmount), money(item.totalAmount)),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun DebtRecordCard(
    item: DebtCreditEntity,
    isPersian: Boolean,
    currencyUnit: String,
    onDepositClick: () -> Unit,
    onWithdrawClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleSettled: () -> Unit
) {
    val res = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    // A settled record whose date has passed stays settled.
    val locked = item.isSettled && item.dueDateMillis > 0 && item.dueDateMillis < System.currentTimeMillis()
    RecordCard(item.isSettled) {
        RecordHeader(item, onEditClick, onDeleteClick)
        RemainingBlock(item, currencyUnit, isPersian)
        if (item.dueDateMillis > 0) {
            val date = LocalDate.ofEpochDay(nextDueEpochDay(item)!!)
            val late = !item.isSettled && date.isBefore(LocalDate.now())
            val color = if (late) scheme.error else scheme.onSurfaceVariant
            val distance = if (item.isSettled) "" else dueDistance(date, isPersian)
            Text(
                listOf(installmentDate(date, isPersian), distance).filter { it.isNotEmpty() }.joinToString("، ".takeIf { isPersian } ?: ", "),
                style = MaterialTheme.typography.labelLarge,
                color = color,
                modifier = Modifier.background(color.copy(alpha = 0.10f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onDepositClick, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = ButtonShape) {
                Text(res.getString(R.string.debt_credit_deposit), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(onClick = onWithdrawClick, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = ButtonShape) {
                Text(res.getString(R.string.debt_credit_withdraw), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(ButtonShape)
                .toggleable(value = item.isSettled, enabled = !locked, role = Role.Checkbox) { onToggleSettled() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = item.isSettled, onCheckedChange = null, enabled = !locked)
            Spacer(Modifier.width(8.dp))
            Text(
                res.getString(R.string.debt_credit_settled_expired),
                style = MaterialTheme.typography.bodyMedium,
                color = if (item.isSettled) scheme.primary else scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun InstallmentRecordCard(
    item: DebtCreditEntity,
    schedule: InstallmentSchedule,
    isPersian: Boolean,
    currencyUnit: String,
    onPayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val res = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val next = schedule.next
    fun n(v: Int) = localDigits(v.toString(), isPersian)
    RecordCard(next == null) {
        RecordHeader(item, onEditClick, onDeleteClick)
        RemainingBlock(item, currencyUnit, isPersian)
        InstallmentProgress(schedule)
        Text(
            res.getString(R.string.installment_progress, n(schedule.paidCount), n(schedule.count)),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant
        )
        if (schedule.overdueCount > 0) {
            Text(
                res.getString(
                    R.string.installment_overdue_summary,
                    n(schedule.overdueCount),
                    formatSuccessAmountFromToman(schedule.overdueAmount, currencyUnit, isPersian)
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.error
            )
        }
        if (next != null) {
            NextInstallmentBox(next, currencyUnit, isPersian)
        } else {
            Text(res.getString(R.string.installment_all_paid), fontWeight = FontWeight.Bold, color = scheme.primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (next != null) {
                Button(onClick = onPayClick, modifier = Modifier.weight(1.3f).heightIn(min = 48.dp), shape = ButtonShape) {
                    Text(
                        res.getString(
                            if (item.type == "DEBT") R.string.installment_pay_number else R.string.installment_receive_number,
                            n(next.number)
                        ),
                        maxLines = 1
                    )
                }
            }
            OutlinedButton(onClick = onDetailsClick, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = ButtonShape) {
                Text(res.getString(R.string.installment_details), maxLines = 1)
            }
        }
    }
}
