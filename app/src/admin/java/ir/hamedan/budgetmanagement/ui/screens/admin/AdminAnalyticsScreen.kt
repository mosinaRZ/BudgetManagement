package ir.hamedan.budgetmanagement.ui.screens.admin

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.network.AdminApi
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.ui.screens.auth.AuthErrorBanner
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import kotlinx.coroutines.delay

private val AnalyticsRanges = listOf(7, 30, 90)

@Composable
fun AdminAnalyticsScreen(
    pendingUserFilter: Pair<String, String>?,
    onPendingConsumed: () -> Unit,
    onForbidden: () -> Unit,
    contentPadding: PaddingValues
) {
    val resources = LocalResources.current
    val vm: AdminAnalyticsViewModel = appViewModel()
    val state by vm.state.collectAsState()
    val isPersian = isPersianLocale()
    var showFilters by remember { mutableStateOf(false) }
    var section by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }

    LaunchedEffect(pendingUserFilter) {
        if (pendingUserFilter != null) {
            vm.filterUser(pendingUserFilter.first, pendingUserFilter.second)
            onPendingConsumed()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            vm.reload(silent = true)
        }
    }
    LaunchedEffect(state.forbidden) { if (state.forbidden) onForbidden() }

    val f = state.filters
    val data = state.data

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsRanges.forEach { d ->
                    FilterChip(
                        selected = f.days == d,
                        onClick = { vm.setDays(d) },
                        label = { Text(resources.getString(R.string.admin_analytics_d, d, fmtNumber(d, true))) }
                    )
                }
                Box(Modifier.weight(1f))
                AdminFilterButton(activeCount = f.activeCount, isPersian = isPersian, onClick = { showFilters = true })
            }
        }

        if (f.activeCount > 0) {
            item { ActiveFilters(f, isPersian, vm) }
        }

        state.error?.let { message -> item { AuthErrorBanner(message = message) } }

        if (data == null) {
            if (state.isLoading) item { AdminLoading(vertical = 64.dp) }
        } else {
            item {
                AdminSegments(
                    if (isPersian) listOf("خلاصه", "ورودها", "امنیت", "سینک") else listOf("Summary", "Sign-ins", "Security", "Sync"),
                    section
                ) { section = it }
            }
            if (data.eventsTruncated) {
                item {
                    Text(
                        resources.getString(R.string.admin_analytics_there_are_a_lot_of, fmtNumber(data.eventsConsidered, false), fmtNumber(data.eventsConsidered, true)),
                        style = MaterialTheme.typography.adminCaption,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
            when (section) {
                0 -> {
                    item { RiskCard(data, isPersian) }
                    item { KpiGrid(data, isPersian) }
                }
                1 -> {
                    item { LoginsCard(data, isPersian) }
                    item { RhythmCard(data, isPersian) }
                    item { UsersCard(data, isPersian) }
                }
                2 -> {
                    item { SecurityCard(data, isPersian) }
                    if (data.suspicious.isNotEmpty()) item { SuspiciousCard(data, isPersian) }
                }
                else -> item { SyncCard(data, isPersian, onUserClick = { id, label -> vm.filterUser(id, label) }) }
            }
        }

        if (section == 2) {
        item {
            SectionCard(
                title = resources.getString(R.string.admin_analytics_security_feed),
                subtitle = resources.getString(R.string.admin_analytics_events_in_this_range, fmtNumber(state.eventsTotal, false), fmtNumber(state.eventsTotal, true)),
                icon = Icons.Default.Shield,
                tint = MaterialTheme.colorScheme.error
            ) {
                if (state.events.isEmpty()) {
                    Text(
                        resources.getString(R.string.admin_analytics_no_events_match_these_filters),
                        style = MaterialTheme.typography.adminCaption,
                        color = adminMuted()
                    )
                }
            }
        }
        items(state.events, key = { it.id }) { event ->
            AdminEventRow(event, isPersian, onUserClick = { e -> vm.filterUser(e.userId, e.userLabel.ifBlank { e.userId.takeLast(6) }) })
        }
        if (state.canLoadMoreEvents) {
            item {
                OutlinedButton(
                    onClick = vm::loadMoreEvents,
                    enabled = !state.eventsLoadingMore,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = AdminShapes.Button
                ) {
                    if (state.eventsLoadingMore) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text(resources.getString(R.string.admin_analytics_show_more))
                }
            }
        }
        }
    }

    if (showFilters) {
        AnalyticsFiltersSheet(f, isPersian, vm, onDismiss = { showFilters = false })
    }
}

// ------------------------------------------------------------------ cards

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    AdminCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminIconBadge(icon, tint)
            Column {
                Text(title, style = MaterialTheme.typography.adminTitleSmall, fontWeight = FontWeight.Bold)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = adminMuted())
            }
        }
        content()
    }
}

@Composable
private fun RiskCard(data: AdminApi.Analytics, isPersian: Boolean) {
    val resources = LocalResources.current
    SectionCard(
        title = resources.getString(R.string.admin_analytics_security_posture),
        subtitle = resources.getString(R.string.admin_analytics_based_on_the_last_days, data.days, fmtNumber(data.days, true)),
        icon = Icons.Default.GppMaybe,
        tint = riskColor(data.riskLevel)
    ) {
        RiskGauge(
            score = data.riskScore,
            level = data.riskLevel,
            levelLabel = riskLabel(data.riskLevel, isPersian),
            caption = resources.getString(R.string.admin_analytics_out_of_100, fmtNumber(100, true)),
            isPersian = isPersian
        )
        Text(
            resources.getString(R.string.admin_analytics_the_score_combines_dangerous_events),
            style = MaterialTheme.typography.labelSmall,
            color = adminMuted()
        )
    }
}

private data class KpiSpec(
    val title: String,
    val value: String,
    val icon: ImageVector,
    val tint: Color,
    val spark: List<Float>? = null,
    val caption: String? = null
)

@Composable
private fun KpiGrid(data: AdminApi.Analytics, isPersian: Boolean) {
    val k = data.kpis
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val error = MaterialTheme.colorScheme.error
    val success = adminSuccess()
    val info = adminInfo()
    val violet = adminViolet()
    fun n(value: Long) = fmtNumber(value, isPersian)
    fun word(fa: String, en: String) = if (isPersian) fa else en

    val specs = listOf(
        KpiSpec(
            word("کل کاربران", "Total users"), fmtCompact(k.totalUsers, isPersian), Icons.Default.Group, primary,
            caption = "${n(k.activeUsers)} ${word("فعال", "active")}"
        ),
        KpiSpec(
            word("آنلاین اکنون", "Online now"), n(k.onlineNow), Icons.Default.Sensors, success,
            caption = word("${fmtNumber(data.onlineWindowSec / 60, true)} دقیقه اخیر", "last ${data.onlineWindowSec / 60} min")
        ),
        KpiSpec(
            word("ورود موفق", "Sign-ins"), fmtCompact(k.loginsSuccess, isPersian), Icons.AutoMirrored.Filled.Login, primary,
            spark = data.loginsByDay.map { it.success.toFloat() }
        ),
        KpiSpec(
            word("ورود ناموفق", "Failed sign-ins"), fmtCompact(k.loginsFailed, isPersian), Icons.Default.Block, tertiary,
            spark = data.loginsByDay.map { it.failed.toFloat() }
        ),
        KpiSpec(
            word("رویداد خطرناک", "Dangerous events"), n(k.dangerEvents), Icons.Default.Shield, error,
            caption = word("${n(k.lockedUsers)} حساب قفل", "${n(k.lockedUsers)} locked now")
        ),
        KpiSpec(
            word("کاربر جدید", "New users"), n(k.newUsers), Icons.Default.PersonAdd, info,
            spark = data.signupsByDay.map { it.count.toFloat() }
        ),
        KpiSpec(
            word("رکورد سینک‌شده", "Synced records"), fmtCompact(k.syncRecords, isPersian), Icons.Default.CloudSync, violet,
            spark = data.syncByDay.map { it.records.toFloat() }
        ),
        KpiSpec(
            word("حساب قفل‌شده", "Locked accounts"), n(k.lockedUsers), Icons.Default.Lock, tertiary,
            caption = word("${n(k.lockedEvents)} قفل در بازه", "${n(k.lockedEvents)} lockouts in range")
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        specs.chunked(2).forEach { pair ->
            // Equal height inside a row, whether a tile shows a sparkline or a caption.
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { Kpi(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun Kpi(spec: KpiSpec, modifier: Modifier = Modifier) {
    AdminCard(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminIconBadge(spec.icon, spec.tint, size = 28.dp, iconSize = 16.dp)
            Text(spec.title, style = MaterialTheme.typography.adminCaption, color = adminMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(spec.value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (spec.spark != null && spec.spark.size >= 2) {
            Sparkline(spec.spark, spec.tint, Modifier.fillMaxWidth().height(28.dp))
        } else if (spec.caption != null) {
            Text(spec.caption, style = MaterialTheme.typography.labelSmall, color = adminMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LoginsCard(data: AdminApi.Analytics, isPersian: Boolean) {
    val resources = LocalResources.current
    val total = data.kpis.loginsSuccess + data.kpis.loginsFailed
    val rate = if (total > 0) (data.kpis.loginsSuccess * 100 / total).toInt() else 100
    SectionCard(
        title = resources.getString(R.string.admin_analytics_user_sign_ins),
        subtitle = resources.getString(R.string.admin_analytics_success_rate, fmtPercent(rate, false), fmtPercent(rate, true)),
        icon = Icons.AutoMirrored.Filled.Login
    ) {
        LineAreaChart(
            labels = data.loginsByDay.map { dayLabel(it.day, isPersian) },
            series = listOf(
                LineSeries(resources.getString(R.string.admin_analytics_successful), data.loginsByDay.map { it.success.toFloat() }, MaterialTheme.colorScheme.primary),
                LineSeries(resources.getString(R.string.admin_analytics_failed), data.loginsByDay.map { it.failed.toFloat() }, MaterialTheme.colorScheme.error)
            ),
            isPersian = isPersian
        )
    }
}

@Composable
private fun RhythmCard(data: AdminApi.Analytics, isPersian: Boolean) {
    val resources = LocalResources.current
    SectionCard(
        title = resources.getString(R.string.admin_analytics_peak_sign_in_hours),
        subtitle = resources.getString(R.string.admin_analytics_weekday_hour_your_device_time),
        icon = Icons.Default.Sensors,
        tint = adminInfo()
    ) {
        HeatmapGrid(data.heatmap, isPersian, unitLabel = resources.getString(R.string.admin_analytics_sign_ins))
    }
}

@Composable
private fun SecurityCard(data: AdminApi.Analytics, isPersian: Boolean) {
    val resources = LocalResources.current
    SectionCard(
        title = resources.getString(R.string.admin_analytics_dangerous_actions_events),
        subtitle = resources.getString(R.string.admin_analytics_daily_breakdown_by_severity),
        icon = Icons.Default.Shield,
        tint = MaterialTheme.colorScheme.error
    ) {
        StackedBarChart(
            labels = data.severityByDay.map { dayLabel(it.day, isPersian) },
            stacks = data.severityByDay.map { listOf(it.info.toFloat(), it.warning.toFloat(), it.danger.toFloat()) },
            names = listOf("info", "warning", "danger").map { severityLabel(it, isPersian) },
            colors = listOf("info", "warning", "danger").map { severityColor(it) },
            isPersian = isPersian
        )
        if (data.eventTypes.isNotEmpty()) {
            AdminSectionLabel(resources.getString(R.string.admin_analytics_most_frequent_events))
            HorizontalBars(
                items = data.eventTypes.take(6).map { eventLabel(it.key, isPersian) to it.count },
                colors = chartPalette(),
                isPersian = isPersian
            )
        }
    }
}

@Composable
private fun SuspiciousCard(data: AdminApi.Analytics, isPersian: Boolean) {
    val resources = LocalResources.current
    SectionCard(
        title = resources.getString(R.string.admin_analytics_suspicious_sources),
        subtitle = resources.getString(R.string.admin_analytics_most_failed_sign_ins_by),
        icon = Icons.Default.Public,
        tint = MaterialTheme.colorScheme.tertiary
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            data.suspicious.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        s.ip,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusPill(
                        resources.getString(R.string.admin_analytics_accounts, s.accounts, fmtNumber(s.accounts, true)),
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusPill(
                        resources.getString(R.string.admin_analytics_failed_2, s.failed, fmtNumber(s.failed, true)),
                        MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun UsersCard(data: AdminApi.Analytics, isPersian: Boolean) {
    val resources = LocalResources.current
    val palette = chartPalette()
    SectionCard(
        title = resources.getString(R.string.admin_analytics_users_devices),
        subtitle = resources.getString(R.string.admin_analytics_role_platform_and_app_version),
        icon = Icons.Default.Group,
        tint = adminViolet()
    ) {
        AdminSectionLabel(resources.getString(R.string.admin_analytics_roles))
        DonutWithLegend(
            slices = data.roles.mapIndexed { i, b -> DonutSlice(roleLabel(b.key, isPersian), b.count.toFloat(), palette[i % palette.size]) },
            centerTitle = fmtCompact(data.kpis.activeUsers, isPersian),
            centerSubtitle = resources.getString(R.string.admin_analytics_active),
            isPersian = isPersian
        )
        if (data.platforms.isNotEmpty()) {
            AdminSectionLabel(resources.getString(R.string.admin_analytics_device_platforms))
            DonutWithLegend(
                slices = data.platforms.mapIndexed { i, b -> DonutSlice(platformLabel(b.key, isPersian), b.count.toFloat(), palette[(i + 2) % palette.size]) },
                centerTitle = fmtCompact(data.platforms.sumOf { it.count }, isPersian),
                centerSubtitle = resources.getString(R.string.admin_analytics_devices),
                isPersian = isPersian
            )
        }
        if (data.appVersions.isNotEmpty()) {
            AdminSectionLabel(resources.getString(R.string.admin_analytics_app_versions))
            HorizontalBars(
                items = data.appVersions.map { (if (it.key == "unknown") platformLabel("unknown", isPersian) else "v${it.key}") to it.count },
                colors = palette,
                isPersian = isPersian
            )
        }
        AdminSectionLabel(resources.getString(R.string.admin_analytics_daily_sign_ups))
        LineAreaChart(
            labels = data.signupsByDay.map { dayLabel(it.day, isPersian) },
            series = listOf(LineSeries(resources.getString(R.string.admin_analytics_sign_ups), data.signupsByDay.map { it.count.toFloat() }, adminInfo())),
            isPersian = isPersian,
            height = 150.dp
        )
    }
}

@Composable
private fun SyncCard(data: AdminApi.Analytics, isPersian: Boolean, onUserClick: (String, String) -> Unit) {
    val resources = LocalResources.current
    SectionCard(
        title = resources.getString(R.string.admin_analytics_synced_data),
        subtitle = "${fmtNumber(data.kpis.syncRecords, isPersian)} ${resources.getString(R.string.admin_analytics_records)} · " +
                "${fmtBytes(data.kpis.syncBytes, isPersian)} ${resources.getString(R.string.admin_analytics_encrypted)}",
        icon = Icons.Default.CloudSync,
        tint = adminViolet()
    ) {
        LineAreaChart(
            labels = data.syncByDay.map { dayLabel(it.day, isPersian) },
            series = listOf(LineSeries(resources.getString(R.string.admin_analytics_records_2), data.syncByDay.map { it.records.toFloat() }, adminViolet())),
            isPersian = isPersian,
            height = 160.dp
        )
        if (data.syncByEntity.isNotEmpty()) {
            AdminSectionLabel(resources.getString(R.string.admin_analytics_by_data_type))
            HorizontalBars(
                items = data.syncByEntity.take(7).map { entityLabel(it.key, isPersian) to it.count },
                colors = chartPalette(),
                isPersian = isPersian
            )
        }
        if (data.topSyncUsers.isNotEmpty()) {
            AdminSectionLabel(resources.getString(R.string.admin_analytics_heaviest_syncers))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                data.topSyncUsers.forEach { u ->
                    val label = u.label.ifBlank { u.userId.takeLast(6) }
                    Row(
                        Modifier.fillMaxWidth().clickable { onUserClick(u.userId, label) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${fmtCompact(u.records, isPersian)} · ${fmtBytes(u.bytes, isPersian)}",
                            style = MaterialTheme.typography.adminCaption,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = AdminAlpha.Strong)
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ filters

@Composable
private fun RemovableChip(label: String, onRemove: () -> Unit) {
    FilterChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp)) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveFilters(f: AnalyticsFilters, isPersian: Boolean, vm: AdminAnalyticsViewModel) {
    val resources = LocalResources.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (f.userId.isNotEmpty()) RemovableChip(f.userLabel.ifBlank { f.userId.takeLast(6) }, vm::clearUser)
        if (f.severity.isNotEmpty()) RemovableChip(severityLabel(f.severity, isPersian)) { vm.setSeverity("") }
        if (f.platform.isNotEmpty()) RemovableChip(platformLabel(f.platform, isPersian)) { vm.setPlatform("") }
        if (f.types.isNotEmpty()) {
            RemovableChip(
                resources.getString(R.string.admin_analytics_event_types, f.types.size, fmtNumber(f.types.size, true))
            ) { vm.setTypes(emptySet()) }
        }
    }
}

@Composable
private fun AnalyticsFiltersSheet(f: AnalyticsFilters, isPersian: Boolean, vm: AdminAnalyticsViewModel, onDismiss: () -> Unit) {
    val resources = LocalResources.current
    AdminBottomSheet(onDismiss = onDismiss, title = resources.getString(R.string.admin_analytics_filter_data)) {
        AdminChipGroup(
            title = resources.getString(R.string.admin_analytics_severity),
            options = listOf("", "info", "warning", "danger").map { it to severityLabel(it, isPersian) },
            selected = f.severity,
            onSelect = vm::setSeverity
        )
        AdminChipGroup(
            title = resources.getString(R.string.admin_analytics_device_platform),
            options = listOf("" to (resources.getString(R.string.notification_calibration_all)), "android" to "Android", "ios" to "iOS"),
            selected = f.platform,
            onSelect = vm::setPlatform
        )
        AdminMultiChipGroup(
            title = resources.getString(R.string.admin_analytics_event_type),
            options = AllEventTypes.map { it to eventLabel(it, isPersian) },
            selected = f.types,
            onToggle = { type -> vm.setTypes(if (type in f.types) f.types - type else f.types + type) }
        )
        AdminSheetActions(
            secondary = resources.getString(R.string.analytics_reset),
            onSecondary = vm::clearFilters,
            primary = resources.getString(R.string.admin_analytics_done),
            onPrimary = onDismiss
        )
    }
}