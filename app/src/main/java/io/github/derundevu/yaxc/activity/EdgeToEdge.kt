package io.github.derundevu.yaxc.activity

import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat

@Suppress("DEPRECATION")
internal fun Window.enableYaxcEdgeToEdge() {
    // Install the decor before overriding any bar colors and contrast defaults from its theme.
    getDecorView()
    WindowCompat.setDecorFitsSystemWindows(this, false)
    statusBarColor = AndroidColor.TRANSPARENT
    navigationBarColor = AndroidColor.TRANSPARENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        isStatusBarContrastEnforced = false
        isNavigationBarContrastEnforced = false
    }
}

@Composable
internal fun Window.YaxcSystemBarAppearance(background: Color = MaterialTheme.colorScheme.background) {
    SideEffect {
        val attrs = attributes
        val backdrop = if (attrs.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
            // A full-screen dialog's transparent bars sit over the dimmed activity.
            Color.Black.copy(alpha = attrs.dimAmount).compositeOver(background)
        } else {
            background
        }
        // Black and white offer equal contrast at this relative luminance.
        val lightBarBackground = backdrop.luminance() > 0.179f
        WindowCompat.getInsetsController(this, decorView).apply {
            isAppearanceLightStatusBars = lightBarBackground
            isAppearanceLightNavigationBars = lightBarBackground
        }
    }
}
