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
    private fun own(n: Int) = OwnPlan(uid(n), 1, listOf("CHILD", "OF_A_NEWER_ONE"), "Kurz & gut")
    private fun training(n: Int, start: LocalDateTime = this.start, plan: String = "CORE") = Session(uid(n), start, plan, 1, 8)

    @Test
    fun whatIsWrittenIsRead() {
        val all = Book(
            listOf(training(1), training(2).removed(), training(3, plan = uid(8)).copy(title = "Für  morgens check it")),
            listOf(own(8), own(9).removed()),
        )
        assertEquals(all, imported(export(Book(all.sessions.reversed(), all.plans.reversed()))))
        assertEquals(Book(), imported(export(Book())))
        // Nothing of a removed one is left.
        assertFalse("2026" in export(Book(listOf(training(1).removed()))))
    }

    @Test
    fun damagedFilesAreNoticed() {
        val text = export(Book(listOf(training(1), training(2).removed()), listOf(own(3))))
        for (i in text.indices) {
            assertTrue(runCatching { imported(text.take(i)) }.exceptionOrNull() is IllegalArgumentException, "cut at $i")
            assertTrue(runCatching { imported(text.replaceRange(i, i + 1, "\uFFFD")) }.exceptionOrNull() is IllegalArgumentException, "$i")
        }
    }

    @Test
    fun moreDoneWinsAndRemovedStaysRemoved() {
        val more = training(1).copy(done = 5)
        val removed = training(1).removed()
        fun both(a: Session, b: Session) = listOf(a to b, b to a).map { (x, y) -> merged(Book(listOf(x)), Book(listOf(y))).sessions.single() }
        assertEquals(listOf(more, more), both(training(1), more))
        assertEquals(listOf(removed, removed), both(more, removed))
    }

    @Test
    fun theLastChangeOfAnOwnPlanWins() {
        val changed = own(1).copy(revision = 2, codes = listOf("PLANK", "CHILD", "PLANK"), name = "A")
        fun both(a: OwnPlan, b: OwnPlan) = listOf(a to b, b to a).map { (x, y) -> merged(Book(plans = listOf(x)), Book(plans = listOf(y))).plans.single() }
        assertEquals(listOf(changed, changed), both(own(1), changed))
        assertEquals(listOf(own(1).removed(), own(1).removed()), both(own(1).removed(), changed))
    }

    @Test
    fun ownPlansTrainInTheirOrder() {
        val plan = OwnPlan(uid(1), 1, listOf("PLANK", "NOT_YET_KNOWN", "HEEL_SLIDE", "PLANK"), "Meins")
        assertEquals(listOf(Exercise.PLANK, Exercise.HEEL_SLIDE, Exercise.PLANK), plan.exercises)
        assertEquals(4, plan.steps.size)
        // The same exercise twice counts twice.
        val run = Run(Course(plan.steps), 0)
        assertEquals(listOf(1, 1, 2, 3), (1..4).map { run.done(it * (REST + WORK)) })
        // Whoever puts in a demanding exercise is warned as in the plan that has it.
        assertEquals(setOf(Exercise.PLANK, Exercise.BACK_LIFT, Exercise.DIAGONAL_CRUNCH, Exercise.LONG_SIDE_PLANK), Plan.demanding)
        assertEquals(Plan.STRONG.caution, plan.caution)
        assertNull(plan.copy(codes = listOf("CHILD")).caution)
        assertEquals("Für morgens", OwnPlan.tidy("  Für\n morgens "))
    }

    /** Devices that act at random, and a folder that delivers late, twice or old files again. */
    @Test
    fun allDevicesEndUpEqual() = repeat(300) { seed ->
        val random = Random(seed)
        val devices = MutableList(3) { Book() }
        val files = MutableList(3) { mutableListOf(export(Book())) }
        repeat(60) { step ->
            val i = random.nextInt(3)
            val mine = devices[i]
            val some = mine.sessions.randomOrNull(random)
            val plan = mine.plans.randomOrNull(random)
            devices[i] = when (random.nextInt(9)) {
                0 -> mine.copy(sessions = mine.sessions + training(step))
                1 -> mine.copy(sessions = mine.sessions.map { if (it == some) it.removed() else it })
                2 -> mine.copy(sessions = mine.sessions.map { if (it == some && !it.removed) it.copy(done = it.done + 1) else it })
                6 -> mine.copy(plans = mine.plans + own(step))
                7 -> mine.copy(plans = mine.plans.map { if (it == plan && random.nextInt(4) == 0) it.removed() else it })
                8 -> mine.copy(plans = mine.plans.map { if (it == plan && !it.removed) it.copy(revision = it.revision + 1, name = "$step") else it })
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
