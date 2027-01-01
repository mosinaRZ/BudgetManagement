package ir.hamedan.budgetmanagement.ui.screens.admin

import ir.hamedan.budgetmanagement.data.network.AdminApi

/** UTF-8 with BOM so spreadsheet apps read Persian; cells cannot start a formula. */
internal fun usersCsv(users: List<AdminApi.AdminUser>): String {
    fun cell(value: String): String {
        val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    val header = listOf("id", "first_name", "last_name", "phone", "gender", "birth_date", "role", "deleted")
    val rows = users.map {
        listOf(it.id, it.firstName, it.lastName, it.phoneNumber, it.gender, it.birthDate, it.role, it.isDeleted.toString())
    }
    return "\uFEFF" + (listOf(header) + rows).joinToString("\r\n") { row -> row.joinToString(",", transform = ::cell) }
}
