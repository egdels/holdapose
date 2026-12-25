// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.util.AtomicFile
import android.util.Log
import de.schliweb.holdapose.core.Session
import de.schliweb.holdapose.core.export
import de.schliweb.holdapose.core.imported
import de.schliweb.holdapose.core.merged
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** All trainings, in one file that is replaced as a whole. */
class HistoryStore(private val folder: File) {
    private val file = AtomicFile(File(folder, "history.txt"))
    private val state = MutableStateFlow(read())
    val sessions: StateFlow<List<Session>> = state

    private fun read(): List<Session> = try {
        imported(file.readFully().toString(Charsets.UTF_8))
    } catch (_: FileNotFoundException) {
        emptyList()
    } catch (e: IllegalArgumentException) {
        // Never overwrite what cannot be read.
        Log.e("HoldAPose", "history.txt cannot be read, kept aside", e)
        file.baseFile.copyTo(File(folder, "history-${System.currentTimeMillis()}.broken"))
        emptyList()
    }

    /** What is here already stays, unless one of [sessions] is newer. */
    @Synchronized
    fun merge(sessions: List<Session>) {
        val all = merged(state.value, sessions)
        if (all == state.value) return
        state.value = all
        try {
            write(export(all))
        } catch (e: IOException) {
            // No reason to end a training. The next change writes it all again.
            Log.e("HoldAPose", "history.txt cannot be written", e)
        }
    }

    private fun write(text: String) {
        val out = file.startWrite()
        try {
            out.write(text.toByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }
}
