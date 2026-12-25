// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import java.util.Locale

enum class Language(val code: String) {
    GERMAN("de"), ENGLISH("en");

    val locale: Locale get() = Locale.forLanguageTag(code)

    companion object {
        fun of(code: String) = entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

/** The same in every language. */
class Words(private val german: String, private val english: String) {
    fun text(language: Language) = if (language == Language.GERMAN) german else english
}

/** The left or right of the one who trains. */
enum class Side { LEFT, RIGHT }
