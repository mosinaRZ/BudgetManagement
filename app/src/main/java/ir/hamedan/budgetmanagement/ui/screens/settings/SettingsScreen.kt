package ir.hamedan.budgetmanagement.ui.screens.settings

import androidx.annotation.StringRes
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.ui.components.AppLogoIcon
import ir.hamedan.budgetmanagement.ui.components.scrollEdgeFade

import ir.hamedan.budgetmanagement.ui.theme.dockClearance

import ir.hamedan.budgetmanagement.ui.theme.topBarClearance

import ir.hamedan.budgetmanagement.ui.theme.AppSpacing


import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import android.app.Activity
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarDefaults
import androidx.compose.material3.SnackbarHostState
import android.content.Intent
import android.net.Uri
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt



import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.rounded.Language
import androidx.compose.foundation.lazy.rememberLazyListState
import ir.hamedan.budgetmanagement.ui.tour.TourController
import ir.hamedan.budgetmanagement.ui.tour.TourTarget
import ir.hamedan.budgetmanagement.ui.tour.tourTarget
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import ir.hamedan.budgetmanagement.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ir.hamedan.budgetmanagement.BudgetApp
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.data.security.RememberedLoginStore
import ir.hamedan.budgetmanagement.data.guest.GuestModeStore
import ir.hamedan.budgetmanagement.ui.screens.guest.GuestDeleteWorkspaceDialog
import ir.hamedan.budgetmanagement.ui.screens.guest.GuestPasscodeDialog
import ir.hamedan.budgetmanagement.data.preferences.NotificationPreferences
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import ir.hamedan.budgetmanagement.data.preferences.SharedPreferences
import ir.hamedan.budgetmanagement.data.security.ScreenSecurity
import ir.hamedan.budgetmanagement.data.preferences.ThemePreferences
import ir.hamedan.budgetmanagement.data.preferences.ThemePreferences.saveThemeMode
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import ir.hamedan.budgetmanagement.platform.biometric.BiometricPromptManager
import ir.hamedan.budgetmanagement.data.export.ExportFormat
import ir.hamedan.budgetmanagement.data.export.ExportManager
import ir.hamedan.budgetmanagement.data.export.ExportPeriod
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.data.notification.NotificationHelper
import ir.hamedan.budgetmanagement.utils.WebLinks
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import ir.hamedan.budgetmanagement.BuildConfig
import ir.hamedan.budgetmanagement.data.local.models.UserEntity
import ir.hamedan.budgetmanagement.data.share.TransactionShareFormatter
import ir.hamedan.budgetmanagement.ui.screens.profile.ProfileCompletion
import kotlinx.coroutines.flow.flowOf

enum class SettingsMenu {
    LANGUAGE, CURRENCY, SECURITY, EXPORT, ABOUT, NOTIFICATION, NONE
}

/** یک مورد قابل‌جستجوی تنظیمات؛ همان متن در ردیف نمایش داده می‌شود تا جستجو و نمایش هرگز ناهماهنگ نشوند. */
internal data class SettingsEntry(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int
) {
    fun title(resources: Resources) = resources.getString(titleRes)
    fun subtitle(resources: Resources) = resources.getString(subtitleRes)
}

internal val ALL_SETTINGS_ITEMS = listOf(
    SettingsEntry("profile", R.string.settings_my_profile, R.string.settings_personal_information_and_account_security),
    SettingsEntry("theme", R.string.settings_app_theme, R.string.settings_switch_between_dark_and_light),
    SettingsEntry("language", R.string.settings_app_language_2, R.string.settings_choose_ui_language_persian_english),
    SettingsEntry("currency", R.string.settings_currency_2, R.string.settings_display_amounts_in_toman_or),
    SettingsEntry("notifications", R.string.settings_notification_settings_2, R.string.settings_control_how_you_receive_app),
    SettingsEntry("categories", R.string.settings_manage_categories, R.string.settings_edit_delete_or_create_transaction),
    SettingsEntry("devices", R.string.settings_account_devices, R.string.settings_manage_devices_connected_to_your),
    SettingsEntry("biometric", R.string.settings_biometric_login, R.string.settings_unlock_the_app_with_your),
    SettingsEntry("screenProtection", R.string.settings_screen_content_protection, R.string.settings_block_screenshots_and_hide_content),
    SettingsEntry("password", R.string.settings_change_password_2, R.string.settings_update_your_sign_in_password),
    SettingsEntry("exportExcel", R.string.settings_excel_export, R.string.settings_an_editable_spreadsheet_of_your),
    SettingsEntry("exportPdf", R.string.settings_pdf_report, R.string.settings_a_readable_report_to_print),
    SettingsEntry("backup", R.string.settings_backup, R.string.settings_an_encrypted_copy_of_all),
    SettingsEntry("website", R.string.settings_official_website, R.string.settings_cidna_ir),
    SettingsEntry("email", R.string.settings_email_support, R.string.settings_cidna_app_gmail_com),
    SettingsEntry("whatsapp", R.string.settings_whatsapp_contact, R.string.settings_chat_with_the_developer),
    SettingsEntry("twitter", R.string.settings_x_twitter, R.string.settings_cidnaapp),
    SettingsEntry("instagram", R.string.settings_instagram, R.string.settings_cidnaapp_2),
    SettingsEntry("privacy", R.string.settings_privacy_policy, R.string.settings_how_your_information_is_handled),
    SettingsEntry("securityPage", R.string.settings_security_encryption, R.string.settings_encryption_and_data_security_details),
    SettingsEntry("terms", R.string.settings_terms_of_service, R.string.settings_terms_for_using_the_app),
    SettingsEntry("licenses", R.string.settings_open_source_licenses, R.string.settings_libraries_used_in_the_app),
    SettingsEntry("logout", R.string.settings_log_out_3, R.string.settings_sign_out_of_this_device),
    SettingsEntry("deleteAccount", R.string.settings_delete_account_3, R.string.settings_permanently_erase_your_account_and)
)

internal val SETTINGS_ENTRY_BY_ID = ALL_SETTINGS_ITEMS.associateBy { it.id }

internal const val SHEET_THEME = "theme"

internal const val SHEET_LANGUAGE = "language"

internal const val SHEET_CURRENCY = "currency"

internal const val SHEET_NOTIFICATIONS = "notifications"

/** فهرست ردیف‌هایی که جستجو نشانشان می‌دهد؛ جفت‌های `(قابل‌نمایش؟, ردیف)`. */
internal fun settingsRows(vararg entries: Pair<Boolean, @Composable () -> Unit>): List<@Composable () -> Unit> =
    entries.filter { it.first }.map { it.second }

internal fun initialsOf(resources: Resources, first: String, last: String, isPersian: Boolean): String {
    val a = first.trim().firstOrNull { it.isLetter() }
    val b = last.trim().firstOrNull { it.isLetter() }
    // نیم‌فاصله مانع چسبیدن دو حرف فارسی به هم می‌شود.
    return listOfNotNull(a, b).joinToString(resources.getString(R.string.profile_text)) { it.uppercase() }
}

internal fun maskedPhone(phone: String, isPersian: Boolean): String {
    if (phone.length < 7) return phone
    val masked = phone.take(4) + " ••• " + phone.takeLast(3)
    // LRM: ارقام و نقطه‌ها در چیدمان راست‌به‌چپ هم به ترتیب درست نمایش داده می‌شوند.
    return "\u200E" + if (isPersian) TransactionShareFormatter.toPersianDigits(masked) else masked
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onCurrencyChanged: (String) -> Unit = {},  // "IRT" یا "IRR"
    onLoginClick: () -> Unit = {},
    onAddScreenClick: () -> Unit = {},
    onThemeToggle: () -> Unit = {},
    onNotificationCalibrationClick: () -> Unit = {},
    onDevicesClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onForgotPassword: () -> Unit = {},
    /** Called after the account was deleted and this device was signed out of it. */
    onAccountDeleted: () -> Unit = {}
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val isPersian = isPersianLocale()

    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var activeSheet by rememberSaveable { mutableStateOf<String?>(null) }

    val app = context.applicationContext as BudgetApp
    // Guest mode has its own passcode and fingerprint, separate from the account's.
    val isGuest = remember(context) { app.container.guestModeStore.isSessionActive }
    val guestStore = remember(context) { app.container.guestModeStore }

    var isBiometricEnabled by remember(context) {
        mutableStateOf(
            if (isGuest) guestStore.isBiometricEnabled() else SharedPreferences.getBiometricEnabled(context)
        )
    }
    // A stale opt-in without a usable Keystore credential must not advertise biometric login.
    LaunchedEffect(isGuest) {
        if (!isGuest && isBiometricEnabled &&
            (!app.container.rememberedLoginStore.hasBiometricCredential() ||
                    !app.container.rememberedLoginStore.canUseStrongBiometric())) {
            isBiometricEnabled = false
            SharedPreferences.setBiometricEnabled(context, false)
        }
    }

    var isScreenProtected by remember(context) { mutableStateOf(ScreenSecurity.isEnabled(context)) }

    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showBiometricPasswordDialog by remember { mutableStateOf(false) }
    var biometricSetupError by remember { mutableStateOf<String?>(null) }
    val rememberedLoginStore = remember(context) { RememberedLoginStore(context) }
    var themeMode by remember(context) { mutableStateOf(ThemePreferences.getThemeMode(context)) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    // به‌روزرسانی مقدار تم در بدو باز شدن شیت
    LaunchedEffect(activeSheet) {
        if (activeSheet == SHEET_THEME) {
            themeMode = ThemePreferences.getThemeMode(context)
        }
    }

    // واحد پولی ذخیره‌شده یا مقدار پیش‌فرض
    var currentCurrencyCode by remember(context) {
        mutableStateOf(CurrencySharedPreferences.getCurrency(context))
    }
    var notifMode by remember { mutableStateOf(NotificationPreferences.getMode(context)) }

    var showExportSheet by remember { mutableStateOf(false) }
    var exportFormat by remember { mutableStateOf<ExportFormat?>(null) } // PDF یا XLSX
    val exportScope = rememberCoroutineScope()
    val settingsSnackbarHostState = remember { SnackbarHostState() }

    // ─── پروفایل برای کارت بالای صفحه (فقط خواندن از دیتابیس محلی؛ درخواست شبکه‌ای نمی‌زند) ───
    val profileUserId = remember(context, isGuest) {
        if (isGuest) GuestModeStore.GUEST_USER_ID else app.container.authSessionStore.userId()
    }
    val profileFlow = remember(profileUserId) {
        profileUserId?.takeIf { it.isNotBlank() }
            ?.let { app.container.profileRepository.observeLocalProfile(it) }
            ?: flowOf<UserEntity?>(null)
    }
    val profile by profileFlow.collectAsState(initial = null)

    val hasBiometricHardware = remember(context) {
        val biometricManager = BiometricManager.from(context)
        val result = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        result != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
                result != BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE
    }

    val systemInDark = isSystemInDarkTheme()
    val effectiveDark = when (themeMode) {
        ThemePreferences.MODE_DARK -> true
        ThemePreferences.MODE_LIGHT -> false
        else -> systemInDark
    }
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

    fun matchesSearch(id: String): Boolean {
        if (searchQuery.isBlank()) return true
        val entry = SETTINGS_ENTRY_BY_ID[id] ?: return false
        val query = normalizeForSearch(searchQuery)
        return normalizeForSearch(entry.title(resources)).contains(query) ||
                normalizeForSearch(entry.subtitle(resources)).contains(query)
    }

    fun visible(id: String): Boolean = matchesSearch(id)

    // آیا هیچ آیتمی با جستجوی فعلی مطابقت دارد؟
    val hasAnyMatch = remember(searchQuery, isPersian) {
        if (searchQuery.isBlank()) true
        else {
            val query = normalizeForSearch(searchQuery)
            ALL_SETTINGS_ITEMS.any { item ->
                normalizeForSearch(item.title(resources)).contains(query) ||
                        normalizeForSearch(item.subtitle(resources)).contains(query)
            }
        }
    }

    val suggestion = remember(searchQuery, isPersian, hasAnyMatch) {
        if (!hasAnyMatch) findSuggestion(resources, searchQuery, isPersian) else null
    }

    fun title(id: String) = SETTINGS_ENTRY_BY_ID.getValue(id).title(resources)
    fun subtitle(id: String) = SETTINGS_ENTRY_BY_ID.getValue(id).subtitle(resources)

    // ─── منطق روشن/خاموش‌کردن اثر انگشت (بدون تغییر نسبت به قبل) ───
    val onBiometricToggle: (Boolean) -> Unit = { targetChecked ->

        val activity = context as? FragmentActivity
        if (isGuest) {
            biometricSetupError = null
            when {
                activity == null -> biometricSetupError = resources.getString(R.string.settings_biometric_authentication_is_unavailable_on)
                !targetChecked -> BiometricPromptManager.showBiometricPrompt(
                    resources,
                    activity = activity,
                    onSuccess = {
                        guestStore.disableBiometric()
                        isBiometricEnabled = false
                    }
                )
                !guestStore.hasPasscode() -> {
                    // Fingerprint needs a passcode to fall back on, so set that first.
                    biometricSetupError = resources.getString(R.string.settings_set_a_guest_passcode_first)
                    showChangePasswordDialog = true
                }
                else -> enrollGuestBiometric(resources, activity, guestStore) { ok, error ->
                    isBiometricEnabled = guestStore.isBiometricEnabled()
                    biometricSetupError = error
                }
            }
        } else if (activity == null) {
            biometricSetupError = resources.getString(R.string.settings_biometric_authentication_is_unavailable_on)
        } else if (!targetChecked) {
            // خاموش کردن فقط پس از احراز هویت انجام می‌شود تا تغییر تنظیم امنیتی بدون تأیید کاربر ممکن نباشد.
            BiometricPromptManager.showBiometricPrompt(
                resources,
                activity = activity,
                onSuccess = {
                    isBiometricEnabled = false
                    SharedPreferences.setBiometricEnabled(context, false)
                    NotificationHelper.send(
                        context = context,
                        notificationType = NotificationType.SETTINGS_CHANGED,
                        type = "SYSTEM",
                        titleFa = "تنظیمات به‌روزرسانی شد",
                        titleEn = "Settings Updated",
                        descFa = "ورود با اثر انگشت غیرفعال شد.",
                        descEn = "Biometric login has been disabled.",
                        tag = "SETTINGS_CHANGED_${System.currentTimeMillis()}"
                    )
                }
            )
        } else {
            // اگر Credential قبلاً ساخته شده باشد فقط تأیید بیومتریک لازم است.
            // در غیر این صورت ابتدا رمز محلی بررسی و سپس Credential در Keystore ساخته می‌شود.
            biometricSetupError = null
            if (rememberedLoginStore.hasBiometricCredential() && rememberedLoginStore.canUseStrongBiometric()) {
                BiometricPromptManager.showBiometricPrompt(
                    resources,
                    activity = activity,
                    onSuccess = {
                        isBiometricEnabled = true
                        SharedPreferences.setBiometricEnabled(context, true)
                        NotificationHelper.send(
                            context = context,
                            notificationType = NotificationType.SETTINGS_CHANGED,
                            type = "SYSTEM",
                            titleFa = "ورود با اثر انگشت فعال شد",
                            titleEn = "Biometric login enabled",
                            descFa = "از این پس می‌توانید بدون وارد کردن رمز عبور وارد شوید.",
                            descEn = "You can now unlock the app without typing your password.",
                            tag = "SETTINGS_CHANGED_${System.currentTimeMillis()}"
                        )
                    }
                )
            } else {
                showBiometricPasswordDialog = true
            }
        }
    }

    // ─── ردیف‌های هر گروه ───
    val prefRows = settingsRows(
        visible("theme") to @Composable {
            SettingsRow(
                title = title("theme"),
                subtitle = subtitle("theme"),
                icon = if (effectiveDark) Icons.Default.DarkMode else Icons.Default.WbSunny,
                accent = SettingsAccent.VIOLET,
                onClick = { activeSheet = SHEET_THEME },
                trailing = { SettingsValueTrailing(if (effectiveDark) (resources.getString(R.string.settings_dark)) else (resources.getString(R.string.settings_light))) }
            )
        },
        visible("language") to @Composable {
            SettingsRow(
                title = title("language"),
                subtitle = subtitle("language"),
                icon = Icons.Default.Language,
                accent = SettingsAccent.SKY,
                onClick = { activeSheet = SHEET_LANGUAGE },
                trailing = { SettingsValueTrailing(resources.getString(R.string.settings_english)) }
            )
        },
        visible("currency") to @Composable {
            SettingsRow(
                title = title("currency"),
                subtitle = subtitle("currency"),
                iconRes = R.drawable.ic_currency,
                accent = SettingsAccent.AMBER,
                onClick = { activeSheet = SHEET_CURRENCY },
                trailing = {
                    SettingsValueTrailing(
                        if (currentCurrencyCode == "IRR") (resources.getString(R.string.xlsx_exporter_rial)) else (resources.getString(R.string.xlsx_exporter_toman))
                    )
                }
            )
        },
        visible("notifications") to @Composable {
            SettingsRow(
                title = title("notifications"),
                subtitle = subtitle("notifications"),
                icon = Icons.Default.Notifications,
                accent = SettingsAccent.ROSE,
                onClick = { activeSheet = SHEET_NOTIFICATIONS },
                trailing = {
                    SettingsValueTrailing(
                        if (notifMode == NotificationPreferences.MODE_IN_APP) (resources.getString(R.string.settings_in_app))
                        else (resources.getString(R.string.settings_app_system))
                    )
                }
            )
        }
    )

    val manageRows = settingsRows(
        visible("categories") to @Composable {
            SettingsRow(
                title = title("categories"),
                subtitle = subtitle("categories"),
                iconRes = R.drawable.ic_category,
                accent = SettingsAccent.TEAL,
                onClick = { onAddScreenClick() },
                trailing = { SettingsChevron() }
            )
        },
        visible("devices") to @Composable {
            SettingsRow(
                title = title("devices"),
                subtitle = subtitle("devices"),
                icon = Icons.Default.Devices,
                accent = SettingsAccent.INDIGO,
                onClick = onDevicesClick,
                trailing = { SettingsChevron() }
            )
        }
    )

    val securityRows = settingsRows(
        (hasBiometricHardware && visible("biometric")) to @Composable {
            SettingsSwitchRow(
                title = title("biometric"),
                subtitle = subtitle("biometric"),
                icon = Icons.Default.Fingerprint,
                accent = SettingsAccent.TEAL,
                checked = isBiometricEnabled,
                onCheckedChange = onBiometricToggle
            )
        },
        visible("screenProtection") to @Composable {
            SettingsSwitchRow(
                title = title("screenProtection"),
                subtitle = subtitle("screenProtection"),
                icon = Icons.Default.VisibilityOff,
                accent = SettingsAccent.INDIGO,
                checked = isScreenProtected,
                onCheckedChange = { target ->
                    isScreenProtected = target
                    ScreenSecurity.setEnabled(context, target)
                }
            )
        },
        visible("password") to @Composable {
            SettingsRow(
                title = if (isGuest) (resources.getString(R.string.login_guest_passcode)) else title("password"),
                subtitle = if (isGuest) (resources.getString(R.string.settings_set_or_change_the_guest)) else subtitle("password"),
                icon = Icons.Default.Password,
                accent = SettingsAccent.AMBER,
                onClick = { showChangePasswordDialog = true },
                trailing = { SettingsChevron() }
            )
        }
    )

    val dataRows = settingsRows(
        visible("exportExcel") to @Composable {
            SettingsRow(
                title = title("exportExcel"),
                subtitle = subtitle("exportExcel"),
                icon = Icons.Default.TableChart,
                accent = SettingsAccent.TEAL,
                onClick = {
                    exportFormat = ExportFormat.XLSX
                    showExportSheet = true
                },
                trailing = { SettingsChevron() }
            )
        },
        visible("exportPdf") to @Composable {
            SettingsRow(
                title = title("exportPdf"),
                subtitle = subtitle("exportPdf"),
                icon = Icons.Default.PictureAsPdf,
                accent = SettingsAccent.ROSE,
                onClick = {
                    exportFormat = ExportFormat.PDF
                    showExportSheet = true
                },
                trailing = { SettingsChevron() }
            )
        },
        // Backup is a guest-only feature: guest data lives only on this phone.
        // An account's data is stored (encrypted) on the server and comes back
        // after sign-in, so signed-in users get no local backup at all.
        (isGuest && visible("backup")) to @Composable {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsGroupLabel(
                    title = title("backup"),
                    subtitle = subtitle("backup")
                )
                LocalBackupButtons(
                    snackbarHostState = settingsSnackbarHostState,
                    isPersian = isPersian
                )
            }
        }
    )

    val supportRows = settingsRows(
        visible("website") to @Composable {
            SettingsRow(
                title = title("website"),
                subtitle = subtitle("website"),
                icon = AppLogoIcon,
                tint = settingsBrandText(),
                onClick = { WebLinks.openSite(context, isPersian, darkTheme) },
                trailing = { SettingsChevron() }
            )
        },
        visible("email") to @Composable {
            SettingsRow(
                title = title("email"),
                subtitle = subtitle("email"),
                iconRes = R.drawable.ic_gmail,
                tint = settingsBrandColor(Color(0xFFC5221F), Color(0xFFFF8A80)),
                onClick = {
                    val email = "cidna.app@gmail.com"
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:$email")
                        setPackage("com.google.android.gm")
                    }
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        val fallbackIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$email")
                        }
                        try {
                            context.startActivity(Intent.createChooser(fallbackIntent, resources.getString(R.string.settings_send_email)))
                        } catch (e2: Exception) {
                            exportScope.launch {
                                settingsSnackbarHostState.showError(
                                    resources.getString(R.string.settings_no_app_found_to_send)
                                )
                            }
                        }
                    }
                },
                trailing = { SettingsChevron() }
            )
        },
        visible("whatsapp") to @Composable {
            SettingsRow(
                title = title("whatsapp"),
                subtitle = subtitle("whatsapp"),
                iconRes = R.drawable.ic_whatsapp,
                tint = settingsBrandColor(Color(0xFF128C7E), Color(0xFF25D366)),
                onClick = { openUrl(context, "https://wa.me/989180500841") },
                trailing = { SettingsChevron() }
            )
        },
        visible("twitter") to @Composable {
            SettingsRow(
                title = title("twitter"),
                subtitle = subtitle("twitter"),
                iconRes = R.drawable.ic_x,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = { openUrl(context, "https://twitter.com/CidnaApp") },
                trailing = { SettingsChevron() }
            )
        },
        visible("instagram") to @Composable {
            SettingsRow(
                title = title("instagram"),
                subtitle = subtitle("instagram"),
                iconRes = R.drawable.ic_instagram,
                tint = settingsBrandColor(Color(0xFFD6005B), Color(0xFFFF6FA5)),
                onClick = { openUrl(context, "https://www.instagram.com/cidnaapp") },
                trailing = { SettingsChevron() }
            )
        }
    )

    // Legal and security pages come from the official website (same text as the store listings),
    // shown in a Custom Tab with the app's light/dark scheme.
    val legalRows = settingsRows(
        visible("privacy") to @Composable {
            SettingsRow(
                title = title("privacy"),
                subtitle = subtitle("privacy"),
                iconRes = R.drawable.ic_legal,
                accent = SettingsAccent.SLATE,
                onClick = { WebLinks.open(context, WebLinks.Page.PRIVACY, isPersian, darkTheme) },
                trailing = { SettingsChevron() }
            )
        },
        visible("securityPage") to @Composable {
            SettingsRow(
                title = title("securityPage"),
                subtitle = subtitle("securityPage"),
                iconRes = R.drawable.ic_legal,
                accent = SettingsAccent.SLATE,
                onClick = { WebLinks.open(context, WebLinks.Page.SECURITY, isPersian, darkTheme) },
                trailing = { SettingsChevron() }
            )
        },
        visible("terms") to @Composable {
            SettingsRow(
                title = title("terms"),
                subtitle = subtitle("terms"),
                iconRes = R.drawable.ic_legal,
                accent = SettingsAccent.SLATE,
                onClick = { WebLinks.open(context, WebLinks.Page.TERMS, isPersian, darkTheme) },
                trailing = { SettingsChevron() }
            )
        },
        visible("licenses") to @Composable {
            SettingsRow(
                title = title("licenses"),
                subtitle = subtitle("licenses"),
                iconRes = R.drawable.ic_legal,
                accent = SettingsAccent.SLATE,
                onClick = { WebLinks.open(context, WebLinks.Page.LICENSES, isPersian, darkTheme) },
                trailing = { SettingsChevron() }
            )
        }
    )

    val dangerRows = settingsRows(
        visible("logout") to @Composable {
            SettingsRow(
                title = if (isGuest) (resources.getString(R.string.settings_leave_guest_mode)) else title("logout"),
                subtitle = if (isGuest) (resources.getString(R.string.settings_return_to_the_sign_in)) else subtitle("logout"),
                icon = Icons.Default.Logout,
                accent = SettingsAccent.DANGER,
                titleColor = MaterialTheme.colorScheme.error,
                onClick = { showLogoutDialog = true }
            )
        },
        visible("deleteAccount") to @Composable {
            SettingsRow(
                title = if (isGuest) (resources.getString(R.string.guest_auth_components_delete_guest_data)) else title("deleteAccount"),
                subtitle = if (isGuest) (resources.getString(R.string.settings_permanently_erase_everything_on_this)) else subtitle("deleteAccount"),
                icon = Icons.Default.DeleteForever,
                accent = SettingsAccent.DANGER,
                titleColor = MaterialTheme.colorScheme.error,
                onClick = { showDeleteAccountDialog = true }
            )
        }
    )

    // ===== تور معرفی: اسکرول خودکار به بخش در حال معرفی (ترتیب آیتم‌ها: پروفایل، شخصی‌سازی، مدیریت، امنیت، داده‌ها) =====
    val settingsListState = rememberLazyListState()
    val tourStepId = if (TourController.isRunning) TourController.currentStep.id else null
    LaunchedEffect(tourStepId) {
        if (tourStepId != null && TourController.currentScreen == ir.hamedan.budgetmanagement.ui.tour.TourScreen.SETTINGS) {
            val index = if (TourController.currentStep.target == TourTarget.SET_EXPORT) 4 else 0
            settingsListState.animateScrollToItem(index)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground()

        LazyColumn(
            state = settingsListState,
            modifier = Modifier.fillMaxSize().scrollEdgeFade().padding(horizontal = AppDimens.ScreenHorizontal),
            contentPadding = PaddingValues(
                top = topBarClearance(),
                bottom = dockClearance()
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Xl)
        ) {

            if (suggestion != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                            .clickable { searchQuery = suggestion }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = null,
                            tint = settingsBrandText(),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = resources.getString(R.string.settings_did_you_mean, suggestion),
                            style = MaterialTheme.typography.bodyMedium,
                            color = settingsBrandText(),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (!hasAnyMatch) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 22.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = settingsBrandText(),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = resources.getString(R.string.settings_no_results_found),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = resources.getString(R.string.settings_nothing_in_settings_matches_try, searchQuery),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        TextButton(onClick = { searchQuery = "" }) {
                            Text(resources.getString(R.string.settings_show_all_settings))
                        }
                    }
                }
            }

            // کارت پروفایل
            if (visible("profile")) {
                item(key = "hero") {
                    val user = profile
                    val displayName = user?.let {
                        it.fullName.ifBlank { "${it.firstName} ${it.lastName}".trim() }
                    }.orEmpty().ifBlank {
                        if (isGuest) (resources.getString(R.string.settings_guest_user))
                        else (resources.getString(R.string.settings_cidna_user))
                    }
                    Box(modifier = Modifier.tourTarget(TourTarget.SET_PROFILE)) {
                        SettingsProfileHero(
                            isPersian = isPersian,
                            isGuest = isGuest,
                            name = displayName,
                            subtitle = if (isGuest) {
                                resources.getString(R.string.settings_your_data_stays_on_this)
                            } else {
                                user?.phoneNumber?.takeIf { it.isNotBlank() }?.let { maskedPhone(it, isPersian) }
                                    ?: subtitle("profile")
                            },
                            initials = user?.let { initialsOf(resources, it.firstName, it.lastName, isPersian) }.orEmpty(),
                            completionPercent = if (isGuest) null else user?.let { ProfileCompletion.of(it).percent },
                            onClick = onProfileClick
                        )
                    }
                }
            }

            if (!isGuest && visible("profile")) {
                item(key = "sync") { SyncStatusSection(isPersian) }
            }

            if (prefRows.isNotEmpty()) {
                item(key = "prefs") {
                    SettingsGroup(
                        rows = prefRows,
                        title = resources.getString(R.string.settings_personalization)
                    )
                }
            }
            if (manageRows.isNotEmpty()) {
                item(key = "manage") {
                    SettingsGroup(
                        rows = manageRows,
                        title = resources.getString(R.string.settings_manage)
                    )
                }
            }
            if (securityRows.isNotEmpty()) {
                item(key = "security") {
                    SettingsGroup(
                        rows = securityRows,
                        title = resources.getString(R.string.settings_security_privacy)
                    )
                }
            }
            if (dataRows.isNotEmpty()) {
                item(key = "data") {
                    SettingsGroup(
                        modifier = Modifier.tourTarget(TourTarget.SET_EXPORT),
                        rows = dataRows,
                        title = resources.getString(R.string.settings_data_reports)
                    )
                }
            }
            if (supportRows.isNotEmpty()) {
                item(key = "support") {
                    SettingsGroup(
                        rows = supportRows,
                        title = resources.getString(R.string.settings_support_contact)
                    )
                }
            }
            if (legalRows.isNotEmpty()) {
                item(key = "legal") {
                    SettingsGroup(
                        rows = legalRows,
                        title = resources.getString(R.string.settings_legal_transparency)
                    )
                }
            }
            if (dangerRows.isNotEmpty()) {
                item(key = "danger") {
                    SettingsGroup(
                        rows = dangerRows,
                        title = resources.getString(R.string.settings_account),
                        danger = true
                    )
                }
            }

            if (searchQuery.isBlank()) {
                item(key = "footer") {
                    SettingsFooter(isPersian = isPersian, versionName = BuildConfig.VERSION_NAME)
                }
            }
        }

        SettingsTopBar(
            isPersian = isPersian,
            searchQuery = searchQuery,
            isSearchExpanded = isSearchExpanded,
            onSearchQueryChange = { searchQuery = it },
            onSearchToggle = {
                isSearchExpanded = !isSearchExpanded
                if (!isSearchExpanded) searchQuery = ""
            }
        )

        if (showLogoutDialog) {
            LogoutConfirmationDialog(
                isPersian = isPersian,
                onDismiss = { showLogoutDialog = false },
                onConfirm = { onLoginClick() }
            )
        }

        if (showDeleteAccountDialog && isGuest) {
            GuestDeleteWorkspaceDialog(
                isPersian = isPersian,
                hasPasscode = guestStore.hasPasscode(),
                onDismiss = { showDeleteAccountDialog = false },
                onSubmit = { passcode ->
                    if (guestStore.hasPasscode() && !guestStore.verifyPasscode(passcode)) {
                        Result.failure<Unit>(IllegalArgumentException("Incorrect guest passcode."))
                    } else {
                        app.container.guestModeManager.deleteWorkspace()
                    }
                },
                onSuccess = {
                    showDeleteAccountDialog = false
                    isBiometricEnabled = false
                    onAccountDeleted()
                }
            )
        }

        if (showDeleteAccountDialog && !isGuest) {
            val authRepository = remember(context) { (context.applicationContext as BudgetApp).container.authRepository }
            DeleteAccountDialog(
                isPersian = isPersian,
                onDismiss = { showDeleteAccountDialog = false },
                onSubmit = { password -> authRepository.deleteAccount(password) },
                onSuccess = {
                    showDeleteAccountDialog = false
                    // The fingerprint credential belonged to the deleted account and was wiped.
                    isBiometricEnabled = false
                    SharedPreferences.setBiometricEnabled(context, false)
                    onAccountDeleted()
                }
            )
        }

        if (showBiometricPasswordDialog) {
            EnableBiometricLoginDialog(
                isPersian = isPersian,
                errorMessage = biometricSetupError,
                onDismiss = {
                    showBiometricPasswordDialog = false
                    biometricSetupError = null
                },
                onConfirm = { currentPassword ->
                    if (!rememberedLoginStore.verifyPassword(currentPassword)) {
                        biometricSetupError = resources.getString(R.string.biometric_reminder_sheet_the_current_password_is_incorrect)
                    } else {
                        val activity = context as? FragmentActivity
                        val cipher = rememberedLoginStore.prepareEncryptionCipher()
                        if (activity == null || cipher == null) {
                            biometricSetupError = resources.getString(R.string.biometric_reminder_sheet_biometric_authentication_is_not_ava)
                        } else {
                            val prompt = BiometricPrompt(
                                activity,
                                ContextCompat.getMainExecutor(context),
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                        result.cryptoObject?.cipher?.let { authenticatedCipher ->
                                            rememberedLoginStore.enrollBiometric(authenticatedCipher)
                                            isBiometricEnabled = rememberedLoginStore.hasBiometricCredential()
                                            SharedPreferences.setBiometricEnabled(context, isBiometricEnabled)
                                            if (isBiometricEnabled) {
                                                showBiometricPasswordDialog = false
                                                biometricSetupError = null
                                                NotificationHelper.send(
                                                    context = context,
                                                    notificationType = NotificationType.SETTINGS_CHANGED,
                                                    type = "SYSTEM",
                                                    titleFa = "ورود با اثر انگشت فعال شد",
                                                    titleEn = "Biometric login enabled",
                                                    descFa = "از این پس می‌توانید بدون وارد کردن رمز عبور وارد شوید.",
                                                    descEn = "You can now unlock the app without typing your password.",
                                                    tag = "SETTINGS_CHANGED_${System.currentTimeMillis()}"
                                                )
                                            } else {
                                                biometricSetupError = resources.getString(R.string.settings_biometric_login_could_not_be)
                                            }
                                        } ?: run {
                                            biometricSetupError = resources.getString(R.string.settings_biometric_authentication_could_not_be)
                                        }
                                    }

                                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                        biometricSetupError = errString.toString().takeIf { it.isNotBlank() }
                                    }
                                }
                            )

                            prompt.authenticate(
                                BiometricPrompt.PromptInfo.Builder()
                                    .setTitle(resources.getString(R.string.biometric_reminder_sheet_enable_biometric_login))
                                    .setSubtitle(resources.getString(R.string.settings_confirm_your_biometric_to_enable))
                                    .setNegativeButtonText(resources.getString(R.string.biometric_reminder_sheet_cancel))
                                    .build(),
                                BiometricPrompt.CryptoObject(cipher)
                            )
                        }
                    }
                }
            )
        }

        if (showChangePasswordDialog && isGuest) {
            GuestPasscodeDialog(
                isPersian = isPersian,
                hasPasscode = guestStore.hasPasscode(),
                onDismiss = { showChangePasswordDialog = false },
                onSubmit = { current, new ->
                    runCatching {
                        if (guestStore.hasPasscode() && !guestStore.verifyPasscode(current)) {
                            error("Incorrect guest passcode.")
                        }
                        guestStore.savePasscode(new)
                    }
                },
                onSuccess = {
                    showChangePasswordDialog = false
                    biometricSetupError = null
                }
            )
        }

        if (showChangePasswordDialog && !isGuest) {
            val authRepository = remember(context) { (context.applicationContext as BudgetApp).container.authRepository }
            ChangePasswordDialog(
                isPersian = isPersian,
                onDismiss = { showChangePasswordDialog = false },
                onSubmit = { currentPassword, newPassword -> authRepository.changePassword(currentPassword, newPassword) },
                onForgotPassword = {
                    showChangePasswordDialog = false
                    onForgotPassword()
                },
                onSuccess = {
                    showChangePasswordDialog = false
                    // The fingerprint credential wrapped the old password and was dropped by the repository.
                    isBiometricEnabled = false
                    SharedPreferences.setBiometricEnabled(context, false)
                    NotificationHelper.send(
                        context = context,
                        notificationType = NotificationType.SETTINGS_CHANGED,
                        type = "SYSTEM",
                        titleFa = "تنظیمات به‌روزرسانی شد",
                        titleEn = "Settings Updated",
                        descFa = "گذرواژه با موفقیت تغییر کرد. برای ورود با اثر انگشت، آن را دوباره فعال کنید.",
                        descEn = "Password changed successfully. Re-enable fingerprint login if you use it.",
                        tag = "SETTINGS_CHANGED_${System.currentTimeMillis()}"
                    )
                }
            )
        }

        // ─── شیت‌های انتخاب ───
        if (activeSheet == SHEET_THEME) {
            SettingsOptionSheet(
                title = resources.getString(R.string.settings_select_app_theme),
                subtitle = resources.getString(R.string.settings_pick_the_look_that_suits),
                icon = Icons.Default.DarkMode,
                accent = SettingsAccent.VIOLET,
                options = listOf(
                    SettingsOption(
                        id = "light",
                        title = resources.getString(R.string.settings_light),
                        description = resources.getString(R.string.settings_best_in_daylight_and_bright),
                        icon = Icons.Default.WbSunny
                    ),
                    SettingsOption(
                        id = "dark",
                        title = resources.getString(R.string.settings_dark),
                        description = resources.getString(R.string.settings_easier_on_the_eyes_at),
                        icon = Icons.Default.NightsStay
                    )
                ),
                selectedId = if (effectiveDark) "dark" else "light",
                onSelect = { id ->
                    val mode = if (id == "light") ThemePreferences.MODE_LIGHT else ThemePreferences.MODE_DARK
                    if (themeMode != mode) {
                        themeMode = mode
                        saveThemeMode(context, mode)
                        onThemeToggle()

                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            ir.hamedan.budgetmanagement.ui.components.updateBalanceWidget(context)
                        }
                    }
                    activeSheet = null
                },
                onDismiss = { activeSheet = null }
            )
        }

        if (activeSheet == SHEET_LANGUAGE) {
            SettingsOptionSheet(
                title = resources.getString(R.string.settings_app_language),
                subtitle = resources.getString(R.string.settings_choose_the_interface_language),
                icon = Icons.Default.Language,
                accent = SettingsAccent.SKY,
                options = listOf(
                    SettingsOption(
                        id = "fa",
                        title = "پارسی (FA)",
                        description = resources.getString(R.string.settings_right_to_left_layout_persian),
                        icon = Icons.Default.Translate
                    ),
                    SettingsOption(
                        id = "en",
                        title = "English (EN)",
                        description = resources.getString(R.string.settings_left_to_right_layout),
                        icon = Icons.Default.Language
                    )
                ),
                selectedId = if (isPersian) "fa" else "en",
                onSelect = { id ->
                    activeSheet = null
                    val toPersian = id == "fa"
                    if (toPersian != isPersian) {
                        LocaleHelper.setLocale(context, if (toPersian) "fa" else "en")
                        ir.hamedan.budgetmanagement.platform.locale.ShortcutsHelper.update(context)
                        (context as? Activity)?.recreate()

                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            ir.hamedan.budgetmanagement.ui.components.updateBalanceWidget(context)
                        }
                    }
                },
                onDismiss = { activeSheet = null }
            )
        }

        if (activeSheet == SHEET_CURRENCY) {
            SettingsOptionSheet(
                title = resources.getString(R.string.settings_currency),
                subtitle = resources.getString(R.string.settings_amounts_across_the_app_use),
                icon = null,
                iconRes = R.drawable.ic_currency,
                accent = SettingsAccent.AMBER,
                options = listOf(
                    SettingsOption(
                        id = "IRT",
                        title = resources.getString(R.string.settings_toman_irt),
                        description = resources.getString(R.string.settings_default_1_toman_10_rials),
                        icon = Icons.Default.Payments
                    ),
                    SettingsOption(
                        id = "IRR",
                        title = resources.getString(R.string.settings_rial_irr),
                        description = resources.getString(R.string.settings_show_amounts_in_rials),
                        icon = Icons.Default.Payments
                    )
                ),
                selectedId = currentCurrencyCode,
                onSelect = { code ->
                    activeSheet = null
                    if (currentCurrencyCode != code) {
                        currentCurrencyCode = code
                        CurrencySharedPreferences.setCurrency(context, code)
                        onCurrencyChanged(code)

                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            ir.hamedan.budgetmanagement.ui.components.updateBalanceWidget(context)
                        }

                        NotificationHelper.send(
                            context = context,
                            notificationType = NotificationType.SETTINGS_CHANGED,
                            type = "SYSTEM",
                            titleFa = "تنظیمات به‌روزرسانی شد",
                            titleEn = "Settings Updated",
                            descFa = "واحد پولی برنامه با موفقیت تغییر کرد.",
                            descEn = "Currency have been updated successfully.",
                            tag = "SETTINGS_CHANGED_${System.currentTimeMillis()}"
                        )
                    }
                },
                onDismiss = { activeSheet = null }
            )
        }

        if (activeSheet == SHEET_NOTIFICATIONS) {
            SettingsOptionSheet(
                title = resources.getString(R.string.settings_notification_settings),
                subtitle = resources.getString(R.string.settings_where_should_notifications_appear),
                icon = Icons.Default.Notifications,
                accent = SettingsAccent.ROSE,
                options = listOf(
                    SettingsOption(
                        id = NotificationPreferences.MODE_IN_APP,
                        title = resources.getString(R.string.settings_in_app_only),
                        description = resources.getString(R.string.settings_notifications_appear_only_inside_the),
                        icon = Icons.Default.PhoneAndroid
                    ),
                    SettingsOption(
                        id = NotificationPreferences.MODE_BOTH,
                        title = resources.getString(R.string.settings_in_app_system),
                        description = resources.getString(R.string.settings_also_shows_alerts_in_your),
                        icon = Icons.Default.NotificationsActive
                    )
                ),
                selectedId = notifMode,
                onSelect = { mode ->
                    // انتخاب دوبارهٔ همان حالت نباید اعلان «تنظیمات به‌روزرسانی شد» بفرستد.
                    if (notifMode != mode) {
                        notifMode = mode
                        NotificationPreferences.setMode(context, mode)
                        NotificationHelper.send(
                            context = context,
                            notificationType = NotificationType.SETTINGS_CHANGED,
                            type = "SYSTEM",
                            titleFa = "تنظیمات به‌روزرسانی شد",
                            titleEn = "Settings Updated",
                            descFa = "نحوه ارسال اعلان برنامه با موفقیت تغییر کرد.",
                            descEn = "Way of sending notification have been updated successfully.",
                            tag = "SETTINGS_CHANGED_${System.currentTimeMillis()}"
                        )
                    }
                },
                onDismiss = { activeSheet = null },
                footer = {
                    // ورود به یک صفحهٔ جدید ← کارت جداگانه با فلش، متفاوت از گزینه‌های بالا
                    Spacer(Modifier.height(4.dp))
                    SettingsNavigationCard(
                        title = resources.getString(R.string.settings_customize_notifications),
                        description = resources.getString(R.string.settings_turn_each_notification_type_on),
                        icon = Icons.Default.Tune,
                        onClick = {
                            activeSheet = null
                            onNotificationCalibrationClick()
                        }
                    )
                }
            )
        }

        if (showExportSheet && exportFormat != null) {
            val isExcel = exportFormat == ExportFormat.XLSX
            SettingsFloatingSheet(onDismiss = { showExportSheet = false }) {
                run {
                    SettingsSheetHeader(
                        title = resources.getString(R.string.settings_select_report_period),
                        subtitle = if (isExcel) title("exportExcel") else title("exportPdf"),
                        icon = if (isExcel) Icons.Default.TableChart else Icons.Default.PictureAsPdf,
                        accent = if (isExcel) SettingsAccent.TEAL else SettingsAccent.ROSE
                    )
                    SettingsGroup(
                        onSheet = true,
                        rows = ExportPeriod.entries.map { period ->
                            @Composable {
                                SettingsRow(
                                    title = resources.getString(period.titleRes),
                                    icon = Icons.Default.CalendarMonth,
                                    accent = SettingsAccent.TEAL,
                                    onClick = {
                                        showExportSheet = false
                                        val selectedFormat = exportFormat
                                        exportScope.launch {
                                            if (selectedFormat == null) return@launch
                                            try {
                                                ExportManager.export(
                                                    context = context,
                                                    format = selectedFormat,
                                                    period = period,
                                                    isPersian = isPersian
                                                )
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                android.util.Log.e("SettingsScreen", "Export failed", e)
                                                settingsSnackbarHostState.showError(
                                                    resources.getString(R.string.settings_creating_the_report_failed_please)
                                                )
                                            }
                                        }
                                    },
                                    trailing = { SettingsChevron() }
                                )
                            }
                        }
                    )
                }
            }
        }

        AppSnackbarHost(
            hostState = settingsSnackbarHostState,
            isPersian = isPersian,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = AppSnackbarDefaults.AboveBottomBar, start = AppDimens.SnackbarHorizontal, end = AppDimens.SnackbarHorizontal)
        )
    }
}
