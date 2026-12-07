package com.riyadmondol2006.taskfern.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.data.db.WidgetKind
import com.riyadmondol2006.taskfern.university.Lesson
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ScheduleSnapshot(val now: LocalDateTime, val group: String, val lessons: List<Lesson>, val breakMinutes: Long?)

internal fun scheduleSnapshot(now: LocalDateTime, group: String, ordered: List<Lesson>): ScheduleSnapshot {
    val upcoming = ordered.asSequence().filter { it.date.atTime(it.end) > now }.take(4).toList()
    val next = upcoming.firstOrNull()
    val today = now.toLocalDate()
    val onBreak = next != null && next.date == today && next.start > now.toLocalTime() &&
        ordered.any { it.date == today && it.end <= now.toLocalTime() }
    val minutes = if (onBreak) {
        (Duration.between(now.withNano(0), today.atTime(next!!.start)).seconds + 59) / 60
    } else null
    return ScheduleSnapshot(now, group, upcoming, minutes)
}

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ScheduleWidget()

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetSignals.bump(WidgetKind.SCHEDULE)
        super.onUpdate(context, manager, ids)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        ids.forEach { alarms.cancel(boundaryUpdate(context, it)) }
        super.onDeleted(context, ids)
    }
}

private fun boundaryUpdate(context: Context, id: Int): PendingIntent {
    val update = Intent(context, ScheduleWidgetReceiver::class.java)
        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))
    return PendingIntent.getBroadcast(context, id, update, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

class ScheduleWidget : TaskfernWidget<ScheduleSnapshot>(WidgetKind.SCHEDULE) {
    override suspend fun load(context: Context, appWidgetId: Int): ScheduleSnapshot {
        val university = WidgetData.container(context).university
        val settings = university.configuration()
        val zone = ZoneId.of(settings.universityZone)
        val now = LocalDateTime.now(zone)
        val today = now.toLocalDate()
        val snapshot = scheduleSnapshot(now, settings.universityGroup, university.period(today, today.plusMonths(6)).first())
        val lessons = snapshot.lessons
        val boundary = lessons.flatMap { listOf(it.date.atTime(it.start), it.date.atTime(it.end)) }
            .filter { it > now }.minOrNull()
        val active = lessons.firstOrNull()?.let { it.date.atTime(it.start) <= now } == true
        val refresh = if ((active || snapshot.breakMinutes != null) && boundary != null) minOf(boundary, now.withSecond(0).withNano(0).plusMinutes(1)) else boundary
        val alarms = context.getSystemService(AlarmManager::class.java)
        val update = boundaryUpdate(context, appWidgetId)
        if (refresh == null) alarms.cancel(update)
        else alarms.set(AlarmManager.RTC, refresh.atZone(zone).toInstant().toEpochMilli(), update)
        return snapshot
    }

    @Composable
    override fun Content(data: ScheduleSnapshot, appWidgetId: Int) {
        val context = LocalContext.current
        val size = LocalSize.current
        val lesson = data.lessons.firstOrNull()
        val active = lesson != null && lesson.date.atTime(lesson.start) <= data.now
        val dateFormat = DateTimeFormatter.ofPattern("dd.MM")
        Row(GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(ImageProvider(R.drawable.schedule_widget_surface))
            .clickable(actionStartActivity(WidgetIntents.calendar(context))).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().padding(horizontal = 4.dp)) {
                val heading = context.getString(when {
                    active -> R.string.schedule_widget_current
                    data.breakMinutes != null -> R.string.schedule_widget_where_next
                    else -> R.string.schedule_widget_next
                })
                if (active && lesson != null) {
                    val remaining = Duration.between(data.now, lesson.date.atTime(lesson.end)).seconds
                    val minutes = ((remaining + 59) / 60).coerceAtLeast(1)
                    ScheduleText("$heading · ${context.getString(R.string.glass_minutes, minutes)}", 11, accent = true)
                } else ScheduleText(heading, 11, accent = true)
                if (lesson == null) {
                    ScheduleText(context.getString(R.string.schedule_widget_empty), 16, lines = 2)
                } else if (data.breakMinutes != null) {
                    val countdown = context.getString(R.string.schedule_widget_in_minutes, data.breakMinutes)
                    val destination = lesson.room?.takeIf { it.isNotBlank() } ?: lesson.building?.takeIf { it.isNotBlank() }
                    ScheduleText(listOfNotNull(destination, countdown).joinToString(" · "), 19, lines = 2)
                    ScheduleText(lesson.subject, 13)
                    ScheduleText("${lesson.start}–${lesson.end}", 11, muted = true)
                } else {
                    ScheduleText(lesson.subject, 17, lines = if (size.height >= 128.dp) 2 else 1)
                    ScheduleText("${lesson.start}–${lesson.end}", 17)
                    ScheduleText(listOfNotNull(lesson.room, lesson.lessonType).joinToString(" · "), 11, muted = true)
                }
                if (data.breakMinutes == null) ScheduleText(listOfNotNull(lesson?.date?.format(dateFormat), data.group).joinToString(" · "), 11, muted = true)
                if (active && lesson != null) {
                    val duration = Duration.between(lesson.start, lesson.end).seconds.coerceAtLeast(1)
                    val elapsed = Duration.between(lesson.date.atTime(lesson.start), data.now).seconds
                    Spacer(GlanceModifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = (elapsed.toFloat() / duration).coerceIn(0f, 1f),
                        modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                        color = ColorProvider(Color(0xFFA8D9BA)),
                        backgroundColor = ColorProvider(Color(0xFF34433D)),
                    )
                }
            }
            if (data.lessons.size > 1 && size.width >= 240.dp) {
                Spacer(GlanceModifier.width(6.dp))
                Column(GlanceModifier.defaultWeight().background(ImageProvider(R.drawable.schedule_widget_panel)).padding(8.dp)) {
                    ScheduleText(context.getString(R.string.schedule_widget_later), 11, accent = true)
                    val count = when {
                        size.height >= 166.dp -> 3
                        size.height >= 120.dp -> 2
                        else -> 1
                    }
                    data.lessons.drop(1).take(count).forEach {
                        Spacer(GlanceModifier.height(3.dp))
                        ScheduleText(it.subject, 13)
                        val whenText = if (it.date == data.now.toLocalDate()) it.start.toString() else "${it.date.format(dateFormat)} · ${it.start}"
                        ScheduleText(listOfNotNull(whenText, it.room).joinToString(" · "), 11, muted = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleText(value: String, size: Int, lines: Int = 1, muted: Boolean = false, accent: Boolean = false) {
    if (value.isBlank()) return
    val color = when {
        accent -> Color(0xFFA8D9BA)
        muted -> Color(0xFFBEC1CA)
        else -> Color.White
    }
    Text(value, maxLines = lines, style = TextStyle(color = ColorProvider(color), fontSize = size.sp,
        fontWeight = if (muted) FontWeight.Normal else FontWeight.Bold))
}
