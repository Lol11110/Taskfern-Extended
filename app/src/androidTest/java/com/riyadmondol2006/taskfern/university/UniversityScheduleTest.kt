package com.riyadmondol2006.taskfern.university

import androidx.test.platform.app.InstrumentationRegistry
import com.riyadmondol2006.taskfern.data.db.TaskfernDatabase
import com.riyadmondol2006.taskfern.data.prefs.Settings
import com.riyadmondol2006.taskfern.data.prefs.SettingsRepository
import java.io.IOException
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class UniversityScheduleTest {
    @Test fun repeatedSyncAndNetworkFailure() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = TaskfernDatabase.build(ctx, true)
        val settings = SettingsRepository(ctx)
        val group = settings.current().universityGroup
        val today = LocalDate.now()
        val lesson = Lesson("a","knrtu",group,"Физика","ЛР",null,"Д","Д-110",today,
            LocalTime.of(9,0),LocalTime.of(10,30),"1","четная","scheduled",1)
        var snapshot = listOf(lesson)
        var offline = false
        val service = UniversitySchedule(db, settings, object : ScheduleProvider {
            override suspend fun load(group: String, faculty: Int, date: LocalDate): List<Lesson> {
                if (offline) throw IOException()
                return snapshot
            }
        })
        try {
            service.refresh()
            service.refresh()
            assertEquals(1, db.universityDao().snapshot(group).size)
            snapshot = listOf(lesson.copy(room = "Д-117"))
            service.refresh()
            offline = true
            assertTrue(runCatching { service.refresh() }.exceptionOrNull() is IOException)
            assertEquals("Д-117", db.universityDao().get("a")!!.room)
            offline = false
            snapshot = emptyList()
            assertTrue(runCatching { service.refresh() }.isFailure)
            assertEquals("scheduled", db.universityDao().get("a")!!.status)
        } finally { db.close() }
    }

    @Test fun alarmStartsRespectGroupSubgroupAndLessonStatus() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = TaskfernDatabase.build(context, inMemory = true)
        val date = LocalDate.of(2026, 12, 3)
        val zone = ZoneId.of("Europe/Moscow")
        val settings = Settings(universityGroup = "fixture", universitySubgroup = "1")
        val lesson = Lesson("main", "knrtu", "fixture", "Subject", null, null, null, null,
            date, LocalTime.of(9, 0), LocalTime.of(10, 30), "1", null, "scheduled", 0)

        try {
            db.universityDao().upsert(listOf(
                lesson,
                lesson.copy(id = "duplicate"),
                lesson.copy(id = "other", subgroup = "2", start = LocalTime.of(8, 0)),
                lesson.copy(id = "common", subgroup = null, start = LocalTime.of(11, 0), end = LocalTime.of(12, 30)),
                lesson.copy(id = "cancelled", status = "cancelled", start = LocalTime.of(7, 0)),
                lesson.copy(id = "another-group", groupName = "another", start = LocalTime.of(6, 0)),
            ))
            val service = UniversitySchedule(db, SettingsRepository(context))
            val expected = listOf(9, 11).map { date.atTime(it, 0).atZone(zone).toInstant() }
            assertEquals(expected, service.scheduledStarts(settings, date, date, zone).sorted())
        } finally { db.close() }
    }

    /** Explicit field check. Normal CI uses anonymized fixtures without network access. */
    @Test fun officialSemester() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("checkKnrtu") == "true")
        val lessons = KnrtuScheduleProvider().load("861-912", 320, LocalDate.of(2026, 12, 2))
        assertTrue(lessons.any { it.subject == "Физика" && it.room == "Л-209" && it.date == LocalDate.of(2026,12,4) })
        assertEquals(lessons.size, lessons.map { it.id }.distinct().size)
    }
}
