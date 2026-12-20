package com.danymaxapps.navegadorbro.i18n

import java.util.Locale

enum class BroLang(val code: String, val tag: String) {
    ES("es", "es-ES"),
    EN("en", "en-US"),
    FR("fr", "fr-FR"),
}

/**
 * Lightweight 3-language (ES / EN / FR) localization helper for Navegador Bro.
 * Automatically follows the device / Android 13+ per-app locale.
 */
object BroI18n {
    fun currentLang(): BroLang = when (Locale.getDefault().language.lowercase()) {
        "es" -> BroLang.ES
        "fr" -> BroLang.FR
        else -> BroLang.EN
    }

    fun locale(): Locale = Locale.forLanguageTag(currentLang().tag)

    fun tr(es: String, en: String, fr: String = en): String = when (currentLang()) {
        BroLang.ES -> es
        BroLang.EN -> en
        BroLang.FR -> fr
    }
}
