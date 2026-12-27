package ir.hamedan.budgetmanagement.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.account.ExitResult
import ir.hamedan.budgetmanagement.data.account.UnsyncedChoice
import ir.hamedan.budgetmanagement.data.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A pending decision about changes that exist only on this device.
 *
 * @param canSync whether that account is still signed in, so syncing can simply be retried. When
 * false, [onRetry] takes the user to sign in to the previous account.
 */
data class UnsyncedPrompt(
    val pendingCount: Int,
    val canSync: Boolean,
    val onRetry: () -> Unit,
    val onDiscard: () -> Unit,
    val onKeep: () -> Unit = {},
    val onDismiss: () -> Unit = {}
)

/** Retry, keep, or delete after a second confirmation. Dismissing changes nothing. */
@Composable
fun UnsyncedDataDialog(prompt: UnsyncedPrompt, onClose: () -> Unit) {
    var confirmingDelete by remember(prompt) { mutableStateOf(false) }
    val count = prompt.pendingCount
    fun choose(action: () -> Unit) {
        onClose()
        action()
    }

    AlertDialog(
        onDismissRequest = { choose(prompt.onDismiss) },
        title = {
            Text(
                stringResource(
                    if (confirmingDelete) R.string.unsynced_delete_title else R.string.unsynced_title
                )
            )
        },
        text = {
            Text(
                pluralStringResource(
                    if (confirmingDelete) R.plurals.unsynced_delete_message else R.plurals.unsynced_message,
                    count,
                    count
                )
            )
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth()) {
                if (confirmingDelete) {
                    Button(
                        onClick = { choose(prompt.onDiscard) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.unsynced_delete_confirm)) }
                    TextButton(onClick = { confirmingDelete = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.unsynced_back))
                    }
                } else {
                    Button(onClick = { choose(prompt.onRetry) }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(
                                if (prompt.canSync) R.string.unsynced_retry else R.string.unsynced_sign_in_previous
                            )
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = { choose(prompt.onKeep) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.unsynced_keep))
                    }
                    TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.unsynced_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    )
}

/**
 * Sign-out that never loses data silently. Call it once, high enough in the tree to outlive the
 * screen that starts the sign-out; invoke the returned function with what to do afterwards.
 */
@Composable
fun rememberSignOut(authRepository: AuthRepository, scope: CoroutineScope): (onSignedOut: () -> Unit) -> Unit {
    val context = LocalContext.current
    val failed = stringResource(R.string.unsynced_sign_out_failed)
    var prompt by remember { mutableStateOf<UnsyncedPrompt?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun signOut(choice: UnsyncedChoice, onSignedOut: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val result = authRepository.logout(choice)
            busy = false
            when (val exit = result.getOrNull()) {
                null -> Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
                ExitResult.Done -> onSignedOut()
                is ExitResult.Unsynced -> prompt = UnsyncedPrompt(
                    pendingCount = exit.pendingCount,
                    // Retrying a sign-out whose session has expired can only report the same count,
                    // so offer the way back to that account instead.
                    canSync = authRepository.isAuthenticated(),
                    onRetry = {
                        if (authRepository.isAuthenticated()) signOut(UnsyncedChoice.ASK, onSignedOut)
                        else onSignedOut()
                    },
                    onDiscard = { signOut(UnsyncedChoice.DISCARD, onSignedOut) },
                    // "Keep" still signs out; the encrypted data stays for the next sign-in.
                    onKeep = { signOut(UnsyncedChoice.KEEP, onSignedOut) }
                )
            }
        }
    }

    prompt?.let { UnsyncedDataDialog(it) { prompt = null } }
    return { onSignedOut -> signOut(UnsyncedChoice.ASK, onSignedOut) }
}