package com.riyadmondol2006.taskfern.plan

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import com.riyadmondol2006.taskfern.university.UniversitySchedule
import com.riyadmondol2006.taskfern.university.LessonSelection
import com.riyadmondol2006.taskfern.university.isActiveFor
import com.riyadmondol2006.taskfern.data.db.*
import com.riyadmondol2006.taskfern.data.repo.DataEvents
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

private val priorities = listOf("none", "low", "medium", "high")

data class PlanEntry(
    val proposed: PlanTask,
    val previous: PlanTask?,
    val conflicts: Boolean,
    val blocked: Boolean,
)
data class PlanPreview(val timezone: String, val entries: List<PlanEntry>)

private data class Slot(val id: String, val start: Instant, val end: Instant)

private fun PlanTask.slot(zone: String): Slot? {
    val day = date?.let(LocalDate::parse) ?: return null
    val from = startTime?.let(LocalTime::parse) ?: return null
    val to = endTime?.let(LocalTime::parse) ?: return null
    val tz = ZoneId.of(timezone ?: zone)
    return Slot(id, day.atTime(from).atZone(tz).toInstant(), day.atTime(to).atZone(tz).toInstant())
}

class PlanRepository(private val db: TaskfernDatabase, private val events: DataEvents,
                     private val university: UniversitySchedule? = null) {
    private val dao = db.taskDao()

    private data class Stored(val entity: TaskEntity, val task: PlanTask)

    private suspend fun snapshot(): List<Stored> {
        val lists = dao.getLists().associateBy { it.id }
        val steps = dao.exportSubtasks().groupBy { it.taskId }
        val reminders = dao.exportReminders().groupBy { it.taskId }
        return dao.exportTasks().map { row ->
            Stored(row, PlanTask(
                id = row.externalId.orEmpty(), title = row.title, description = row.notes.ifEmpty { null },
                timezone = row.planZone, date = row.plannedDate?.toString(), startTime = row.startTime?.toString(),
                endTime = row.endTime?.toString(), dueDate = row.dueDate?.toString(), dueTime = row.dueTime?.toString(),
                priority = priorities[row.priority], category = lists[row.listId]?.name, subject = row.subject,
                subjectId = row.subjectId, taskType = row.taskType, completed = row.isCompleted, tags = row.tagList,
                subtasks = steps[row.id].orEmpty().sortedBy { it.position }.map { it.title },
                reminders = reminders[row.id].orEmpty().map { it.offsetMinutes }.sortedDescending(),
            ))
        }
    }

    suspend fun export(from: LocalDate?, to: LocalDate?): PlanFile = db.withTransaction {
        require(from == null || to == null || from <= to)
        val rows = snapshot().filter { (row, _) ->
            row.deletedAt == null && (from == null && to == null ||
                listOfNotNull(row.plannedDate, row.dueDate).any { (from == null || it >= from) && (to == null || it <= to) })
        }
        val tasks = rows.map { (row, task) ->
            if (row.externalId != null) task else {
                val id = UUID.randomUUID().toString()
                dao.update(row.copy(externalId = id))
                task.copy(id = id)
            }
        }
        val lessons = university?.period(from ?: LocalDate.of(1,1,1), to ?: LocalDate.of(9999,12,31), LessonSelection.ALL)?.first().orEmpty()
        val configuration = university?.configuration()
        val universityZone = configuration?.universityZone
        val schedule = lessons.map { PlanEvent(it.id, it.source, true, universityZone, it.subject, it.date.toString(), it.start.toString(),
            it.end.toString(), it.room, it.building, it.lessonType, it.teacher, it.subgroup, configuration?.let { settings -> it.isActiveFor(settings.universitySubgroup) }) }
        PlanFile("taskfern-plan", 1, ZoneId.systemDefault().id, tasks, schedule)
    }

    suspend fun preview(file: PlanFile): PlanPreview = db.withTransaction {
        val rows = snapshot()
        val byId = rows.filter { it.entity.externalId != null }.associateBy { it.task.id }
        val localSlots = rows.filter { it.entity.deletedAt == null && !it.entity.archived && !it.entity.isCompleted }
            .mapNotNull { it.task.slot(file.timezone) }
        val proposed = file.tasks.map {
            it.copy(timezone = it.timezone ?: file.timezone, description = it.description?.ifEmpty { null },
                reminders = it.reminders.sortedDescending(), tags = TaskEntity.tagsFromColumn(TaskEntity.tagsToColumn(it.tags)))
        }
        val uniZone = university?.zone()
        val days = proposed.mapNotNull { it.date?.let(LocalDate::parse) }
        val classSlots = if (university == null || uniZone == null || days.isEmpty()) emptyList() else {
            university.period(days.min().minusDays(1), days.max().plusDays(1)).first().map {
                Slot(it.id, it.date.atTime(it.start).atZone(uniZone).toInstant(), it.date.atTime(it.end).atZone(uniZone).toInstant())
            }
        }
        val slots = (localSlots + classSlots + proposed.filterNot { it.completed }.mapNotNull { it.slot(file.timezone) }).sortedBy { it.start }
        PlanPreview(file.timezone, proposed.map { task ->
            val old = byId[task.id]
            val slot = task.slot(file.timezone)
            val conflict = slot != null && slots.any { it.id != task.id && it.start < slot.end && slot.start < it.end }
            PlanEntry(task.copy(completed = old?.entity?.isCompleted ?: task.completed), old?.task, conflict, old != null && (old.entity.deletedAt != null || old.entity.archived ||
                old.entity.isRecurring || old.entity.isPlan))
        })
    }

    suspend fun apply(preview: PlanPreview, selected: Set<String>): Int {
        val changed = db.withTransaction {
            val current = snapshot().filter { it.entity.externalId != null }.associateBy { it.task.id }
            val lists = dao.getLists().associate { it.name to it.id }.toMutableMap()
            val now = System.currentTimeMillis()
            val ids = mutableListOf<Long>()
            for (entry in preview.entries) {
                val task = entry.proposed
                if (task.id !in selected || entry.blocked) continue
                val stored = current[task.id]
                check(stored?.task == entry.previous && stored?.entity?.deletedAt == null &&
                    stored?.entity?.archived != true && stored?.entity?.isRecurring != true && stored?.entity?.isPlan != true) { "stale" }
                val old = stored?.entity
                if (stored?.task == task) continue
                val listId = task.category?.let { name ->
                    lists.getOrPut(name) { dao.insertList(TaskListEntity(name = name, createdAt = now, position = dao.nextListPosition())) }
                }
                val row = (old ?: TaskEntity(title = task.title, createdAt = now, updatedAt = now)).copy(
                    externalId = task.id, title = task.title, notes = task.description.orEmpty(), listId = listId,
                    plannedDate = task.date?.let(LocalDate::parse), startTime = task.startTime?.let(LocalTime::parse),
                    endTime = task.endTime?.let(LocalTime::parse), dueDate = task.dueDate?.let(LocalDate::parse),
                    dueTime = task.dueTime?.let(LocalTime::parse), planZone = task.timezone,
                    subject = task.subject, subjectId = task.subjectId, taskType = task.taskType,
                    priority = priorities.indexOf(task.priority), tags = TaskEntity.tagsToColumn(task.tags),
                    updatedAt = now, isCompleted = old?.isCompleted ?: task.completed,
                    completedAt = old?.completedAt ?: now.takeIf { old == null && task.completed },
                )
                val id = if (old == null) dao.insert(row) else { dao.update(row); old.id }
                val steps = dao.subtasks(id).groupBy { it.title }.mapValues { ArrayDeque(it.value) }
                task.subtasks.forEachIndexed { index, title ->
                    val step = steps[title]?.removeFirstOrNull()
                    if (step == null) dao.insertSubtask(SubtaskEntity(taskId = id, title = title, position = index))
                    else if (step.position != index) dao.setSubtaskPosition(step.id, index)
                }
                steps.values.flatten().forEach { dao.deleteSubtask(it.id) }
                dao.clearReminders(id)
                dao.insertReminders(task.reminders.map { ReminderEntity(taskId = id, offsetMinutes = it) })
                ids.add(id)
            }
            ids
        }
        if (changed.isNotEmpty()) events.tasksChanged(changed)
        return changed.size
    }
}
