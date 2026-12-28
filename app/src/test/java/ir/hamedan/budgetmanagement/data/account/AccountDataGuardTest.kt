package ir.hamedan.budgetmanagement.data.account

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDataGuardTest {
    private class FakePort(
        var signedIn: Boolean = true,
        var bound: String? = "user-a",
        var pending: Int = 0,
        var online: Boolean = false
    ) : AccountDataGuard.Port {
        var wiped = false
        var sessionEnded = false
        override fun isAuthenticated() = signedIn
        override suspend fun boundAccountId() = bound
        override suspend fun pendingCount() = pending
        override suspend fun trySync() { if (online) pending = 0 }
        override suspend fun wipeIfSynced(): Int {
            if (pending == 0) wipeAll()
            return pending
        }
        override suspend fun wipeAll() { note("wipe"); wiped = true; pending = 0; bound = null }
        override suspend fun endSession() { note("endSession"); signedIn = false; sessionEnded = true }
        override suspend fun markSyncRequired() = Unit

        private var held = false
        /** Every destructive or session-ending step must happen with synchronization locked out. */
        val outsideLock = mutableListOf<String>()
        override suspend fun <T> exclusive(block: suspend () -> T): T {
            val before = held
            held = true
            return try { block() } finally { held = before }
        }
        fun note(step: String) { if (!held) outsideLock += step }
    }

    private fun untouched(port: FakePort) {
        assertTrue(!port.wiped && !port.sessionEnded)
    }

    @Test fun `offline logout with pending changes changes nothing and reports the count`() = runBlocking {
        val port = FakePort(pending = 250)
        assertEquals(ExitResult.Unsynced(250), AccountDataGuard(port).logout(UnsyncedChoice.ASK))
        untouched(port)
    }

    @Test fun `offline logout with nothing pending signs out and wipes`() = runBlocking {
        val port = FakePort(pending = 0)
        assertEquals(ExitResult.Done, AccountDataGuard(port).logout(UnsyncedChoice.ASK))
        assertTrue(port.wiped && port.sessionEnded)
    }

    @Test fun `keep signs out and retains the data`() = runBlocking {
        val port = FakePort(pending = 3)
        AccountDataGuard(port).logout(UnsyncedChoice.KEEP)
        assertTrue(port.sessionEnded && !port.wiped)
        assertEquals(3, port.pending)
    }

    @Test fun `only an explicit discard destroys pending changes`() = runBlocking {
        val port = FakePort(pending = 3)
        AccountDataGuard(port).logout(UnsyncedChoice.DISCARD)
        assertTrue(port.wiped && port.sessionEnded)
    }

    @Test fun `logout after an expired session does not wipe unsynced data`() = runBlocking {
        val port = FakePort(signedIn = false, pending = 4)
        assertEquals(ExitResult.Unsynced(4), AccountDataGuard(port).logout(UnsyncedChoice.ASK))
        untouched(port)
    }

    @Test fun `account switch and guest entry are refused after expiry while data is pending`() = runBlocking {
        val port = FakePort(signedIn = false, pending = 4)
        assertEquals(ExitResult.Unsynced(4), AccountDataGuard(port).leaveAccount(UnsyncedChoice.ASK))
        untouched(port)
    }

    @Test fun `another user cannot replace pending data without consent`() = runBlocking {
        val guard = AccountDataGuard(FakePort(signedIn = false, pending = 2))
        val refused = runCatching { guard.requireSafeSignIn("user-b", false) }.exceptionOrNull()
        assertEquals(2, (refused as UnsyncedDataException).pendingCount)
        guard.requireSafeSignIn("user-a", false)
        guard.requireSafeSignIn("user-b", true)
        assertTrue(runCatching { guard.requireSafeSignIn(null, false) }.isFailure)
    }

    @Test fun `guest data with no bound account never blocks sign-in`() = runBlocking {
        AccountDataGuard(FakePort(signedIn = false, bound = null, pending = 9)).requireSafeSignIn("user-b", false)
    }

    @Test fun `wipe and sign-out happen in one locked section`() = runBlocking {
        UnsyncedChoice.entries.forEach { choice ->
            val port = FakePort(pending = 0)
            AccountDataGuard(port).logout(choice)
            assertEquals("$choice", emptyList<String>(), port.outsideLock)
        }
    }
}
