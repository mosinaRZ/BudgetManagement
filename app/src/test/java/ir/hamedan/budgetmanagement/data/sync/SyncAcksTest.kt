package ir.hamedan.budgetmanagement.data.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncAcksTest {
    private val sent = listOf(SyncAcks.Sent("T", "a", 2), SyncAcks.Sent("T", "b", 1))
    private fun ack(id: String, version: Int) = SyncAcks.Ack("T", id, version, 7)

    @Test fun `accepted list acknowledges records missing from the pulled page`() {
        assertEquals(listOf(ack("a", 2)), SyncAcks.resolve(sent, listOf(ack("a", 2)), emptyList()))
    }

    @Test fun `an empty accepted list acknowledges nothing even if records were pulled`() {
        assertEquals(emptyList<SyncAcks.Ack>(), SyncAcks.resolve(sent, emptyList(), listOf(ack("a", 2))))
    }

    @Test fun `an older server is acknowledged from the pulled page with matching versions only`() {
        assertEquals(listOf(ack("b", 1)), SyncAcks.resolve(sent, null, listOf(ack("a", 9), ack("b", 1))))
    }
}