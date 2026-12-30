package ir.hamedan.budgetmanagement.data.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.SyncStateEntity
import ir.hamedan.budgetmanagement.data.network.SyncApi
import ir.hamedan.budgetmanagement.data.security.AuthSessionStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class SyncCursorTest {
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
        every { keys.currentKeyVersion() } returns 1
    }

    @After fun tearDown() = db.close()

    @Test fun `the pull cursor never moves backwards`() = runBlocking {
        db.syncStateDao().upsert(SyncStateEntity(deviceId = "device-1", lastServerRevision = 500))
        every { api.sync(any(), any(), any(), any()) } returns
            SyncApi.SyncResponse(emptyList(), emptyList(), 10, false, emptyList())

        SyncEngine(db, api, session, keys).sync()

        assertEquals(500L, db.syncStateDao().get()?.lastServerRevision)
    }

    @Test fun `a 1_2_1 client cannot move a debt's creation time forward`() = runBlocking {
        db.debtCreditDao().insertOrUpdate(
            DebtCreditEntity(id = "d", type = "DEBT", personName = "Ali", totalAmount = 10, createdAt = 100, updatedAt = 100)
        )
        val fromOldClient = """{"id":"d","type":"DEBT","personName":"Ali","totalAmount":20,
            "createdAt":900,"updatedAt":900}""".toByteArray()
        every { keys.decrypt(any(), any()) } returns fromOldClient
        val change = SyncApi.SyncChange(
            entityType = SyncEntityType.DEBT_CREDIT, entityId = "d",
            ciphertext = byteArrayOf(1), nonce = byteArrayOf(2), version = 2,
            isDeleted = false, updatedAt = 900, serverRevision = 1, encryptionKeyVersion = 1
        )
        every { api.sync(any(), any(), any(), any()) } returns
            SyncApi.SyncResponse(listOf(change), emptyList(), 1, false, emptyList())

        SyncEngine(db, api, session, keys).sync()

        val merged = db.debtCreditDao().getById("d")!!
        assertEquals(20L, merged.totalAmount)
        assertEquals(100L, merged.createdAt)
    }
}
