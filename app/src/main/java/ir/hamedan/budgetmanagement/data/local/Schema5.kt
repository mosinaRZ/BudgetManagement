package ir.hamedan.budgetmanagement.data.local

/**
 * Statements of the 4 -> 5 migration (additive only; existing goals get 0 = "no schedule chosen").
 * Kept free of Android types so scripts/test_migration_4_5.py can run them against the exported
 * version-4 schema.
 */
object Schema5 {
    val STATEMENTS: List<String> = listOf(
        "ALTER TABLE saving_goals ADD COLUMN depositDay INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE saving_goals ADD COLUMN depositMinute INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE saving_goals ADD COLUMN depositScheduledAt INTEGER NOT NULL DEFAULT 0"
    )
}
