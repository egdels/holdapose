// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.schliweb.holdapose.core.Course
import de.schliweb.holdapose.core.Plan
import de.schliweb.holdapose.core.Run
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What is on the screen; goes on when the device is turned. */
class TrainingModel : ViewModel() {
    /** Null: the list of all plans. */
    var plan by mutableStateOf<Plan?>(null)
    var run by mutableStateOf<Run?>(null)
        private set
    /** Milliseconds since the start, without what was paused. */
    var time by mutableLongStateOf(0)
        private set
    var paused by mutableStateOf(false)
        private set
    private var player: Player? = null
    private var clock: Job? = null

    private fun now() = SystemClock.elapsedRealtime()

    fun start(plan: Plan) {
        stop()
        player = Player()
        run = Run(Course(plan.steps), now())
        time = 0
        paused = false
        tick()
    }

    private fun tick() {
        clock?.cancel()
        clock = viewModelScope.launch {
            val run = run ?: return@launch
            while (time < run.course.end) {
                run.due(now())?.let { player?.play(it) }
                time = run.time(now())
                delay(30)
            }
        }
    }

    fun pause() {
        val run = run ?: return
        if (time >= run.course.end || paused) return
        clock?.cancel()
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
    }

    override fun onCleared() = stop()
}
