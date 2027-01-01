package ir.hamedan.budgetmanagement.ui.screens.admin

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.network.AdminApi
import ir.hamedan.budgetmanagement.ui.screens.auth.AuthErrorBanner

/** Everything the admin can see and do for one user. Opens as a bottom sheet from the user list. */
@Composable
internal fun UserDetailSheet(
    state: DetailUiState,
    fallback: AdminApi.AdminUser?,
    isSelf: Boolean,
    busy: Boolean,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onEdit: (AdminApi.AdminUser) -> Unit,
    onUnlock: (AdminApi.AdminUser) -> Unit,
    onRevoke: (AdminApi.AdminUser) -> Unit,
    onDelete: (AdminApi.AdminUser) -> Unit,
    onRestore: (AdminApi.AdminUser) -> Unit,
    onShowAnalytics: (AdminApi.AdminUser) -> Unit
) {
    val resources = LocalResources.current
    val user = state.detail?.user ?: fallback
    AdminBottomSheet(onDismiss = onDismiss) {
        if (user == null) {
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                if (state.error != null) AuthErrorBanner(message = state.error) else CircularProgressIndicator()
            }
            return@AdminBottomSheet
        }

        DetailHeader(user, busy, isPersian)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailStat(if (isPersian) "دستگاه" else "Devices", fmtNumber(user.deviceCount, isPersian), Modifier.weight(1f))
            DetailStat(if (isPersian) "حجم سینک" else "Synced", fmtBytes(user.syncBytes, isPersian), Modifier.weight(1f))
            DetailStat(if (isPersian) "ورود ناموفق" else "Failed logins", fmtNumber(user.failedLoginAttempts, isPersian), Modifier.weight(1f))
        }
        var section by rememberSaveable(user.id) { mutableIntStateOf(0) }
        AdminSegments(
            if (isPersian) listOf("مشخصات", "دستگاه‌ها", "فعالیت") else listOf("Profile", "Devices", "Activity"),
            section
        ) { section = it }

        val devices = state.detail?.devices.orEmpty()
        val events = state.detail?.events.orEmpty()
        val nothing = if (isPersian) "موردی ثبت نشده است." else "Nothing recorded."
        when (section) {
            0 -> DetailInfoCard(user, isPersian)
            1 -> if (devices.isEmpty()) Text(nothing, color = adminMuted()) else devices.forEach { DeviceRow(it, isPersian) }
            else -> if (events.isEmpty()) Text(nothing, color = adminMuted()) else events.take(8).forEach { AdminEventRow(it, isPersian, compact = true) }
        }

        state.error?.let { AuthErrorBanner(message = it) }

        DetailSection(resources.getString(R.string.admin_user_detail_sheet_actions)) {
            if (!user.isDeleted) {
                ActionButton(Icons.Default.Edit, resources.getString(R.string.transactions_edit), enabled = !busy) { onEdit(user) }
            }
            ActionButton(Icons.Default.Insights, resources.getString(R.string.admin_user_detail_sheet_show_in_analytics)) { onShowAnalytics(user) }
            if (user.isLocked && !user.isDeleted) {
                ActionButton(Icons.Default.LockOpen, resources.getString(R.string.admin_user_detail_sheet_unlock_account), enabled = !busy) { onUnlock(user) }
            }
            if (!isSelf && !user.isDeleted) {
                ActionButton(Icons.AutoMirrored.Filled.Logout, resources.getString(R.string.admin_user_detail_sheet_revoke_all_sessions), enabled = !busy) { onRevoke(user) }
            }
            if (user.isDeleted) {
                ActionButton(Icons.Default.Restore, resources.getString(R.string.admin_user_detail_sheet_restore_user), enabled = !busy) { onRestore(user) }
            } else if (!isSelf) {
                ActionButton(Icons.Default.DeleteOutline, resources.getString(R.string.admin_user_detail_sheet_delete_user), enabled = !busy, destructive = true) { onDelete(user) }
            }
            if (isSelf) {
                Text(
                    resources.getString(R.string.admin_user_detail_sheet_this_is_your_own_account),
                    style = MaterialTheme.typography.labelSmall,
                    color = adminMuted()
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DetailHeader(user: AdminApi.AdminUser, busy: Boolean, isPersian: Boolean) {
    val resources = LocalResources.current
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        UserAvatar(user, 80.dp)
        Text(
            user.fullName.ifBlank { resources.getString(R.string.admin_user_detail_sheet_no_name) },
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, maxLines = 2
        )
        Text(
            user.phoneNumber.ifBlank { "—" },
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
            color = adminMuted()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusPill(roleLabel(user.role, isPersian), roleColor(user.role))
            UserStatusPill(user, isPersian)
        }
        if (busy) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun DetailInfoCard(user: AdminApi.AdminUser, isPersian: Boolean) {
    val resources = LocalResources.current
    AdminCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        InfoRow(resources.getString(R.string.admin_user_detail_sheet_phone), user.phoneNumber.ifBlank { "—" }, ltr = true)
        InfoRow(resources.getString(R.string.admin_user_detail_sheet_id), user.id, ltr = true)
        InfoRow(resources.getString(R.string.profile_gender), genderLabel(user.gender, isPersian))
        InfoRow(resources.getString(R.string.admin_user_detail_sheet_birth_date), user.birthDate.ifBlank { "—" })
        InfoRow(resources.getString(R.string.admin_user_detail_sheet_joined), dateTime(user.createdAt, isPersian))
        InfoRow(
            resources.getString(R.string.admin_user_detail_sheet_last_seen),
            if (user.online) (resources.getString(R.string.admin_user_detail_sheet_now)) else relativeTime(user.lastSeenAt, isPersian)
        )
        InfoRow(resources.getString(R.string.devices_app_version), user.appVersion.ifBlank { "—" }, ltr = true)
        InfoRow(
            resources.getString(R.string.admin_analytics_synced_data),
            "${fmtNumber(user.syncRecords, isPersian)} · ${fmtBytes(user.syncBytes, isPersian)}"
        )
        InfoRow(resources.getString(R.string.admin_user_detail_sheet_failed_sign_ins), fmtNumber(user.failedLoginAttempts, isPersian))
        if (user.isDeleted) InfoRow(resources.getString(R.string.admin_user_detail_sheet_deleted_at), dateTime(user.deletedAt, isPersian))
        if (user.isLocked) InfoRow(resources.getString(R.string.admin_user_detail_sheet_locked_until), dateTime(user.lockedUntil, isPersian))
    }
}

@Composable
private fun DetailStat(label: String, value: String, modifier: Modifier) {
    AdminCard(modifier = modifier, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.adminCaption, color = adminMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AdminSectionLabel(title)
        content()
    }
}

@Composable
private fun DeviceRow(device: AdminApi.AdminDevice, isPersian: Boolean) {
    val resources = LocalResources.current
    AdminCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AdminShapes.Item,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(platformIcon(device.platform), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    device.displayName.ifBlank { platformLabel(device.platform, isPersian) },
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOf(device.osVersion, device.appVersion.takeIf { it.isNotBlank() }?.let { "v$it" }, device.lastIp)
                        .filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                    color = adminMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (device.online) {
                StatusPill(resources.getString(R.string.admin_components_online), adminSuccess())
            } else {
                StatusPill(relativeTime(device.lastSeenAt, isPersian), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, ltr: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.adminCaption, color = adminMuted())
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            style = MaterialTheme.typography.adminCaption.copy(textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = AdminShapes.Button,
        border = BorderStroke(1.dp, color.copy(alpha = if (enabled) 0.45f else 0.2f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
    }
}