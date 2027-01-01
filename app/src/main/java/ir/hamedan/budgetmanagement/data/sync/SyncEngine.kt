package ir.hamedan.budgetmanagement.data.sync

import android.util.Base64
import androidx.room.withTransaction
import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.models.SyncIssueEntity
import ir.hamedan.budgetmanagement.utils.CategoryRules
import kotlinx.coroutines.CancellationException
import ir.hamedan.budgetmanagement.data.local.dao.*
import ir.hamedan.budgetmanagement.data.local.models.*
import ir.hamedan.budgetmanagement.data.network.ApiException
import ir.hamedan.budgetmanagement.data.network.SyncApi
import ir.hamedan.budgetmanagement.data.network.SessionEnd
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ir.hamedan.budgetmanagement.data.security.AuthSessionStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import ir.hamedan.budgetmanagement.utils.IconRepair
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import ir.hamedan.budgetmanagement.data.time.ApiTime

/**
 * Offline-first synchronization coordinator.
 *
 * P1 decisions:
 * - SyncMetadataEntity.version is the single client-side version authority.
 * - Conflicts use deterministic SERVER_WINS resolution: the authoritative
 *   server record is applied and the local pending version is acknowledged.
 * - Saving-goal/debt balances are derived from immutable operation records,
 *   preventing concurrent devices from overwriting aggregate changes.
 * - Notifications are device-local and are deliberately excluded from cloud sync.
 */
class SyncEngine(
    private val database: AppDatabase,
    private val syncApi: SyncApi,
    private val sessionStore: AuthSessionStore,
    private val syncKeyManager: SyncKeyManager,
    /** Shared with every flow that changes the session or wipes data. */
    private val gate: SyncGate = SyncGate(),
    /** Heals local data (duplicate fallback categories) before anything is pushed. */
    private val repair: suspend () -> Unit = {}
) {
    private val _restoreProgress = MutableStateFlow<RestoreProgress?>(null)
    val restoreProgress: StateFlow<RestoreProgress?> = _restoreProgress.asStateFlow()

    /** True while the current run started with an empty local copy. */
    private var fromStart = false

    suspend fun sync(): SyncResult = gate.singleFlight {
        sessionStore.accessToken() ?: run {
            _restoreProgress.value = null
            return@singleFlight SyncResult.NotAuthenticated
        }
        try {
            fromStart = rounds.cursor() == 0L
            // A fresh start never continues the numbers of an earlier account or attempt.
            if (fromStart) _restoreProgress.value = null
            repair()
            ensureAggregateBaselines()
            retryIncoming()
            when (val outcome = SyncDriver(batchSize = MAX_CHANGES_PER_REQUEST).run(rounds)) {
                is SyncDriver.Outcome.Finished -> {
                    recordAttempt(null)
                    SyncResult.Success(outcome.applied, outcome.conflicts, outcome.cursor)
                }
                is SyncDriver.Outcome.Incomplete -> {
                    recordAttempt("INCOMPLETE")
                    pauseProgress()
                    SyncResult.Incomplete(outcome.pending, outcome.retryAfterMs)
                }
                SyncDriver.Outcome.ReauthenticationRequired -> {
                    _restoreProgress.value = null
                    recordAttempt("SIGN_IN_REQUIRED")
                    SyncResult.ReauthenticationRequired
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            pauseProgress()
            recordAttempt(
                when (e) {
                    is ApiException -> "SERVER"
                    is java.io.IOException -> "NETWORK"
                    else -> "LOCAL"
                }
            )
            throw e
        }
    }

    private fun pauseProgress() = _restoreProgress.update { it?.copy(waiting = true) }

    private suspend fun recordAttempt(error: String?) {
        // A first attempt can fail before any response has created the row.
        sessionStore.deviceId()?.let { database.syncStateDao().insertIfAbsent(SyncStateEntity(id = 1, deviceId = it)) }
        database.syncStateDao().recordAttempt(ApiTime.nowMillis(), error)
    }

    private val rounds = object : SyncDriver.Rounds<SyncMetadataEntity> {
        override suspend fun cursor(): Long = database.syncStateDao().get()?.lastServerRevision ?: 0L

        /** Quarantined versions are left out; a later edit (new version) is tried again. */
        override suspend fun pending(): List<SyncMetadataEntity> {
            val quarantined = database.syncIssueDao().byKind(SyncIssueEntity.QUARANTINE_OUT)
                .map { Triple(it.entityType, it.entityId, it.version) }.toSet()
            return (database.syncMetadataDao().getPendingMetadata() + database.syncMetadataDao().getPendingTombstones())
                .distinctBy { it.entityType to it.entityId }
                .filterNot { Triple(it.entityType, it.entityId, it.version) in quarantined }
        }

        override suspend fun exchange(batch: List<SyncMetadataEntity>, cursor: Long): SyncDriver.Exchange =
            exchangeRound(batch, cursor)
    }

    /** The change to upload, or null after quarantining a record that cannot be encoded. */
    private suspend fun encode(metadata: SyncMetadataEntity, withBase: Boolean): SyncApi.SyncChange? {
        val encrypted = if (metadata.isDeleted) {
            SyncKeyManager.EncryptedPayload(ByteArray(0), ByteArray(0))
        } else {
            val plaintext = try {
                entityJson(metadata.entityType, metadata.entityId)?.toString()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                quarantineOutgoing(metadata, "UNREADABLE")
                return null
            }
            if (plaintext == null) {
                quarantineOutgoing(metadata, "ORPHAN")
                return null
            }
            val bytes = plaintext.toByteArray(StandardCharsets.UTF_8)
            if (bytes.size > MAX_PLAINTEXT_BYTES) {
                quarantineOutgoing(metadata, "TOO_LARGE")
                return null
            }
            syncKeyManager.encrypt(bytes)
        }
        return SyncApi.SyncChange(
            entityType = metadata.entityType,
            entityId = metadata.entityId,
            ciphertext = encrypted.ciphertext,
            nonce = encrypted.nonce,
            version = metadata.version,
            isDeleted = metadata.isDeleted,
            updatedAt = metadata.updatedAt,
            encryptionKeyVersion = metadata.encryptionKeyVersion,
            baseRevision = if (withBase) metadata.serverRevision else null
        )
    }

    private suspend fun quarantineOutgoing(metadata: SyncMetadataEntity, reason: String) {
        database.syncIssueDao().upsert(
            SyncIssueEntity(
                id = SyncIssueEntity.idOf(SyncIssueEntity.QUARANTINE_OUT, metadata.entityType, metadata.entityId),
                kind = SyncIssueEntity.QUARANTINE_OUT, entityType = metadata.entityType,
                entityId = metadata.entityId, reason = reason, payload = null, version = metadata.version,
                ciphertext = null, nonce = null, isDeleted = metadata.isDeleted,
                serverRevision = metadata.serverRevision,
                encryptionKeyVersion = metadata.encryptionKeyVersion, createdAt = ApiTime.nowMillis()
            )
        )
    }

    private suspend fun exchangeRound(
        batch: List<SyncMetadataEntity>,
        cursor: Long,
        withBase: Boolean = true
    ): SyncDriver.Exchange {
        val changes = batch.mapNotNull { encode(it, withBase) }

        val deviceId = sessionStore.deviceId() ?: database.syncStateDao().get()?.deviceId
        ?: error("Device identity is not initialized.")
        val response = try {
            send(deviceId, cursor, changes)
        } catch (e: ApiException) {
            if (SessionEnd.endsSession(e)) {
                sessionStore.clearSession(unexpected = true)
                return SyncDriver.Exchange.ReauthenticationRequired
            }
            if (e.statusCode == 429) {
                pauseProgress()
                return SyncDriver.Exchange.Throttled(e.retryAfterSeconds?.let { it * 1_000L })
            }
            // Servers that predate per-record errors reject the whole request.
            if (e.statusCode == 400 && changes.isNotEmpty()) return isolateRejected(batch, cursor, withBase, e)
            throw e
        }

        database.withTransaction {
            val sentVersions = batch.associate { (it.entityType to it.entityId) to it.version }
            response.changes.forEach { applyOrQuarantine(it, forceServerState = false) }

            // Server wins a conflict (the local version is kept as an issue), unless the record
            // was edited again while the request was in flight: that edit is not judged yet.
            response.conflicts.forEach { conflict ->
                val key = conflict.entityType to conflict.entityId
                val current = database.syncMetadataDao().get(conflict.entityType, conflict.entityId)
                applyOrQuarantine(conflict, forceServerState = current?.version == sentVersions[key])
            }

            response.rejected.forEach { rejected ->
                batch.firstOrNull { it.entityType == rejected.entityType && it.entityId == rejected.entityId }
                    ?.let { quarantineOutgoing(it, rejected.code) }
            }

            // Operation records can arrive before their parent entity because pull order
            // is by global server revision. Rebuild derived aggregates after the whole
            // batch so arrival order cannot corrupt balances.
            rebuildDerivedAggregates()

            SyncAcks.resolve(
                sent = changes.map { SyncAcks.Sent(it.entityType, it.entityId, it.version) },
                accepted = response.accepted,
                pulled = response.changes.map {
                    SyncAcks.Ack(it.entityType, it.entityId, it.version, it.serverRevision)
                }
            ).forEach { ack ->
                database.syncMetadataDao().markSynced(ack.entityType, ack.entityId, ack.version, ack.serverRevision)
                database.syncIssueDao().delete(
                    SyncIssueEntity.idOf(SyncIssueEntity.QUARANTINE_OUT, ack.entityType, ack.entityId)
                )
            }

            val state = database.syncStateDao().get()
                ?: SyncStateEntity(id = 1, deviceId = deviceId)
            database.syncStateDao().insertIfAbsent(state)
            database.syncStateDao().advanceCursor(
                serverRevision = response.nextCursor,
                syncTime = ApiTime.nowMillis(),
                // Quarantined records do not count: retrying cannot help them.
                syncRequired = response.hasMore || rounds.pending().isNotEmpty()
            )
        }
        // Kept for a while: undoing a deletion must continue the record's version history.
        database.syncMetadataDao()
            .deleteSyncedTombstones(response.nextCursor, ApiTime.nowMillis() - TOMBSTONE_RETENTION_MS)

        _restoreProgress.update {
            RestoreProgress.next(it, fromStart, response.changes.size, response.hasMore, response.remaining)
        }

        return SyncDriver.Exchange.Done(
            maxOf(cursor, response.nextCursor), response.hasMore, response.changes.size, response.conflicts.size
        )
    }

    private fun send(deviceId: String, cursor: Long, changes: List<SyncApi.SyncChange>): SyncApi.SyncResponse = try {
        syncApi.sync(SyncRequestIds.forBatch(deviceId, changes), deviceId, cursor, changes)
    } catch (e: ApiException) {
        // The id was already used for something else (a record changed in a way the id does not
        // cover): records are idempotent on the server, so send once more under a fresh id.
        if (e.statusCode != 409 || changes.isEmpty()) throw e
        syncApi.sync(java.util.UUID.randomUUID().toString(), deviceId, cursor, changes)
    }

    /**
     * Finds what a 400 is about: first the optional baseRevision field (unknown to old servers),
     * then, by halving, the single record. A record is blamed only if the same request without
     * it is accepted.
     */
    private suspend fun isolateRejected(
        batch: List<SyncMetadataEntity>,
        cursor: Long,
        withBase: Boolean,
        cause: ApiException
    ): SyncDriver.Exchange {
        if (withBase) return exchangeRound(batch, cursor, withBase = false)
        if (batch.size > 1) return exchangeRound(batch.take(batch.size / 2), cursor, withBase = false)
        val probe = exchangeRound(emptyList(), cursor, withBase = false)
        if (probe is SyncDriver.Exchange.Done) quarantineOutgoing(batch.single(), cause.code ?: "REJECTED")
        return probe
    }

    private suspend fun applyOrQuarantine(change: SyncApi.SyncChange, forceServerState: Boolean) {
        val id = SyncIssueEntity.idOf(SyncIssueEntity.QUARANTINE_IN, change.entityType, change.entityId)
        try {
            applyServerChange(change, forceServerState)
            database.syncIssueDao().get(id)
                ?.takeIf { it.serverRevision <= change.serverRevision }
                ?.let { database.syncIssueDao().delete(id) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The record is kept as received so nothing is lost, and the cursor can move on.
            database.syncIssueDao().upsert(
                SyncIssueEntity(
                    id = id, kind = SyncIssueEntity.QUARANTINE_IN, entityType = change.entityType,
                    entityId = change.entityId, reason = e.javaClass.simpleName, payload = null,
                    version = change.version, ciphertext = change.ciphertext, nonce = change.nonce,
                    isDeleted = change.isDeleted, serverRevision = change.serverRevision,
                    encryptionKeyVersion = change.encryptionKeyVersion, createdAt = ApiTime.nowMillis()
                )
            )
        }
    }

    /** A newer app version may understand a record an older one could not. */
    private suspend fun retryIncoming() {
        val waiting = database.syncIssueDao().byKind(SyncIssueEntity.QUARANTINE_IN)
        if (waiting.isEmpty()) return
        database.withTransaction {
            waiting.sortedBy { it.serverRevision }.forEach { issue ->
                val known = database.syncMetadataDao().get(issue.entityType, issue.entityId)
                if (known != null && known.serverRevision > issue.serverRevision) {
                    database.syncIssueDao().delete(issue.id)
                } else {
                    applyOrQuarantine(
                        SyncApi.SyncChange(
                            issue.entityType, issue.entityId, issue.ciphertext ?: ByteArray(0),
                            issue.nonce ?: ByteArray(0), issue.version, issue.isDeleted, issue.createdAt,
                            issue.serverRevision, issue.encryptionKeyVersion
                        ),
                        forceServerState = false
                    )
                }
            }
            rebuildDerivedAggregates()
        }
    }

    // ------------------------------------------------------------------ user decisions

    /** Makes this device's losing version of a conflict the current one again. */
    suspend fun keepLocalVersion(issueId: String) = gate.exclusive {
        database.withTransaction {
            val issue = database.syncIssueDao().get(issueId)
            if (issue != null && issue.kind == SyncIssueEntity.CONFLICT) {
                val now = ApiTime.nowMillis()
                val payload = issue.payload
                if (payload == null) deleteLocalEntity(issue.entityType, issue.entityId)
                else upsertLocalEntity(issue.entityType, JSONObject(payload))
                recordMutationInTransaction(issue.entityType, issue.entityId, now, payload == null)
                rebuildDerivedAggregates()
                database.syncIssueDao().delete(issueId)
            }
        }
    }

    /**
     * Forgets an issue. For a conflict the synchronized version stays. A record that cannot be
     * uploaded and has no local data any more is also dropped from the queue.
     */
    suspend fun dismissIssue(issueId: String) = gate.exclusive {
        database.withTransaction {
            val issue = database.syncIssueDao().get(issueId) ?: return@withTransaction
            if (issue.kind == SyncIssueEntity.QUARANTINE_OUT && issue.reason == "ORPHAN") {
                database.syncMetadataDao().deleteMetadata(issue.entityType, issue.entityId)
            }
            database.syncIssueDao().delete(issueId)
        }
    }

    /** Puts every quarantined upload back into the queue. */
    suspend fun retryQuarantined() = gate.exclusive {
        database.withTransaction {
            database.syncIssueDao().byKind(SyncIssueEntity.QUARANTINE_OUT)
                .forEach { database.syncIssueDao().delete(it.id) }
        }
    }

    /** Create a one-time baseline operation for legacy aggregate values. */
    private suspend fun ensureAggregateBaselines() {
        val now = ApiTime.nowMillis()
        database.withTransaction {
            database.savingGoalDao().getAllGoalsSnapshot().forEach { goal ->
                val goalMetadata = database.syncMetadataDao().get(SyncEntityType.SAVING_GOAL, goal.id)
                val neverSynced = goalMetadata == null || goalMetadata.serverRevision == 0L
                if (neverSynced && goal.currentAmount != 0L && database.savingGoalOperationDao().getBaseline(goal.id) == null) {
                    val baseline = SavingGoalOperationEntity(
                        goalId = goal.id,
                        deltaAmount = goal.currentAmount,
                        operationType = "BASELINE",
                        createdAt = now,
                        updatedAt = now
                    )
                    database.savingGoalOperationDao().insert(baseline)
                    recordMutationInTransaction(SyncEntityType.SAVING_GOAL_OPERATION, baseline.id, now, false)
                }
            }
            database.debtCreditDao().getAllSnapshot().forEach { debt ->
                val debtMetadata = database.syncMetadataDao().get(SyncEntityType.DEBT_CREDIT, debt.id)
                val neverSynced = debtMetadata == null || debtMetadata.serverRevision == 0L
                if (neverSynced && (debt.paidAmount != 0L || debt.isSettled) && database.debtPaymentDao().getBaseline(debt.id) == null) {
                    val baseline = DebtPaymentEntity(
                        debtCreditId = debt.id,
                        deltaAmount = debt.paidAmount,
                        isSettled = debt.isSettled,
                        operationType = "BASELINE",
                        createdAt = now,
                        updatedAt = now
                    )
                    database.debtPaymentDao().insert(baseline)
                    recordMutationInTransaction(SyncEntityType.DEBT_PAYMENT, baseline.id, now, false)
                }
            }
        }
    }

    private suspend fun recordMutationInTransaction(entityType: String, entityId: String, updatedAt: Long, isDeleted: Boolean) {
        val metadataDao = database.syncMetadataDao()
        val stateDao = database.syncStateDao()
        val existing = metadataDao.get(entityType, entityId)
        val state = stateDao.get() ?: SyncStateEntity(
            id = 1,
            deviceId = sessionStore.deviceId() ?: error("Device identity is not initialized.")
        ).also { stateDao.upsert(it) }
        metadataDao.upsert(
            SyncMetadataEntity(
                entityType = entityType,
                entityId = entityId,
                version = (existing?.version ?: 0) + 1,
                lastSyncedVersion = existing?.lastSyncedVersion ?: 0,
                updatedAt = updatedAt,
                isDeleted = isDeleted,
                deviceId = state.deviceId,
                serverRevision = existing?.serverRevision ?: 0L,
                encryptionKeyVersion = existing?.encryptionKeyVersion ?: syncKeyManager.currentKeyVersion()
            )
        )
        stateDao.markSyncRequired()
    }

    private suspend fun entityJson(entityType: String, id: String): JSONObject? = when (entityType) {
        SyncEntityType.TRANSACTION -> database.transactionDao().getById(id)?.let {
            JSONObject().put("id", it.id).put("title", it.title).put("amount", it.amount)
                .put("categoryId", it.categoryId).put("type", it.type).put("timestamp", it.timestamp)
                .put("note", it.note).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
        }
        SyncEntityType.CATEGORY -> database.categoryDao().getById(id)?.let {
            JSONObject().put("id", it.id).put("title", it.title).put("iconName", it.iconName)
                .put("iconEmoji", it.iconEmoji).put("isExpense", it.isExpense).put("isSystem", it.isSystem)
                .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
        }
        SyncEntityType.BUDGET_LIMIT -> database.budgetLimitDao().getById(id)?.let {
            JSONObject().put("id", it.id).put("categoryId", it.categoryId).put("maxLimit", it.maxLimit)
                .put("isActive", it.isActive).put("startDate", it.startDate).put("endDate", it.endDate)
                .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
        }
        SyncEntityType.DEBT_CREDIT -> database.debtCreditDao().getById(id)?.let {
            // paidAmount/isSettled are ledger-derived and intentionally excluded.
            JSONObject().put("id", it.id).put("type", it.type).put("personName", it.personName)
                .put("totalAmount", it.totalAmount).put("isMonthly", it.isMonthly)
                .put("monthlyAmount", it.monthlyAmount).put("dueDay", it.dueDay).put("dueDateMillis", it.dueDateMillis)
                .put("note", it.note ?: JSONObject.NULL).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
        }
        SyncEntityType.SAVING_GOAL -> database.savingGoalDao().getById(id)?.let {
            // currentAmount is ledger-derived and intentionally excluded.
            JSONObject().put("id", it.id).put("title", it.title).put("targetAmount", it.targetAmount)
                .put("monthlyAmount", it.monthlyAmount).put("icon", it.icon)
                .put("lastAutoDepositTimestamp", it.lastAutoDepositTimestamp).put("createdAt", it.createdAt)
                .put("updatedAt", it.updatedAt)
                .put("depositDay", it.depositDay).put("depositMinute", it.depositMinute)
                .put("depositScheduledAt", it.depositScheduledAt)
        }
        SyncEntityType.SAVING_GOAL_OPERATION -> database.savingGoalOperationDao().getById(id)?.let {
            JSONObject().put("id", it.id).put("goalId", it.goalId).put("deltaAmount", it.deltaAmount)
                .put("operationType", it.operationType).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
                .putOpt("transactionId", it.transactionId)
        }
        SyncEntityType.DEBT_PAYMENT -> database.debtPaymentDao().getById(id)?.let {
            JSONObject().put("id", it.id).put("debtCreditId", it.debtCreditId).put("deltaAmount", it.deltaAmount)
                .put("isSettled", it.isSettled).put("operationType", it.operationType)
                .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
                .putOpt("transactionId", it.transactionId)
        }
        else -> error("Unsupported sync entity type: $entityType")
    }

    private suspend fun applyServerChange(change: SyncApi.SyncChange, forceServerState: Boolean) {
        val metadata = database.syncMetadataDao().get(change.entityType, change.entityId)
        if (!forceServerState && metadata != null && metadata.version > change.version) return
        require(change.encryptionKeyVersion == syncKeyManager.currentKeyVersion()) {
            "Unsupported sync encryption key version: ${change.encryptionKeyVersion}"
        }
        val incoming = if (change.isDeleted) null
        else JSONObject(String(syncKeyManager.decrypt(change.ciphertext, change.nonce), StandardCharsets.UTF_8))
        if (metadata != null && metadata.version > metadata.lastSyncedVersion) keepLoser(metadata, incoming)

        if (change.isDeleted) {
            deleteLocalEntity(change.entityType, change.entityId)
            database.syncMetadataDao().upsert(
                SyncMetadataEntity(
                    entityType = change.entityType,
                    entityId = change.entityId,
                    version = change.version,
                    lastSyncedVersion = change.version,
                    updatedAt = change.updatedAt,
                    isDeleted = true,
                    deviceId = metadata?.deviceId.orEmpty(),
                    serverRevision = change.serverRevision,
                    encryptionKeyVersion = change.encryptionKeyVersion
                )
            )
            return
        }

        // Operation records are immutable. A replay must never apply the delta twice.
        val json = incoming!!
        when (change.entityType) {
            SyncEntityType.SAVING_GOAL_OPERATION -> applyGoalOperation(json)
            SyncEntityType.DEBT_PAYMENT -> applyDebtPayment(json)
            else -> upsertLocalEntity(change.entityType, json)
        }

        database.syncMetadataDao().upsert(
            SyncMetadataEntity(
                entityType = change.entityType,
                entityId = change.entityId,
                version = change.version,
                lastSyncedVersion = change.version,
                updatedAt = change.updatedAt,
                isDeleted = false,
                deviceId = metadata?.deviceId.orEmpty(),
                serverRevision = change.serverRevision,
                encryptionKeyVersion = change.encryptionKeyVersion
            )
        )
    }

    /**
     * The server version is about to replace an edit it has never seen. Keep that edit, unless
     * both say the same thing (creation/modification times aside).
     */
    private suspend fun keepLoser(metadata: SyncMetadataEntity, incoming: JSONObject?) {
        if (metadata.entityType == SyncEntityType.SAVING_GOAL_OPERATION ||
            metadata.entityType == SyncEntityType.DEBT_PAYMENT
        ) return
        val local = if (metadata.isDeleted) null else entityJson(metadata.entityType, metadata.entityId)
        if (local == null && (incoming == null || !metadata.isDeleted)) return
        if (local != null && incoming != null && sameContent(local, incoming)) return
        database.syncIssueDao().upsert(
            SyncIssueEntity(
                id = SyncIssueEntity.idOf(SyncIssueEntity.CONFLICT, metadata.entityType, metadata.entityId),
                kind = SyncIssueEntity.CONFLICT, entityType = metadata.entityType, entityId = metadata.entityId,
                reason = if (incoming == null) "DELETED_ELSEWHERE" else if (local == null) "EDITED_ELSEWHERE" else "BOTH_EDITED",
                payload = local?.toString(), version = metadata.version, ciphertext = null, nonce = null,
                isDeleted = metadata.isDeleted, serverRevision = metadata.serverRevision,
                encryptionKeyVersion = metadata.encryptionKeyVersion, createdAt = ApiTime.nowMillis()
            )
        )
    }

    /** Fields an older app version does not send are not differences. */
    private fun sameContent(local: JSONObject, incoming: JSONObject): Boolean =
        local.keys().asSequence()
            .map { it.toString() }
            .filter { it != "createdAt" && it != "updatedAt" && incoming.has(it) }
            .all { local.get(it).toString() == incoming.get(it).toString() }

    private fun JSONObject.optionalId(name: String): String? =
        if (has(name) && !isNull(name)) getString(name).takeIf { it.isNotBlank() } else null

    private suspend fun applyGoalOperation(j: JSONObject) {
        if (database.savingGoalOperationDao().getById(j.getString("id")) != null) return
        val op = SavingGoalOperationEntity(
            id = j.getString("id"), goalId = j.getString("goalId"), deltaAmount = j.getLong("deltaAmount"),
            operationType = j.optString("operationType", "DELTA"), createdAt = j.getLong("createdAt"), updatedAt = j.getLong("updatedAt"),
            transactionId = j.optionalId("transactionId")
        )
        database.savingGoalOperationDao().insert(op)
        val goal = database.savingGoalDao().getById(op.goalId) ?: return
        val next = if (op.operationType == "BASELINE") op.deltaAmount.coerceAtLeast(0L)
        else (goal.currentAmount + op.deltaAmount).coerceAtLeast(0L)
        database.savingGoalDao().setCurrentAmount(op.goalId, next, op.updatedAt)
    }

    private suspend fun applyDebtPayment(j: JSONObject) {
        if (database.debtPaymentDao().getById(j.getString("id")) != null) return
        val payment = DebtPaymentEntity(
            id = j.getString("id"), debtCreditId = j.getString("debtCreditId"), deltaAmount = j.getLong("deltaAmount"),
            isSettled = j.optBoolean("isSettled", false), operationType = j.optString("operationType", "DELTA"),
            createdAt = j.getLong("createdAt"), updatedAt = j.getLong("updatedAt"),
            transactionId = j.optionalId("transactionId")
        )
        database.debtPaymentDao().insert(payment)
        val debt = database.debtCreditDao().getById(payment.debtCreditId) ?: return
        val next = if (payment.operationType == "BASELINE") payment.deltaAmount.coerceIn(0L, debt.totalAmount)
        else (debt.paidAmount + payment.deltaAmount).coerceIn(0L, debt.totalAmount)
        database.debtCreditDao().setPaidAggregate(payment.debtCreditId, next, payment.isSettled, payment.updatedAt)
    }

    private suspend fun rebuildDerivedAggregates() {
        database.savingGoalDao().getAllGoalsSnapshot().forEach { goal ->
            val operations = database.savingGoalOperationDao().getByGoalId(goal.id)
            val amount = operations.sumOf { it.deltaAmount }.coerceAtLeast(0L)
            database.savingGoalDao().setCurrentAmount(goal.id, amount, goal.updatedAt)
        }

        database.debtCreditDao().getAllSnapshot().forEach { debt ->
            val payments = database.debtPaymentDao().getByDebtCreditId(debt.id)
            val paid = payments.sumOf { it.deltaAmount }.coerceIn(0L, debt.totalAmount)
            val settled = payments.lastOrNull()?.isSettled ?: false
            database.debtCreditDao().setPaidAggregate(debt.id, paid, settled, debt.updatedAt)
        }
    }

    private suspend fun deleteLocalEntity(type: String, id: String) {
        when (type) {
            SyncEntityType.TRANSACTION -> database.transactionDao().deleteTransactionById(id)
            SyncEntityType.CATEGORY -> deleteCategoryWithTransactionReassignment(id)
            SyncEntityType.BUDGET_LIMIT -> database.budgetLimitDao().deleteById(id)
            SyncEntityType.DEBT_CREDIT -> database.debtCreditDao().deleteById(id)
            SyncEntityType.SAVING_GOAL -> database.savingGoalDao().getById(id)?.let { database.savingGoalDao().deleteGoal(it) }
            SyncEntityType.SAVING_GOAL_OPERATION -> database.savingGoalOperationDao().deleteById(id)
            SyncEntityType.DEBT_PAYMENT -> database.debtPaymentDao().deleteById(id)
        }
    }

    /**
     * A category deletion can arrive from another device through sync. Never remove
     * such a category while transactions still point to it: first move those
     * transactions to the local system fallback category, then delete the category.
     * This method is called from applyServerChange(), which already runs inside the
     * surrounding Room transaction.
     */
    private suspend fun deleteCategoryWithTransactionReassignment(categoryId: String) {
        val category = database.categoryDao().getById(categoryId) ?: return

        val fallbackId = CategoryRules.stableDefaultId(UNCATEGORIZED_TITLE)
        if (category.id == fallbackId) {
            // The fallback category is system-owned and must never disappear locally.
            return
        }

        val now = System.currentTimeMillis()
        val transactions = database.transactionDao().getByCategoryId(categoryId)
        val uncategorized = database.categoryDao().getById(fallbackId)
            ?: ir.hamedan.budgetmanagement.data.local.models.CategoryEntity(
                id = fallbackId,
                title = UNCATEGORIZED_TITLE,
                iconEmoji = "📦",
                isExpense = category.isExpense,
                isSystem = true,
                createdAt = now,
                updatedAt = now
            ).also { database.categoryDao().insert(it) }

        database.transactionDao().reassignCategoryForTransactions(
            oldCategoryId = categoryId,
            newCategoryId = uncategorized.id,
            updatedAt = now
        )

        database.categoryDao().delete(category)
    }

    private suspend fun upsertLocalEntity(type: String, j: JSONObject) {
        when (type) {
            SyncEntityType.TRANSACTION -> database.transactionDao().insertTransaction(
                TransactionEntity(j.getString("id"), j.optString("title"), j.getLong("amount"), j.optString("categoryId"), j.optString("type"), j.getLong("timestamp"), j.optString("note"), j.getLong("createdAt"), j.getLong("updatedAt"))
            )
            SyncEntityType.CATEGORY -> database.categoryDao().insert(
                CategoryEntity(j.getString("id"), j.optString("title"), j.optString("iconName"), IconRepair.repair(j.optString("iconEmoji", "📁")), j.optBoolean("isExpense", true), j.optBoolean("isSystem", false), j.getLong("createdAt"), j.getLong("updatedAt"))
            )
            SyncEntityType.BUDGET_LIMIT -> database.budgetLimitDao().insertOrUpdate(
                BudgetLimitEntity(j.getString("id"), j.getString("categoryId"), j.getLong("maxLimit"), j.optBoolean("isActive", true), j.getLong("startDate"), j.getLong("endDate"), j.getLong("createdAt"), j.getLong("updatedAt"))
            )
            SyncEntityType.DEBT_CREDIT -> {
                val id = j.getString("id")
                val current = database.debtCreditDao().getById(id)
                database.debtCreditDao().insertOrUpdate(
                    DebtCreditEntity(
                        id = id,
                        type = j.getString("type"),
                        personName = j.getString("personName"),
                        totalAmount = j.getLong("totalAmount"),
                        paidAmount = current?.paidAmount ?: 0L,
                        isMonthly = j.optBoolean("isMonthly", false),
                        monthlyAmount = j.optLong("monthlyAmount", 0L),
                        dueDay = j.optInt("dueDay", 1),
                        dueDateMillis = j.optLong("dueDateMillis", 0L),
                        note = if (j.isNull("note")) null else j.optString("note"),
                        isSettled = current?.isSettled ?: false,
                        // Creation time never moves. Releases up to 1.2.1 reset it on edit,
                        // so the earliest value seen is the real one.
                        createdAt = listOfNotNull(current?.createdAt?.takeIf { it > 0L }, j.getLong("createdAt")).min(),
                        updatedAt = j.getLong("updatedAt")
                    )
                )
            }
            SyncEntityType.SAVING_GOAL -> {
                val id = j.getString("id")
                val current = database.savingGoalDao().getById(id)
                database.savingGoalDao().insertGoal(
                    SavingGoalEntity(
                        id = id,
                        title = j.getString("title"),
                        targetAmount = j.getLong("targetAmount"),
                        currentAmount = current?.currentAmount ?: 0L,
                        monthlyAmount = j.optLong("monthlyAmount", 0L),
                        icon = IconRepair.repair(j.optString("icon", "🎯")),
                        lastAutoDepositTimestamp = j.optLong("lastAutoDepositTimestamp", 0L),
                        createdAt = j.getLong("createdAt"),
                        updatedAt = j.getLong("updatedAt"),
                        // Records written by releases without schedules do not carry these fields:
                        // that is not a change, so the local schedule is kept.
                        depositDay = if (j.has("depositDay")) j.optInt("depositDay", 0) else current?.depositDay ?: 0,
                        depositMinute = if (j.has("depositMinute")) j.optInt("depositMinute", 0) else current?.depositMinute ?: 0,
                        depositScheduledAt = if (j.has("depositScheduledAt")) j.optLong("depositScheduledAt", 0L)
                        else current?.depositScheduledAt ?: 0L
                    )
                )
            }
        }
    }

    sealed interface SyncResult {
        object NotAuthenticated : SyncResult
        object ReauthenticationRequired : SyncResult
        data class Success(val applied: Int, val conflicts: Int, val cursor: Long) : SyncResult
        /** Stopped early (rate limit or no progress); [pendingCount] changes are still local only. */
        data class Incomplete(val pendingCount: Int, val retryAfterMs: Long? = null) : SyncResult
    }

    companion object {
        private const val TOMBSTONE_RETENTION_MS = 7 * 24 * 60 * 60 * 1000L
        private const val MAX_PLAINTEXT_BYTES = 180 * 1024
        const val MAX_CHANGES_PER_REQUEST = 100
        private const val UNCATEGORIZED_TITLE = "UNCATEGORIZED"
    }
}