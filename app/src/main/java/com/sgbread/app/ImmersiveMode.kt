package com.sgbread.app

import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hides the status bar, navigation/gesture bar, and any action bar so the app draws
 * full-screen behind them. Uses [WindowCompat]/[WindowInsetsControllerCompat] only -- no
 * `systemUiVisibility` flags -- and lets a swipe from the screen edge transiently reveal
 * the system bars again (standard immersive behavior) rather than fighting the gesture.
 *
 * A single call in `onCreate` can be overridden the moment the user swipes a bar back into
 * view, so callers should also invoke this from `onWindowFocusChanged(hasFocus = true)` to
 * re-hide it once the window regains focus.
 */
fun Activity.enableImmersiveMode() {
    actionBar?.hide()

    // Lets Compose content draw underneath where the system bars used to be; existing
    // Modifier.windowInsetsPadding(WindowInsets.safeDrawing) calls throughout the app's
    // screens already keep content clear of the display cutout and any transiently-shown bars.
    WindowCompat.setDecorFitsSystemWindows(window, false)

    val insetsController = WindowInsetsControllerCompat(window, window.decorView)
    insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    insetsController.hide(WindowInsetsCompat.Type.systemBars())
}
