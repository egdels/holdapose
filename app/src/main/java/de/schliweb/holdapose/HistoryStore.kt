// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.util.AtomicFile
import android.util.Log
import de.schliweb.holdapose.core.Book
import de.schliweb.holdapose.core.export
import de.schliweb.holdapose.core.imported
import de.schliweb.holdapose.core.merged
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** All trainings done and put together, in one file that is replaced as a whole. */
class HistoryStore(private val folder: File) {
    private val file = AtomicFile(File(folder, "history.txt"))

    /** The file could not be read: this device begins anew, and the folder for several devices may bring it back. */
    var damaged = false
        private set
    private val state = MutableStateFlow(read())
    val book: StateFlow<Book> = state

    /** What the file holds. */
    @Volatile
    private var written = state.value
    private val unsaved = MutableStateFlow(false)

    /** The last change is not in the file, perhaps because the storage is full. */
    val failed: StateFlow<Boolean> = unsaved

    // One after the other, and not on the thread that draws and counts.
    private val writer = Executors.newSingleThreadExecutor()

    private fun read(): Book = try {
        imported(file.readFully().toString(Charsets.UTF_8))
    } catch (_: FileNotFoundException) {
        Book()
    } catch (e: IOException) {
        aside(e)
    } catch (e: IllegalArgumentException) {
        aside(e)
    }

    /** Never overwrite what cannot be read. */
    private fun aside(e: Exception): Book {
        Log.e("HoldAPose", "history.txt cannot be read, kept aside", e)
        damaged = true
        try {
            file.baseFile.copyTo(File(folder, "history-${System.currentTimeMillis()}.broken"))
        } catch (e: IOException) {
            Log.e("HoldAPose", "history.txt cannot be kept aside", e)
        }
        return Book()
    }

    /** What is here already stays, unless what is in [other] is newer. The file follows at once, on a thread of its own. */
    fun merge(other: Book) {
        synchronized(this) { state.value = merged(state.value, other) }
        // Also what could not be written the last time.
        if (state.value != written) writer.execute(::save)
    }

    private fun save() {
        val all = state.value
        if (all == written) return
        try {
            write(export(all))
            written = all
            unsaved.value = false
        } catch (e: IOException) {
            // No reason to end a training. The next call writes it all again.
            Log.e("HoldAPose", "history.txt cannot be written", e)
            unsaved.value = true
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
