package ir.hamedan.budgetmanagement.data.local

import ir.hamedan.budgetmanagement.utils.IconRepair
import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.TypeConverters
import ir.hamedan.budgetmanagement.data.local.dao.BudgetLimitDao
import ir.hamedan.budgetmanagement.data.local.dao.CategoryDao
import ir.hamedan.budgetmanagement.data.local.dao.DebtCreditDao
import ir.hamedan.budgetmanagement.data.local.dao.DebtPaymentDao
import ir.hamedan.budgetmanagement.data.local.dao.NotificationDao
import ir.hamedan.budgetmanagement.data.local.dao.SavingGoalDao
import ir.hamedan.budgetmanagement.data.local.dao.SavingGoalOperationDao
import ir.hamedan.budgetmanagement.data.local.dao.SyncMetadataDao
import ir.hamedan.budgetmanagement.data.local.dao.SyncStateDao
import ir.hamedan.budgetmanagement.data.local.dao.TransactionDao
import ir.hamedan.budgetmanagement.data.local.dao.UserDao
import ir.hamedan.budgetmanagement.data.local.models.BudgetLimitEntity
import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.local.models.NotificationEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalOperationEntity
import ir.hamedan.budgetmanagement.data.local.models.SyncMetadataEntity
import ir.hamedan.budgetmanagement.data.local.models.SyncStateEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.local.models.UserEntity
import ir.hamedan.budgetmanagement.data.security.DatabaseKeyProvider
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        UserEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        SavingGoalEntity::class,
        BudgetLimitEntity::class,
        NotificationEntity::class,
        DebtCreditEntity::class,
        SavingGoalOperationEntity::class,
        DebtPaymentEntity::class,

        // Sync
        SyncMetadataEntity::class,
        SyncStateEntity::class,
        ir.hamedan.budgetmanagement.data.local.models.SyncIssueEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    companion object {

        /** Keep in sync with the exclusions in res/xml/backup_rules.xml and data_extraction_rules.xml. */
        const val DATABASE_NAME = "budget_management.db"

        private const val TAG = "AppDatabase"

        /** v3 repairs mis-encoded emoji icons; the schema itself is unchanged. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                repairIcons(db, "saving_goals", "icon", "SAVING_GOAL")
                repairIcons(db, "categories", "iconEmoji", "CATEGORY")
            }

            private fun repairIcons(db: SupportSQLiteDatabase, table: String, column: String, type: String) {
                val repaired = mutableListOf<Pair<String, String>>()
                db.query("SELECT id, $column FROM $table").use { cursor ->
                    while (cursor.moveToNext()) {
                        val icon = cursor.getString(1)
                        val fixed = IconRepair.repair(icon)
                        if (fixed != icon) repaired += cursor.getString(0) to fixed
                    }
                }
                repaired.forEach { (id, icon) ->
                    db.execSQL("UPDATE $table SET $column = ? WHERE id = ?", arrayOf<Any>(icon, id))
                    // Queue the repaired record so the account copy and other devices heal too.
                    db.execSQL(
                        "UPDATE sync_metadata SET version = version + 1 " +
                                "WHERE entityType = ? AND entityId = ? AND isDeleted = 0",
                        arrayOf<Any>(type, id)
                    )
                    db.execSQL("UPDATE sync_state SET syncRequired = 1 WHERE id = 1")
                }
            }
        }

        /** v4: ledger entries link to their transaction; sync errors, quarantine and conflicts. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = Schema4.STATEMENTS.forEach(db::execSQL)
        }

        /** v5: a saving goal carries its own automatic-deposit day and time (additive only). */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = Schema5.STATEMENTS.forEach(db::execSQL)
        }

        /** v2 removed the device-local bank-SMS inbox; its table is dropped, nothing else changes. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS pending_transactions")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {

            // SQLCipher native library
            System.loadLibrary("sqlcipher")

            // The passphrase is durably committed (and verified) before it is returned, i.e. before
            // SQLCipher can create the file with it. If no usable key exists (first run, or the key
            // was definitively lost), the hook removes the database that the new key cannot open.
            val passphrase = DatabaseKeyProvider.getPassphrase(context) {
                deleteUnreadableDatabase(context)
            }

            val factory = SupportOpenHelperFactory(passphrase)

            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
        }

        /**
         * Deletes the database files (main, -wal, -shm, -journal). Only called when no key that can
         * open the existing file is available, so the file is unreadable anyway.
         *
         * Be clear about what this means: nothing restores this data automatically.
         *  - Account data is synced to the server, so it returns after the next sign-in/sync
         *    (changes that were never synced are lost).
         *  - Guest-workspace data exists ONLY on this device and is NOT synced anywhere, so it is
         *    gone for good, unless the user kept a backup file (see LocalBackupManager). The UI
         *    tells the user (DatabaseKeyProvider.consumeKeyResetNotice) and offers restoring one.
         *
         * Throws if a file cannot be removed, which aborts the key replacement instead of leaving a
         * key that does not match the file.
         */
        private fun deleteUnreadableDatabase(context: Context) {
            val file = context.getDatabasePath(DATABASE_NAME)
            if (file.exists()) {
                Log.w(TAG, "Deleting database that cannot be opened with the available key")
            }
            // Also removes -wal/-shm/-journal leftovers, even if the main file is already gone.
            context.deleteDatabase(DATABASE_NAME)
            check(!file.exists()) { "Could not delete the unreadable database file" }
        }
    }

    // -------------------------------------------------------------------------
    // Local DAOs
    // -------------------------------------------------------------------------

    abstract fun userDao(): UserDao

    abstract fun transactionDao(): TransactionDao

    abstract fun categoryDao(): CategoryDao

    abstract fun savingGoalDao(): SavingGoalDao

    abstract fun budgetLimitDao(): BudgetLimitDao

    abstract fun notificationDao(): NotificationDao

    abstract fun debtCreditDao(): DebtCreditDao

    abstract fun savingGoalOperationDao(): SavingGoalOperationDao

    abstract fun debtPaymentDao(): DebtPaymentDao

    // -------------------------------------------------------------------------
    // Sync DAOs
    // -------------------------------------------------------------------------

    abstract fun syncMetadataDao(): SyncMetadataDao

    abstract fun syncStateDao(): SyncStateDao

    abstract fun syncIssueDao(): ir.hamedan.budgetmanagement.data.local.dao.SyncIssueDao
}