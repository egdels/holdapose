// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

const val WORK = 30_000L
const val REST = 10_000L

/** How many seconds are counted down before something begins or ends. */
const val COUNTED = 3

/** What is to be heard. */
enum class Cue { COUNT, BEGIN, END, FINISH }

/** Some seconds of a training: [step] is done, or, while resting, comes next. Times in milliseconds. */
class Part(val work: Boolean, val step: Step, val number: Int, val start: Long, val length: Long) {
    val end get() = start + length

    /** As a clock shows it: the full time at first, and never 0. */
    fun secondsLeft(at: Long) = ((end - at + 999) / 1000).toInt()

    fun counting(at: Long) = secondsLeft(at) <= COUNTED
}

/** The whole course of a plan: rest and exercise in turn, first a rest to lie down. */
class Course(steps: List<Step>) {
    val parts: List<Part> = steps.flatMapIndexed { i, step ->
        val start = i * (REST + WORK)
        listOf(Part(false, step, i + 1, start, REST), Part(true, step, i + 1, start + REST, WORK))
    }
    val count = steps.size
    val end = parts.lastOrNull()?.end ?: 0

    val cues: List<Pair<Long, Cue>> = parts.flatMap { part ->
        (COUNTED downTo 1).map { part.end - it * 1000L to Cue.COUNT } +
            (part.end to if (!part.work) Cue.BEGIN else if (part.end == end) Cue.FINISH else Cue.END)
    }

    /** Null: finished. */
    fun at(time: Long): Part? = parts.firstOrNull { time < it.end }
}

/**
 * A training under way. Knows no clock: every call says what time it is, in milliseconds. With [now] null it
 * is one taken up again, paused after [before] milliseconds, with [skipped] as [skippedSoFar] gave it.
 */
class Run(val course: Course, now: Long?, private var before: Long = 0, skipped: Set<Int> = emptySet()) {
    private var began: Long? = now
    private var heard = before
    private val skipped = skipped.toMutableSet()

    /** The numbers of the exercises that were skipped. */
    val skippedSoFar: Set<Int> get() = skipped

    val paused get() = began == null

    fun time(now: Long) = (before + (began?.let { now - it } ?: 0)).coerceAtMost(course.end)

    fun pause(now: Long) {
        before = time(now)
        began = null
    }

    fun resume(now: Long) {
        if (paused) began = now
    }

    /** To the next part, with its sound. */
    fun skip(now: Long) {
        val part = course.at(time(now)) ?: return
        if (part.work) skipped += part.number
        before = part.end
        heard = part.end - 1
        if (!paused) began = now
    }

    /** How many exercises are finished, with both sides where there are two. What was skipped is not. */
    fun done(now: Long): Int {
        val time = time(now)
        return course.parts.filter { it.work }.groupBy { it.step.place }.values
            .count { parts -> parts.all { it.end <= time && it.number !in skipped } }
    }

    /** What has to be heard since the last call. Nothing that is long over, if the device was busy. */
    fun due(now: Long): Cue? {
        val time = time(now)
        val cue = course.cues.lastOrNull { (at, _) -> at in heard + 1..time && time - at < 500 }?.second
        heard = maxOf(heard, time)
        return cue
    }
}
