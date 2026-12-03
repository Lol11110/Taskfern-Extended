package com.riyadmondol2006.taskfern.live

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.riyadmondol2006.taskfern.AppContainer
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.reminders.Notifications
import com.riyadmondol2006.taskfern.reminders.runAsync
import com.riyadmondol2006.taskfern.university.LessonReminder
import com.riyadmondol2006.taskfern.university.isActiveFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

internal fun remainingAt(end: Long, now: Long): Long = (end - now).coerceAtLeast(0)

internal fun progressAt(start: Long, end: Long, now: Long): Int =
    if (end <= start) 100 else ((now - start).toDouble() / (end - start) * 100).toInt().coerceIn(0, 100)

class LiveTimer(private val context: Context, private val c: AppContainer) {
    private val prefs = context.getSharedPreferences("active_live_timer", Context.MODE_PRIVATE)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    private data class Session(val token: String, val kind: String, val id: String, val start: Long, val end: Long,
                               val allowPromotion: Boolean = true)
    private data class Details(val title: String, val detail: String?, val route: String, val next: String? = null)

    private fun load(): Session? = prefs.getString("token", null)?.let {
        Session(it, prefs.getString("kind", "").orEmpty(), prefs.getString("id", "").orEmpty(),
            prefs.getLong("start", 0), prefs.getLong("end", 0), prefs.getBoolean("promote", true))
    }

    private fun save(s: Session) = prefs.edit(commit = true) {
        putString("token", s.token)
        putString("kind", s.kind)
        putString("id", s.id)
        putLong("start", s.start)
        putLong("end", s.end)
        putBoolean("promote", s.allowPromotion)
    }

    private fun session(kind: String, id: String, start: Long, end: Long, promoted: Boolean = true) =
        Session(UUID.randomUUID().toString(), kind, id, start, end, promoted)

    suspend fun startTask(id: Long) = mutex.withLock {
        val task = c.tasks.get(id) ?: return@withLock
        val now = System.currentTimeMillis()
        val zone = task.planZone?.let(ZoneId::of) ?: ZoneId.systemDefault()
        val plannedEnd = task.plannedDate?.let { date ->
            task.endTime?.let { date.atTime(it).atZone(zone).toInstant().toEpochMilli() }
        }
        val s = session("task", id.toString(), now, plannedEnd?.takeIf { it > now } ?: now + c.settings.current().focusMinutes * 60_000L)
        start(s)
    }

    suspend fun startLesson(id: String, automatic: Boolean = false) = mutex.withLock {
        val now = System.currentTimeMillis()
        if (automatic) {
            if (!c.settings.current().liveAutoLessons || !canAutoStartLessons()) return@withLock
            if (load()?.let { it.kind != "test" && it.end > now } == true) return@withLock
        }
        val lesson = c.database.universityDao().get(id) ?: return@withLock
        val zone = c.university.zone()
        val start = lesson.date.atTime(lesson.start).atZone(zone).toInstant().toEpochMilli()
        val end = lesson.date.atTime(lesson.end).atZone(zone).toInstant().toEpochMilli()
        if (now in start until end) start(session("lesson", id, start, end))
    }

    suspend fun test(promoted: Boolean) = mutex.withLock {
        val now = System.currentTimeMillis()
        start(session("test", "", now - 60_000, now + 240_000, promoted))
    }

    private suspend fun details(s: Session): Details? {
        val settings = c.settings.current()
        if (!settings.liveEnabled) return null
        return when (s.kind) {
            "task" -> {
                if (!settings.liveTasks) return null
                val id = s.id.toLong()
                val task = c.tasks.get(id)?.takeIf { !it.isCompleted && !it.archived && it.deletedAt == null } ?: return null
                val list = task.listId?.let { target -> c.tasks.getLists().firstOrNull { it.id == target }?.name }
                val next = c.tasks.observeOpenRows().first().asSequence().map { it.task }.filter { it.id != id && it.recurrence?.paused != true }
                    .mapNotNull { other ->
                        val day = other.plannedDate ?: return@mapNotNull null
                        val time = other.startTime ?: return@mapNotNull null
                        val zone = other.planZone?.let(ZoneId::of) ?: ZoneId.systemDefault()
                        day.atTime(time).atZone(zone).toInstant().toEpochMilli() to other.title
                    }.filter { it.first >= s.end }.minByOrNull { it.first }?.second
                Details(task.title, task.subject ?: list, "taskfern://task/$id", next)
            }
            "lesson" -> {
                if (!settings.liveLessons) return null
                val lesson = c.database.universityDao().get(s.id)?.takeIf {
                    it.groupName == settings.universityGroup && it.isActiveFor(settings.universitySubgroup)
                } ?: return null
                val zone = c.university.zone()
                val start = lesson.date.atTime(lesson.start).atZone(zone).toInstant().toEpochMilli()
                val end = lesson.date.atTime(lesson.end).atZone(zone).toInstant().toEpochMilli()
                if (start != s.start || end != s.end) return null
                val next = c.university.period(lesson.date, lesson.date.plusDays(7)).first().firstOrNull {
                    it.date > lesson.date || it.id != lesson.id && it.start >= lesson.end
                }
                Details(lesson.subject, listOfNotNull(lesson.lessonType, lesson.room).joinToString(" · "), "taskfern://calendar", next?.subject)
            }
            else -> Details(context.getString(R.string.live_test), null, "taskfern://today")
        }
    }

    private suspend fun start(s: Session) {
        val info = details(s) ?: return
        if (!Notifications.canPost(context)) return
        save(s)
        publish(s, info)
    }

    suspend fun restore() = mutex.withLock {
        val saved = load() ?: return@withLock
        val now = System.currentTimeMillis()
        val current = if (saved.kind == "lesson") {
            val lesson = c.database.universityDao().get(saved.id)
            val zone = c.university.zone()
            lesson?.let {
                val start = it.date.atTime(it.start).atZone(zone).toInstant().toEpochMilli()
                val end = it.date.atTime(it.end).atZone(zone).toInstant().toEpochMilli()
                saved.copy(start = start, end = end).takeIf { now in start until end }
            }
        } else saved
        val data = current?.let { details(it) }
        if (current == null || data == null || remainingAt(current.end, now) == 0L || !Notifications.canPost(context)) {
            clear()
        } else {
            if (current != saved) save(current)
            publish(current, data)
        }
    }

    suspend fun action(token: String, action: String) = mutex.withLock {
        val s = load()?.takeIf { it.token == token } ?: return@withLock
        if (action == "hide") {
            clear()
            return@withLock
        }
        val info = details(s)
        if (info == null || s.end <= System.currentTimeMillis()) {
            clear()
            return@withLock
        }
        when (action) {
            "complete" -> {
                if (s.kind == "task") c.tasks.complete(s.id.toLong())
                clear()
            }
            "extend" -> if (s.kind == "task") {
                val next = s.end + 15 * 60_000
                if (overlaps(s, next)) publish(s, info, context.getString(R.string.live_conflict))
                else {
                    val updated = s.copy(end = next)
                    save(updated)
                    publish(updated, details(updated) ?: info)
                }
            }
            "tick" -> publish(s, info)
        }
    }

    private suspend fun overlaps(s: Session, end: Long): Boolean {
        val zone = c.university.zone()
        val from = Instant.ofEpochMilli(s.end).atZone(zone).toLocalDate()
        val to = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        fun overlaps(start: Long, finish: Long) = start < end && s.end < finish
        if (c.university.period(from, to).first().any {
            overlaps(it.date.atTime(it.start).atZone(zone).toInstant().toEpochMilli(),
                it.date.atTime(it.end).atZone(zone).toInstant().toEpochMilli())
        }) return true
        return c.tasks.observeOpenRows().first().any { row ->
            val t = row.task
            val date = t.plannedDate ?: t.dueDate
            val start = t.startTime ?: t.dueTime
            if (t.id.toString() == s.id || date == null || start == null || t.recurrence?.paused == true) false
            else {
                val taskZone = t.planZone?.let(ZoneId::of) ?: ZoneId.systemDefault()
                val begins = date.atTime(start).atZone(taskZone).toInstant().toEpochMilli()
                val ends = t.endTime?.let { date.atTime(it).atZone(taskZone).toInstant().toEpochMilli() } ?: begins + 1
                overlaps(begins, ends)
            }
        }
    }

    private fun intent(token: String, action: String): PendingIntent {
        val intent = Intent(context, LiveTimerReceiver::class.java).setAction(action)
            .setData((if (action == "tick") "taskfern://live/tick" else "taskfern://live/$action/$token").toUri()).putExtra("token", token)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun clear() {
        prefs.edit(commit = true) { clear() }
        alarms.cancel(intent("", "tick"))
        manager.cancel(ID)
    }

    private fun publish(s: Session, details: Details, note: String? = null) {
        val now = System.currentTimeMillis()
        val remaining = remainingAt(s.end, now)
        if (remaining <= 0) { clear(); return }
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.live_title), NotificationManager.IMPORTANCE_LOW))
        if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) {
            clear()
            return
        }
        val format = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
        val content = listOfNotNull(
            "${format.format(Instant.ofEpochMilli(s.start))}–${format.format(Instant.ofEpochMilli(s.end))}",
            details.detail?.ifBlank { null },
            details.next?.let { context.getString(R.string.live_next, it) }, note,
        ).joinToString(" · ")
        val progress = progressAt(s.start, s.end, now)
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_taskfern).setContentTitle(details.title).setContentText(content)
            .setContentIntent(Notifications.openIntent(context, details.route, ID))
            .setWhen(s.end).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
            .setOnlyAlertOnce(true).setOngoing(true).setTimeoutAfter(remaining)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setDeleteIntent(intent(s.token, "hide"))
            .addAction(0, context.getString(R.string.live_hide), intent(s.token, "hide"))
        if (Build.VERSION.SDK_INT >= 36 && s.allowPromotion) {
            builder.setStyle(NotificationCompat.ProgressStyle()
                .addProgressSegment(NotificationCompat.ProgressStyle.Segment(100)).setProgress(progress))
                .setRequestPromotedOngoing(true)
        } else builder.setProgress(100, progress, false)
        if (s.kind == "task") {
            builder.addAction(0, context.getString(R.string.live_complete), intent(s.token, "complete"))
            builder.addAction(0, context.getString(R.string.live_extend), intent(s.token, "extend"))
        }
        try {
            manager.notify(ID, builder.build())
            if (s.kind == "lesson") manager.cancel(s.id, LessonReminder.NOTIFICATION_ID)
        } catch (_: SecurityException) {
            clear()
            return
        }
        // The system owns the countdown and timeout. These infrequent milestones refresh the progress bar.
        val next = minOf(now + 5 * 60_000, s.end)
        alarms.set(AlarmManager.RTC, next, intent(s.token, "tick"))
    }

    internal fun canAutoStartLessons(): Boolean =
        Build.VERSION.SDK_INT >= 36 &&
            Notifications.canPost(context) &&
            manager.canPostPromotedNotifications() &&
            manager.getNotificationChannel(CHANNEL)?.let { it.importance > NotificationManager.IMPORTANCE_MIN } != false

    fun diagnostics(): LiveDiagnostics {
        val n = manager.activeNotifications.firstOrNull { it.id == ID }?.notification
        val channel = manager.getNotificationChannel(CHANNEL)
        return LiveDiagnostics(Notifications.canPost(context), Build.VERSION.SDK_INT >= 36,
            if (Build.VERSION.SDK_INT >= 36) manager.canPostPromotedNotifications() else false,
            if (Build.VERSION.SDK_INT >= 36) n?.hasPromotableCharacteristics() else null,
            if (Build.VERSION.SDK_INT >= 36) n?.let { it.flags and Notification.FLAG_PROMOTED_ONGOING != 0 } else null,
            channel?.let { it.importance != NotificationManager.IMPORTANCE_NONE })
    }

    companion object {
        const val CHANNEL = "live_timer"
        private const val ID = 9
    }
}

data class LiveDiagnostics(val allowed: Boolean, val api: Boolean, val promotionAllowed: Boolean,
                           val eligible: Boolean?, val promoted: Boolean?, val channelEnabled: Boolean?)

class LiveTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val token = intent.getStringExtra("token") ?: return
        val action = intent.action ?: return
        runAsync { (context.applicationContext as TaskfernApp).container.live.action(token, action) }
    }
}
