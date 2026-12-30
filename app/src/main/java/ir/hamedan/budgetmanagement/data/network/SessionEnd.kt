package ir.hamedan.budgetmanagement.data.network

/**
 * Only the backend's own verdicts end a session. A bare status code is not enough: proxies,
 * firewalls and captive portals answer 401/403 too, and signing the user out for that loses
 * their place for nothing.
 */
object SessionEnd {
    private val codes = setOf("UNAUTHORIZED", "DEVICE_REMOVED", "ACCOUNT_DELETED")

    fun endsSession(error: ApiException): Boolean = error.code in codes
}
