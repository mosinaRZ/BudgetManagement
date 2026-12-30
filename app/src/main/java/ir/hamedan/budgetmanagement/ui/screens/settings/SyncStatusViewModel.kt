package ir.hamedan.budgetmanagement.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hamedan.budgetmanagement.data.local.dao.SyncIssueDao
import ir.hamedan.budgetmanagement.data.local.dao.SyncMetadataDao
import ir.hamedan.budgetmanagement.data.local.dao.SyncStateDao
import ir.hamedan.budgetmanagement.data.local.models.SyncIssueEntity
import ir.hamedan.budgetmanagement.data.sync.SyncEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SyncStatus(
    val lastSuccessAt: Long = 0L,
    val pending: Int = 0,
    val error: String? = null,
    val quarantined: List<SyncIssueEntity> = emptyList(),
    val conflicts: List<SyncIssueEntity> = emptyList(),
    val syncing: Boolean = false
)

class SyncStatusViewModel(
    private val engine: SyncEngine,
    stateDao: SyncStateDao,
    metadataDao: SyncMetadataDao,
    issueDao: SyncIssueDao
) : ViewModel() {
    private val syncing = MutableStateFlow(false)

    val restoreProgress = engine.restoreProgress

    val status = combine(
        stateDao.observe(), metadataDao.observePendingCount(), issueDao.observeAll(), syncing
    ) { state, pending, issues, busy ->
        SyncStatus(
            lastSuccessAt = state?.lastSuccessfulSyncAt ?: 0L,
            pending = pending,
            error = state?.lastError,
            quarantined = issues.filter { it.kind != SyncIssueEntity.CONFLICT },
            conflicts = issues.filter { it.kind == SyncIssueEntity.CONFLICT },
            syncing = busy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncStatus())

    fun retry() = launchAction {
        engine.retryQuarantined()
        engine.sync()
    }

    fun useMine(issueId: String) = launchAction {
        engine.keepLocalVersion(issueId)
        engine.sync()
    }

    fun dismiss(issueId: String) = launchAction { engine.dismissIssue(issueId) }

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            syncing.value = true
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The engine recorded the reason; it is shown from the database.
            } finally {
                syncing.value = false
            }
        }
    }
}
