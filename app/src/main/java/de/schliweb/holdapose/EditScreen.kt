// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.schliweb.holdapose.core.Exercise
import de.schliweb.holdapose.core.OwnPlan
import de.schliweb.holdapose.core.Plan

/** One place in the training. The [key] stays with it when it moves; the same exercise may be there twice. */
class Chosen(val key: Int, val exercise: Exercise)

/** An own training while it is being put together; [before] is null for a new one. */
class Draft(val before: OwnPlan?, name: String = before?.name.orEmpty(), exercises: List<Exercise> = before?.exercises.orEmpty()) {
    var name by mutableStateOf(name)
    var adding by mutableStateOf(false)
    private var keys = 0
    val chosen = exercises.map { Chosen(keys++, it) }.toMutableStateList()
    private val base = before ?: OwnPlan(randomId(), 0, emptyList(), "")

    val changed get() = name != before?.name.orEmpty() || chosen.map { it.exercise } != before?.exercises.orEmpty()

    fun add(exercise: Exercise) {
        chosen += Chosen(keys++, exercise)
    }

    fun move(from: Int, to: Int) = chosen.add(to, chosen.removeAt(from))

    /** [unnamed] is the name if none was typed. */
    fun plan(unnamed: String) = base.edited(chosen.map { it.exercise }, OwnPlan.tidy(name).ifEmpty { unnamed })
}

@Composable
fun EditScreen(draft: Draft, onClose: () -> Unit, onSave: (OwnPlan) -> Unit, onRemove: (OwnPlan) -> Unit) {
    if (draft.adding) return AddScreen(draft)
    var leaving by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val back = { if (draft.changed) leaving = true else onClose() }
    BackHandler(onBack = back)
    if (leaving) Question(R.string.discard_title, R.string.discard, R.string.go_on_editing, { leaving = false }, onClose)
    if (removing) Question(R.string.remove_title, R.string.remove, R.string.keep, { removing = false }) { draft.before?.let(onRemove) }
    val unnamed = stringResource(R.string.own_training)
    val plan = draft.plan(unnamed)
    Scaffold(topBar = { BackBar(stringResource(if (draft.before == null) R.string.new_training else R.string.edit), back) }) { edges ->
        LazyColumn(
            Modifier.fillMaxSize().padding(edges).imePadding().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item("name") {
                OutlinedTextField(
                    draft.name, { draft.name = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.name)) }, placeholder = { Text(unnamed) },
                )
            }
            plan.caution?.let { item("caution") { Notice(it.text(language)) } }
            item("size") {
                Caption(
                    if (draft.chosen.isEmpty()) stringResource(R.string.nothing_chosen) else size(plan),
                    Modifier.padding(start = 16.dp, top = 8.dp),
                )
            }
            itemsIndexed(draft.chosen, { _, it -> it.key }) { i, it ->
                val title = it.exercise.title.text(language)
                Area(Modifier.animateItem()) {
                    // A smaller figure leaves room for tools large enough not to miss.
                    ExerciseRow("${i + 1}. $title", it.exercise, DpSize(48.dp, 36.dp)) {
                        Tool(R.drawable.ic_up, stringResource(R.string.up, title), i > 0) { draft.move(i, i - 1) }
                        Tool(R.drawable.ic_down, stringResource(R.string.down, title), i < draft.chosen.lastIndex) { draft.move(i, i + 1) }
                        Tool(R.drawable.ic_delete, stringResource(R.string.take_out, title)) { draft.chosen.remove(it) }
                    }
                }
            }
            item("buttons") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                    PlainButton(stringResource(R.string.add)) { draft.adding = true }
                    MainButton(stringResource(R.string.save), enabled = draft.chosen.isNotEmpty()) {
                        // Nothing changed: no new state that would push aside what another device has changed.
                        if (draft.changed) onSave(plan) else onClose()
                    }
                }
            }
            if (draft.before != null) item("remove") { PlainButton(stringResource(R.string.remove_own)) { removing = true } }
        }
    }
}

/** All exercises, each once, in the order of the plans; a tap puts one at the end. */
@Composable
private fun AddScreen(draft: Draft) {
    val close = { draft.adding = false }
    BackHandler(onBack = close)
    Scaffold(
        topBar = { BackBar(stringResource(R.string.add), close) },
        bottomBar = {
            // Above the buttons of the system, and beside the camera.
            val free = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(free).padding(16.dp, 8.dp),
                Arrangement.SpaceBetween, Alignment.CenterVertically,
            ) {
                Caption(stringResource(R.string.chosen, draft.chosen.size))
                MainButton(stringResource(R.string.done), onClick = close)
            }
        },
    ) { edges ->
        LazyColumn(
            Modifier.fillMaxSize().padding(edges).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val seen = mutableSetOf<Exercise>()
            for (plan in Plan.entries) {
                item(plan.name) { Caption(plan.title.text(language), Modifier.padding(start = 16.dp, top = 12.dp)) }
                items(plan.exercises.filter(seen::add), { it.name }) { exercise ->
                    val times = draft.chosen.count { it.exercise == exercise }
                    Area(onClick = { draft.add(exercise) }) {
                        ExerciseRow(exercise.title.text(language), exercise, DpSize(64.dp, 48.dp)) {
                            if (times > 0) {
                                Text(
                                    stringResource(R.string.times, times),
                                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(title: String, exercise: Exercise, figure: DpSize, tools: @Composable () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FigureView(exercise.figure, null, MaterialTheme.colorScheme.surfaceContainer, Modifier.size(figure))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            if (exercise.twoSided) Caption(stringResource(R.string.both_sides_short))
        }
        Row(verticalAlignment = Alignment.CenterVertically) { tools() }
    }

@Composable
private fun Tool(icon: Int, text: String, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) { Icon(painterResource(icon), text) }

@Composable
private fun Question(title: Int, yes: Int, no: Int, onNo: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onNo,
    title = { Text(stringResource(title)) },
    confirmButton = { MainButton(stringResource(yes), onClick = onYes) },
    dismissButton = { PlainButton(stringResource(no), onClick = onNo) },
)
