package ir.hamedan.budgetmanagement.ui.screens.admin

import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.PeopleAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.network.AdminApi
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.ui.components.showError
import ir.hamedan.budgetmanagement.ui.components.showInfo
import ir.hamedan.budgetmanagement.ui.screens.auth.AuthErrorBanner
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class RoleChange(val user: AdminApi.AdminUser, val first: String, val last: String, val role: String)

@Composable
fun AdminUsersScreen(
    snackbarHostState: SnackbarHostState,
    selfUserId: String,
    onForbidden: () -> Unit,
    onShowUserAnalytics: (userId: String, label: String) -> Unit,
    contentPadding: PaddingValues
) {
    val resources = LocalResources.current
    val vm: AdminUsersViewModel = appViewModel()
    val state by vm.state.collectAsState()
    val detail by vm.detail.collectAsState()
    val isPersian = isPersianLocale()
    val scope = rememberCoroutineScope()

    var searchText by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AdminApi.AdminUser?>(null) }
    var confirmDelete by remember { mutableStateOf<AdminApi.AdminUser?>(null) }
    var confirmRevoke by remember { mutableStateOf<AdminApi.AdminUser?>(null) }
    var confirmRole by remember { mutableStateOf<RoleChange?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    var exporting by remember { mutableStateOf(false) }
    val saveCsv = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) scope.launch {
            exporting = true
            val count = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val users = vm.usersForExport()
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(usersCsv(users).toByteArray()) }
                    users.size
                }
            }.getOrNull()
            exporting = false
            if (count == null) snackbarHostState.showError(if (isPersian) "ساخت فایل ناموفق بود." else "Export failed.")
            else snackbarHostState.showInfo(if (isPersian) "${fmtNumber(count, true)} کاربر ذخیره شد." else "$count users saved.")
        }
    }

    val undoLabel = resources.getString(R.string.budget_limit_undo)
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            // One coroutine per message: a new snackbar replaces the old one instead of waiting behind it.
            scope.launch {
                when (event) {
                    is UsersEvent.Info -> snackbarHostState.showInfo(event.message)
                    is UsersEvent.Failure -> snackbarHostState.showError(event.message)
                    is UsersEvent.Undoable -> {
                        val result = snackbarHostState.showInfo(event.message, actionLabel = undoLabel, duration = SnackbarDuration.Long)
                        if (result == SnackbarResult.ActionPerformed) vm.undo(event.undoToken) else vm.forgetUndo(event.undoToken)
                    }
                }
            }
        }
    }
    // Presence changes while the admin watches, so the list quietly refreshes.
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            vm.reload(silent = true)
        }
    }
    LaunchedEffect(state.forbidden) { if (state.forbidden) onForbidden() }

    val q = state.query
    val activeFilters = listOf(q.role, q.status, q.sort.takeIf { it != "newest" }.orEmpty(), q.gender, q.ageGroup).count { it.isNotEmpty() }
    val hasAnyQuery = q.search.isNotEmpty() || q.role.isNotEmpty() || q.status.isNotEmpty() || q.presence.isNotEmpty() || q.gender.isNotEmpty() || q.ageGroup.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchField(
                    value = searchText,
                    isPersian = isPersian,
                    onValueChange = { searchText = it.take(48); vm.onSearchChanged(searchText) },
                    modifier = Modifier.weight(1f)
                )
                AdminFilterButton(activeCount = activeFilters, isPersian = isPersian, size = 56.dp, onClick = { showFilters = true })
            }
        }

        item {
            PresenceBar(
                selected = q.presence,
                total = state.total,
                isPersian = isPersian,
                onSelect = vm::setPresence
            )
        }

        item {
            OutlinedButton(
                onClick = { saveCsv.launch("users.csv") },
                enabled = !exporting && state.users.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = AdminShapes.Button
            ) {
                Text(
                    if (exporting) (if (isPersian) "در حال ساخت فایل…" else "Exporting…")
                    else (if (isPersian) "خروجی CSV از نتایج" else "Export results as CSV")
                )
            }
        }

        state.error?.let { message -> item { AuthErrorBanner(message = message) } }

        if (state.isLoading && state.users.isEmpty()) {
            item { AdminLoading() }
        }

        if (!state.isLoading && state.users.isEmpty() && state.error == null) {
            item {
                AdminEmptyState(
                    icon = Icons.Default.PeopleAlt,
                    text = resources.getString(R.string.admin_users_no_users_match_these_filters),
                    action = {
                        if (hasAnyQuery) {
                            TextButton(onClick = { searchText = ""; vm.clearFilters() }) {
                                Text(resources.getString(R.string.admin_users_clear_filters))
                            }
                        }
                    }
                )
            }
        }

        items(state.users, key = { it.id }) { user ->
            UserCard(
                user = user,
                isSelf = user.id == selfUserId,
                busy = user.id in state.busyIds,
                isPersian = isPersian,
                onClick = { vm.openDetail(user.id) }
            )
            if (user.id == state.users.last().id) {
                LaunchedEffect(state.users.size) { vm.loadMore() }
            }
        }

        if (state.isLoadingMore) {
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
        }
    }

    if (showFilters) {
        FiltersSheet(
            role = q.role, status = q.status, sort = q.sort, isPersian = isPersian,
            onRole = vm::setRole, onStatus = vm::setStatus, onSort = vm::setSort,
            gender = q.gender, ageGroup = q.ageGroup, onGender = vm::setGender, onAgeGroup = vm::setAgeGroup,
            onReset = { searchText = ""; vm.clearFilters() },
            onDismiss = { showFilters = false }
        )
    }

    detail.userId?.let { id ->
        UserDetailSheet(
            state = detail,
            fallback = state.users.firstOrNull { it.id == id },
            isSelf = id == selfUserId,
            busy = id in state.busyIds,
            isPersian = isPersian,
            onDismiss = vm::closeDetail,
            onEdit = { editing = it },
            onUnlock = vm::unlockUser,
            onRevoke = { confirmRevoke = it },
            onDelete = { confirmDelete = it },
            onRestore = vm::restoreUser,
            onShowAnalytics = { user ->
                vm.closeDetail()
                onShowUserAnalytics(user.id, user.displayLabel())
            }
        )
    }

    editing?.let { user ->
        EditUserDialog(
            user = user,
            isSelf = user.id == selfUserId,
            isPersian = isPersian,
            onDismiss = { editing = null },
            onSave = { first, last, role ->
                editing = null
                if (role != user.role) confirmRole = RoleChange(user, first, last, role)
                else vm.saveEdit(user, first, last, role)
            }
        )
    }

    confirmRole?.let { change ->
        val user = change.user
        val name = user.displayLabel()
        AdminConfirmDialog(
            title = resources.getString(R.string.admin_users_change_role),
            message = resources.getString(R.string.admin_users_changes_from_to_and_all, name, roleLabel(user.role, false), roleLabel(change.role, false), roleLabel(user.role, true), roleLabel(change.role, true)),
            confirm = resources.getString(R.string.admin_users_yes_change),
            destructive = change.role == "admin" || user.role == "admin",
            isPersian = isPersian,
            icon = Icons.Default.AdminPanelSettings,
            onConfirm = { confirmRole = null; vm.saveEdit(user, change.first, change.last, change.role) },
            onDismiss = { confirmRole = null }
        )
    }

    confirmDelete?.let { user ->
        val name = user.displayLabel()
        AdminConfirmDialog(
            title = resources.getString(R.string.admin_users_delete_user),
            message = resources.getString(R.string.admin_users_are_you_sure_is_signed, name),
            confirm = resources.getString(R.string.admin_users_yes_delete),
            destructive = true,
            isPersian = isPersian,
            icon = Icons.Default.DeleteOutline,
            onConfirm = { confirmDelete = null; vm.deleteUser(user) },
            onDismiss = { confirmDelete = null }
        )
    }

    confirmRevoke?.let { user ->
        val name = user.displayLabel()
        AdminConfirmDialog(
            title = resources.getString(R.string.admin_users_revoke_all_sessions),
            message = resources.getString(R.string.admin_users_are_you_sure_is_signed_2, name),
            confirm = resources.getString(R.string.admin_users_yes_revoke),
            destructive = true,
            isPersian = isPersian,
            icon = Icons.AutoMirrored.Filled.Logout,
            onConfirm = { confirmRevoke = null; vm.revokeSessions(user) },
            onDismiss = { confirmRevoke = null }
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    isPersian: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        shape = AdminShapes.Field,
        placeholder = {
            Text(
                resources.getString(R.string.admin_users_search_name_phone_or_id),
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = resources.getString(R.string.settings_clear))
                }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            unfocusedContainerColor = adminCardColor(),
            focusedContainerColor = adminCardColor()
        )
    )
}

/** All / online / offline chips with the result count at the end. */
@Composable
private fun PresenceBar(selected: String, total: Long, isPersian: Boolean, onSelect: (String) -> Unit) {
    val resources = LocalResources.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "" to (resources.getString(R.string.notification_calibration_all)),
            "online" to (resources.getString(R.string.admin_components_online)),
            "offline" to (resources.getString(R.string.admin_components_offline))
        ).forEach { (value, label) ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(label) })
        }
        Spacer(Modifier.weight(1f))
        Text(
            "${fmtNumber(total, isPersian)} ${resources.getString(R.string.admin_users_users)}",
            style = MaterialTheme.typography.adminCaption,
            color = adminMuted()
        )
    }
}

@Composable
private fun UserCard(user: AdminApi.AdminUser, isSelf: Boolean, busy: Boolean, isPersian: Boolean, onClick: () -> Unit) {
    val resources = LocalResources.current
    val age = ageOf(user.birthDate)
    val facts = listOfNotNull(
        user.gender.takeIf { it.isNotBlank() }?.let { genderLabel(it, isPersian) },
        age?.let { if (isPersian) "${fmtNumber(it, true)} ساله" else "$it years" },
        if (user.online) resources.getString(R.string.admin_users_active_now) else relativeTime(user.lastSeenAt, isPersian)
    )
    AdminCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().alpha(if (user.isDeleted) 0.6f else 1f),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            UserAvatar(user)
            Column(Modifier.weight(1f)) {
                Text(
                    user.fullName.ifBlank { resources.getString(R.string.admin_user_detail_sheet_no_name) },
                    style = MaterialTheme.typography.adminTitleSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    user.phoneNumber.ifBlank { "—" },
                    style = MaterialTheme.typography.adminCaption.copy(textDirection = TextDirection.Ltr),
                    color = adminMuted(), maxLines = 1
                )
            }
            if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            else UserStatusPill(user, isPersian)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (user.role != "user") StatusPill(roleLabel(user.role, isPersian), roleColor(user.role))
            if (isSelf) StatusPill(resources.getString(R.string.admin_users_you), MaterialTheme.colorScheme.primary)
            Text(
                facts.joinToString(if (isPersian) "، " else ", "),
                style = MaterialTheme.typography.adminCaption, color = adminMuted(),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun ageOf(birthDate: String): Int? = runCatching {
    java.time.Period.between(java.time.LocalDate.parse(birthDate), java.time.LocalDate.now()).years
}.getOrNull()?.takeIf { it in 0..120 }

@Composable
private fun FiltersSheet(
    role: String, status: String, sort: String, isPersian: Boolean,
    onRole: (String) -> Unit, onStatus: (String) -> Unit, onSort: (String) -> Unit,
    gender: String, ageGroup: String, onGender: (String) -> Unit, onAgeGroup: (String) -> Unit,
    onReset: () -> Unit, onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val all = resources.getString(R.string.notification_calibration_all)
    AdminBottomSheet(onDismiss = onDismiss, title = resources.getString(R.string.admin_users_filter_sort)) {
        AdminChipGroup(
            title = resources.getString(R.string.admin_user_dialogs_role),
            options = listOf("" to all) + AllRoles.map { it to roleLabel(it, isPersian) },
            selected = role,
            onSelect = onRole
        )
        AdminChipGroup(
            title = resources.getString(R.string.admin_users_account_status),
            options = listOf(
                "" to all,
                "active" to (resources.getString(R.string.admin_users_active)),
                "locked" to (resources.getString(R.string.admin_users_locked)),
                "deleted" to (resources.getString(R.string.admin_users_deleted))
            ),
            selected = status,
            onSelect = onStatus
        )
        AdminChipGroup(
            title = if (isPersian) "جنسیت" else "Gender",
            options = listOf("" to all) + listOf("male", "female", "prefer_not_to_say", "unknown").map { it to genderName(it, isPersian) },
            selected = gender,
            onSelect = onGender
        )
        AdminChipGroup(
            title = if (isPersian) "رده‌ی سنی" else "Age group",
            options = listOf("" to all) + listOf("under_18", "18_24", "25_34", "35_44", "45_plus", "unknown").map { it to ageName(it, isPersian) },
            selected = ageGroup,
            onSelect = onAgeGroup
        )
        AdminChipGroup(
            title = resources.getString(R.string.admin_users_sort_by),
            options = listOf(
                "newest" to (resources.getString(R.string.admin_users_newest)),
                "oldest" to (resources.getString(R.string.admin_users_oldest)),
                "name" to (resources.getString(R.string.admin_users_name))
            ),
            selected = sort,
            onSelect = onSort
        )
        AdminSheetActions(
            secondary = resources.getString(R.string.analytics_reset),
            onSecondary = onReset,
            primary = resources.getString(R.string.admin_analytics_done),
            onPrimary = onDismiss
        )
    }
}