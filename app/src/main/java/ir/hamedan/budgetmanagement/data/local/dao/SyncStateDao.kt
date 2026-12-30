package ir.hamedan.budgetmanagement.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.hamedan.budgetmanagement.data.local.models.SyncStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncStateDao {

    @Query(
        """
        SELECT *
        FROM sync_state
        WHERE id = 1
        LIMIT 1
        """
    )
    suspend fun get(): SyncStateEntity?

    @Query(
        """
        SELECT *
        FROM sync_state
        WHERE id = 1
        LIMIT 1
        """
    )
    fun observe(): Flow<SyncStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: SyncStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(state: SyncStateEntity)

    /** The pull cursor only moves forward; only [resetCursor] (account data wiped) rewinds it. */
    @Query(
        """
        UPDATE sync_state
        SET lastServerRevision = MAX(lastServerRevision, :serverRevision),
            lastSuccessfulSyncAt = :syncTime,
            syncRequired = :syncRequired
        WHERE id = 1
        """
    )
    suspend fun advanceCursor(
        serverRevision: Long,
        syncTime: Long,
        syncRequired: Boolean
    ): Int

    @Query(
        """
        UPDATE sync_state
        SET lastServerRevision = MAX(lastServerRevision, :serverRevision),
            lastSuccessfulSyncAt = :syncTime,
            syncRequired = 0
        WHERE id = 1
        """
    )
    suspend fun markSyncSuccessful(
        serverRevision: Long,
        syncTime: Long
    ): Int

    @Query(
        """
        UPDATE sync_state
        SET syncRequired = 1
        WHERE id = 1
        """
    )
    suspend fun markSyncRequired(): Int

    @Query("""
        UPDATE sync_state
        SET lastServerRevision = 0,
            lastSuccessfulSyncAt = 0,
            accountUserId = NULL,
            syncRequired = 0,
            lastError = NULL,
            lastAttemptAt = 0
        WHERE id = 1
    """)
    suspend fun resetCursor(): Int

    @Query("UPDATE sync_state SET lastAttemptAt = :time, lastError = :error WHERE id = 1")
    suspend fun recordAttempt(time: Long, error: String?)
}
