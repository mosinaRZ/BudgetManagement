package ir.hamedan.budgetmanagement.data.sync

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncDriverTest {
    /** A queue and a server that accepts whatever it receives. */
    private class Fake(records: Int) : SyncDriver.Rounds<Int> {
        val queue = (1..records).toMutableList()
        val received = mutableListOf<Int>()
        var calls = 0
        var cutAtCall = -1
        var throttleAtCall = -1
        var acknowledge = true
        private var cursorValue = 0L

        override suspend fun cursor() = cursorValue
        override suspend fun pending() = queue.toList()
        override suspend fun exchange(batch: List<Int>, cursor: Long): SyncDriver.Exchange {
            calls++
            if (calls == cutAtCall) throw IOException("network cut")
            if (calls == throttleAtCall) return SyncDriver.Exchange.Throttled()
            assertTrue(batch.size <= 100)
            if (acknowledge) {
                received += batch
                queue.removeAll(batch.toSet())
                cursorValue += batch.size
            }
            // hasMore is false: the server has nothing to send back, yet the queue may be long.
            return SyncDriver.Exchange.Done(cursorValue, false, 0, 0)
        }
    }

    private val driver = SyncDriver(sleep = {})

    private fun drains(records: Int, rounds: Int) = runBlocking {
        val fake = Fake(records)
        assertTrue(driver.run(fake) is SyncDriver.Outcome.Finished)
        assertEquals((1..records).toList(), fake.received)
        assertEquals(rounds, fake.calls)
    }

    @Test fun `250 queued records are all sent`() = drains(250, 3)

    @Test fun `1000 queued records are all sent`() = drains(1000, 10)

    @Test fun `an empty queue still pulls once`() = drains(0, 1)

    @Test fun `a network cut keeps the rest queued and the next run finishes`() = runBlocking {
        val fake = Fake(250).apply { cutAtCall = 2 }
        assertTrue(runCatching { driver.run(fake) }.exceptionOrNull() is IOException)
        assertEquals(150, fake.queue.size)
        assertTrue(driver.run(fake) is SyncDriver.Outcome.Finished)
        assertEquals((1..250).toList(), fake.received)
    }

    @Test fun `a server that acknowledges nothing cannot cause an endless loop`() = runBlocking {
        val fake = Fake(5).apply { acknowledge = false }
        assertEquals(SyncDriver.Outcome.Incomplete(5, 0L), driver.run(fake))
        assertEquals(3, fake.calls)
    }

    @Test fun `a rate limit is waited out`() = runBlocking {
        val fake = Fake(250).apply { throttleAtCall = 2 }
        assertTrue(driver.run(fake) is SyncDriver.Outcome.Finished)
        assertEquals(250, fake.received.size)
    }

    @Test fun `permanent rate limiting ends as incomplete`() = runBlocking {
        val always = object : SyncDriver.Rounds<Int> {
            override suspend fun cursor() = 0L
            override suspend fun pending() = listOf(1, 2)
            override suspend fun exchange(batch: List<Int>, cursor: Long) = SyncDriver.Exchange.Throttled()
        }
        assertEquals(SyncDriver.Outcome.Incomplete(2, 0L), driver.run(always))
    }

    /** 20,000 records in 200 pages; the server refuses every fifth request for two seconds. */
    @Test fun `a 20000 record restore honours Retry-After and finishes`() = runBlocking {
        val slept = mutableListOf<Long>()
        var requests = 0
        var cursorValue = 0L
        val rounds = object : SyncDriver.Rounds<Int> {
            override suspend fun cursor() = cursorValue
            override suspend fun pending() = emptyList<Int>()
            override suspend fun exchange(batch: List<Int>, cursor: Long): SyncDriver.Exchange {
                if (++requests % 5 == 0) return SyncDriver.Exchange.Throttled(2_000L)
                cursorValue += 100
                return SyncDriver.Exchange.Done(cursorValue, cursorValue < 20_000, 100, 0)
            }
        }
        val outcome = SyncDriver(jitterMs = { 0L }, sleep = { slept += it }).run(rounds)
        assertEquals(SyncDriver.Outcome.Finished(20_000, 0, 20_000L), outcome)
        assertTrue(slept.size > 15 && slept.all { it == 2_000L })
    }

    @Test fun `without Retry-After the waits grow`() = runBlocking {
        val slept = mutableListOf<Long>()
        val always = object : SyncDriver.Rounds<Int> {
            override suspend fun cursor() = 0L
            override suspend fun pending() = emptyList<Int>()
            override suspend fun exchange(batch: List<Int>, cursor: Long) = SyncDriver.Exchange.Throttled()
        }
        SyncDriver(jitterMs = { 0L }, sleep = { slept += it }).run(always)
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L), slept.take(4))
    }

    @Test fun `a long Retry-After is handed back instead of slept through`() = runBlocking {
        val slept = mutableListOf<Long>()
        val refused = object : SyncDriver.Rounds<Int> {
            override suspend fun cursor() = 0L
            override suspend fun pending() = listOf(1)
            override suspend fun exchange(batch: List<Int>, cursor: Long) = SyncDriver.Exchange.Throttled(600_000L)
        }
        assertEquals(SyncDriver.Outcome.Incomplete(1, 0L, 600_000L), SyncDriver(sleep = { slept += it }).run(refused))
        assertTrue(slept.isEmpty())
    }
}
