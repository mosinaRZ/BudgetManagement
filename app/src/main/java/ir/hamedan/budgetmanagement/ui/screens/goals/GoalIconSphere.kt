package ir.hamedan.budgetmanagement.ui.screens.goals

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalResources
import ir.hamedan.budgetmanagement.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ir.hamedan.budgetmanagement.ui.screens.categories.sphere.IconSphere
import ir.hamedan.budgetmanagement.ui.screens.categories.sphere.IconSphereLabels

// -----------------------------------------------------------------------------
// کاتالوگ آیکون‌های قلک
// -----------------------------------------------------------------------------

@Immutable
data class GoalIconOption(
    val emoji: String,
    @StringRes val labelRes: Int
)

/** مقایسه‌ی ایموجی‌ها بدون وابستگی به variation selector (U+FE0F)؛ «✈️» و «✈» یکی حساب می‌شوند. */
internal fun String.emojiKey(): String = replace("\uFE0F", "")

internal fun sameEmoji(a: String?, b: String?): Boolean =
    a != null && b != null && a.isNotBlank() && a.emojiKey() == b.emojiKey()

/**
 * آیکون‌هایی که روی کره قرار می‌گیرند. همه‌ی ایموجی‌های قدیمیِ قلک (🎯 🚗 🏠 💻 📱 ✈️ 💍 🎓 🎮 🎁 🛵 🪙)
 * در این فهرست هست تا قلک‌های ساخته‌شده‌ی قبلی هنگام ویرایش همچنان روی کره پیدا شوند.
 */
val GOAL_ICON_OPTIONS: List<GoalIconOption> = listOf(
    GoalIconOption("🎯", R.string.goal_icon_sphere_goal),
    GoalIconOption("🚗", R.string.goal_icon_sphere_car),
    GoalIconOption("🏠", R.string.goal_icon_sphere_home),
    GoalIconOption("🏡", R.string.goal_icon_sphere_villa),
    GoalIconOption("💍", R.string.goal_editor_wedding),
    GoalIconOption("✈️", R.string.goal_icon_sphere_travel),
    GoalIconOption("🧳", R.string.goal_icon_sphere_luggage),
    GoalIconOption("🕋", R.string.goal_icon_sphere_pilgrimage),
    GoalIconOption("🏖️", R.string.goal_icon_sphere_vacation),
    GoalIconOption("🎓", R.string.goal_icon_sphere_education),
    GoalIconOption("📚", R.string.goal_icon_sphere_books_courses),
    GoalIconOption("💻", R.string.goal_icon_sphere_laptop),
    GoalIconOption("🖥️", R.string.goal_icon_sphere_computer),
    GoalIconOption("📱", R.string.goal_icon_sphere_phone),
    GoalIconOption("⌚", R.string.goal_icon_sphere_watch),
    GoalIconOption("🎧", R.string.goal_icon_sphere_headphones),
    GoalIconOption("📷", R.string.goal_icon_sphere_camera),
    GoalIconOption("🎮", R.string.goal_icon_sphere_gaming),
    GoalIconOption("🎸", R.string.goal_icon_sphere_music),
    GoalIconOption("🎨", R.string.goal_icon_sphere_art),
    GoalIconOption("🎁", R.string.goal_icon_sphere_gift),
    GoalIconOption("🎂", R.string.goal_icon_sphere_celebration),
    GoalIconOption("🛵", R.string.goal_icon_sphere_scooter),
    GoalIconOption("🚲", R.string.goal_icon_sphere_bicycle),
    GoalIconOption("⛺", R.string.goal_icon_sphere_camping),
    GoalIconOption("🏋️", R.string.goal_icon_sphere_fitness),
    GoalIconOption("🛋️", R.string.goal_icon_sphere_furniture),
    GoalIconOption("🍽️", R.string.goal_icon_sphere_kitchen),
    GoalIconOption("🧺", R.string.goal_icon_sphere_appliances),
    GoalIconOption("🛠️", R.string.goal_icon_sphere_renovation),
    GoalIconOption("👶", R.string.goal_icon_sphere_baby),
    GoalIconOption("🐶", R.string.goal_icon_sphere_pet),
    GoalIconOption("👗", R.string.goal_icon_sphere_fashion),
    GoalIconOption("💎", R.string.goal_icon_sphere_jewelry),
    GoalIconOption("🪙", R.string.goal_icon_sphere_gold_coins),
    GoalIconOption("💰", R.string.goal_icon_sphere_savings),
    GoalIconOption("🏦", R.string.goal_editor_emergency_fund),
    GoalIconOption("🏥", R.string.goal_icon_sphere_health),
    GoalIconOption("💼", R.string.goal_icon_sphere_business),
    GoalIconOption("🚀", R.string.goal_icon_sphere_startup),
    GoalIconOption("🛡️", R.string.goal_icon_sphere_insurance)
)

internal fun GoalIconOption.label(resources: Resources): String = resources.getString(labelRes)

// -----------------------------------------------------------------------------
// کره‌ی انتخاب آیکون
// -----------------------------------------------------------------------------

/**
 * کره‌ی سه‌بعدیِ انتخاب آیکونِ قلک. دقیقاً همان کره‌ی انتخاب آیکونِ دسته‌بندی ([IconSphere]) است
 * (همان ظاهر، چرخش، اینرسی و رفتار انتخاب)؛ فقط فهرست آیکون‌ها فرق می‌کند.
 */
@Composable
fun GoalIconSphere(
    options: List<GoalIconOption>,
    selected: String?,
    onSelect: (String) -> Unit,
    accent: Color,
    isPersian: Boolean,
    modifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    val icons = remember(options) { options.map { it.emoji } }
    // «✈️» و «✈» یکی حساب می‌شوند؛ انتخاب به همان ایموجیِ موجود در فهرست نگاشت می‌شود.
    val selectedIcon = remember(options, selected) {
        options.firstOrNull { sameEmoji(it.emoji, selected) }?.emoji
    }
    val labels = remember(isPersian) {
        IconSphereLabels(
            description = resources.getString(R.string.goal_icon_sphere_icon_sphere_drag_to_rotate),
            next = resources.getString(R.string.goal_icon_sphere_next_icon),
            previous = resources.getString(R.string.goal_icon_sphere_previous_icon)
        )
    }

    IconSphere(
        icons = icons,
        selected = selectedIcon,
        accent = accent,
        labels = labels,
        onSelect = onSelect,
        modifier = modifier
    )
}