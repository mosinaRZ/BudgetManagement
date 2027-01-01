package ir.hamedan.budgetmanagement.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity

@Dao
interface DebtPaymentDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(payment: DebtPaymentEntity): Long

    @Query("SELECT * FROM debt_payments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DebtPaymentEntity?

    @Query("SELECT * FROM debt_payments WHERE debtCreditId = :debtCreditId AND operationType = 'BASELINE' LIMIT 1")
    suspend fun getBaseline(debtCreditId: String): DebtPaymentEntity?

    @Query("SELECT * FROM debt_payments WHERE debtCreditId = :debtCreditId ORDER BY createdAt ASC, id ASC")
    suspend fun getByDebtCreditId(debtCreditId: String): List<DebtPaymentEntity>

    /** Payment history of one record, oldest first, kept up to date. */
    @Query("SELECT * FROM debt_payments WHERE debtCreditId = :debtCreditId ORDER BY createdAt ASC, id ASC")
    fun observeByDebtCreditId(debtCreditId: String): kotlinx.coroutines.flow.Flow<List<DebtPaymentEntity>>

    @Query("DELETE FROM debt_payments")
    suspend fun clearAll(): Int

    @Query("DELETE FROM debt_payments WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM debt_payments WHERE debtCreditId = :debtCreditId")
    suspend fun deleteByDebtCreditId(debtCreditId: String): Int

    /** Every row, for the local backup export (not observed, not paged). */
    @Query("SELECT * FROM debt_payments")
    suspend fun getAllSnapshot(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE transactionId = :transactionId LIMIT 1")
    suspend fun getByTransactionId(transactionId: String): DebtPaymentEntity?

    /** Undo and legacy clients may bring a row back. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DebtPaymentEntity)
}
