package ir.hamedan.budgetmanagement.ui.screens.debtCredit

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade

import ir.hamedan.budgetmanagement.ui.theme.AppSpacing

import ir.hamedan.budgetmanagement.ui.theme.fabClearance

import ir.hamedan.budgetmanagement.ui.theme.topBarClearance

import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import ir.hamedan.budgetmanagement.ui.components.AppBackTopBar

import ir.hamedan.budgetmanagement.ui.components.CountUpText

import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.showError
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import ir.hamedan.budgetmanagement.utils.InstallmentSchedule
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.ui.components.AppLogoIcon
import ir.hamedan.budgetmanagement.ui.components.StatusBarAuroraBackground
import ir.hamedan.budgetmanagement.ui.components.SuccessBottomSheet
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.screens.goals.localDigits
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import ir.hamedan.budgetmanagement.ui.screens.goals.AmountActionDialog
import ir.hamedan.budgetmanagement.ui.screens.debtCredit.DebtCreditViewModel
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtCreditScreen(
    onBackClick: () -> Unit = {},
    onAddClick: () -> Unit = {},
    onEditClick: (String) -> Unit = {},
    viewModel: DebtCreditViewModel = appViewModel()
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isPersian = remember { LocaleHelper.getLanguage(context) == "fa" }
    val debtCreditList by viewModel.debtCreditList.collectAsState()
    val currencyUnit by CurrencySharedPreferences.currencyFlow.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.errorMessage.collect { msg ->
            snackbarHostState.showError(msg)
        }
    }

    var itemToDelete by remember { mutableStateOf<DebtCreditEntity?>(null) }
    var itemForDeposit by remember { mutableStateOf<DebtCreditEntity?>(null) }
    var itemForWithdraw by remember { mutableStateOf<DebtCreditEntity?>(null) }
    var itemForSettlement by remember { mutableStateOf<DebtCreditEntity?>(null) }

    // Installment sheet: only the id is kept, so it always shows the record as it is now.
    var planId by rememberSaveable { mutableStateOf<String?>(null) }
    var planStartsOnPayment by rememberSaveable { mutableStateOf(false) }

    // محتوای شیت موفقیت؛ null یعنی شیت نمایش داده نمی‌شود
    var successSheet by remember { mutableStateOf<SuccessSheetContent?>(null) }

    var filter by rememberSaveable { mutableStateOf(DebtFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var showSettled by rememberSaveable { mutableStateOf(false) }
    val searchable = debtCreditList.size > 4
    val totals = remember(debtCreditList) { debtTotals(debtCreditList) }
    val (openItems, settledItems) = remember(debtCreditList, filter, query, searchable) {
        arrangeDebts(debtCreditList, filter, if (searchable) query else "")
    }
    // With nothing open, the settled records are what there is to see.
    val settledExpanded = showSettled || openItems.isEmpty()

    val recordCard: @Composable (DebtCreditEntity) -> Unit = { item ->
        val schedule = remember(item) { InstallmentSchedule.of(item) }
        if (schedule != null) {
            InstallmentRecordCard(
                item = item,
                schedule = schedule,
                isPersian = isPersian,
                currencyUnit = currencyUnit,
                onPayClick = { planStartsOnPayment = true; planId = item.id },
                onDetailsClick = { planStartsOnPayment = false; planId = item.id },
                onEditClick = { onEditClick(item.id) },
                onDeleteClick = { itemToDelete = item }
            )
        } else {
            DebtRecordCard(
                item = item,
                isPersian = isPersian,
                currencyUnit = currencyUnit,
                onDepositClick = { itemForDeposit = item },
                onWithdrawClick = { itemForWithdraw = item },
                onEditClick = { onEditClick(item.id) },
                onDeleteClick = { itemToDelete = item },
                onToggleSettled = {
                    if (item.isSettled) viewModel.toggleSettled(item.id, true)
                    else itemForSettlement = item
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        StatusBarAuroraBackground()
        LazyColumn(
            modifier = Modifier.fillMaxSize().scrollEdgeFade(),
            contentPadding = PaddingValues(
                start = AppDimens.ScreenHorizontal,
                end = AppDimens.ScreenHorizontal,
                top = topBarClearance(),
                bottom = fabClearance()
            ),
            verticalArrangement = Arrangement.spacedBy(AppDimens.ItemSpacing)
        ) {
            if (debtCreditList.isEmpty()) {
                item {
                    val emptyCardShape = RoundedCornerShape(28.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                                emptyCardShape
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                                emptyCardShape
                            )
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(painterResource(R.drawable.ic_debtcredit), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = resources.getString(R.string.debt_credit_no_debts_or_credits_yet),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = resources.getString(R.string.debt_credit_start_tracking_your_debts_and),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = onAddClick,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = resources.getString(R.string.debt_credit_add_new_record),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "hero") { DebtBalanceHero(totals, currencyUnit, isPersian) }
                item(key = "filters") { DebtFilterTabs(filter) { filter = it } }
                if (searchable) {
                    item(key = "search") {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(resources.getString(R.string.debt_list_search)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
                items(openItems, key = { it.id }) { recordCard(it) }
                if (openItems.isEmpty() && settledItems.isEmpty()) {
                    item(key = "none") {
                        Text(
                            resources.getString(R.string.debt_list_no_match),
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (settledItems.isNotEmpty()) {
                    item(key = "settled") {
                        SettledHeader(localDigits(settledItems.size.toString(), isPersian), settledExpanded) {
                            showSettled = !showSettled
                        }
                    }
                    if (settledExpanded) items(settledItems, key = { it.id }) { recordCard(it) }
                }
            }
        }

        AppBackTopBar(
            title = resources.getString(R.string.debt_credit_debts_credits),
            onBack = onBackClick,
            backContentDescription = resources.getString(R.string.add_back),
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (debtCreditList.isNotEmpty()) {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(AppDimens.FabMargin)
                    .size(AppDimens.FabSize)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Record", modifier = Modifier.size(28.dp))
            }
        }

        AppSnackbarHost(
            hostState = snackbarHostState,
            isPersian = isPersian,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = AppDimens.SnackbarGap + AppSpacing.Xs,
                    start = AppDimens.SnackbarHorizontal,
                    end = AppDimens.SnackbarHorizontal
                )
        )

        val planItem = debtCreditList.firstOrNull { it.id == planId }
        val planSchedule = remember(planItem) { planItem?.let { InstallmentSchedule.of(it) } }
        if (planItem != null && planSchedule != null) {
            val item = planItem
            val schedule = planSchedule
            val payments by remember(item.id) { viewModel.payments(item.id) }
                .collectAsState(initial = emptyList())
            InstallmentSheet(
                item = item,
                schedule = schedule,
                payments = payments,
                currencyUnit = currencyUnit,
                isPersian = isPersian,
                startOnPayment = planStartsOnPayment,
                // The sheet closes before the result, so an error message is never hidden behind it.
                onPay = { amount ->
                    planId = null
                    viewModel.payInstallment(item.id, amount) { saved ->
                        if (saved) {
                            successSheet = debtCreditPaymentContent(
                                type = item.type,
                                personName = item.personName,
                                amountToman = amount,
                                currencyUnit = currencyUnit,
                                isPersian = isPersian
                            )
                        }
                    }
                },
                onUndoLast = {
                    planId = null
                    viewModel.undoLastPayment(item.id)
                },
                onSettle = {
                    planId = null
                    itemForSettlement = item
                },
                onCorrect = {
                    planId = null
                    itemForWithdraw = item
                },
                onDismiss = { planId = null }
            )
        }

        itemForDeposit?.let { item ->
            AmountActionDialog(
                title = resources.getString(R.string.debt_credit_deposit_for, item.personName),
                isPersian = isPersian,
                currencyUnit = currencyUnit,
                isDeposit = true,
                onDismiss = { itemForDeposit = null },
                onConfirm = { amount ->
                    viewModel.deposit(item.id, amount) { saved ->
                        if (saved) {
                            successSheet = debtCreditPaymentContent(
                                type = item.type,
                                personName = item.personName,
                                amountToman = amount,
                                currencyUnit = currencyUnit,
                                isPersian = isPersian
                            )
                        }
                    }
                    itemForDeposit = null
                }
            )
        }

        itemForSettlement?.let { item ->
            val remaining = (item.totalAmount - item.paidAmount).coerceAtLeast(0L)
            val isDebt = item.type == "DEBT"
            val accent = if (isDebt) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

            Dialog(onDismissRequest = { itemForSettlement = null }) {
                ThemedDialogCard {
                    DialogIconBadge(
                        icon = AppLogoIcon,
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = resources.getString(R.string.debt_credit_settle, item.personName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = resources.getString(R.string.debt_credit_remaining_balance),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CountUpText(
                                target = remaining,
                                key = "debt.${item.id}.detailRemaining.$currencyUnit",
                                format = { formatDebtCreditAmount(it, currencyUnit, isPersian) },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Text(
                        text = resources.getString(R.string.debt_credit_confirming_will_record_the_remaining, if (isDebt) "withdrawal" else "income", if (isDebt) "برداشت" else "واریز"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { itemForSettlement = null },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(resources.getString(R.string.biometric_reminder_sheet_cancel), maxLines = 1)
                        }
                        Button(
                            onClick = {
                                viewModel.settleWithRemainingBalance(item.id)
                                itemForSettlement = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = resources.getString(R.string.debt_credit_settle_2),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        itemForWithdraw?.let { item ->
            AmountActionDialog(
                title = resources.getString(R.string.debt_credit_withdraw_for, item.personName),
                isPersian = isPersian,
                currencyUnit = currencyUnit,
                isDeposit = false,
                onDismiss = { itemForWithdraw = null },
                onConfirm = { amount ->
                    viewModel.withdraw(item.id, amount) { saved ->
                        if (saved) {
                            successSheet = debtCreditAdjustmentContent(
                                type = item.type,
                                personName = item.personName,
                                amountToman = amount,
                                currencyUnit = currencyUnit,
                                isPersian = isPersian
                            )
                        }
                    }
                    itemForWithdraw = null
                }
            )
        }

        // ------------------ شیت موفقیت (تمام‌صفحه) ------------------
        successSheet?.let { content ->
            SuccessBottomSheet(
                content = content,
                isPersian = isPersian,
                onDismiss = { successSheet = null }
            )
        }

        itemToDelete?.let { item ->
            var isPressed by remember { mutableStateOf(false) }
            val dialogShape = RoundedCornerShape(28.dp)

            val cancelWeight by animateFloatAsState(
                targetValue = if (isPressed) 0.001f else 1f,
                animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                label = "CancelWeight"
            )

            val progress by animateFloatAsState(
                targetValue = if (isPressed) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (isPressed) 1500 else 300,
                    easing = LinearEasing
                ),
                label = "HoldProgress"
            )

            LaunchedEffect(progress) {
                if (progress >= 1f && isPressed) {
                    isPressed = false
                    val targetItem = item
                    viewModel.softDelete(targetItem)
                    itemToDelete = null

                    coroutineScope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = resources.getString(R.string.debt_credit_record_for_deleted, targetItem.personName),
                            actionLabel = resources.getString(R.string.budget_limit_undo),
                            duration = SnackbarDuration.Indefinite
                        )

                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restore(targetItem)
                        } else {
                            viewModel.commitDelete(targetItem.id)
                        }
                    }
                }
            }

            Dialog(onDismissRequest = { itemToDelete = null }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
                            shape = dialogShape
                        )
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                            shape = dialogShape
                        )
                        .clip(dialogShape)
                        .padding(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Text(
                            text = resources.getString(R.string.debt_credit_delete_record),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = resources.getString(R.string.debt_credit_are_you_sure_you_want, item.personName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (cancelWeight > 0.01f) {
                                OutlinedButton(
                                    onClick = { itemToDelete = null },
                                    modifier = Modifier
                                        .weight(cancelWeight)
                                        .heightIn(min = 48.dp)
                                        .padding(end = (12 * cancelWeight).dp),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = resources.getString(R.string.biometric_reminder_sheet_cancel),
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.error)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                isPressed = true
                                                tryAwaitRelease()
                                                isPressed = false
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (progress > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(progress.coerceAtLeast(0.001f))
                                            .background(Color.White.copy(alpha = 0.25f))
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onError
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isPressed) {
                                            resources.getString(R.string.budget_limit_deleting)
                                        } else {
                                            resources.getString(R.string.draft_components_delete)
                                        },
                                        color = MaterialTheme.colorScheme.onError,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// متن شیت‌های موفقیت
// ---------------------------------------------------------------------------

private fun debtCreditPaymentContent(
    type: String,
    personName: String,
    amountToman: Long,
    currencyUnit: String,
    isPersian: Boolean
): SuccessSheetContent {
    val amount = formatSuccessAmountFromToman(amountToman, currencyUnit, isPersian)
    val isDebt = type == "DEBT"
    return if (isPersian) {
        SuccessSheetContent(
            title = if (isDebt) "پرداخت ثبت شد" else "دریافتی ثبت شد",
            message = if (isDebt) "پرداخت مبلغ $amount به «$personName» با موفقیت ثبت شد."
            else "دریافت مبلغ $amount از «$personName» با موفقیت ثبت شد.",
            hint = "موجودی حساب و مانده‌ی این مورد به‌روز است."
        )
    } else {
        SuccessSheetContent(
            title = if (isDebt) "Payment recorded" else "Amount received",
            message = if (isDebt) "Your payment of $amount to “$personName” was recorded successfully."
            else "The $amount received from “$personName” was recorded successfully.",
            hint = "Your account balance and the remaining amount are up to date."
        )
    }
}

private fun debtCreditAdjustmentContent(
    type: String,
    personName: String,
    amountToman: Long,
    currencyUnit: String,
    isPersian: Boolean
): SuccessSheetContent {
    val amount = formatSuccessAmountFromToman(amountToman, currencyUnit, isPersian)
    val isDebt = type == "DEBT"
    return if (isPersian) {
        SuccessSheetContent(
            title = "اصلاح ثبت شد",
            message = if (isDebt) "مبلغ $amount از پرداخت‌های ثبت‌شده برای «$personName» کسر شد."
            else "مبلغ $amount از دریافتی‌های ثبت‌شده از «$personName» کسر شد.",
            hint = "موجودی حساب و مانده‌ی این مورد به‌روز است."
        )
    } else {
        SuccessSheetContent(
            title = "Adjustment recorded",
            message = if (isDebt) "$amount was deducted from the payments recorded for “$personName”."
            else "$amount was deducted from the amounts recorded as received from “$personName”.",
            hint = "Your account balance and the remaining amount are up to date."
        )
    }
}

/** کارت یکپارچه دیالوگ‌ها؛ هم‌رنگ و هم‌فرم با دیالوگ حذف (surfaceVariant، گوشه ۲۸، حاشیه ظریف). */
@Composable
private fun ThemedDialogCard(content: @Composable ColumnScope.() -> Unit) {
    val dialogShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f), dialogShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), dialogShape)
            .clip(dialogShape)
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

@Composable
private fun DialogIconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(tint.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
    }
}

private fun formatDebtCreditAmount(amountInToman: Long, currencyUnit: String, isPersian: Boolean): String {
    val displayedAmount = MoneyContract.displayFromStorage(amountInToman, currencyUnit)
    val locale = if (isPersian) Locale("fa", "IR") else Locale.US
    val unit = when {
        currencyUnit == MoneyContract.DISPLAY_RIAL && isPersian -> "ریال"
        currencyUnit == MoneyContract.DISPLAY_RIAL -> "Rial"
        isPersian -> "تومان"
        else -> "Toman"
    }
    return "${NumberFormat.getNumberInstance(locale).format(displayedAmount)} $unit"
}
