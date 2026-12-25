// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CourseTest {
    private val course = Course(Plan.CORE.steps)

    @Test
    fun theFlyerTakesEightMinutes() {
        assertEquals(12, course.count) // eight, four of them with two sides
        assertEquals(12 * 40_000L, course.end)
        for (part in course.parts) assertEquals(if (part.work) 30_000L else 10_000L, part.length)
        course.parts.zipWithNext { a, b ->
            assertEquals(a.end, b.start)
            assertTrue(a.work != b.work)
        }
    }

    @Test
    fun everyBeginningAndEndIsCountedIn() {
        for (part in course.parts) {
            val heard = course.cues.filter { it.first > part.start && it.first <= part.end }
            assertEquals(listOf(-3000L, -2000L, -1000L, 0L), heard.map { it.first - part.end })
            val last = if (!part.work) Cue.BEGIN else if (part === course.parts.last()) Cue.FINISH else Cue.END
            assertEquals(listOf(Cue.COUNT, Cue.COUNT, Cue.COUNT, last), heard.map { it.second })
        }
    }

    @Test
    fun theNumberChangesWithTheSound() {
        for ((at, cue) in course.cues.filter { it.second == Cue.COUNT }) {
            val part = course.at(at)!!
            assertEquals(part.secondsLeft(at) + 1, part.secondsLeft(at - 1), "$cue at $at")
            assertTrue(part.counting(at))
        }
        assertEquals(10, course.at(0)!!.secondsLeft(0))
        assertEquals(30, course.at(10_000)!!.secondsLeft(10_000))
        assertEquals(1, course.at(9_999)!!.secondsLeft(9_999))
        assertNull(course.at(course.end))
    }

    /** With a clock that is as uneven as a real one, everything is heard once and in order. */
    @Test
    fun nothingIsHeardTwiceOrLost() {
        val random = java.util.Random(1)
        var now = 5_000_000L
        val run = Run(course, now)
        val heard = mutableListOf<Cue>()
        while (course.at(run.time(now)) != null) {
            now += 10 + random.nextInt(90)
            run.due(now)?.let(heard::add)
            if (random.nextInt(200) == 0) {
                run.pause(now)
                val time = run.time(now)
                now += random.nextInt(100_000)
                assertEquals(time, run.time(now))
                assertNull(run.due(now))
                run.resume(now)
            }
        }
        assertEquals(course.cues.map { it.second }, heard)
        assertNull(run.due(now + 1000))
    }

    @Test
    fun skippingGoesToTheNextPart() {
        val run = Run(course, 0)
        run.due(4000)
        run.skip(4000)
        assertEquals(Cue.BEGIN, run.due(4000))
        assertEquals(10_000, run.time(4000))
        run.pause(5000)
        run.skip(9000)
        assertEquals(40_000, run.time(20_000)) // still paused
        run.resume(20_000)
        assertEquals(41_000, run.time(21_000))
        repeat(100) { run.skip(21_000) }
        assertEquals(course.end, run.time(21_000))
        assertEquals(Cue.FINISH, run.due(21_000))
    }

    @Test
    fun nothingLateIsMadeUpFor() {
        val run = Run(course, 0)
        assertNull(run.due(60_600))
        assertEquals(Cue.COUNT, run.due(77_010))
    }

    @Test
    fun soundsAreAudibleAndDoNotClick() {
        for (cue in Cue.entries) {
            val pcm = sound(cue, 44_100)
            assertTrue(pcm.maxOf { abs(it.toInt()) } in 10_000..32_000, "$cue ${pcm.maxOf { abs(it.toInt()) }}")
            assertTrue(abs(pcm.first().toInt()) < 300 && abs(pcm.last().toInt()) < 300, "$cue")
        }
    }
}
