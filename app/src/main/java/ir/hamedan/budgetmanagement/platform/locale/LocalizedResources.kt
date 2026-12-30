package ir.hamedan.budgetmanagement.platform.locale

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

/**
 * Resources in the language chosen inside the app.
 *
 * An Activity is already wrapped by [LocaleHelper.onAttach], but the application context used by
 * workers, notifications, widgets and exporters follows the *system* language. Code outside
 * composition must read strings through this function. It has no side effects: it neither persists
 * the language nor changes the process default locale.
 */
fun Context.localizedResources(): Resources = localizedResources(LocaleHelper.getLanguage(this))

/**
 * Resources in a given language, whatever the app or system language is. Needed where both
 * languages are written at once, such as notifications stored with a Persian and an English text.
 */
fun Context.localizedResources(language: String): Resources {
    val locale = Locale(language)
    if (resources.configuration.locales[0]?.language == locale.language) return resources
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    return createConfigurationContext(configuration).resources
}
