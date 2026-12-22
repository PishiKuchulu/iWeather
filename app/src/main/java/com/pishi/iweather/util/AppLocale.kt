package com.pishi.iweather.util

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList

/**
 * SET-03: Android 13+ per-app language integration without AppCompat.
 *
 * The framework [LocaleManager] is the system-side store: with
 * `android:localeConfig` in the manifest, system Settings shows this app's
 * language picker, and [apply] keeps it equal to the in-app choice.
 * [systemLang] reads it back so a change made in system Settings is adopted
 * by the app on next start/resume.
 *
 * Platform limits, honestly: below API 33 there is no system per-app language
 * UI at all, so only the in-app setting exists there. The framework locale
 * also only drives resource resolution; this app's Compose strings come from
 * [AppSettings], which is why both directions sync through the settings store
 * instead of relying on resource recreation.
 */
object AppLocale {

    fun tagFor(lang: Lang): String = when (lang) {
        Lang.FA -> "fa"
        Lang.EN -> "en"
    }

    /** "fa", "fa-IR", "en-US" -> Lang; anything else (or empty) -> null. Pure. */
    fun langForTag(tag: String?): Lang? = when (tag?.substringBefore('-')?.lowercase()) {
        "fa" -> Lang.FA
        "en" -> Lang.EN
        else -> null
    }

    /** The language the user picked for this app in system Settings, if any. */
    fun systemLang(context: Context): Lang? {
        if (Build.VERSION.SDK_INT < 33) return null
        val manager = context.getSystemService(LocaleManager::class.java) ?: return null
        val locales = runCatching { manager.applicationLocales }.getOrNull() ?: return null
        if (locales.isEmpty) return null
        return langForTag(locales[0]?.toLanguageTag())
    }

    /** Push the in-app choice to the system store; no-op below API 33 or when already equal. */
    fun apply(context: Context, lang: Lang) {
        if (Build.VERSION.SDK_INT < 33) return
        if (systemLang(context) == lang) return
        val manager = context.getSystemService(LocaleManager::class.java) ?: return
        runCatching {
            manager.applicationLocales = LocaleList.forLanguageTags(tagFor(lang))
        }
    }
}
