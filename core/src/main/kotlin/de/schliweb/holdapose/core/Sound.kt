// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

private class Note(val hertz: Double, val start: Double, val seconds: Double)

private fun notes(cue: Cue) = when (cue) {
    Cue.COUNT -> listOf(Note(660.0, 0.0, 0.18))
    Cue.BEGIN -> listOf(Note(1320.0, 0.0, 0.7))
    Cue.END -> listOf(Note(880.0, 0.0, 0.3), Note(587.0, 0.2, 0.6))
    Cue.FINISH -> listOf(Note(660.0, 0.0, 0.4), Note(880.0, 0.2, 0.4), Note(1320.0, 0.4, 1.2))
}

/** The sound of [cue], computed, so that there is no file: one channel of 16 bits. */
fun sound(cue: Cue, rate: Int): ShortArray {
    val notes = notes(cue)
    // Some devices swallow what is very short.
    val length = maxOf(0.4, notes.maxOf { it.start + it.seconds })
    return ShortArray((length * rate).toInt()) { i ->
        val value = notes.sumOf { note ->
            val t = i.toDouble() / rate - note.start
            if (t < 0 || t >= note.seconds) return@sumOf 0.0
            // Soft at both ends, or it clicks.
            val swell = min(1.0, t / 0.008) * min(1.0, (note.seconds - t) / 0.03) * exp(-3 * t / note.seconds)
            swell * (sin(2 * PI * note.hertz * t) + 0.25 * sin(4 * PI * note.hertz * t))
        }
        (value * 0.55 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
    }
}
