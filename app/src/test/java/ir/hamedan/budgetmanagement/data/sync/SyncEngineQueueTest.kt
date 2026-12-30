package ir.hamedan.budgetmanagement.data.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.models.SyncMetadataEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.network.SyncApi
import ir.hamedan.budgetmanagement.data.security.AuthSessionStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class SyncEngineQueueTest {
    private lateinit var db: AppDatabase
    private val api = mockk<SyncApi>()
    private val session = mockk<AuthSessionStore>(relaxed = true)
    private val keys = mockk<SyncKeyManager>(relaxed = true)
    private val sent = mutableListOf<String>()
    private var revision = 0L
    private var calls = 0
    private var cutAtCall = -1

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
        ).allowMainThreadQueries().build()
        every { session.accessToken() } returns "token"
        every { session.deviceId() } returns "device-1"
        every { keys.encrypt(any()) } returns SyncKeyManager.EncryptedPayload(byteArrayOf(1), byteArrayOf(2))
        every { api.sync(any(), any(), any(), any()) } answers {
            if (++calls == cutAtCall) throw IOException("network cut")
            val changes = arg<List<SyncApi.SyncChange>>(3)
            sent += changes.map { it.entityId }
            val accepted = changes.map { SyncAcks.Ack(it.entityType, it.entityId, it.version, ++revision) }
            SyncApi.SyncResponse(emptyList(), emptyList(), revision, false, accepted)
        }
    }

    @After fun tearDown() = db.close()

    private suspend fun queue(count: Int) = repeat(count) { i ->
        db.transactionDao().insertTransaction(TransactionEntity("t$i", "x", 1L, "c", "EXPENSE", 1L, "", 1L, 1L))
        db.syncMetadataDao().upsert(SyncMetadataEntity("TRANSACTION", "t$i", updatedAt = i.toLong(), deviceId = "device-1"))
    }

    private fun engine() = SyncEngine(db, api, session, keys)

    private fun drains(count: Int) = runBlocking {
        queue(count)
        assertTrue(engine().sync() is SyncEngine.SyncResult.Success)
        assertEquals(count, sent.toSet().size)
        assertEquals(count, sent.size)
        assertEquals(0, db.syncMetadataDao().countPending())
    }

    @Test fun `250 queued records drain`() = drains(250)

    @Test fun `1000 queued records drain`() = drains(1000)

    @Test fun `a network cut mid sync loses and duplicates nothing`() = runBlocking {
        queue(250)
        cutAtCall = 2
        assertTrue(runCatching { engine().sync() }.exceptionOrNull() is IOException)
        assertEquals(150, db.syncMetadataDao().countPending())
        engine().sync()
        assertEquals(250, sent.size)
        assertEquals(0, db.syncMetadataDao().countPending())
    }

    @Test fun `a deletion waiting for a later batch survives tombstone cleanup`() = runBlocking {
        queue(100)
        db.syncMetadataDao().upsert(
            SyncMetadataEntity(
                "TRANSACTION", "gone", version = 2, lastSyncedVersion = 1,
                updatedAt = 1_000_000L, isDeleted = true, deviceId = "device-1", serverRevision = 1L
            )
        )
        engine().sync()
        assertTrue("gone" in sent)
    }
}