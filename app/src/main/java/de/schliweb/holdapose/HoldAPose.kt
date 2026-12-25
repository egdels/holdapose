// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.app.Application
import android.content.Context

class HoldAPose : Application() {
    val history by lazy { HistoryStore(filesDir) }
}

val Context.history get() = (applicationContext as HoldAPose).history
