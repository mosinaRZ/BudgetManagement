package ir.hamedan.budgetmanagement.data.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.models.SyncIssueEntity
import ir.hamedan.budgetmanagement.data.local.models.SyncMetadataEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.network.SyncApi
import ir.hamedan.budgetmanagement.data.security.AuthSessionStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** C-02 and H-02. The fake key manager "encrypts" by copying. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    application = Application::class
)
class SyncIssuesTest {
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
        every { keys.encrypt(any()) } answers { SyncKeyManager.EncryptedPayload(firstArg(), byteArrayOf(1)) }
        every { keys.decrypt(any(), any()) } answers { firstArg() }
    }

    @After fun tearDown() = db.close()

    private fun tx(id: String, title: String) = TransactionEntity(id, title, 5L, "c", "EXPENSE", 1L, "", 1L, 1L)

    private fun change(id: String, body: String, version: Int, revision: Long) = SyncApi.SyncChange(
        SyncEntityType.TRANSACTION, id, body.toByteArray(), byteArrayOf(1), version, false, 2L, revision, 1
    )

    private fun body(id: String, title: String) =
        """{"id":"$id","title":"$title","amount":5,"categoryId":"c","type":"EXPENSE","timestamp":1,"note":"","createdAt":1,"updatedAt":2}"""

    private suspend fun queue(id: String, version: Int = 1) = db.syncMetadataDao().upsert(
        SyncMetadataEntity(SyncEntityType.TRANSACTION, id, version = version, deviceId = "device-1")
    )

    private fun answer(
        changes: List<SyncApi.SyncChange> = emptyList(),
        conflicts: List<SyncApi.SyncChange> = emptyList()
    ) {
        every { api.sync(any(), any(), any(), any()) } answers {
            val sent = arg<List<SyncApi.SyncChange>>(3)
            val accepted = sent.filter { c -> conflicts.none { it.entityId == c.entityId } }
                .map { SyncAcks.Ack(it.entityType, it.entityId, it.version, 50L) }
            SyncApi.SyncResponse(changes, conflicts, 50L, false, accepted)
        }
    }

    @Test fun `an orphan is quarantined and the rest still syncs`() = runBlocking {
        queue("orphan")
        db.transactionDao().insertTransaction(tx("ok", "x"))
        queue("ok")
        answer()

        assertTrue(SyncEngine(db, api, session, keys).sync() is SyncEngine.SyncResult.Success)

        assertEquals("ORPHAN", db.syncIssueDao().byKind(SyncIssueEntity.QUARANTINE_OUT).single().reason)
        assertEquals(1, db.syncMetadataDao().countPending())
    }

    @Test fun `an unreadable incoming record does not block the cursor`() = runBlocking {
        answer(changes = listOf(change("bad", "not json", 1, 40), change("good", body("good", "g"), 1, 41)))

        SyncEngine(db, api, session, keys).sync()

        assertEquals(50L, db.syncStateDao().get()?.lastServerRevision)
        assertEquals("g", db.transactionDao().getById("good")?.title)
        assertEquals("bad", db.syncIssueDao().byKind(SyncIssueEntity.QUARANTINE_IN).single().entityId)
    }

    @Test fun `the losing side of a conflict is kept and can win again`() = runBlocking {
        db.transactionDao().insertTransaction(tx("t", "mine"))
        queue("t", version = 2)
        answer(conflicts = listOf(change("t", body("t", "theirs"), 3, 40)))
        val engine = SyncEngine(db, api, session, keys)

        engine.sync()

        assertEquals("theirs", db.transactionDao().getById("t")?.title)
        val issue = db.syncIssueDao().byKind(SyncIssueEntity.CONFLICT).single()
        assertTrue("mine" in issue.payload!!)

        engine.keepLocalVersion(issue.id)

        assertEquals("mine", db.transactionDao().getById("t")?.title)
        assertEquals(4, db.syncMetadataDao().get(SyncEntityType.TRANSACTION, "t")?.version)
    }
}
