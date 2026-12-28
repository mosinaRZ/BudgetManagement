package ir.hamedan.budgetmanagement.data.sync

import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The single point that orders synchronization against everything that must not overlap it.
 * One instance per process (created by AppContainer and shared).
 *
 *  - [singleFlight]: at most one synchronization runs. Callers that arrive while one is running
 *    share ONE follow-up run (a run that started before they arrived may already have read the
 *    queue, so its result cannot answer them).
 *  - [exclusive]: session changes and data wipes. No synchronization runs meanwhile, and results
 *    produced before the block are never handed out afterwards.
 *
 * [exclusive] is re-entrant for the coroutine that holds it (and coroutines it awaits), so a
 * flow such as "sign in" may call helpers that are themselves exclusive. Do not `launch` work
 * from inside the block that outlives it.
 */
class SyncGate {
    private val mutex = Mutex()
    private val runsStarted = AtomicLong()

    // Both guarded by [mutex].
    private var epoch = 0L
    private var lastRun: CompletedRun? = null

    private class CompletedRun(val number: Long, val epoch: Long, val result: Result<Any?>)

    private class Held(val gate: SyncGate) : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<Held>
    }

    suspend fun <T> exclusive(block: suspend () -> T): T {
        if (isHeld()) return block()
        return mutex.withLock {
            try {
                withContext(Held(this)) { block() }
            } finally {
                epoch++
            }
        }
    }

    /** Only synchronization may use this: every caller must expect the same result type. */
    suspend fun <T> singleFlight(block: suspend () -> T): T {
        // Already exclusive: waiting for the lock would deadlock.
        if (isHeld()) return block()
        val arrivedAfter = runsStarted.get()
        return mutex.withLock {
            val shared = lastRun?.takeIf { it.number > arrivedAfter && it.epoch == epoch }
            @Suppress("UNCHECKED_CAST")
            if (shared != null) return@withLock shared.result.getOrThrow() as T

            val number = runsStarted.incrementAndGet()
            val result: Result<T> = try {
                Result.success(withContext(Held(this)) { block() })
            } catch (e: CancellationException) {
                // The leader was cancelled; a waiting caller runs on its own.
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            lastRun = CompletedRun(number, epoch, result)
            result.getOrThrow()
        }
    }

    private suspend fun isHeld(): Boolean = currentCoroutineContext()[Held]?.gate === this
}
