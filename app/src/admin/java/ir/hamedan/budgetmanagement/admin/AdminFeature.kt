package ir.hamedan.budgetmanagement.admin

import ir.hamedan.budgetmanagement.platform.environment.AppEnvironment
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import ir.hamedan.budgetmanagement.data.network.AdminApi
import ir.hamedan.budgetmanagement.data.network.AuthenticatedApiClient
import ir.hamedan.budgetmanagement.ui.screens.admin.AdminAnalyticsViewModel
import ir.hamedan.budgetmanagement.ui.screens.admin.AdminRootScreen
import ir.hamedan.budgetmanagement.ui.screens.admin.AdminUsersViewModel

/** The administrator console, present only in the `admin` flavor. */
object AdminFeature {
    fun isAdminSession(role: String?): Boolean = role.equals("admin", ignoreCase = true)

    fun createViewModel(modelClass: Class<out ViewModel>, client: AuthenticatedApiClient, environment: AppEnvironment): ViewModel? = when {
        modelClass.isAssignableFrom(AdminUsersViewModel::class.java) ->
            AdminUsersViewModel(adminApi = AdminApi(client), environment = environment)
        modelClass.isAssignableFrom(AdminAnalyticsViewModel::class.java) ->
            AdminAnalyticsViewModel(adminApi = AdminApi(client), environment = environment)
        else -> null
    }

    @Composable
    fun Root(selfUserId: String, onSignOut: () -> Unit) = AdminRootScreen(selfUserId = selfUserId, onSignOut = onSignOut)
}
