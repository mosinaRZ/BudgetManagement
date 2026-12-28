package ir.hamedan.budgetmanagement.data.account

/** What the user decided about changes that exist only on this device. */
enum class UnsyncedChoice {
    /** Try to sync; if something is still pending, change nothing and report it. */
    ASK,
    /** Sign out but leave the encrypted local data for a later sign-in to the same account. */
    KEEP,
    /** The user confirmed that the unsynced changes may be destroyed. */
    DISCARD
}

sealed interface ExitResult {
    data object Done : ExitResult
    data class Unsynced(val pendingCount: Int) : ExitResult
}

/** Thrown when a sign-in would replace another account's data that never reached the server. */
class UnsyncedDataException(val pendingCount: Int) :
    IllegalStateException("$pendingCount unsynced changes of another account are on this device")

/**
 * The only place that decides whether account data may leave this device. Every path that would
 * wipe it (sign-out, account switch, sign-in as someone else, guest mode) asks here first.
 */
class AccountDataGuard(private val port: Port) {

    interface Port {
        fun isAuthenticated(): Boolean
        /** Account whose data is in the local database, or `null` (fresh install or guest). */
        suspend fun boundAccountId(): String?
        suspend fun pendingCount(): Int
        /** Best effort; failures are reflected by [pendingCount]. */
        suspend fun trySync()
        /** Atomically wipes only when nothing is pending; returns the pending count (0 = wiped). */
        suspend fun wipeIfSynced(): Int
        suspend fun wipeAll()
        /** Revokes and forgets the credentials; never touches financial data. */
        suspend fun endSession()
        suspend fun markSyncRequired()
        /** Runs [block] with no synchronization in flight and none able to start. */
        suspend fun <T> exclusive(block: suspend () -> T): T
    }

    suspend fun logout(choice: UnsyncedChoice): ExitResult {
        // The network attempt happens before the exclusive section (it is itself a sync).
        if (choice == UnsyncedChoice.ASK && port.isAuthenticated()) port.trySync()
        // Wiping and ending the session are one step: a sync between them would pull the whole
        // account back into the freshly emptied database.
        return port.exclusive {
            when (choice) {
                UnsyncedChoice.DISCARD -> {
                    port.wipeAll()
                    port.endSession()
                }
                UnsyncedChoice.KEEP -> {
                    port.endSession()
                    port.markSyncRequired()
                }
                UnsyncedChoice.ASK -> {
                    val pending = port.wipeIfSynced()
                    if (pending > 0) return@exclusive ExitResult.Unsynced(pending)
                    port.endSession()
                }
            }
            ExitResult.Done
        }
    }

    /** Before signing in to another account or opening the guest workspace. */
    suspend fun leaveAccount(choice: UnsyncedChoice): ExitResult {
        require(choice != UnsyncedChoice.KEEP) { "Keeping the data means not leaving the account." }
        if (port.isAuthenticated()) return logout(choice)
        if (port.boundAccountId() == null) return ExitResult.Done
        if (choice == UnsyncedChoice.DISCARD) {
            port.exclusive { port.wipeAll() }
            return ExitResult.Done
        }
        val pending = port.pendingCount()
        return if (pending > 0) ExitResult.Unsynced(pending) else ExitResult.Done
    }

    /**
     * Call before persisting a session for [newAccountId] (`null` = an account about to be created).
     */
    suspend fun requireSafeSignIn(newAccountId: String?, discardUnsynced: Boolean) {
        val bound = port.boundAccountId() ?: return
        if (bound == newAccountId || discardUnsynced) return
        val pending = port.pendingCount()
        if (pending > 0) throw UnsyncedDataException(pending)
    }
}