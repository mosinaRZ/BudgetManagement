package ir.hamedan.budgetmanagement.ui.screens.auth
import ir.hamedan.budgetmanagement.R
import android.content.res.Resources

/** Validates login input before any authentication request is made. */
object LoginInputValidator {
    fun validate(resources: Resources, identifier: String, password: String, isPersian: Boolean): String? {
        if (identifier.isBlank()) {
            return resources.getString(R.string.login_input_validator_enter_your_phone_number)
        }
        if (password.isBlank()) {
            return resources.getString(R.string.login_input_validator_enter_your_password)
        }
        return null
    }
}