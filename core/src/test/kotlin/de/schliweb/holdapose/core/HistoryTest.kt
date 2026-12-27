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
    fun theHigherRevisionOfAnOwnPlanWins() {
        val changed = own(1).copy(revision = 2, codes = listOf("PLANK", "CHILD", "PLANK"), name = "A")
        fun both(a: OwnPlan, b: OwnPlan) = listOf(a to b, b to a).map { (x, y) -> merged(Book(plans = listOf(x)), Book(plans = listOf(y))).plans.single() }
        assertEquals(listOf(changed, changed), both(own(1), changed))
        assertEquals(listOf(own(1).removed(), own(1).removed()), both(own(1).removed(), changed))
        // Two changes made apart: one of them stays, the same one on every device.
        val other = own(1).copy(revision = 2, name = "B")
        assertEquals(1, both(other, changed).toSet().size)
    }

    @Test
    fun editingKeepsWhatOnlyANewerOneKnows() {
        val plan = OwnPlan(uid(1), 3, listOf("PLANK", "NOT_YET_KNOWN", "CHILD", "NEWER_STILL"), "Meins")
        // Nothing changed: nothing but the revision differs.
        assertEquals(plan.copy(revision = 4), plan.edited(plan.exercises, plan.name))
        assertEquals(
            OwnPlan(uid(1), 4, listOf("CHILD", "NOT_YET_KNOWN", "PLANK", "NEWER_STILL", "BRIDGE"), "Neu"),
            plan.edited(listOf(Exercise.CHILD, Exercise.PLANK, Exercise.BRIDGE), "Neu"),
        )
        assertEquals(listOf("CHILD", "NOT_YET_KNOWN", "NEWER_STILL"), plan.edited(listOf(Exercise.CHILD), "Neu").codes)
        assertEquals(listOf(Exercise.CHILD), imported(export(Book(plans = listOf(plan.edited(listOf(Exercise.CHILD), "Neu"))))).plans.single().exercises)
    }

    @Test
    fun namesAreCutBetweenSigns() {
        val long = "x".repeat(59) + "\uD83D\uDE00"
        assertEquals("x".repeat(59), OwnPlan.tidy(long))
        assertEquals("x".repeat(58) + "\uD83D\uDE00", OwnPlan.tidy(long.drop(1)))
        val book = Book(plans = listOf(OwnPlan(uid(1), 1, listOf("CHILD"), OwnPlan.tidy(long))))
        assertEquals(book, imported(export(book)))
    }

    @Test
    fun aFileOfANewerOneIsNotDamaged() {
        val newer = "HoldAPose 2\nsomething new\n"
        val sum = java.security.MessageDigest.getInstance("SHA-256").digest(newer.toByteArray()).joinToString("") { "%02x".format(it) }
        val whole = newer + "check " + sum + "\n"
        assertTrue(runCatching { imported(whole) }.exceptionOrNull() is NewerException)
        assertFalse(runCatching { imported(whole.replace("new", "old")) }.exceptionOrNull() is NewerException)
    }

    @Test
    fun aPausedTrainingIsTakenUpAgain() {
        val course = Course(Plan.CORE.steps)
        val first = Run(course, 0)
        first.skip(REST)
        first.pause(3 * (REST + WORK) + 500)
        val again = Run(course, null, first.time(0), first.skippedSoFar)
        assertTrue(again.paused)
        assertEquals(first.time(0), again.time(99_999))
        // Nothing that was heard before sounds again.
        assertNull(again.due(99_999))
        again.resume(100_000)
        assertEquals(first.done(0), again.done(100_000))
        assertEquals(first.done(0) + 1, again.done(100_000 + REST + WORK))
        assertEquals(0, Course(emptyList()).end)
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
