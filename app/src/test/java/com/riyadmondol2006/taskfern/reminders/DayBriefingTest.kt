package com.riyadmondol2006.taskfern.reminders

import com.riyadmondol2006.taskfern.data.db.TaskEntity
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class DayBriefingTest {
    @Test fun overlapsAndGapsUseFurthestEnd() {
        val today = LocalDate.of(2026, 12, 2)
        val event = TaskEntity(title = "Study", createdAt = 0, updatedAt = 0, plannedDate = today,
            startTime = LocalTime.of(9, 0), endTime = LocalTime.NOON, priority = 3)
        val later = event.copy(title = "Lab", startTime = LocalTime.of(13, 0), endTime = LocalTime.of(14, 0))
        val nested = event.copy(title = "Quiz", startTime = LocalTime.of(10, 0), endTime = LocalTime.of(11, 0))
        val brief = DayBriefing.build(today, ZoneId.of("Europe/Moscow"), listOf(later, nested, event))
        assertEquals(listOf("Study", "Quiz"), brief.conflicts)
        assertEquals(listOf(LocalTime.NOON to LocalTime.of(13, 0)), brief.free)
    }

    @Test fun freeTimeMinimumIncludesBoundary() {
        val today = LocalDate.of(2026, 12, 2)
        val lessons = listOf(
            AgendaItem("A", LocalTime.of(8, 0), LocalTime.of(8, 30), true),
            AgendaItem("B", LocalTime.of(8, 49), LocalTime.of(9, 0), true),
            AgendaItem("C", LocalTime.of(9, 20), LocalTime.of(10, 0), true),
            AgendaItem("D", LocalTime.of(10, 21), LocalTime.of(11, 0), true),
        )
        val result = DayBriefing.build(today, ZoneId.of("Europe/Moscow"), emptyList(), lessons)
        assertEquals(3, result.displayedFree(0).size)
        assertEquals(2, result.displayedFree(20).size)
        assertEquals(1, result.displayedFree(21).size)
        assertEquals(0, result.displayedFree(22).size)
    }
}
