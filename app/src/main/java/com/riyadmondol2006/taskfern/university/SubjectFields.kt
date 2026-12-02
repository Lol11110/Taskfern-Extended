package com.riyadmondol2006.taskfern.university

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.ui.navigation.AppNavigator
import java.time.LocalDate

internal val academicTypes = listOf("homework","lab","lab_defense","practice","coursework","test","credit","exam",
    "exam_preparation","credit_preparation","other")

@Composable
private fun Choice(label: String, choices: List<Pair<String?, String>>, select: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(label) }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            choices.forEach { (key, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { open = false; select(key) })
            }
        }
    }
}

@Composable
fun SubjectFields(subject: String?, type: String?, onSubject: (String?) -> Unit, onType: (String?) -> Unit) {
    val c = (LocalContext.current.applicationContext as TaskfernApp).container
    val catalogue by remember { c.university.subjects() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val names = stringArrayResource(R.array.academic_types)
    val none = stringResource(R.string.academic_none)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Choice(subject ?: stringResource(R.string.academic_subject),
            listOf(null to none) + (catalogue + listOfNotNull(subject)).distinct().map { it to it }, onSubject)
        Choice(names.getOrNull(academicTypes.indexOf(type)) ?: stringResource(R.string.academic_type),
            listOf(null to none) + academicTypes.zip(names.toList()), onType)
    }
}

@Composable
fun SubjectBrowser(nav: AppNavigator) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var subject by rememberSaveable { mutableStateOf<String?>(null) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    val c = (LocalContext.current.applicationContext as TaskfernApp).container
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        TextButton(onClick = { expanded = !expanded }) { Text(stringResource(R.string.academic_catalogue)) }
        if (!expanded) return@Column
        val tasks by remember { c.database.taskDao().academicTasks() }.collectAsStateWithLifecycle(initialValue = emptyList())
        val subjects by remember { c.university.subjects() }.collectAsStateWithLifecycle(initialValue = emptyList())
        val all = stringResource(R.string.academic_all)
        Choice(subject ?: stringResource(R.string.academic_subject), listOf(null to all) +
            (subjects + tasks.mapNotNull { it.subject }).distinct().sorted().map { it to it }) { subject = it }
        val names = stringArrayResource(R.array.academic_types)
        Choice(names.getOrNull(academicTypes.indexOf(type)) ?: stringResource(R.string.academic_type),
            listOf(null to all) + academicTypes.zip(names.toList())) { type = it }
        val today = LocalDate.now()
        val classes by remember(today) { c.university.period(today, today.plusMonths(12)) }.collectAsStateWithLifecycle(initialValue = emptyList())
        if (subject != null) {
            classes.filter { it.subject == subject }.take(8).forEach {
                Text("${it.date} · ${it.start}–${it.end} · ${it.room.orEmpty()}")
            }
        }
        val filtered = tasks.filter { (subject == null || it.subject == subject) && (type == null || it.taskType == type) }
        for (done in listOf(false, true)) {
            val rows = filtered.filter { it.isCompleted == done }
            if (rows.isEmpty()) continue
            Text(stringResource(if (done) R.string.academic_done else R.string.academic_active), style = MaterialTheme.typography.titleSmall)
            rows.forEach { row ->
                TextButton(onClick = { nav.openTask(row.id) }) {
                    Text(listOfNotNull(row.title, names.getOrNull(academicTypes.indexOf(row.taskType)), row.dueDate?.toString()).joinToString(" · "))
                }
            }
        }
    }
}
