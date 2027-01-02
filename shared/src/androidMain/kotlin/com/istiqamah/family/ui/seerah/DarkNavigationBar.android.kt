package com.istiqamah.family.ui.seerah

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat

@Composable
internal actual fun DarkNavigationBar(dark: Boolean) {
    val window = LocalActivity.current?.window
    DisposableEffect(window, dark) {
        if (window == null || !dark) return@DisposableEffect onDispose {}
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val lightNavigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightNavigationBars = false
        // Android lays a pale sheet behind the three buttons unless told the page is readable without it.
        val contrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced else false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        onDispose {
            bars.isAppearanceLightNavigationBars = lightNavigation
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = contrast
        }
    }
}
