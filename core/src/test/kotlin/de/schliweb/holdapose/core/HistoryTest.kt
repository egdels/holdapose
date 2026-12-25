// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryTest {
    private val start = LocalDateTime.of(2026, 12, 25, 14, 0) // a Friday
    private fun uid(n: Int) = "%012x".format(n)
    private fun training(n: Int, start: LocalDateTime = this.start, plan: String = "CORE") = Session(uid(n), start, plan, 1, 8)

    @Test
    fun whatIsWrittenIsRead() {
        val all = listOf(training(1), training(2).removed(), training(3, plan = "OF_A_NEWER_ONE"))
        assertEquals(all, imported(export(all.reversed())))
        assertEquals(emptyList(), imported(export(emptyList())))
        assertEquals(training(1), Session.of("${training(1)} and more"))
        // Nothing of a removed one is left.
        assertFalse("2026" in export(listOf(training(1).removed())))
    }

    @Test
    fun damagedFilesAreNoticed() {
        val text = export(listOf(training(1), training(2).removed()))
        for (i in text.indices) {
            assertTrue(runCatching { imported(text.take(i)) }.exceptionOrNull() is IllegalArgumentException, "cut at $i")
            assertTrue(runCatching { imported(text.replaceRange(i, i + 1, "\uFFFD")) }.exceptionOrNull() is IllegalArgumentException, "$i")
        }
    }

    @Test
    fun moreDoneWinsAndRemovedStaysRemoved() {
        val more = training(1).copy(done = 5)
        val removed = training(1).removed()
        assertEquals(listOf(more), merged(listOf(training(1)), listOf(more)))
        assertEquals(listOf(more), merged(listOf(more), listOf(training(1))))
        assertEquals(listOf(removed), merged(listOf(more), listOf(removed)))
        assertEquals(listOf(removed), merged(listOf(removed), listOf(more)))
    }

    /** Devices that act at random, and a folder that delivers late, twice or old files again. */
    @Test
    fun allDevicesEndUpEqual() = repeat(300) { seed ->
        val random = Random(seed)
        val devices = MutableList(3) { emptyList<Session>() }
        val files = MutableList(3) { mutableListOf(export(emptyList())) }
        repeat(60) { step ->
            val i = random.nextInt(3)
            val mine = devices[i]
            val some = mine.randomOrNull(random)
            devices[i] = when (random.nextInt(6)) {
                0 -> mine + training(step)
                1 -> mine.map { if (it == some) it.removed() else it }
                2 -> mine.map { if (it == some && !it.removed) it.copy(done = it.done + 1) else it }
                3 -> mine.also { files[i] += export(it) }
                else -> merged(mine, imported(files.random(random).random(random)))
            }
        }
        val last = devices.map { imported(export(it)) }
        val end = devices.map { mine -> last.shuffled(random).fold(mine, ::merged) }
        assertEquals(1, end.map(::export).toSet().size, "seed $seed")
    }

    @Test
    fun daysAndWeeks() {
        val today = start.toLocalDate()
        val all = listOf(
            training(1, start.minusDays(4)), training(2, start.minusDays(5)), training(3, start.minusDays(1)),
            training(4, start.minusDays(1).plusHours(1)), training(5), training(6, plan = "WARM_UP"), training(7).removed(),
        )
        assertEquals(listOf(5, 6, 4, 3, 1, 2).map(::uid), byDay(all).values.flatten().map { it.uid })
        assertEquals(today, byDay(all).keys.first())
        // Monday is in, Sunday is not.
        assertEquals(4, lately(all, today)!!.week)
        assertEquals(today, lately(all, today)!!.last)
        assertEquals(0, lately(all, LocalDate.of(2026, 12, 28))!!.week)
        assertNull(lately(listOf(training(6, plan = "WARM_UP"), training(7).removed()), today))
    }

    @Test
    fun onlyWhatWasDoneCounts() {
        val sides = Plan.entries.first { plan -> plan.exercises.any { it.twoSided } && !plan.exercises[0].twoSided }
        val course = Course(sides.steps)
        val run = Run(course, 0)
        assertEquals(0, run.done(REST + WORK - 1))
        assertEquals(1, run.done(REST + WORK))
        assertEquals(sides.exercises.size, run.done(course.end))
        // Skipping a rest is fine, skipping an exercise is not doing it.
        val hasty = Run(course, 0)
        hasty.skip(0)
        assertEquals(1, hasty.done(WORK))
        hasty.skip(WORK)
        hasty.skip(WORK)
        assertEquals(1, hasty.done(WORK))
        // One side is half an exercise.
        val two = sides.steps.indexOfFirst { it.side != null }
        val before = run.done(two * (REST + WORK))
        assertEquals(before, run.done((two + 1) * (REST + WORK)))
        assertEquals(before + 1, run.done((two + 2) * (REST + WORK)))
        for (plan in Plan.entries) assertEquals(plan.exercises.size, plan.exercises.toSet().size)
    }
}
