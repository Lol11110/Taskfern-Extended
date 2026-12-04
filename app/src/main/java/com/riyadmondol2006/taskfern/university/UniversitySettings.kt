package com.riyadmondol2006.taskfern.university

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.data.prefs.Settings
import com.riyadmondol2006.taskfern.ui.settings.SettingsScaffold
import com.riyadmondol2006.taskfern.ui.theme.glassScrollForm
import androidx.compose.foundation.rememberScrollState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun UniversitySetupScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as TaskfernApp
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    SettingsScaffold(title = stringResource(R.string.uni_title), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().glassScrollForm(rememberScrollState(), padding)) {
            settings?.let { UniversitySettings(it, initiallyExpanded = true) }
        }
    }
}

@Composable
fun UniversitySettings(s: Settings, initiallyExpanded: Boolean = false) {
    val context = LocalContext.current
    val c = (context.applicationContext as TaskfernApp).container
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (!initiallyExpanded) TextButton(onClick = { expanded = !expanded }) { Text(stringResource(R.string.uni_title)) }
        if (!expanded) return@Column
        val rows by remember(s.universityGroup) { c.university.period(LocalDate.of(1,1,1), LocalDate.of(9999,12,31)) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val work by remember { WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow("university-manual") }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        var group by rememberSaveable { mutableStateOf(s.universityGroup) }
        var faculty by rememberSaveable { mutableStateOf(s.universityFaculty.toString()) }
        var subgroup by rememberSaveable { mutableStateOf(s.universitySubgroup) }
        var showOthers by rememberSaveable { mutableStateOf(s.showOtherSubgroups) }
        var dimOthers by rememberSaveable { mutableStateOf(s.dimOtherSubgroups) }
        var minimumFree by rememberSaveable { mutableStateOf(s.freeTimeMinimum.toString()) }
        var zone by rememberSaveable { mutableStateOf(s.universityZone) }
        var hours by rememberSaveable { mutableStateOf(s.universityHours.toString()) }
        var minutes by rememberSaveable { mutableStateOf(s.universityReminder.toString()) }
        var auto by rememberSaveable { mutableStateOf(s.universityEnabled) }
        var color by rememberSaveable { mutableIntStateOf(s.universityColor) }
        var invalid by rememberSaveable { mutableStateOf(false) }
        Text(stringResource(R.string.uni_provider))
        Field(group, R.string.uni_group) { group = it }
        Field(faculty, R.string.uni_faculty) { faculty = it }
        Field(subgroup, R.string.uni_subgroup) { subgroup = it }
        if (!initiallyExpanded) {
            com.riyadmondol2006.taskfern.ui.settings.SettingsSwitch(stringResource(R.string.uni_show_others), showOthers, { showOthers = it })
            com.riyadmondol2006.taskfern.ui.settings.SettingsSwitch(stringResource(R.string.uni_dim_others), dimOthers, { dimOthers = it }, enabled = showOthers)
            Field(minimumFree, R.string.uni_free_minimum) { minimumFree = it }
            FlowRow {
                listOf(0, 10, 15, 20, 30, 60).forEach { value ->
                    FilterChip(selected = minimumFree == value.toString(), onClick = { minimumFree = value.toString() },
                        label = { Text(if (value == 0) stringResource(R.string.uni_free_all) else value.toString()) })
                    Spacer(Modifier.width(4.dp))
                }
            }
            Field(zone, R.string.uni_zone) { zone = it }
            Field(hours, R.string.uni_hours) { hours = it }
            Field(minutes, R.string.uni_minutes) { minutes = it }
        }
        Row { Checkbox(auto, { auto = it }); Text(stringResource(R.string.uni_auto)) }
        if (!initiallyExpanded) Row {
            listOf(0xff6750a4.toInt(), 0xff006b58.toInt(), 0xff9b4600.toInt()).forEachIndexed { index, value ->
                TextButton(onClick = { color = value }) {
                    Text((if (color == value) "✓ " else "") + androidx.compose.ui.res.stringArrayResource(R.array.uni_colors)[index], color = Color(value))
                }
            }
        }
        Button(onClick = {
            scope.launch {
                try {
                    c.settings.setUniversity(group, faculty.toInt(), subgroup, zone, auto, hours.toInt(), minutes.toInt(), color, showOthers, dimOthers, minimumFree.toInt())
                    UniversitySchedule.configure(context, c.settings.current())
                    UniversitySchedule.refreshNow(context)
                    LessonReminder.arm(context)
                    c.live.restore()
                    c.widgets.refreshAll()
                    invalid = false
                } catch (_: IllegalArgumentException) { invalid = true }
            }
        }) { Text(stringResource(R.string.uni_sync)) }
        if (invalid) Text(stringResource(R.string.uni_invalid))
        val stamp = rows.maxOfOrNull { it.updatedAt }
        stamp?.let { Text(stringResource(R.string.uni_last, DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
            .format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())))) }
        when (work.lastOrNull()?.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING -> Text(stringResource(R.string.uni_loading))
            WorkInfo.State.FAILED -> Text(stringResource(R.string.uni_failed))
            else -> Unit
        }
    }
}

@Composable
private fun Field(value: String, label: Int, change: (String) -> Unit) {
    OutlinedTextField(value, change, singleLine = true, label = { Text(stringResource(label)) }, modifier = Modifier.fillMaxWidth())
}

/** Class overlaps are derived from the current snapshots, so sync never edits the user's tasks. */
internal fun overlappingTasks(tasks: List<com.riyadmondol2006.taskfern.data.db.TaskRow>, lessons: List<Lesson>, zone: ZoneId): List<String> {
    val slots = lessons.map {
        it.date.atTime(it.start).atZone(zone).toInstant() to it.date.atTime(it.end).atZone(zone).toInstant()
    }
    return tasks.map { it.task }.filter { task ->
        val date = task.plannedDate ?: return@filter false
        val start = task.startTime ?: return@filter false
        val end = task.endTime ?: return@filter false
        val taskZone = task.planZone?.let(ZoneId::of) ?: ZoneId.systemDefault()
        val from = date.atTime(start).atZone(taskZone).toInstant()
        val to = date.atTime(end).atZone(taskZone).toInstant()
        slots.any { (begins, ends) -> from < ends && begins < to }
    }.map { it.title }
}
