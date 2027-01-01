package ir.hamedan.budgetmanagement.data.local.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "saving_goals",
    indices = [
        Index(value = ["updatedAt"])
    ]
)
data class SavingGoalEntity(

    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),

    val title: String,

    /**
     * Target amount.
     */
    val targetAmount: Long,

    /**
     * Current saved amount.
     *
     * Stored as Long instead of Double.
     */
    val currentAmount: Long = 0L,

    /**
     * Planned monthly contribution.
     */
    val monthlyAmount: Long = 0L,

    val icon: String = "🎯",

    /**
     * Last automatic deposit timestamp.
     *
     * 0 means no automatic deposit has occurred.
     */
    val lastAutoDepositTimestamp: Long = 0L,

    /**
     * Record creation time.
     */
    val createdAt: Long = System.currentTimeMillis(),

    /**
     * Last modification time.
     */
    val updatedAt: Long = System.currentTimeMillis(),

    /**
     * Day of month of the automatic deposit, encoded like a debt's due day (see
     * [ir.hamedan.budgetmanagement.utils.DueDay]: 1..31 Gregorian, 101..131 Jalali).
     *
     * 0 means no schedule was ever chosen: the goal keeps the behaviour of releases up to 1.2.1
     * (the Gregorian day of month on which it was created).
     */
    @ColumnInfo(defaultValue = "0")
    val depositDay: Int = 0,

    /** Local time of day of the automatic deposit, in minutes after midnight (0..1439). */
    @ColumnInfo(defaultValue = "0")
    val depositMinute: Int = 0,

    /** When the schedule was chosen; due dates before this moment are never executed. */
    @ColumnInfo(defaultValue = "0")
    val depositScheduledAt: Long = 0L
)