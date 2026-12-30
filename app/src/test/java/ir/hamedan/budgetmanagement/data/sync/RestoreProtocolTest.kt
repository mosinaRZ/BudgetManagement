package ir.hamedan.budgetmanagement.data.sync

import ir.hamedan.budgetmanagement.data.network.ApiException
import ir.hamedan.budgetmanagement.data.network.SessionEnd
import ir.hamedan.budgetmanagement.data.network.SyncApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreProtocolTest {
    private fun change(id: String, version: Int = 1, nonce: Byte = 1) =
        SyncApi.SyncChange("TRANSACTION", id, byteArrayOf(nonce), byteArrayOf(nonce), version, false, 5L)

    @Test fun `a re-encrypted retry keeps its request id`() {
        val first = SyncRequestIds.forBatch("d", listOf(change("a"), change("b")))
        assertEquals(first, SyncRequestIds.forBatch("d", listOf(change("b", nonce = 9), change("a", nonce = 8))))
        assertNotEquals(first, SyncRequestIds.forBatch("d", listOf(change("a", version = 2), change("b"))))
        assertNotEquals(first, SyncRequestIds.forBatch("other", listOf(change("a"), change("b"))))
    }

    @Test fun `every pull has its own request id`() {
        assertNotEquals(SyncRequestIds.forBatch("d", emptyList()), SyncRequestIds.forBatch("d", emptyList()))
    }

    @Test fun `progress of a 20000 record restore`() {
        var progress: RestoreProgress? = null
        repeat(199) { page ->
            progress = RestoreProgress.next(progress, true, 100, true, 20_000L - 100 * (page + 1))
        }
        assertEquals(19_900, progress?.received)
        assertEquals(0.995f, progress?.fraction)
        assertNull(RestoreProgress.next(progress, true, 100, false, null))
    }

    @Test fun `an ordinary catch-up shows no progress`() {
        assertNull(RestoreProgress.next(null, false, 100, true, 50L))
    }

    @Test fun `only the backend's own codes end a session`() {
        assertFalse(SessionEnd.endsSession(ApiException(403, null, "proxy page")))
        assertFalse(SessionEnd.endsSession(ApiException(403, "FORBIDDEN", "x")))
        assertFalse(SessionEnd.endsSession(ApiException(401, null, "captive portal")))
        assertTrue(SessionEnd.endsSession(ApiException(401, "UNAUTHORIZED", "x")))
        assertTrue(SessionEnd.endsSession(ApiException(401, "DEVICE_REMOVED", "x")))
    }
}
