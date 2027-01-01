package ir.hamedan.budgetmanagement.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo.State
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncSchedulerPolicyTest {
    private fun policy(vararg work: Pair<State, Int>) = SyncScheduler.policyFor(work.toList())

    @Test fun `a sync waiting to retry is restarted`() =
        assertEquals(ExistingWorkPolicy.REPLACE, policy(State.ENQUEUED to 3))

    @Test fun `a running sync gets one follow-up`() {
        assertEquals(ExistingWorkPolicy.APPEND_OR_REPLACE, policy(State.RUNNING to 0))
        assertEquals(ExistingWorkPolicy.KEEP, policy(State.RUNNING to 0, State.BLOCKED to 0))
    }

    @Test fun `a fresh or finished sync is left to KEEP`() {
        assertEquals(ExistingWorkPolicy.KEEP, policy(State.ENQUEUED to 0))
        assertEquals(ExistingWorkPolicy.KEEP, policy(State.SUCCEEDED to 1))
    }
}
