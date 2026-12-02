package com.riyadmondol2006.taskfern.plan

import org.junit.Assert.*
import org.junit.Test

class PlanCodecTest {
    private val task = PlanTask("stable", "Подготовка", date = "2026-12-03", subject = "Физика")
    private val file = PlanFile("taskfern-plan", 1, "Europe/Moscow", listOf(task))

    @Test fun roundTripUntimed() {
        assertEquals(file, PlanCodec.read(PlanCodec.write(file).inputStream()))
    }

    @Test fun invalidInput() {
        listOf(file.copy(version = 2), file.copy(timezone = "Bad/Zone"), file.copy(tasks = listOf(task, task)),
            file.copy(tasks = listOf(task.copy(date = "2026-02-29"))),
            file.copy(tasks = listOf(task.copy(startTime = "23:00", endTime = "01:00"))),
            file.copy(tasks = listOf(task.copy(reminders = listOf(-5))))).forEach {
            assertThrows(RuntimeException::class.java) { PlanCodec.write(it) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            PlanCodec.read(ByteArray(PlanCodec.MAX_BYTES + 1).inputStream())
        }
        assertThrows(RuntimeException::class.java) { PlanCodec.read("{}".byteInputStream()) }
    }

    @Test fun oldAndNewEventsRoundTrip() {
        val legacy = PlanEvent("legacy", "knrtu", true, subject = "Физика",
            date = "2026-12-02", startTime = "08:00", endTime = "09:30")
        val inactive = legacy.copy(id = "other", subgroup = "2", isActiveForUser = false)
        val plan = file.copy(events = listOf(legacy, inactive))
        assertEquals(plan, PlanCodec.read(PlanCodec.write(plan).inputStream()))
    }
}
