// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The folder that several devices share. */
@Composable
fun DevicesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state by FolderSync.state.collectAsStateWithLifecycle()
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder: Uri? ->
        if (folder != null) FolderSync.choose(context, folder)
    }
    var noChooser by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sync_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sync_explained))
                state.folder?.let { Text(stringResource(R.string.sync_folder, it)) }
                state.read?.let { Caption(stringResource(R.string.sync_state, it.format(clock()), state.others)) }
                SyncNotices(state)
                if (noChooser) Notice(stringResource(R.string.sync_no_chooser))
                PlainButton(stringResource(R.string.sync_choose)) {
                    try {
                        choose.launch(null)
                    } catch (_: ActivityNotFoundException) {
                        noChooser = true
                    }
                }
                if (state.folder != null) {
                    PlainButton(stringResource(R.string.sync_stop)) { FolderSync.choose(context, null) }
                }
            }
        },
        confirmButton = { MainButton(stringResource(R.string.close), onClick = onDismiss) },
    )
}

/** What is wrong with the folder, if anything; [change] is what can be done about it. */
@Composable
fun SyncNotices(state: SyncState, change: (@Composable () -> Unit)? = null) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (state.failed) Notice(stringResource(R.string.sync_failed), change)
    state.broken?.let { Notice(stringResource(R.string.sync_broken, it), change) }
    if (state.newer) Notice(stringResource(R.string.sync_newer), change)
}
