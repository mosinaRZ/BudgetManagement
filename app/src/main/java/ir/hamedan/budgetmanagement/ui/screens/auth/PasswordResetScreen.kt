package ir.hamedan.budgetmanagement.ui.screens.auth

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.network.AuthApi
import ir.hamedan.budgetmanagement.data.account.UnsyncedDataException
import ir.hamedan.budgetmanagement.ui.components.UnsyncedDataDialog
import ir.hamedan.budgetmanagement.ui.components.UnsyncedPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.BudgetApp
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val RESET_OTP_RESEND_SECONDS = 60L

@Composable
fun PasswordResetScreen(
    onResetSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val app = context.applicationContext as BudgetApp
    val authRepository = app.container.authRepository
    val scope = rememberCoroutineScope()
    val isPersian = isPersianLocale()
    val focusManager = LocalFocusManager.current

    var identifier by remember { mutableStateOf("") }
    var challengeId by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    var recoveryKey by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var sentAt by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val cooldown = (RESET_OTP_RESEND_SECONDS - (now - sentAt) / 1000).coerceAtLeast(0)
    val normalizedIdentifier = AuthInputNormalizer.identifier(identifier)

    // SMS User Consent API: starts listening each time a code is requested (sentAt changes).
    SmsUserConsentEffect(listenKey = sentAt.takeIf { it > 0L }) { received ->
        code = received
        error = null
    }

    fun requestOtp() {
        if (loading) return
        val destination = normalizedIdentifier
        if (destination == null) {
            error = resources.getString(R.string.login_enter_a_valid_phone_number)
            return
        }
        // A new OTP request invalidates the previous challenge on the client.
        challengeId = null
        code = ""
        error = null
        loading = true
        // The cooldown starts now, so a timed-out request cannot be re-sent straight away.
        sentAt = System.currentTimeMillis()
        now = sentAt
        scope.launch {
            authRepository.requestOtp(
                destination = destination,
                channel = "sms",
                purpose = "PASSWORD_RESET"
            )
                .onSuccess { response -> challengeId = response.challengeId }
                .onFailure { error = otpErrorMessage(context, it, isPersian) }
            loading = false
        }
    }

    var unsyncedPrompt by remember { mutableStateOf<UnsyncedPrompt?>(null) }

    suspend fun finishReset(preparation: AuthApi.RecoveryPreparation, discardUnsynced: Boolean) {
        authRepository.resetPassword(
            recoverySessionToken = preparation.recoverySessionToken,
            newPassword = newPassword,
            recoveryKey = recoveryKey.trim(),
            recoveryKeyEnvelope = preparation.recoveryKeyEnvelope,
            recoveryKeyNonce = preparation.recoveryKeyNonce,
            kdfSalt = preparation.kdfSalt,
            userId = preparation.userId,
            discardUnsynced = discardUnsynced
        )
            .onSuccess {
                (context.applicationContext as BudgetApp).container.rememberedLoginStore.clearBiometricCredential()
                onResetSuccess()
            }
            .onFailure { failure ->
                if (failure is UnsyncedDataException) {
                    // Refused before the server call, so the recovery session is still usable.
                    unsyncedPrompt = UnsyncedPrompt(
                        pendingCount = failure.pendingCount,
                        canSync = false,
                        onRetry = onBack,
                        onDiscard = {
                            loading = true
                            scope.launch {
                                finishReset(preparation, discardUnsynced = true)
                                loading = false
                            }
                        }
                    )
                } else {
                    error = authErrorMessage(failure, isPersian, AuthContext.RESET_PASSWORD)
                }
            }
    }

    unsyncedPrompt?.let { UnsyncedDataDialog(it) { unsyncedPrompt = null } }

    fun resetPassword() {
        if (loading) return
        val currentChallengeId = challengeId
        if (currentChallengeId.isNullOrBlank()) {
            error = resources.getString(R.string.password_reset_request_a_recovery_code_first)
            return
        }
        if (code.length != 6) {
            error = resources.getString(R.string.password_reset_verification_code_must_contain_6)
            return
        }
        if (recoveryKey.trim().length < 16) {
            error = resources.getString(R.string.password_reset_recovery_key_is_invalid)
            return
        }
        PasswordPolicy.validate(resources, newPassword, isPersian)?.let { problem ->
            error = problem
            return
        }

        loading = true
        error = null
        focusManager.clearFocus()

        scope.launch {
            authRepository.prepareRecovery(
                challengeId = currentChallengeId,
                otpCode = code,
                recoveryKey = recoveryKey.trim()
            )
                .onSuccess { preparation -> finishReset(preparation, discardUnsynced = false) }
                .onFailure { error = authErrorMessage(it, isPersian, AuthContext.RESET_PASSWORD) }

            loading = false
        }
    }

    AuthScreenContainer {
        AuthResponsiveContent {
            AuthHeader(
                icon = Icons.Default.LockReset,
                title = resources.getString(R.string.password_reset_reset_password),
                subtitle = resources.getString(R.string.password_reset_use_your_verification_code_and)
            )

            AuthCard {
                OutlinedTextField(
                    value = identifier,
                    onValueChange = {
                        identifier = it
                        challengeId = null
                        code = ""
                        error = null
                    },
                    enabled = !loading,
                    label = { Text(resources.getString(R.string.login_phone_number)) },
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = credentialTextStyle(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done, hintLocales = LocaleList(Locale("en"))),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = ::requestOtp,
                    enabled = !loading && identifier.isNotBlank() && cooldown == 0L,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Text(
                        text = when {
                            cooldown > 0 -> resources.getString(R.string.password_reset_resend_in_s, cooldown)
                            challengeId != null -> resources.getString(R.string.password_reset_resend_code)
                            else -> resources.getString(R.string.password_reset_send_recovery_code)
                        },
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }

                AnimatedVisibility(visible = challengeId != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        OtpCodeField(
                            value = code,
                            onValueChange = { code = AuthInputNormalizer.otpCode(it).take(6); error = null },
                            label = resources.getString(R.string.password_reset_verification_code),
                            enabled = !loading,
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth().smsOtpContentType()
                        )
                        OutlinedTextField(
                            value = recoveryKey,
                            onValueChange = { recoveryKey = it.filterNot(Char::isWhitespace); error = null },
                            enabled = !loading,
                            label = { Text(resources.getString(R.string.password_reset_recovery_key)) },
                            leadingIcon = { Icon(Icons.Default.Key, null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            textStyle = credentialTextStyle(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done, hintLocales = LocaleList(Locale("en"))),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it.take(PasswordPolicy.MAX_LENGTH + 1); error = null },
                            enabled = !loading,
                            label = { Text(resources.getString(R.string.password_reset_new_password)) },
                            leadingIcon = { Icon(Icons.Default.Lock, null) },
                            trailingIcon = {
                                IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                    Icon(
                                        imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = resources.getString(R.string.login_toggle_password_visibility)
                                    )
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            textStyle = credentialTextStyle(),
                            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done, hintLocales = LocaleList(Locale("en"))),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); resetPassword() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                        PasswordStrengthMeter(password = newPassword, isPersian = isPersian)
                    }
                }

                AnimatedVisibility(visible = error != null) {
                    error?.let { AuthErrorBanner(message = it) }
                }

                if (challengeId != null) {
                    LoadingButton(
                        text = resources.getString(R.string.password_reset_reset_password_2),
                        isLoading = loading,
                        loadingText = resources.getString(R.string.password_reset_resetting),
                        onClick = ::resetPassword
                    )
                }
            }

            TextButton(onClick = onBack, enabled = !loading, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = resources.getString(R.string.password_reset_back_to_sign_in),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}