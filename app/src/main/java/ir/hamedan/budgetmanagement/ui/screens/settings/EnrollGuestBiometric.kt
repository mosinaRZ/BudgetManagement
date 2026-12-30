package ir.hamedan.budgetmanagement.ui.screens.settings

import android.content.res.Resources






import androidx.biometric.BiometricPrompt



import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import ir.hamedan.budgetmanagement.R
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ir.hamedan.budgetmanagement.data.guest.GuestModeStore

/**
 * Enrolls the fingerprint for guest mode: the Keystore key is created here and the guest marker is
 * encrypted with it once the user verified the fingerprint.
 */
internal fun enrollGuestBiometric(
    resources: Resources,
    activity: FragmentActivity,
    store: GuestModeStore,
    onResult: (Boolean, String?) -> Unit
) {
    val cipher = store.prepareEnrollCipher()
    if (cipher == null) {
        onResult(false, resources.getString(R.string.settings_biometric_authentication_is_not_available))
        return
    }
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val enabled = result.cryptoObject?.cipher?.let { store.completeBiometricEnrollment(it) } == true
                onResult(
                    enabled,
                    if (enabled) null
                    else resources.getString(R.string.settings_biometric_enable_failed)
                )
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val userStopped = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                onResult(false, if (userStopped) null else errString.toString().takeIf { it.isNotBlank() })
            }
        }
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(resources.getString(R.string.settings_enable_biometric_login))
            .setSubtitle(resources.getString(R.string.settings_confirm_your_fingerprint_to_enable))
            .setNegativeButtonText(resources.getString(R.string.biometric_prompt_manager_cancel))
            .build(),
        BiometricPrompt.CryptoObject(cipher)
    )
}
