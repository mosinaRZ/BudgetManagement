package ir.hamedan.budgetmanagement.domain.usecase

import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.repository.SavingGoalRepository
import ir.hamedan.budgetmanagement.domain.ledger.DepositSchedule

class SavingGoalUseCase(private val repository: SavingGoalRepository) {
    suspend fun create(
        title: String,
        targetAmount: Long,
        monthlyAmount: Long,
        icon: String,
        schedule: DepositSchedule? = null
    ): SavingGoalEntity {
        require(title.isNotBlank()) { "Saving goal title is required." }
        require(targetAmount > 0L) { "Saving goal target must be greater than zero." }
        require(monthlyAmount >= 0L) { "Monthly amount cannot be negative." }
        val goal = SavingGoalEntity(
            title = title.trim(), targetAmount = targetAmount, monthlyAmount = monthlyAmount, icon = icon,
            depositDay = schedule?.day ?: 0,
            depositMinute = schedule?.minuteOfDay ?: 0,
            depositScheduledAt = schedule?.setAt ?: 0L
        )
        repository.insertGoal(goal)
        return goal
    }

    suspend fun update(goal: SavingGoalEntity) {
        require(goal.id.isNotBlank()) { "Saving goal id is required." }
        require(goal.title.isNotBlank()) { "Saving goal title is required." }
        require(goal.targetAmount > 0L) { "Saving goal target must be greater than zero." }
        repository.updateGoal(goal)
    }
}
