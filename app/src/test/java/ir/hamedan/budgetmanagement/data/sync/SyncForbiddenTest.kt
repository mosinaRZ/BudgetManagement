package ir.hamedan.budgetmanagement.data.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.network.ApiException
import ir.hamedan.budgetmanagement.data.network.SyncApi
import ir.hamedan.budgetmanagement.data.security.AuthSessionStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    application = Application::class
)
class SyncForbiddenTest {
    private lateinit var db: AppDatabase
    private val api = mockk<SyncApi>()
    private val session = mockk<AuthSessionStore>(relaxed = true)
    private val keys = mockk<SyncKeyManager>(relaxed = true)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
        ).allowMainThreadQueries().build()
        every { session.accessToken() } returns "token"
        every { session.deviceId() } returns "device-1"
    }

    @After fun tearDown() = db.close()

    @Test fun `a 403 from a proxy does not sign the user out`() = runBlocking {
        every { api.sync(any(), any(), any(), any()) } throws ApiException(403, null, "blocked")
        assertTrue(runCatching { SyncEngine(db, api, session, keys).sync() }.exceptionOrNull() is ApiException)
        verify(exactly = 0) { session.clearSession(any(), any()) }
    }
}
