package ir.hamedan.budgetmanagement.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    application = android.app.Application::class
)
class IconMigrationTest {
    private fun SupportSQLiteDatabase.row(sql: String): String =
        query(sql).use { it.moveToFirst(); it.getString(0) }

    @Test fun `2 to 3 repairs icons, queues them for sync and leaves the rest alone`() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext<Context>())
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val db = helper.writableDatabase
        db.execSQL("CREATE TABLE saving_goals (id TEXT PRIMARY KEY, icon TEXT NOT NULL)")
        db.execSQL("CREATE TABLE categories (id TEXT PRIMARY KEY, iconEmoji TEXT NOT NULL)")
        db.execSQL("CREATE TABLE sync_metadata (entityType TEXT, entityId TEXT, version INTEGER, lastSyncedVersion INTEGER, isDeleted INTEGER)")
        db.execSQL("CREATE TABLE sync_state (id INTEGER PRIMARY KEY, syncRequired INTEGER)")
        db.execSQL("INSERT INTO saving_goals VALUES ('bad', ?)", arrayOf<Any>("\u00F0\u0178\u017D\u00AF"))
        db.execSQL("INSERT INTO saving_goals VALUES ('good', '💻')")
        db.execSQL("INSERT INTO sync_metadata VALUES ('SAVING_GOAL', 'bad', 1, 1, 0)")
        db.execSQL("INSERT INTO sync_metadata VALUES ('SAVING_GOAL', 'good', 1, 1, 0)")
        db.execSQL("INSERT INTO sync_state VALUES (1, 0)")

        AppDatabase.MIGRATION_2_3.migrate(db)

        assertEquals("🎯", db.row("SELECT icon FROM saving_goals WHERE id = 'bad'"))
        assertEquals("💻", db.row("SELECT icon FROM saving_goals WHERE id = 'good'"))
        assertEquals("2", db.row("SELECT version FROM sync_metadata WHERE entityId = 'bad'"))
        assertEquals("1", db.row("SELECT version FROM sync_metadata WHERE entityId = 'good'"))
        assertEquals("1", db.row("SELECT syncRequired FROM sync_state"))
        helper.close()
    }
}