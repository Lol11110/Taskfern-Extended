package com.riyadmondol2006.taskfern.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riyadmondol2006.taskfern.R
import com.riyadmondol2006.taskfern.data.prefs.GlassPreferences
import com.riyadmondol2006.taskfern.data.prefs.GlassQuality
import kotlin.math.roundToInt

@Composable
internal fun GlassSettings(glass: GlassPreferences, update: ((GlassPreferences) -> GlassPreferences) -> Unit) {
    SettingsSwitch(stringResource(R.string.glass_mode), glass.enabled, { enabled -> update { it.copy(enabled = enabled) } })
    if (!glass.enabled) return
    val options = listOf(
        GlassQuality.PERFORMANCE to stringResource(R.string.glass_performance),
        GlassQuality.BALANCED to stringResource(R.string.glass_balanced),
        GlassQuality.QUALITY to stringResource(R.string.glass_quality),
    )
    LabeledSegments(stringResource(R.string.glass_profile), options, glass.quality,
        onSelect = { quality -> update { it.copy(quality = quality) } })
    SettingsSwitch(stringResource(R.string.glass_system_accent), glass.systemAccent, { enabled -> update { it.copy(systemAccent = enabled) } })
    SettingsSwitch(stringResource(R.string.glass_simplified), glass.simplified, { enabled -> update { it.copy(simplified = enabled) } })
    Column(Modifier.padding(horizontal = 16.dp)) {
        GlassRange(R.string.glass_effect, glass.effect) { value -> update { it.copy(effect = value) } }
        GlassRange(R.string.glass_blur, glass.blur) { value -> update { it.copy(blur = value) } }
        GlassRange(R.string.glass_highlight, glass.highlight) { value -> update { it.copy(highlight = value) } }
        GlassRange(R.string.glass_transparency, glass.transparency) { value -> update { it.copy(transparency = value) } }
    }
}

@Composable
private fun GlassRange(label: Int, stored: Int, save: (Int) -> Unit) {
    var value by remember(stored) { mutableFloatStateOf(stored.toFloat()) }
    Text(stringResource(label, value.roundToInt()))
    Slider(value = value, onValueChange = { value = it }, valueRange = 0f..100f,
        onValueChangeFinished = { save(value.roundToInt()) })
}
