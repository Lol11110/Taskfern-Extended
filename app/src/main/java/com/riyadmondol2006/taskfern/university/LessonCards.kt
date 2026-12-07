package com.riyadmondol2006.taskfern.university

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.MenuBook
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
import androidx.core.app.NotificationManagerCompat
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.live.LiveStartButton
import kotlinx.coroutines.launch
import com.riyadmondol2006.taskfern.data.db.TaskRow
import com.riyadmondol2006.taskfern.data.prefs.Settings
import com.riyadmondol2006.taskfern.reminders.AgendaItem
import com.riyadmondol2006.taskfern.reminders.DayBriefing
import com.riyadmondol2006.taskfern.ui.common.Formatters
import com.riyadmondol2006.taskfern.ui.settings.ChoiceDialog
import com.riyadmondol2006.taskfern.ui.theme.GlassIconButton
import com.riyadmondol2006.taskfern.ui.theme.GlassSurface
import com.riyadmondol2006.taskfern.ui.theme.GlassWindowBlur
import com.riyadmondol2006.taskfern.ui.theme.LocalGlass
import com.riyadmondol2006.taskfern.ui.theme.glassModalColor
import com.riyadmondol2006.taskfern.ui.theme.glassPlate
import androidx.compose.ui.res.pluralStringResource
import java.time.Duration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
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
    val glass = LocalGlass.current
    val zone = remember(settings.universityZone) { ZoneId.of(settings.universityZone) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(Instant.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val current = System.currentTimeMillis()
                value = Instant.ofEpochMilli(current)
                delay(60_000 - current % 60_000)
            }
        }
    }
    val dayRows = remember(lessons, date) { lessons.filter { it.date == date } }
    val activeCount = remember(dayRows, settings.universitySubgroup, settings.wednesdayLanguageSubgroups) {
        dayRows.count { it.isActiveFor(settings) }
    }
    val content: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(if (glass.enabled) 11.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(if (glass.enabled) glass.spacing else 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!glass.enabled) IconButton(onClick = { select(date.minusDays(1)) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.uni_previous_day))
                }
                Column(Modifier.weight(1f)) {
                    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                    if (glass.enabled) {
                        Text(stringResource(R.string.glass_schedule), style = MaterialTheme.typography.titleLarge)
                        Text("${settings.universityGroup} · ${pluralStringResource(R.plurals.glass_class_count, activeCount, activeCount)}",
                            color = glass.secondary, style = MaterialTheme.typography.labelMedium)
                        Text(DateTimeFormatter.ofPattern("EEE, d MMM", locale).format(date),
                            color = glass.secondary, style = MaterialTheme.typography.labelSmall)
                    } else {
                        Text(DateTimeFormatter.ofPattern("EEE, d MMM", locale).format(date), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.uni_group_label, settings.universityGroup), style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (!glass.enabled && date != today) TextButton(onClick = { select(today) }) { Text(stringResource(R.string.uni_today)) }
                if (glass.enabled) GlassIconButton(onClick = { select(date.minusDays(1)) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.uni_previous_day))
                }
                GlassIconButton(onClick = { select(date.plusDays(1)) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.uni_next_day))
                }
            }
            if (glass.enabled && date != today) TextButton(onClick = { select(today) }) { Text(stringResource(R.string.uni_today)) }
            WednesdayLanguageChoices(dayRows, settings)
            val current = dayRows.any { it.isActiveFor(settings) &&
                now >= it.date.atTime(it.start).atZone(zone).toInstant() && now < it.date.atTime(it.end).atZone(zone).toInstant() }
            if (date == today && (!glass.enabled || !current)) {
                val next = nextActiveLesson(upcoming, settings, zone, now)
                if (next != null) {
                    val remaining = Duration.between(now, next.date.atTime(next.start).atZone(zone).toInstant())
                    val minutes = (remaining.seconds + 59).div(60).coerceAtLeast(1)
                    val label = if (minutes < 60) stringResource(R.string.uni_next_minutes, next.subject, minutes)
                        else stringResource(R.string.uni_next_at, next.subject, Formatters.shortDate(next.date), Formatters.time(context, next.start))
                    Text(label, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AnimatedContent(date, label = "class day") { day ->
                val rows = remember(lessons, day, settings.showOtherSubgroups, settings.universitySubgroup, settings.wednesdayLanguageSubgroups) {
                    lessons.filter { it.date == day && (settings.showOtherSubgroups || it.belongsTo(settings)) }
                }
                val active = remember(rows, settings.universitySubgroup, settings.wednesdayLanguageSubgroups) { rows.filter { it.isActiveFor(settings) } }
                val briefing = remember(day, zone, tasks, active) {
                    DayBriefing.build(day, zone, tasks.map { it.task }, active.map { AgendaItem(it.subject, it.start, it.end, true) })
                }
                val free = briefing.displayedFree(settings.freeTimeMinimum)
                val trailing = briefing.timeline.mapNotNull { it.end ?: it.start }.maxOrNull()?.takeIf {
                    val endOfDay = day.plusDays(1).atStartOfDay(zone)
                    Duration.between(day.atTime(it).atZone(zone), endOfDay).toMinutes() >= settings.freeTimeMinimum.coerceAtLeast(1)
                }
                Column(verticalArrangement = Arrangement.spacedBy(if (glass.enabled) 7.dp else 4.dp)) {
                    if (rows.isEmpty()) Text(stringResource(R.string.uni_no_classes), Modifier.padding(horizontal = 8.dp))
                    var previous = java.time.LocalTime.MIN
                    rows.forEach { lesson ->
                        if (glass.enabled) free.filter { it.second > previous && it.second <= lesson.start }
                            .forEach { (start, end) -> FreeHint(stringResource(R.string.uni_free_intervals,
                                "${Formatters.time(context, start)}–${Formatters.time(context, end)}")) }
                        key(lesson.id) { LessonCard(lesson, settings, zone, now) }
                        previous = lesson.start
                    }
                    val rest = if (glass.enabled) free.filter { it.second > previous } else free
                    if (rest.isNotEmpty()) FreeHint(stringResource(R.string.uni_free_intervals,
                        rest.joinToString(" · ") { (start, end) -> "${Formatters.time(context, start)}–${Formatters.time(context, end)}" }))
                    if (glass.enabled && trailing != null) FreeHint(stringResource(R.string.glass_free_after, Formatters.time(context, trailing)))
                }
            }
        }
    }
    if (glass.enabled) GlassSurface(Modifier.fillMaxWidth(), content) else content()
}

@Composable
private fun WednesdayLanguageChoices(rows: List<Lesson>, settings: Settings) {
    val choices = remember(rows) {
        rows.filter { it.status == "scheduled" && !it.subgroup.isNullOrBlank() }
            .mapNotNull { lesson -> lesson.wednesdayLanguageKey()?.let { it to lesson } }
            .groupBy({ it.first }, { it.second })
            .filterValues { options -> options.distinctBy { it.subgroup }.size == options.size }
    }
    for ((choiceKey, options) in choices) {
        val override = settings.wednesdayLanguageSubgroups[choiceKey]
        if (options.size < 2 && override == null) continue
        key(choiceKey) {
            WednesdayLanguageChoice(choiceKey, options, override)
        }
    }
}

@Composable
private fun WednesdayLanguageChoice(choiceKey: String, options: List<Lesson>, override: String?) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    val selected = options.firstOrNull { it.subgroup == override }
    TextButton(onClick = { open = true }) {
        Text(if (selected == null) stringResource(R.string.uni_choose_language)
            else stringResource(R.string.uni_chosen_language, Formatters.time(context, selected.start)))
    }
    if (open) ChoiceDialog(
        title = options.first().subject,
        options = listOf(null to stringResource(R.string.uni_language_default)) +
            options.map { lesson ->
                val time = "${Formatters.time(context, lesson.start)}–${Formatters.time(context, lesson.end)}"
                lesson.subgroup to listOfNotNull(
                    time, lesson.room, lesson.subgroup?.let { stringResource(R.string.uni_subgroup_value, it) },
                ).joinToString(" · ")
            },
        selected = override,
        onDismiss = { open = false },
        onSelect = { subgroup ->
            val app = context.applicationContext as TaskfernApp
            val c = app.container
            c.appScope.launch {
                c.settings.setWednesdayLanguageSubgroup(choiceKey, subgroup)
                val current = c.settings.current()
                val notifications = NotificationManagerCompat.from(app)
                options.filterNot { it.isActiveFor(current) }.forEach { notifications.cancel(it.id, LessonReminder.NOTIFICATION_ID) }
                LessonReminder.arm(app)
                c.live.restore()
                c.widgets.refreshAll()
            }
        },
    )
}

@Composable
private fun FreeHint(label: String) {
    Text(label, Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LessonCard(lesson: Lesson, settings: Settings, zone: ZoneId, now: Instant) {
    val context = LocalContext.current
    val belongs = lesson.belongsTo(settings)
    val start = remember(lesson.date, lesson.start, zone) { lesson.date.atTime(lesson.start).atZone(zone).toInstant() }
    val end = remember(lesson.date, lesson.end, zone) { lesson.date.atTime(lesson.end).atZone(zone).toInstant() }
    val running = lesson.isActiveFor(settings) && now >= start && now < end
    val past = now >= end
    val muted = (!belongs && settings.dimOtherSubgroups) || past || lesson.status != "scheduled"
    val colors = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val clockWidth = (64 * LocalDensity.current.fontScale).coerceIn(64f, 104f).dp
    val accent = if (glass.enabled) when {
        running -> glass.activeText
        lesson.status == "cancelled" -> glass.cancelledText
        muted -> glass.mutedText
        else -> glass.secondary
    } else if (muted) colors.onSurfaceVariant else Color(settings.universityColor)
    val fill = when {
        running -> glass.active
        lesson.status == "cancelled" -> glass.cancelled
        muted -> glass.muted
        else -> glass.card
    }
    val rim = if (running || lesson.status == "cancelled") accent.copy(alpha = 0.26f) else glass.border
    val tag = when {
        lesson.status == "cancelled" -> R.string.uni_cancelled
        lesson.status == "moved" -> R.string.uni_moved
        lesson.status != "scheduled" -> R.string.uni_unconfirmed
        !belongs -> R.string.uni_other_subgroup
        running -> R.string.uni_in_progress
        past -> R.string.uni_ended
        else -> null
    }
    val metadata = listOfNotNull(lesson.room, lesson.building?.takeUnless { glass.enabled && lesson.room?.startsWith("$it-") == true }?.let { stringResource(R.string.uni_building, it) }, lesson.lessonType,
        lesson.subgroup?.takeUnless { glass.enabled && !belongs }?.let { stringResource(if (glass.enabled) R.string.glass_subgroup else R.string.uni_subgroup_value, it) }).joinToString(" · ")
    val tagText = if (glass.enabled && tag == R.string.uni_other_subgroup) {
        "${stringResource(tag)} · ${lesson.subgroup.orEmpty()}"
    } else tag?.let { stringResource(it) }
    var details by rememberSaveable(lesson.id) { mutableStateOf(false) }
    var editingNote by rememberSaveable(lesson.id) { mutableStateOf(false) }
    val note = settings.lessonNotes[lesson.id].orEmpty()
    val canEditNote = note.isNotEmpty() || (now < start && lesson.status == "scheduled")
    val progress by animateFloatAsState(
        if (running) ((now.epochSecond - start.epochSecond).toFloat() /
            (end.epochSecond - start.epochSecond).coerceAtLeast(1)).coerceIn(0f, 1f) else 0f,
        label = "class progress",
    )
    Surface(
        onClick = { details = true },
        modifier = Modifier.fillMaxWidth().glassPlate(glass, fill.copy(alpha = glass.plateAlpha), glass.cardRadius, rim),
        color = if (glass.enabled) Color.Transparent else if (running) colors.secondaryContainer else if (muted) colors.surfaceContainerLow else colors.surfaceContainer,
        contentColor = if (glass.enabled && muted) glass.mutedText else if (muted) colors.onSurfaceVariant else colors.onSurface,
        shape = RoundedCornerShape(if (glass.enabled) glass.cardRadius else 14.dp),
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Column(Modifier.width(clockWidth), horizontalAlignment = Alignment.Start) {
                    Text(Formatters.time(context, lesson.start), style = MaterialTheme.typography.labelLarge)
                    Text(Formatters.time(context, lesson.end), style = MaterialTheme.typography.labelMedium,
                        color = if (glass.enabled && !muted) glass.secondary else LocalContentColor.current)
                }
                Column(Modifier.weight(1f)) {
                    Text(lesson.subject, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val secondary = if (glass.enabled && !muted) glass.secondary else LocalContentColor.current
                    if (metadata.isNotEmpty()) Text(metadata, style = MaterialTheme.typography.bodySmall, color = secondary)
                    lesson.teacher?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = secondary) }
                    if (!running || !glass.enabled) tagText?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = if (lesson.status == "cancelled" && glass.enabled) accent else LocalContentColor.current) }
                }
                val icon = when (lesson.lessonType?.uppercase()) {
                    "ЛР", "ЛАБ" -> Icons.Outlined.Science
                    "ЛЕКЦ" -> Icons.Outlined.School
                    else -> Icons.Outlined.MenuBook
                }
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = accent)
            }
            if (running && glass.enabled) {
                val minutes = (Duration.between(now, end).seconds + 59).div(60).coerceAtLeast(1)
                Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.uni_in_progress), color = accent, style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.glass_minutes, minutes), color = accent, style = MaterialTheme.typography.labelMedium)
                }
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(11.dp, 5.dp).height(3.dp),
                    color = accent, trackColor = accent.copy(alpha = 0.16f), drawStopIndicator = {})
            } else if (running) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            if (note.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 8.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = colors.tertiaryContainer,
                    contentColor = colors.onTertiaryContainer,
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Notes, null, Modifier.size(18.dp))
                        Text(
                            stringResource(R.string.uni_lesson_note_preview, note),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
    val scope = rememberCoroutineScope()
    if (editingNote) {
        val repository = (context.applicationContext as TaskfernApp).container.settings
        LessonNoteDialog(lesson, note, onDismiss = { editingNote = false }) {
            repository.setLessonNote(lesson.id, it)
        }
    }
    if (details && !editingNote) AlertDialog(
        onDismissRequest = { details = false },
        containerColor = glassModalColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassPlate(glass, glass.raised, glass.panelRadius),
        title = { Text(lesson.subject) },
        text = {
            GlassWindowBlur()
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(listOfNotNull(
                    "${Formatters.time(context, lesson.start)}–${Formatters.time(context, lesson.end)}",
                    metadata.ifEmpty { null }, lesson.teacher, tagText,
                ).joinToString("\n"))
                if (note.isNotEmpty()) Text(stringResource(R.string.uni_lesson_note_preview, note))
                if (canEditNote) TextButton(onClick = { editingNote = true }) {
                    Text(stringResource(if (note.isEmpty()) R.string.uni_lesson_note_add else R.string.uni_lesson_note_edit))
                }
            }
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

@Composable
private fun LessonNoteDialog(lesson: Lesson, note: String, onDismiss: () -> Unit, onSave: suspend (String) -> Unit) {
    val glass = LocalGlass.current
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable(lesson.id) { mutableStateOf(note) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun save(text: String) {
        saving = true
        failed = false
        scope.launch {
            try {
                onSave(text)
                onDismiss()
            } catch (_: java.io.IOException) {
                failed = true
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = glassModalColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.glassPlate(glass, glass.raised, glass.panelRadius),
        title = { Text(stringResource(if (note.isEmpty()) R.string.uni_lesson_note_add else R.string.uni_lesson_note_edit)) },
        text = {
            GlassWindowBlur()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(lesson.subject, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(stringResource(R.string.uni_lesson_note_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5,
                    enabled = !saving,
                    isError = failed,
                    supportingText = if (failed) ({ Text(stringResource(R.string.uni_lesson_note_error)) }) else null,
                )
                if (note.isNotEmpty()) TextButton(onClick = { save("") }, enabled = !saving) {
                    Text(stringResource(R.string.uni_lesson_note_delete))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { save(draft) }, enabled = !saving && draft.isNotBlank()) {
                Text(stringResource(R.string.uni_lesson_note_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.uni_close)) }
        },
    )
}
