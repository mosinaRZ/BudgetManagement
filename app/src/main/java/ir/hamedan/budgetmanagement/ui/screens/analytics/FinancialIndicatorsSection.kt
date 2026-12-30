package ir.hamedan.budgetmanagement.ui.screens.analytics

import ir.hamedan.budgetmanagement.R
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.hamedan.budgetmanagement.data.money.MoneyContract
import ir.hamedan.budgetmanagement.utils.DateUtils
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

// ───────────────────────── پالت معنایی و کنتراست ─────────────────────────
//
// هر رنگ معنایی دو نقش جدا دارد، چون یک رنگِ ثابت نمی‌تواند هر دو را در هر دو تم خوب انجام دهد:
//  • «متن» (متن، درصد، چیپ، آیکون): در تم روشن تیره و در تم تیره روشن می‌شود تا نسبت کنتراست
//    (WCAG) روی کارت حداقل ۴٫۵:۱ بماند (چیپ‌ها هم روی زمینه‌ی ۱۴٪ رنگیِ خودشان).
//  • «پر» (نوار پیشرفت، گیج، نقطه‌ی راهنما): رنگِ سیر و زنده‌تر که روی کارت حداقل ۳:۱ دارد.
// نسبت‌های اندازه‌گیری‌شده: متن روشن ≥ ۴٫۵ روی کارت و ≥ ۴٫۵ روی چیپ؛ متن تیره ≥ ۵٫۰؛ پر ≥ ۴٫۲.

@Immutable
internal class IndicatorPalette(
    val goodText: Color,
    val warningText: Color,
    val badText: Color,
    val primaryText: Color,
    val goodFill: Color,
    val warningFill: Color,
    val badFill: Color
)

internal val LightIndicatorPalette = IndicatorPalette(
    goodText = Color(0xFF166534),
    warningText = Color(0xFF92400E),
    badText = Color(0xFFA61B1B),
    primaryText = Color(0xFF1F6B53),
    goodFill = Color(0xFF15803D),
    warningFill = Color(0xFFB45309),
    badFill = Color(0xFFDC2626)
)

internal val DarkIndicatorPalette = IndicatorPalette(
    goodText = Color(0xFF4ADE80),
    warningText = Color(0xFFFBBF24),
    badText = Color(0xFFFFA89E),
    primaryText = Color(0xFFB0E4CC),
    goodFill = Color(0xFF22C55E),
    warningFill = Color(0xFFF59E0B),
    badFill = Color(0xFFF87171)
)

@Composable
internal fun indicatorPalette(): IndicatorPalette =
    if (MaterialTheme.colorScheme.background.luminance() > 0.5f) LightIndicatorPalette else DarkIndicatorPalette

/** رنگِ متن/آیکون/چیپِ این وضعیت؛ همیشه خوانا روی کارت. */
@Composable
internal fun IndicatorTone.color(): Color {
    val p = indicatorPalette()
    return when (this) {
        IndicatorTone.GOOD -> p.goodText
        IndicatorTone.WARNING -> p.warningText
        IndicatorTone.BAD -> p.badText
        IndicatorTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** رنگِ سطح‌های پر (نوار، گیج، نقطه)؛ سیر و دارای کنتراست کافی با زمینه. */
@Composable
internal fun IndicatorTone.fillColor(): Color {
    val p = indicatorPalette()
    return when (this) {
        IndicatorTone.GOOD -> p.goodFill
        IndicatorTone.WARNING -> p.warningFill
        IndicatorTone.BAD -> p.badFill
        IndicatorTone.NEUTRAL -> MaterialTheme.colorScheme.outline
    }
}

/** متنِ تأکیدی با رنگ اصلی برند که در تم روشن هم از ۴٫۵:۱ کمتر نمی‌شود. */
@Composable
internal fun brandTextColor(): Color = indicatorPalette().primaryText

internal fun LimitStatus.tone(): IndicatorTone = when (this) {
    LimitStatus.EXCEEDED, LimitStatus.DANGER -> IndicatorTone.BAD
    LimitStatus.WATCH -> IndicatorTone.WARNING
    LimitStatus.SAFE, LimitStatus.MET -> IndicatorTone.GOOD
}

// ───────────────────────── قالب‌بندی ─────────────────────────

internal class IndicatorFormat(val isPersian: Boolean, val currencyUnit: String) {
    private val locale: Locale = if (isPersian) Locale("fa", "IR") else Locale.US
    private val grouped: NumberFormat = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 0 }
    private val plain1: NumberFormat = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        maximumFractionDigits = 1
    }
    private val plain0: NumberFormat = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }

    val unit: String = if (currencyUnit == "IRR") (if (isPersian) "ریال" else "Rial") else (if (isPersian) "تومان" else "Toman")

    fun int(v: Int): String = plain0.format(v.toLong())

    /**
     * علامت منفی/مثبت همیشه به‌صورت جدا و **قبل** از رقم‌ها می‌آید، با همان الگوی صفحه‌ی خانه و تراکنش‌ها:
     * LRM (\u200E) پیش از «-» باعث می‌شود در چیدمان راست‌به‌چپ هم علامت سمت چپِ ارقام بماند.
     * (فرمت‌کننده‌ی فارسیِ خودِ جاوا علامت را گاهی بعد از عدد یا با کاراکتر دیگری می‌گذارد، پس فقط
     * قدرمطلق را فرمت می‌کنیم.)
     */
    private fun signed(negative: Boolean, body: String): String = if (negative) NEGATIVE_SIGN + body else body

    fun amount(toman: Long): String {
        val display = MoneyContract.displayFromStorage(toman, currencyUnit)
        return signed(display < 0L, grouped.format(abs(display))) + " " + unit
    }

    /** مبلغ کوتاه‌شده برای جاهای تنگ: ۱۲٫۵ میلیون / 12.5M */
    fun compact(toman: Long): String {
        val v = abs(MoneyContract.displayFromStorage(toman, currencyUnit).toDouble())
        val (div, suffix) = if (isPersian) when {
            v >= 1e9 -> 1e9 to " میلیارد"
            v >= 1e6 -> 1e6 to " میلیون"
            v >= 1e3 -> 1e3 to " هزار"
            else -> 1.0 to ""
        } else when {
            v >= 1e9 -> 1e9 to "B"
            v >= 1e6 -> 1e6 to "M"
            v >= 1e3 -> 1e3 to "K"
            else -> 1.0 to ""
        }
        val body = plain1.format(v / div)
        return signed(toman < 0 && !isZeroText(v / div, 1), body) + suffix
    }

    fun percent(resources: Resources, v: Double, decimals: Int = 0): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false
            maximumFractionDigits = decimals
            minimumFractionDigits = 0
        }
        // «منفیِ صفر» (مثل -0٪ بعد از گرد کردن) نمایش داده نمی‌شود.
        val negative = v < 0 && !isZeroText(v, decimals)
        return signed(negative, nf.format(abs(v))) + resources.getString(R.string.financial_indicators_section_text_4)
    }

    private fun isZeroText(v: Double, decimals: Int): Boolean {
        val scale = Math.pow(10.0, decimals.toDouble())
        return Math.round(abs(v) * scale) == 0L
    }

    private companion object {
        const val NEGATIVE_SIGN = "\u200E-"
    }
}

internal fun periodNoun(resources: Resources, kind: PeriodKind, isPersian: Boolean): String = when (kind) {
    PeriodKind.DAY -> resources.getString(R.string.financial_indicators_section_day)
    PeriodKind.WEEK -> resources.getString(R.string.financial_indicators_section_week)
    PeriodKind.MONTH -> resources.getString(R.string.financial_indicators_section_month)
    PeriodKind.YEAR -> resources.getString(R.string.financial_indicators_section_year)
    PeriodKind.CUSTOM -> resources.getString(R.string.financial_indicators_section_period)
    PeriodKind.ALL -> resources.getString(R.string.financial_indicators_section_period)
}

internal fun periodLabel(w: PeriodWindow, f: IndicatorFormat): String {
    fun dayMonth(d: LocalDate): String =
        if (f.isPersian) {
            val (_, m, day) = DateUtils.toJalali(d)
            "${f.int(day)} ${DateUtils.PERSIAN_MONTH_NAMES[m - 1]}"
        } else "${DateUtils.ENGLISH_MONTH_NAMES[d.monthValue - 1]} ${d.dayOfMonth}"

    return when (w.kind) {
        PeriodKind.ALL -> if (f.isPersian) "از ابتدا تا امروز" else "All time"
        PeriodKind.DAY -> dayMonth(w.start)
        PeriodKind.WEEK, PeriodKind.CUSTOM -> "${dayMonth(w.start)} – ${dayMonth(w.end)}"
        PeriodKind.MONTH ->
            if (f.isPersian) {
                val (y, m, _) = DateUtils.toJalali(w.start)
                "${DateUtils.PERSIAN_MONTH_NAMES[m - 1]} ${f.int(y)}"
            } else "${DateUtils.ENGLISH_MONTH_NAMES[w.start.monthValue - 1]} ${w.start.year}"
        PeriodKind.YEAR ->
            if (f.isPersian) f.int(DateUtils.toJalali(w.start).first) else w.start.year.toString()
    }
}

// ───────────────────────── قطعات مشترک ─────────────────────────

@Composable
internal fun IndicatorCard(
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    // کارت‌ها داخل کانتینر بخش شاخص‌ها نشسته‌اند؛ گوشه‌ی کوچک‌تر از کانتینر (۲۸) تا هم‌مرکز دیده شوند.
    val shape = RoundedCornerShape(20.dp)
    val base = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(
                        (accent ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.10f),
                        base.copy(alpha = 0.42f)
                    )
                ),
                shape
            )
            .border(1.dp, (accent ?: MaterialTheme.colorScheme.outline).copy(alpha = 0.20f), shape)
            .clip(shape)
            .padding(20.dp),
        content = content
    )
}

@Composable
internal fun CardHeader(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.size(34.dp).background(tint.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun StatusChip(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** نوار پیشرفت؛ [marker] (اختیاری) خط عمودی «زمان سپری‌شده» است. */
@Composable
internal fun ProgressTrack(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    marker: Float? = null
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "IndicatorProgress"
    )
    Box(
        modifier = modifier.fillMaxWidth().height(18.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
        )
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.82f), color)))
            )
        }
        if (marker != null) {
            Box(
                modifier = Modifier.fillMaxWidth(marker.coerceIn(0.02f, 1f)).fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
internal fun ExpandToggle(expanded: Boolean, hiddenCount: Int, isPersian: Boolean, f: IndicatorFormat, onClick: () -> Unit) {
    val resources = LocalResources.current
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "ExpandRotation")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when {
                expanded -> resources.getString(R.string.financial_indicators_section_show_less)
                isPersian -> "نمایش ${f.int(hiddenCount)} مورد دیگر"
                else -> "Show $hiddenCount more"
            },
            style = MaterialTheme.typography.labelMedium,
            color = brandTextColor(),
            fontWeight = FontWeight.SemiBold
        )
        Icon(
            Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = brandTextColor(),
            modifier = Modifier.size(20.dp).rotate(rotation)
        )
    }
}

// ───────────────────────── بخش اصلی ─────────────────────────

@Composable
fun FinancialIndicatorsSection(
    isPersian: Boolean,
    currencyUnit: String,
    indicators: FinancialIndicators?,
    targetModifier: Modifier = Modifier
) {
    if (indicators == null) return
    val f = remember(isPersian, currencyUnit) { IndicatorFormat(isPersian, currencyUnit) }
    var expanded by rememberSaveable { mutableStateOf(false) }

    // یک کانتینر واحد: هدر + همه‌ی کارت‌ها داخل همین کادرند؛ لمس هدر کل بخش را باز/بسته می‌کند.
    val containerShape = RoundedCornerShape(28.dp)
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .then(targetModifier)
            .background(
                Brush.linearGradient(
                    listOf(
                        primary.copy(alpha = 0.06f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                    )
                ),
                containerShape
            )
            .border(1.dp, primary.copy(alpha = 0.22f), containerShape)
            .clip(containerShape)
    ) {
        CollapsibleHeader(
            isPersian = isPersian,
            period = periodLabel(indicators.window, f),
            savings = indicators.savings,
            f = f,
            expanded = expanded,
            onToggle = { expanded = !expanded }
        )
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) + fadeIn(tween(350)),
            exit = shrinkVertically(animationSpec = tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(200))
        ) {
            Column(
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SavingsRateCard(isPersian, f, indicators)
                BurnRateCard(isPersian, f, indicators)
                PeriodChangeCard(isPersian, f, indicators)
                BudgetAdherenceCard(isPersian, f, indicators.budget)
                SavingGoalsCard(isPersian, f, indicators.goals)
            }
        }
    }
}

/** هدرِ کانتینر: با لمس هر نقطه‌ی آن کل بخش باز/بسته می‌شود و پیکان ۱۸۰ درجه می‌چرخد. */
@Composable
internal fun CollapsibleHeader(
    isPersian: Boolean,
    period: String,
    savings: SavingsRateIndicator,
    f: IndicatorFormat,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val resources = LocalResources.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "IndicatorsArrowRotation"
    )
    val rate = savings.ratePercent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = resources.getString(R.string.financial_indicators_section_financial_indicators),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = period,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // خلاصه‌ی نرخ پس‌انداز تا در حالت بسته هم یک نگاه کافی باشد.
        if (rate != null) {
            StatusChip(
                text = (resources.getString(R.string.financial_indicators_section_savings)) + f.percent(resources, rate, 1),
                color = savings.tone.color()
            )
        }
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = if (expanded) (resources.getString(R.string.financial_indicators_section_collapse)) else (resources.getString(R.string.financial_indicators_section_expand)),
            tint = brandTextColor(),
            modifier = Modifier.size(28.dp).rotate(rotation)
        )
    }
}

// ───────────────────────── ۱) نرخ پس‌انداز ─────────────────────────

internal const val GAUGE_MAX_PERCENT = 40.0

@Composable
internal fun SavingsRateCard(isPersian: Boolean, f: IndicatorFormat, data: FinancialIndicators) {
    val resources = LocalResources.current
    val s = data.savings
    val tone = s.tone.color()
    val toneFill = s.tone.fillColor()
    val rate = s.ratePercent

    IndicatorCard(accent = toneFill) {
        CardHeader(
            icon = Icons.Default.Savings,
            title = resources.getString(R.string.financial_indicators_section_savings_rate),
            subtitle = resources.getString(R.string.financial_indicators_section_income_expense_income),
            tint = tone,
            trailing = {
                StatusChip(
                    text = when (s.tone) {
                        IndicatorTone.GOOD -> resources.getString(R.string.financial_indicators_section_excellent)
                        IndicatorTone.WARNING -> resources.getString(R.string.financial_indicators_section_fair)
                        IndicatorTone.BAD -> resources.getString(R.string.financial_indicators_section_weak)
                        IndicatorTone.NEUTRAL -> resources.getString(R.string.financial_indicators_section_n_a)
                    },
                    color = tone
                )
            }
        )

        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SavingsGauge(rate = rate, fill = toneFill, textColor = tone, f = f)

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (rate == null) {
                    Text(
                        text = resources.getString(R.string.financial_indicators_section_no_income_recorded_in_this),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                } else {
                    s.deltaPoints?.let { d ->
                        val dTone = if (abs(d) < 0.1) IndicatorTone.NEUTRAL
                        else if (d > 0) IndicatorTone.GOOD else IndicatorTone.BAD
                        Text(
                            text = (if (d > 0) "\u200E+" else "") + f.percent(resources, d, 1) +
                                    (resources.getString(R.string.financial_indicators_section_vs_previous_period)),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = dTone.color()
                        )
                    }
                    val target = if (rate < FinancialIndicatorCalculator.SAVINGS_WARNING_FROM)
                        FinancialIndicatorCalculator.SAVINGS_WARNING_FROM
                    else if (rate <= FinancialIndicatorCalculator.SAVINGS_GOOD_ABOVE)
                        FinancialIndicatorCalculator.SAVINGS_GOOD_ABOVE else null
                    if (target != null && s.income > 0L) {
                        // هزینه‌ای که باید کم شود تا نرخ به مرز بعدی برسد.
                        val cut = (s.expense - s.income * (1.0 - target / 100.0)).toLong().coerceAtLeast(0L)
                        if (cut > 0L) {
                            Text(
                                text = resources.getString(R.string.financial_indicators_section_cut_about_in_expenses_to, f.amount(cut), f.percent(resources, target)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )
                        }
                    } else if (target == null) {
                        Text(
                            text = resources.getString(R.string.financial_indicators_section_above_you_re_in_great, f.percent(resources, FinancialIndicatorCalculator.SAVINGS_GOOD_ABOVE)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
                ThresholdLegend(isPersian, f)
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat(resources.getString(R.string.balance_widget_income), f.compact(s.income), IndicatorTone.GOOD.color(), Modifier.weight(1f))
            MiniStat(resources.getString(R.string.balance_widget_expense), f.compact(s.expense), IndicatorTone.BAD.color(), Modifier.weight(1f))
            MiniStat(
                resources.getString(R.string.financial_indicators_section_net), f.compact(s.net),
                (if (s.net >= 0) IndicatorTone.GOOD else IndicatorTone.BAD).color(), Modifier.weight(1f)
            )
        }

        if (data.excludesSavingGoalTransfers) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Default.Info, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = resources.getString(R.string.financial_indicators_section_goal_deposits_and_withdrawals_a),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
internal fun SavingsGauge(rate: Double?, fill: Color, textColor: Color, f: IndicatorFormat) {
    val resources = LocalResources.current
    val fraction = ((rate ?: 0.0).coerceIn(0.0, GAUGE_MAX_PERCENT) / GAUGE_MAX_PERCENT).toFloat()
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "SavingsGauge"
    )
    val onSurface = MaterialTheme.colorScheme.onSurface
    val zoneRed = IndicatorTone.BAD.fillColor()
    val zoneAmber = IndicatorTone.WARNING.fillColor()
    val zoneGreen = IndicatorTone.GOOD.fillColor()

    Box(modifier = Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            val start = 135f
            val total = 270f

            // سه ناحیه‌ی رنگی کمرنگ: قرمز ۰–۱۰، زرد ۱۰–۲۰، سبز ۲۰ به بالا.
            val redSweep = total * (10f / GAUGE_MAX_PERCENT.toFloat())
            val amberSweep = total * (10f / GAUGE_MAX_PERCENT.toFloat())
            val greenSweep = total - redSweep - amberSweep
            var cursor = start
            listOf(
                zoneRed to redSweep,
                zoneAmber to amberSweep,
                zoneGreen to greenSweep
            ).forEach { (c, sweep) ->
                drawArc(
                    color = c.copy(alpha = 0.26f),
                    startAngle = cursor,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                cursor += sweep
            }

            if (animated > 0.004f) {
                drawArc(
                    color = fill,
                    startAngle = start,
                    sweepAngle = total * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (rate == null) "—" else f.percent(resources, rate, 1),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (rate == null) onSurface else textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun ThresholdLegend(isPersian: Boolean, f: IndicatorFormat) {
    val resources = LocalResources.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendDot(IndicatorTone.BAD.fillColor(), resources.getString(R.string.financial_indicators_section_text, f.percent(resources, 10.0)))
        LegendDot(IndicatorTone.WARNING.fillColor(), "${f.int(10)}–${f.percent(resources, 20.0)}")
        LegendDot(IndicatorTone.GOOD.fillColor(), resources.getString(R.string.financial_indicators_section_text_2, f.percent(resources, 20.0)))
    }
}

@Composable
internal fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
