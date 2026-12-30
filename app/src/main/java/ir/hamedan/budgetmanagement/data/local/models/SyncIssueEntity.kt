package ir.hamedan.budgetmanagement.data.local.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Something synchronization could not settle by itself. Device-local, inside the encrypted
 * database, never uploaded.
 */
@Entity(tableName = "sync_issues")
data class SyncIssueEntity(
    /** "kind:entityType:entityId": one open issue of each kind per record. */
    @PrimaryKey val id: String,
    val kind: String,
    val entityType: String,
    val entityId: String,
    val reason: String,
    /** CONFLICT: this device's version that lost, as sync JSON; null if it was a deletion. */
    val payload: String?,
    /** QUARANTINE_OUT: local version that failed; QUARANTINE_IN: version of the server record. */
    val version: Int,
    val ciphertext: ByteArray?,
    val nonce: ByteArray?,
    val isDeleted: Boolean,
    val serverRevision: Long,
    @ColumnInfo(defaultValue = "1") val encryptionKeyVersion: Int,
    val createdAt: Long
) {
    companion object {
        const val QUARANTINE_OUT = "QUARANTINE_OUT"
        const val QUARANTINE_IN = "QUARANTINE_IN"
        const val CONFLICT = "CONFLICT"
        fun idOf(kind: String, entityType: String, entityId: String) = "$kind:$entityType:$entityId"
    }
}
