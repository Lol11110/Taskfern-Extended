package com.riyadmondol2006.taskfern.plan

import androidx.test.platform.app.InstrumentationRegistry
import com.riyadmondol2006.taskfern.data.db.TaskfernDatabase
import com.riyadmondol2006.taskfern.data.repo.DataEvents
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PlanRepositoryTest {
    @Test fun importUpdateAndExport() = runBlocking {
        val db = TaskfernDatabase.build(InstrumentationRegistry.getInstrumentation().targetContext, inMemory = true)
        try {
            val repo = PlanRepository(db, DataEvents.None)
            val task = PlanTask("a", "Physics", date = "2026-12-03", startTime = "10:00", endTime = "11:00",
                category = "Study", subject = "Physics", reminders = listOf(15), subtasks = listOf("Read"))
            val file = PlanFile("taskfern-plan", 1, "Europe/Moscow", listOf(task, task.copy(id = "b")))
            val first = repo.preview(file)
            assertTrue(first.entries.all { it.conflicts })
            assertEquals(1, repo.apply(first, setOf("a")))
            assertEquals(0, repo.apply(repo.preview(file), setOf("a")))
            val updated = file.copy(tasks = listOf(task.copy(title = "Lab")))
            assertEquals(1, repo.apply(repo.preview(updated), setOf("a")))
            val output = repo.export(null, null)
            assertEquals(updated.tasks.single().copy(timezone = file.timezone), output.tasks.single())
            assertEquals(0, repo.apply(repo.preview(output), setOf("a")))
            assertEquals(1, db.taskDao().getLists().size)
        } finally { db.close() }
    }
}
