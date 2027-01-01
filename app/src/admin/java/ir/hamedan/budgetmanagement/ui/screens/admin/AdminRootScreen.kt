package ir.hamedan.budgetmanagement.ui.screens.admin

import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.ui.theme.AppDimens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarDefaults
import ir.hamedan.budgetmanagement.ui.components.AppSnackbarHost
import ir.hamedan.budgetmanagement.ui.components.AuroraBackground
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale

/** Header row: 16dp + 44dp button + 16dp, below the status bar. */
private val HeaderHeight = 76.dp

/** Floating capsule navigation: 16dp gap + 58dp capsule + breathing room, above the navigation bar. */
private val NavSpace = 90.dp

private const val TAB_USERS = 0
private const val TAB_ANALYTICS = 1
private const val TAB_HOME = 2

/**
 * The administrator's own app: reached straight after sign-in when the account's role is admin and
 * completely separate from the regular budget screens (no tabs, sync UI or budget data here).
 */
@Composable
fun AdminRootScreen(
    selfUserId: String,
    onSignOut: () -> Unit
) {
    val resources = LocalResources.current
    val isPersian = isPersianLocale()
    var tab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var pendingUserFilter by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSignOut by remember { mutableStateOf(false) }
    var accessLost by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // The screens scroll underneath the floating header and navigation capsule and pad themselves
    // by these amounts. System-bar heights are included so tall status bars never cover content.
    val contentPadding = PaddingValues(
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + HeaderHeight,
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + NavSpace
    )

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            AuroraBackground()

            when (tab) {
                TAB_HOME -> AdminDashboardScreen(
                    onForbidden = { accessLost = true },
                    onOpenUsers = { tab = TAB_USERS },
                    onOpenSecurity = { tab = TAB_ANALYTICS },
                    contentPadding = contentPadding
                )
                TAB_USERS -> AdminUsersScreen(
                    snackbarHostState = snackbarHostState,
                    selfUserId = selfUserId,
                    onForbidden = { accessLost = true },
                    onShowUserAnalytics = { id, label ->
                        pendingUserFilter = id to label
                        tab = TAB_ANALYTICS
                    },
                    contentPadding = contentPadding
                )
                else -> AdminAnalyticsScreen(
                    pendingUserFilter = pendingUserFilter,
                    onPendingConsumed = { pendingUserFilter = null },
                    onForbidden = { accessLost = true },
                    contentPadding = contentPadding
                )
            }

            AdminHeader(
                title = resources.getString(R.string.admin_root_cidna_admin),
                subtitle = if (tab == TAB_HOME) {
                    if (isPersian) "نمای کلی" else "Overview"
                } else if (tab == TAB_USERS) {
                    resources.getString(R.string.admin_root_user_management)
                } else {
                    resources.getString(R.string.admin_root_analytics_security)
                },
                signOutDescription = resources.getString(R.string.admin_root_sign_out),
                onSignOut = { showSignOut = true },
                modifier = Modifier.align(Alignment.TopCenter)
            )

            AppSnackbarHost(
                hostState = snackbarHostState,
                isPersian = isPersian,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = AppDimens.SnackbarHorizontal, end = AppDimens.SnackbarHorizontal, bottom = AppSnackbarDefaults.AboveBottomBar)
            )

            AdminNavBar(
                selectedTab = tab,
                isPersian = isPersian,
                onSelect = { tab = it },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
            )
        }
    }

    if (showSignOut) {
        AdminConfirmDialog(
            title = resources.getString(R.string.admin_root_sign_out_of_the_admin),
            message = resources.getString(R.string.admin_root_are_you_sure_you_ll),
            confirm = resources.getString(R.string.admin_root_sign_out),
            destructive = false,
            isPersian = isPersian,
            icon = Icons.AutoMirrored.Filled.Logout,
            onConfirm = { showSignOut = false; onSignOut() },
            onDismiss = { showSignOut = false }
        )
    }

    if (accessLost) {
        AdminDialog(
            onDismiss = {},
            dismissible = false,
            title = resources.getString(R.string.admin_root_admin_access_is_no_longer),
            icon = Icons.Default.Lock,
            iconTint = MaterialTheme.colorScheme.error,
            actions = {
                DialogConfirmButton(
                    text = resources.getString(R.string.admin_root_sign_out),
                    onClick = { accessLost = false; onSignOut() },
                    icon = Icons.AutoMirrored.Filled.Logout
                )
            }
        ) {
            Text(
                text = resources.getString(R.string.admin_root_this_account_s_role_changed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Same title treatment as the main app's sub-screens (round 44dp controls, bold title, muted subtitle). */
@Composable
private fun AdminHeader(
    title: String,
    subtitle: String,
    signOutDescription: String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AdminIconBadge(Icons.Default.AdminPanelSettings, MaterialTheme.colorScheme.primary, size = 44.dp, iconSize = 24.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(text = subtitle, style = MaterialTheme.typography.adminCaption, color = adminMuted())
        }
        IconButton(
            onClick = onSignOut,
            modifier = Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f), CircleShape)
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = signOutDescription, tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Floating capsule navigation, same language as the main app's bottom bar. */
@Composable
private fun AdminNavBar(
    selectedTab: Int,
    isPersian: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = adminCardBorder(alpha = 0.12f),
        shadowElevation = 8.dp
    ) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NavTab(Icons.Default.Dashboard, if (isPersian) "داشبورد" else "Dashboard", selectedTab == TAB_HOME) { onSelect(TAB_HOME) }
            NavTab(Icons.Default.People, resources.getString(R.string.admin_root_users), selectedTab == TAB_USERS) { onSelect(TAB_USERS) }
            NavTab(Icons.Default.Insights, resources.getString(R.string.admin_root_analytics), selectedTab == TAB_ANALYTICS) { onSelect(TAB_ANALYTICS) }
        }
    }
}

@Composable
private fun NavTab(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val container by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
        label = "tabBg"
    )
    val content by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else adminMuted(),
        label = "tabFg"
    )
    Row(
        Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = content)
    }
}