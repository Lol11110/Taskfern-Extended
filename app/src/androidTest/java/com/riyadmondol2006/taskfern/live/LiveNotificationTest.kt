package com.riyadmondol2006.taskfern.live

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.riyadmondol2006.taskfern.TaskfernApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import com.riyadmondol2006.taskfern.reminders.Notifications
import org.junit.Test

class LiveNotificationTest {
    @Test fun platformNotificationAndFallback() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as TaskfernApp
        if (Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(app)) {
            runCatching { instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS) }
        }
        assumeTrue("Notifications must be enabled for the debug package", Notifications.canPost(app))
        val manager = app.getSystemService(NotificationManager::class.java)
        val live = app.container.live
        live.test(false)
        val fallback = manager.activeNotifications.single { it.notification.channelId == LiveTimer.CHANNEL }.notification
        assertTrue(fallback.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        if (Build.VERSION.SDK_INT >= 36) assertEquals(0, fallback.flags and Notification.FLAG_PROMOTED_ONGOING)
        live.test(true)
        val update = manager.activeNotifications.single { it.notification.channelId == LiveTimer.CHANNEL }.notification
        assertTrue(update.flags and Notification.FLAG_ONGOING_EVENT != 0)
        if (Build.VERSION.SDK_INT >= 36) assertEquals(true, live.diagnostics().eligible)
        if (InstrumentationRegistry.getArguments().getString("inspectLive") != "true") {
            update.deleteIntent.send()
        }
    }
}
