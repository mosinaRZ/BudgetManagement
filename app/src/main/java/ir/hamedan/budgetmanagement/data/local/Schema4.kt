package ir.hamedan.budgetmanagement.data.local

/**
 * Statements of the 3 -> 4 migration (additive only). Kept free of Android types so
 * scripts/test_migration_3_4.py can run them against the exported version-3 schema.
 */
object Schema4 {
    val STATEMENTS: List<String> = listOf(
        "ALTER TABLE debt_payments ADD COLUMN transactionId TEXT",
        "ALTER TABLE saving_goal_operations ADD COLUMN transactionId TEXT",
        "CREATE INDEX IF NOT EXISTS index_debt_payments_transactionId ON debt_payments (transactionId)",
        "CREATE INDEX IF NOT EXISTS index_saving_goal_operations_transactionId ON saving_goal_operations (transactionId)",
        "ALTER TABLE sync_state ADD COLUMN lastError TEXT",
        "ALTER TABLE sync_state ADD COLUMN lastAttemptAt INTEGER NOT NULL DEFAULT 0",
        "CREATE TABLE IF NOT EXISTS sync_issues (id TEXT NOT NULL, kind TEXT NOT NULL, entityType TEXT NOT NULL, " +
            "entityId TEXT NOT NULL, reason TEXT NOT NULL, payload TEXT, version INTEGER NOT NULL, ciphertext BLOB, " +
            "nonce BLOB, isDeleted INTEGER NOT NULL, serverRevision INTEGER NOT NULL, " +
            "encryptionKeyVersion INTEGER NOT NULL DEFAULT 1, createdAt INTEGER NOT NULL, PRIMARY KEY(id))"
    )
}
