package ir.hamedan.budgetmanagement.data.preferences
import androidx.annotation.StringRes
import ir.hamedan.budgetmanagement.R

enum class NotificationCategory(
    @StringRes val titleRes: Int
) {
    TRANSACTIONS(R.string.notification_type_transactions),
    CATEGORIES(R.string.notification_type_categories),
    BUDGET(R.string.notification_type_budget_limits),
    GOALS(R.string.notification_type_saving_goals),
    DEBT_CREDIT(R.string.notification_type_debt_credit),
    REMINDERS(R.string.notification_type_reminders),
    SECURITY(R.string.notification_type_account_security),
    SYSTEM(R.string.notification_type_system)
}

enum class NotificationType(
    val category: NotificationCategory,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val defaultEnabled: Boolean
) {
    TRANSACTION_ADD(
        NotificationCategory.TRANSACTIONS,
        R.string.notification_type_new_transaction_added,
        R.string.notification_type_when_you_add_a_new,
        defaultEnabled = false
    ),
    TRANSACTION_EDIT(
        NotificationCategory.TRANSACTIONS,
        R.string.notification_type_transaction_updated,
        R.string.notification_type_when_you_edit_a_transaction,
        defaultEnabled = false
    ),
    TRANSACTION_DELETE(
        NotificationCategory.TRANSACTIONS,
        R.string.notification_type_transaction_deleted,
        R.string.notification_type_when_you_delete_a_transaction,
        defaultEnabled = false
    ),
    TRANSACTION_CATEGORY_CHANGE(
        NotificationCategory.TRANSACTIONS,
        R.string.notification_type_transactions_category_changed,
        R.string.notification_type_when_deleting_a_category_moves,
        defaultEnabled = false
    ),

    CATEGORY_ADD(
        NotificationCategory.CATEGORIES,
        R.string.notification_type_category_added,
        R.string.notification_type_when_you_create_a_new,
        defaultEnabled = false
    ),
    CATEGORY_UPDATE(
        NotificationCategory.CATEGORIES,
        R.string.notification_type_category_updated,
        R.string.notification_type_when_you_edit_a_category,
        defaultEnabled = false
    ),
    CATEGORY_DELETE(
        NotificationCategory.CATEGORIES,
        R.string.notification_type_category_deleted,
        R.string.notification_type_when_you_delete_a_category,
        defaultEnabled = false
    ),

    BUDGET_THRESHOLD(
        NotificationCategory.BUDGET,
        R.string.notification_type_budget_limit_alert,
        R.string.notification_type_when_a_category_reaches_50,
        defaultEnabled = true
    ),
    BUDGET_ADD(
        NotificationCategory.BUDGET,
        R.string.notification_type_budget_limit_added,
        R.string.notification_type_when_you_set_a_new,
        defaultEnabled = false
    ),
    BUDGET_STATUS_CHANGE(
        NotificationCategory.BUDGET,
        R.string.notification_type_budget_limit_status_changed,
        R.string.notification_type_when_you_enable_or_disable,
        defaultEnabled = false
    ),
    BUDGET_DELETE(
        NotificationCategory.BUDGET,
        R.string.notification_type_budget_limit_deleted,
        R.string.notification_type_when_you_delete_a_budget,
        defaultEnabled = false
    ),

    GOAL_PROGRESS(
        NotificationCategory.GOALS,
        R.string.notification_type_saving_goal_progress,
        R.string.notification_type_when_you_reach_50_80,
        defaultEnabled = true
    ),
    GOAL_ADD(
        NotificationCategory.GOALS,
        R.string.notification_type_saving_goal_added,
        R.string.notification_type_when_you_create_a_new_2,
        defaultEnabled = false
    ),
    GOAL_UPDATE(
        NotificationCategory.GOALS,
        R.string.notification_type_saving_goal_updated,
        R.string.notification_type_when_you_edit_a_saving,
        defaultEnabled = false
    ),
    GOAL_DELETE(
        NotificationCategory.GOALS,
        R.string.notification_type_saving_goal_deleted,
        R.string.notification_type_when_you_delete_a_saving,
        defaultEnabled = false
    ),
    GOAL_DEPOSIT(
        NotificationCategory.GOALS,
        R.string.notification_type_deposit_to_goal,
        R.string.notification_type_when_you_deposit_to_a,
        defaultEnabled = false
    ),
    GOAL_WITHDRAW(
        NotificationCategory.GOALS,
        R.string.notification_type_withdraw_from_goal,
        R.string.notification_type_when_you_withdraw_from_a,
        defaultEnabled = false
    ),
    GOAL_AUTO_DEPOSIT(
        NotificationCategory.GOALS,
        R.string.notification_type_auto_monthly_deposit,
        R.string.notification_type_when_monthly_auto_deposit_to,
        defaultEnabled = true
    ),

    DEBT_ADD(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_debt_credit_record_added,
        R.string.notification_type_when_you_add_a_new_2,
        defaultEnabled = false
    ),
    DEBT_PAYMENT(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_debt_credit_payment,
        R.string.notification_type_when_you_pay_a_debt,
        defaultEnabled = false
    ),
    DEBT_ADJUSTMENT(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_payment_adjustment,
        R.string.notification_type_when_a_debt_credit_payment,
        defaultEnabled = false
    ),
    DEBT_DELETE(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_debt_credit_deleted,
        R.string.notification_type_when_a_debt_credit_record,
        defaultEnabled = false
    ),
    DEBT_SETTLE(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_settlement_status_changed,
        R.string.notification_type_when_settlement_status_of_a,
        defaultEnabled = false
    ),
    DEBT_DUE_REMINDER(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_due_date_reminder,
        R.string.notification_type_1_3_or_7_days,
        defaultEnabled = true
    ),
    DEBT_DUE_DATE_CHANGE(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_due_date_changed,
        R.string.notification_type_when_a_debt_credit_due,
        defaultEnabled = false
    ),
    DEBT_DUE_SETTLE(
        NotificationCategory.DEBT_CREDIT,
        R.string.notification_type_settle_from_reminder,
        R.string.notification_type_when_you_settle_from_the,
        defaultEnabled = false
    ),

    INACTIVITY_REMINDER(
        NotificationCategory.REMINDERS,
        R.string.notification_type_inactivity_reminder,
        R.string.notification_type_when_you_haven_t_used,
        defaultEnabled = true
    ),

    PROFILE_OCCASION(
        NotificationCategory.SYSTEM,
        R.string.notification_type_profile_occasions,
        R.string.notification_type_birthday_and_profile_related_occasion,
        defaultEnabled = true
    ),

    DEVICE_SIGN_IN(
        NotificationCategory.SECURITY,
        R.string.notification_type_new_device_sign_in,
        R.string.notification_type_when_a_new_device_signs,
        defaultEnabled = true
    ),
    DEVICE_REMOVED(
        NotificationCategory.SECURITY,
        R.string.notification_type_device_removed,
        R.string.notification_type_when_a_device_is_removed,
        defaultEnabled = true
    ),

    SETTINGS_CHANGED(
        NotificationCategory.SYSTEM,
        R.string.notification_type_settings_changed,
        R.string.notification_type_when_app_settings_currency_security,
        defaultEnabled = true
    );

    val prefKey: String get() = "notif_type_$name"
}