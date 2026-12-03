package com.riyadmondol2006.taskfern.ui.theme

import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.LinearGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

internal val LocalGlassScrollBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalGlassDockPadding = staticCompositionLocalOf { 0.dp }

@Composable
internal fun rememberGlassScrollBackdrop(includeRefraction: Boolean = false): LayerBackdrop? {
    val glass = LocalGlass.current
    if (!glass.enabled || !LocalView.current.isHardwareAccelerated || Build.VERSION.SDK_INT < 31) return null
    if (glass.blurRadius == 0.dp && !(includeRefraction && glass.refracts && Build.VERSION.SDK_INT >= 33)) return null
    val background = MaterialTheme.colorScheme.surface
    return rememberLayerBackdrop {
        // Blank space needs to be opaque too, or sharp content leaks through the blurred copy.
        drawRect(background)
        drawContent()
    }
}

/** Only the scroll viewport is recorded. Titles, actions, and floating controls are independent. */
@Composable
internal fun Modifier.glassScrollSource(): Modifier =
    LocalGlassScrollBackdrop.current?.let { layerBackdrop(it) } ?: this

@Composable
internal fun Modifier.glassScrollForm(scrollState: ScrollState, insets: PaddingValues): Modifier =
    if (LocalGlassScrollBackdrop.current != null) {
        imePadding().glassScrollSource().verticalScroll(scrollState).padding(insets)
    } else {
        padding(insets).imePadding().verticalScroll(scrollState)
    }

@Composable
internal fun GlassScrollScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = LocalGlassScrollBackdrop.current ?: rememberGlassScrollBackdrop()
    CompositionLocalProvider(LocalGlassScrollBackdrop provides backdrop) {
        Scaffold(
            modifier = modifier,
            topBar = { GlassScrollHeader(topBar) },
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            containerColor = containerColor,
            content = content,
        )
    }
}

@Composable
private fun GlassScrollHeader(content: @Composable () -> Unit) {
    val glass = LocalGlass.current
    val backdrop = LocalGlassScrollBackdrop.current
    if (!glass.enabled) {
        content()
        return
    }
    if (backdrop == null || glass.blurRadius == 0.dp) {
        Box(Modifier.background(glass.panel)) { content() }
        return
    }
    Layout(
        contents = listOf({
            Box(Modifier.glassEdgeBlur(backdrop, RectangleShape, fadeTowardBottom = true))
        }, content),
    ) { (effect, foreground), constraints ->
        val toolbar = foreground.single().measure(constraints)
        // The falloff extends into the viewport while Scaffold reserves only the toolbar height.
        val backdropHeight = toolbar.height + 24.dp.roundToPx()
        val blurLayer = effect.single().measure(Constraints.fixed(toolbar.width, backdropHeight))
        layout(toolbar.width, toolbar.height) {
            blurLayer.place(0, 0)
            toolbar.place(0, 0)
        }
    }
}

@Composable
internal fun Modifier.glassEdgeBlur(
    backdrop: LayerBackdrop,
    shape: Shape,
    fadeTowardBottom: Boolean,
): Modifier {
    val glass = LocalGlass.current
    val background = MaterialTheme.colorScheme.surface.toArgb()
    val radius = glass.blurRadius * if (fadeTowardBottom) 2.45f else 1.65f
    val refraction = if (!fadeTowardBottom && glass.refracts) (glass.preferences.effect * 0.06f).dp else 0.dp
    val modifier = remember(backdrop, shape, radius, refraction, fadeTowardBottom, background) {
        Modifier.drawPlainBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (size != Size.Unspecified && size.height > 0f) {
                    val radiusPx = radius.toPx()
                    // Include real pixels outside the panel when sampling the blur kernel.
                    padding = radiusPx
                    blur(radiusPx)
                    if (refraction > 0.dp) lens(12.dp.toPx(), refraction.toPx())
                    if (Build.VERSION.SDK_INT >= 31) {
                        val fadeLength = (if (fadeTowardBottom) 42.dp else 30.dp).toPx()
                        maskBlurEdge(fadeLength, fadeTowardBottom, background)
                    }
                }
            },
        )
    }
    return then(modifier)
}

@RequiresApi(31)
private fun BackdropEffectScope.maskBlurEdge(fadeLength: Float, fadeTowardBottom: Boolean, background: Int) {
    val blurEffect = renderEffect ?: return
    // At the viewport boundary the kernel samples outside the source layer. Fill its
    // transparent output before masking so it cannot reveal sharp pixels at the screen edge.
    val base = RenderEffect.createShaderEffect(
        LinearGradient(0f, 0f, 0f, 1f, background, background, Shader.TileMode.CLAMP),
    )
    val opaqueBlur = RenderEffect.createBlendModeEffect(base, blurEffect, BlendMode.SRC_OVER)
    // Kyant records a padded layer; the mask coordinates need the same offset.
    val inset = padding.toInt().toFloat()
    val edge = if (fadeTowardBottom) inset + size.height else inset
    val fade = fadeLength.coerceAtMost(size.height)
    val opaque = if (fadeTowardBottom) edge - fade else edge + fade
    val stops = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
    val colors = intArrayOf(0xFF000000.toInt(), 0xD7000000.toInt(), 0x80000000.toInt(), 0x28000000, 0)
    val mask = RenderEffect.createShaderEffect(LinearGradient(0f, opaque, 0f, edge, colors, stops, Shader.TileMode.CLAMP))
    val shaded = if (fadeTowardBottom) {
        RenderEffect.createColorFilterEffect(BlendModeColorFilter(0x42000000, BlendMode.SRC_ATOP), opaqueBlur)
    } else opaqueBlur
    renderEffect = RenderEffect.createBlendModeEffect(shaded, mask, BlendMode.DST_IN)
}

@Composable
internal fun glassScrollToolbarColors() = if (LocalGlass.current.enabled) {
    TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
    )
} else TopAppBarDefaults.topAppBarColors()
