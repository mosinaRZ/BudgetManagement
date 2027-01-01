package ir.hamedan.budgetmanagement.ui.screens.goals

import ir.hamedan.budgetmanagement.platform.environment.AppEnvironment
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.utils.viewModelErrorHandler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hamedan.budgetmanagement.data.local.models.SavingGoalEntity
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import ir.hamedan.budgetmanagement.data.repository.SavingGoalRepository
import ir.hamedan.budgetmanagement.domain.usecase.SavingGoalUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ir.hamedan.budgetmanagement.domain.ledger.DepositSchedule
import ir.hamedan.budgetmanagement.domain.ledger.GoalSnapshot
import ir.hamedan.budgetmanagement.domain.ledger.LedgerException
import ir.hamedan.budgetmanagement.domain.ledger.LedgerText
import ir.hamedan.budgetmanagement.domain.ledger.MoneyLedger
import ir.hamedan.budgetmanagement.utils.ErrorMessages
import ir.hamedan.budgetmanagement.utils.money
import ir.hamedan.budgetmanagement.utils.message
import ir.hamedan.budgetmanagement.utils.rethrowIfCancelled
import java.util.concurrent.ConcurrentHashMap

class SavingGoalsViewModel(
    private val repository: SavingGoalRepository,
    private val environment: AppEnvironment,
    private val useCase: SavingGoalUseCase,
    private val ledger: MoneyLedger
) : ViewModel() {

    val savingGoals: StateFlow<List<SavingGoalEntity>?> = repository.getAllGoals()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _depositError = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val depositError: SharedFlow<String> = _depositError

    /** Last line of defence: an unexpected failure becomes a localized message, never a crash. */
    private val errorHandler = viewModelErrorHandler({ environment.isPersian }, "SavingGoalsVM") { _depositError.tryEmit(it) }


    /**
     * [onResult] با `true` فقط وقتی صدا زده می‌شود که قلک واقعاً ساخته شده باشد (برای نمایش شیت موفقیت)،
     * و با `false` وقتی ساخت به‌خاطر خطای شناخته‌شده انجام نشده است. روی ترد IO صدا زده می‌شود.
     */
    fun addGoal(
        title: String,
        targetAmount: Long,
        monthlyAmount: Long,
        icon: String,
        schedule: DepositSchedule? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            val normalizedTitle = title.trim()
            val duplicate = savingGoals.value.orEmpty().any { existing ->
                existing.title.trim().equals(normalizedTitle, ignoreCase = true)
            }
            if (duplicate) {
                _depositError.emit(
                    if (environment.isPersian)
                        "قلکی با همین نام از قبل وجود دارد."
                    else
                        "A saving goal with the same name already exists."
                )
                onResult(false)
                return@launch
            }
            runCatching { useCase.create(normalizedTitle, targetAmount, monthlyAmount, icon, schedule) }
                .onSuccess {
                    onResult(true)
                    environment.notify(
                        NotificationType.GOAL_ADD,
                        "GOALS",
                        "هدف پس‌انداز جدید",
                        "New Saving Goal",
                        "هدف «$title» با موفقیت ایجاد شد.",
                        "Saving goal '$title' was created successfully."
                    )
                }
                .onFailure {
                    _depositError.emit((it as? ir.hamedan.budgetmanagement.data.network.ApiException)?.userMessage(environment.isPersian) ?: it.message.orEmpty())
                    onResult(false)
                }
        }
    }

    /** [onResult] مثل [addGoal]: `true` فقط بعد از ذخیره‌ی واقعی تغییرات. */
    fun updateGoal(goal: SavingGoalEntity, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            val normalized = goal.copy(title = goal.title.trim())
            val duplicate = savingGoals.value.orEmpty().any { existing ->
                existing.id != normalized.id &&
                        existing.title.trim().equals(normalized.title, ignoreCase = true)
            }
            if (duplicate) {
                _depositError.emit(
                    if (environment.isPersian)
                        "قلکی با همین نام از قبل وجود دارد."
                    else
                        "A saving goal with the same name already exists."
                )
                onResult(false)
                return@launch
            }
            runCatching { useCase.update(normalized) }
                .onSuccess {
                    onResult(true)
                    environment.notify(
                        NotificationType.GOAL_UPDATE,
                        "GOALS",
                        "ویرایش هدف پس‌انداز",
                        "Saving Goal Updated",
                        "اطلاعات هدف «${goal.title}» به‌روزرسانی شد.",
                        "Goal '${goal.title}' details were updated."
                    )
                }
                .onFailure {
                    _depositError.emit((it as? ir.hamedan.budgetmanagement.data.network.ApiException)?.userMessage(environment.isPersian) ?: it.message.orEmpty())
                    onResult(false)
                }
        }
    }

    /** [onResult] `true` یعنی واریز و تراکنش مربوط به آن واقعاً ثبت شده است. */
    fun deposit(goalId: String, amount: Long, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            val isPersian = environment.isPersian
            val currentGoal = savingGoals.value?.find { it.id == goalId }
            val goalTitle = currentGoal?.title.orEmpty()
            runCatching {
                ledger.deposit(
                    goalId, amount,
                    LedgerText(
                        environment.text(R.string.saving_goals_view_model_deposit_to_saving_goal, goalTitle),
                        environment.text(R.string.saving_goals_view_model_manual_saving_goal_deposit)
                    )
                )
            }.onFailure {
                it.rethrowIfCancelled()
                _depositError.emit(describe(it))
                onResult(false)
                return@launch
            }
            onResult(true)
            environment.refreshBalanceWidget()

            environment.notify(
                notificationType = NotificationType.GOAL_DEPOSIT,
                type = "GOALS",
                titleFa = "واریز به هدف پس‌انداز",
                titleEn = "Deposit to Saving Goal",
                descFa = "مبلغ ${environment.money(amount)} به هدف «$goalTitle» واریز شد.",
                descEn = "${environment.money(amount)} was deposited to goal '$goalTitle'."
            )

            // بررسی درصد پیشرفت پس از واریز
            if (currentGoal != null && currentGoal.targetAmount > 0) {
                val newAmount = currentGoal.currentAmount + amount
                val newRatio = newAmount.toDouble() / currentGoal.targetAmount.toDouble()

                val (percentageTag, percentageText) = when {
                    newRatio >= 1.0 -> "100" to "۱۰۰٪"
                    newRatio >= 0.8 -> "80" to "۸۰٪"
                    newRatio >= 0.5 -> "50" to "۵۰٪"
                    else -> null to null
                }

                if (percentageTag != null) {
                    environment.notify(
                        notificationType = NotificationType.GOAL_PROGRESS,
                        type = "GOALS",
                        titleFa = "پیشرفت هدف پس‌انداز",
                        titleEn = "Saving Goal Progress",
                        descFa = "هدف «$goalTitle» به پیشرفت $percentageText رسید!",
                        descEn = "Goal '$goalTitle' reached $percentageText progress!",
                        tag = "goal_progress_${goalId}_$percentageTag"
                    )
                }
            }
        }
    }

    /** [onResult] `true` یعنی برداشت و تراکنش مربوط به آن واقعاً ثبت شده است. */
    fun withdraw(goalId: String, amount: Long, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            val isPersian = environment.isPersian
            val goalTitle = savingGoals.value?.find { it.id == goalId }?.title.orEmpty()
            runCatching {
                ledger.withdraw(
                    goalId, amount,
                    LedgerText(
                        environment.text(R.string.saving_goals_view_model_withdrawal_from_saving_goal, goalTitle),
                        environment.text(R.string.saving_goals_view_model_manual_saving_goal_withdrawal)
                    )
                )
            }.onFailure {
                it.rethrowIfCancelled()
                _depositError.emit(describe(it))
                onResult(false)
                return@launch
            }
            onResult(true)
            environment.refreshBalanceWidget()

            environment.notify(
                notificationType = NotificationType.GOAL_WITHDRAW,
                type = "GOALS",
                titleFa = "برداشت از هدف پس‌انداز",
                titleEn = "Withdrawal from Saving Goal",
                descFa = "مبلغ ${environment.money(amount)} از هدف «$goalTitle» برداشت شد.",
                descEn = "${environment.money(amount)} was withdrawn from goal '$goalTitle'."
            )
        }
    }


    private val snapshots = ConcurrentHashMap<String, GoalSnapshot>()

    private fun describe(error: Throwable): String =
        if (error is LedgerException) environment.ledgerMessage(error)
        else ErrorMessages.of(error, environment.isPersian)

    private fun delete(goal: SavingGoalEntity, returnToBalance: Boolean) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            val isPersian = environment.isPersian
            val text = LedgerText(
                environment.text(R.string.saving_goals_view_model_saving_goal_balance_transferred_on, goal.title),
                environment.text(R.string.saving_goals_view_model_saving_goal_balance_transferred_to)
            )
            runCatching { ledger.deleteGoal(goal.id, returnToBalance, text) }
                .onSuccess { snapshot ->
                    // Null: already deleted (commit after an undoable delete).
                    if (snapshot != null) {
                        snapshots[goal.id] = snapshot
                        environment.refreshBalanceWidget()
                    }
                }
                .onFailure {
                    it.rethrowIfCancelled()
                    _depositError.emit(describe(it))
                }
        }
    }

    fun deleteNonEmptyGoal(goal: SavingGoalEntity, addToBalance: Boolean) {
        delete(goal, addToBalance)
        sendDeleteNotification(goal.title)
    }

    fun softDelete(goal: SavingGoalEntity) {
        delete(goal, returnToBalance = false)
        sendDeleteNotification(goal.title)
    }

    fun restore(goal: SavingGoalEntity) {
        viewModelScope.launch(Dispatchers.IO + errorHandler) {
            snapshots.remove(goal.id)?.let { ledger.restoreGoal(it) }
            environment.refreshBalanceWidget()
        }
    }

    fun commitDelete(goal: SavingGoalEntity) {
        delete(goal, returnToBalance = false)
        sendDeleteNotification(goal.title)
    }

    private fun sendDeleteNotification(title: String) {
        environment.notify(
            notificationType = NotificationType.GOAL_DELETE,
            type = "GOALS",
            titleFa = "حذف هدف پس‌انداز",
            titleEn = "Saving Goal Deleted",
            descFa = "هدف «$title» حذف شد.",
            descEn = "Saving goal '$title' was deleted."
        )
    }
}
