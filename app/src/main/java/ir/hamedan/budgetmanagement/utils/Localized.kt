package ir.hamedan.budgetmanagement.utils

import android.content.Context
import android.content.res.Configuration
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.data.preferences.CurrencySharedPreferences
import ir.hamedan.budgetmanagement.domain.ledger.LedgerError
import ir.hamedan.budgetmanagement.domain.ledger.LedgerException
import ir.hamedan.budgetmanagement.platform.locale.LocaleHelper
import ir.hamedan.budgetmanagement.ui.components.formatSuccessAmountFromToman
import java.util.Locale

/** Resources in the language chosen inside the app, also from workers and view models. */
fun Context.localized(): Context {
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(Locale.forLanguageTag(LocaleHelper.getLanguage(this)))
    return createConfigurationContext(configuration)
}

/** A stored (toman) amount in the unit and language the user chose. */
fun Context.money(toman: Long): String = formatSuccessAmountFromToman(
    toman, CurrencySharedPreferences.getCurrency(this), LocaleHelper.getLanguage(this) == "fa"
)

fun LedgerException.message(context: Context): String = context.localized().getString(
    stringRes(error), context.money(balance)
)

private fun stringRes(error: LedgerError): Int = when (error) {
    LedgerError.NOT_FOUND -> R.string.ledger_error_not_found
    LedgerError.INVALID_AMOUNT -> R.string.ledger_error_invalid_amount
    LedgerError.INSUFFICIENT_BALANCE -> R.string.ledger_error_insufficient_balance
    LedgerError.EXCEEDS_REMAINING -> R.string.ledger_error_exceeds_remaining
    LedgerError.EXCEEDS_PAID -> R.string.ledger_error_exceeds_paid
    LedgerError.EXCEEDS_SAVED -> R.string.ledger_error_exceeds_saved
    LedgerError.TOTAL_BELOW_PAID -> R.string.ledger_error_total_below_paid
    LedgerError.TYPE_LOCKED -> R.string.ledger_error_type_locked
    LedgerError.NOTHING_TO_UNSETTLE -> R.string.ledger_error_nothing_to_unsettle
    LedgerError.LINKED_TRANSACTION_LOCKED -> R.string.ledger_error_linked_transaction_locked
}
