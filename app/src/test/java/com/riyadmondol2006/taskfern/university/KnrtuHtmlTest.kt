package com.riyadmondol2006.taskfern.university

import com.riyadmondol2006.taskfern.data.prefs.Settings
import java.time.LocalDate
import java.time.ZoneId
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

    @Test fun subgroupMembershipUsesSourceAndStatus() {
        val date = "2026-12-02"
        val rows = KnrtuHtml.week(html(date), "861-912", LocalDate.parse(date), 1).lessons
            .filter { it.date.toString() == date }
        val first = rows.first { it.subgroup == "1" }
        val second = rows.first { it.subgroup == "2" }
        val common = rows.first { it.subgroup == null }
        assertTrue(first.isActiveFor(Settings()))
        assertFalse(second.isActiveFor(Settings()))
        assertTrue(second.belongsTo(Settings(universitySubgroup = "2")))
        assertTrue(second.isActiveFor(Settings(universitySubgroup = "2")))
        assertFalse(first.isActiveFor(Settings(universitySubgroup = "2")))
        assertTrue(common.isActiveFor(Settings()))
        assertTrue(common.isActiveFor(Settings(universitySubgroup = "2")))
        assertFalse(first.copy(status = "unconfirmed").isActiveFor(Settings()))
    }

    @Test fun otherSubgroupNeitherBecomesNextNorBlocksFreeTime() {
        val date = LocalDate.of(2026, 12, 2)
        val zone = java.time.ZoneId.of("Europe/Moscow")
        val rows = KnrtuHtml.week(html(date.toString()), "861-912", date, 1).lessons.filter { it.date == date }
        val other = rows.first { it.subgroup == "2" }
        val common = rows.first { it.subgroup == null }.copy(start = other.end.plusMinutes(25), end = other.end.plusMinutes(85))
        val next = nextActiveLesson(listOf(other, common), Settings(), zone,
            date.atTime(other.start.minusMinutes(1)).atZone(zone).toInstant())
        assertEquals(common, next)
        val first = rows.first { it.subgroup == "1" }.copy(end = other.start.minusMinutes(10))
        val agenda = listOf(first, other, common).filter { it.isActiveFor(Settings()) }.map {
            com.riyadmondol2006.taskfern.reminders.AgendaItem(it.subject, it.start, it.end, true)
        }
        val free = com.riyadmondol2006.taskfern.reminders.DayBriefing.build(date, zone, emptyList(), agenda)
        assertEquals(listOf(first.end to common.start), free.displayedFree(20))
    }

    @Test fun wednesdayLanguageChoiceOnlyOverridesTheSelectedGroupsLessonOnThatDate() {
        val date = LocalDate.of(2026, 12, 2)
        val zone = ZoneId.of("Europe/Moscow")
        val rows = KnrtuHtml.week(html(date.toString()), "861-912", date, 1).lessons.filter { it.date == date }
        val first = rows.first { it.subgroup == "1" }
        val second = rows.first { it.subgroup == "2" }
        val common = rows.first { it.subgroup == null }
        val key = requireNotNull(first.wednesdayLanguageKey())
        assertEquals(key, second.wednesdayLanguageKey())
        val settings = Settings(wednesdayLanguageSubgroups = mapOf(key to "2"))

        assertFalse(first.isActiveFor(settings))
        assertTrue(second.isActiveFor(settings))
        assertTrue(common.isActiveFor(settings))
        assertTrue(first.copy(date = date.plusWeeks(1)).isActiveFor(settings))
        assertTrue(first.copy(groupName = "900-1").isActiveFor(settings))
        assertTrue(first.copy(subject = "Физика").isActiveFor(settings))
        assertFalse(second.copy(status = "cancelled").isActiveFor(settings))
        assertEquals(second, nextActiveLesson(listOf(first, second), settings, zone, date.atStartOfDay(zone).toInstant()))
    }

    @Test fun autoLiveOnlyStartsWithinTheScheduledClass() {
        val date = LocalDate.of(2026, 12, 2)
        val zone = ZoneId.of("Europe/Moscow")
        val classes = KnrtuHtml.week(html(date.toString()), "861-912", date, 1).lessons
            .filter { it.date == date && it.isActiveFor(Settings()) }
        val lesson = classes.first()
        val start = date.atTime(lesson.start).atZone(zone).toInstant()
        val end = date.atTime(lesson.end).atZone(zone).toInstant()

        assertNull(classForAutomaticLiveAlert(classes, zone, start.minusSeconds(1), start))
        assertEquals(lesson, classForAutomaticLiveAlert(classes, zone, start, start))
        assertEquals(lesson, classForAutomaticLiveAlert(classes, zone, start.plusSeconds(60), start))
        assertNull(classForAutomaticLiveAlert(classes, zone, end, start))
        assertNull(classForAutomaticLiveAlert(classes, zone, start, start.minusSeconds(600)))
    }

    @Test fun autoLiveLeavesOverlappingClassesForManualSelection() {
        val date = LocalDate.of(2026, 12, 2)
        val zone = ZoneId.of("Europe/Moscow")
        val lesson = KnrtuHtml.week(html(date.toString()), "861-912", date, 1).lessons
            .first { it.date == date && it.isActiveFor(Settings()) }
        val start = date.atTime(lesson.start).atZone(zone).toInstant()
        val overlap = lesson.copy(id = "overlap", start = lesson.start.plusMinutes(5))
        val now = start.plusSeconds(360)

        assertEquals(lesson, classForAutomaticLiveAlert(listOf(lesson), zone, now, null))
        assertNull(classForAutomaticLiveAlert(listOf(lesson, overlap), zone, now, start))
    }
}
