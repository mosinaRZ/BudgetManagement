package ir.hamedan.budgetmanagement.ui.screens.add

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.HorizontalDivider
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.ui.components.SwipeToConfirmButton
import ir.hamedan.budgetmanagement.ui.components.VoiceInputButton
import ir.hamedan.budgetmanagement.ui.components.WheelDatePickerDialog
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmount
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.StringMapper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
internal fun ManageCategoriesTile(label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(108.dp)
            .clip(shape)
            .border(1.dp, scheme.outline.copy(alpha = 0.25f), shape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = null,
                tint = scheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

// -----------------------------------------------------------------------------
// مرحله ۳: مرور و ثبت
// -----------------------------------------------------------------------------

@Composable
internal fun ReviewStep(
    form: AddTransactionFormState,
    category: CategoryEntity?,
    accent: Color,
    currencyUnit: String,
    isPersian: Boolean,
    canSave: Boolean,
    onEditAmount: () -> Unit,
    onEditCategory: () -> Unit,
    onConfirm: () -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    var noteOpen by rememberSaveable { mutableStateOf(form.note.isNotBlank()) }
    val categoryName = category?.let { StringMapper.getCategoryName(it.title, isPersian) }.orEmpty()
    val words = amountInWords(form.amountValue, currencyUnit, isPersian)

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
                text = resources.getString(R.string.add_transaction_look_good),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Spacer(Modifier.height(16.dp))

            // کارت خلاصه؛ لمس آن به ویرایش مبلغ می‌رود.
            val cardShape = RoundedCornerShape(24.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(accent.copy(alpha = 0.10f))
                    .border(1.dp, accent.copy(alpha = 0.25f), cardShape)
                    .clickable(onClick = onEditAmount)
                    .padding(vertical = 24.dp, horizontal = 16.dp)
            ) {
                Text(
                    text = if (form.isExpense) resources.getString(R.string.add_transaction_expense) else resources.getString(R.string.add_transaction_income),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = formatSuccessAmount(form.amountValue, currencyUnit, isPersian),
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

            ReviewRow(
                label = resources.getString(R.string.add_transaction_category),
                value = categoryName,
                leading = category?.iconEmoji,
                onClick = onEditCategory
            )
            ReviewRow(
                label = resources.getString(R.string.add_transaction_title),
                value = form.title.trim(),
                onClick = onEditCategory
            )
            DateRow(
                dayOffset = form.dayOffset,
                accent = accent,
                isPersian = isPersian,
                onSelectOffset = { form.dayOffset = it }
            )

            Spacer(Modifier.height(4.dp))

            if (!noteOpen) {
                Text(
                    text = resources.getString(R.string.add_transaction_add_a_note),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { noteOpen = true }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                )
            }
            AnimatedVisibility(visible = noteOpen) {
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { if (it.length <= 120) form.note = it },
                    label = { Text(resources.getString(R.string.add_transaction_note_optional)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        focusedLabelColor = accent,
                        cursorColor = accent
                    ),
                    trailingIcon = {
                        VoiceInputButton(
                            onResult = { spoken -> form.note = spoken.take(120) },
                            language = if (isPersian) "fa-IR" else "en-US"
                        )
                    },
                    supportingText = {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                text = "${form.note.length}/120",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        SwipeToConfirmButton(
            text = resources.getString(R.string.add_transaction_swipe_to_save),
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

@Composable
internal fun ReviewRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    leading: String? = null,
    dimmed: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.width(88.dp)
            )
            if (leading != null) {
                Text(text = leading, fontSize = 20.sp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (dimmed) scheme.onSurfaceVariant.copy(alpha = 0.6f) else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
    }
}

// -----------------------------------------------------------------------------
// تاریخ تراکنش
// -----------------------------------------------------------------------------

/** امروز | دیروز | انتخاب دستی با چرخ تاریخ (شمسی در فارسی). */
@Composable
internal fun DateRow(
    dayOffset: Int,
    accent: Color,
    isPersian: Boolean,
    onSelectOffset: (Int) -> Unit
) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    var pickerOpen by remember { mutableStateOf(false) }
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val selectedMillis = today.minusDays(dayOffset.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
    val customLabel = if (dayOffset >= 2) {
        DateUtils.formatTimestamp(selectedMillis, isPersian).let {
            if (isPersian) TransactionShareFormatter.toPersianDigits(it) else it
        }
    } else {
        resources.getString(R.string.add_transaction_pick)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = resources.getString(R.string.add_transaction_date),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.width(72.dp)
            )
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateChip(resources.getString(R.string.add_transaction_today), dayOffset == 0, accent, Modifier.weight(1f)) {
                    onSelectOffset(0)
                }
                DateChip(resources.getString(R.string.add_transaction_yesterday), dayOffset == 1, accent, Modifier.weight(1f)) {
                    onSelectOffset(1)
                }
                DateChip(customLabel, dayOffset >= 2, accent, Modifier.weight(1.2f)) {
                    pickerOpen = true
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
    }

    if (pickerOpen) {
        WheelDatePickerDialog(
            isPersian = isPersian,
            title = resources.getString(R.string.add_transaction_transaction_date),
            initialMillis = maxOf(
                selectedMillis,
                today.minusYears(5).atStartOfDay(zone).toInstant().toEpochMilli()
            ),
            onConfirm = { millis ->
                val picked = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
                onSelectOffset(ChronoUnit.DAYS.between(picked, today).toInt().coerceAtLeast(0))
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false },
            minDate = today.minusYears(5),
            maxDate = today
        )
    }
}

@Composable
internal fun DateChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else scheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else scheme.outline.copy(alpha = 0.15f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
