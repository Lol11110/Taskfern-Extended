package com.riyadmondol2006.taskfern.plan

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.ui.theme.GlassScrollScaffold
import com.riyadmondol2006.taskfern.ui.theme.LocalGlass
import com.riyadmondol2006.taskfern.ui.theme.TaskfernTheme
import com.riyadmondol2006.taskfern.ui.theme.glassScrollSource
import com.riyadmondol2006.taskfern.ui.theme.glassScrollToolbarColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class PlanActivity : ComponentActivity() {
    private val container get() = (application as TaskfernApp).container

    companion object {
        private const val EXTRA_OPEN_PICKER = "open_plan_picker"
        private val planMimeTypes = arrayOf("application/json", "text/plain", "application/octet-stream")

        internal fun openPickerIntent(context: Context): Intent =
            Intent(context, PlanActivity::class.java).putExtra(EXTRA_OPEN_PICKER, true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val incoming = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        setContent {
            val prefs by container.settings.settings.collectAsState(initial = null)
            prefs?.let { s ->
                TaskfernTheme(s.themeMode, s.dynamicColor, s.amoledBlack, s.accent, s.glass) {
                    PlanScreen(incoming, intent.getBooleanExtra(EXTRA_OPEN_PICKER, false))
                }
            }
        }
    }

    @Composable
    private fun PlanScreen(incoming: Uri?, openPicker: Boolean) {
        val scope = rememberCoroutineScope()
        var preview by remember { mutableStateOf<PlanPreview?>(null) }
        var selected by remember { mutableStateOf(emptySet<String>()) }
        var busy by remember { mutableStateOf(false) }
        var message by rememberSaveable { mutableStateOf("") }
        var period by rememberSaveable { mutableIntStateOf(0) }
        var fromText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
        var toText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
        var exported by rememberSaveable { mutableStateOf<String?>(null) }
        fun runJob(job: suspend () -> Unit) {
            if (busy) return
            busy = true
            message = ""
            scope.launch {
                try { job() }
                catch (cancel: CancellationException) { throw cancel }
                catch (e: Exception) {
                    message = getString(if (e.message == "stale") R.string.plan_stale else R.string.plan_failure)
                } finally { busy = false }
            }
        }
        fun open(uri: Uri) = runJob {
            preview = null
            val result = withContext(Dispatchers.IO) {
                require(uri.scheme == "content")
                val file = requireNotNull(contentResolver.openInputStream(uri)).use(PlanCodec::read)
                container.plans.preview(file)
            }
            preview = result
            selected = result.entries.filter { it.previous == null && !it.conflicts }.map { it.proposed.id }.toSet()
        }
        var consumed by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(incoming) { if (!consumed) incoming?.let(::open) }
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::open) }
        var pickerOpened by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(openPicker, incoming) {
            if (openPicker && incoming == null && !pickerOpened) {
                pickerOpened = true
                pick.launch(planMimeTypes)
            }
        }
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) runJob {
                val today = LocalDate.now()
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val range = when (period) {
                    1 -> today to today
                    2 -> today.plusDays(1) to today.plusDays(1)
                    3 -> monday to monday.plusDays(6)
                    4 -> monday.plusWeeks(1) to monday.plusDays(13)
                    5 -> LocalDate.parse(fromText) to LocalDate.parse(toText)
                    else -> null to null
                }
                val count = withContext(Dispatchers.IO) {
                    val file = container.plans.export(range.first, range.second)
                    val bytes = PlanCodec.write(file)
                    requireNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    file.tasks.size
                }
                exported = uri.toString()
                message = getString(R.string.plan_exported, count)
            }
        }
        val glass = LocalGlass.current.enabled
        GlassScrollScaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.plan_title)) },
                    navigationIcon = { TextButton(onClick = ::finish) { Text(stringResource(R.string.action_close)) } },
                    colors = glassScrollToolbarColors(),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize()
                    .then(if (glass) Modifier else Modifier.padding(padding))
                    .padding(horizontal = 16.dp)
                    .glassScrollSource(),
                contentPadding = if (glass) padding else PaddingValues(0.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (message.isNotEmpty()) Text(message)
                    Button(onClick = { pick.launch(planMimeTypes) },
                        enabled = !busy) { Text(stringResource(R.string.plan_import)) }
                }
                val current = preview
                if (current != null) {
                    item {
                        Text(stringResource(R.string.plan_review), style = MaterialTheme.typography.titleMedium)
                        Row {
                            TextButton(onClick = { selected = current.entries.filter { !it.blocked && it.proposed != it.previous }
                                .map { it.proposed.id }.toSet() }, enabled = !busy) { Text(stringResource(R.string.plan_all)) }
                            TextButton(onClick = { selected = emptySet() }, enabled = !busy) { Text(stringResource(R.string.plan_none)) }
                        }
                    }
                    items(current.entries, key = { it.proposed.id }) { row ->
                        val task = row.proposed
                        Row {
                            Checkbox(task.id in selected, onCheckedChange = { check ->
                                selected = if (check) selected + task.id else selected - task.id
                            }, enabled = !busy && !row.blocked && row.previous != task)
                            Column {
                                Text(task.title)
                                Text(listOfNotNull(task.date, task.startTime, task.endTime, task.subject).joinToString(" · "))
                                Text(stringResource(when {
                                    row.blocked -> R.string.plan_locked
                                    row.previous == null -> R.string.plan_new
                                    row.previous == task -> R.string.plan_same
                                    else -> R.string.plan_update
                                }))
                                if (row.conflicts) Text(stringResource(R.string.plan_conflict), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    item {
                        Button(enabled = !busy && selected.isNotEmpty(), onClick = {
                            runJob {
                                val count = container.plans.apply(current, selected)
                                consumed = true
                                preview = null
                                message = getString(R.string.plan_applied, count)
                            }
                        }) { Text(stringResource(R.string.plan_apply, selected.size)) }
                    }
                }
                item {
                    HorizontalDivider()
                    Text(stringResource(R.string.plan_export), style = MaterialTheme.typography.titleMedium)
                    var expanded by remember { mutableStateOf(false) }
                    val labels = resources.getStringArray(R.array.plan_periods)
                    Box {
                        OutlinedButton(onClick = { expanded = true }) { Text(labels[period]) }
                        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                            labels.forEachIndexed { index, label -> DropdownMenuItem(text = { Text(label) },
                                onClick = { period = index; expanded = false }) }
                        }
                    }
                    if (period == 5) {
                        OutlinedTextField(fromText, { fromText = it }, label = { Text(stringResource(R.string.plan_from)) })
                        OutlinedTextField(toText, { toText = it }, label = { Text(stringResource(R.string.plan_to)) })
                    }
                    Button(onClick = { save.launch("taskfern-plan.json") }, enabled = !busy) { Text(stringResource(R.string.plan_export)) }
                    exported?.let { saved ->
                        TextButton(onClick = {
                            val uri = Uri.parse(saved)
                            val send = Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            send.clipData = android.content.ClipData.newRawUri("Taskfern Plan", uri)
                            startActivity(Intent.createChooser(send, null))
                        }) { Text(stringResource(R.string.plan_share)) }
                    }
                }
            }
        }
    }
}
