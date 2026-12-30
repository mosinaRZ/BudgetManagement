package ir.hamedan.budgetmanagement.data.local

import androidx.room.withTransaction
import ir.hamedan.budgetmanagement.data.local.models.SyncMetadataEntity
import ir.hamedan.budgetmanagement.data.local.models.SyncStateEntity
import ir.hamedan.budgetmanagement.data.security.DeviceIdentityStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import ir.hamedan.budgetmanagement.worker.SyncScheduler

class SyncLocalDataSourceImpl(
    private val database: AppDatabase,
    private val deviceIdentityStore: DeviceIdentityStore,
    private val syncKeyManager: SyncKeyManager,
    private val syncScheduler: SyncScheduler
) : SyncLocalDataSource {

    override suspend fun <T> transaction(block: suspend () -> T): T =
        database.withTransaction { block() }

    override suspend fun <T> mutate(
        entityType: String,
        entityId: String,
        updatedAt: Long,
        block: suspend () -> T
    ): T = database.withTransaction {
        val result = block()
        recordMutationInTransaction(entityType, entityId, updatedAt, false)
        result
    }

    override suspend fun <T> delete(
        entityType: String,
        entityId: String,
        updatedAt: Long,
        block: suspend () -> T
    ): T = database.withTransaction {
        val result = block()
        recordMutationInTransaction(entityType, entityId, updatedAt, true)
        result
    }

    override suspend fun recordMutationInTransaction(
        entityType: String,
        entityId: String,
        updatedAt: Long,
        isDeleted: Boolean
    ) {
        require(entityType.isNotBlank()) { "Entity type cannot be blank." }
        require(entityId.isNotBlank()) { "Entity id cannot be blank." }

        val metadataDao = database.syncMetadataDao()
        val stateDao = database.syncStateDao()
        val existing = metadataDao.get(entityType, entityId)
        val state = stateDao.get() ?: SyncStateEntity(
            id = 1,
            deviceId = deviceIdentityStore.getOrCreate()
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
        syncScheduler.enqueueNow()
    }

    override suspend fun getMetadata(entityType: String, entityId: String): SyncMetadataEntity? =
        database.syncMetadataDao().get(entityType, entityId)

    override suspend fun saveMetadata(metadata: SyncMetadataEntity) {
        database.syncMetadataDao().upsert(metadata)
    }

    override suspend fun markDeleted(entityType: String, entityId: String) {
        database.withTransaction {
            recordMutationInTransaction(entityType, entityId, System.currentTimeMillis(), true)
        }
    }

    override suspend fun getPendingTombstones(): List<SyncMetadataEntity> =
        database.syncMetadataDao().getAllTombstones()

    override suspend fun cleanupSyncedTombstones(serverRevision: Long) {
        require(serverRevision >= 0L)
        database.syncMetadataDao().deleteSyncedTombstones(serverRevision, Long.MAX_VALUE)
    }

    override suspend fun pendingChangeCount(): Int = database.syncMetadataDao().countPending()

    override suspend fun clearAccountDataIfSynced(): Int {
        val pending = database.withTransaction {
            val count = database.syncMetadataDao().countPending()
            if (count == 0) clearTables()
            count
        }
        if (pending == 0) clearDrafts()
        return pending
    }

    override suspend fun clearAccountData() {
        database.withTransaction { clearTables() }
        clearDrafts()
    }

    private suspend fun clearTables() {
        database.syncMetadataDao().clearAll()
        database.syncIssueDao().clearAll()
        database.transactionDao().clearAll()
        database.categoryDao().clearAll()
        database.savingGoalDao().clearAll()
        database.budgetLimitDao().clearAll()
        database.debtCreditDao().clearAll()
        database.savingGoalOperationDao().clearAll()
        database.debtPaymentDao().clearAll()
        database.notificationDao().clearAll()
        database.userDao().clearAll()
        database.syncStateDao().resetCursor()
    }

    private fun clearDrafts() {
        // پیش‌نویس‌های ثبت‌های ناتمام هم متعلق به همین حساب‌اند و نباید به حساب بعدی برسند.
        ir.hamedan.budgetmanagement.data.draft.DraftStore.clearAll()
    }
}