package ir.hamedan.budgetmanagement.data.network

import ir.hamedan.budgetmanagement.data.sync.SyncAcks
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import ir.hamedan.budgetmanagement.data.time.ApiTime

class SyncApi(private val client: AuthenticatedApiClient) {

    fun sync(
        requestId: String,
        deviceId: String,
        cursor: Long,
        changes: List<SyncChange>
    ): SyncResponse {
        val body = JSONObject()
            .put("protocolVersion", SyncContract.PROTOCOL_VERSION)
            .put("schemaVersion", SyncContract.SCHEMA_VERSION)
            .put("requestId", requestId)
            .put("deviceId", deviceId)
            .put("cursor", if (cursor == 0L) "" else cursor.toString())

        val array = JSONArray()
        changes.forEach { change ->
            val item = JSONObject()
                    .put("entityType", change.entityType)
                    .put("entityId", change.entityId)
                    .put("ciphertext", Base64.encodeToString(change.ciphertext, Base64.NO_WRAP))
                    .put("nonce", Base64.encodeToString(change.nonce, Base64.NO_WRAP))
                    .put("version", change.version)
                    .put("isDeleted", change.isDeleted)
                    .put("updatedAt", ApiTime.toApi(change.updatedAt))
                    .put("encryptionKeyVersion", change.encryptionKeyVersion)
            change.baseRevision?.let { item.put("baseRevision", it) }
            array.put(item)
        }
        body.put("changes", array)

        val response = client.request("POST", "/api/v1/sync", body)
        if (response.statusCode !in 200..299) {
            throw ApiException(
                response.statusCode, response.errorCode(), response.errorMessage("همگام‌سازی ناموفق بود."),
                retryAfterSeconds = response.retryAfterSeconds
            )
        }

        val json = response.json()
        return SyncResponse(
            changes = parseChanges(json.optJSONArray("changes")),
            conflicts = parseChanges(json.optJSONArray("conflicts")),
            nextCursor = json.optString("nextCursor").toLongOrNull() ?: cursor,
            hasMore = json.optBoolean("hasMore", false),
            accepted = parseAccepted(json.optJSONArray("accepted")),
            rejected = parseRejected(json.optJSONArray("rejected")),
            remaining = if (json.has("remaining")) json.optLong("remaining") else null
        )
    }

    private fun parseRejected(array: JSONArray?): List<Rejected> {
        if (array == null) return emptyList()
        return List(array.length()) { i ->
            val item = array.getJSONObject(i)
            Rejected(item.getString("entityType"), item.getString("entityId"), item.getString("code"))
        }
    }

    /** `null` means the server predates explicit acknowledgements. */
    private fun parseAccepted(array: JSONArray?): List<SyncAcks.Ack>? {
        if (array == null) return null
        return List(array.length()) { i ->
            val item = array.getJSONObject(i)
            SyncAcks.Ack(
                entityType = item.getString("entityType"),
                entityId = item.getString("entityId"),
                version = item.getInt("version"),
                serverRevision = item.getLong("serverRevision")
            )
        }
    }

    private fun parseChanges(array: JSONArray?): List<SyncChange> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                add(
                    SyncChange(
                        entityType = item.getString("entityType"),
                        entityId = item.getString("entityId"),
                        ciphertext = Base64.decode(item.optString("ciphertext"), Base64.DEFAULT),
                        nonce = Base64.decode(item.optString("nonce"), Base64.DEFAULT),
                        version = item.getInt("version"),
                        isDeleted = item.getBoolean("isDeleted"),
                        updatedAt = ApiTime.fromApi(item.getString("updatedAt")),
                        serverRevision = item.optLong("serverRevision", 0L),
                        encryptionKeyVersion = item.optInt("encryptionKeyVersion", SyncContract.DEFAULT_KEY_VERSION)
                    )
                )
            }
        }
    }

    data class SyncChange(
        val entityType: String,
        val entityId: String,
        val ciphertext: ByteArray,
        val nonce: ByteArray,
        val version: Int,
        val isDeleted: Boolean,
        val updatedAt: Long,
        val serverRevision: Long = 0L,
        val encryptionKeyVersion: Int = SyncContract.DEFAULT_KEY_VERSION,
        /** Server revision this edit was made on top of; lets the server detect concurrent edits. */
        val baseRevision: Long? = null
    )

    data class Rejected(val entityType: String, val entityId: String, val code: String)

    data class SyncResponse(
        val changes: List<SyncChange>,
        val conflicts: List<SyncChange>,
        val nextCursor: Long,
        val hasMore: Boolean,
        val accepted: List<SyncAcks.Ack>? = null,
        val rejected: List<Rejected> = emptyList(),
        /** Records still to download after this page; null from older servers and on the last page. */
        val remaining: Long? = null
    )
}