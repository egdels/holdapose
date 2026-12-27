// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.schliweb.holdapose.core.Book
import de.schliweb.holdapose.core.Plan
import de.schliweb.holdapose.core.Session
import de.schliweb.holdapose.core.byDay
import de.schliweb.holdapose.core.lately
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The time of day as the phone writes it: in the app's language, but with 12 or 24 hours as set there. */
@Composable
fun clock(): DateTimeFormatter {
    val context = LocalContext.current
    val locale = Tongue.locale(context, language)
    val hours = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    return remember(locale, hours) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, hours), locale) }
}

/** "today", "yesterday", or the date. */
@Composable
private fun day(date: LocalDate): String = when (LocalDate.now().toEpochDay() - date.toEpochDay()) {
    0L -> stringResource(R.string.today)
    1L -> stringResource(R.string.yesterday)
    else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Tongue.locale(LocalContext.current, language)))
}

/** One quiet line; nothing before the first training. */
@Composable
fun LatelyLine(modifier: Modifier) {
    val book by LocalContext.current.history.book.collectAsStateWithLifecycle()
    val lately = lately(book.sessions, LocalDate.now()) ?: return
    Caption(
        if (lately.week == 0) stringResource(R.string.last_training, day(lately.last))
        else pluralStringResource(R.plurals.this_week, lately.week, lately.week, day(lately.last)),
        modifier,
    )
}

@Composable
fun HistoryScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val book by context.history.book.collectAsStateWithLifecycle()
    val days = remember(book) { byDay(book.sessions) }
    // By its uid, to outlive a turn of the device.
    var remove by rememberSaveable { mutableStateOf<String?>(null) }
    book.sessions.firstOrNull { it.uid == remove && !it.removed }?.let { session ->
        AlertDialog(
            onDismissRequest = { remove = null },
            title = { Text(stringResource(R.string.remove_title)) },
            text = { Text(title(session) + "\n" + about(session)) },
            confirmButton = {
                MainButton(stringResource(R.string.remove)) {
                    context.history.merge(Book(listOf(session.removed())))
                    FolderSync.start(context)
                    remove = null
                }
            },
            dismissButton = { PlainButton(stringResource(R.string.keep)) { remove = null } },
        )
    }
    Scaffold(topBar = { BackBar(stringResource(R.string.history), onBack) }) { edges ->
        LazyColumn(
            Modifier.fillMaxSize().padding(edges).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (days.isEmpty()) item { Text(stringResource(R.string.history_empty), Modifier.padding(16.dp)) }
            for ((date, those) in days) {
                item(date.toString()) { Caption(day(date), Modifier.padding(start = 16.dp, top = 12.dp)) }
                items(those, { it.uid }) { session ->
                    Area {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                                Text(title(session), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Caption(about(session))
                            }
                            IconButton({ remove = session.uid }) {
                                Icon(
                                    painterResource(R.drawable.ic_delete), stringResource(R.string.remove),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A plan that only a newer HoldAPose on another device knows has no name here. */
@Composable
private fun title(session: Session) =
    Plan.entries.firstOrNull { it.name == session.plan }?.title?.text(language) ?: session.title.ifEmpty { stringResource(R.string.other_training) }

@Composable
private fun about(session: Session) =
    stringResource(R.string.session, session.start?.format(clock()).orEmpty(), session.done, session.of)
