package ir.hamedan.budgetmanagement.data.sync

import ir.hamedan.budgetmanagement.testing.FakeCategoryRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncGateTest {
    private val gate = SyncGate()

    /** Lets every started coroutine run until it suspends. */
    private suspend fun settle() = repeat(20) { yield() }

    @Test fun `callers arriving during a run share one follow-up run`() = runBlocking {
        val release = CompletableDeferred<Unit>()
        var runs = 0
        val block: suspend () -> Int = { val n = ++runs; if (n == 1) release.await(); n }
        val first = async { gate.singleFlight(block) }
        settle()
        val late = List(5) { async { gate.singleFlight(block) } }
        settle()
        release.complete(Unit)
        assertEquals(1, first.await())
        assertEquals(List(5) { 2 }, late.awaitAll())
        assertEquals(2, runs)
    }

    @Test fun `a later call runs again`() = runBlocking {
        var runs = 0
        gate.singleFlight { ++runs }
        gate.singleFlight { ++runs }
        assertEquals(2, runs)
    }

    @Test fun `a failure is shared with the callers of that run`() = runBlocking {
        val release = CompletableDeferred<Unit>()
        var runs = 0
        val block: suspend () -> Unit = {
            if (++runs == 1) release.await() else throw IOException("offline")
        }
        val first = async { gate.singleFlight(block) }
        settle()
        val late = List(3) { async { runCatching { gate.singleFlight(block) } } }
        settle()
        release.complete(Unit)
        first.await()
        assertTrue(late.awaitAll().all { it.exceptionOrNull() is IOException })
        assertEquals(2, runs)
    }

    @Test fun `a cancelled leader does not decide for the followers`() = runBlocking {
        var runs = 0
        val block: suspend () -> Int = { if (++runs == 1) CompletableDeferred<Unit>().await(); runs }
        val leader = launch { gate.singleFlight(block) }
        settle()
        val follower = async { gate.singleFlight(block) }
        settle()
        leader.cancelAndJoin()
        assertEquals(2, withTimeout(1_000) { follower.await() })
    }

    @Test fun `nothing syncs during an exclusive section and it may be re-entered`() = runBlocking {
        val release = CompletableDeferred<Unit>()
        var synced = false
        val wipe = launch { gate.exclusive { gate.exclusive { release.await() } } }
        settle()
        val sync = launch { gate.singleFlight { synced = true } }
        settle()
        assertFalse(synced)
        release.complete(Unit)
        wipe.join()
        sync.join()
        assertTrue(synced)
    }

    @Test fun `concurrent seeding creates every default category once`() = runBlocking {
        val categories = FakeCategoryRepository()
        val seeder = DefaultCategorySeeder(
            gate, categories, isAuthenticated = { false }, sync = { false }, accountHasHistory = { false }
        )
        List(3) { launch { seeder.seedIfNeeded() } }.forEach { it.join() }
        assertEquals(9, categories.inserted.size)
        assertEquals(9, categories.inserted.map { it.id }.toSet().size)
    }
}