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
}
