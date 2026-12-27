package ir.hamedan.budgetmanagement.data.sync

/** Decides which sent changes may be marked as synced. */
object SyncAcks {
    data class Sent(val entityType: String, val entityId: String, val version: Int)
    data class Ack(val entityType: String, val entityId: String, val version: Int, val serverRevision: Long)

    /**
     * @param accepted the server's explicit acknowledgement list; `null` when the server predates it.
     * @param pulled records of the returned page, used only for such older servers.
     */
    fun resolve(sent: List<Sent>, accepted: List<Ack>?, pulled: List<Ack>): List<Ack> {
        val bySent = (accepted ?: pulled).associateBy { Sent(it.entityType, it.entityId, it.version) }
        return sent.mapNotNull { bySent[it] }
    }
}