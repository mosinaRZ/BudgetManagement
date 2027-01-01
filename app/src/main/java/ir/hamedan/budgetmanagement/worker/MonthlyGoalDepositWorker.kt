package ir.hamedan.budgetmanagement.worker

import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.platform.locale.localizedResources
import ir.hamedan.budgetmanagement.domain.ledger.GoalSchedule
import ir.hamedan.budgetmanagement.domain.ledger.LedgerText
import ir.hamedan.budgetmanagement.domain.ledger.MoneyLedger
import ir.hamedan.budgetmanagement.utils.money
import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.hamedan.budgetmanagement.BudgetApp
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.data.notification.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class MonthlyGoalDepositWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as BudgetApp
        val ledger = app.container.moneyLedger
        val context = applicationContext
        val isPersian = LocaleHelper.getLanguage(context) == "fa"
        var failed = false

        for (goal in app.container.savingGoalRepository.getAllGoals().first()) {
            if (goal.monthlyAmount <= 0L) continue
            val amount = context.money(goal.monthlyAmount)
            val result = try {
                ledger.autoDeposit(
                    goal.id,
                    LedgerText(
                        context.localizedResources().getString(R.string.monthly_goal_deposit_worker_auto_monthly_deposit_to, goal.title),
                        context.localizedResources().getString(R.string.monthly_goal_deposit_worker_automatic_monthly_deposit)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                Log.e(TAG, "Monthly deposit failed for goal ${goal.id}", error)
                failed = true
                continue
            }
            val due = result.dueDate ?: continue
            val period = GoalSchedule.period(due, goal.depositDay)
            when (result.status) {
                MoneyLedger.AutoDeposit.INSUFFICIENT_BALANCE -> notifyQuietly {
                    NotificationHelper.sendAndAwait(
                        context = context,
                        notificationType = NotificationType.GOAL_AUTO_DEPOSIT,
                        type = "WARNING",
                        titleFa = "واریز ماهانه قلک انجام نشد",
                        titleEn = "Monthly Goal Deposit Skipped",
                        descFa = "برای واریز $amount به قلک «${goal.title}» موجودی کافی نیست. پس از تأمین موجودی دوباره بررسی می‌شود.",
                        descEn = "The balance is too low to deposit $amount to \"${goal.title}\". It will be retried.",
                        tag = "GOAL_AUTO_FAIL_${goal.id}_$period"
                    )
                }
                MoneyLedger.AutoDeposit.DONE -> notifyQuietly {
                    NotificationHelper.sendAndAwait(
                        context = context,
                        notificationType = NotificationType.GOAL_AUTO_DEPOSIT,
                        type = "SUCCESS",
                        titleFa = "واریز خودکار ماهانه انجام شد",
                        titleEn = "Monthly Goal Deposit Completed",
                        descFa = "مبلغ $amount به قلک «${goal.title}» واریز شد.",
                        descEn = "$amount was deposited to \"${goal.title}\".",
                        tag = "GOAL_AUTO_SUCCESS_${goal.id}_$period"
                    )
                }
                else -> Unit
            }
        }

        // Arm the alarm for the following deposit (after this run the goals carry new timestamps).
        try {
            val goals = app.container.savingGoalRepository.getAllGoals().first()
            val zone = java.time.ZoneId.systemDefault()
            val now = java.time.Instant.now()
            // Waiting deposits are left to the daily run, so a low balance cannot cause a loop.
            GoalDepositScheduler.schedule(context, goals.filter { goal ->
                GoalSchedule.nextDue(goal, now, zone)?.atZone(zone)?.toInstant()?.isAfter(now) == true
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not schedule the next goal deposit", e)
        }

        return if (failed) Result.retry() else Result.success()
    }

    private suspend fun notifyQuietly(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not deliver goal-deposit notification", e)
        }
    }

    private companion object {
        const val TAG = "MonthlyGoalDepositWorker"
    }
}