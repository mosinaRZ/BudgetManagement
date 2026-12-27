package ir.hamedan.budgetmanagement.data.sync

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
    private val maxThrottleWaits: Int = 15,
    private val throttleDelayMs: Long = 6_500L,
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
        data object Throttled : Exchange
        data object ReauthenticationRequired : Exchange
    }

    sealed interface Outcome {
        data class Finished(val applied: Int, val conflicts: Int, val cursor: Long) : Outcome
        data class Incomplete(val pending: Int, val cursor: Long) : Outcome
        data object ReauthenticationRequired : Outcome
    }

    suspend fun <T> run(rounds: Rounds<T>): Outcome {
        var cursor = rounds.cursor()
        var pending = rounds.pending()
        var applied = 0
        var conflicts = 0
        var stalled = 0
        var waits = 0
        var count = 0
        while (true) {
            when (val result = rounds.exchange(pending.take(batchSize), cursor)) {
                Exchange.ReauthenticationRequired -> return Outcome.ReauthenticationRequired
                Exchange.Throttled -> {
                    if (++waits > maxThrottleWaits) return Outcome.Incomplete(pending.size, cursor)
                    sleep(throttleDelayMs)
                }
                is Exchange.Done -> {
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