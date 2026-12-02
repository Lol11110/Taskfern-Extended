package com.riyadmondol2006.taskfern.ui.navigation

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.riyadmondol2006.taskfern.ui.theme.LocalGlass
import com.riyadmondol2006.taskfern.ui.theme.LocalGlassDockPadding
import com.riyadmondol2006.taskfern.ui.theme.LocalGlassScrollBackdrop
import com.riyadmondol2006.taskfern.ui.theme.glassPlate

internal data class GlassTab(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
internal fun GlassNavigationLayout(
    tabs: List<GlassTab>,
    selected: Int,
    contentUnderDock: Boolean,
    content: @Composable () -> Unit,
) {
    val glass = LocalGlass.current
    val accelerated = LocalView.current.isHardwareAccelerated
    val optical = contentUnderDock && accelerated && Build.VERSION.SDK_INT >= 31 &&
        (glass.blurRadius > 0.dp || (glass.refracts && Build.VERSION.SDK_INT >= 33))
    val windowColor = MaterialTheme.colorScheme.surface
    val backdrop = if (optical) rememberLayerBackdrop {
        // An opaque source prevents crisp text from showing through the blurred copy.
        drawRect(windowColor)
        drawContent()
    } else null
    androidx.compose.material3.Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            if (tabs.isNotEmpty()) Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).padding(start = 10.dp, end = 10.dp, top = 5.dp)) {
                val shape = RoundedCornerShape(glass.dockRadius)
                val opticalLayer = if (backdrop == null) Modifier else Modifier.drawPlainBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        blur((glass.blurRadius * 1.45f).toPx())
                        if (glass.refracts) lens(12.dp.toPx(), (glass.preferences.effect * 0.06f).dp.toPx())
                    },
                )
                BoxWithConstraints(Modifier.fillMaxWidth()
                    .clip(shape).then(opticalLayer)
                    .glassPlate(glass, glass.raised.copy(alpha = if (optical) glass.dockAlpha else 1f), glass.dockRadius)
                    .padding(4.dp)) {
                    val cell = maxWidth / tabs.size
                    val stride = with(LocalDensity.current) { cell.toPx() }
                    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
                    val position by animateFloatAsState(
                        selected.coerceAtLeast(0).toFloat(),
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                        label = "navigation position",
                    )
                    val capsule = RoundedCornerShape(18.dp)
                    Box(Modifier.width(cell).height(32.dp)
                        .graphicsLayer { translationX = position * stride * direction }
                        .padding(horizontal = 4.dp)
                        .background(glass.text.copy(alpha = 0.13f), capsule)
                        .border(glass.borderWidth, glass.border, capsule))
                    Row(Modifier.fillMaxWidth().selectableGroup()) {
                        tabs.forEachIndexed { index, tab ->
                            val current = index == selected
                            Column(
                                Modifier.weight(1f).clip(capsule).selectable(current, role = Role.Tab, onClick = tab.onClick)
                                    .heightIn(min = 48.dp).padding(horizontal = 2.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                val tint = if (current) glass.text else glass.secondary
                                Icon(tab.icon, null, Modifier.size(21.dp), tint = tint)
                                Text(tab.label, color = tint, style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        val dockHeight = padding.calculateBottomPadding()
        Box(Modifier.fillMaxSize()
            .padding(bottom = if (contentUnderDock) 0.dp else dockHeight)
            .then(if (tabs.isEmpty()) Modifier else Modifier.consumeWindowInsets(WindowInsets.navigationBars))) {
            CompositionLocalProvider(
                LocalGlassDockPadding provides (if (contentUnderDock) dockHeight else 0.dp),
                LocalGlassScrollBackdrop provides backdrop,
                content = content,
            )
        }
    }
}
