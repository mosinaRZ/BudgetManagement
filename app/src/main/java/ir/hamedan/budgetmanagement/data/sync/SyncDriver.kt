package ir.hamedan.budgetmanagement.data.sync

import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * Decides how many request/response rounds one synchronization needs. It is free of Android and
 * database types so the termination rules can be unit tested.
 *
 * A synchronization is finished only when the server has no further page AND nothing local is
 * pending. Guards against endless loops: a limit of consecutive rounds without progress, a limit
 * of rate-limit waits and an absolute round limit.
 */
class SyncDriver(
    private val batchSize: Int = 100,
    private val maxStalledRounds: Int = 3,
    private val maxRounds: Int = 2_000,
    /** Consecutive refusals, without any successful round in between, before giving up. */
    private val maxThrottleWaits: Int = 6,
    /** Longer waits are not slept through; the caller reschedules the work instead. */
    private val maxInlineWaitMs: Long = 30_000L,
    /** Total waiting of one run; keeps a background worker inside its ten-minute limit. */
    private val maxTotalWaitMs: Long = 5 * 60_000L,
    private val jitterMs: () -> Long = { Random.nextLong(0L, 500L) },
    private val sleep: suspend (Long) -> Unit = { delay(it) }
) {
    interface Rounds<T> {
        suspend fun cursor(): Long

        /** Every local change the server has not confirmed, oldest first. */
        suspend fun pending(): List<T>

        /** Sends [batch], then applies and persists the answer. */
        suspend fun exchange(batch: List<T>, cursor: Long): Exchange
    }

    sealed interface Exchange {
        data class Done(val nextCursor: Long, val hasMore: Boolean, val applied: Int, val conflicts: Int) : Exchange
        /** [retryAfterMs] is the server's Retry-After, when it sent one. */
        data class Throttled(val retryAfterMs: Long? = null) : Exchange
        data object ReauthenticationRequired : Exchange
    }

    sealed interface Outcome {
        data class Finished(val applied: Int, val conflicts: Int, val cursor: Long) : Outcome
        data class Incomplete(val pending: Int, val cursor: Long, val retryAfterMs: Long? = null) : Outcome
        data object ReauthenticationRequired : Outcome
    }

    suspend fun <T> run(rounds: Rounds<T>): Outcome {
        var cursor = rounds.cursor()
        var pending = rounds.pending()
        var applied = 0
        var conflicts = 0
        var stalled = 0
        var waits = 0
        var waited = 0L
        var count = 0
        while (true) {
            when (val result = rounds.exchange(pending.take(batchSize), cursor)) {
                Exchange.ReauthenticationRequired -> return Outcome.ReauthenticationRequired
                is Exchange.Throttled -> {
                    // What the server says, otherwise exponential backoff; never zero.
                    val base = result.retryAfterMs ?: (1_000L shl (waits + 1).coerceAtMost(5))
                    val wait = base + jitterMs()
                    if (++waits > maxThrottleWaits || base > maxInlineWaitMs || waited + wait > maxTotalWaitMs) {
                        return Outcome.Incomplete(pending.size, cursor, result.retryAfterMs)
                    }
                    waited += wait
                    sleep(wait)
                }
                is Exchange.Done -> {
                    waits = 0
                    applied += result.applied
                    conflicts += result.conflicts
                    val after = rounds.pending()
                    val progressed = result.nextCursor > cursor || after.toSet() != pending.toSet()
                    cursor = result.nextCursor
                    pending = after
                    if (!result.hasMore && pending.isEmpty()) return Outcome.Finished(applied, conflicts, cursor)
                    stalled = if (progressed) 0 else stalled + 1
                    if (stalled >= maxStalledRounds || ++count >= maxRounds) {
                        return Outcome.Incomplete(pending.size, cursor)
                    }
                }
            }
        }
    }
}