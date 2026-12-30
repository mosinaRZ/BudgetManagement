package ir.hamedan.budgetmanagement.platform.environment

import android.content.Context
import androidx.annotation.StringRes
import androidx.glance.appwidget.updateAll
import ir.hamedan.budgetmanagement.data.notification.AppNotificationManager
import ir.hamedan.budgetmanagement.data.notification.NotificationHelper
import ir.hamedan.budgetmanagement.data.preferences.NotificationType
import ir.hamedan.budgetmanagement.domain.ledger.LedgerException
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.platform.locale.localizedResources
import ir.hamedan.budgetmanagement.ui.components.BalanceWidget
import ir.hamedan.budgetmanagement.utils.message
import ir.hamedan.budgetmanagement.utils.money

/**
 * Everything a ViewModel needs from the Android platform. ViewModels depend on this instead of
 * holding a Context, so they can be tested and cannot leak an Activity.
 */
interface AppEnvironment {
    /** The language chosen inside the app, read on every access. */
    val isPersian: Boolean

    fun text(@StringRes id: Int, vararg args: Any): String

    /** A toman amount in the currency and language chosen by the user. */
    fun money(toman: Long): String

    fun ledgerMessage(error: LedgerException): String

    suspend fun refreshBalanceWidget()

    /** Stores an in-app notification and, if the user allows that type, shows it. */
    fun notify(
        notificationType: NotificationType,
        type: String,
        titleFa: String,
        titleEn: String,
        descFa: String,
        descEn: String,
        tag: String = ""
    )

    /** Shows an already stored notification as a system notification, if allowed. */
    fun push(titleFa: String, titleEn: String, bodyFa: String, bodyEn: String)
}

class AndroidAppEnvironment(context: Context) : AppEnvironment {
    private val context: Context = context

    override val isPersian: Boolean get() = LocaleHelper.getLanguage(context) == "fa"

    override fun text(@StringRes id: Int, vararg args: Any): String {
        val resources = context.localizedResources()
        return if (args.isEmpty()) resources.getString(id) else resources.getString(id, *args)
    }

    override fun money(toman: Long): String = context.money(toman)

    override fun ledgerMessage(error: LedgerException): String = error.message(context)

    override suspend fun refreshBalanceWidget() = BalanceWidget().updateAll(context)

    override fun notify(
        notificationType: NotificationType,
        type: String,
        titleFa: String,
        titleEn: String,
        descFa: String,
        descEn: String,
        tag: String
    ) {
        NotificationHelper.send(
            context = context,
            notificationType = notificationType,
            type = type,
            titleFa = titleFa,
            titleEn = titleEn,
            descFa = descFa,
            descEn = descEn,
            tag = tag
        )
    }

    override fun push(titleFa: String, titleEn: String, bodyFa: String, bodyEn: String) {
        AppNotificationManager.sendPushIfAllowed(
            context = context,
            titleFa = titleFa,
            titleEn = titleEn,
            bodyFa = bodyFa,
            bodyEn = bodyEn
        )
    }
}
