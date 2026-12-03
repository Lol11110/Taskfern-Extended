package com.riyadmondol2006.taskfern.ui.theme

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.riyadmondol2006.taskfern.data.prefs.GlassPreferences
import com.riyadmondol2006.taskfern.data.prefs.GlassQuality

internal data class GlassTokens(val preferences: GlassPreferences = GlassPreferences()) {
    val enabled get() = preferences.enabled
    val simplified get() = preferences.simplified || preferences.quality == GlassQuality.PERFORMANCE
    val panel = Color(0xFF101114)
    val card = Color(0xFF191B20)
    val raised = Color(0xFF202329)
    val muted = Color(0xFF111215)
    val text = Color(0xFFF2F3F5)
    val secondary = Color(0xFFA0A4AE)
    val mutedText = Color(0xFF8C909A)
    val active = Color(0xFF172620)
    val activeText = Color(0xFFA5D7BB)
    val cancelled = Color(0xFF2A191C)
    val cancelledText = Color(0xFFF1ADB3)
    val panelRadius = 28.dp
    val cardRadius = 18.dp
    val dockRadius = 26.dp
    val controlRadius = 13.dp
    val spacing = 8.dp
    val borderWidth = 1.dp
    val rim get() = if (simplified) 0.06f else 0.08f + preferences.effect * 0.0007f
    val border get() = Color.White.copy(alpha = rim)
    val highlight get() = if (simplified) 0f else preferences.highlight * preferences.effect * 0.000018f
    val plateAlpha get() = if (simplified) 1f else 1f - preferences.transparency * 0.0016f
    val dockAlpha get() = if (simplified) 1f else 1f - preferences.transparency * 0.004f
    val blurRadius get() = if (simplified || !enabled) 0.dp else
        (preferences.blur * if (preferences.quality == GlassQuality.QUALITY) 0.26f else 0.16f).dp
    val refracts get() = enabled && !simplified && preferences.effect > 0 && preferences.quality == GlassQuality.QUALITY
}

internal val LocalGlass = staticCompositionLocalOf { GlassTokens() }

internal fun Modifier.glassPlate(glass: GlassTokens, fill: Color, radius: androidx.compose.ui.unit.Dp, rim: Color = glass.border): Modifier {
    if (!glass.enabled) return this
    val shape = RoundedCornerShape(radius)
    val surface = clip(shape).background(fill)
    val gleam = if (glass.highlight == 0f) Modifier else Modifier.background(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = glass.highlight), Color.Transparent)),
    )
    return surface.then(gleam).border(BorderStroke(glass.borderWidth, rim), shape)
}

@Composable
internal fun GlassSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val glass = LocalGlass.current
    Box(modifier.glassPlate(glass, glass.panel.copy(alpha = glass.plateAlpha), glass.panelRadius), content = { content() })
}

@Composable
internal fun TaskfernSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    SnackbarHost(state, modifier) { data ->
        if (glass.enabled) {
            val shape = RoundedCornerShape(glass.cardRadius)
            Snackbar(
                snackbarData = data,
                modifier = Modifier.border(glass.borderWidth, glass.border, shape),
                shape = shape,
                containerColor = glass.raised,
                contentColor = glass.text,
                actionColor = MaterialTheme.colorScheme.primary,
                dismissActionContentColor = glass.secondary,
            )
        } else {
            Snackbar(data)
        }
    }
}

@Composable
internal fun GlassIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val glass = LocalGlass.current
    IconButton(onClick = onClick, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .glassPlate(glass, glass.card, glass.controlRadius), content = content)
}

@Composable
internal fun GlassWindowBlur() {
    val glass = LocalGlass.current
    if (Build.VERSION.SDK_INT < 31 || glass.blurRadius == 0.dp) return
    val view = LocalView.current
    val manager = LocalContext.current.getSystemService(WindowManager::class.java)
    val radius = with(LocalDensity.current) { (glass.blurRadius * 2).roundToPx() }
    DisposableEffect(view, radius, manager) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val oldRadius = window?.attributes?.blurBehindRadius ?: 0
        val oldFlag = window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) != 0
        val listener = java.util.function.Consumer<Boolean> { available ->
            window?.let {
                if (available) it.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                else it.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                it.attributes = it.attributes.apply { blurBehindRadius = if (available) radius else 0 }
            }
        }
        if (window != null) {
            listener.accept(manager.isCrossWindowBlurEnabled)
            manager.addCrossWindowBlurEnabledListener(listener)
        }
        onDispose {
            if (window != null) {
                manager.removeCrossWindowBlurEnabledListener(listener)
                if (oldFlag) window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = oldRadius }
            }
        }
    }
}

@Composable
internal fun glassModalColor(default: Color = MaterialTheme.colorScheme.surfaceContainerHigh): Color =
    LocalGlass.current.let { if (it.enabled) it.raised else default }
