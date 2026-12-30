package ir.hamedan.budgetmanagement.domain.usecase

import ir.hamedan.budgetmanagement.data.local.models.DebtCreditEntity
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.data.repository.DebtCreditRepository
import ir.hamedan.budgetmanagement.domain.ledger.LedgerText
import ir.hamedan.budgetmanagement.domain.ledger.MoneyLedger
import ir.hamedan.budgetmanagement.utils.DueDay
import ir.hamedan.budgetmanagement.utils.InstallmentPlan
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class DebtCreditUseCase(
    private val debtCreditRepository: DebtCreditRepository,
    private val ledger: MoneyLedger,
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
        val name = personName.trim()
        val isDebt = type == "DEBT"
        return ledger.saveDebt(
            DebtCreditEntity(
                id = id ?: UUID.randomUUID().toString(), type = type, personName = name,
                totalAmount = totalStored, paidAmount = paid,
                isMonthly = isMonthly, monthlyAmount = monthlyStored,
                dueDay = dueDay, dueDateMillis = dueDate, note = note,
                isSettled = existing?.isSettled ?: false, createdAt = createdAt
            ),
            // Only a new record books its principal.
            addToBalance = id.isNullOrBlank() && addToBalance,
            text = LedgerText(
                if (isDebt) "دریافت وام/بدهی: $name" else "پرداخت وام/طلب: $name",
                note ?: "ثبت اولیه $name"
            )
        )
    }

    suspend fun updateDueDate(item: DebtCreditEntity, newDueDateMillis: Long) {
        val current = debtCreditRepository.getById(item.id) ?: return
        ledger.saveDebt(current.copy(dueDateMillis = newDueDateMillis), addToBalance = false, text = LedgerText("", ""))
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
