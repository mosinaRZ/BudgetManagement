package ir.hamedan.budgetmanagement.data.repository

/**
 * The profile contract shared with the server: a blank gender or a `null` birth date means
 * "unchanged"; an empty birth date clears it. Declining to answer is "prefer_not_to_say".
 */
object ProfileMerge {
    fun gender(current: String, submitted: String): String = submitted.ifBlank { current }

    fun birthDate(current: String?, submitted: String?): String? = when {
        submitted == null -> current
        submitted.isBlank() -> null
        else -> submitted
    }
}