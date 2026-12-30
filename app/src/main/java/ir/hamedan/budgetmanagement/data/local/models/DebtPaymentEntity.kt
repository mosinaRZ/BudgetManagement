package ir.hamedan.budgetmanagement.data.local.models

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** Immutable payment/adjustment ledger for a debt or receivable. */
@Entity(
    tableName = "debt_payments",
    indices = [Index(value = ["debtCreditId"]), Index(value = ["createdAt"]), Index(value = ["transactionId"])]
)
data class DebtPaymentEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val debtCreditId: String,
    /** Signed delta from the previous paidAmount. */
    val deltaAmount: Long,
    val isSettled: Boolean,
    /** BASELINE bootstraps legacy paidAmount/isSettled exactly once. */
    val operationType: String = "DELTA",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    /** The transaction that moved the money, when money moved. Absent on records from 1.2.1. */
    val transactionId: String? = null
)