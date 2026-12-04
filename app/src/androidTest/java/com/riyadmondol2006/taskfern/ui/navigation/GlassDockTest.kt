package com.riyadmondol2006.taskfern.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.riyadmondol2006.taskfern.data.prefs.GlassPreferences
import com.riyadmondol2006.taskfern.ui.theme.GlassTokens
import com.riyadmondol2006.taskfern.ui.theme.LocalGlass
import com.riyadmondol2006.taskfern.ui.theme.TaskfernSnackbarHost
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlassDockTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun feedbackStaysAboveTheDockWhenTheSelectedTabChanges() {
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalGlass provides GlassTokens(GlassPreferences(enabled = true))) {
                    var selected by remember { mutableIntStateOf(0) }
                    val host = remember { SnackbarHostState() }
                    LaunchedEffect(host) {
                        host.showSnackbar("Task completed", actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
                    }
                    val tabs = listOf(
                        GlassTab("Today tab", Icons.Outlined.WbSunny) { selected = 0 },
                        GlassTab("Calendar tab", Icons.Outlined.CalendarMonth) { selected = 1 },
                    )
                    GlassNavigationLayout(tabs, selected, contentUnderDock = true,
                        snackbarHost = { TaskfernSnackbarHost(host) },
                    ) {
                        Text(if (selected == 0) "Today screen" else "Calendar screen")
                    }
                }
            }
        }

        val today = compose.onNodeWithText("Today tab")
        val calendar = compose.onNodeWithText("Calendar tab")
        today.assertIsSelected()
        repeat(3) {
            calendar.performClick().assertIsSelected()
            compose.onNodeWithText("Calendar screen").assertExists()
            today.performClick().assertIsSelected()
            compose.onNodeWithText("Today screen").assertExists()
        }
        val undo = compose.onNodeWithText("Undo")
        assertTrue(undo.getUnclippedBoundsInRoot().bottom < today.getUnclippedBoundsInRoot().top)
        undo.performTouchInput { click() }
        undo.assertDoesNotExist()
    }
}
