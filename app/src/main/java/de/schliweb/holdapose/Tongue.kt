// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import de.schliweb.holdapose.core.Language
import java.util.IllformedLocaleException
import java.util.Locale

/** Which language the app speaks. From Android 13 on the system keeps the choice, before that the app does. */
object Tongue {
    private const val CHOSEN = "language"
    private val bySystem = Build.VERSION.SDK_INT >= 33

    private fun settings(context: Context) =
        context.getSharedPreferences("language", Context.MODE_PRIVATE)

    /** Null: like the phone. */
    fun chosen(context: Context): Language? = when {
        !bySystem -> settings(context).getString(CHOSEN, null)?.let(Language::of)
        else -> context.getSystemService(LocaleManager::class.java).applicationLocales
            .takeUnless { it.isEmpty }?.let { Language.of(it[0].language) }
    }

    /** Returns whether the caller has to start its screen again; otherwise the system does. */
    fun choose(context: Context, language: Language?): Boolean {
        if (bySystem) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                if (language == null) LocaleList.getEmptyLocaleList() else LocaleList(language.locale)
            return false
        }
        settings(context).edit().putString(CHOSEN, language?.code).commit()
        return true
    }

    /** [context] with texts in the chosen language. */
    fun wrap(context: Context): Context {
        val chosen = if (bySystem) null else chosen(context)
        if (chosen == null) return context
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(LocaleList(chosen.locale))
        return context.createConfigurationContext(configuration)
    }

    /** [language] as it is written where the phone is at home: dates and times follow the country, not only the language. */
    fun locale(context: Context, language: Language): Locale {
        val phone = if (bySystem) {
            context.getSystemService(LocaleManager::class.java).systemLocales.takeUnless { it.isEmpty }?.get(0) ?: Locale.getDefault()
        } else {
            Resources.getSystem().configuration.locales[0]
        }
        if (phone.language == language.code) return phone
        return try {
            Locale.Builder().setLanguage(language.code).setRegion(phone.country).build()
        } catch (_: IllformedLocaleException) {
            language.locale
        }
    }

    /** The language of the texts, so that everything is in the same one. */
    fun of(context: Context): Language = Language.of(wrap(context).getString(R.string.language))
}

private val LocalLanguage = staticCompositionLocalOf<Language> { error("outside of Look") }

/** The language of this screen. */
val language: Language @Composable get() = LocalLanguage.current

@Composable
fun WithLanguage(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLanguage provides Tongue.of(LocalContext.current), content = content)
