package com.riyadmondol2006.taskfern.reminders

import com.riyadmondol2006.taskfern.data.db.TaskEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

enum class BriefSection { TIMELINE, PRIORITY, OVERDUE, DEADLINES, FREE, CONFLICTS }

data class AgendaItem(val title: String, val start: LocalTime?, val end: LocalTime?, val lesson: Boolean = false)
data class DayBriefing(
    val timeline: List<AgendaItem>,
    val high: List<String>,
    val overdue: List<String>,
    val deadlines: List<String>,
    val free: List<Pair<LocalTime, LocalTime>>,
    val conflicts: List<String>,
) {
    fun displayedFree(minimumMinutes: Int): List<Pair<LocalTime, LocalTime>> =
        free.filter { (start, end) -> java.time.Duration.between(start, end).toMinutes() >= minimumMinutes }

    companion object {
        fun build(today: LocalDate, zone: ZoneId, tasks: List<TaskEntity>, lessons: List<AgendaItem> = emptyList()): DayBriefing {
            val active = tasks.filter { !it.isCompleted && !it.archived && it.deletedAt == null && it.recurrence?.paused != true }
            val timeline = lessons.toMutableList()
            val high = mutableListOf<String>()
            val overdue = mutableListOf<String>()
            val deadlines = mutableListOf<String>()
            for (task in active) {
                val tz = task.planZone?.let(ZoneId::of) ?: zone
                val date = task.plannedDate ?: task.dueDate
                val time = if (task.plannedDate != null) task.startTime else task.dueTime
                val local = time?.let { date?.atTime(it)?.atZone(tz)?.withZoneSameInstant(zone) }
                val due = task.dueTime?.let { task.dueDate?.atTime(it)?.atZone(tz)?.withZoneSameInstant(zone)?.toLocalDate() } ?: task.dueDate
                if ((local?.toLocalDate() ?: date) == today && !task.isPlan) {
                    val end = task.endTime?.let { date?.atTime(it)?.atZone(tz)?.withZoneSameInstant(zone)?.toLocalTime() }
                    timeline.add(AgendaItem(listOfNotNull(task.title, task.subject).joinToString(" · "), local?.toLocalTime(), end))
                    if (task.priority == 3) high.add(task.title)
                }
                if (due != null && due < today) overdue.add(task.title)
                if (due != null && due >= today && due <= today.plusDays(3)) deadlines.add("$due · ${task.title}")
            }
            timeline.sortWith(compareBy<AgendaItem> { it.start == null }.thenBy { it.start }.thenBy { it.title })
            val free = mutableListOf<Pair<LocalTime, LocalTime>>()
            val conflicts = linkedSetOf<String>()
            var last: AgendaItem? = null
            for (item in timeline) {
                val start = item.start ?: continue
                val end = item.end ?: start
                if (end < start) continue
                val previous = last
                val until = previous?.end
                if (until != null && start < until) {
                    conflicts.add(previous.title)
                    conflicts.add(item.title)
                }
                if (until != null && start > until) free.add(until to start)
                if (until == null || end > until) last = item
            }
            return DayBriefing(timeline, high, overdue, deadlines.sorted(), free, conflicts.toList())
        }
    }
}
