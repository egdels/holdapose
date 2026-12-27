// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.app.Application
import android.content.Context
import kotlin.concurrent.thread

class HoldAPose : Application() {
    val history by lazy { HistoryStore(filesDir) }

    override fun onCreate() {
        super.onCreate()
        // Read before the first screen asks for it, and not on its thread.
        thread(name = "history") { history }
    }
}

val Context.history get() = (applicationContext as HoldAPose).history
