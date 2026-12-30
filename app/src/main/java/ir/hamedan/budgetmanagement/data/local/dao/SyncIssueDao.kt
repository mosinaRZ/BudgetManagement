package ir.hamedan.budgetmanagement.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.hamedan.budgetmanagement.data.local.models.SyncIssueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncIssueDao {
    @Query("SELECT * FROM sync_issues ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SyncIssueEntity>>

    @Query("SELECT * FROM sync_issues WHERE kind = :kind")
    suspend fun byKind(kind: String): List<SyncIssueEntity>

    @Query("SELECT * FROM sync_issues WHERE id = :id")
    suspend fun get(id: String): SyncIssueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(issue: SyncIssueEntity)

    @Query("DELETE FROM sync_issues WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM sync_issues")
    suspend fun clearAll()
}
