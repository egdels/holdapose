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
 * device may know more plans. A removed one keeps only its [uid], so that no other device brings it back.
 */
data class Session(val uid: String, val start: LocalDateTime?, val plan: String, val done: Int, val of: Int) {
    val removed get() = start == null

    fun removed() = Session(uid, null, "", 0, 0)

    /** The line in the file. */
    override fun toString() = if (start == null) "$uid removed" else "$uid $start $plan $done $of"

    companion object {
        /** @throws IllegalArgumentException if [line] is none. A newer HoldAPose may add something at its end. */
        fun of(line: String): Session {
            val words = line.split(' ')
            require(UID.matches(words[0]) && words.size > 1) { "not a training: $line" }
            if (words[1] == "removed") return Session(words[0], null, "", 0, 0)
            require(words.size >= 5) { "not a training: $line" }
            val start = try {
                LocalDateTime.parse(words[1])
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("not a time: $line", e)
            }
            return Session(words[0], start, words[2], words[3].toInt(), words[4].toInt())
        }

        private val UID = Regex("[0-9a-f]{12}")
    }
}

// Several devices, each with all trainings. Merging takes the greater of two states in one fixed order.
// So it does not matter in which order, how often or how late files arrive, and all devices end up equal.
private val ORDER: Comparator<Session> =
    compareBy<Session> { it.removed }.thenBy { it.done }.thenBy { it.toString() }

fun merged(mine: List<Session>, theirs: List<Session>): List<Session> {
    val all = mine.associateByTo(LinkedHashMap()) { it.uid }
    for (their in theirs) {
        val my = all[their.uid]
        if (my == null || ORDER.compare(their, my) > 0) all[their.uid] = their
    }
    return all.values.toList()
}

private const val TITLE = "HoldAPose 1"
private const val CHECK = "check "

/** One line for each training; the same text on all devices once they agree. */
fun export(sessions: List<Session>): String {
    val text = "$TITLE\n" + sessions.sortedBy { it.uid }.joinToString("") { "$it\n" }
    return text + CHECK + digest(text) + "\n"
}

/** What [export] wrote. @throws IllegalArgumentException if anything in it has changed on the way */
fun imported(text: String): List<Session> {
    val end = text.lastIndexOf(CHECK)
    require(end > 0 && text.substring(end) == CHECK + digest(text.take(end)) + "\n") { "damaged" }
    val lines = text.take(end).trimEnd('\n').lines()
    require(lines[0] == TITLE) { "written by a newer HoldAPose" }
    return lines.drop(1).map(Session::of)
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
