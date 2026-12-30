package ir.hamedan.budgetmanagement.ui.tour
import android.content.res.Resources
import androidx.annotation.StringRes
import ir.hamedan.budgetmanagement.R

/** صفحه‌ای که هر مرحله‌ی تور روی آن اتفاق می‌افتد. */
enum class TourScreen { HOME, TRANSACTIONS, ANALYTICS, SETTINGS, ADD }

/**
 * بخش‌هایی از رابط که تور می‌تواند روی آن‌ها اسپات‌لایت بیندازد.
 * هر کدام با `Modifier.tourTarget(...)` روی خودِ کامپوننت علامت‌گذاری می‌شوند.
 */
enum class TourTarget {
    HOME_NOTIFICATIONS,
    HOME_BALANCE,
    HOME_GOALS,
    HOME_LIMITS,
    HOME_DEBTS,

    TX_TIME_CHIPS,
    TX_FILTER,
    TX_ROW,
    TX_ACTIONS,

    AN_FILTER_BAR,
    AN_INDICATORS,
    AN_BARS,

    SET_PROFILE,
    SET_EXPORT,

    ADD_TRANSACTION,
    ADD_GOALS,
    ADD_CATEGORIES,
    ADD_LIMITS,
    ADD_DEBTS
}

/** حرکت نمایشی روی هدف: «TAP» فقط یک موج لمس ظریف روی هدف نشان می‌دهد. */
enum class TourGesture { NONE, TAP }

/**
 * یک مرحله‌ی تور.
 *
 * @param target null یعنی مرحله‌ی تمام‌صفحه (خوش‌آمدگویی/پایان) بدون اسپات‌لایت.
 * @param whereFa،whereEn نشانیِ دقیق این امکان در برنامه (کدام صفحه و کدام قسمت)؛ در کارت تور کنار نقشه‌ی نوار پایین نشان داده می‌شود.
 * @param handX،handY محل موج لمس داخل کادر هدف (۰ تا ۱).
 */
data class TourStep(
    val id: String,
    val screen: TourScreen,
    val target: TourTarget?,
    @StringRes val sectionRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val whereRes: Int,
    @StringRes val bodyRes: Int,
    val gesture: TourGesture = TourGesture.NONE,
    val handX: Float = 0.5f,
    val handY: Float = 0.5f
) {
    fun title(resources: Resources) = resources.getString(titleRes)
    fun body(resources: Resources) = resources.getString(bodyRes)
    fun section(resources: Resources) = resources.getString(sectionRes)
    fun location(resources: Resources) = resources.getString(whereRes)
}

/** شناسه‌ی مرحله‌هایی که صفحه‌ها برای نمایش خودکارِ «لمس» به آن‌ها واکنش نشان می‌دهند. */
object TourStepIds {
    const val WELCOME = "welcome"
    const val TX_ROW = "tx_row"
    const val TX_ACTIONS = "tx_actions"
    const val AN_BARS = "an_bars"
    const val FINALE = "finale"
}

/**
 * متن مرحله‌ها: لحن مؤدبانه و محترمانه، بدون ایموجی؛ هر مرحله یک بخش را معرفی می‌کند، همان بخش را
 * اسپات‌لایت می‌کند و نشانی دقیق آن را در برنامه می‌گوید.
 */
object TourSteps {
    val all: List<TourStep> = listOf(
        TourStep(
            id = TourStepIds.WELCOME, screen = TourScreen.HOME, target = null,
            sectionRes = R.string.tour_models_start,
            titleRes = R.string.tour_models_welcome_to_cidna,
            whereRes = R.string.tour_models_app_map_four_tabs_and,
            bodyRes = R.string.tour_models_in_under_two_minutes_we
        ),
        TourStep(
            id = "home_notifications", screen = TourScreen.HOME, target = TourTarget.HOME_NOTIFICATIONS,
            sectionRes = R.string.goal_icon_sphere_home,
            titleRes = R.string.tour_models_notifications,
            whereRes = R.string.tour_models_home_tab_top_corner,
            bodyRes = R.string.tour_models_tap_this_bell_to_see,
            gesture = TourGesture.TAP, handX = 0.55f, handY = 0.6f
        ),
        TourStep(
            id = "home_balance", screen = TourScreen.HOME, target = TourTarget.HOME_BALANCE,
            sectionRes = R.string.goal_icon_sphere_home,
            titleRes = R.string.tour_models_total_balance,
            whereRes = R.string.tour_models_home_tab_first_card,
            bodyRes = R.string.tour_models_the_difference_between_your_total
        ),
        TourStep(
            id = "home_goals", screen = TourScreen.HOME, target = TourTarget.HOME_GOALS,
            sectionRes = R.string.goal_icon_sphere_home,
            titleRes = R.string.tour_models_savings_goals,
            whereRes = R.string.tour_models_home_tab_below_the_balance,
            bodyRes = R.string.tour_models_create_a_goal_for_anything
        ),
        TourStep(
            id = "home_limits", screen = TourScreen.HOME, target = TourTarget.HOME_LIMITS,
            sectionRes = R.string.goal_icon_sphere_home,
            titleRes = R.string.tour_models_spending_limits,
            whereRes = R.string.tour_models_home_tab_after_savings_goals,
            bodyRes = R.string.tour_models_set_a_ceiling_for_each
        ),
        TourStep(
            id = "home_debts", screen = TourScreen.HOME, target = TourTarget.HOME_DEBTS,
            sectionRes = R.string.goal_icon_sphere_home,
            titleRes = R.string.tour_models_debts_credits,
            whereRes = R.string.tour_models_home_tab_after_spending_limits,
            bodyRes = R.string.tour_models_track_what_you_owe_and
        ),
        TourStep(
            id = "tx_chips", screen = TourScreen.TRANSACTIONS, target = TourTarget.TX_TIME_CHIPS,
            sectionRes = R.string.notification_type_transactions,
            titleRes = R.string.tour_models_time_chips,
            whereRes = R.string.tour_models_transactions_tab_bar_above_the,
            bodyRes = R.string.tour_models_switch_between_daily_weekly_monthly,
            gesture = TourGesture.TAP, handX = 0.5f, handY = 0.6f
        ),
        TourStep(
            id = "tx_filter", screen = TourScreen.TRANSACTIONS, target = TourTarget.TX_FILTER,
            sectionRes = R.string.notification_type_transactions,
            titleRes = R.string.tour_models_advanced_filter,
            whereRes = R.string.tour_models_transactions_tab_beside_the_time,
            bodyRes = R.string.tour_models_for_precise_searching_show_only,
            gesture = TourGesture.TAP, handX = 0.55f, handY = 0.6f
        ),
        TourStep(
            id = TourStepIds.TX_ROW, screen = TourScreen.TRANSACTIONS, target = TourTarget.TX_ROW,
            sectionRes = R.string.notification_type_transactions,
            titleRes = R.string.tour_models_tapping_a_transaction,
            whereRes = R.string.tour_models_transactions_tab_transaction_list,
            bodyRes = R.string.tour_models_each_row_is_a_transaction,
            gesture = TourGesture.TAP, handX = 0.45f, handY = 0.5f
        ),
        TourStep(
            id = TourStepIds.TX_ACTIONS, screen = TourScreen.TRANSACTIONS, target = TourTarget.TX_ACTIONS,
            sectionRes = R.string.notification_type_transactions,
            titleRes = R.string.tour_models_edit_delete_and_share,
            whereRes = R.string.tour_models_transactions_tab_after_tapping_a,
            bodyRes = R.string.tour_models_edit_corrects_the_transaction_delete
        ),
        TourStep(
            id = "an_filters", screen = TourScreen.ANALYTICS, target = TourTarget.AN_FILTER_BAR,
            sectionRes = R.string.tour_models_analytics,
            titleRes = R.string.tour_models_chips_and_filter_in_analytics,
            whereRes = R.string.tour_models_analytics_tab_bar_at_the,
            bodyRes = R.string.tour_models_the_same_time_chips_and
        ),
        TourStep(
            id = "an_indicators", screen = TourScreen.ANALYTICS, target = TourTarget.AN_INDICATORS,
            sectionRes = R.string.tour_models_analytics,
            titleRes = R.string.tour_models_financial_indicators,
            whereRes = R.string.tour_models_analytics_tab_below_the_filter,
            bodyRes = R.string.tour_models_savings_rate_daily_burn_comparison
        ),
        TourStep(
            id = TourStepIds.AN_BARS, screen = TourScreen.ANALYTICS, target = TourTarget.AN_BARS,
            sectionRes = R.string.tour_models_analytics,
            titleRes = R.string.tour_models_bar_chart,
            whereRes = R.string.tour_models_analytics_tab_bar_chart,
            bodyRes = R.string.tour_models_each_bar_is_one_period,
            gesture = TourGesture.TAP, handX = 0.4f, handY = 0.75f
        ),
        TourStep(
            id = "set_profile", screen = TourScreen.SETTINGS, target = TourTarget.SET_PROFILE,
            sectionRes = R.string.tour_models_settings,
            titleRes = R.string.tour_models_profile,
            whereRes = R.string.tour_models_settings_tab_top_of_the,
            bodyRes = R.string.tour_models_your_name_details_and_account
        ),
        TourStep(
            id = "set_export", screen = TourScreen.SETTINGS, target = TourTarget.SET_EXPORT,
            sectionRes = R.string.tour_models_settings,
            titleRes = R.string.tour_models_pdf_and_excel_reports,
            whereRes = R.string.tour_models_settings_tab_data_and_reports,
            bodyRes = R.string.tour_models_export_your_transactions_for_any
        ),
        TourStep(
            id = "add_transaction", screen = TourScreen.ADD, target = TourTarget.ADD_TRANSACTION,
            sectionRes = R.string.tour_models_add,
            titleRes = R.string.tour_models_add_a_transaction,
            whereRes = R.string.tour_models_the_button_in_the_bottom,
            bodyRes = R.string.tour_models_the_button_in_the_bottom_2
        ),
        TourStep(
            id = "add_goals", screen = TourScreen.ADD, target = TourTarget.ADD_GOALS,
            sectionRes = R.string.tour_models_add,
            titleRes = R.string.tour_models_manage_savings_goals,
            whereRes = R.string.tour_models_add_page_first_management_row,
            bodyRes = R.string.tour_models_create_new_goals_or_edit
        ),
        TourStep(
            id = "add_categories", screen = TourScreen.ADD, target = TourTarget.ADD_CATEGORIES,
            sectionRes = R.string.tour_models_add,
            titleRes = R.string.tour_models_manage_financial_categories,
            whereRes = R.string.tour_models_add_page_second_management_row,
            bodyRes = R.string.tour_models_create_and_edit_expense_and
        ),
        TourStep(
            id = "add_limits", screen = TourScreen.ADD, target = TourTarget.ADD_LIMITS,
            sectionRes = R.string.tour_models_add,
            titleRes = R.string.tour_models_manage_spending_limits,
            whereRes = R.string.tour_models_add_page_third_management_row,
            bodyRes = R.string.tour_models_set_the_category_amount_ceiling
        ),
        TourStep(
            id = "add_debts", screen = TourScreen.ADD, target = TourTarget.ADD_DEBTS,
            sectionRes = R.string.tour_models_add,
            titleRes = R.string.tour_models_manage_debts_and_credits,
            whereRes = R.string.tour_models_add_page_fourth_management_row,
            bodyRes = R.string.tour_models_record_the_person_amount_and
        ),
        TourStep(
            id = TourStepIds.FINALE, screen = TourScreen.HOME, target = null,
            sectionRes = R.string.tour_models_done,
            titleRes = R.string.tour_models_the_tour_is_complete,
            whereRes = R.string.tour_models_app_map_four_tabs_and,
            bodyRes = R.string.tour_models_you_can_now_record_your
        )
    )
}