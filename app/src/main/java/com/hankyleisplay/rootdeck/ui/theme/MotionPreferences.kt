package com.hankyleisplay.rootdeck.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.staticCompositionLocalOf

val LocalReducedMotion = staticCompositionLocalOf { false }

fun isReducedMotionScale(animatorDurationScale: Float): Boolean = animatorDurationScale <= 0f

fun isSystemReducedMotion(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        isReducedMotionScale(scale)
    }.getOrDefault(false)
}
