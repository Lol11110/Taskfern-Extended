package com.riyadmondol2006.taskfern.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur

internal val LocalGlassScrollBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalGlassDockPadding = staticCompositionLocalOf { 0.dp }

/** The list is the sole backdrop source. Controls and overlays are never recorded into it. */
@Composable
internal fun Modifier.glassScrollSource(): Modifier =
    LocalGlassScrollBackdrop.current?.let { layerBackdrop(it) } ?: this

@Composable
internal fun Modifier.glassScrollHeader(): Modifier {
    val glass = LocalGlass.current
    if (!glass.enabled) return this
    val backdrop = LocalGlassScrollBackdrop.current
    return if (backdrop == null || glass.blurRadius == 0.dp) background(glass.panel)
    else clip(RectangleShape)
        .drawPlainBackdrop(backdrop, shape = { RectangleShape }, effects = { blur((glass.blurRadius * 1.6f).toPx()) })
        .background(glass.panel.copy(alpha = glass.dockAlpha))
}


@Composable
internal fun glassScrollToolbarColors() = if (LocalGlass.current.enabled) {
    TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
    )
} else TopAppBarDefaults.topAppBarColors()
