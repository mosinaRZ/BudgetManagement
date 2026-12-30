package ir.hamedan.budgetmanagement.admin

import ir.hamedan.budgetmanagement.platform.environment.AppEnvironment
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import ir.hamedan.budgetmanagement.data.network.AuthenticatedApiClient

/**
 * The public app has no administrator console: its code is not compiled into this flavor. An
 * administrator account signing in here is treated like any other account.
 */
object AdminFeature {
    @Suppress("UNUSED_PARAMETER")
    fun isAdminSession(role: String?): Boolean = false

    @Suppress("UNUSED_PARAMETER")
    fun createViewModel(modelClass: Class<out ViewModel>, client: AuthenticatedApiClient, context: AppEnvironment): ViewModel? = null

    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun Root(selfUserId: String, onSignOut: () -> Unit) = Unit
}
