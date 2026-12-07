package com.riyadmondol2006.taskfern.widget

import com.riyadmondol2006.taskfern.university.Lesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ScheduleSnapshotTest {
    @Test fun breakRunsFromEndOfFirstClassUntilStartOfNext() {
        val today = LocalDate.of(2026, 12, 8)
        val first = Lesson("1", "test", "1", "Physics", null, null, null, "101", today,
            LocalTime.of(8, 0), LocalTime.of(9, 30), null, null, "scheduled", 0)
        val second = first.copy(id = "2", start = LocalTime.of(9, 40), end = LocalTime.of(11, 10))
        val timetable = listOf(first, second, first.copy(id = "3", date = today.plusDays(1)))
        fun at(time: String) = scheduleSnapshot(today.atTime(LocalTime.parse(time)), "1", timetable)
        assertNull(at("07:59").breakMinutes)
        assertNull(at("09:29").breakMinutes)
        assertEquals(10L, at("09:30").breakMinutes)
        assertEquals(second, at("09:30").lessons.first())
        assertEquals(1L, at("09:39:59").breakMinutes)
        assertNull(at("09:40").breakMinutes)
        assertNull(at("11:10").breakMinutes)
    }
}
