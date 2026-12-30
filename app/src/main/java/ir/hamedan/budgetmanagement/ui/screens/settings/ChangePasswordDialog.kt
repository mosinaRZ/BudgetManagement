package ir.hamedan.budgetmanagement.ui.screens.settings

import androidx.compose.ui.res.stringResource
import ir.hamedan.budgetmanagement.platform.locale.localizedResources
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources




import ir.hamedan.budgetmanagement.ui.theme.AppShapes

import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility



import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import ir.hamedan.budgetmanagement.R
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.ui.screens.auth.AuthContext
import ir.hamedan.budgetmanagement.ui.screens.auth.AuthErrorBanner
import ir.hamedan.budgetmanagement.ui.screens.auth.PasswordPolicy
import ir.hamedan.budgetmanagement.ui.screens.auth.PasswordStrengthMeter
import ir.hamedan.budgetmanagement.ui.screens.auth.authErrorMessage
import ir.hamedan.budgetmanagement.ui.screens.auth.credentialTextStyle
import ir.hamedan.budgetmanagement.ui.components.VoiceInputButton
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import kotlinx.coroutines.launch
import ir.hamedan.budgetmanagement.ui.components.AppConfirmDialog

@Composable
fun LogoutConfirmationDialog(
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val resources = LocalResources.current
    AppConfirmDialog(
        title = resources.getString(R.string.settings_log_out),
        message = resources.getString(R.string.settings_are_you_sure_you_want),
        confirmText = resources.getString(R.string.settings_log_out_2),
        cancelText = resources.getString(R.string.biometric_reminder_sheet_cancel),
        destructive = true,
        icon = Icons.Default.Logout,
        confirmIcon = Icons.Default.Logout,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
internal fun EnableBiometricLoginDialog(
    isPersian: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val resources = LocalResources.current
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = resources.getString(R.string.biometric_reminder_sheet_enable_biometric_login),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = resources.getString(R.string.settings_enter_your_current_password_once),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(resources.getString(R.string.settings_current_password)) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(R.string.login_toggle_password_visibility)
                            )
                        }
                    },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    )
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = password.isNotBlank()
            ) {
                Text(resources.getString(R.string.draft_components_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(resources.getString(R.string.biometric_reminder_sheet_cancel))
            }
        }
    )
}

@Composable
fun ChangePasswordDialog(
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onSubmit: suspend (currentPassword: String, newPassword: String) -> Result<Unit>,
    onSuccess: () -> Unit,
    onForgotPassword: (() -> Unit)? = null
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isCurrentVisible by remember { mutableStateOf(false) }
    var isNewVisible by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val englishKeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        hintLocales = LocaleList(Locale("en"))
    )

    fun submit() {
        if (isSubmitting) return
        val problem = when {
            currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty() ->
                resources.getString(R.string.guest_dialogs_please_fill_all_fields)
            newPassword != confirmPassword ->
                resources.getString(R.string.settings_new_passwords_do_not_match)
            newPassword == currentPassword ->
                resources.getString(R.string.settings_the_new_password_must_differ)
            else -> PasswordPolicy.validate(resources, newPassword, isPersian)
        }
        if (problem != null) {
            errorMessage = problem
            return
        }
        isSubmitting = true
        errorMessage = null
        scope.launch {
            onSubmit(currentPassword, newPassword)
                .onSuccess { onSuccess() }
                .onFailure { errorMessage = authErrorMessage(it, isPersian, AuthContext.CHANGE_PASSWORD) }
            isSubmitting = false
        }
    }

    AlertDialog(
        // The request cannot be cancelled half-way, so the dialog stays until it finishes.
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Default.LockReset,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = resources.getString(R.string.settings_change_account_password),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = resources.getString(R.string.settings_changing_your_password_signs_every),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it.take(256); errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text(resources.getString(R.string.settings_current_password_2)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = credentialTextStyle(),
                    keyboardOptions = englishKeyboardOptions,
                    visualTransformation = if (isCurrentVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isCurrentVisible = !isCurrentVisible }) {
                            Icon(
                                imageVector = if (isCurrentVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = resources.getString(R.string.login_toggle_password_visibility)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it.take(PasswordPolicy.MAX_LENGTH + 1); errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text(resources.getString(R.string.password_reset_new_password)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = credentialTextStyle(),
                    keyboardOptions = englishKeyboardOptions,
                    visualTransformation = if (isNewVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isNewVisible = !isNewVisible }) {
                            Icon(
                                imageVector = if (isNewVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = resources.getString(R.string.login_toggle_password_visibility)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                PasswordStrengthMeter(password = newPassword, isPersian = isPersian)

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it.take(PasswordPolicy.MAX_LENGTH + 1); errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text(resources.getString(R.string.settings_confirm_new_password)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = credentialTextStyle(),
                    isError = confirmPassword.isNotEmpty() && confirmPassword != newPassword,
                    keyboardOptions = englishKeyboardOptions.copy(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    visualTransformation = if (isNewVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = resources.getString(R.string.register_at_least_characters_english_letters, PasswordPolicy.MIN_LENGTH),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )

                AnimatedVisibility(visible = errorMessage != null) {
                    errorMessage?.let { AuthErrorBanner(message = it) }
                }
                if (onForgotPassword != null) {
                    TextButton(
                        onClick = onForgotPassword,
                        enabled = !isSubmitting,
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text(resources.getString(R.string.settings_i_forgot_my_password))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(resources.getString(R.string.settings_change_password))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(resources.getString(R.string.biometric_reminder_sheet_cancel))
            }
        }
    )
}

/**
 * Confirms and performs account deletion. The password is required so a stolen unlocked phone
 * cannot delete the account; the server re-verifies it. Deletion is a soft delete: the account can
 * be restored by signing in again during the grace period.
 */
@Composable
fun DeleteAccountDialog(
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onSubmit: suspend (password: String) -> Result<Unit>,
    onSuccess: () -> Unit
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (isSubmitting) return
        if (password.isEmpty()) {
            errorMessage = resources.getString(R.string.settings_enter_your_password)
            return
        }
        isSubmitting = true
        errorMessage = null
        scope.launch {
            onSubmit(password)
                .onSuccess { onSuccess() }
                .onFailure { errorMessage = authErrorMessage(it, isPersian, AuthContext.DELETE_ACCOUNT) }
            isSubmitting = false
        }
    }

    AlertDialog(
        // The request cannot be cancelled half-way, so the dialog stays until it finishes.
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Default.DeleteForever,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = resources.getString(R.string.settings_delete_account),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = resources.getString(R.string.settings_deleting_your_account_signs_you),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    textAlign = if (isPersian) TextAlign.Right else TextAlign.Left,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it.take(256); errorMessage = null },
                    enabled = !isSubmitting,
                    label = { Text(resources.getString(R.string.settings_account_password)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = credentialTextStyle(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        hintLocales = LocaleList(Locale("en")),
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = resources.getString(R.string.login_toggle_password_visibility)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(visible = errorMessage != null) {
                    errorMessage?.let { AuthErrorBanner(message = it) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                } else {
                    Text(resources.getString(R.string.settings_delete_account_2))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(resources.getString(R.string.biometric_reminder_sheet_cancel))
            }
        }
    )
}

@Composable
internal fun SettingsTopBar(
    isPersian: Boolean,
    searchQuery: String,
    isSearchExpanded: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchToggle: () -> Unit
) {
    val resources = LocalResources.current
    val barShape = AppShapes.TopBar

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                horizontal = AppDimens.ScreenHorizontal,
                vertical = AppDimens.TopBarVerticalPadding
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDimens.TopBarHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f), barShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), barShape)
                    .clip(barShape)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isSearchExpanded) {
                    val focusManager = LocalFocusManager.current

                    TextField(
                        value = searchQuery,
                        onValueChange = { newValue ->
                            if (newValue.length <= 40) {          // مثلاً حداکثر ۴۰ کاراکتر
                                onSearchQueryChange(newValue)
                            }
                        },
                        placeholder = {
                            Text(
                                text = resources.getString(R.string.settings_search_settings),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = resources.getString(R.string.settings_clear),
                                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                                VoiceInputButton(
                                    onResult = { spokenText ->
                                        val query = spokenText.take(40)
                                        onSearchQueryChange(query)
                                    },
                                    language = if (isPersian) "fa-IR" else "en-US"
                                )
                            }
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = resources.getString(R.string.settings_settings),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f), barShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), barShape)
                    .clip(barShape),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onSearchToggle) {
                    Icon(
                        imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = resources.getString(R.string.settings_search),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

internal fun openUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (e: Exception) {
        android.util.Log.w("SettingsScreen", "Could not open $url", e)
        val isFa = ir.hamedan.budgetmanagement.platform.locale.LocaleHelper.getLanguage(context) == "fa"
        android.widget.Toast.makeText(
            context,
            context.localizedResources().getString(R.string.settings_no_app_found_to_open),
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}

internal fun levenshtein(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length

    val prev = IntArray(b.length + 1) { it }
    val curr = IntArray(b.length + 1)

    for (i in a.indices) {
        curr[0] = i + 1
        for (j in b.indices) {
            val cost = if (a[i].equals(b[j], ignoreCase = true)) 0 else 1
            curr[j + 1] = minOf(
                curr[j] + 1,
                prev[j + 1] + 1,
                prev[j] + cost
            )
        }
        for (j in prev.indices) prev[j] = curr[j]
    }
    return curr[b.length]
}

/**
 * نزدیک‌ترین عنوان را برمی‌گرداند؛ اگر شباهت کافی نباشد null
 */
internal fun normalizeForSearch(s: String): String {
    return s.trim()
        .lowercase()
        .replace("\u200c", " ") // نیم‌فاصله -> فاصله
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace(Regex("\\s+"), " ")
}

/**
 * نزدیک‌ترین عنوان را برمی‌گرداند؛ اگر شباهت کافی نباشد null
 * مقایسه در سطح کلمه انجام می‌شود، نه کل عبارت، تا typo روی یک کلمه هم تشخیص داده شود.
 */
internal fun findSuggestion(resources: Resources, query: String, isPersian: Boolean): String? {
    val normalizedQuery = normalizeForSearch(query)
    if (normalizedQuery.length < 2) return null

    var bestLabel: String? = null
    var bestDistance = Int.MAX_VALUE

    for (item in ALL_SETTINGS_ITEMS) {
        val title = resources.getString(item.titleRes)
        val subtitle = resources.getString(item.subtitleRes)

        // کلمات عنوان + زیرنویس را با هم بررسی می‌کنیم تا حتی typo توی توضیحات هم پیدا شود
        val words = normalizeForSearch("$title $subtitle")
            .split(Regex("[\\s/,،]+"))
            .filter { it.length >= 2 }

        for (word in words) {
            // مقایسه‌ی طول‌ها: اگر خیلی با هم فرق دارند، اصلاً بررسی نکن (بهینه‌سازی + جلوگیری از match های بی‌معنی)
            if (kotlin.math.abs(word.length - normalizedQuery.length) > 3) continue

            val distance = levenshtein(normalizedQuery, word)
            // آستانه: حداکثر ۴۰٪ طول کلمه، حداقل ۱، حداکثر ۳
            val threshold = maxOf(1, (word.length * 0.4).toInt()).coerceAtMost(3)

            if (distance in 1..threshold && distance < bestDistance) {
                bestDistance = distance
                bestLabel = title
            }
        }
    }
    return bestLabel
}
