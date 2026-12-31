package ir.hamedan.budgetmanagement.di

import android.content.Context
import ir.hamedan.budgetmanagement.BuildConfig
import ir.hamedan.budgetmanagement.data.network.AppConfigApi
import ir.hamedan.budgetmanagement.data.update.AppUpdateManager
import ir.hamedan.budgetmanagement.data.update.AppUpdateStore
import ir.hamedan.budgetmanagement.data.guest.GuestModeManager
import ir.hamedan.budgetmanagement.data.guest.GuestModeStore
import ir.hamedan.budgetmanagement.data.local.AppDatabase
import ir.hamedan.budgetmanagement.data.local.SyncLocalDataSource
import ir.hamedan.budgetmanagement.data.local.SyncLocalDataSourceImpl
import ir.hamedan.budgetmanagement.data.notification.DeviceSecurityNotifier
import ir.hamedan.budgetmanagement.data.network.AccountApi
import ir.hamedan.budgetmanagement.data.network.ApiHttpClient
import ir.hamedan.budgetmanagement.data.network.AuthenticatedApiClient
import ir.hamedan.budgetmanagement.data.network.AuthApi
import ir.hamedan.budgetmanagement.data.network.DeviceApi
import ir.hamedan.budgetmanagement.data.network.ProfileApi
import ir.hamedan.budgetmanagement.data.network.SyncApi
import ir.hamedan.budgetmanagement.data.repository.AuthRepository
import ir.hamedan.budgetmanagement.data.repository.AuthRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.BudgetLimitRepository
import ir.hamedan.budgetmanagement.data.repository.BudgetLimitRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.CategoryRepository
import ir.hamedan.budgetmanagement.data.repository.CategoryRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.DebtCreditRepository
import ir.hamedan.budgetmanagement.data.repository.DebtCreditRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.NotificationRepository
import ir.hamedan.budgetmanagement.data.repository.NotificationRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.ProfileRepository
import ir.hamedan.budgetmanagement.data.repository.ProfileRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.SavingGoalRepository
import ir.hamedan.budgetmanagement.data.repository.SavingGoalRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.SyncStateRepository
import ir.hamedan.budgetmanagement.data.repository.SyncStateRepositoryImpl
import ir.hamedan.budgetmanagement.data.repository.TransactionRepository
import ir.hamedan.budgetmanagement.data.repository.TransactionRepositoryImpl
import ir.hamedan.budgetmanagement.data.security.AuthSessionStore
import ir.hamedan.budgetmanagement.data.security.DeviceIdentityStore
import ir.hamedan.budgetmanagement.data.security.DeviceInfoProvider
import ir.hamedan.budgetmanagement.data.security.RememberedLoginStore
import ir.hamedan.budgetmanagement.data.security.SyncKeyManager
import ir.hamedan.budgetmanagement.data.sync.DefaultCategorySeeder
import ir.hamedan.budgetmanagement.data.sync.SyncEngine
import ir.hamedan.budgetmanagement.data.sync.SyncGate
import ir.hamedan.budgetmanagement.data.sync.UncategorizedMerge
import ir.hamedan.budgetmanagement.data.repository.RoomLedgerStore
import ir.hamedan.budgetmanagement.domain.ledger.MoneyLedger
import ir.hamedan.budgetmanagement.worker.SyncScheduler

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val syncScheduler: SyncScheduler by lazy { SyncScheduler(appContext) }
    val database: AppDatabase = AppDatabase.getInstance(appContext)

    val syncLocalDataSource: SyncLocalDataSource by lazy { SyncLocalDataSourceImpl(database, deviceIdentityStore, syncKeyManager, syncScheduler) }
    val syncStateRepository: SyncStateRepository by lazy { SyncStateRepositoryImpl(database.syncStateDao(), deviceIdentityStore) }

    /**
     * Decides whether this build is too old to be used (non-dismissible update screen).
     * Its policy request uses its own client with short timeouts, so a slow or unreachable
     * server never holds up the splash screen.
     */
    val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManager(
            api = AppConfigApi(ApiHttpClient(connectTimeoutMs = 4_000, readTimeoutMs = 4_000)),
            store = AppUpdateStore(appContext),
            installedVersionName = BuildConfig.VERSION_NAME
        )
    }

    // A 426 from any API call means the server refuses this build: block it right away.
    private val apiHttpClient: ApiHttpClient by lazy {
        ApiHttpClient(
            onUpdateRequired = { appUpdateManager.onServerRejectedVersion() },
            deviceId = { deviceIdentityStore.getOrCreate() }
        )
    }
    val authSessionStore: AuthSessionStore by lazy { AuthSessionStore(appContext) }
    val authApi: AuthApi by lazy { AuthApi(apiHttpClient) }
    val authenticatedApiClient: AuthenticatedApiClient by lazy {
        AuthenticatedApiClient(
            client = apiHttpClient,
            authApi = authApi,
            sessionStore = authSessionStore,
            onDeviceRemoved = { DeviceSecurityNotifier.notifyThisDeviceRemoved(appContext) }
        )
    }
    val deviceApi: DeviceApi by lazy { DeviceApi(authenticatedApiClient) }
    val profileApi: ProfileApi by lazy { ProfileApi(authenticatedApiClient) }
    val accountApi: AccountApi by lazy { AccountApi(authenticatedApiClient) }
    val deviceInfoProvider: DeviceInfoProvider by lazy { DeviceInfoProvider(appContext) }
    val syncApi: SyncApi by lazy { SyncApi(authenticatedApiClient) }
    val deviceIdentityStore: DeviceIdentityStore by lazy { DeviceIdentityStore(appContext) }
    val rememberedLoginStore: RememberedLoginStore by lazy { RememberedLoginStore(appContext) }
    val syncKeyManager: SyncKeyManager by lazy { SyncKeyManager(appContext) }
    /** The one lock shared by synchronization, session changes, data wipes and seeding. */
    val syncGate: SyncGate = SyncGate()
    val syncEngine: SyncEngine by lazy {
        SyncEngine(
            database, syncApi, authSessionStore, syncKeyManager, syncGate,
            repair = { uncategorizedMerge.run() }
        )
    }
    val uncategorizedMerge: UncategorizedMerge by lazy { UncategorizedMerge(database, syncLocalDataSource) }
    val moneyLedger: MoneyLedger by lazy { MoneyLedger(RoomLedgerStore(database, syncLocalDataSource)) }
    val defaultCategorySeeder: DefaultCategorySeeder by lazy {
        DefaultCategorySeeder(
            gate = syncGate,
            categoryRepository = categoryRepository,
            isAuthenticated = { authSessionStore.isAuthenticated() },
            sync = { syncEngine.sync() is SyncEngine.SyncResult.Success },
            accountHasHistory = { (database.syncStateDao().get()?.lastServerRevision ?: 0L) > 0L }
        )
    }

    val guestModeStore: GuestModeStore by lazy { GuestModeStore(appContext) }

    val localBackupManager: ir.hamedan.budgetmanagement.data.backup.LocalBackupManager by lazy {
        ir.hamedan.budgetmanagement.data.backup.LocalBackupManager(appContext, database, syncLocalDataSource)
    }

    val guestModeManager: GuestModeManager by lazy {
        GuestModeManager(
            store = guestModeStore,
            userDao = database.userDao(),
            syncStateRepository = syncStateRepository,
            syncLocalDataSource = syncLocalDataSource,
            isAccountSignedIn = { authSessionStore.isAuthenticated() },
            syncGate = syncGate
        )
    }

    val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl(
            authApi = authApi,
            userDao = database.userDao(),
            syncStateRepository = syncStateRepository,
            sessionStore = authSessionStore,
            syncKeyManager = syncKeyManager,
            syncEngine = syncEngine,
            syncGate = syncGate,
            syncLocalDataSource = syncLocalDataSource,
            deviceIdentityStore = deviceIdentityStore,
            rememberedLoginStore = rememberedLoginStore,
            syncScheduler = syncScheduler,
            accountApi = accountApi,
            deviceInfoProvider = deviceInfoProvider,
            guestModeManager = guestModeManager
        )
    }



    val profileRepository: ProfileRepository by lazy {
        ProfileRepositoryImpl(
            profileApi = profileApi,
            authApi = authApi,
            userDao = database.userDao(),
            sessionStore = authSessionStore,
            guestModeStore = guestModeStore,
            guestModeManager = guestModeManager
        )
    }

    val transactionRepository: TransactionRepository by lazy {
        TransactionRepositoryImpl(database.transactionDao(), syncLocalDataSource)
    }

    val budgetLimitRepository: BudgetLimitRepository by lazy {
        BudgetLimitRepositoryImpl(database.budgetLimitDao(), syncLocalDataSource)
    }

    val categoryRepository: CategoryRepository by lazy {
        CategoryRepositoryImpl(database.categoryDao(), database.transactionDao(), database.budgetLimitDao(), syncLocalDataSource)
    }

    val savingGoalRepository: SavingGoalRepository by lazy {
        SavingGoalRepositoryImpl(database.savingGoalDao(), database.savingGoalOperationDao(), syncLocalDataSource)
    }

    val notificationRepository: NotificationRepository by lazy {
        NotificationRepositoryImpl(database.notificationDao())
    }

    val debtCreditRepository: DebtCreditRepository by lazy {
        DebtCreditRepositoryImpl(database.debtCreditDao(), database.debtPaymentDao(), syncLocalDataSource)
    }

    fun viewModelFactory(): AppViewModelFactory = AppViewModelFactory(this, appContext)
}