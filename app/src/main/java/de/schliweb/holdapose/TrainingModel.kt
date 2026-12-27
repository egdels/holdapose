// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import de.schliweb.holdapose.core.Book
import de.schliweb.holdapose.core.Course
import de.schliweb.holdapose.core.Exercise
import de.schliweb.holdapose.core.OwnPlan
import de.schliweb.holdapose.core.Plan
import de.schliweb.holdapose.core.Run
import de.schliweb.holdapose.core.Session
import de.schliweb.holdapose.core.Training
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What is on the screen; goes on when the device is turned. If the system ends the app while it is out of
 * sight, [saved] brings back where it was: a training under way is then paused.
 */
class TrainingModel(private val app: Application, saved: SavedStateHandle) : AndroidViewModel(app) {
    var history by mutableStateOf(false)
    /** Null: the list of all plans. */
    var plan by mutableStateOf<Training?>(null)
    /** The own training that is being put together. */
    var draft by mutableStateOf<Draft?>(null)
    var run by mutableStateOf<Run?>(null)
        private set
    /** Milliseconds since the start, without what was paused. */
    var time by mutableLongStateOf(0)
        private set
    var paused by mutableStateOf(false)
        private set
    private var player: Player? = null
    private var clock: Job? = null
    /** The training under way, as it is remembered. */
    private var session: Session? = null

    init {
        saved.get<Bundle>(STATE)?.let(::restore)
        saved.setSavedStateProvider(STATE, ::state)
    }

    private fun now() = SystemClock.elapsedRealtime()

    private fun state() = Bundle().apply {
        putBoolean(HISTORY, history)
        putString(PLAN, plan?.id)
        draft?.let {
            putBundle(DRAFT, Bundle().apply {
                putString(PLAN, it.before?.id)
                putString(NAME, it.name)
                putStringArrayList(CHOSEN, ArrayList(it.chosen.map { chosen -> chosen.exercise.name }))
                putBoolean(ADDING, it.adding)
            })
        }
        val run = run
        val session = session
        if (run != null && session != null && time < run.course.end) {
            putBundle(RUN, Bundle().apply {
                putLong(TIME, run.time(now()))
                putIntArray(SKIPPED, run.skippedSoFar.toIntArray())
                putString(SESSION, session.toString())
            })
        }
    }

    private fun restore(state: Bundle) {
        val own = app.history.book.value.plans
        history = state.getBoolean(HISTORY)
        val plan = state.getString(PLAN)?.let { id ->
            Plan.entries.firstOrNull { it.name == id } ?: own.firstOrNull { it.id == id && it.exercises.isNotEmpty() }
        }
        this.plan = plan
        state.getBundle(DRAFT)?.let { kept ->
            val chosen = kept.getStringArrayList(CHOSEN).orEmpty().mapNotNull { name -> Exercise.entries.firstOrNull { it.name == name } }
            draft = Draft(own.firstOrNull { it.id == kept.getString(PLAN) && !it.removed }, kept.getString(NAME).orEmpty(), chosen)
                .also { it.adding = kept.getBoolean(ADDING) }
        }
        val kept = state.getBundle(RUN) ?: return
        val session = kept.getString(SESSION)?.let { runCatching { Session.of(it) }.getOrNull() }
        if (plan == null || session == null) return
        val course = Course(plan.steps)
        // Another device may have changed the plan meanwhile; then it begins again.
        val time = kept.getLong(TIME).takeIf { it < course.end && session.of == plan.exercises.size } ?: return
        player = Player()
        run = Run(course, null, time, kept.getIntArray(SKIPPED)?.toSet().orEmpty())
        this.time = time
        this.session = session
        paused = true
    }

    fun start(plan: Training) {
        stop()
        this.plan = plan
        player = Player()
        run = Run(Course(plan.steps), now())
        time = 0
        session = Session(
            randomId(), LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES), plan.id, 0, plan.exercises.size,
            (plan as? OwnPlan)?.name.orEmpty(),
        )
        paused = false
        tick()
    }

    private fun tick() {
        clock?.cancel()
        clock = viewModelScope.launch {
            val run = run ?: return@launch
            while (time < run.course.end) {
                step(run)
                delay(30)
            }
            FolderSync.start(app)
        }
    }

    /** What has become due since the last time. */
    private fun step(run: Run) {
        run.due(now())?.let { player?.play(it) }
        time = run.time(now())
        remember(run)
    }

    /** After every finished exercise, so that nothing is lost, however the training ends. */
    private fun remember(run: Run) {
        val before = session ?: return
        val done = run.done(now())
        if (done <= before.done) return
        session = before.copy(done = done).also { app.history.merge(Book(listOf(it))) }
    }

    /** Puts [plan] in place of the one with its id. */
    fun keep(plan: OwnPlan) {
        val stored = app.history.book.value.plans.firstOrNull { it.id == plan.id }
        // Another device may have changed or deleted it while it was open here. What was just decided here counts.
        val mine = when {
            plan.removed || stored == null -> plan
            stored.removed -> plan.copy(id = randomId(), revision = 1)
            else -> plan.copy(revision = maxOf(plan.revision, stored.revision + 1))
        }
        app.history.merge(Book(plans = listOf(mine)))
        this.plan = mine.takeUnless { it.removed }
        draft = null
        FolderSync.start(app)
    }

    fun pause() {
        val run = run ?: return
        if (time >= run.course.end || paused) return
        clock?.cancel()
        step(run)
        // Just over: then it is finished, with its sound and its last exercise, and not paused.
        if (time >= run.course.end) return FolderSync.start(app)
        run.pause(now())
        time = run.time(now())
        paused = true
    }

    fun resume() {
        run?.resume(now())
        paused = false
        tick()
    }

    /** Goes on, too: whoever skips wants to train. */
    fun skip() {
        run?.skip(now())
        resume()
    }

    fun stop() {
        clock?.cancel()
        player?.release()
        player = null
        run = null
        if (session != null) FolderSync.start(app)
        session = null
    }

    override fun onCleared() = stop()

    private companion object {
        const val STATE = "state"
        const val HISTORY = "history"
        const val PLAN = "plan"
        const val DRAFT = "draft"
        const val NAME = "name"
        const val CHOSEN = "chosen"
        const val ADDING = "adding"
        const val RUN = "run"
        const val TIME = "time"
        const val SKIPPED = "skipped"
        const val SESSION = "session"
    }
}
