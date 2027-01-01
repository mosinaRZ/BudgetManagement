package ir.hamedan.budgetmanagement.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.hamedan.budgetmanagement.data.network.AdminApi
import ir.hamedan.budgetmanagement.di.appViewModel
import ir.hamedan.budgetmanagement.ui.screens.auth.AuthErrorBanner
import ir.hamedan.budgetmanagement.ui.theme.isPersianLocale
import kotlinx.coroutines.delay

/** The console's front page: who the users are, how active they are and what needs attention. */
@Composable
fun AdminDashboardScreen(
    onForbidden: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenSecurity: () -> Unit,
    contentPadding: PaddingValues
) {
    val vm: AdminAnalyticsViewModel = appViewModel()
    val state by vm.state.collectAsState()
    val fa = isPersianLocale()
    fun t(p: String, e: String) = if (fa) p else e

    LaunchedEffect(Unit) {
        while (true) {
            vm.reload(silent = vm.state.value.data != null)
            delay(60_000)
        }
    }
    LaunchedEffect(state.forbidden) { if (state.forbidden) onForbidden() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        state.error?.let { item { AuthErrorBanner(message = it) } }
        val data = state.data
        if (data == null) {
            if (state.isLoading) item { AdminLoading(vertical = 64.dp) }
            else item { TextButton(onClick = { vm.reload() }) { Text(t("تلاش دوباره", "Retry")) } }
            return@LazyColumn
        }
        val k = data.kpis

        item { Hero(data, fa) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(t("فعال امروز", "Active today"), fmtCompact(data.activeDay, fa), Modifier.weight(1f))
                Stat(t("۷ روز", "7 days"), fmtCompact(data.activeWeek, fa), Modifier.weight(1f))
                Stat(t("۳۰ روز", "30 days"), fmtCompact(data.activeMonth, fa), Modifier.weight(1f))
            }
        }
        item {
            Panel(t("نیازمند توجه", "Needs attention")) {
                Attention(t("حساب قفل‌شده", "Locked accounts"), k.lockedUsers, fa, onOpenUsers)
                Attention(t("رویداد خطرناک", "Dangerous events"), k.dangerEvents, fa, onOpenSecurity)
                Attention(t("ورود ناموفق", "Failed sign-ins"), k.loginsFailed, fa, onOpenSecurity)
            }
        }
        item {
            Panel(t("جنسیت کاربران", "Gender")) {
                if (data.genders.isEmpty()) NeedsServer(fa)
                else {
                    val colors = chartPalette()
                    DonutWithLegend(
                        slices = data.genders.mapIndexed { i, b ->
                            DonutSlice(genderName(b.key, fa), b.count.toFloat(), colors[i % colors.size])
                        },
                        centerTitle = fmtCompact(k.activeUsers, fa),
                        centerSubtitle = t("کاربر", "users"),
                        isPersian = fa
                    )
                }
            }
        }
        item {
            Panel(t("رده‌ی سنی", "Age groups")) {
                if (data.ageGroups.isEmpty()) NeedsServer(fa)
                else {
                    val total = data.ageGroups.sumOf { it.count }.coerceAtLeast(1L)
                    HorizontalBars(
                        items = data.ageGroups.map { ageName(it.key, fa) to it.count },
                        colors = chartPalette(),
                        isPersian = fa,
                        valueText = { "${fmtNumber(it, fa)} (${fmtPercent((it * 100 / total).toInt(), fa)})" }
                    )
                }
            }
        }
        item {
            Panel(t("نسخه‌های نصب‌شده (دستگاه‌ها)", "App versions (devices)")) {
                HorizontalBars(data.appVersions.map { it.key to it.count }, chartPalette(), fa)
            }
        }
    }
}

@Composable
private fun Hero(data: AdminApi.Analytics, fa: Boolean) {
    val colors = MaterialTheme.colorScheme
    val on = colors.onPrimaryContainer
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(colors.primaryContainer, colors.primaryContainer.copy(alpha = 0.5f))))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(if (fa) "کل کاربران" else "Total users", style = MaterialTheme.typography.bodyMedium, color = on)
        Text(fmtNumber(data.kpis.totalUsers, fa), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = on)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val online = fmtNumber(data.kpis.onlineNow, fa)
            val fresh = fmtNumber(data.kpis.newUsers, fa)
            val days = fmtNumber(data.days, fa)
            Text(if (fa) "$online آنلاین" else "$online online", color = on, style = MaterialTheme.typography.labelLarge)
            Text(if (fa) "$fresh عضو جدید در $days روز" else "$fresh new in $days days", color = on, style = MaterialTheme.typography.labelLarge)
        }
        if (data.signupsByDay.size >= 2) {
            Sparkline(data.signupsByDay.map { it.count.toFloat() }, colors.primary, Modifier.fillMaxWidth().height(48.dp))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    AdminCard(modifier = modifier, contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.adminCaption, color = adminMuted(), maxLines = 1)
    }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    AdminCard(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.adminTitleSmall, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun Attention(label: String, count: Long, fa: Boolean, onClick: () -> Unit) {
    val color: Color = if (count > 0) MaterialTheme.colorScheme.error else adminSuccess()
    Row(
        Modifier.fillMaxWidth().clip(AdminShapes.Item).clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        StatusPill(fmtNumber(count, fa), color)
    }
}

@Composable
private fun NeedsServer(fa: Boolean) = Text(
    if (fa) "برای این آمار، سرور را به‌روز کنید." else "Update the server to see these figures.",
    style = MaterialTheme.typography.adminCaption,
    color = adminMuted()
)

internal fun genderName(key: String, fa: Boolean) = when (key) {
    "male" -> if (fa) "مرد" else "Male"
    "female" -> if (fa) "زن" else "Female"
    "prefer_not_to_say" -> if (fa) "ترجیح داده نگوید" else "Prefer not to say"
    else -> if (fa) "ثبت‌نشده" else "Not set"
}

internal fun ageName(key: String, fa: Boolean): String {
    val (p, e) = when (key) {
        "under_18" -> "زیر ۱۸" to "Under 18"
        "18_24" -> "۱۸ تا ۲۴" to "18–24"
        "25_34" -> "۲۵ تا ۳۴" to "25–34"
        "35_44" -> "۳۵ تا ۴۴" to "35–44"
        "45_plus" -> "۴۵ به بالا" to "45+"
        else -> "ثبت‌نشده" to "Not set"
    }
    return if (fa) p else e
}
