package com.riyadmondol2006.taskfern.data.prefs

import kotlinx.serialization.Serializable

@Serializable
enum class GlassQuality { PERFORMANCE, BALANCED, QUALITY }

@Serializable
data class GlassPreferences(
    val enabled: Boolean = false,
    val quality: GlassQuality = GlassQuality.BALANCED,
    val effect: Int = 65,
    val blur: Int = 50,
    val highlight: Int = 55,
    val transparency: Int = 35,
    val systemAccent: Boolean = true,
    val simplified: Boolean = false,
)
