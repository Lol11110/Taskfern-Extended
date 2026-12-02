package com.riyadmondol2006.taskfern.ui.theme

import androidx.compose.ui.unit.dp
import com.riyadmondol2006.taskfern.data.prefs.GlassPreferences
import com.riyadmondol2006.taskfern.data.prefs.GlassQuality
import org.junit.Assert.*
import org.junit.Test

class GlassTokensTest {
    @Test fun effectsFollowProfilesAndSimplification() {
        val defaults = GlassPreferences(enabled = true)
        val balanced = GlassTokens(defaults)
        assertEquals(GlassQuality.BALANCED, defaults.quality)
        assertEquals(8.dp, balanced.blurRadius)
        assertFalse(balanced.refracts)

        val quality = GlassTokens(defaults.copy(quality = GlassQuality.QUALITY))
        assertTrue(quality.refracts)
        assertTrue(quality.blurRadius > balanced.blurRadius)

        for (settings in listOf(defaults.copy(quality = GlassQuality.PERFORMANCE), defaults.copy(simplified = true))) {
            val tokens = GlassTokens(settings)
            assertEquals(0.dp, tokens.blurRadius)
            assertFalse(tokens.refracts)
            assertEquals(0f, tokens.highlight, 0f)
            assertEquals(1f, tokens.dockAlpha, 0f)
        }

        assertEquals(0.dp, GlassTokens(defaults.copy(enabled = false)).blurRadius)
        assertEquals(0.dp, GlassTokens(defaults.copy(blur = 0)).blurRadius)
    }
}
