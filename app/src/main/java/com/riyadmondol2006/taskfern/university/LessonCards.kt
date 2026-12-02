package com.riyadmondol2006.taskfern.university

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.live.LiveStartButton
import kotlinx.coroutines.launch
import com.riyadmondol2006.taskfern.data.db.TaskRow
import com.riyadmondol2006.taskfern.data.prefs.Settings
import com.riyadmondol2006.taskfern.reminders.AgendaItem
import com.riyadmondol2006.taskfern.reminders.DayBriefing
import com.riyadmondol2006.taskfern.ui.common.Formatters
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun UniversityDay(
    date: LocalDate,
    today: LocalDate,
    lessons: List<Lesson>,
    tasks: List<TaskRow>,
    settings: Settings,
    upcoming: List<Lesson> = emptyList(),
    select: (LocalDate) -> Unit,
) {
    val context = LocalContext.current
    val zone = remember(settings.universityZone) { ZoneId.of(settings.universityZone) }
    val now by produceState(Instant.now()) {
        while (true) {
            val current = System.currentTimeMillis()
            value = Instant.ofEpochMilli(current)
            delay(60_000 - current % 60_000)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { select(date.minusDays(1)) }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.uni_previous_day))
            }
            Column(Modifier.weight(1f)) {
                val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                Text(DateTimeFormatter.ofPattern("EEE, d MMM", locale).format(date), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.uni_group_label, settings.universityGroup), style = MaterialTheme.typography.labelMedium)
            }
            if (date != today) TextButton(onClick = { select(today) }) { Text(stringResource(R.string.uni_today)) }
            IconButton(onClick = { select(date.plusDays(1)) }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.uni_next_day))
            }
        }
        if (date == today) {
            val next = nextActiveLesson(upcoming, settings.universitySubgroup, zone, now)
            if (next != null) {
                val remaining = java.time.Duration.between(now, next.date.atTime(next.start).atZone(zone).toInstant())
                val minutes = (remaining.seconds + 59).div(60).coerceAtLeast(1)
                val label = if (minutes < 60) stringResource(R.string.uni_next_minutes, next.subject, minutes)
                    else stringResource(R.string.uni_next_at, next.subject, Formatters.shortDate(next.date), Formatters.time(context, next.start))
                Text(label, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        AnimatedContent(date, label = "class day") { day ->
            val rows = lessons.filter { it.date == day }
            val active = rows.filter { it.isActiveFor(settings.universitySubgroup) }
            val free = DayBriefing.build(day, zone, tasks.map { it.task },
                active.map { AgendaItem(it.subject, it.start, it.end, true) }).displayedFree(settings.freeTimeMinimum)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (rows.isEmpty()) Text(stringResource(R.string.uni_no_classes), Modifier.padding(horizontal = 8.dp))
                rows.forEach { lesson ->
                    key(lesson.id) { LessonCard(lesson, settings, zone, now) }
                }
                if (free.isNotEmpty()) {
                    Text(
                        stringResource(R.string.uni_free_intervals, free.joinToString(" · ") { (start, end) ->
                            "${Formatters.time(context, start)}–${Formatters.time(context, end)}"
                        }),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonCard(lesson: Lesson, settings: Settings, zone: ZoneId, now: Instant) {
    val context = LocalContext.current
    val belongs = lesson.belongsTo(settings.universitySubgroup)
    val start = lesson.date.atTime(lesson.start).atZone(zone).toInstant()
    val end = lesson.date.atTime(lesson.end).atZone(zone).toInstant()
    val running = lesson.isActiveFor(settings.universitySubgroup) && now >= start && now < end
    val past = now >= end
    val muted = (!belongs && settings.dimOtherSubgroups) || past || lesson.status != "scheduled"
    val colors = MaterialTheme.colorScheme
    val clockWidth = (64 * LocalDensity.current.fontScale).coerceIn(64f, 104f).dp
    val accent = if (muted) colors.onSurfaceVariant else Color(settings.universityColor)
    val tag = when {
        lesson.status == "cancelled" -> R.string.uni_cancelled
        lesson.status == "moved" -> R.string.uni_moved
        lesson.status != "scheduled" -> R.string.uni_unconfirmed
        !belongs -> R.string.uni_other_subgroup
        running -> R.string.uni_in_progress
        past -> R.string.uni_ended
        else -> null
    }
    val metadata = listOfNotNull(lesson.room, lesson.building?.let { stringResource(R.string.uni_building, it) }, lesson.lessonType,
        lesson.subgroup?.let { stringResource(R.string.uni_subgroup_value, it) }).joinToString(" · ")
    val tagText = tag?.let { stringResource(it) }
    var details by rememberSaveable(lesson.id) { mutableStateOf(false) }
    val progress by animateFloatAsState(
        if (running) ((now.epochSecond - start.epochSecond).toFloat() /
            (end.epochSecond - start.epochSecond).coerceAtLeast(1)).coerceIn(0f, 1f) else 0f,
        label = "class progress",
    )
    Surface(
        onClick = { details = true },
        color = if (running) colors.secondaryContainer else if (muted) colors.surfaceContainerLow else colors.surfaceContainer,
        contentColor = if (muted) colors.onSurfaceVariant else colors.onSurface,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Column(Modifier.width(clockWidth), horizontalAlignment = Alignment.Start) {
                    Text(Formatters.time(context, lesson.start), style = MaterialTheme.typography.labelLarge)
                    Text(Formatters.time(context, lesson.end), style = MaterialTheme.typography.labelMedium)
                }
                Column(Modifier.weight(1f)) {
                    Text(lesson.subject, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (metadata.isNotEmpty()) Text(metadata, style = MaterialTheme.typography.bodySmall)
                    lesson.teacher?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    tagText?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                }
                val icon = when (lesson.lessonType?.uppercase()) {
                    "ЛР", "ЛАБ" -> Icons.Outlined.Science
                    "ЛЕКЦ" -> Icons.Outlined.School
                    else -> Icons.Outlined.Event
                }
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = accent)
            }
            if (running) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
    val scope = rememberCoroutineScope()
    if (details) AlertDialog(
        onDismissRequest = { details = false },
        title = { Text(lesson.subject) },
        text = {
            Text(listOfNotNull(
                "${Formatters.time(context, lesson.start)}–${Formatters.time(context, lesson.end)}",
                metadata.ifEmpty { null }, lesson.teacher, tagText,
            ).joinToString("\n"))
        },
        confirmButton = {
            if (running && settings.liveEnabled && settings.liveLessons) {
                val container = (context.applicationContext as TaskfernApp).container
                LiveStartButton {
                    scope.launch { container.live.startLesson(lesson.id) }
                    details = false
                }
            } else TextButton(onClick = { details = false }) { Text(stringResource(R.string.uni_close)) }
        },
        dismissButton = if (running && settings.liveEnabled && settings.liveLessons) ({
            TextButton(onClick = { details = false }) { Text(stringResource(R.string.uni_close)) }
        }) else null,
    )
}
