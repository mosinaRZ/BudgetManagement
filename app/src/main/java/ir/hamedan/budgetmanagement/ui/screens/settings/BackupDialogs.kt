package ir.hamedan.budgetmanagement.ui.screens.settings

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.hamedan.budgetmanagement.data.backup.BackupCrypto
import ir.hamedan.budgetmanagement.data.backup.LocalBackupManager
import java.text.NumberFormat
import java.util.Locale

/**
 * Shared shell of every backup dialog. Uses the same visual language as the rest of the app's
 * dialogs (28dp corners, translucent surface, hairline border, round tinted icon badge), so the
 * backup flow follows the active theme (light/dark/dynamic) instead of looking like a stock
 * Material alert.
 */
@Composable
private fun BackupDialogShell(
    icon: ImageVector,
    accent: Color,
    title: String,
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
            usePlatformDefaultWidth = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f), shape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), shape)
                .clip(shape)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(accent.copy(alpha = 0.12f), CircleShape)
                        .border(1.dp, accent.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                content()
            }
        }
    }
}

@Composable
private fun DialogNote(text: String, accent: Color, icon: ImageVector) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.15f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun DialogButtons(
    isPersian: Boolean,
    confirmText: String,
    confirmEnabled: Boolean,
    onCancel: (() -> Unit)?,
    onConfirm: () -> Unit
) {
    val resources = LocalResources.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onCancel != null) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = resources.getString(R.string.biometric_reminder_sheet_cancel),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        Button(
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(text = confirmText, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

private enum class PasswordStrength { EMPTY, WEAK, FAIR, STRONG }

private fun strengthOf(password: String): PasswordStrength {
    if (password.isEmpty()) return PasswordStrength.EMPTY
    if (password.length < BackupCrypto.MIN_PASSWORD_LENGTH) return PasswordStrength.WEAK
    var classes = 0
    if (password.any { it.isLowerCase() }) classes++
    if (password.any { it.isUpperCase() }) classes++
    if (password.any { it.isDigit() }) classes++
    if (password.any { !it.isLetterOrDigit() }) classes++
    return when {
        password.length >= 12 && classes >= 3 -> PasswordStrength.STRONG
        password.length >= 10 || classes >= 3 -> PasswordStrength.FAIR
        else -> PasswordStrength.WEAK
    }
}

@Composable
private fun PasswordStrengthBar(password: String, isPersian: Boolean) {
    val resources = LocalResources.current
    val strength = strengthOf(password)
    val target = when (strength) {
        PasswordStrength.EMPTY -> 0f
        PasswordStrength.WEAK -> 0.34f
        PasswordStrength.FAIR -> 0.67f
        PasswordStrength.STRONG -> 1f
    }
    val progress by animateFloatAsState(target, label = "passwordStrength")
    val color by animateColorAsState(
        when (strength) {
            PasswordStrength.EMPTY, PasswordStrength.WEAK -> MaterialTheme.colorScheme.error
            PasswordStrength.FAIR -> MaterialTheme.colorScheme.tertiary
            PasswordStrength.STRONG -> MaterialTheme.colorScheme.primary
        },
        label = "passwordStrengthColor"
    )
    val label = when (strength) {
        PasswordStrength.EMPTY -> ""
        PasswordStrength.WEAK -> resources.getString(R.string.financial_indicators_section_weak)
        PasswordStrength.FAIR -> resources.getString(R.string.backup_dialogs_fair)
        PasswordStrength.STRONG -> resources.getString(R.string.auth_field_styles_strong)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.width(44.dp),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun BackupPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean = false,
    supportingText: String? = null
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        isError = isError,
        supportingText = if (supportingText != null) {
            { Text(supportingText) }
        } else null,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = stringResource(R.string.login_toggle_password_visibility),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

/** Password prompt for saving ([confirmNeeded] = true) or restoring a backup. */
@Composable
internal fun BackupPasswordDialog(
    isPersian: Boolean,
    isExport: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val resources = LocalResources.current
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val min = BackupCrypto.MIN_PASSWORD_LENGTH
    val numbers = remember(isPersian) { NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US) }
    val longEnough = password.length >= min
    val matches = !isExport || password == repeat
    val canConfirm = if (isExport) longEnough && matches && repeat.isNotEmpty() else password.isNotEmpty()
    val accent = MaterialTheme.colorScheme.primary

    BackupDialogShell(
        icon = if (isExport) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
        accent = accent,
        title = if (isExport) {
            resources.getString(R.string.backup_dialogs_backup_password)
        } else {
            resources.getString(R.string.backup_dialogs_backup_file_password)
        },
        onDismiss = onDismiss
    ) {
        Text(
            text = if (isExport) {
                resources.getString(R.string.backup_dialogs_your_backup_will_be_encrypted)
            } else {
                resources.getString(R.string.backup_dialogs_enter_the_password_you_chose)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        BackupPasswordField(
            value = password,
            onValueChange = { password = it },
            label = resources.getString(R.string.backup_dialogs_password),
            supportingText = if (isExport) {
                resources.getString(R.string.backup_dialogs_at_least_characters, min, numbers.format(min))
            } else null
        )

        if (isExport) {
            PasswordStrengthBar(password = password, isPersian = isPersian)
            BackupPasswordField(
                value = repeat,
                onValueChange = { repeat = it },
                label = resources.getString(R.string.backup_dialogs_repeat_password),
                isError = repeat.isNotEmpty() && !matches,
                supportingText = if (repeat.isNotEmpty() && !matches) {
                    resources.getString(R.string.backup_dialogs_passwords_do_not_match)
                } else null
            )
            DialogNote(
                text = resources.getString(R.string.backup_dialogs_without_this_password_nobody_not),
                accent = MaterialTheme.colorScheme.tertiary,
                icon = Icons.Rounded.WarningAmber
            )
        } else {
            DialogNote(
                text = resources.getString(R.string.backup_dialogs_nothing_is_deleted_new_items),
                accent = accent,
                icon = Icons.Rounded.CheckCircle
            )
        }

        DialogButtons(
            isPersian = isPersian,
            confirmText = if (isExport) {
                resources.getString(R.string.draft_components_continue)
            } else {
                resources.getString(R.string.backup_dialogs_restore)
            },
            confirmEnabled = canConfirm,
            onCancel = onDismiss,
            onConfirm = { onConfirm(password) }
        )
    }
}

/** Shown after a successful restore: what actually happened to the data. */
@Composable
internal fun BackupResultDialog(
    isPersian: Boolean,
    summary: LocalBackupManager.Summary,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val numbers = remember(isPersian) { NumberFormat.getNumberInstance(if (isPersian) Locale("fa", "IR") else Locale.US) }
    val accent = MaterialTheme.colorScheme.primary
    BackupDialogShell(
        icon = Icons.Rounded.CheckCircle,
        accent = accent,
        title = resources.getString(R.string.backup_dialogs_restore_completed),
        onDismiss = onDismiss
    ) {
        Text(
            text = resources.getString(R.string.backup_dialogs_items_in_the_backup_were, numbers.format(summary.records)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(accent.copy(alpha = 0.06f))
                .border(1.dp, accent.copy(alpha = 0.12f), shape)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ResultRow(resources.getString(R.string.backup_dialogs_added), numbers.format(summary.added))
            ResultRow(resources.getString(R.string.backup_dialogs_updated), numbers.format(summary.updated))
            ResultRow(resources.getString(R.string.backup_dialogs_unchanged_already_present_or_older), numbers.format(summary.unchanged))
            if (summary.mergedCategories > 0) {
                ResultRow(
                    resources.getString(R.string.backup_dialogs_categories_merged_no_duplicates),
                    numbers.format(summary.mergedCategories)
                )
            }
        }

        DialogButtons(
            isPersian = isPersian,
            confirmText = resources.getString(R.string.database_reset_notice_dialog_got_it),
            confirmEnabled = true,
            onCancel = null,
            onConfirm = onDismiss
        )
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/** Non-dismissable progress card while the (deliberately slow) key derivation + I/O runs. */
@Composable
internal fun BackupProgressDialog(isPersian: Boolean, isExport: Boolean) {
    val resources = LocalResources.current
    BackupDialogShell(
        icon = Icons.Rounded.Lock,
        accent = MaterialTheme.colorScheme.primary,
        title = if (isExport) {
            resources.getString(R.string.backup_dialogs_saving_backup)
        } else {
            resources.getString(R.string.backup_dialogs_restoring_backup)
        },
        onDismiss = {},
        dismissible = false
    ) {
        androidx.compose.material3.LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
        )
        Text(
            text = resources.getString(R.string.backup_dialogs_please_wait_until_it_finishes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}