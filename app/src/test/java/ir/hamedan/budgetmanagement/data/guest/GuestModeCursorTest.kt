package ir.hamedan.budgetmanagement.data.guest

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import ir.hamedan.budgetmanagement.data.local.SyncLocalDataSource
import ir.hamedan.budgetmanagement.data.local.dao.UserDao
import ir.hamedan.budgetmanagement.data.local.models.SyncStateEntity
import ir.hamedan.budgetmanagement.data.repository.SyncStateRepository
import ir.hamedan.budgetmanagement.data.sync.SyncGate
import kotlinx.coroutines.runBlocking
import org.junit.Test

class GuestModeCursorTest {
    @Test fun `opening guest mode after a wipe does not restore the old cursor`() = runBlocking {
        val state = mockk<SyncStateRepository>(relaxed = true)
        val local = mockk<SyncLocalDataSource>(relaxed = true)
        val users = mockk<UserDao>(relaxed = true)
        coEvery { state.get() } returns
            SyncStateEntity(deviceId = "d", accountUserId = "a", lastServerRevision = 500)
        coEvery { local.pendingChangeCount() } returns 0
        coEvery { users.getById(any()) } returns null
        val manager = GuestModeManager(mockk(relaxed = true), users, state, local, { false }, SyncGate())

        manager.startSession().getOrThrow()

        coVerify(exactly = 1) { local.clearAccountData() }
        coVerify(exactly = 0) { state.save(any()) }
    }
}
