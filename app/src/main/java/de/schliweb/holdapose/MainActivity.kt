// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.schliweb.holdapose.core.Course
import de.schliweb.holdapose.core.Exercise
import de.schliweb.holdapose.core.OwnPlan
import de.schliweb.holdapose.core.Plan
import de.schliweb.holdapose.core.Training

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Tongue.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The volume keys belong to the counting, also while nothing sounds.
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            Look { App { isChangingConfigurations } }
        }
    }
}

@Composable
private fun App(model: TrainingModel = viewModel(), turning: () -> Boolean) {
    // Nobody trains with the app out of sight.
    val context = LocalContext.current
    LifecycleStartEffect(Unit) {
        // What the other devices have done meanwhile.
        FolderSync.start(context)
        onStopOrDispose { if (!turning()) model.pause() }
    }
    val book by context.history.book.collectAsStateWithLifecycle()
    val chosen = model.plan
    val run = model.run
    val draft = model.draft
    // An own training as it is now: another device may have changed or deleted it. Not while it is trained.
    val plan = if (chosen is OwnPlan && run == null) book.plans.firstOrNull { it.id == chosen.id && it.exercises.isNotEmpty() } else chosen
    when {
        model.history -> HistoryScreen { model.history = false }
        draft != null -> EditScreen(draft, { model.draft = null }, model::keep) { model.keep(it.removed()) }
        plan == null -> PlansScreen({ model.history = true }, { model.draft = Draft(null) }) { model.plan = it }
        run == null -> PlanScreen(plan, { model.plan = null }, { model.draft = Draft(it) }) { model.start(plan) }
        else -> TrainingScreen(plan, run.course, model)
    }
}

@Composable
private fun PlansScreen(onHistory: () -> Unit, onNew: () -> Unit, onPlan: (Training) -> Unit) {
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var languages by rememberSaveable { mutableStateOf(false) }
    var devices by rememberSaveable { mutableStateOf(false) }
    val store = LocalContext.current.history
    val book by store.book.collectAsStateWithLifecycle()
    val unsaved by store.failed.collectAsStateWithLifecycle()
    val sync by FolderSync.state.collectAsStateWithLifecycle()
    val own = book.plans.filter { it.exercises.isNotEmpty() }.sortedBy { it.name.lowercase() }
    page?.let { PageDialog(it) { page = null } }
    if (languages) LanguageDialog { languages = false }
    if (devices) DevicesDialog { devices = false }
    Scaffold(topBar = { TopBar(onNew, onHistory, { devices = true }, { languages = true }) { page = it } }) { edges ->
        LazyColumn(
            Modifier.fillMaxSize().padding(edges).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // What went wrong is said where it is seen, not only where somebody has to look for it.
            if (store.damaged) item { Notice(stringResource(R.string.history_damaged)) }
            if (unsaved) item { Notice(stringResource(R.string.not_saved)) }
            if (sync.failed || sync.broken != null || sync.newer) {
                item { SyncNotices(sync) { PlainButton(stringResource(R.string.sync_title)) { devices = true } } }
            }
            item {
                Column(Modifier.padding(start = 16.dp, top = 8.dp), Arrangement.spacedBy(8.dp)) {
                    LatelyLine(Modifier.clickable(onClick = onHistory))
                    Caption(stringResource(R.string.trainings))
                }
            }
            items(own + Plan.entries, { it.id }) { plan ->
                Area(onClick = { onPlan(plan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                            Text(plan.title.text(language), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            plan.about?.let { Text(it.text(language)) }
                            Caption(size(plan), Modifier.padding(top = 4.dp))
                        }
                        FigureView(
                            plan.sign.figure, null, MaterialTheme.colorScheme.surfaceContainer, Modifier.size(104.dp, 72.dp),
                        )
                    }
                }
            }
            item { PlainButton(stringResource(R.string.put_together), onClick = onNew) }
            item { Caption(stringResource(R.string.advice), Modifier.padding(16.dp, 8.dp)) }
        }
    }
}

/** What stands for the whole plan in the list. */
private val Training.sign
    get() = when (this) {
        Plan.WARM_UP -> Exercise.MARCH
        Plan.CORE -> Exercise.BRIDGE
        Plan.BACK -> Exercise.CAT_COW
        Plan.STRONG -> Exercise.PLANK
        Plan.SHOULDERS -> Exercise.SIDE_RAISE
        else -> exercises.first()
    }

@Composable
fun size(plan: Training): String {
    val seconds = (remember(plan) { Course(plan.steps) }.end / 1000).toInt()
    return pluralStringResource(R.plurals.size, plan.exercises.size, plan.exercises.size, seconds / 60, seconds % 60)
}

@Composable
private fun PlanScreen(plan: Training, onBack: () -> Unit, onEdit: (OwnPlan) -> Unit, onStart: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(topBar = { BackBar(plan.title.text(language), onBack) }) { edges ->
        Column(Modifier.fillMaxSize().padding(edges).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            Button(onStart, Modifier.fillMaxWidth().height(64.dp), shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.start), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.caution?.let { item { Notice(it.text(language)) } }
                item {
                    Column(Modifier.padding(16.dp, 8.dp), Arrangement.spacedBy(4.dp)) {
                        Caption(size(plan))
                        Caption(stringResource(R.string.advice))
                        if (plan is OwnPlan) PlainButton(stringResource(R.string.edit)) { onEdit(plan) }
                    }
                }
                itemsIndexed(plan.exercises) { i, exercise ->
                    Area {
                        FigureView(
                            exercise.figure, null, MaterialTheme.colorScheme.surfaceContainer,
                            Modifier.fillMaxWidth().height((exercise.figure.height * 1.7f).dp),
                        )
                        Text(
                            "${i + 1}. ${exercise.title.text(language)}", Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        )
                        Text(exercise.how.text(language))
                        if (exercise.twoSided) Caption(stringResource(R.string.both_sides))
                    }
                }
            }
        }
    }
}

/** White paper on the grey screen. */
@Composable
fun Area(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(ROUND)).background(MaterialTheme.colorScheme.surfaceContainer)
        .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)).padding(16.dp),
    Arrangement.spacedBy(4.dp),
    content = content,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackBar(title: String, onBack: () -> Unit) = TopAppBar(
    title = { Text(title, fontWeight = FontWeight.Bold) },
    navigationIcon = { IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) } },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(onNew: () -> Unit, onHistory: () -> Unit, onDevices: () -> Unit, onLanguage: () -> Unit, onPage: (Page) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TopAppBar(
        title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
        actions = {
            IconButton({ open = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.menu)) }
            DropdownMenu(open, { open = false }) {
                val entries = listOf(
                    R.string.new_training to onNew, R.string.history to onHistory, R.string.sync_title to onDevices,
                    R.string.menu_language to onLanguage,
                )
                for ((title, action) in entries) {
                    DropdownMenuItem({ Text(stringResource(title)) }, {
                        open = false
                        action()
                    })
                }
                for (page in Page.entries) {
                    DropdownMenuItem({ Text(stringResource(page.title)) }, {
                        open = false
                        onPage(page)
                    })
                }
            }
        },
    )
}
