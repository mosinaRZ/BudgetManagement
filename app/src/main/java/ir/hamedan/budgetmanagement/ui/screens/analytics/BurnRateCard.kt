package ir.hamedan.budgetmanagement.ui.screens.analytics

import ir.hamedan.budgetmanagement.R
import androidx.compose.ui.platform.LocalResources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.utils.DateUtils
import ir.hamedan.budgetmanagement.utils.StringMapper
import java.time.temporal.ChronoUnit
import kotlin.math.abs

@Composable
internal fun MiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ───────────────────────── ۲) نرخ مصرف روزانه و پیش‌بینی ─────────────────────────

@Composable
internal fun BurnRateCard(isPersian: Boolean, f: IndicatorFormat, data: FinancialIndicators) {
    val resources = LocalResources.current
    val b = data.burn
    val noun = periodNoun(resources, data.window.kind, isPersian)
    val primary = MaterialTheme.colorScheme.primary
    val brandText = brandTextColor()

    IndicatorCard {
        CardHeader(
            icon = Icons.Default.Speed,
            title = resources.getString(R.string.financial_indicators_section_daily_burn_rate),
            subtitle = resources.getString(R.string.financial_indicators_section_expenses_days_elapsed)
        )

        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = f.amount(b.dailyBurn),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = resources.getString(R.string.financial_indicators_section_per_day),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        val projected = b.projectedExpense
        if (projected != null) {
            Spacer(Modifier.height(14.dp))
            ProgressTrack(fraction = b.elapsedFraction, color = primary)
            Text(
                text = resources.getString(R.string.financial_indicators_section_day_of, b.elapsedDays, b.totalDays, f.int(b.elapsedDays), f.int(b.totalDays)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(primary.copy(alpha = 0.10f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = resources.getString(R.string.financial_indicators_section_at_this_pace_you_ll, noun),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = f.amount(projected),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = brandText
                )
                b.projectedVsPreviousPercent?.let { p ->
                    val up = p > 0
                    val tone = if (abs(p) < 1.0) IndicatorTone.NEUTRAL else if (up) IndicatorTone.BAD else IndicatorTone.GOOD
                    Text(
                        text = resources.getString(R.string.financial_indicators_section_than_last, f.percent(resources, abs(p)), if (up) "higher" else "lower", noun, if (up) "بیشتر" else "کمتر"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tone.color()
                    )
                }
                if (b.lowConfidence) {
                    Text(
                        text = resources.getString(R.string.financial_indicators_section_early_in_the_period_the),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = IndicatorTone.WARNING.color()
                    )
                }
            }
        } else {
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    data.window.kind == PeriodKind.ALL ->
                        resources.getString(R.string.financial_indicators_section_average_from_your_first_transac, b.totalDays, f.int(b.totalDays))
                    b.elapsedDays == 0 ->
                        resources.getString(R.string.financial_indicators_section_this_period_hasn_t_started)
                    else ->
                        resources.getString(R.string.financial_indicators_section_average_over_days_forecasts_app, b.totalDays, f.int(b.totalDays))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}

// ───────────────────────── ۳) تغییر نسبت به دوره قبل ─────────────────────────

@Composable
internal fun PeriodChangeCard(isPersian: Boolean, f: IndicatorFormat, data: FinancialIndicators) {
    val resources = LocalResources.current
    val c = data.change
    IndicatorCard {
        CardHeader(
            icon = Icons.Default.SwapVert,
            title = resources.getString(R.string.financial_indicators_section_change_vs_previous_period),
            subtitle = when {
                c == null -> null
                c.isLikeForLike -> {
                    val days = (ChronoUnit.DAYS.between(c.previousStart, c.previousEnd) + 1).toInt()
                    resources.getString(R.string.financial_indicators_section_same_first_days_of_the, days, periodNoun(resources, data.window.kind, false), f.int(days), periodNoun(resources, data.window.kind, true))
                }
                else -> resources.getString(R.string.financial_indicators_section_previous, periodNoun(resources, data.window.kind, false), periodNoun(resources, data.window.kind, true))
            }
        )
        Spacer(Modifier.height(14.dp))

        when {
            c == null -> Text(
                text = resources.getString(R.string.financial_indicators_section_choose_a_daily_weekly_or),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            !c.hasPreviousData -> Text(
                text = resources.getString(R.string.financial_indicators_section_no_transactions_in_the_previous),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChangeTile(resources.getString(R.string.balance_widget_income), c.income, f, isPersian, Modifier.weight(1f))
                ChangeTile(resources.getString(R.string.balance_widget_expense), c.expense, f, isPersian, Modifier.weight(1f))
                ChangeTile(resources.getString(R.string.financial_indicators_section_net), c.net, f, isPersian, Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun ChangeTile(label: String, m: ChangeMetric, f: IndicatorFormat, isPersian: Boolean, modifier: Modifier) {
    val resources = LocalResources.current
    val color = m.tone.color()
    val percent = m.percent
    val icon = when {
        percent == null || abs(percent) < 1.0 -> Icons.Default.Remove
        percent > 0 -> Icons.Default.ArrowUpward
        else -> Icons.Default.ArrowDownward
    }
    val text = when {
        percent == null -> when {
            m.current != 0L -> resources.getString(R.string.financial_indicators_section_new)
            else -> "—"
        }
        abs(percent) > 999 -> resources.getString(R.string.financial_indicators_section_text_3, f.percent(resources, 999.0))
        else -> f.percent(resources, abs(percent), if (abs(percent) < 10) 1 else 0)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.09f))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(
            text = f.compact(m.current),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        }
        Text(
            text = (resources.getString(R.string.financial_indicators_section_prev)) + f.compact(m.previous),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

// ───────────────────────── ۴) پایبندی به سقف بودجه ─────────────────────────

internal const val COLLAPSED_LIMITS = 4

@Composable
internal fun BudgetAdherenceCard(isPersian: Boolean, f: IndicatorFormat, budget: BudgetAdherenceIndicator?) {
    val resources = LocalResources.current
    var expanded by rememberSaveable { mutableStateOf(false) }

    IndicatorCard {
        CardHeader(
            icon = Icons.Default.AccountBalanceWallet,
            title = resources.getString(R.string.financial_indicators_section_budget_adherence),
            subtitle = resources.getString(R.string.financial_indicators_section_spent_vs_time_elapsed)
        )
        Spacer(Modifier.height(14.dp))

        if (budget == null) {
            Text(
                text = resources.getString(R.string.financial_indicators_section_no_active_budget_limits_for),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            return@IndicatorCard
        }

        val tone = when {
            budget.percent >= 100.0 -> IndicatorTone.GOOD
            budget.percent >= 60.0 -> IndicatorTone.WARNING
            else -> IndicatorTone.BAD
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = f.percent(resources, budget.percent),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = tone.color()
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resources.getString(R.string.financial_indicators_section_of_limits_respected, budget.respected, budget.total, f.int(budget.respected), f.int(budget.total)),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (budget.atRisk > 0) {
                    Text(
                        text = resources.getString(R.string.financial_indicators_section_at_risk, budget.atRisk, f.int(budget.atRisk)),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = IndicatorTone.WARNING.color()
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        val visible = if (expanded) budget.items else budget.items.take(COLLAPSED_LIMITS)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            visible.forEach { LimitRow(it, f, isPersian) }
        }

        if (budget.items.size > COLLAPSED_LIMITS) {
            Spacer(Modifier.height(4.dp))
            ExpandToggle(expanded, budget.items.size - COLLAPSED_LIMITS, isPersian, f) { expanded = !expanded }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = resources.getString(R.string.financial_indicators_section_the_vertical_line_on_each),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun LimitRow(p: LimitProgress, f: IndicatorFormat, isPersian: Boolean) {
    val resources = LocalResources.current
    val tone = p.status.tone()
    val color = tone.color()
    val fillColor = tone.fillColor()
    val name = StringMapper.getCategoryName(p.categoryTitle, isPersian)
    val statusText = when (p.status) {
        LimitStatus.EXCEEDED -> resources.getString(R.string.financial_indicators_section_exceeded)
        LimitStatus.DANGER -> resources.getString(R.string.financial_indicators_section_at_risk_2)
        LimitStatus.WATCH -> resources.getString(R.string.financial_indicators_section_watch)
        LimitStatus.SAFE -> resources.getString(R.string.financial_indicators_section_on_track)
        LimitStatus.MET -> resources.getString(R.string.financial_indicators_section_met)
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(p.emoji, style = MaterialTheme.typography.titleSmall)
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            StatusChip(statusText, color)
        }
        ProgressTrack(
            fraction = p.usedFraction.toFloat(),
            color = fillColor,
            marker = if (p.isFinished) null else p.elapsedFraction.toFloat()
        )
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (isPersian)
                    "مصرف ${f.percent(resources, p.usedFraction * 100)}" + if (p.isFinished) "" else " · زمان ${f.percent(resources, p.elapsedFraction * 100)}"
                else "Used ${f.percent(resources, p.usedFraction * 100)}" + if (p.isFinished) "" else " · Time ${f.percent(resources, p.elapsedFraction * 100)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${f.compact(p.spent)} / ${f.compact(p.maxLimit)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

// ───────────────────────── ۵) پیشرفت اهداف پس‌انداز ─────────────────────────

internal const val COLLAPSED_GOALS = 3

@Composable
internal fun SavingGoalsCard(isPersian: Boolean, f: IndicatorFormat, goals: SavingGoalsIndicator?) {
    val resources = LocalResources.current
    var expanded by rememberSaveable { mutableStateOf(false) }

    IndicatorCard {
        CardHeader(
            icon = Icons.Default.Flag,
            title = resources.getString(R.string.financial_indicators_section_savings_goals_progress),
            subtitle = resources.getString(R.string.financial_indicators_section_based_on_each_goal_s)
        )
        Spacer(Modifier.height(14.dp))

        if (goals == null) {
            Text(
                text = resources.getString(R.string.financial_indicators_section_no_savings_goals_yet_create),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            return@IndicatorCard
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = f.percent(resources, goals.overallPercent),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = brandTextColor()
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resources.getString(R.string.financial_indicators_section_overall_progress),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = resources.getString(R.string.financial_indicators_section_of_goals_completed, goals.completedCount, goals.goals.size, f.int(goals.completedCount), f.int(goals.goals.size)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        val visible = if (expanded) goals.goals else goals.goals.take(COLLAPSED_GOALS)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            visible.forEach { GoalRow(it, f, isPersian) }
        }

        if (goals.goals.size > COLLAPSED_GOALS) {
            Spacer(Modifier.height(4.dp))
            ExpandToggle(expanded, goals.goals.size - COLLAPSED_GOALS, isPersian, f) { expanded = !expanded }
        }
    }
}

internal fun durationText(months: Int, f: IndicatorFormat): String {
    val years = months / 12
    val rest = months % 12
    return if (f.isPersian) when {
        years == 0 -> "${f.int(months)} ماه"
        rest == 0 -> "${f.int(years)} سال"
        else -> "${f.int(years)} سال و ${f.int(rest)} ماه"
    } else when {
        years == 0 -> "$months mo"
        rest == 0 -> "$years yr"
        else -> "$years yr $rest mo"
    }
}

@Composable
internal fun GoalRow(g: GoalProgress, f: IndicatorFormat, isPersian: Boolean) {
    val resources = LocalResources.current
    val color = if (g.completed) IndicatorTone.GOOD.color() else brandTextColor()
    val fillColor = if (g.completed) IndicatorTone.GOOD.fillColor() else MaterialTheme.colorScheme.primary

    val eta: String = when {
        g.completed -> resources.getString(R.string.financial_indicators_section_goal_reached)
        g.monthlyAmount <= 0L -> {
            resources.getString(R.string.financial_indicators_section_no_monthly_deposit_set_so)
        }
        g.etaMonths == null -> {
            resources.getString(R.string.financial_indicators_section_more_than_100_years_to)
        }
        else -> {
            val date: String? = if (isPersian) {
                g.etaJalali?.let { (y, m) -> "${DateUtils.PERSIAN_MONTH_NAMES[m - 1]} ${f.int(y)}" }
            } else {
                g.etaGregorian?.let { (y, m) -> "${DateUtils.ENGLISH_MONTH_NAMES[m - 1]} $y" }
            }
            val dur = durationText(g.etaMonths, f)
            val suffix = if (date != null) " · $date" else ""
            resources.getString(R.string.financial_indicators_section_in_about, dur, suffix)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(g.icon, style = MaterialTheme.typography.titleSmall)
            Text(
                text = g.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = f.percent(resources, g.percent),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        ProgressTrack(fraction = (g.percent / 100.0).toFloat(), color = fillColor)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = eta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${f.compact(g.currentAmount)} / ${f.compact(g.targetAmount)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
