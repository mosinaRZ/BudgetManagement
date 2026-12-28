package ir.hamedan.budgetmanagement.domain.usecase

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.local.models.TransactionEntity
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.data.repository.CategoryRepository
import ir.hamedan.budgetmanagement.data.repository.DebtCreditRepository
import ir.hamedan.budgetmanagement.data.repository.TransactionRepository
import kotlinx.coroutines.flow.first
import ir.hamedan.budgetmanagement.utils.DueDay
import ir.hamedan.budgetmanagement.utils.InstallmentPlan
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class DebtCreditUseCase(
    private val debtCreditRepository: DebtCreditRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend fun saveOrUpdate(id: String?, type: String, personName: String, totalAmount: Double, isMonthly: Boolean, monthlyAmount: Double, dueDay: Int, oneTimeDueDateMillis: Long, note: String?, addToBalance: Boolean): DebtCreditEntity {
        require(type == "DEBT" || type == "CREDIT") { "Invalid debt/credit type." }
        require(personName.isNotBlank()) { "Person name is required." }
        require(totalAmount > 0.0) { "Total amount must be greater than zero." }
        if (isMonthly) {
            require(monthlyAmount > 0.0) { "Monthly amount must be greater than zero." }
            require(DueDay.isValid(dueDay)) { "Due day must be between 1 and 31." }
        }
        val existing = id?.let { debtCreditRepository.getById(it) }
        val totalStored = MoneyContract.fromInput(totalAmount)
        val monthlyStored = if (isMonthly) MoneyContract.fromInput(monthlyAmount) else 0L
        val paid = existing?.paidAmount ?: 0L
        val createdAt = existing?.createdAt?.takeIf { it > 0L } ?: clock.millis()
        val dueDate = if (isMonthly) {
            planDueDateMillis(existing, dueDay, totalStored, monthlyStored, paid, createdAt)
        } else oneTimeDueDateMillis
        val category = categoryRepository.getAllCategories().first().firstOrNull { it.title == if (type == "DEBT") "DEBT_CREDIT_PAYABLE" else "DEBT_CREDIT_RECEIVABLE" }
            ?: error("Required debt/credit category is missing.")
        val entity = DebtCreditEntity(
            id = id ?: UUID.randomUUID().toString(), type = type, personName = personName.trim(),
            totalAmount = totalStored, paidAmount = paid,
            isMonthly = isMonthly, monthlyAmount = monthlyStored,
            dueDay = dueDay, dueDateMillis = dueDate, note = note, isSettled = existing?.isSettled ?: false,
            createdAt = createdAt
        )
        if (!id.isNullOrBlank() || !addToBalance) {
            debtCreditRepository.insertOrUpdate(entity)
            return entity
        }
        debtCreditRepository.insertOrUpdate(entity)
        val isDebt = type == "DEBT"
        transactionRepository.insertTransaction(TransactionEntity(title = if (isDebt) "دریافت وام/بدهی: ${personName.trim()}" else "پرداخت وام/طلب: ${personName.trim()}", amount = entity.totalAmount, categoryId = category.id, type = if (isDebt) "INCOME" else "EXPENSE", note = note ?: "ثبت اولیه ${personName.trim()}"))
        return entity
    }

    suspend fun deposit(item: DebtCreditEntity, amount: Long) {
        require(amount > 0L) { "Payment amount must be greater than zero." }
        val remaining = (item.totalAmount - item.paidAmount).coerceAtLeast(0L)
        require(amount <= remaining) { "Payment amount cannot exceed the remaining amount." }
        val newPaid = item.paidAmount + amount
        debtCreditRepository.insertOrUpdate(item.copy(paidAmount = newPaid, isSettled = newPaid >= item.totalAmount))
        insertPaymentTransaction(item, amount, reverse = false)
    }

    suspend fun withdraw(item: DebtCreditEntity, amount: Long) {
        require(amount > 0L) { "Adjustment amount must be greater than zero." }
        require(amount <= item.paidAmount) { "Adjustment amount cannot exceed the amount already paid or received." }
        val newPaid = item.paidAmount - amount
        debtCreditRepository.insertOrUpdate(item.copy(paidAmount = newPaid, isSettled = newPaid >= item.totalAmount))
        insertPaymentTransaction(item, amount, reverse = true)
    }

    suspend fun toggleSettled(item: DebtCreditEntity, target: Boolean) {
        debtCreditRepository.insertOrUpdate(item.copy(isSettled = target, paidAmount = if (target) item.totalAmount else 0L))
    }

    suspend fun updateDueDate(item: DebtCreditEntity, newDueDateMillis: Long) {
        debtCreditRepository.insertOrUpdate(item.copy(dueDateMillis = newDueDateMillis))
    }

    suspend fun delete(item: DebtCreditEntity) = debtCreditRepository.deleteById(item.id)
    suspend fun restore(item: DebtCreditEntity) = debtCreditRepository.insertOrUpdate(item)

    private suspend fun insertPaymentTransaction(item: DebtCreditEntity, amount: Long, reverse: Boolean) {
        val isDebt = item.type == "DEBT"
        val category = categoryRepository.getAllCategories().first().firstOrNull { it.title == if (isDebt) "DEBT_CREDIT_PAYABLE" else "DEBT_CREDIT_RECEIVABLE" }
            ?: error("Required debt/credit category is missing.")
        val type = when {
            isDebt && !reverse -> "EXPENSE"
            isDebt -> "INCOME"
            !isDebt && !reverse -> "INCOME"
            else -> "EXPENSE"
        }
        transactionRepository.insertTransaction(TransactionEntity(title = if (!reverse) { if (isDebt) "پرداخت بدهی به: ${item.personName}" else "دریافت طلب از: ${item.personName}" } else { if (isDebt) "اصلاح/برداشت از پرداخت بدهی: ${item.personName}" else "اصلاح/برداشت از دریافت طلب: ${item.personName}" }, amount = amount, categoryId = category.id, type = type, note = "ثبت و اصلاح واریزی بدهی و طلب"))
    }

    /** Time of day of the stored date (or of creation) is kept, so only the calendar day can change. */
    private fun planDueDateMillis(
        existing: DebtCreditEntity?,
        dueDay: Int,
        totalAmount: Long,
        monthlyAmount: Long,
        paidAmount: Long,
        createdAt: Long
    ): Long {
        val zone = clock.zone
        fun local(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone)
        val old = existing?.takeIf { it.isMonthly && it.dueDateMillis > 0L }
        val last = InstallmentPlan.lastDueDate(
            dueDay = dueDay,
            totalAmount = totalAmount,
            monthlyAmount = monthlyAmount,
            paidAmount = paidAmount,
            createdOn = local(createdAt).toLocalDate(),
            today = LocalDate.now(clock),
            previous = old?.let {
                InstallmentPlan.Previous(it.dueDay, it.totalAmount, it.monthlyAmount, local(it.dueDateMillis).toLocalDate())
            }
        )
        val time = local(old?.dueDateMillis ?: createdAt).toLocalTime()
        return last.atTime(time).atZone(zone).toInstant().toEpochMilli()
    }
}
