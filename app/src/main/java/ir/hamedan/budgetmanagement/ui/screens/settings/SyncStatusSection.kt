package ir.hamedan.budgetmanagement.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.local.models.SyncIssueEntity
import ir.hamedan.budgetmanagement.di.rememberAppViewModelFactory
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.StringMapper
import ir.hamedan.budgetmanagement.utils.localized
import ir.hamedan.budgetmanagement.utils.money
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONObject

/** Last success, queue, errors, quarantined records and conflicts. */
@Composable
fun SyncStatusSection(isPersian: Boolean) {
    val context = LocalContext.current
    val text = remember(context, isPersian) { context.localized() }
    val viewModel: SyncStatusViewModel = viewModel(factory = rememberAppViewModelFactory())
    val status by viewModel.status.collectAsState()

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text.getString(R.string.sync_title), style = MaterialTheme.typography.titleMedium)
            val last = if (status.lastSuccessAt <= 0L) text.getString(R.string.sync_never) else {
                val time = DateFormat.getTimeInstance(DateFormat.SHORT, if (isPersian) Locale("fa", "IR") else Locale.US)
                    .format(Date(status.lastSuccessAt))
                "${DateUtils.formatTimestamp(status.lastSuccessAt, isPersian)} $time"
            }
            Text(text.getString(R.string.sync_last_success, last))
            Text(text.getString(R.string.sync_pending, status.pending))
            errorText(status.error)?.let {
                Text(text.getString(it), color = MaterialTheme.colorScheme.error)
            }
            val restore by viewModel.restoreProgress.collectAsState()
            restore?.let { ir.hamedan.budgetmanagement.ui.components.RestoreProgressView(it) }
            Button(onClick = viewModel::retry, enabled = !status.syncing) {
                Text(text.getString(R.string.sync_retry))
            }

            if (status.quarantined.isNotEmpty()) {
                Text(
                    text.getString(R.string.sync_quarantine, status.quarantined.size),
                    color = MaterialTheme.colorScheme.error
                )
                Text(text.getString(R.string.sync_quarantine_hint), style = MaterialTheme.typography.bodySmall)
                status.quarantined.forEach { issue ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${issue.entityType} · ${issue.reason}", Modifier.weight(1f))
                        TextButton(onClick = { viewModel.dismiss(issue.id) }) {
                            Text(text.getString(R.string.sync_dismiss))
                        }
                    }
                }
            }

            if (status.conflicts.isNotEmpty()) {
                Text(text.getString(R.string.sync_conflicts), style = MaterialTheme.typography.titleSmall)
                Text(text.getString(R.string.sync_conflict_hint), style = MaterialTheme.typography.bodySmall)
                status.conflicts.forEach { issue ->
                    Column {
                        Text(
                            describe(context, issue, isPersian)
                                ?: text.getString(R.string.sync_conflict_deleted_here)
                        )
                        Row {
                            TextButton(onClick = { viewModel.useMine(issue.id) }, enabled = !status.syncing) {
                                Text(text.getString(R.string.sync_use_mine))
                            }
                            TextButton(onClick = { viewModel.dismiss(issue.id) }) {
                                Text(text.getString(R.string.sync_keep_current))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** This device's losing version in a few words; null when it was a deletion. */
private fun describe(context: android.content.Context, issue: SyncIssueEntity, isPersian: Boolean): String? {
    val json = issue.payload?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
    val name = json.optString("title").ifBlank { json.optString("personName") }
    val amount = listOf("amount", "totalAmount", "targetAmount", "maxLimit")
        .firstOrNull(json::has)?.let(json::getLong)
    return listOfNotNull(
        StringMapper.getCategoryName(name, isPersian).ifBlank { issue.entityType },
        amount?.let(context::money)
    ).joinToString(" · ")
}

private fun errorText(code: String?): Int? = when (code) {
    null -> null
    "NETWORK" -> R.string.sync_error_network
    "SERVER" -> R.string.sync_error_server
    "INCOMPLETE" -> R.string.sync_error_incomplete
    "SIGN_IN_REQUIRED" -> R.string.sync_error_sign_in_required
    else -> R.string.sync_error_local
}
