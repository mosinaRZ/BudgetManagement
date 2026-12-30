package ir.hamedan.budgetmanagement.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.mockk.mockk
import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.SyncLocalDataSourceImpl
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.security.DeviceIdentityStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    manifest = Config.NONE,
    application = android.app.Application::class
)
class ApiHttpClientTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
    ).allowMainThreadQueries().build()

    @After fun tearDown() = db.close()

    @Test fun `saving an existing record never changes its creation time`() = runBlocking {
        val local = SyncLocalDataSourceImpl(
            db, mockk<DeviceIdentityStore>(relaxed = true), mockk<SyncKeyManager>(relaxed = true), mockk(relaxed = true)
        )
        val repository = DebtCreditRepositoryImpl(db.debtCreditDao(), db.debtPaymentDao(), local)
        val first = DebtCreditEntity(id = "d", type = "DEBT", personName = "Ali", totalAmount = 10, createdAt = 100)
        repository.insertOrUpdate(first)

        repository.insertOrUpdate(first.copy(personName = "Reza", createdAt = 999))
        assertEquals(100L, db.debtCreditDao().getById("d")?.createdAt)

        repository.update(first.copy(createdAt = 999))
        assertEquals(100L, db.debtCreditDao().getById("d")?.createdAt)
    }
}
