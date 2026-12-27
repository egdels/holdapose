// Copyright (C) 2026 Christian Kierdorf
// SPDX-License-Identifier: GPL-3.0-or-later

package de.schliweb.holdapose.core

import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.TemporalAdjusters

/**
 * A training: [done] of [of] exercises. While it runs, [done] grows. [plan] is a name, because another
 * device may know more plans; for an own one it is the id, and its [title] then goes along. A removed one keeps only its [uid], so that no other device brings it back.
 */
data class Session(val uid: String, val start: LocalDateTime?, val plan: String, val done: Int, val of: Int, val title: String = "") {
    val removed get() = start == null

    fun removed() = Session(uid, null, "", 0, 0)

    /** The line in the file. */
    override fun toString() = if (start == null) "$uid removed" else "$uid $start $plan $done $of $title".trimEnd()

    companion object {
        /** @throws IllegalArgumentException if [line] is none */
        fun of(line: String): Session {
            val words = line.split(' ', limit = 6)
            require(UID.matches(words[0]) && words.size > 1) { "not a training: $line" }
            if (words[1] == "removed") return Session(words[0], null, "", 0, 0)
            require(words.size >= 5) { "not a training: $line" }
            val start = try {
                LocalDateTime.parse(words[1])
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("not a time: $line", e)
            }
            return Session(words[0], start, words[2], words[3].toInt(), words[4].toInt(), words.getOrElse(5) { "" })
        }

    }
}

private val UID = Regex("[0-9a-f]{12}")

/**
 * A training somebody has put together. [codes] are the names of its exercises in their order; those that only
 * a newer HoldAPose knows are left out here, but not forgotten: [edited] keeps them. [revision] grows with
 * every change; of two changes made apart the one with the higher number stays, whichever came later.
 */
data class OwnPlan(override val id: String, val revision: Int, val codes: List<String>, val name: String) : Training {
    val removed get() = codes.isEmpty()
    override val title get() = Words(name, name)
    override val about get() = null
    override val exercises get() = codes.mapNotNull { code -> Exercise.entries.firstOrNull { it.name == code } }
    override val caution get() = Plan.STRONG.caution.takeIf { exercises.any(Plan.demanding::contains) }

    fun removed() = OwnPlan(id, 0, emptyList(), "")

    /** The next state, with [exercises] in place of those known here. What only a newer HoldAPose knows keeps its place. */
    fun edited(exercises: List<Exercise>, name: String): OwnPlan {
        val all = exercises.map { it.name }.toMutableList()
        val known = Exercise.entries.map { it.name }.toSet()
        codes.forEachIndexed { i, code -> if (code !in known) all.add(minOf(i, all.size), code) }
        return OwnPlan(id, revision + 1, all, name)
    }

    /** The line in the file. */
    override fun toString() = if (removed) "$OWN$id removed" else "$OWN$id $revision ${codes.joinToString(",")} $name"

    companion object {
        const val OWN = "own "

        /** @throws IllegalArgumentException if [line] is none */
        fun of(line: String): OwnPlan {
            val words = line.removePrefix(OWN).split(' ', limit = 4)
            require(UID.matches(words[0]) && words.size > 1) { "not a plan: $line" }
            if (words[1] == "removed") return OwnPlan(words[0], 0, emptyList(), "")
            require(words.size == 4 && words[2].isNotEmpty()) { "not a plan: $line" }
            return OwnPlan(words[0], words[1].toInt(), words[2].split(','), words[3])
        }

        /** What somebody typed, as it fits into a line. Never half of a sign that takes two places. */
        fun tidy(name: String) = name.split(Regex("\\s+")).joinToString(" ").trim().take(60)
            .let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }.trim()
    }
}

/** All that is remembered, and that the devices share. */
data class Book(val sessions: List<Session> = emptyList(), val plans: List<OwnPlan> = emptyList())

// Several devices, each with all trainings. Merging takes the greater of two states in one fixed order.
// So it does not matter in which order, how often or how late files arrive, and all devices end up equal.
private val SESSIONS: Comparator<Session> =
    compareBy<Session> { it.removed }.thenBy { it.done }.thenBy { it.toString() }
private val PLANS: Comparator<OwnPlan> =
    compareBy<OwnPlan> { it.removed }.thenBy { it.revision }.thenBy { it.toString() }

fun merged(mine: Book, theirs: Book) = Book(
    merged(mine.sessions, theirs.sessions, SESSIONS) { it.uid }, merged(mine.plans, theirs.plans, PLANS) { it.id },
)

private fun <T> merged(mine: List<T>, theirs: List<T>, order: Comparator<T>, id: (T) -> String): List<T> {
    val all = mine.associateByTo(LinkedHashMap(), id)
    for (their in theirs) {
        val my = all[id(their)]
        if (my == null || order.compare(their, my) > 0) all[id(their)] = their
    }
    return all.values.toList()
}

private const val TITLE = "HoldAPose 1"
private const val CHECK = "check "

/** One line for each training and each plan; the same text on all devices once they agree. */
fun export(book: Book): String {
    val lines = book.plans.sortedBy { it.id } + book.sessions.sortedBy { it.uid }
    val text = "$TITLE\n" + lines.joinToString("") { "$it\n" }
    return text + CHECK + digest(text) + "\n"
}

/** A file that is whole, but that only a newer HoldAPose can read. */
class NewerException(message: String) : IllegalArgumentException(message)

/**
 * What [export] wrote.
 * @throws NewerException if a newer HoldAPose wrote it
 * @throws IllegalArgumentException if anything in it has changed on the way
 */
fun imported(text: String): Book {
    val end = text.lastIndexOf("\n$CHECK") + 1
    require(end > 0 && text.substring(end) == CHECK + digest(text.take(end)) + "\n") { "damaged" }
    val lines = text.take(end).removeSuffix("\n").split('\n')
    if (lines[0] != TITLE) throw NewerException("written by a newer HoldAPose")
    // What a newer HoldAPose may write besides is left to it.
    val (plans, others) = lines.drop(1).partition { it.startsWith(OwnPlan.OWN) }
    return Book(others.filter { UID.matches(it.substringBefore(' ')) }.map(Session::of), plans.map(OwnPlan::of))
}

private fun digest(text: String) =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

/** So long an unreadable file may just be on its way; after that somebody is told. */
val PATIENCE: Duration = Duration.ofMinutes(10)

/** The latest first. */
fun byDay(sessions: List<Session>): Map<LocalDate, List<Session>> =
    sessions.filter { !it.removed }.sortedByDescending { it.start }.groupBy { it.start!!.toLocalDate() }

/** How many trainings since Monday, and the day of the last one ever. Warming up alone is none. */
class Lately(val week: Int, val last: LocalDate)

fun lately(sessions: List<Session>, today: LocalDate): Lately? {
    val days = sessions.filter { it.plan != Plan.WARM_UP.name }.mapNotNull { it.start?.toLocalDate() }
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return days.maxOrNull()?.let { last -> Lately(days.count { it >= monday }, last) }
}
