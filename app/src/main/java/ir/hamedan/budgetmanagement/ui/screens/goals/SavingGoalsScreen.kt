package ir.hamedan.budgetmanagement.ui.screens.goals

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade

import ir.hamedan.budgetmanagement.ui.theme.AppSpacing

import ir.hamedan.budgetmanagement.ui.theme.fabClearance

import ir.hamedan.budgetmanagement.ui.theme.topBarClearance

import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import ir.hamedan.budgetmanagement.ui.components.AppBackTopBar

import ir.hamedan.budgetmanagement.ui.components.CountUpText
import ir.hamedan.budgetmanagement.ui.components.CountUpPairText
import androidx.compose.animation.core.Animatable
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.SuccessBottomSheet
import ir.hamedan.budgetmanagement.ui.components.SuccessSheetContent
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.components.showInfo
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.domain.ledger.GoalSchedule
import ir.hamedan.budgetmanagement.utils.DueDay
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.components.StatusBarAuroraBackground
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil

/**
 * VisualTransformation جهت تفکیک سه رقمی اعداد بدون دستکاری متن اصلی
 */
class CurrencyAmountInputVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val originalText = text.text
        if (originalText.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val formattedText = try {
            val parsed = originalText.toLong()
            NumberFormat.getNumberInstance(Locale.US).format(parsed)
        } catch (e: Exception) {
            originalText
        }

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                val digitsBefore = offset.coerceAtMost(originalText.length)
                var commasCount = 0
                val totalDigits = originalText.length

                for (i in 1..digitsBefore) {
                    val digitsFromRight = totalDigits - i
                    if (digitsFromRight > 0 && digitsFromRight % 3 == 0) {
                        commasCount++
                    }
                }
                return (digitsBefore + commasCount).coerceAtMost(formattedText.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 0) return 0
                val safeOffset = offset.coerceAtMost(formattedText.length)
                var commasBefore = 0
                for (i in 0 until safeOffset) {
                    if (formattedText[i] == ',') {
                        commasBefore++
                    }
                }
                return (safeOffset - commasBefore).coerceAtMost(originalText.length)
            }
        }

        return TransformedText(AnnotatedString(formattedText), offsetMapping)
    }
}

@Composable
fun SavingGoalsScreen(
    onBackClick: () -> Unit = {},
    // ساخت و ویرایش قلک در صفحه‌ی مرحله‌ایِ جداگانه انجام می‌شود (GoalEditorScreen)، نه دیالوگ.
    onAddGoalClick: () -> Unit = {},
    onEditGoalClick: (goalId: String) -> Unit = {},
    viewModel: SavingGoalsViewModel = appViewModel()
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isPersian = remember { LocaleHelper.getLanguage(context) == "fa" }

    val goalsListState by viewModel.savingGoals.collectAsState()
    val currencyUnit by CurrencySharedPreferences.currencyFlow.collectAsState()

    val numberFormatter = remember(isPersian) {
        NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US)
    }

    var goalToDelete by remember { mutableStateOf<SavingGoalEntity?>(null) }
    var goalForDeposit by remember { mutableStateOf<SavingGoalEntity?>(null) }
    var goalForWithdraw by remember { mutableStateOf<SavingGoalEntity?>(null) }
    // محتوای شیت موفقیت؛ null یعنی شیت نمایش داده نمی‌شود
    var successSheet by remember { mutableStateOf<SuccessSheetContent?>(null) }

    val goalsList = goalsListState ?: emptyList()
    val totalSaved = goalsList.sumOf { it.currentAmount }
    val totalTarget = goalsList.sumOf { it.targetAmount }

    val snackbarHostState = remember { SnackbarHostState() }

    // گوش دادن به خطای واریز
    LaunchedEffect(Unit) {
        viewModel.depositError.collect { message ->
            snackbarHostState.showError(message)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        StatusBarAuroraBackground()
        // ------------------ Main Content List ------------------
        if (goalsListState != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().scrollEdgeFade(),
                // تنظیم فاصله افقی برای کل لیست و آیتم‌ها
                contentPadding = PaddingValues(
                    start = AppDimens.ScreenHorizontal,
                    end = AppDimens.ScreenHorizontal,
                    top = topBarClearance(),
                    bottom = fabClearance()
                ),
                verticalArrangement = Arrangement.spacedBy(AppDimens.SectionSpacing)
            ) {
                // کارت خلاصه عملکرد کلی
                item {
                    val summaryShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), summaryShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), summaryShape)
                            .clip(summaryShape)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.goalbanner),
                            contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                            alpha = 0.12f
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Text(
                                text = resources.getString(R.string.saving_goals_total_savings),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))

                            val displayedSaved = if (currencyUnit == "IRR") totalSaved * 10 else totalSaved
                            val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.xlsx_exporter_toman))

                            CountUpText(
                                target = displayedSaved.toLong(),
                                key = "goals.totalSaved.$currencyUnit",
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                pivot = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f),
                                format = { "${numberFormatter.format(it)} $currencyText" }
                            )

                            Spacer(Modifier.height(12.dp))

                            val overallProgress = if (totalTarget > 0) (totalSaved / totalTarget).toFloat().coerceIn(0f, 1f) else 0f
                            val animatedOverallProgress by animateFloatAsState(targetValue = overallProgress, label = "OverallProgress")

                            LinearProgressIndicator(
                                progress = { animatedOverallProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            )

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = resources.getString(R.string.saving_goals_total_target),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val displayedTarget = if (currencyUnit == "IRR") totalTarget * 10 else totalTarget
                                CountUpText(
                                    target = displayedTarget.toLong(),
                                    key = "goals.totalTarget.$currencyUnit",
                                    format = { "${numberFormatter.format(it)} $currencyText" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // حالت خالی
                if (goalsList.isEmpty()) {
                    item {
                        val emptyCardShape = RoundedCornerShape(24.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), emptyCardShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), emptyCardShape)
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(painterResource(R.drawable.ic_goal), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = resources.getString(R.string.saving_goals_no_savings_goals_yet),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = resources.getString(R.string.saving_goals_start_saving_for_your_dreams),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Button(
                                    onClick = onAddGoalClick,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = resources.getString(R.string.saving_goals_create_first_goal),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(goalsList, key = { it.id }) { goal ->
                        SavingGoalItemCard(
                            goal = goal,
                            isPersian = isPersian,
                            currencyUnit = currencyUnit,
                            numberFormatter = numberFormatter,
                            onDepositClick = { goalForDeposit = goal },
                            onWithdrawClick = { goalForWithdraw = goal },
                            onEditClick = { onEditGoalClick(goal.id) },
                            onDeleteClick = { goalToDelete = goal }
                        )
                    }
                }
            }
        }

        // ------------------ Floating Header ------------------
        AppBackTopBar(
            title = resources.getString(R.string.saving_goals_savings_goals),
            onBack = onBackClick,
            backContentDescription = resources.getString(R.string.add_back),
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (goalsListState != null && goalsList.isNotEmpty()) {
            FloatingActionButton(
                onClick = onAddGoalClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(AppDimens.FabMargin)
                    .size(AppDimens.FabSize)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Goal", modifier = Modifier.size(28.dp))
            }
        }

        // ------------------ Countdown Snackbar Host ------------------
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

        // دیالوگ واریز
        goalForDeposit?.let { goal ->
            AmountActionDialog(
                title = resources.getString(R.string.saving_goals_deposit_to, goal.title),
                isPersian = isPersian,
                currencyUnit = currencyUnit,
                isDeposit = true,
                initialAmount = goal.monthlyAmount,
                onDismiss = { goalForDeposit = null },
                onConfirm = { amount ->
                    viewModel.deposit(goal.id, amount) { saved ->
                        if (saved) successSheet = goalDepositContent(goal.title, amount, currencyUnit, isPersian)
                    }
                    goalForDeposit = null
                }
            )
        }

        // دیالوگ برداشت
        goalForWithdraw?.let { goal ->
            AmountActionDialog(
                title = resources.getString(R.string.saving_goals_withdraw_from, goal.title),
                isPersian = isPersian,
                currencyUnit = currencyUnit,
                isDeposit = false,
                onDismiss = { goalForWithdraw = null },
                onConfirm = { amount ->
                    viewModel.withdraw(goal.id, amount) { saved ->
                        if (saved) successSheet = goalWithdrawContent(goal.title, amount, currencyUnit, isPersian)
                    }
                    goalForWithdraw = null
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

        // ------------------ Delete Dialog ------------------
        goalToDelete?.let { goal ->
            // 0 = بدون فشار، 1 = دکمه‌ی اول در حال نگه‌داشتن، 2 = دکمه‌ی دوم در حال نگه‌داشتن
            var holdingMode by remember { mutableStateOf(0) }
            val isPressed = holdingMode != 0
            val dialogShape = RoundedCornerShape(28.dp)
            val hasBalance = goal.currentAmount > 0L
            val displayBalance = if (currencyUnit == "IRR") goal.currentAmount * 10L else goal.currentAmount
            val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.xlsx_exporter_toman))

            val cancelWeight by animateFloatAsState(
                targetValue = if (isPressed) 0.001f else 1f,
                animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                label = "CancelWeight"
            )

            // سیستم Undo: بدون تغییر؛ حذف انجام می‌شود، اسنک‌بار «بازگردانی» نمایش داده می‌شود
            // و در صورت نزدن Undo، حذف نهایی (commitDelete) ثبت می‌شود.
            fun finishDelete(addToBalance: Boolean) {
                holdingMode = 0
                val targetGoal = goal
                viewModel.deleteNonEmptyGoal(targetGoal, addToBalance)
                goalToDelete = null
                coroutineScope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.saving_goals_goal_deleted, targetGoal.title),
                        actionLabel = resources.getString(R.string.budget_limit_undo),
                        duration = SnackbarDuration.Indefinite
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restore(targetGoal)
                    } else {
                        viewModel.commitDelete(targetGoal)
                    }
                }
            }

            Dialog(onDismissRequest = { if (!isPressed) goalToDelete = null }) {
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
                            text = resources.getString(R.string.saving_goals_delete_goal),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (hasBalance) {
                            Text(
                                text = resources.getString(R.string.saving_goals_has_a_balance_choose_whether, goal.title),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        text = resources.getString(R.string.saving_goals_goal_balance),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    CountUpText(
                                        target = displayBalance.toLong(),
                                        key = "goals.balance.${goal.id}.$currencyUnit",
                                        format = { "${numberFormatter.format(it)} $currencyText" },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HoldToConfirmButton(
                                    label = resources.getString(R.string.saving_goals_add_to_balance_delete),
                                    holdingLabel = resources.getString(R.string.budget_limit_deleting),
                                    icon = Icons.Default.Delete,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    enabled = holdingMode == 0 || holdingMode == 1,
                                    onHoldChange = { holding -> holdingMode = if (holding) 1 else 0 },
                                    onConfirmed = { finishDelete(addToBalance = true) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                HoldToConfirmButton(
                                    label = resources.getString(R.string.saving_goals_delete_without_adding_to_balance),
                                    holdingLabel = resources.getString(R.string.budget_limit_deleting),
                                    icon = Icons.Default.Delete,
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    enabled = holdingMode == 0 || holdingMode == 2,
                                    onHoldChange = { holding -> holdingMode = if (holding) 2 else 0 },
                                    onConfirmed = { finishDelete(addToBalance = false) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = { goalToDelete = null },
                                    enabled = !isPressed,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(resources.getString(R.string.biometric_reminder_sheet_cancel), maxLines = 1)
                                }
                            }

                            Text(
                                text = resources.getString(R.string.saving_goals_press_and_hold_a_delete),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = resources.getString(R.string.saving_goals_are_you_sure_you_want, goal.title),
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
                                        onClick = { goalToDelete = null },
                                        modifier = Modifier
                                            .weight(cancelWeight)
                                            .heightIn(min = 48.dp)
                                            .padding(end = (12 * cancelWeight).dp),
                                        shape = RoundedCornerShape(16.dp),
                                        enabled = !isPressed
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(resources.getString(R.string.biometric_reminder_sheet_cancel), maxLines = 1)
                                        }
                                    }
                                }

                                HoldToConfirmButton(
                                    label = resources.getString(R.string.saving_goals_hold_to_delete),
                                    holdingLabel = resources.getString(R.string.budget_limit_deleting),
                                    icon = Icons.Default.Delete,
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    enabled = true,
                                    onHoldChange = { holding -> holdingMode = if (holding) 1 else 0 },
                                    onConfirmed = { finishDelete(addToBalance = false) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * دکمه‌ی «نگه‌دار تا تأیید شود» (۱.۵ ثانیه) با نوار پیشرفت؛ همان رفتار دکمه‌ی حذف قلک خالی،
 * به‌صورت مشترک برای همه‌ی حالت‌های دیالوگ حذف.
 */
@Composable
private fun HoldToConfirmButton(
    label: String,
    holdingLabel: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onHoldChange: (Boolean) -> Unit,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 1500 else 300,
            easing = LinearEasing
        ),
        label = "HoldProgress"
    )
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnHoldChange by rememberUpdatedState(onHoldChange)

    LaunchedEffect(progress) {
        if (progress >= 1f && isPressed) {
            isPressed = false
            onConfirmed()
        }
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        if (currentEnabled) {
                            isPressed = true
                            currentOnHoldChange(true)
                            tryAwaitRelease()
                            isPressed = false
                            currentOnHoldChange(false)
                        }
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = contentColor)
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isPressed) holdingLabel else label,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SavingGoalItemCard(
    goal: SavingGoalEntity,
    isPersian: Boolean,
    currencyUnit: String,
    numberFormatter: NumberFormat,
    onDepositClick: () -> Unit,
    onWithdrawClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val resources = LocalResources.current
    val cardShape = RoundedCornerShape(20.dp)

    val progress = if (goal.targetAmount > 0L) (goal.currentAmount.toDouble() / goal.targetAmount.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(targetValue = progress, label = "GoalProgress")
    val percentText = (progress * 100).toInt()

    val currencyText = if (currencyUnit == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.xlsx_exporter_toman))
    val currentDisp = if (currencyUnit == "IRR") goal.currentAmount * 10 else goal.currentAmount
    val targetDisp = if (currencyUnit == "IRR") goal.targetAmount * 10 else goal.targetAmount

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), cardShape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), cardShape)
            .clip(cardShape)
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = goal.icon, fontSize = 26.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row {
                    IconButton(onClick = onEditClick, modifier = Modifier.minimumInteractiveComponentSize().size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick, modifier = Modifier.minimumInteractiveComponentSize().size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CountUpPairText(
                    first = currentDisp.toLong(), firstKey = "goals.card.${goal.id}.cur.$currencyUnit",
                    second = targetDisp.toLong(), secondKey = "goals.card.${goal.id}.tgt.$currencyUnit",
                    format = { a, b -> "${numberFormatter.format(a)} / ${numberFormatter.format(b)} $currencyText" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$percentText%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            )

            if (goal.monthlyAmount > 0) {
                val monthlyDisp = if (currencyUnit == "IRR") goal.monthlyAmount * 10 else goal.monthlyAmount
                CountUpText(
                    target = monthlyDisp.toLong(),
                    key = "goals.card.${goal.id}.monthly.$currencyUnit",
                    format = { v ->
                        resources.getString(R.string.saving_goals_monthly, numberFormatter.format(v), currencyText)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GoalScheduleLines(goal, isPersian)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDepositClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(resources.getString(R.string.saving_goals_deposit), style = MaterialTheme.typography.bodySmall)
                }

                OutlinedButton(
                    onClick = onWithdrawClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(resources.getString(R.string.saving_goals_withdraw), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Day and time of the automatic deposit, and when the next one happens. */
@Composable
private fun GoalScheduleLines(goal: SavingGoalEntity, isPersian: Boolean) {
    val resources = LocalResources.current
    val zone = java.time.ZoneId.systemDefault()
    val now = java.time.Instant.now()
    val next = GoalSchedule.nextDue(goal, now, zone)
    val summary = if (GoalSchedule.hasExplicitSchedule(goal)) {
        resources.getString(
            if (DueDay.isJalali(goal.depositDay)) R.string.goal_schedule_summary_jalali
            else R.string.goal_schedule_summary_gregorian,
            localDigits(DueDay.dayOf(goal.depositDay).toString(), isPersian),
            formatDepositTime(goal.depositMinute, isPersian)
        )
    } else {
        resources.getString(
            R.string.goal_schedule_legacy,
            localDigits(creationDate(goal).dayOfMonth.toString(), isPersian)
        )
    }
    Text(
        text = resources.getString(R.string.goal_schedule_card, summary),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary
    )
    if (next != null) {
        Text(
            // A moment in the past is still waiting, usually for enough balance.
            text = if (!next.atZone(zone).toInstant().isAfter(now)) {
                resources.getString(R.string.goal_schedule_waiting)
            } else {
                resources.getString(R.string.goal_schedule_next, formatScheduleDate(next, isPersian))
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AmountActionDialog(
    title: String,
    isPersian: Boolean,
    currencyUnit: String,
    isDeposit: Boolean,
    initialAmount: Long = 0L,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long) -> Unit
) {
    val resources = LocalResources.current
    val maxDigits = 12
    val initialRaw = remember(initialAmount, currencyUnit) {
        if (initialAmount <= 0) ""
        else {
            val amount = if (currencyUnit == "IRR") (initialAmount * 10L).toLong() else initialAmount
            amount.toString()
        }
    }
    var rawAmount by remember { mutableStateOf(initialRaw) }

    Dialog(onDismissRequest = onDismiss) {
        val dialogShape = RoundedCornerShape(28.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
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
                        .size(52.dp)
                        .background(
                            if (isDeposit) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDeposit) Icons.Default.Add else Icons.Default.Remove,
                        contentDescription = null,
                        tint = if (isDeposit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                val labelCurrency = if (currencyUnit == "IRR") (resources.getString(R.string.saving_goals_amount_rial)) else (resources.getString(R.string.saving_goals_amount_toman))

                OutlinedTextField(
                    value = rawAmount,
                    onValueChange = { input ->
                        val digitsOnly = input.filter { it.isDigit() }
                        if (digitsOnly.length <= maxDigits) {
                            rawAmount = digitsOnly
                        }
                    },
                    label = { Text(labelCurrency) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = CurrencyAmountInputVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(resources.getString(R.string.biometric_reminder_sheet_cancel))
                        }
                    }

                    Button(
                        onClick = {
                            val cleanNumber = rawAmount.toLongOrNull() ?: 0L
                            val finalAmountInToman = if (currencyUnit == "IRR") cleanNumber / 10L else cleanNumber
                            onConfirm(finalAmountInToman)
                        },
                        enabled = (rawAmount.toLongOrNull() ?: 0L) > 0L,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDeposit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(resources.getString(R.string.saving_goals_confirm), fontWeight = FontWeight.Bold)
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

internal fun goalCreatedContent(
    title: String,
    targetAmountToman: Long,
    currencyUnit: String,
    isPersian: Boolean
): SuccessSheetContent {
    val target = formatSuccessAmountFromToman(targetAmountToman, currencyUnit, isPersian)
    return if (isPersian) {
        SuccessSheetContent(
            title = "قلک ساخته شد",
            message = "قلک «$title» با هدف $target ساخته شد و آماده‌ی پس‌انداز است.",
            hint = "از همین حالا می‌توانید به آن واریز کنید."
        )
    } else {
        SuccessSheetContent(
            title = "Savings goal created",
            message = "“$title” was created with a target of $target and is ready for saving.",
            hint = "You can start depositing right away."
        )
    }
}

internal fun goalUpdatedContent(title: String, isPersian: Boolean): SuccessSheetContent =
    if (isPersian) {
        SuccessSheetContent(
            title = "قلک به‌روزرسانی شد",
            message = "تغییرات قلک «$title» با موفقیت ذخیره شد."
        )
    } else {
        SuccessSheetContent(
            title = "Savings goal updated",
            message = "Your changes to “$title” were saved successfully."
        )
    }

private fun goalDepositContent(
    title: String,
    amountToman: Long,
    currencyUnit: String,
    isPersian: Boolean
): SuccessSheetContent {
    val amount = formatSuccessAmountFromToman(amountToman, currencyUnit, isPersian)
    return if (isPersian) {
        SuccessSheetContent(
            title = "واریز ثبت شد",
            message = "مبلغ $amount با موفقیت به قلک «$title» واریز شد.",
            hint = "موجودی حساب و قلک شما به‌روز است."
        )
    } else {
        SuccessSheetContent(
            title = "Deposit recorded",
            message = "$amount was deposited into “$title” successfully.",
            hint = "Your account and goal balances are up to date."
        )
    }
}

private fun goalWithdrawContent(
    title: String,
    amountToman: Long,
    currencyUnit: String,
    isPersian: Boolean
): SuccessSheetContent {
    val amount = formatSuccessAmountFromToman(amountToman, currencyUnit, isPersian)
    return if (isPersian) {
        SuccessSheetContent(
            title = "برداشت ثبت شد",
            message = "مبلغ $amount از قلک «$title» برداشت و به موجودی حساب شما اضافه شد.",
            hint = "موجودی حساب و قلک شما به‌روز است."
        )
    } else {
        SuccessSheetContent(
            title = "Withdrawal recorded",
            message = "$amount was withdrawn from “$title” and added back to your account balance.",
            hint = "Your account and goal balances are up to date."
        )
    }
}