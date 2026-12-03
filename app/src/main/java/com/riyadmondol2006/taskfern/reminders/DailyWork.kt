package com.riyadmondol2006.taskfern.reminders

import com.riyadmondol2006.taskfern.domain.LogicalDay
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.ui.common.Formatters
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Two small once-a-day jobs, each re-enqueued for the next day when it runs. WorkManager keeps them across reboots and
 * lets Android batch them, which is fine because neither needs to-the-minute precision:
 *  - [DayRolloverWorker] just after midnight: refreshes widgets so "Today" means today, and empties old trash.
 *  - [DailyAgendaWorker] at the user's chosen time, when enabled: one quiet summary notification.
 */
object DailyWork {
    private const val ROLLOVER = "day_rollover"
    private const val AGENDA = "daily_agenda"

    fun scheduleRollover(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        val now = LocalDateTime.now()
        // One minute after the user's day start (midnight by default).
        val next = LogicalDay.nextStart(now).plusMinutes(1)
        val request = OneTimeWorkRequestBuilder<DayRolloverWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(ROLLOVER, policy, request)
    }

    fun scheduleAgenda(context: Context, enabled: Boolean, minuteOfDay: Int, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(AGENDA)
            return
        }
        val now = java.time.ZonedDateTime.now()
        var next = now.toLocalDate().atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)).atZone(now.zone)
        if (!next.isAfter(now)) next = now.toLocalDate().plusDays(1).atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)).atZone(now.zone)
        val request = OneTimeWorkRequestBuilder<DailyAgendaWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(AGENDA, policy, request)
    }
}

class DayRolloverWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as TaskfernApp).container
        c.tasks.purgeTrashOlderThan(c.settings.current().trashRetentionDays)
        c.widgets.refreshAll()
        DailyWork.scheduleRollover(applicationContext)
        return Result.success()
    }
}

class DailyAgendaWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as TaskfernApp).container
        val settings = c.settings.current()
        if (settings.dailyAgendaEnabled) {
            val ctx = applicationContext
            val today = LocalDate.now()
            if (Notifications.canPost(ctx)) {
                val zone = java.time.ZoneId.systemDefault()
                val universityZone = c.university.zone()
                val cached = c.university.period(today.minusDays(1), today.plusDays(1)).first()
                val lessons = cached.mapNotNull {
                    val start = it.date.atTime(it.start).atZone(universityZone).withZoneSameInstant(zone)
                    val end = it.date.atTime(it.end).atZone(universityZone).withZoneSameInstant(zone)
                    if (start.toLocalDate() != today) null
                    else AgendaItem(listOfNotNull(it.subject, it.lessonType, it.room, it.building).joinToString(" · "),
                        start.toLocalTime(), end.takeIf { value -> value.toLocalDate() == today }?.toLocalTime(), true)
                }
                val data = DayBriefing.build(today, java.time.ZoneId.systemDefault(),
                    c.tasks.observeOpenRows().first().map { it.task }, lessons)
                val sections = ctx.resources.getStringArray(R.array.brief_sections)
                val lines = mutableListOf<String>()
                fun add(section: BriefSection, entries: List<String>) {
                    if (section.name !in settings.agendaSections) return
                    entries.forEach { line ->
                        lines.add(if (section == BriefSection.TIMELINE) line else "${sections[section.ordinal]} · $line")
                    }
                }
                add(BriefSection.TIMELINE, data.timeline.map { item ->
                    val time = listOfNotNull(item.start, item.end).joinToString("–") { Formatters.time(ctx, it) }
                    listOf(time, item.title).filter(String::isNotEmpty).joinToString(" · ")
                })
                val lastSync = cached.maxOfOrNull { it.updatedAt }
                if (BriefSection.TIMELINE.name in settings.agendaSections && lastSync != null &&
                    System.currentTimeMillis() - lastSync > java.time.Duration.ofHours(settings.universityHours.toLong()).toMillis()) {
                    val lastDate = java.time.Instant.ofEpochMilli(lastSync).atZone(zone).toLocalDate()
                    lines.add(0, ctx.getString(R.string.brief_cache_date, lastDate.toString()))
                }
                add(BriefSection.PRIORITY, data.high)
                add(BriefSection.OVERDUE, data.overdue)
                add(BriefSection.DEADLINES, data.deadlines)
                add(BriefSection.FREE, data.displayedFree(settings.freeTimeMinimum).map { (a, b) -> "${Formatters.time(ctx, a)}–${Formatters.time(ctx, b)}" })
                add(BriefSection.CONFLICTS, data.conflicts)
                val date = java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL)
                    .withLocale(ctx.resources.configuration.locales[0]).format(today)
                val summary = ctx.getString(R.string.brief_counts, data.timeline.count { !it.lesson }, data.timeline.count { it.lesson }, data.overdue.size)
                if (c.settings.claimAgenda(today.toEpochDay())) Notifications.showAgenda(ctx, date, listOf(summary) + lines, settings.agendaPrivate)
            }
            DailyWork.scheduleAgenda(ctx, true, settings.dailyAgendaMinutes, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
        return Result.success()
    }
}
