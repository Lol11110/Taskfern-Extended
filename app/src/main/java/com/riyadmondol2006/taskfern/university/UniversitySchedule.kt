package com.riyadmondol2006.taskfern.university

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.withTransaction
import androidx.work.*
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.data.db.TaskfernDatabase
import com.riyadmondol2006.taskfern.data.prefs.Settings
import com.riyadmondol2006.taskfern.data.prefs.SettingsRepository
import com.riyadmondol2006.taskfern.reminders.Notifications
import com.riyadmondol2006.taskfern.reminders.runAsync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*
import java.util.concurrent.TimeUnit

enum class LessonSelection { ACTIVE, VISIBLE, ALL }

internal fun Lesson.belongsTo(subgroup: String): Boolean =
    subgroup == "0" || this.subgroup.isNullOrBlank() || this.subgroup == subgroup

internal fun Lesson.isActiveFor(subgroup: String): Boolean = status == "scheduled" && belongsTo(subgroup)

internal fun nextActiveLesson(ordered: List<Lesson>, subgroup: String, zone: ZoneId, now: Instant): Lesson? =
    ordered.firstOrNull { it.isActiveFor(subgroup) && it.date.atTime(it.start).atZone(zone).toInstant() > now }

class UniversitySchedule(private val db: TaskfernDatabase, private val settings: SettingsRepository,
                         private val provider: ScheduleProvider = KnrtuScheduleProvider()) {
    private val dao = db.universityDao()
    private val mutex = Mutex()

    fun period(from: LocalDate, to: LocalDate, selection: LessonSelection = LessonSelection.ACTIVE): Flow<List<Lesson>> =
        settings.settings.map { Triple(it.universityGroup, it.universitySubgroup, it.showOtherSubgroups) }
            .distinctUntilChanged().flatMapLatest { (group, subgroup, showOthers) ->
                dao.period(group, from, to).map { lessons ->
                    when (selection) {
                        LessonSelection.ACTIVE -> lessons.filter { it.isActiveFor(subgroup) }
                        LessonSelection.VISIBLE -> lessons.filter { showOthers || it.belongsTo(subgroup) }
                        LessonSelection.ALL -> lessons
                    }
                }
            }

    suspend fun configuration(): Settings = settings.current()

    suspend fun zone(): ZoneId = ZoneId.of(settings.current().universityZone)

    fun subjects() = settings.settings.map { it.universityGroup }.distinctUntilChanged().flatMapLatest(dao::subjects)

    suspend fun refresh() = mutex.withLock {
        val s = settings.current()
        val rows = provider.load(s.universityGroup, s.universityFaculty, LocalDate.now(ZoneId.of(s.universityZone)))
        require(rows.isNotEmpty() && rows.all { it.groupName == s.universityGroup } && rows.distinctBy { it.id }.size == rows.size)
        db.withTransaction {
            val old = dao.snapshot(s.universityGroup)
            val ids = rows.mapTo(HashSet()) { it.id }
            // KNRTU has no cancellation flag. Keep the last known event as unconfirmed when it disappears.
            dao.upsert(old.filter { it.id !in ids && it.status == "scheduled" }.map { it.copy(status = "unconfirmed") })
            dao.upsert(rows)
        }
    }

    companion object {
        fun configure(context: Context, settings: Settings) {
            val wm = WorkManager.getInstance(context)
            if (settings.universityEnabled) {
                val request = PeriodicWorkRequestBuilder<UniversityWorker>(settings.universityHours.toLong(), TimeUnit.HOURS)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES).build()
                wm.enqueueUniquePeriodicWork("university-periodic", ExistingPeriodicWorkPolicy.UPDATE, request)
            } else wm.cancelUniqueWork("university-periodic")
        }

        fun refreshNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork("university-manual", ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<UniversityWorker>().setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build())
        }
    }
}

class UniversityWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as TaskfernApp).container
        return try {
            c.university.refresh()
            LessonReminder.arm(applicationContext)
            c.live.restore()
            c.widgets.refreshAll()
            Result.success()
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: java.io.IOException) { if (runAttemptCount < 4) Result.retry() else Result.failure() }
        catch (_: IllegalArgumentException) { Result.failure() }
        catch (_: NoSuchElementException) { Result.failure() }
    }
}

class LessonReminder : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync {
        val c = (context.applicationContext as TaskfernApp).container
        val s = c.settings.current()
        val now = Instant.now()
        val zone = ZoneId.of(s.universityZone)
        val day = LocalDate.now(zone)
        if (s.universityReminder >= 0 && Notifications.canPost(context)) {
            val at = intent.getLongExtra("at", 0)
            for (lesson in c.university.period(day, day.plusDays(1)).first()) {
                val start = lesson.date.atTime(lesson.start).atZone(zone).toInstant()
                if (start.minusSeconds(s.universityReminder * 60L).toEpochMilli() != at || now >= start) continue
                val title = listOfNotNull(lesson.room, lesson.subject).joinToString(" · ")
                val detail = listOfNotNull("${lesson.start}–${lesson.end}", lesson.lessonType, lesson.building,
                    lesson.teacher, lesson.subgroup?.let { context.getString(R.string.uni_subgroup_value, it) }).joinToString(" · ")
                val notification = NotificationCompat.Builder(context, Notifications.CHANNEL_REMINDERS)
                    .setSmallIcon(R.drawable.ic_stat_taskfern).setContentTitle(title).setContentText(detail)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(detail)).setAutoCancel(true)
                    .setContentIntent(Notifications.openIntent(context, "taskfern://calendar", 0)).build()
                try { NotificationManagerCompat.from(context).notify(lesson.id, 0, notification) } catch (_: SecurityException) {}
            }
        }
        arm(context)
    }

    companion object {
        private val lock = Mutex()
        suspend fun arm(context: Context) = lock.withLock {
            val c = (context.applicationContext as TaskfernApp).container
            val s = c.settings.current()
            val alarm = context.getSystemService(AlarmManager::class.java)
            val intent = Intent(context, LessonReminder::class.java)
            val now = Instant.now()
            val zone = ZoneId.of(s.universityZone)
            val day = LocalDate.now(zone)
            val at = if (s.universityReminder < 0) null else c.university.period(day, day.plusYears(1)).first().asSequence()
                .map { it.date.atTime(it.start).atZone(zone).toInstant().minusSeconds(s.universityReminder * 60L) }
                .filter { it > now }.minOrNull()?.toEpochMilli()
            val pending = PendingIntent.getBroadcast(context, 0, intent.putExtra("at", at ?: 0L),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (at == null) alarm.cancel(pending)
            else {
                try {
                    if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                    else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                } catch (_: SecurityException) { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending) }
            }
        }
    }
}
