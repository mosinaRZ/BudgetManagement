package ir.hamedan.budgetmanagement.ui.screens.add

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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import ir.hamedan.budgetmanagement.ui.components.rememberVoiceInputLauncher
import androidx.compose.material.icons.filled.MicNone
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.ui.components.VoiceInputButton
import ir.hamedan.budgetmanagement.utils.StringMapper

// -----------------------------------------------------------------------------
// مرحله ۱: مبلغ
// -----------------------------------------------------------------------------

@Composable
internal fun AmountStep(
    form: AddTransactionFormState,
    accent: Color,
    onAccent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    onSetType: (Boolean) -> Unit,
    onVoiceResult: (String) -> Unit,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val haptics = LocalHapticFeedback.current
    // در ریال، میانبرها ده برابر می‌شوند تا همان ارزش را داشته باشند.
    val unitFactor = if (currencyUnit == "IRR") 10L else 1L
    val quickDeltas = remember(unitFactor) { listOf(10_000L, 50_000L, 100_000L).map { it * unitFactor } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        TypeToggle(isExpense = form.isExpense, isPersian = isPersian, onSetType = onSetType)

        Spacer(Modifier.height(10.dp))

        VoicePill(isPersian = isPersian, accent = accent, onResult = onVoiceResult)

        Spacer(Modifier.height(12.dp))

        Text(
            text = if (form.isExpense) {
                resources.getString(R.string.add_transaction_how_much_did_you_spend)
            } else {
                resources.getString(R.string.add_transaction_how_much_did_you_earn)
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            AmountHero(form = form, accent = accent, currencyUnit = currencyUnit, isPersian = isPersian)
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
                            form.amount = addToAmount(form.amount, delta)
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
            onDigits = { digits -> form.amount = appendDigits(form.amount, digits) },
            onBackspace = { form.amount = form.amount.dropLast(1) },
            onClear = { form.amount = "" }
        )

        Spacer(Modifier.height(12.dp))

        PrimaryActionButton(
            text = resources.getString(R.string.add_transaction_continue),
            enabled = form.hasAmount,
            accent = accent,
            onAccent = onAccent,
            onClick = onContinue
        )
        Spacer(Modifier.height(16.dp))
    }
}

/** ثبت با یک جمله: «ناهار ۲۵۰ هزار تومان». کل ردیف لمس‌پذیر است، نه فقط آیکن میکروفون. */
@Composable
internal fun VoicePill(isPersian: Boolean, accent: Color, onResult: (String) -> Unit) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val launchSpeech = rememberVoiceInputLauncher(
        onResult = onResult,
        language = if (isPersian) "fa-IR" else "en-US"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.2f), shape)
            .clickable(
                role = Role.Button,
                onClickLabel = resources.getString(R.string.add_transaction_start_voice_input),
                onClick = launchSpeech
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = resources.getString(R.string.add_transaction_say_lunch_25k),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.MicNone,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
internal fun TypeToggle(isExpense: Boolean, isPersian: Boolean, onSetType: (Boolean) -> Unit) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    TwoOptionToggle(
        firstLabel = resources.getString(R.string.add_transaction_expense),
        secondLabel = resources.getString(R.string.add_transaction_income),
        firstSelected = isExpense,
        firstColor = scheme.tertiary,
        onFirstColor = scheme.onTertiary,
        secondColor = scheme.primary,
        onSecondColor = scheme.onPrimary,
        onSelectFirst = { onSetType(true) },
        onSelectSecond = { onSetType(false) }
    )
}

/** کلید دوحالتی هم‌شکل با کلید «هزینه/درآمد»؛ برای جریان‌های دیگر (مثل بدهی/طلب) هم استفاده می‌شود. */
@Composable
internal fun TwoOptionToggle(
    firstLabel: String,
    secondLabel: String,
    firstSelected: Boolean,
    firstColor: Color,
    onFirstColor: Color,
    secondColor: Color,
    onSecondColor: Color,
    onSelectFirst: () -> Unit,
    onSelectSecond: () -> Unit
) {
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
        ToggleSegment(
            label = firstLabel,
            selected = firstSelected,
            selectedColor = firstColor,
            onSelectedColor = onFirstColor,
            onClick = onSelectFirst,
            modifier = Modifier.weight(1f)
        )
        ToggleSegment(
            label = secondLabel,
            selected = !firstSelected,
            selectedColor = secondColor,
            onSelectedColor = onSecondColor,
            onClick = onSelectSecond,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun ToggleSegment(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onSelectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) selectedColor else Color.Transparent,
        animationSpec = tween(250),
        label = "segmentBg"
    )
    val content by animateColorAsState(
        targetValue = if (selected) onSelectedColor else scheme.onSurfaceVariant,
        animationSpec = tween(250),
        label = "segmentFg"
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

/** عدد بزرگ مبلغ، واحد و مبلغ به حروف. */
@Composable
internal fun AmountHero(
    form: AddTransactionFormState,
    accent: Color,
    currencyUnit: String,
    isPersian: Boolean
) = AmountHero(amount = form.amount, accent = accent, currencyUnit = currencyUnit, isPersian = isPersian)

/** همان [AmountHero] برای هر فرمی که مبلغ را به‌صورت رشته‌ی ارقام نگه می‌دارد (تراکنش، بدهی/طلب، سقف بودجه). */
@Composable
internal fun AmountHero(
    amount: String,
    accent: Color,
    currencyUnit: String,
    isPersian: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val amountValue = amount.toLongOrNull() ?: 0L
    val isEmpty = amount.isEmpty()
    val display = formatNumber(amountValue, isPersian)
    // اندازه‌ی فونت با طول عدد کم می‌شود تا ۱۲ رقم هم در یک خط جا شود.
    val fontSize = when {
        display.length <= 8 -> 56.sp
        display.length <= 11 -> 46.sp
        display.length <= 14 -> 38.sp
        else -> 32.sp
    }

    val pop = remember { Animatable(1f) }
    LaunchedEffect(amount) {
        if (amount.isNotEmpty()) {
            pop.snapTo(1.05f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    val words = amountInWords(amountValue, currencyUnit, isPersian)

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
    }
}

/** کیبورد عددی اختصاصی؛ همیشه چپ‌به‌راست چیده می‌شود تا ۱ ۲ ۳ در هر زبانی یکسان باشد. */
@Composable
internal fun NumericKeypad(
    isPersian: Boolean,
    onDigits: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    val resources = LocalResources.current
    val rows = remember {
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("000", "0", "⌫")
        )
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        val isBackspace = key == "⌫"
                        KeypadKey(
                            label = if (isBackspace) key else if (isPersian) TransactionShareFormatter.toPersianDigits(key) else key,
                            description = if (isBackspace) resources.getString(R.string.add_transaction_delete) else null,
                            onClick = { if (isBackspace) onBackspace() else onDigits(key) },
                            onLongClick = if (isBackspace) onClear else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KeypadKey(
    label: String,
    description: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceVariant.copy(alpha = 0.5f))
            .combinedClickable(
                onClickLabel = description,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = onLongClick?.let { action ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        action()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface
        )
    }
}

// -----------------------------------------------------------------------------
// مرحله ۲: دسته‌بندی
// -----------------------------------------------------------------------------

@Composable
internal fun CategoryStep(
    form: AddTransactionFormState,
    categories: List<CategoryEntity>,
    accent: Color,
    onAccent: Color,
    isPersian: Boolean,
    onTitleChanged: (String) -> Unit,
    onCategoryPicked: (CategoryEntity) -> Unit,
    onManage: () -> Unit,
    onContinue: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val titleFocus = remember { FocusRequester() }
    // خطا فقط بعد از زدن «ادامه» با عنوان خالی نشان داده می‌شود، نه از همان اول.
    var showTitleError by remember { mutableStateOf(false) }
    var showCategoryError by remember { mutableStateOf(false) }

    fun updateTitle(input: String) {
        onTitleChanged(input)
        if (input.isNotBlank()) showTitleError = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Text(
            text = if (form.isExpense) {
                resources.getString(R.string.add_transaction_what_was_it_for)
            } else {
                resources.getString(R.string.add_transaction_where_did_it_come_from)
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = form.title,
            onValueChange = ::updateTitle,
            label = { Text(resources.getString(R.string.add_transaction_title)) },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(titleFocus),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            isError = showTitleError,
            supportingText = if (showTitleError) {
                {
                    Text(
                        resources.getString(R.string.add_transaction_you_forgot_the_title_add)
                    )
                }
            } else {
                null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                focusedLabelColor = accent,
                cursorColor = accent
            ),
            trailingIcon = {
                VoiceInputButton(
                    onResult = { spoken -> updateTitle(spoken.take(40)) },
                    language = if (isPersian) "fa-IR" else "en-US"
                )
            }
        )

        if (showCategoryError) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = resources.getString(R.string.add_transaction_pick_a_category),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.error
            )
        }

        Spacer(Modifier.height(8.dp))

        if (categories.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = resources.getString(R.string.add_transaction_no_categories_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                // فاصله‌ی بالا/کناره‌ها جای بزرگ‌شدنِ کارتِ انتخاب‌شده است تا زیر فیلد عنوان یا لبه‌ها بریده نشود.
                contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(items = categories, key = { it.id }) { category ->
                    val selected = category.title == form.categoryKey
                    CategoryTile(
                        emoji = category.iconEmoji,
                        name = StringMapper.getCategoryName(category.title, isPersian),
                        selected = selected,
                        suggested = selected && form.autoSuggested,
                        accent = accent,
                        onAccent = onAccent,
                        suggestedLabel = resources.getString(R.string.add_transaction_suggested),
                        onClick = {
                            showCategoryError = false
                            onCategoryPicked(category)
                        }
                    )
                }
                item(key = "manage") {
                    ManageCategoriesTile(
                        label = resources.getString(R.string.add_transaction_manage),
                        onClick = onManage
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        PrimaryActionButton(
            text = resources.getString(R.string.add_transaction_continue),
            enabled = true,
            accent = accent,
            onAccent = onAccent,
            onClick = {
                when {
                    form.title.isBlank() -> {
                        showTitleError = true
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                        titleFocus.requestFocus()
                    }
                    !form.hasCategory -> {
                        showCategoryError = true
                        haptics.performHapticFeedback(HapticFeedbackType.Reject)
                    }
                    else -> onContinue()
                }
            }
        )
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * کارت دسته: ایموجی داخل دایره، نام تا دو خط، و برای دسته‌ی پیشنهادی یک نوار پررنگ
 * پایین کارت (متن روی رنگ اصلی با کنتراست کامل، نه متن ریز روی زمینه‌ی کم‌رنگ).
 */
@Composable
internal fun CategoryTile(
    emoji: String,
    name: String,
    selected: Boolean,
    suggested: Boolean,
    accent: Color,
    onAccent: Color,
    suggestedLabel: String,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tileScale"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(108.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.14f) else scheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else scheme.outline.copy(alpha = 0.15f),
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = if (suggested) 24.dp else 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) accent.copy(alpha = 0.18f) else scheme.onSurface.copy(alpha = 0.06f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(text = emoji, fontSize = 22.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else scheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 14.sp
            )
        }
        if (suggested) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = suggestedLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = onAccent,
                    maxLines = 1
                )
            }
        }
    }
}
