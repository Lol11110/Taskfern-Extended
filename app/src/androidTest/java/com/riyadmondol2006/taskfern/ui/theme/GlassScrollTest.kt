package com.riyadmondol2006.taskfern.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.riyadmondol2006.taskfern.data.prefs.GlassPreferences
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class GlassScrollTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theListBlursBehindTheSharpHeaderAndReturnsToFullContrastPastTheFalloff() {
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme(surface = Color.Black, background = Color.Black)) {
                CompositionLocalProvider(LocalGlass provides GlassTokens(GlassPreferences(enabled = true, blur = 60))) {
                    Box(Modifier.fillMaxSize().testTag("viewport")) {
                        GlassScrollScaffold(
                            topBar = {
                                Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(48.dp, 12.dp).background(Color.Magenta))
                                }
                            },
                        ) { padding ->
                            LazyColumn(
                                Modifier.fillMaxSize().testTag("stripes").glassScrollSource(),
                                contentPadding = padding,
                            ) {
                                items(24) {
                                    Canvas(Modifier.fillMaxWidth().height(42.dp)) {
                                        val bar = 8.dp.toPx()
                                        for (i in 0 until (size.width / bar).toInt() step 2) {
                                            drawRect(Color.Green, Offset(i * bar, 0f), Size(bar, size.height))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val viewport = compose.onNodeWithTag("viewport")
        val initial = viewport.captureToImage().toPixelMap()
        compose.onNodeWithTag("stripes").performScrollToIndex(12)
        val scrolled = viewport.captureToImage().toPixelMap()
        fun px(dp: Int) = with(compose.density) { dp.dp.roundToPx() }
        val atScreenEdge = (px(20)..px(108)).map { x -> scrolled[x, px(2)].green }
        val behindHeader = (px(20)..px(108)).map { x -> scrolled[x, px(48)].green }
        val pastFalloff = (px(20)..px(108)).map { x -> scrolled[x, px(136)].green }
        val control = scrolled[scrolled.width / 2, px(48)]

        assertTrue(initial[px(24), px(48)].green < 0.03f)
        assertTrue("The background should remain visible behind the toolbar", behindHeader.average() > 0.08)
        assertTrue("Backdrop should soften stripes", behindHeader.max() - behindHeader.min() < 0.28f)
        assertTrue("Sharp stripes must not leak through at the screen edge", atScreenEdge.max() - atScreenEdge.min() < 0.20f)
        assertTrue("The original list should be sharp below the falloff", pastFalloff.max() - pastFalloff.min() > 0.85f)
        assertTrue("Foreground should keep its original color", control.red > 0.95f && control.blue > 0.95f && control.green < 0.05f)
    }
}
