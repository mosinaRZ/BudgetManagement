package ir.hamedan.budgetmanagement.ui.screens.debtCredit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.domain.ledger.EntryType
import ir.hamedan.budgetmanagement.ui.components.SwipeToConfirmButton
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import ir.hamedan.budgetmanagement.ui.screens.goals.CurrencyAmountInputVisualTransformation
import ir.hamedan.budgetmanagement.ui.screens.goals.localDigits
import ir.hamedan.budgetmanagement.utils.Installment
import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import ir.hamedan.budgetmanagement.utils.InstallmentStatus
import java.time.Instant
import java.time.ZoneId

private enum class PayMode { INSTALLMENTS, CUSTOM }

/** How many paid rows and how many open rows the collapsed plan shows. */
private const val COLLAPSED_PAID = 2
private const val COLLAPSED_OPEN = 4

/** An expanded plan is built eagerly, so it is bounded. */
private const val EXPANDED_LIMIT = 120

/**
 * Everything about one installment plan: the overview with its timeline and history, and the
 * payment step with a preview of what the amount will cover.
 *
 * @param startOnPayment open directly on the payment step (the card's "pay installment" button).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InstallmentSheet(
    item: DebtCreditEntity,
    schedule: InstallmentSchedule,
    payments: List<DebtPaymentEntity>,
    currencyUnit: String,
    isPersian: Boolean,
    startOnPayment: Boolean,
    onPay: (amount: Long) -> Unit,
    onUndoLast: () -> Unit,
    onSettle: () -> Unit,
    onCorrect: () -> Unit,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    var paying by rememberSaveable(item.id) { mutableStateOf(startOnPayment) }
    var installments by rememberSaveable(item.id) { mutableIntStateOf(1) }
    var sent by rememberSaveable(item.id) { mutableStateOf(false) }

    fun openPayment(count: Int) {
        installments = count.coerceAtLeast(1)
        paying = true
    }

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
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (paying && !startOnPayment) {
                    IconButton(onClick = { paying = false }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = resources.getString(R.string.add_back)
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(item.personName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        resources.getString(
                            if (item.type == "DEBT") R.string.installment_chip_debt
                            else R.string.installment_chip_credit
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            if (paying && schedule.next != null) {
                BackHandler(enabled = !startOnPayment) { paying = false }
                PaymentStep(
                    item = item,
                    schedule = schedule,
                    currencyUnit = currencyUnit,
                    isPersian = isPersian,
                    installments = installments,
                    onInstallmentsChange = { installments = it },
                    enabled = !sent,
                    onConfirm = { amount ->
                        if (!sent) {
                            sent = true
                            onPay(amount)
                        }
                    }
                )
            } else {
                Overview(
                    item = item,
                    schedule = schedule,
                    payments = payments,
                    currencyUnit = currencyUnit,
                    isPersian = isPersian,
                    onPayInstallments = ::openPayment,
                    onUndoLast = onUndoLast,
                    onSettle = onSettle,
                    onCorrect = onCorrect
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Overview(
    item: DebtCreditEntity,
    schedule: InstallmentSchedule,
    payments: List<DebtPaymentEntity>,
    currencyUnit: String,
    isPersian: Boolean,
    onPayInstallments: (Int) -> Unit,
    onUndoLast: () -> Unit,
    onSettle: () -> Unit,
    onCorrect: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    var confirmUndo by rememberSaveable(item.id) { mutableStateOf(false) }
    fun money(value: Long) = formatSuccessAmountFromToman(value, currencyUnit, isPersian)
    fun number(value: Int) = localDigits(value.toString(), isPersian)
    val isDebt = item.type == "DEBT"
    val next = schedule.next

    Text(
        resources.getString(R.string.installment_progress, number(schedule.paidCount), number(schedule.count)),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
    InstallmentProgress(schedule)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AmountTile(
            resources.getString(if (isDebt) R.string.installment_paid else R.string.installment_received),
            money(item.totalAmount - schedule.remainingAmount),
            Modifier.weight(1f)
        )
        AmountTile(
            resources.getString(R.string.installment_remaining), money(schedule.remainingAmount), Modifier.weight(1f)
        )
    }

    if (next != null) {
        NextInstallmentBox(next, currencyUnit, isPersian)
        Button(
            onClick = { onPayInstallments(1) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                resources.getString(
                    if (isDebt) R.string.installment_pay_number else R.string.installment_receive_number,
                    number(next.number)
                ),
                fontWeight = FontWeight.Bold
            )
        }
        if (schedule.overdueCount > 1) {
            OutlinedButton(
                onClick = { onPayInstallments(schedule.overdueCount) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    resources.getString(
                        R.string.installment_pay_overdue,
                        number(schedule.overdueCount),
                        money(schedule.overdueAmount)
                    ),
                    color = scheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        Text(
            resources.getString(R.string.installment_all_paid),
            fontWeight = FontWeight.Bold,
            color = scheme.primary
        )
    }

    // ------------------------------------------------------------- timeline
    Text(
        resources.getString(R.string.installment_plan_title),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    val firstShown: Int
    val lastShown: Int
    if (expanded) {
        firstShown = (schedule.paidCount - EXPANDED_LIMIT / 4).coerceAtLeast(0) + 1
        lastShown = (firstShown + EXPANDED_LIMIT - 1).coerceAtMost(schedule.count)
    } else {
        firstShown = (schedule.paidCount - COLLAPSED_PAID).coerceAtLeast(0) + 1
        lastShown = (schedule.paidCount + COLLAPSED_OPEN).coerceAtMost(schedule.count)
    }
    Column {
        for (position in firstShown..lastShown) {
            val row = schedule.installment(position)
            TimelineRow(row, money(row.amount), isPersian, isLast = position == lastShown)
        }
    }
    if (schedule.count > COLLAPSED_PAID + COLLAPSED_OPEN) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (expanded) resources.getString(R.string.installment_show_less)
                else resources.getString(R.string.installment_show_all, number(schedule.count))
            )
        }
    }

    // ------------------------------------------------------------- history
    val history = payments.filter { it.operationType != EntryType.OPENING && it.deltaAmount != 0L }
    if (history.isNotEmpty()) {
        HorizontalDivider(color = scheme.outline.copy(alpha = 0.15f))
        Text(
            resources.getString(R.string.installment_history),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        history.asReversed().take(20).forEach { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    installmentDate(
                        Instant.ofEpochMilli(entry.createdAt).atZone(ZoneId.systemDefault()).toLocalDate(),
                        isPersian
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (entry.deltaAmount > 0L) money(entry.deltaAmount)
                    else resources.getString(R.string.installment_correction, money(-entry.deltaAmount)),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.deltaAmount > 0L) scheme.onSurface else scheme.error
                )
            }
        }

        // Only a payment whose transaction is known can be taken back exactly.
        val last = payments.lastOrNull()
        val canUndo = last != null && (
            last.operationType == EntryType.SETTLE ||
                (last.operationType == EntryType.DELTA && last.deltaAmount > 0L && last.transactionId != null)
            )
        if (canUndo) {
            if (confirmUndo) {
                Text(
                    resources.getString(R.string.installment_undo_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { confirmUndo = false }, modifier = Modifier.weight(1f)) {
                        Text(resources.getString(R.string.biometric_reminder_sheet_cancel))
                    }
                    Button(
                        onClick = {
                            confirmUndo = false
                            onUndoLast()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(resources.getString(R.string.installment_undo_confirm))
                    }
                }
            } else {
                TextButton(onClick = { confirmUndo = true }) {
                    Text(resources.getString(R.string.installment_undo_last))
                }
            }
        }
    }

    HorizontalDivider(color = scheme.outline.copy(alpha = 0.15f))
    if (next != null) {
        TextButton(onClick = onSettle, modifier = Modifier.fillMaxWidth()) {
            Text(resources.getString(R.string.installment_settle_all))
        }
    }
    if (item.paidAmount > 0L) {
        TextButton(onClick = onCorrect, modifier = Modifier.fillMaxWidth()) {
            Text(resources.getString(R.string.installment_correct), color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PaymentStep(
    item: DebtCreditEntity,
    schedule: InstallmentSchedule,
    currencyUnit: String,
    isPersian: Boolean,
    installments: Int,
    onInstallmentsChange: (Int) -> Unit,
    enabled: Boolean,
    onConfirm: (amount: Long) -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    var mode by rememberSaveable(item.id) { mutableStateOf(PayMode.INSTALLMENTS) }
    var raw by rememberSaveable(item.id) { mutableStateOf("") }
    fun money(value: Long) = formatSuccessAmountFromToman(value, currencyUnit, isPersian)
    fun number(value: Int) = localDigits(value.toString(), isPersian)
    val isDebt = item.type == "DEBT"

    val selected = installments.coerceIn(1, schedule.unpaidCount)
    val typed = raw.toLongOrNull() ?: 0L
    val amount = when (mode) {
        PayMode.INSTALLMENTS -> schedule.amountFor(selected)
        PayMode.CUSTOM -> if (currencyUnit == MoneyContract.DISPLAY_RIAL) typed / 10L else typed
    }
    val tooMuch = amount > schedule.remainingAmount
    val valid = amount > 0L && !tooMuch

    Text(
        resources.getString(if (isDebt) R.string.installment_how_much_pay else R.string.installment_how_much_receive),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )

    val segment = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surfaceVariant.copy(alpha = 0.5f), segment)
            .padding(4.dp)
    ) {
        PayMode.entries.forEach { option ->
            val active = option == mode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) scheme.primary else scheme.surfaceVariant.copy(alpha = 0f))
                    .selectable(selected = active, role = Role.Tab) { mode = option },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    resources.getString(
                        if (option == PayMode.INSTALLMENTS) R.string.installment_mode_installments
                        else R.string.installment_mode_custom
                    ),
                    fontWeight = FontWeight.Bold,
                    color = if (active) scheme.onPrimary else scheme.onSurfaceVariant
                )
            }
        }
    }

    if (mode == PayMode.INSTALLMENTS) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(onClick = { onInstallmentsChange(selected - 1) }, enabled = selected > 1) {
                Icon(Icons.Default.Remove, contentDescription = resources.getString(R.string.installment_fewer))
            }
            Text(
                resources.getString(R.string.installment_count, number(selected)),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(140.dp)
            )
            FilledTonalIconButton(
                onClick = { onInstallmentsChange(selected + 1) },
                enabled = selected < schedule.unpaidCount
            ) {
                Icon(Icons.Default.Add, contentDescription = resources.getString(R.string.installment_more))
            }
        }
        if (schedule.unpaidCount > 1 && selected < schedule.unpaidCount) {
            TextButton(onClick = { onInstallmentsChange(schedule.unpaidCount) }, modifier = Modifier.fillMaxWidth()) {
                Text(resources.getString(R.string.installment_select_all, number(schedule.unpaidCount)))
            }
        }
    } else {
        OutlinedTextField(
            value = raw,
            onValueChange = { input ->
                val digits = input.mapNotNull { char -> char.digitToIntOrNull() }.joinToString("")
                if (digits.length <= 12) raw = digits
            },
            label = {
                Text(
                    resources.getString(
                        if (currencyUnit == MoneyContract.DISPLAY_RIAL) R.string.saving_goals_amount_rial
                        else R.string.saving_goals_amount_toman
                    )
                )
            },
            singleLine = true,
            isError = tooMuch,
            supportingText = {
                if (tooMuch) Text(resources.getString(R.string.installment_too_much, money(schedule.remainingAmount)))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = CurrencyAmountInputVisualTransformation(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }

    // ------------------------------------------------- what this payment does
    val cardShape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.primary.copy(alpha = 0.08f), cardShape)
            .border(1.dp, scheme.primary.copy(alpha = 0.25f), cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            money(if (valid) amount else 0L),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = scheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        if (valid) {
            val coverage = schedule.coverage(amount)
            val done = coverage.completed
            if (!done.isEmpty()) {
                PreviewLine(
                    if (done.first == done.last) {
                        resources.getString(R.string.installment_completes_one, number(done.first))
                    } else {
                        resources.getString(
                            R.string.installment_completes_range, number(done.first), number(done.last)
                        )
                    }
                )
            }
            coverage.partialNumber?.let {
                PreviewLine(
                    resources.getString(R.string.installment_partly, money(coverage.partialAmount), number(it))
                )
            }
            PreviewLine(
                if (coverage.remainingAfter == 0L) resources.getString(R.string.installment_will_settle)
                else resources.getString(R.string.installment_remaining_after, money(coverage.remainingAfter))
            )
            PreviewLine(
                resources.getString(
                    if (isDebt) R.string.installment_leaves_balance else R.string.installment_enters_balance
                )
            )
        }
    }

    SwipeToConfirmButton(
        text = resources.getString(
            if (isDebt) R.string.installment_swipe_pay else R.string.installment_swipe_receive
        ),
        isPersian = isPersian,
        resetTrigger = amount,
        onConfirm = { onConfirm(amount) },
        enabled = enabled && valid,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PreviewLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AmountTile(label: String, value: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .background(scheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TimelineRow(row: Installment, amount: String, isPersian: Boolean, isLast: Boolean) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val color = statusColor(row.status)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        if (row.status == InstallmentStatus.PAID) color else color.copy(alpha = 0.14f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (row.status == InstallmentStatus.PAID) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        localDigits(row.number.toString(), isPersian),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
            }
            if (!isLast) {
                Box(Modifier.width(2.dp).height(24.dp).background(scheme.outline.copy(alpha = 0.2f)))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.dueDate?.let { installmentDate(it, isPersian) }
                    ?: resources.getString(R.string.installment_number, localDigits(row.number.toString(), isPersian)),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (row.status == InstallmentStatus.NEXT) FontWeight.Bold else FontWeight.Normal
            )
            Text(
                resources.getString(
                    when {
                        row.status == InstallmentStatus.PAID -> R.string.installment_status_paid
                        row.status == InstallmentStatus.OVERDUE -> R.string.installment_status_overdue
                        row.paid > 0L -> R.string.installment_status_partial
                        row.status == InstallmentStatus.NEXT -> R.string.installment_status_next
                        else -> R.string.installment_status_upcoming
                    }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
        Text(amount, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
