package ir.hamedan.budgetmanagement

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.foundation.layout.statusBarsPadding
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity // اضافه شدن فرگمنت اکتیویتی برای بیومتریک
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import ir.hamedan.budgetmanagement.data.draft.DraftStore
import ir.hamedan.budgetmanagement.data.draft.DraftType
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.data.security.AppLockPreferences
import ir.hamedan.budgetmanagement.data.security.ScreenSecurity
import ir.hamedan.budgetmanagement.data.preferences.OnboardingPreferences
import ir.hamedan.budgetmanagement.data.preferences.PermissionReminderPreferences
import ir.hamedan.budgetmanagement.data.preferences.ThemePreferences
import ir.hamedan.budgetmanagement.data.preferences.ThemePreferences.getThemeMode
import ir.hamedan.budgetmanagement.data.preferences.ThemePreferences.saveThemeMode
import ir.hamedan.budgetmanagement.ui.components.BottomDock
import ir.hamedan.budgetmanagement.ui.components.ForceUpdateBottomSheet
import ir.hamedan.budgetmanagement.data.update.StoreLauncher
import ir.hamedan.budgetmanagement.ui.components.InAppNotificationHost
import ir.hamedan.budgetmanagement.ui.components.OnboardingDialog
import ir.hamedan.budgetmanagement.data.preferences.TourPreferences
import ir.hamedan.budgetmanagement.ui.tour.TourController
import ir.hamedan.budgetmanagement.ui.tour.TourOverlay
import ir.hamedan.budgetmanagement.ui.tour.TourScreen
import ir.hamedan.budgetmanagement.ui.components.OnboardingPermission
import ir.hamedan.budgetmanagement.ui.components.PermissionReminderItem
import ir.hamedan.budgetmanagement.ui.components.BiometricReminderHost
import ir.hamedan.budgetmanagement.ui.components.PermissionReminderSheet
import ir.hamedan.budgetmanagement.ui.components.onboardingPermissions
import ir.hamedan.budgetmanagement.ui.navigation.AppRoute
import ir.hamedan.budgetmanagement.ui.navigation.MainTabRoute
import ir.hamedan.budgetmanagement.admin.AdminFeature
import ir.hamedan.budgetmanagement.ui.screens.profile.ProfileScreen
import ir.hamedan.budgetmanagement.ui.screens.add.AddScreen
import ir.hamedan.budgetmanagement.ui.screens.add.AddTransactionScreen
import ir.hamedan.budgetmanagement.ui.screens.transactions.EditTransactionScreen
import ir.hamedan.budgetmanagement.ui.screens.analytics.AnalyticsScreen
import ir.hamedan.budgetmanagement.ui.screens.home.HomeScreen
import ir.hamedan.budgetmanagement.ui.screens.auth.AccountSwitchGate
import ir.hamedan.budgetmanagement.ui.screens.auth.LoginScreen
import ir.hamedan.budgetmanagement.ui.screens.auth.RegisterScreen
import ir.hamedan.budgetmanagement.ui.screens.auth.PasswordResetScreen
import ir.hamedan.budgetmanagement.ui.screens.budgetLimit.AddBudgetLimitScreen
import ir.hamedan.budgetmanagement.ui.screens.budgetLimit.BudgetLimitScreen
import ir.hamedan.budgetmanagement.ui.screens.budgetLimit.EditBudgetLimitScreen
import ir.hamedan.budgetmanagement.ui.screens.categories.CategoriesScreen
import ir.hamedan.budgetmanagement.ui.screens.categories.CategoryEditorScreen
import ir.hamedan.budgetmanagement.ui.screens.debtCredit.AddDebtCreditScreen
import ir.hamedan.budgetmanagement.ui.screens.debtCredit.DebtCreditScreen
import ir.hamedan.budgetmanagement.ui.screens.debtCredit.EditDebtCreditScreen
import ir.hamedan.budgetmanagement.ui.screens.devices.DevicesScreen
import ir.hamedan.budgetmanagement.ui.screens.goals.SavingGoalsScreen
import ir.hamedan.budgetmanagement.ui.screens.goals.GoalEditorScreen
import ir.hamedan.budgetmanagement.ui.screens.splash.SplashScreen
import ir.hamedan.budgetmanagement.ui.screens.transactions.TransactionsScreen
import ir.hamedan.budgetmanagement.ui.screens.settings.NotificationCalibrationScreen
import ir.hamedan.budgetmanagement.ui.screens.settings.SettingsScreen
import ir.hamedan.budgetmanagement.ui.theme.CidnaTheme
import ir.hamedan.budgetmanagement.data.notification.AppNotificationManager
import ir.hamedan.budgetmanagement.data.notification.DeviceSecurityNotifier
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.data.notification.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION")
// 🚀 تغییر مهم: ارث‌بری از FragmentActivity برای جلوگیری از کرش اثر انگشت
class MainActivity : FragmentActivity() {

    companion object {
        const val ACTION_ADD_TRANSACTION = "ir.hamedan.budgetmanagement.action.ADD_TRANSACTION"
        const val ACTION_OPEN_GOALS = "ir.hamedan.budgetmanagement.action.OPEN_GOALS"
        const val ACTION_OPEN_DEBT = "ir.hamedan.budgetmanagement.action.OPEN_DEBT"
        const val ACTION_OPEN_LIMITS = "ir.hamedan.budgetmanagement.action.OPEN_LIMITS"
        private const val SESSION_CHECK_INTERVAL_MS = 60_000L
    }

    override fun onStart() {
        super.onStart()
        val app = applicationContext as BudgetApp
        app.isAppInForeground = true
        // A real, user-visible launch: restart the inactivity-reminder cycle.
        ir.hamedan.budgetmanagement.data.preferences.AppUsagePreferences.markOpened(applicationContext)
        // Catches up on anything the system delayed while the app was closed.
        ir.hamedan.budgetmanagement.worker.ReminderWorkScheduler.runDue(applicationContext)
        AppNotificationManager.cancelAll(applicationContext)
    }

    override fun onStop() {
        val app = applicationContext as BudgetApp
        app.isAppInForeground = false
        // A waiting deposit may be affordable after what was just recorded.
        ir.hamedan.budgetmanagement.worker.ReminderWorkScheduler.runGoalDeposits(applicationContext)
        super.onStop()
    }


    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase))
    }

    // هر بار کاربر به یک درخواست مجوز پاسخ می‌دهد، این تریگر را بالا می‌بریم
    // تا دیالوگ آنبوردینگ وضعیت «فعال/دادن» را دوباره محاسبه کند.
    private var permissionRefreshTrigger by mutableIntStateOf(0)

    private var shortcutOpenAddTransaction by mutableStateOf(false)

    // Set when the user taps a device-security notification: open the Devices screen.
    private var openDevicesRequested by mutableStateOf(false)

    // Set when the user taps a due-date reminder: open the Debt/Credit screen.
    private var openDebtRequested by mutableStateOf(false)

    // Launcher shortcuts (long-press on the app icon): open the savings goals / budget limits lists.
    private var shortcutOpenGoals by mutableStateOf(false)
    private var shortcutOpenLimits by mutableStateOf(false)

    private fun handleShortcutIntent(intent: Intent?) {
        val action = intent?.action
        shortcutOpenAddTransaction = action == ACTION_ADD_TRANSACTION
        shortcutOpenGoals = action == ACTION_OPEN_GOALS
        shortcutOpenLimits = action == ACTION_OPEN_LIMITS
        val requestedRoute = intent?.getStringExtra(AppNotificationManager.EXTRA_OPEN_ROUTE)
        openDevicesRequested = requestedRoute == AppNotificationManager.ROUTE_DEVICES
        // The debts shortcut reuses the same path as a tapped due-date reminder.
        openDebtRequested = requestedRoute == AppNotificationManager.ROUTE_DEBT || action == ACTION_OPEN_DEBT
        // Consume the new shortcut actions so a configuration change (rotation, theme, language)
        // does not re-open the screen the user already left.
        if (action == ACTION_ADD_TRANSACTION || action == ACTION_OPEN_GOALS ||
            action == ACTION_OPEN_LIMITS || action == ACTION_OPEN_DEBT
        ) {
            intent?.action = null
        }
        // Consume it so a configuration change does not re-open the screen.
        intent?.removeExtra(AppNotificationManager.EXTRA_OPEN_ROUTE)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        permissionRefreshTrigger++
    }

    private fun isPermissionGranted(permission: OnboardingPermission): Boolean =
        permission.permissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    /**
     * کاربر قبلاً درخواست سیستمی را دیده و (دوبار) رد کرده؛ اندروید دیگر دیالوگ نشان نمی‌دهد
     * و تنها راه، تنظیمات برنامه است. پیش از اولین درخواست، این تابع false برمی‌گرداند.
     */
    private fun isPermanentlyDenied(permission: OnboardingPermission): Boolean {
        if (isPermissionGranted(permission)) return false
        if (!PermissionReminderPreferences.wasRequested(this, permission.key)) return false
        return permission.permissions.any {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(this, it)
        }
    }

    /** درخواست سیستمی؛ و اگر دیگر ممکن نیست، مستقیم صفحهٔ تنظیمات برنامه. */
    private fun requestOrOpenSettings(permission: OnboardingPermission) {
        if (isPermanentlyDenied(permission)) {
            openAppSettings()
            return
        }
        PermissionReminderPreferences.markRequested(this, permission.key)
        requestPermissionsLauncher.launch(permission.permissions.toTypedArray())
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Before any content exists, so not even the first frame can leak into Recents.
        ScreenSecurity.bind(this)
        enableEdgeToEdge()

        // مقداردهی اولیه واحد پول
        CurrencySharedPreferences.init(applicationContext)

        AppNotificationManager.createChannel(applicationContext)
        handleShortcutIntent(intent)

        // While the app is visible, periodically verify the session with the server. If this
        // device was removed from the account, the check fails with 401/403, the session is
        // cleared and the navigation guard in TheApp sends the user to the login screen,
        // whichever screen they are on. The first check runs as soon as the app is shown.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val app = applicationContext as BudgetApp
                while (true) {
                    // Learns the server's minimum app version (throttled); the first call of a
                    // launch is what the splash screen waits for.
                    app.container.appUpdateManager.refresh()
                    // A build that is too old does no background work until it is updated.
                    if (!app.container.appUpdateManager.isBlocked() &&
                        app.container.authRepository.isAuthenticated()
                    ) {
                        // The admin console is separate from the budget app and has no local
                        // budget data to synchronise.
                        val isAdminSession = AdminFeature.isAdminSession(app.container.authSessionStore.role())
                        if (!isAdminSession) app.container.syncScheduler.enqueueNow()
                        // Sign-ins and removals on the account's other devices are read from the
                        // activity feed directly, so they are announced within about a minute while
                        // the app is open, instead of waiting for the next background sync.
                        runCatching {
                            withContext(Dispatchers.IO) {
                                DeviceSecurityNotifier.pollAndNotify(applicationContext)
                            }
                        }
                    }
                    delay(SESSION_CHECK_INTERVAL_MS)
                }
            }
        }

        // 🚀 درخواست خودکار مجوزها از اینجا حذف شد.
        // حالا دیالوگ آنبوردینگ (اولین ورود کاربر) با توضیح هر مجوز، خودش این درخواست را می‌زند.

        setContent {
            val context = LocalContext.current

            // حالت تم ذخیره شده
            var themeMode by remember { mutableIntStateOf(getThemeMode(context)) }

            // وضعیت تم سیستم
            val isSystemDark = isSystemInDarkTheme()

            // آیا دیالوگ اولین ورود (خوش‌آمدگویی + مجوزها) باید نشان داده شود؟
            var showOnboarding by remember { mutableStateOf(!OnboardingPreferences.isCompleted(context)) }

            // A build that is too old: a non-dismissible update sheet covers everything.
            val updateManager = remember { (applicationContext as BudgetApp).container.appUpdateManager }
            val updateState by updateManager.state.collectAsState()
            val updateRequirement = updateState.blocked
            var inAppNotification by remember {
                mutableStateOf<NotificationHelper.InAppNotification?>(null)
            }

            // Tells the user once if the local database had to be reset because its key was lost.
            var showDatabaseResetNotice by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                showDatabaseResetNotice = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        ir.hamedan.budgetmanagement.data.security.DatabaseKeyProvider.consumeKeyResetNotice(context)
                    }.getOrDefault(false)
                }
            }

            LaunchedEffect(Unit) {
                NotificationHelper.inAppNotifications.collect { notification ->
                    inAppNotification = notification
                }
            }

            // اگر کاربر از تنظیمات گوشی مجوزی را تغییر داد و به اپ برگشت، وضعیت را رفرش کن
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        permissionRefreshTrigger++
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            CidnaTheme(themeMode = themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val app = applicationContext as BudgetApp
                    val restore by app.container.syncEngine.restoreProgress.collectAsState()
                    val signedIn by app.container.authSessionStore.authenticated.collectAsState()

                    TheApp(
                        modifier = Modifier.fillMaxSize(),
                        openAddTransactionRequested = shortcutOpenAddTransaction,
                        onShortcutConsumed = { shortcutOpenAddTransaction = false },
                        openDevicesRequested = openDevicesRequested,
                        onDevicesConsumed = { openDevicesRequested = false },
                        openDebtRequested = openDebtRequested,
                        onDebtConsumed = { openDebtRequested = false },
                        openGoalsRequested = shortcutOpenGoals,
                        onGoalsConsumed = { shortcutOpenGoals = false },
                        openLimitsRequested = shortcutOpenLimits,
                        onLimitsConsumed = { shortcutOpenLimits = false },
                        onThemeToggle = {
                            // جابه‌جایی سریع و بدون دردسر تم
                            val newMode = when (themeMode) {
                                ThemePreferences.MODE_LIGHT -> ThemePreferences.MODE_DARK
                                ThemePreferences.MODE_DARK -> ThemePreferences.MODE_LIGHT
                                else -> if (isSystemDark) ThemePreferences.MODE_LIGHT else ThemePreferences.MODE_DARK
                            }

                            themeMode = newMode
                            saveThemeMode(context, newMode)

                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                ir.hamedan.budgetmanagement.ui.components.updateBalanceWidget(context)
                            }
                        }
                    )

                    restore?.takeIf { signedIn }?.let { progress ->
                        ir.hamedan.budgetmanagement.ui.components.RestoreProgressView(
                            progress,
                            Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    if (updateRequirement != null) {
                        ForceUpdateBottomSheet(
                            isPersian = LocaleHelper.getLanguage(context) == "fa",
                            installedVersion = updateRequirement.installedVersion,
                            latestVersion = updateRequirement.latestVersion,
                            checking = updateState.checking,
                            onUpdateClick = {
                                // Only opens the store. The sheet stays until the installed version is new enough.
                                if (!StoreLauncher.open(context, updateRequirement.updateUrls)) {
                                    val fa = LocaleHelper.getLanguage(context) == "fa"
                                    Toast.makeText(
                                        context,
                                        if (fa) "فروشگاه باز نشد. برنامه‌ی فروشگاه یا مرورگر را بررسی کنید."
                                        else "Could not open the store. Check your store app or browser.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        )
                    }

                    if (showDatabaseResetNotice && updateRequirement == null) {
                        ir.hamedan.budgetmanagement.ui.components.DatabaseResetNoticeDialog(
                            isPersian = LocaleHelper.getLanguage(context) == "fa",
                            onDismiss = { showDatabaseResetNotice = false }
                        )
                    }

                    if (showOnboarding && updateRequirement == null) {
                        val isPersian = LocaleHelper.getLanguage(context) == "fa"
                        OnboardingDialog(
                            isPersian = isPersian,
                            isPermissionGranted = { permission ->
                                permissionRefreshTrigger // فقط برای وابسته‌کردن ری‌کامپوز به این state
                                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                            },
                            onRequestPermissions = { perms ->
                                val permission = onboardingPermissions(Build.VERSION.SDK_INT)
                                    .firstOrNull { it.permissions == perms }
                                if (permission != null) {
                                    requestOrOpenSettings(permission)
                                } else {
                                    requestPermissionsLauncher.launch(perms.toTypedArray())
                                }
                            },
                            isPermissionBlocked = { permission ->
                                permissionRefreshTrigger // وابستگی به state برای ری‌کامپوز
                                isPermanentlyDenied(permission)
                            },
                            onFinish = {
                                OnboardingPreferences.setCompleted(context)
                                showOnboarding = false
                            }
                        )
                    }


                    // تور معرفی برنامه (اسپات‌لایت تعاملی): بالای همه‌ی صفحه‌ها، پایین‌تر از اعلان‌های درون‌برنامه.
                    if (updateRequirement == null) {
                        TourOverlay(isPersian = LocaleHelper.getLanguage(context) == "fa")
                    }

                    // One host for every screen: always above dialogs/sheets, same spot everywhere.
                    InAppNotificationHost(
                        isPersian = LocaleHelper.getLanguage(context) == "fa",
                        notification = inAppNotification,
                        onDismiss = { id ->
                            if (inAppNotification?.id == id) inAppNotification = null
                        }
                    )
                }
            }
        }
    }

    @SuppressLint("UnrememberedMutableState")
    @Composable
    private fun TheApp(
        modifier: Modifier = Modifier,
        openAddTransactionRequested: Boolean = false,
        onShortcutConsumed: () -> Unit = {},
        openDevicesRequested: Boolean = false,
        onDevicesConsumed: () -> Unit = {},
        openDebtRequested: Boolean = false,
        onDebtConsumed: () -> Unit = {},
        openGoalsRequested: Boolean = false,
        onGoalsConsumed: () -> Unit = {},
        openLimitsRequested: Boolean = false,
        onLimitsConsumed: () -> Unit = {},
        onThemeToggle: () -> Unit = {}
    ) {
        val resources = LocalResources.current

        val navController = rememberNavController()
        val app = LocalContext.current.applicationContext as BudgetApp
        val authScope = rememberCoroutineScope()
        val signOut = ir.hamedan.budgetmanagement.ui.components.rememberSignOut(app.container.authRepository, authScope)
        val sessionAuthenticated by app.container.authSessionStore.authenticated.collectAsState()
        // A guest workspace is an open session too, but it has no server session behind it.
        val guestSession by app.container.guestModeStore.session.collectAsState()
        val hasSession = sessionAuthenticated || guestSession
        // true while the registration screen was opened from the guest home "create account" CTA,
        // so cancelling the guest-data dialog can bring the person back to the guest home.
        var registerFromGuestHome by rememberSaveable { mutableStateOf(false) }
        val currentRouteEntry by navController.currentBackStackEntryAsState()
        val applicationContext = LocalContext.current.applicationContext
        val updateState by app.container.appUpdateManager.state.collectAsState()
        val updateBlocked = updateState.blocked != null

        // A build that is too old stays on the sign-in screen, whichever screen it was on
        // (a shortcut, a notification or a policy that changed while the app was open).
        LaunchedEffect(updateBlocked, currentRouteEntry?.destination?.route) {
            val route = currentRouteEntry?.destination?.route.orEmpty()
            if (updateBlocked &&
                route.isNotBlank() &&
                !route.contains("Login") &&
                !route.contains("Splash")
            ) {
                navController.navigate(AppRoute.Login()) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        // ===== پل ناوبریِ تور: رفتن به صفحه‌ی «افزودن» و برگشتن؛ قطع تور اگر کاربر از صفحه‌ی اصلی بیرون رفت =====
        val tourScreen = if (TourController.isRunning) TourController.currentScreen else null
        LaunchedEffect(tourScreen, currentRouteEntry?.destination?.route) {
            val route = currentRouteEntry?.destination?.route.orEmpty()
            if (tourScreen == null || route.isBlank()) return@LaunchedEffect
            val onMain = route.contains("MainStructure")
            val onAdd = route.contains("AddScreen")
            when {
                // قفل برنامه، خروج از حساب، ورود و... : تور تمام‌نشده می‌ماند و بعداً از اول شروع می‌شود.
                !onMain && !onAdd -> TourController.abort()
                tourScreen == TourScreen.ADD && onMain -> navController.navigate(AppRoute.AddScreen())
                tourScreen != TourScreen.ADD && onAdd -> navController.navigate(AppRoute.MainStructure) {
                    popUpTo(AppRoute.MainStructure) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }

        LaunchedEffect(openAddTransactionRequested, hasSession, currentRouteEntry?.destination?.route) {
            val route = currentRouteEntry?.destination?.route.orEmpty()
            if (openAddTransactionRequested &&
                hasSession &&
                route.isNotBlank() &&
                !route.contains("Login") &&
                !route.contains("Splash")
            ) {
                // میانبر «ثبت تراکنش» مستقیم به صفحه‌ی ورود مبلغ می‌رود (نه هاب). اگر همان‌جا باشیم،
                // فقط درخواست مصرف می‌شود تا بعداً ناخواسته دوباره باز نشود.
                if (!route.contains("AddTransaction")) {
                    navController.navigate(AppRoute.AddTransaction()) { launchSingleTop = true }
                }
                onShortcutConsumed()
            }
        }

        // Tapped a "new device" / "device removed" alert: go straight to the device list.
        LaunchedEffect(openDevicesRequested, hasSession, currentRouteEntry?.destination?.route) {
            val route = currentRouteEntry?.destination?.route.orEmpty()
            if (openDevicesRequested &&
                hasSession &&
                route.isNotBlank() &&
                !route.contains("Login") &&
                !route.contains("Register") &&
                !route.contains("PasswordReset") &&
                !route.contains("Splash")
            ) {
                if (!route.contains("Devices")) navController.navigate(AppRoute.Devices)
                onDevicesConsumed()
            }
        }

        // Tapped a due-date reminder: go straight to the debts and receivables screen.
        LaunchedEffect(openDebtRequested, hasSession, currentRouteEntry?.destination?.route) {
            val route = currentRouteEntry?.destination?.route.orEmpty()
            if (openDebtRequested &&
                hasSession &&
                route.isNotBlank() &&
                !route.contains("Login") &&
                !route.contains("Register") &&
                !route.contains("PasswordReset") &&
                !route.contains("Splash")
            ) {
                if (!route.contains("Debt")) navController.navigate(AppRoute.Debt)
                onDebtConsumed()
            }
        }

        // Launcher shortcut "Savings goals": go straight to the goals list.
        LaunchedEffect(openGoalsRequested, hasSession, currentRouteEntry?.destination?.route) {
            val route = currentRouteEntry?.destination?.route.orEmpty()
            if (openGoalsRequested &&
                hasSession &&
                route.isNotBlank() &&
                !route.contains("Login") &&
                !route.contains("Register") &&
                !route.contains("PasswordReset") &&
                !route.contains("Splash")
            ) {
                if (!route.contains("Goals")) navController.navigate(AppRoute.Goals)
                onGoalsConsumed()
            }
        }

        // Launcher shortcut "Budget limits": go straight to the limits list.
        LaunchedEffect(openLimitsRequested, hasSession, currentRouteEntry?.destination?.route) {
            val route = currentRouteEntry?.destination?.route.orEmpty()
            if (openLimitsRequested &&
                hasSession &&
                route.isNotBlank() &&
                !route.contains("Login") &&
                !route.contains("Register") &&
                !route.contains("PasswordReset") &&
                !route.contains("Splash")
            ) {
                if (!route.contains("Limits")) navController.navigate(AppRoute.Limits)
                onLimitsConsumed()
            }
        }

        val appLockPreferences = remember(applicationContext) {
            AppLockPreferences(applicationContext)
        }
        var lifecycleResumeTrigger by remember { mutableIntStateOf(0) }

        // After two minutes in the background, require local re-authentication.
        // This never clears or changes access/refresh tokens.
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, hasSession) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        if (hasSession) {
                            appLockPreferences.markBackgrounded(System.currentTimeMillis())
                        }
                    }
                    Lifecycle.Event.ON_START -> {
                        if (hasSession) {
                            if (appLockPreferences.shouldLockNow()) {
                                appLockPreferences.markLockRequired()
                            } else {
                                // Prevent an old, short background interval from accumulating
                                // while the user is actively using the app.
                                appLockPreferences.markForegrounded()
                            }
                        }
                        lifecycleResumeTrigger++
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(hasSession, currentRouteEntry?.destination?.route, lifecycleResumeTrigger) {
            val route = currentRouteEntry?.destination?.route.orEmpty()

            // The lock must apply to EVERY signed-in screen (Profile, Devices, Categories, Add...),
            // not only the tabbed MainStructure: those screens are siblings of MainStructure in the
            // root NavHost, so checking for "MainStructure" alone let the user stay on them forever.
            val isAuthOrSplashRoute = route.contains("Login") ||
                    route.contains("Register") ||
                    route.contains("PasswordReset") ||
                    route.contains("Splash")

            if (hasSession &&
                route.isNotBlank() &&
                !isAuthOrSplashRoute &&
                appLockPreferences.shouldLockNow()
            ) {
                appLockPreferences.markLockRequired()
                navController.navigate(AppRoute.Login(localUnlockOnly = true)) {
                    // Clear the whole back stack so Back from the lock screen can never return
                    // to the screen that was open when the app was locked.
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
                return@LaunchedEffect
            }

            // Keep each account type in its own app: admins live in the admin console, everyone
            // else in the budget app. This also covers a role change picked up by a token refresh.
            if (sessionAuthenticated && route.isNotBlank()) {
                val isAdminAccount = AdminFeature.isAdminSession(app.container.authSessionStore.role())
                if (isAdminAccount && route.contains("MainStructure")) {
                    navController.navigate(AppRoute.AdminRoot) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                    return@LaunchedEffect
                }
                if (!isAdminAccount && route.contains("AdminRoot")) {
                    navController.navigate(AppRoute.MainStructure) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                    return@LaunchedEffect
                }
            }

            // The destination as it is right now: `route` above can lag one frame behind a
            // navigation that was started in the same tick as the session ending.
            val liveRoute = navController.currentDestination?.route.orEmpty().ifBlank { route }
            if (!hasSession &&
                liveRoute.isNotBlank() &&
                !liveRoute.contains("Login") &&
                !liveRoute.contains("Register") &&
                !liveRoute.contains("PasswordReset") &&
                !liveRoute.contains("Splash")
            ) {
                navController.navigate(AppRoute.Login()) {
                    popUpTo(navController.graph.startDestinationId) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        }

        NavHost(
            navController = navController,
            startDestination = AppRoute.Splash,
            modifier = modifier
        ) {
            // ۱. صفحه اسپلش اسکرین
            composable<AppRoute.Splash> {
                SplashScreen(
                    onAnimationFinished = {
                        authScope.launch {
                            // The policy request runs while the animation plays, so this normally
                            // returns at once; it is bounded, so a dead network never holds the splash.
                            val updateManager = app.container.appUpdateManager
                            updateManager.awaitStartupCheck()
                            if (updateManager.isBlocked()) {
                                // Too old: do not go anywhere. The sign-in screen stays under the update sheet.
                                navController.navigate(AppRoute.Login()) {
                                    popUpTo(AppRoute.Splash) { inclusive = true }
                                    launchSingleTop = true
                                }
                                return@launch
                            }

                            // Navigate with a concrete route instance. Do not store the two
                            // branches in a variable typed as AppRoute: typed Navigation infers
                            // the generic route from the static type, which would make it try
                            // to serialize the sealed parent instead of the concrete destination.
                            val guestStore = app.container.guestModeStore
                            if (sessionAuthenticated) {
                                // The existing server session remains valid. Opening the app only
                                // requires local re-authentication; no token refresh/login is triggered.
                                navController.navigate(AppRoute.Login(localUnlockOnly = true)) {
                                    popUpTo(AppRoute.Splash) { inclusive = true }
                                    launchSingleTop = true
                                }
                            } else if (guestStore.hasWorkspace() && !guestStore.hasUnlockSecret()) {
                                // A guest with no passcode and no fingerprint has nothing to verify,
                                // so the app opens the guest workspace directly, without the login screen.
                                authScope.launch {
                                    app.container.guestModeManager.startSession()
                                        .onSuccess {
                                            runCatching { app.seedDefaultCategoriesIfNeeded() }
                                            navController.navigate(AppRoute.MainStructure) {
                                                popUpTo(AppRoute.Splash) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                        .onFailure {
                                            navController.navigate(AppRoute.Login()) {
                                                popUpTo(AppRoute.Splash) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                }
                            } else {
                                // A guest with a passcode or fingerprint is asked for it on the login
                                // screen (guest prompt); everyone else signs in as usual.
                                navController.navigate(AppRoute.Login()) {
                                    popUpTo(AppRoute.Splash) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                )
            }

            // 🚀 ۲. صفحه لاگین هوشمند (اثر انگشت + فرم متنی)
            composable<AppRoute.Login> { backStackEntry ->
                val loginRoute = backStackEntry.toRoute<AppRoute.Login>()

                // The server session can end while the local-unlock screen is showing (for example
                // this device was removed from the account while the app was in the background).
                // Local unlock is meaningless then: switch to the full sign-in form.
                LaunchedEffect(hasSession, loginRoute.localUnlockOnly) {
                    if (loginRoute.localUnlockOnly && !hasSession && !AccountSwitchGate.inProgress) {
                        navController.navigate(AppRoute.Login()) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }

                LoginScreen(
                    localUnlockOnly = loginRoute.localUnlockOnly,
                    updateBlocked = updateBlocked,
                    onLoginSuccess = {
                        // Defence in depth: nothing signs a too-old build in.
                        if (app.container.appUpdateManager.isBlocked()) return@LoginScreen
                        appLockPreferences.clearLock()
                        // The role comes from the server's login response and is checked here, once,
                        // to decide which app the user lands in. Concrete routes in each branch (see
                        // the note on the splash screen about typed navigation).
                        if (AdminFeature.isAdminSession(app.container.authSessionStore.role())) {
                            navController.navigate(AppRoute.AdminRoot) {
                                popUpTo(AppRoute.Login()) { inclusive = true }
                                launchSingleTop = true
                            }
                        } else {
                            navController.navigate(AppRoute.MainStructure) {
                                popUpTo(AppRoute.Login()) { inclusive = true }
                            }
                        }
                    },
                    onRegister = {
                        registerFromGuestHome = false
                        navController.navigate(AppRoute.Register)
                    },
                    onForgotPassword = {
                        navController.navigate(AppRoute.PasswordReset)
                    }
                )
            }

            composable<AppRoute.PasswordReset> {
                PasswordResetScreen(
                    onResetSuccess = {
                        navController.navigate(AppRoute.Login()) {
                            popUpTo(AppRoute.PasswordReset) { inclusive = true }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            // ۳. صفحه افزودن تراکنش جدید
            composable<AppRoute.AddScreen> { backStackEntry ->
                val route = backStackEntry.toRoute<AppRoute.AddScreen>()

                AddScreen(
                    highlightId = route.highlightId,
                    onBackClick = {
                        navController.navigate(AppRoute.MainStructure) {
                            popUpTo(AppRoute.MainStructure) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onCategoriesClick = {
                        navController.navigate(AppRoute.Categories)
                    },
                    onGoalsClick = {
                        navController.navigate(AppRoute.Goals)
                    },
                    onLimitsClick = {
                        navController.navigate(AppRoute.Limits)
                    },
                    onDebtClick = {
                        navController.navigate(AppRoute.Debt)
                    },
                    onAddTransactionClick = { isExpense ->
                        navController.navigate(AppRoute.AddTransaction(isExpense = isExpense))
                    },
                    // بازگشت به جریانِ ثبتِ ناتمام؛ خودِ صفحه پیش‌نویس را بدون پرسش بازیابی می‌کند.
                    onResumeDraft = { type ->
                        when (type) {
                            DraftType.TRANSACTION -> navController.navigate(
                                AppRoute.AddTransaction(isExpense = DraftStore.get(type)?.isExpense ?: true)
                            )
                            DraftType.LOAN_RECORD -> navController.navigate(AppRoute.AddLoanRecord)
                            DraftType.CATEGORY_EXPENSE -> navController.navigate(AppRoute.CategoryEditor(isExpense = true))
                            DraftType.CATEGORY_INCOME -> navController.navigate(AppRoute.CategoryEditor(isExpense = false))
                            DraftType.BUDGET_LIMIT -> navController.navigate(AppRoute.AddBudgetLimit)
                            DraftType.SAVING_GOAL -> navController.navigate(AppRoute.GoalEditor())
                        }
                    }
                )
            }

            // جریان تمام‌صفحه‌ی ثبت تراکنش (مبلغ ← دسته‌بندی ← مرور)
            composable<AppRoute.AddTransaction>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) { backStackEntry ->
                val route = backStackEntry.toRoute<AppRoute.AddTransaction>()

                AddTransactionScreen(
                    initialIsExpense = route.isExpense,
                    onClose = { navController.popBackStack() },
                    onFinished = {
                        // بعد از ثبت موفق، مثل دکمه‌ی بازگشتِ هاب به صفحه‌ی اصلی برمی‌گردیم.
                        navController.navigate(AppRoute.MainStructure) {
                            popUpTo(AppRoute.MainStructure) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onManageCategories = { navController.navigate(AppRoute.Categories) }
                )
            }

            // ویرایش تمام‌صفحه‌ی تراکنش؛ با همان زبان طراحی جریان ثبت
            composable<AppRoute.EditTransaction>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) { backStackEntry ->
                val route = backStackEntry.toRoute<AppRoute.EditTransaction>()

                EditTransactionScreen(
                    transactionId = route.transactionId,
                    onClose = { navController.popBackStack() }
                )
            }

            composable<AppRoute.Categories> {
                CategoriesScreen(
                    onBackClick = { navController.popBackStack() },
                    onOpenEditor = { categoryId, isExpense ->
                        navController.navigate(AppRoute.CategoryEditor(categoryId = categoryId, isExpense = isExpense))
                    }
                )
            }

            // ثبت/ویرایش تمام‌صفحه‌ی دسته‌بندی؛ با همان حرکت و زبان طراحی جریان ثبت تراکنش
            composable<AppRoute.CategoryEditor>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) { backStackEntry ->
                val route = backStackEntry.toRoute<AppRoute.CategoryEditor>()

                CategoryEditorScreen(
                    categoryId = route.categoryId,
                    isExpense = route.isExpense,
                    onClose = { navController.popBackStack() },
                    onFinished = { navController.popBackStack() }
                )
            }

            composable<AppRoute.Limits> {
                BudgetLimitScreen(
                    onBackClick = { navController.popBackStack() },
                    onAddLimitClick = { navController.navigate(AppRoute.AddBudgetLimit) },
                    onEditLimitClick = { limitId ->
                        navController.navigate(AppRoute.EditBudgetLimit(limitId))
                    }
                )
            }

            // جریان تمام‌صفحه‌ی ثبت سقف بودجه (دسته ← مبلغ ← بازه ← مرور)
            composable<AppRoute.AddBudgetLimit>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) {
                AddBudgetLimitScreen(
                    onClose = { navController.popBackStack() },
                    // بعد از ثبت موفق، به فهرست سقف‌ها برمی‌گردیم.
                    onFinished = { navController.popBackStack() },
                    onManageCategories = { navController.navigate(AppRoute.Categories) }
                )
            }

            // ویرایش تمام‌صفحه‌ی سقف بودجه؛ با همان زبان طراحی ویرایش تراکنش
            composable<AppRoute.EditBudgetLimit>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) { backStackEntry ->
                val route = backStackEntry.toRoute<AppRoute.EditBudgetLimit>()

                EditBudgetLimitScreen(
                    limitId = route.limitId,
                    onClose = { navController.popBackStack() }
                )
            }

            composable<AppRoute.Goals> {
                SavingGoalsScreen(
                    onBackClick = { navController.popBackStack() },
                    onAddGoalClick = { navController.navigate(AppRoute.GoalEditor()) },
                    onEditGoalClick = { goalId -> navController.navigate(AppRoute.GoalEditor(goalId)) }
                )
            }

            // ساخت/ویرایش تمام‌صفحه‌ی قلک؛ با همان زبان طراحی جریان ثبت تراکنش
            composable<AppRoute.GoalEditor>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) { backStackEntry ->
                val route = backStackEntry.toRoute<AppRoute.GoalEditor>()

                GoalEditorScreen(
                    goalId = route.goalId,
                    onClose = { navController.popBackStack() },
                    // بعد از ثبت موفق به فهرست قلک‌ها برمی‌گردیم تا قلک تازه دیده شود.
                    onFinished = { navController.popBackStack() }
                )
            }

            composable<AppRoute.Debt> {
                DebtCreditScreen(
                    onBackClick = { navController.popBackStack() },
                    onAddClick = { navController.navigate(AppRoute.AddLoanRecord) },
                    onEditClick = { recordId ->
                        navController.navigate(AppRoute.EditLoanRecord(recordId))
                    }
                )
            }

            // جریان تمام‌صفحه‌ی ثبت بدهی/طلب (مبلغ ← طرف حساب ← نحوه‌ی تسویه ← مرور)
            composable<AppRoute.AddLoanRecord>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) {
                AddDebtCreditScreen(
                    onClose = { navController.popBackStack() },
                    // بعد از ثبت موفق به فهرست بدهی/طلب برمی‌گردیم.
                    onFinished = { navController.popBackStack() }
                )
            }

            // ویرایش تمام‌صفحه‌ی بدهی/طلب؛ با همان زبان طراحی ویرایش تراکنش
            composable<AppRoute.EditLoanRecord>(
                enterTransition = { slideInVertically(tween(340)) { it / 6 } + fadeIn(tween(340)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(300)) }
            ) { backStackEntry ->
                val route = backStackEntry.toRoute<AppRoute.EditLoanRecord>()

                EditDebtCreditScreen(
                    recordId = route.recordId,
                    onClose = { navController.popBackStack() }
                )
            }

            composable<AppRoute.Profile> {
                ProfileScreen(
                    onBack = { navController.popBackStack() },
                    onForgotPassword = { navController.navigate(AppRoute.PasswordReset) }
                )
            }

            // Administrator console: separate from the budget screens, reachable only for admins.
            composable<AppRoute.AdminRoot> {
                AdminFeature.Root(
                    selfUserId = app.container.authSessionStore.userId().orEmpty(),
                    onSignOut = {
                        signOut {
                            navController.navigate(AppRoute.Login()) {
                                popUpTo(AppRoute.AdminRoot) { inclusive = true }
                            }
                        }
                    }
                )
            }

            composable<AppRoute.Devices> {
                DevicesScreen(onBack = { navController.popBackStack() })
            }

            composable<AppRoute.NotificationCalibration> {
                NotificationCalibrationScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable<AppRoute.Register> {
                val leaveRegister: () -> Unit = {
                    registerFromGuestHome = false
                    // Reached from the guest home screen the stack holds only this screen:
                    // go to the sign-in screen instead of leaving the app.
                    if (navController.previousBackStackEntry == null) {
                        navController.navigate(AppRoute.Login()) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        navController.popBackStack()
                    }
                }
                androidx.activity.compose.BackHandler(onBack = leaveRegister)
                RegisterScreen(
                    onRegistered = {
                        registerFromGuestHome = false
                        navController.navigate(AppRoute.Login()) {
                            popUpTo(AppRoute.Register) {
                                inclusive = true
                            }
                        }
                    },
                    onBack = leaveRegister,
                    onGuestChoiceCancel = {
                        if (registerFromGuestHome) {
                            // Opened from the guest home CTA: resume the guest workspace and return
                            // to its home screen. If the guest session cannot be resumed, fall back
                            // to the regular back behaviour.
                            registerFromGuestHome = false
                            authScope.launch {
                                app.container.guestModeManager.startSession()
                                    .onSuccess {
                                        navController.navigate(AppRoute.MainStructure) {
                                            popUpTo(AppRoute.Register) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                    .onFailure { leaveRegister() }
                            }
                        } else {
                            leaveRegister()
                        }
                    }
                )
            }

            // ۴. ساختار اصلی برنامه پس از لاگین موفق
            composable<AppRoute.MainStructure> {
                val appNavController = rememberNavController()
                val appBackStackEntry by appNavController.currentBackStackEntryAsState()
                val appCurrentRoute = appBackStackEntry?.destination?.route

                val context = LocalContext.current
                val isPersian = LocaleHelper.getLanguage(context) == "fa"

                // ===== یادآوری ملایمِ مجوزهای داده‌نشده (Bottom Sheet، نه دیالوگ مسدودکننده) =====
                // فقط مجوزهای «remindable» که هنوز داده نشده‌اند و زمانشان رسیده باعث نمایش شیت می‌شوند؛
                // ولی داخل شیت همهٔ مجوزهای مهم (با وضعیت زنده) دیده می‌شوند تا پیشرفت معنا داشته باشد.
                var showPermissionSheet by remember { mutableStateOf(false) }

                // ===== تور معرفی: فقط یک‌بار و فقط برای کاربری که تازه ثبت‌نام کرده است =====
                LaunchedEffect(Unit) {
                    // مهمان شناسه‌ی حساب ندارد؛ فضای مهمان با یک شناسه‌ی ثابت یک‌بار تور را می‌بیند.
                    val userId = app.container.authSessionStore.userId()
                        ?: if (app.container.guestModeStore.isSessionActive) TourPreferences.GUEST_ID else null
                    if (!TourController.isRunning &&
                        OnboardingPreferences.isCompleted(context) &&
                        TourPreferences.shouldShow(context, userId)
                    ) {
                        TourController.start(userId)
                    }
                }
                // تب مربوط به مرحله‌ی جاری تور
                val tourTabScreen = if (TourController.isRunning) TourController.currentScreen else null
                LaunchedEffect(tourTabScreen) {
                    val target: MainTabRoute? = when (tourTabScreen) {
                        TourScreen.HOME -> MainTabRoute.Home
                        TourScreen.TRANSACTIONS -> MainTabRoute.Transactions
                        TourScreen.ANALYTICS -> MainTabRoute.Analytics
                        TourScreen.SETTINGS -> MainTabRoute.Settings
                        else -> null
                    }
                    if (target != null) {
                        appNavController.navigate(target) {
                            popUpTo(appNavController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
                var reminderItems by remember { mutableStateOf<List<PermissionReminderItem>>(emptyList()) }

                LaunchedEffect(permissionRefreshTrigger) {
                    // مجوزی که کاربر صریحاً گفته «دیگه نشون نده» (و هنوز داده نشده) اصلاً در شیت نمی‌آید.
                    val remindable = onboardingPermissions(Build.VERSION.SDK_INT).filter {
                        it.remindable &&
                                (isPermissionGranted(it) || !PermissionReminderPreferences.isDismissedForever(context, it.key))
                    }
                    reminderItems = remindable.map { perm ->
                        PermissionReminderItem(
                            permission = perm,
                            granted = isPermissionGranted(perm),
                            permanentlyDenied = isPermanentlyDenied(perm)
                        )
                    }

                    if (!showPermissionSheet &&
                        !TourController.isRunning &&
                        OnboardingPreferences.isCompleted(context) &&
                        OnboardingPreferences.isReminderGracePeriodOver(context)
                    ) {
                        val due = reminderItems.filter {
                            !it.granted && PermissionReminderPreferences.shouldRemindNow(context, it.permission.key)
                        }
                        if (due.isNotEmpty()) {
                            // شیت همهٔ مجوزهای هنوز-داده‌نشده را با هم نشان می‌دهد؛ پس زمان‌بندی همه هم‌زمان می‌ماند.
                            reminderItems.filter { !it.granted }.forEach {
                                PermissionReminderPreferences.markShownNow(context, it.permission.key)
                            }
                            showPermissionSheet = true
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {

                    NavHost(
                        navController = appNavController,
                        startDestination = MainTabRoute.Home,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<MainTabRoute.Home> {
                            HomeScreen(
                                allowUpdatePrompt = !showPermissionSheet && !TourController.isRunning &&
                                    OnboardingPreferences.isCompleted(context),
                                onThemeToggle = onThemeToggle,
                                onSeeAllTransactionsClick = {
                                    appNavController.navigate(MainTabRoute.Transactions) {
                                        popUpTo(appNavController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onAddScreenClickDebt = {
                                    navController.navigate(AppRoute.AddScreen(highlightId = "debtcredit"))
                                },
                                onAddScreenClickLimit = {
                                    navController.navigate(AppRoute.AddScreen(highlightId = "limit"))
                                },
                                onAddScreenClickPiggy = {
                                    navController.navigate(AppRoute.AddScreen(highlightId = "piggy"))
                                },
                                onProfileClick = {
                                    navController.navigate(AppRoute.Profile)
                                },
                                onCreateAccountClick = {
                                    // Guest -> account: open the registration screen (it asks what
                                    // happens to the guest data) and end the guest session. The
                                    // navigation goes first so the "no session" redirect below
                                    // already sees the Register route and leaves it alone.
                                    registerFromGuestHome = true
                                    navController.navigate(AppRoute.Register) {
                                        popUpTo(AppRoute.MainStructure) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                    app.container.guestModeManager.endSession()
                                }
                            )
                        }

                        composable<MainTabRoute.Transactions> {
                            TransactionsScreen(
                                onAddTransactionClick = {
                                    navController.navigate(AppRoute.AddTransaction())
                                },
                                onEditTransaction = { transactionId ->
                                    navController.navigate(AppRoute.EditTransaction(transactionId))
                                }
                            )
                        }

                        composable<MainTabRoute.Analytics> {
                            AnalyticsScreen(
                                onAddScreenClick = {
                                    navController.navigate(AppRoute.AddTransaction())
                                }
                            )
                        }

                        composable<MainTabRoute.Settings> {
                            SettingsScreen(
                                onThemeToggle = onThemeToggle,
                                onProfileClick = { navController.navigate(AppRoute.Profile) },
                                onForgotPassword = { navController.navigate(AppRoute.PasswordReset) },
                                onAddScreenClick = {
                                    navController.navigate(AppRoute.AddScreen(highlightId = "category"))
                                },
                                onNotificationCalibrationClick = {
                                    navController.navigate(AppRoute.NotificationCalibration)
                                },
                                onDevicesClick = {
                                    navController.navigate(AppRoute.Devices)
                                },
                                onLoginClick = {
                                    val toLogin = {
                                        navController.navigate(AppRoute.Login()) {
                                            popUpTo(AppRoute.MainStructure) { inclusive = true }
                                        }
                                    }
                                    if (app.container.guestModeStore.isSessionActive) {
                                        // Guest data stays on the device; only the session ends.
                                        app.container.guestModeManager.endSession()
                                        toLogin()
                                    } else {
                                        signOut(toLogin)
                                    }
                                },
                                onAccountDeleted = {
                                    // Session and local data were already wiped by deleteAccount().
                                    navController.navigate(AppRoute.Login()) {
                                        popUpTo(AppRoute.MainStructure) { inclusive = true }
                                    }
                                }
                            )
                        }
                    }

                    // ===== شیت یادآوری مجوز =====
                    if (showPermissionSheet && reminderItems.isNotEmpty()) {
                        PermissionReminderSheet(
                            isPersian = isPersian,
                            items = reminderItems,
                            onAllow = { perm -> requestOrOpenSettings(perm) },
                            onLater = {
                                // «بعداً» (و کشیدن/لمس بیرون/Back): زمان‌بندیِ مجوزهای هنوز-داده‌نشده
                                reminderItems.filter { !it.granted }.forEach {
                                    PermissionReminderPreferences.snooze(context, it.permission.key)
                                }
                                showPermissionSheet = false
                            },
                            onNeverAskAgain = {
                                reminderItems.filter { !it.granted }.forEach {
                                    PermissionReminderPreferences.dismissForever(context, it.permission.key)
                                }
                                showPermissionSheet = false
                            },
                            onAllGranted = { showPermissionSheet = false }
                        )
                    }

                    // ===== یادآوری فعال‌سازی ورود با اثر انگشت (بعد از شیت مجوزها، با زمان‌بندی هوشمند) =====
                    BiometricReminderHost(
                        isPersian = isPersian,
                        blockedByOtherSheet = showPermissionSheet || TourController.isRunning ||
                            app.container.appUpdateManager.state.collectAsState().value.available != null
                    )

                    // ===== Bottom dock: nav bar + add button inside one opaque capsule =====
                    // The side inset equals the screens' content padding (AppDimens.ScreenHorizontal).
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                bottom = ir.hamedan.budgetmanagement.ui.theme.AppDimens.DockBottomMargin,
                                start = ir.hamedan.budgetmanagement.ui.theme.AppDimens.ScreenHorizontal,
                                end = ir.hamedan.budgetmanagement.ui.theme.AppDimens.ScreenHorizontal
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        BottomDock(
                            currentRoute = appCurrentRoute,
                            onItemSelected = { selectedItem ->
                                appNavController.navigate(selectedItem.route) {
                                    popUpTo(appNavController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onAddClick = { navController.navigate(AppRoute.AddScreen()) },
                            addContentDescription = resources.getString(R.string.main_activity_add),
                            isPersian = isPersian
                        )
                    }
                }
            }
        }
    }
}