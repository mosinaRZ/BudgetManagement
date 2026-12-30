package ir.hamedan.budgetmanagement.data.sync

/** Progress of a download that needs several pages, typically the first one after signing in. */
data class RestoreProgress(
    val received: Int,
    /** Null when the server does not say how much is left. */
    val remaining: Long?,
    /** Paused by the server's rate limit or a failed request; it continues by itself. */
    val waiting: Boolean = false
) {
    val fraction: Float?
        get() = remaining?.let { left ->
            val total = received + left
            if (total <= 0L) null else received.toFloat() / total
        }

    companion object {
        /** A catch-up this large is worth showing even when it is not the first download. */
        private const val LARGE_BACKLOG = 200L

        /** The progress after one page; null when nothing (more) should be shown. */
        fun next(previous: RestoreProgress?, fromStart: Boolean, pageSize: Int, hasMore: Boolean, remaining: Long?): RestoreProgress? {
            if (!hasMore) return null
            if (previous == null && !fromStart && (remaining ?: 0L) < LARGE_BACKLOG) return null
            return RestoreProgress((previous?.received ?: 0) + pageSize, remaining)
        }
    }
}
