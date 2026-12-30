package ir.hamedan.budgetmanagement.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.sync.RestoreProgress
import ir.hamedan.budgetmanagement.utils.localized

/** "Restoring your data" card with a bar; indeterminate while the total is unknown. */
@Composable
fun RestoreProgressView(progress: RestoreProgress, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val text = remember(context) { context.localized() }
    Surface(modifier.fillMaxWidth(), tonalElevation = 6.dp, shadowElevation = 6.dp, shape = MaterialTheme.shapes.medium) {
        Column(
            Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text.getString(R.string.restore_title), style = MaterialTheme.typography.titleSmall)
            val remaining = progress.remaining
            Text(
                if (remaining == null) text.getString(R.string.restore_received, progress.received)
                else text.getString(R.string.restore_progress, progress.received, progress.received + remaining),
                style = MaterialTheme.typography.bodySmall
            )
            val fraction = progress.fraction
            if (fraction == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            if (progress.waiting) {
                Text(text.getString(R.string.restore_waiting), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
