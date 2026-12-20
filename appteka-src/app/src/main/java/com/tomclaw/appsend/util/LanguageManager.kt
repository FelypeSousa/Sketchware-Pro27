package com.tomclaw.appsend.util

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * App language system (Forge): Portuguese, English, Russian and
 * Simplified Chinese, fully separated — every screen uses string
 * resources, so switching the locale switches the whole app.
 * Empty tag means "follow the phone".
 */
object LanguageManager {

    const val SYSTEM = ""
    const val PORTUGUESE = "pt-BR"
    const val ENGLISH = "en"
    const val RUSSIAN = "ru"
    const val CHINESE = "zh-CN"

    val options = listOf(SYSTEM, PORTUGUESE, ENGLISH, RUSSIAN, CHINESE)

    fun currentTag(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return SYSTEM
        val tag = locales[0]?.toLanguageTag() ?: return SYSTEM
        return when {
            tag.startsWith("pt") -> PORTUGUESE
            tag.startsWith("en") -> ENGLISH
            tag.startsWith("ru") -> RUSSIAN
            tag.startsWith("zh") -> CHINESE
            else -> tag
        }
    }

    fun apply(tag: String) {
        val locales = if (tag.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
