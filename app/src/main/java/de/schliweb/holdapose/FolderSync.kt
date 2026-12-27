// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import de.schliweb.holdapose.core.Book
import de.schliweb.holdapose.core.NewerException
import de.schliweb.holdapose.core.PATIENCE
import de.schliweb.holdapose.core.export
import de.schliweb.holdapose.core.imported
import de.schliweb.holdapose.core.merged
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [read] is null until the folder was read, or if that failed; [broken] is a file that stays unreadable;
 * [newer]: another device writes what only a newer HoldAPose reads.
 */
data class SyncState(
    val folder: String?, val read: LocalTime? = null, val others: Int = 0, val failed: Boolean = false, val broken: String? = null,
    val newer: Boolean = false,
)

private class SharedFile(val uri: Uri, val name: String, val changed: Long)

fun randomId() = UUID.randomUUID().toString().replace("-", "").take(12)

/**
 * The same trainings on several devices, through a folder that another app keeps equal. Taken over from
 * RingABell: every device writes one file of its own with all it knows and reads the others'. The files are
 * only copies: what counts is in [HistoryStore]. Nothing runs in the background, for nobody waits for it:
 * the folder is read when the app is opened, and written after every change.
 */
object FolderSync {
    private const val FOLDER = "folder"
    private const val DEVICE = "device"
    /** Since when a file is unreadable, by its name. */
    private const val UNREAD = "unread "
    /** Far more than anybody trains; a larger file is none of ours. */
    private const val LIMIT = 4 * 1024 * 1024
    private const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val FILE = Regex("holdapose-([0-9a-f]{12})\\.txt")

    private val scope = MainScope()
    private val mutex = Mutex()
    private val current = MutableStateFlow(SyncState(null))
    val state: StateFlow<SyncState> = current

    private fun preferences(context: Context) = context.getSharedPreferences("sync", Context.MODE_PRIVATE)

    private fun folder(context: Context): Uri? = preferences(context).getString(FOLDER, null)?.let(Uri::parse)

    /** Null: no more. The files in the folder stay. */
    fun choose(context: Context, folder: Uri?) {
        val resolver = context.contentResolver
        if (folder != null) {
            try {
                resolver.takePersistableUriPermission(folder, ACCESS)
            } catch (e: SecurityException) {
                // Not every app that offers folders lets them be kept. The one before stays.
                Log.w("HoldAPose", "folder cannot be kept: $folder", e)
                current.value = current.value.copy(failed = true)
                return
            }
        }
        folder(context)?.takeIf { it != folder }?.let {
            try {
                resolver.releasePersistableUriPermission(it, ACCESS)
            } catch (_: SecurityException) {
                // Already taken away.
            }
        }
        preferences(context).edit().putString(FOLDER, folder?.toString()).apply()
        current.value = SyncState(folder?.let(::name))
        start(context)
    }

    private fun name(folder: Uri) =
        DocumentsContract.getTreeDocumentId(folder).substringAfter(':').ifEmpty { folder.lastPathSegment.orEmpty() }

    /** Reads and writes, outliving the screen. */
    fun start(context: Context) {
        val app = context.applicationContext
        // Which folder it is, is known before it was read.
        folder(app)?.let { current.compareAndSet(SyncState(null), SyncState(name(it))) }
        scope.launch(Dispatchers.IO) { mutex.withLock { run(app) } }
    }

    private fun run(context: Context) {
        val folder = folder(context) ?: return
        val state = try {
            val files = list(context, folder)
            val own = device(context)
            val unread = mutableListOf<SharedFile>()
            var newer = false
            var others = 0
            // The own file, too: it brings back what this device has lost.
            val books = files.mapNotNull { (device, file) ->
                try {
                    read(context, file.uri).also { if (device != own) others++ }
                } catch (e: NewerException) {
                    Log.w("HoldAPose", "not yet understood: ${file.name}", e)
                    if (device != own) newer = true
                    null
                } catch (e: IOException) {
                    Log.w("HoldAPose", "not readable: ${file.name}", e)
                    if (device != own) unread += file
                    null
                } catch (e: IllegalArgumentException) {
                    Log.w("HoldAPose", "not understood: ${file.name}", e)
                    if (device != own) unread += file
                    null
                }
            }
            context.history.merge(books.fold(Book(), ::merged))
            write(context, folder, files[own]?.uri, "holdapose-$own.txt")
            SyncState(name(folder), LocalTime.now(), others, broken = lasting(context, unread), newer = newer)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w("HoldAPose", "folder not reachable", e)
            SyncState(name(folder), failed = true)
        }
        // Another one may have been chosen meanwhile.
        if (folder == folder(context)) current.value = state
    }

    /**
     * The first of [unread] that has been so for longer than [PATIENCE]: until then it may just be on its way.
     * The time a file says it was changed is not enough: some folders do not tell it, others keep an old one.
     */
    private fun lasting(context: Context, unread: List<SharedFile>): String? {
        val preferences = preferences(context)
        val now = System.currentTimeMillis()
        val names = unread.map { UNREAD + it.name }.toSet()
        val edit = preferences.edit()
        preferences.all.keys.filter { it.startsWith(UNREAD) && it !in names }.forEach(edit::remove)
        val lasting = unread.filter { file ->
            val key = UNREAD + file.name
            if (!preferences.contains(key)) edit.putLong(key, now)
            maxOf(preferences.getLong(key, now), file.changed) < now - PATIENCE.toMillis()
        }
        edit.apply()
        return lasting.minOfOrNull { it.name }
    }

    private fun device(context: Context): String {
        val preferences = preferences(context)
        return preferences.getString(DEVICE, null) ?: randomId().also {
            // On disk before a file has this name.
            preferences.edit().putString(DEVICE, it).commit()
        }
    }

    /** The devices' files by device. */
    private fun list(context: Context, folder: Uri): Map<String, SharedFile> {
        val children =
            DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_LAST_MODIFIED)
        val cursor = context.contentResolver.query(children, columns, null, null, null) ?: throw FileNotFoundException()
        return cursor.use {
            buildMap {
                while (it.moveToNext()) {
                    val device = FILE.matchEntire(it.getString(1).orEmpty())?.groupValues?.get(1) ?: continue
                    val uri = DocumentsContract.buildDocumentUriUsingTree(folder, it.getString(0))
                    put(device, SharedFile(uri, it.getString(1), it.getLong(2)))
                }
            }
        }
    }

    /** Fails if it cannot be read, perhaps because it is just being written: the next time sees it. */
    private fun read(context: Context, uri: Uri): Book = imported(text(context, uri))

    /** Whatever lies in the folder under such a name: never more than [LIMIT] of it is taken in. */
    private fun text(context: Context, uri: Uri): String =
        (context.contentResolver.openInputStream(uri) ?: throw IOException("cannot open $uri")).use {
            val all = ByteArrayOutputStream()
            val some = ByteArray(8192)
            while (true) {
                val count = it.read(some)
                if (count < 0) break
                all.write(some, 0, count)
                if (all.size() > LIMIT) throw IOException("too large: $uri")
            }
            all.toString(Charsets.UTF_8.name())
        }

    private fun write(context: Context, folder: Uri, existing: Uri?, name: String) {
        val text = export(context.history.book.value)
        // Unchanged files are left alone, so that the other app has nothing to do.
        val same = existing != null && try {
            text(context, existing) == text
        } catch (e: IOException) {
            false
        }
        if (same) return
        val resolver = context.contentResolver
        val file = existing ?: DocumentsContract.createDocument(
            resolver,
            DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder)),
            "text/plain", name,
        ) ?: throw IOException("cannot create $name")
        (resolver.openOutputStream(file, "wt") ?: throw IOException("cannot write $name")).use {
            it.write(text.toByteArray())
        }
    }
}
