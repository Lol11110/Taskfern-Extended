package com.riyadmondol2006.taskfern.plan

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Serializable
data class PlanFile(
    val format: String,
    val version: Int,
    val timezone: String,
    val tasks: List<PlanTask>,
    val events: List<PlanEvent> = emptyList(),
)

@Serializable
data class PlanTask(
    val id: String,
    val title: String,
    val timezone: String? = null,
    val description: String? = null,
    val date: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val dueDate: String? = null,
    val dueTime: String? = null,
    val priority: String = "none",
    val category: String? = null,
    val subject: String? = null,
    val subjectId: String? = null,
    val taskType: String? = null,
    val completed: Boolean = false,
    val reminders: List<Int> = emptyList(),
    val subtasks: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
)

@Serializable
data class PlanEvent(
    val id: String,
    val source: String,
    val readOnly: Boolean,
    val timezone: String? = null,
    val subject: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val room: String? = null,
    val building: String? = null,
    val lessonType: String? = null,
    val teacher: String? = null,
    val subgroup: String? = null,
    val isActiveForUser: Boolean? = null,
)

object PlanCodec {
    const val MAX_BYTES = 2 * 1024 * 1024
    private val json = Json { prettyPrint = true }
    private val types = setOf("homework", "lab", "lab_defense", "practice", "coursework", "test",
        "credit", "exam", "exam_preparation", "credit_preparation", "other")
    private val clock = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")
    private val day = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

    fun read(input: InputStream): PlanFile {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(count > 0 && bytes.size() + count <= MAX_BYTES) { "size" }
            bytes.write(buffer, 0, count)
        }
        val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray()))
        return json.decodeFromString<PlanFile>(text.toString()).also(::validate)
    }

    fun write(file: PlanFile): ByteArray {
        validate(file)
        return json.encodeToString(file).toByteArray().also { require(it.size <= MAX_BYTES) { "size" } }
    }

    private fun validate(file: PlanFile) {
        require(file.format == "taskfern-plan" && file.version == 1) { "format/version" }
        require(file.timezone in ZoneId.getAvailableZoneIds()) { "timezone" }
        require(file.tasks.size <= 5000 && file.events.size <= 5000) { "count" }
        require(file.tasks.distinctBy { it.id }.size == file.tasks.size) { "tasks.id" }
        require(file.events.distinctBy { it.source to it.id }.size == file.events.size) { "events.id" }
        for (task in file.tasks) {
            require(task.timezone == null || task.timezone in ZoneId.getAvailableZoneIds()) { "timezone" }
            label(task.id)
            label(task.title)
            require((task.description?.length ?: 0) <= 8192) { "description" }
            listOfNotNull(task.category, task.subject, task.subjectId).forEach(::label)
            require(task.priority in setOf("none", "low", "medium", "high")) { "priority" }
            require(task.taskType == null || task.taskType in types) { "taskType" }
            interval(task.date, task.startTime, task.endTime)
            interval(task.dueDate, task.dueTime, null)
            require(task.subtasks.size <= 128 && task.tags.size <= 128) { "subtasks/tags" }
            (task.subtasks + task.tags).forEach(::label)
            require(task.tags.none { ',' in it }) { "tags" }
            require(task.reminders.size <= 32 && task.reminders.distinct() == task.reminders &&
                task.reminders.all { it in 0..525600 }) { "reminders" }
            require(task.reminders.isEmpty() || task.date != null || task.dueDate != null) { "reminders.date" }
        }
        for (event in file.events) {
            listOfNotNull(event.id, event.source, event.subject, event.room, event.building,
                event.lessonType, event.teacher, event.subgroup).forEach(::label)
            require(event.timezone == null || event.timezone in ZoneId.getAvailableZoneIds()) { "events.timezone" }
            require(event.readOnly) { "events.readOnly" }
            interval(event.date, event.startTime, event.endTime)
        }
    }

    private fun label(text: String) {
        require(text.isNotBlank() && text.length <= 512) { "text" }
    }

    private fun interval(date: String?, start: String?, end: String?) {
        date?.let { require(day.matches(it)); LocalDate.parse(it) }
        start?.let { require(date != null && clock.matches(it)); LocalTime.parse(it) }
        end?.let { require(start != null && clock.matches(it) && it > start) { "endTime" } }
    }
}
