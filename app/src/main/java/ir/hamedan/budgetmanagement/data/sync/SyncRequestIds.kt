package ir.hamedan.budgetmanagement.data.sync

import ir.hamedan.budgetmanagement.data.network.SyncApi
import java.util.UUID

/**
 * The request id of an upload is derived from what it uploads, so a retry of the same batch (also
 * after the process died) carries the same id and the server replays its earlier verdict. Only
 * record identities and versions go in, never content.
 *
 * A pull without changes is read-only and gets a fresh id every time.
 */
object SyncRequestIds {
    fun forBatch(deviceId: String, changes: List<SyncApi.SyncChange>): String {
        if (changes.isEmpty()) return UUID.randomUUID().toString()
        val identity = changes
            .map { "${it.entityType}|${it.entityId}|${it.version}|${it.isDeleted}|${it.updatedAt}|${it.encryptionKeyVersion}|${it.baseRevision}" }
            .sorted()
            .joinToString("\n", prefix = "$deviceId\n")
        return UUID.nameUUIDFromBytes(identity.toByteArray(Charsets.UTF_8)).toString()
    }
}
