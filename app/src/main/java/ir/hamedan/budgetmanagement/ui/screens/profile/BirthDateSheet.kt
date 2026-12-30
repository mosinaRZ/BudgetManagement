package ir.hamedan.budgetmanagement.ui.screens.profile

import ir.hamedan.budgetmanagement.R
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources






import ir.hamedan.budgetmanagement.ui.components.showError
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.utils.DateUtils
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/* ───────────────────────────── Sheets (groups) ──────────────────────────── */

@Composable
internal fun ProfileSheet(
    title: String,
    subtitle: String?,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 6.dp).padding(bottom = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), shape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), shape)
                .clip(shape),
            content = content
        )
    }
}

@Composable
internal fun SheetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 70.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
    )
}

@Composable
internal fun PersonalInfoSheet(
    form: ProfileFormState,
    isPersian: Boolean,
    firstNameFocus: FocusRequester,
    lastNameFocus: FocusRequester,
    onGenderClick: () -> Unit,
    onBirthClick: () -> Unit
) {
    val resources = LocalResources.current
    val focusManager = LocalFocusManager.current
    ProfileSheet(
        title = resources.getString(R.string.profile_personal_information),
        subtitle = resources.getString(R.string.profile_you_can_update_these_details)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NameField(
                value = form.firstName,
                onValueChange = { form.firstName = it.take(80) },
                label = resources.getString(R.string.profile_first_name),
                requiredText = resources.getString(R.string.profile_required),
                focusRequester = firstNameFocus,
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                modifier = Modifier.weight(1f)
            )
            NameField(
                value = form.lastName,
                onValueChange = { form.lastName = it.take(80) },
                label = resources.getString(R.string.profile_last_name),
                requiredText = resources.getString(R.string.profile_required),
                focusRequester = lastNameFocus,
                imeAction = ImeAction.Done,
                onImeAction = { focusManager.clearFocus() },
                modifier = Modifier.weight(1f)
            )
        }
        SheetDivider()
        val genderChosen = ProfileCompletion.isGenderAnswered(form.gender)
        ProfileRow(
            icon = genderIcon(form.gender),
            label = resources.getString(R.string.profile_gender),
            value = if (genderChosen) genderLabel(resources, form.gender, isPersian)
            else resources.getString(R.string.profile_choose_your_gender),
            valueIsHint = !genderChosen,
            done = genderChosen,
            actionText = resources.getString(R.string.profile_choose),
            onClick = onGenderClick
        )
        SheetDivider()
        val hasBirth = !form.birthDate.isNullOrBlank()
        ProfileRow(
            icon = Icons.Default.Cake,
            label = resources.getString(R.string.profile_date_of_birth),
            value = form.birthDate?.let { formatBirthDate(it, isPersian) }
                ?: resources.getString(R.string.profile_add_your_birth_date),
            valueIsHint = !hasBirth,
            done = hasBirth,
            actionText = resources.getString(R.string.main_activity_add),
            onClick = onBirthClick
        )
    }
}

@Composable
internal fun ContactSheet(
    phone: String,
    isPersian: Boolean
) {
    val resources = LocalResources.current
    ProfileSheet(
        title = resources.getString(R.string.profile_contact),
        subtitle = null
    ) {
        ProfileRow(
            icon = Icons.Default.Phone,
            label = resources.getString(R.string.profile_mobile_number),
            value = maskPhone(phone),
            valueIsLtr = true,
            supporting = resources.getString(R.string.profile_this_number_cannot_be_changed),
            trailing = {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                )
            }
        )
    }
}

/**
 * One line inside a sheet: icon badge, small label, value, and an optional trailing slot.
 * When [trailing] is not supplied the row shows a check (when [done]) or an [actionText]
 * pill, followed by a chevron if it is tappable.
 */
@Composable
internal fun ProfileRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueIsHint: Boolean = false,
    valueIsLtr: Boolean = false,
    done: Boolean = false,
    actionText: String? = null,
    supporting: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val valueStyle = if (valueIsHint) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge
            Text(
                text = value,
                style = if (valueIsLtr) valueStyle.copy(textDirection = TextDirection.Ltr) else valueStyle,
                fontWeight = if (valueIsHint) FontWeight.Normal else FontWeight.SemiBold,
                color = if (valueIsHint) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.onSurface,
                maxLines = if (valueIsHint) 3 else 1,
                overflow = TextOverflow.Ellipsis
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) {
            trailing()
        } else {
            if (done) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            } else if (actionText != null) {
                ActionPill(actionText)
            }
            if (onClick != null) {
                Spacer(Modifier.width(4.dp))
                RowChevron()
            }
        }
    }
}

@Composable
internal fun RowChevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
    )
}

@Composable
internal fun ActionPill(text: String) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
internal fun StatusPill(text: String, icon: ImageVector?, container: Color, content: Color) {
    Row(
        modifier = Modifier
            .background(container, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = content)
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = content)
    }
}

@Composable
internal fun NameField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    requiredText: String,
    focusRequester: FocusRequester,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    // A field only complains after the person has been in it and left it empty.
    var wasFocused by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val showError = touched && value.isBlank()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { focus ->
                if (wasFocused && !focus.isFocused) touched = true
                wasFocused = focus.isFocused
            },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = showError,
        supportingText = if (showError) ({ Text(requiredText) }) else null,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onImeAction() }, onDone = { onImeAction() })
    )
}

/* ──────────────────────────── Save bar ──────────────────────────────────── */

@Composable
internal fun SaveBar(
    isPersian: Boolean,
    isSaving: Boolean,
    canSave: Boolean,
    onDiscard: () -> Unit,
    onSave: () -> Unit
) {
    val resources = LocalResources.current
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .shadow(10.dp, shape, clip = false),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = onDiscard, enabled = !isSaving) {
                Text(resources.getString(R.string.profile_discard))
            }
            Button(
                onClick = onSave,
                enabled = canSave,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(resources.getString(R.string.profile_save_changes), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/* ─────────────────────────── Gender sheet ───────────────────────────────── */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GenderSheet(
    isPersian: Boolean,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                resources.getString(R.string.profile_gender),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            GenderOption.entries.forEach { option ->
                val isSelected = selected == option.value
                val shape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape
                        )
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                            shape
                        )
                        .selectable(selected = isSelected, role = Role.RadioButton) {
                            onSelect(option.value)
                            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                        }
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(genderIcon(option.value), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        genderLabel(resources, option.value, isPersian),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

internal fun stepLabel(resources: Resources, step: ProfileStep, isPersian: Boolean): String = when (step) {
    ProfileStep.FIRST_NAME -> resources.getString(R.string.profile_first_name)
    ProfileStep.LAST_NAME -> resources.getString(R.string.profile_last_name)
    ProfileStep.GENDER -> resources.getString(R.string.profile_gender)
    ProfileStep.BIRTH_DATE -> resources.getString(R.string.profile_date_of_birth)
}

internal fun stepIcon(step: ProfileStep): ImageVector = when (step) {
    ProfileStep.FIRST_NAME -> Icons.Default.Person
    ProfileStep.LAST_NAME -> Icons.Default.Badge
    ProfileStep.GENDER -> Icons.Default.PersonOutline
    ProfileStep.BIRTH_DATE -> Icons.Default.Cake
}

internal fun initialsOf(resources: Resources, first: String, last: String, isPersian: Boolean): String {
    val a = first.trim().firstOrNull { it.isLetter() }
    val b = last.trim().firstOrNull { it.isLetter() }
    // A zero-width non-joiner keeps two Persian letters from joining into one shape.
    return listOfNotNull(a, b).joinToString(resources.getString(R.string.profile_text)) { it.uppercase() }
}

internal fun persianDigits(value: String): String = TransactionShareFormatter.toPersianDigits(value)

internal fun genderLabel(resources: Resources, value: String, isPersian: Boolean): String = when (value) {
    "male" -> resources.getString(R.string.profile_male)
    "female" -> resources.getString(R.string.profile_female)
    else -> resources.getString(R.string.profile_prefer_not_to_say)
}

internal fun genderIcon(value: String): ImageVector = when (value) {
    "male" -> Icons.Default.Male
    "female" -> Icons.Default.Female
    else -> Icons.Default.PersonOutline
}

internal fun maskPhone(phone: String): String {
    if (phone.length < 7) return phone
    return phone.take(3) + "••••••" + phone.takeLast(2)
}

/** Persian UI shows the Jalali date, English UI the Gregorian one. [value] is stored as ISO yyyy-MM-dd. */
internal fun formatBirthDate(value: String, isPersian: Boolean): String = runCatching {
    val date = LocalDate.parse(value)
    if (isPersian) {
        val (y, m, d) = DateUtils.toJalali(date)
        "${persianDigits(d.toString())} ${DateUtils.PERSIAN_MONTH_NAMES[m - 1]} ${persianDigits(y.toString())}"
    } else {
        date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH))
    }
}.getOrDefault(value)

/* ───────────────────── Birth date: calendar maths ─────────────────────── */

internal data class YMD(val y: Int, val m: Int, val d: Int)

internal fun fieldsOf(date: LocalDate, jalali: Boolean): YMD =
    if (jalali) DateUtils.toJalali(date).let { YMD(it.first, it.second, it.third) }
    else YMD(date.year, date.monthValue, date.dayOfMonth)

internal fun daysIn(y: Int, m: Int, jalali: Boolean): Int =
    if (jalali) DateUtils.getDaysInJalaliMonth(y, m) else java.time.YearMonth.of(y, m).lengthOfMonth()

/**
 * Jalali -> Gregorian by inverting the app's own [DateUtils.toJalali], so a date picked here
 * always displays back as exactly the same Jalali date everywhere else in the app.
 */
internal fun dateOf(f: YMD, jalali: Boolean): LocalDate? {
    if (!jalali) return runCatching { LocalDate.of(f.y, f.m, f.d) }.getOrNull()
    var day = f.d
    while (day >= 1) {
        val target = f.y * 10000 + f.m * 100 + day
        val monthOffset = if (f.m <= 7) (f.m - 1) * 31L else 186L + (f.m - 7) * 30L
        var candidate = LocalDate.of(f.y + 621, 3, 21).plusDays(monthOffset + day - 1)
        repeat(8) {
            val (jy, jm, jd) = DateUtils.toJalali(candidate)
            val key = jy * 10000 + jm * 100 + jd
            if (key == target) return candidate
            candidate = candidate.plusDays(if (key < target) 1 else -1)
        }
        day-- // that day does not exist in this month/year (e.g. 30 Esfand); try the previous one
    }
    return null
}

/* ───────────────────── Birth date: wheel picker sheet ─────────────────── */

internal class WheelSpec(
    val label: String,
    val items: List<String>,
    val selectedIndex: Int,
    val onSelect: (Int) -> Unit,
    val weight: Float
)

/**
 * Three snapping wheels (day / month / year). The calendar follows the app language: Jalali with
 * Persian month names and digits in Persian, Gregorian in English. Future dates are not selectable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BirthDateSheet(
    isPersian: Boolean,
    initialIso: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val jalali = isPersian

    val today = remember { LocalDate.now() }
    val max = remember(jalali) { fieldsOf(today, jalali) }
    val minYear = if (jalali) 1279 else 1900

    fun clamp(v: YMD): YMD {
        val y = v.y.coerceIn(minYear, max.y)
        val m = v.m.coerceIn(1, if (y == max.y) max.m else 12)
        var dayMax = daysIn(y, m, jalali)
        if (y == max.y && m == max.m) dayMax = minOf(dayMax, max.d)
        return YMD(y, m, v.d.coerceIn(1, dayMax))
    }

    var picked by remember {
        val start = initialIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today.minusYears(25)
        mutableStateOf(clamp(fieldsOf(start, jalali)))
    }

    fun num(n: Int) = if (isPersian) persianDigits(n.toString()) else n.toString()

    val monthCount = if (picked.y == max.y) max.m else 12
    var dayCount = daysIn(picked.y, picked.m, jalali)
    if (picked.y == max.y && picked.m == max.m) dayCount = minOf(dayCount, max.d)
    val monthNames = if (jalali) DateUtils.PERSIAN_MONTH_NAMES else DateUtils.ENGLISH_MONTH_NAMES

    val dayWheel = WheelSpec(
        label = resources.getString(R.string.wheel_date_picker_day),
        items = (1..dayCount).map(::num),
        selectedIndex = picked.d - 1,
        onSelect = { picked = clamp(picked.copy(d = it + 1)) },
        weight = 1f
    )
    val monthWheel = WheelSpec(
        label = resources.getString(R.string.wheel_date_picker_month),
        items = (1..monthCount).map { monthNames[it - 1] },
        selectedIndex = picked.m - 1,
        onSelect = { picked = clamp(picked.copy(m = it + 1)) },
        weight = 1.5f
    )
    val yearWheel = WheelSpec(
        label = resources.getString(R.string.wheel_date_picker_year),
        items = (minYear..max.y).map(::num),
        selectedIndex = picked.y - minYear,
        onSelect = { picked = clamp(picked.copy(y = minYear + it)) },
        weight = 1.2f
    )
    // Day first in Persian (۲۵ مهر ۱۳۷۵), month first in English (Oct 25, 1996).
    val wheels = if (isPersian) listOf(dayWheel, monthWheel, yearWheel) else listOf(monthWheel, dayWheel, yearWheel)

    val pickedDate = remember(picked, jalali) { dateOf(picked, jalali) }
    val itemHeight = 44.dp

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                resources.getString(R.string.profile_date_of_birth),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                resources.getString(R.string.profile_gregorian_calendar),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = pickedDate?.let { formatBirthDate(it.toString(), isPersian) }.orEmpty(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(16.dp))

            CompositionLocalProvider(
                LocalLayoutDirection provides if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wheels.forEach { wheel ->
                        Text(
                            wheel.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(wheel.weight)
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(itemHeight * 5)) {
                    val band = RoundedCornerShape(16.dp)
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .height(itemHeight)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), band)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), band)
                    )
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        wheels.forEach { wheel ->
                            WheelPicker(
                                items = wheel.items,
                                selectedIndex = wheel.selectedIndex,
                                onSelected = wheel.onSelect,
                                itemHeight = itemHeight,
                                modifier = Modifier.weight(wheel.weight)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    pickedDate?.let { onConfirm(it.toString()) }
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                },
                enabled = pickedDate != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(resources.getString(R.string.wheel_date_picker_confirm), fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            ) {
                Text(resources.getString(R.string.biometric_reminder_sheet_cancel))
            }
        }
    }
}
