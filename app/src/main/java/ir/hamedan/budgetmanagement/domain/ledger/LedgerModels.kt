package ir.hamedan.budgetmanagement.domain.ledger

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.DebtPaymentEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalOperationEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity

enum class LedgerError {
    NOT_FOUND,
    INVALID_AMOUNT,
    INSUFFICIENT_BALANCE,
    EXCEEDS_REMAINING,
    EXCEEDS_PAID,
    EXCEEDS_SAVED,
    TOTAL_BELOW_PAID,
    TYPE_LOCKED,
    NOTHING_TO_UNSETTLE,
    LINKED_TRANSACTION_LOCKED
}

class LedgerException(val error: LedgerError, val balance: Long = 0L) :
    IllegalStateException(error.name)

/** Titles written into new transactions, in the language of the screen that asked. */
data class LedgerText(val title: String, val note: String)

object EntryType {
    const val OPENING = "OPENING"
    const val DELTA = "DELTA"
    const val SETTLE = "SETTLE"
    const val BASELINE = "BASELINE"
    const val AUTO = "AUTO"
}

object LinkedCategory {
    const val PAYABLE = "DEBT_CREDIT_PAYABLE"
    const val RECEIVABLE = "DEBT_CREDIT_RECEIVABLE"
    const val SAVING = "SAVING_GOAL"
}

data class DebtSnapshot(val debt: DebtCreditEntity, val entries: List<DebtPaymentEntity>)

data class GoalSnapshot(
    val goal: SavingGoalEntity,
    val entries: List<SavingGoalOperationEntity>,
    val refundTransactionId: String?
)

data class TransactionSnapshot(
    val transaction: TransactionEntity,
    val debtEntry: DebtPaymentEntity? = null,
    val goalEntry: SavingGoalOperationEntity? = null
)
