package ir.hamedan.budgetmanagement.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import ir.hamedan.budgetmanagement.platform.environment.AndroidAppEnvironment
import ir.hamedan.budgetmanagement.ui.screens.add.AddViewModel
import ir.hamedan.budgetmanagement.ui.screens.analytics.AnalyticsViewModel
import ir.hamedan.budgetmanagement.ui.screens.categories.CategoriesViewModel
import ir.hamedan.budgetmanagement.ui.screens.goals.SavingGoalsViewModel
import ir.hamedan.budgetmanagement.ui.screens.devices.DevicesViewModel
import ir.hamedan.budgetmanagement.admin.AdminFeature
import ir.hamedan.budgetmanagement.domain.usecase.SavingGoalUseCase
import ir.hamedan.budgetmanagement.domain.usecase.DebtCreditUseCase
import ir.hamedan.budgetmanagement.ui.screens.budget.BudgetLimitViewModel
import ir.hamedan.budgetmanagement.ui.screens.home.ProfileCompletionViewModel
import ir.hamedan.budgetmanagement.ui.screens.notification.NotificationViewModel
import ir.hamedan.budgetmanagement.ui.screens.profile.ProfileViewModel
import ir.hamedan.budgetmanagement.ui.screens.transactions.TransactionViewModel
import ir.hamedan.budgetmanagement.ui.screens.debtCredit.DebtCreditViewModel

/**
 * Central ViewModel factory.
 * All ViewModels are created from here so individual Factory classes can be removed.
 */
class AppViewModelFactory(
    private val container: AppContainer,
    private val appContext: Context
) : ViewModelProvider.Factory {

    private val environment = AndroidAppEnvironment(appContext.applicationContext)

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(ProfileViewModel::class.java) -> {
                ProfileViewModel(
                    repository = container.profileRepository,
                    guestModeStore = container.guestModeStore,
                    authSessionStore = container.authSessionStore,
                    environment = environment
                ) as T
            }
            modelClass.isAssignableFrom(ProfileCompletionViewModel::class.java) -> {
                ProfileCompletionViewModel(
                    repository = container.profileRepository,
                    authSessionStore = container.authSessionStore,
                    guestModeStore = container.guestModeStore
                ) as T
            }
            modelClass.isAssignableFrom(TransactionViewModel::class.java) -> {
                TransactionViewModel(
                    environment = environment,
                    transactionRepository = container.transactionRepository,
                    categoryRepository = container.categoryRepository,
                    notificationRepository = container.notificationRepository,
                    ledger = container.moneyLedger
                ) as T
            }
            modelClass.isAssignableFrom(AddViewModel::class.java) -> {
                AddViewModel(
                    transactionRepository = container.transactionRepository,
                    categoryRepository = container.categoryRepository,
                    environment = environment,
                    budgetLimitRepository = container.budgetLimitRepository
                ) as T
            }
            modelClass.isAssignableFrom(CategoriesViewModel::class.java) -> {
                CategoriesViewModel(
                    categoryRepository = container.categoryRepository,
                    environment = environment
                ) as T
            }
            modelClass.isAssignableFrom(SavingGoalsViewModel::class.java) -> {
                SavingGoalsViewModel(
                    repository = container.savingGoalRepository,
                    environment = environment,
                    useCase = SavingGoalUseCase(container.savingGoalRepository),
                    ledger = container.moneyLedger
                ) as T
            }
            modelClass.isAssignableFrom(BudgetLimitViewModel::class.java) -> {
                BudgetLimitViewModel(
                    budgetLimitRepository = container.budgetLimitRepository,
                    categoryRepository = container.categoryRepository,
                    transactionRepository = container.transactionRepository,
                    notificationRepository = container.notificationRepository,
                    environment = environment
                ) as T
            }
            modelClass.isAssignableFrom(NotificationViewModel::class.java) -> {
                NotificationViewModel(
                    repository = container.notificationRepository,
                    environment = environment
                ) as T
            }
            modelClass.isAssignableFrom(AnalyticsViewModel::class.java) -> {
                AnalyticsViewModel(
                    repository = container.transactionRepository,
                    categoryRepository = container.categoryRepository,
                    budgetLimitRepository = container.budgetLimitRepository,
                    savingGoalRepository = container.savingGoalRepository
                ) as T
            }
            modelClass.isAssignableFrom(DevicesViewModel::class.java) -> {
                DevicesViewModel(
                    deviceApi = container.deviceApi,
                    deviceIdentityStore = container.deviceIdentityStore,
                    guestModeStore = container.guestModeStore,
                    environment = environment
                ) as T
            }
            modelClass.isAssignableFrom(DebtCreditViewModel::class.java) -> {
                DebtCreditViewModel(
                    debtCreditRepository = container.debtCreditRepository,
                    ledger = container.moneyLedger,
                    environment = environment,
                    useCase = DebtCreditUseCase(container.debtCreditRepository, container.moneyLedger)
                ) as T
            }
            modelClass.isAssignableFrom(ir.hamedan.budgetmanagement.ui.screens.settings.SyncStatusViewModel::class.java) -> {
                ir.hamedan.budgetmanagement.ui.screens.settings.SyncStatusViewModel(
                    engine = container.syncEngine,
                    stateDao = container.database.syncStateDao(),
                    metadataDao = container.database.syncMetadataDao(),
                    issueDao = container.database.syncIssueDao()
                ) as T
            }
            else -> AdminFeature.createViewModel(modelClass, container.authenticatedApiClient, environment) as T?
                ?: throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}