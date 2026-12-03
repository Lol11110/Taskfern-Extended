package com.riyadmondol2006.taskfern.live

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.TaskfernApp
import com.riyadmondol2006.taskfern.data.prefs.Settings
import com.riyadmondol2006.taskfern.reminders.Notifications
import com.riyadmondol2006.taskfern.ui.settings.SettingsSwitch
import com.riyadmondol2006.taskfern.university.LessonReminder
import kotlinx.coroutines.launch

@Composable
private fun notificationAction(action: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val current by rememberUpdatedState(action)
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) current()
    }
    return {
        if (Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(context)) request.launch(Manifest.permission.POST_NOTIFICATIONS)
        else current()
    }
}

@Composable
fun LiveStartButton(start: () -> Unit) {
    TextButton(onClick = notificationAction(start)) { Text(stringResource(R.string.live_start)) }
}

@Composable
fun TaskTimerButton(id: Long) {
    val c = (LocalContext.current.applicationContext as TaskfernApp).container
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val scope = rememberCoroutineScope()
    if (settings.liveEnabled && settings.liveTasks) LiveStartButton { scope.launch { c.live.startTask(id) } }
}

@Composable
fun LiveSettings(s: Settings) {
    val context = LocalContext.current
    val c = (context.applicationContext as TaskfernApp).container
    var expanded by rememberSaveable { mutableStateOf(false) }
    var diagnostic by remember { mutableStateOf(c.live.diagnostics()) }
    fun save(enabled: Boolean, tasks: Boolean, lessons: Boolean) {
        c.appScope.launch {
            c.settings.setLive(enabled, tasks, lessons)
            c.live.restore()
            LessonReminder.arm(context)
        }
    }
    val startTest = notificationAction { c.appScope.launch { c.live.test(true) } }
    val startStandard = notificationAction { c.appScope.launch { c.live.test(false) } }
    Column(Modifier.padding(horizontal = 16.dp)) {
        TextButton(onClick = { expanded = !expanded; diagnostic = c.live.diagnostics() }) {
            Text(stringResource(R.string.live_title))
        }
        if (!expanded) return@Column
        SettingsSwitch(stringResource(R.string.live_enable), s.liveEnabled, { save(it, s.liveTasks, s.liveLessons) })
        SettingsSwitch(stringResource(R.string.live_task), s.liveTasks, { save(s.liveEnabled, it, s.liveLessons) })
        SettingsSwitch(stringResource(R.string.live_lesson), s.liveLessons, { save(s.liveEnabled, s.liveTasks, it) })
        if (Build.VERSION.SDK_INT >= 36) {
            val enableAuto = notificationAction {
                c.appScope.launch {
                    c.settings.setLiveAutoLessons(true)
                    LessonReminder.startLiveForCurrentClass(context)
                    LessonReminder.arm(context)
                }
            }
            SettingsSwitch(
                title = stringResource(R.string.live_lesson_auto),
                checked = s.liveAutoLessons,
                enabled = s.liveEnabled && s.liveLessons,
                summary = stringResource(R.string.live_lesson_auto_summary),
                onCheckedChange = { enabled ->
                    if (enabled) enableAuto()
                    else c.appScope.launch {
                        c.settings.setLiveAutoLessons(false)
                        LessonReminder.arm(context)
                    }
                },
            )
        }
        Text("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        @Composable
        fun status(value: Boolean?): String = stringResource(when (value) {
            true -> R.string.live_yes
            false -> R.string.live_no
            null -> R.string.live_unknown
        })
        Text(stringResource(R.string.live_diag, status(diagnostic.allowed), status(diagnostic.api),
            status(diagnostic.promotionAllowed), status(diagnostic.eligible), status(diagnostic.promoted)))
        Text(stringResource(when (diagnostic.channelEnabled) {
            true -> R.string.live_channel_enabled
            false -> R.string.live_channel_blocked
            null -> R.string.live_channel_missing
        }))
        Text(stringResource(R.string.live_limit))
        TextButton(onClick = { diagnostic = c.live.diagnostics() }) { Text(stringResource(R.string.live_refresh)) }
        TextButton(onClick = {
            val packageName = context.packageName
            val appSettings = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, packageName)
            try {
                context.startActivity(Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS")
                    .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, packageName))
            } catch (_: ActivityNotFoundException) {
                context.startActivity(appSettings)
            }
        }) { Text(stringResource(R.string.live_system_settings)) }
        TextButton(onClick = startStandard, enabled = s.liveEnabled) { Text(stringResource(R.string.live_test_standard)) }
        TextButton(onClick = startTest, enabled = s.liveEnabled) { Text(stringResource(R.string.live_test)) }
    }
}
