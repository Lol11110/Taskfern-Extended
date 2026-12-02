package com.riyadmondol2006.taskfern.university

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class KnrtuHtmlTest {
    private fun html(day: String) = requireNotNull(javaClass.getResource("/knrtu/861-912-$day.html")).readText()

    @Test fun datedWeekAndSubgroups() {
        val date = "2026-12-02"
        val week = KnrtuHtml.week(html(date), "861-912", LocalDate.parse(date), 1)
        assertEquals(LocalDate.of(2027, 1, 24), week.last)
        val languages = week.lessons.filter { it.subject == "Иностранный язык" && it.date.toString() == date }
        assertEquals(setOf("1", "2"), languages.map { it.subgroup }.toSet())
        assertEquals(setOf("Г-517", "Г-538"), languages.map { it.room }.toSet())
        assertTrue(languages.all { it.weekType == "четная" })
    }

    @Test fun parallelRoomsAndOddWeek() {
        val date = "2026-09-01"
        val week = KnrtuHtml.week(html(date), "861-912", LocalDate.parse(date), 1)
        val labs = week.lessons.filter { it.subject == "Физика" && it.date.toString() == date && it.lessonType == "ЛР" }
        assertTrue(labs.map { it.room }.containsAll(listOf("Д-110", "Д-117")))
        assertTrue(labs.all { it.weekType == "нечетная" })
        assertEquals(labs.size, labs.distinctBy { it.id }.size)
    }

    @Test fun rejectsWrongGroupAndTruncatedGrid() {
        val date = LocalDate.of(2026, 12, 2)
        val html = html(date.toString())
        assertThrows(IllegalArgumentException::class.java) { KnrtuHtml.week(html, "999-1", date, 1) }
        assertThrows(IllegalArgumentException::class.java) { KnrtuHtml.week(html.substringBefore("1 пара"), "861-912", date, 1) }
    }
}
