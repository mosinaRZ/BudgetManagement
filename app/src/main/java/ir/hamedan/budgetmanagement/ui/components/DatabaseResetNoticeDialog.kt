package ir.hamedan.budgetmanagement.ui.components

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Shown once after the local database key was lost and the unreadable database had to be reset
 * (see AppDatabase). Silent data loss is the worst outcome, so the user is told what happened and
 * what can still be done.
 */
@Composable
fun DatabaseResetNoticeDialog(isPersian: Boolean, onDismiss: () -> Unit) {
    val resources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(resources.getString(R.string.database_reset_notice_dialog_local_data_could_not_be))
        },
        text = {
            Text(
                resources.getString(R.string.database_reset_notice_dialog_the_phone_s_security_key)
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(resources.getString(R.string.database_reset_notice_dialog_got_it)) }
        }
    )
}