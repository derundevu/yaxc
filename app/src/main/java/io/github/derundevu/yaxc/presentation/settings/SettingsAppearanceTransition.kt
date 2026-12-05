package io.github.derundevu.yaxc.presentation.settings

import android.animation.ValueAnimator
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private const val MaxSnapshotPixels = 3_000_000
private val pixelCopyHandler by lazy(LazyThreadSafetyMode.NONE) { Handler(Looper.getMainLooper()) }

private class AppearanceSnapshot(
    val image: ImageBitmap,
    val paneSize: IntSize,
    val offset: IntOffset,
    val size: IntSize,
    val previousLanguage: String?,
)

@Composable
internal fun SettingsAppearanceHost(content: @Composable (suspend (localeTag: String?) -> Unit) -> Unit) {
    val activity = LocalContext.current.findComponentActivity()
    if (activity == null) {
        content { }
        return
    }
    var pending by remember(activity) { mutableStateOf<AppearanceSnapshot?>(null) }
    val language by rememberUpdatedState(LocalConfiguration.current.locales[0].language)
    val pane = remember { Rect() }
    DisposableEffect(pane) {
        onDispose { pane.setEmpty() }
    }
    val capture: suspend (String?) -> Unit = remember(activity, pane) {
        { localeTag ->
            if (ValueAnimator.areAnimatorsEnabled() && !pane.isEmpty) {
                val before = Rect(pane)
                val target = localeTag?.let { tag ->
                    if (tag == "system") Resources.getSystem().configuration.locales[0].language
                    else Locale.forLanguageTag(tag).language
                }
                val previousLanguage = language.takeIf { target != null && target != it }
                val captured = withTimeoutOrNull(160) { activity.window.copyPane(before, previousLanguage) }
                if (captured != null && before == pane) pending = captured
            }
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { coordinates ->
        val origin = coordinates.positionInWindow()
        val x = origin.x.roundToInt()
        val y = origin.y.roundToInt()
        pane.set(x, y, x + coordinates.size.width, y + coordinates.size.height)
    }) {
        content(capture)
        pending?.let { snapshot ->
            val opacity = remember(snapshot) { Animatable(1f) }
            LaunchedEffect(snapshot) {
                snapshot.previousLanguage?.let { oldLanguage ->
                    // Some locale requests resolve to the already displayed language. Do not retain a stale frame.
                    withTimeoutOrNull(900) { snapshotFlow { language }.first { it != oldLanguage } }
                }
                withFrameNanos { }
                opacity.animateTo(0f, tween(220))
                if (pending === snapshot) pending = null
            }
            Canvas(Modifier.matchParentSize()) {
                if (size.width.roundToInt() == snapshot.paneSize.width && size.height.roundToInt() == snapshot.paneSize.height) {
                    drawImage(snapshot.image, dstOffset = snapshot.offset, dstSize = snapshot.size, alpha = opacity.value)
                }
            }
        }
    }
}

private suspend fun Window.copyPane(pane: Rect, previousLanguage: String?): AppearanceSnapshot? {
    val decor = decorView
    if (!decor.isAttachedToWindow || decor.width <= 0 || decor.height <= 0) return null
    val insets = ViewCompat.getRootWindowInsets(decor)
        ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
    // The live status/navigation bars keep their own icon contrast; don't overlay their backgrounds.
    val source = Rect(pane)
    if (!source.intersect(
            insets?.left ?: 0,
            insets?.top ?: 0,
            decor.width - (insets?.right ?: 0),
            decor.height - (insets?.bottom ?: 0),
        )
    ) return null
    val width = source.width()
    val height = source.height()
    val scale = sqrt(MaxSnapshotPixels.toDouble() / (width.toDouble() * height)).coerceAtMost(1.0)
    val bitmap = Bitmap.createBitmap(
        (width * scale).toInt().coerceAtLeast(1),
        (height * scale).toInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    return suspendCancellableCoroutine { continuation ->
        try {
            PixelCopy.request(this, Rect(source), bitmap, { result ->
                if (continuation.isActive) {
                    continuation.resume(
                        if (result == PixelCopy.SUCCESS) AppearanceSnapshot(
                            bitmap.asImageBitmap(),
                            IntSize(pane.width(), pane.height()),
                            IntOffset(source.left - pane.left, source.top - pane.top),
                            IntSize(width, height),
                            previousLanguage,
                        ) else null,
                    )
                }
            }, pixelCopyHandler)
        } catch (_: IllegalArgumentException) {
            continuation.resume(null)
        }
    }
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.takeUnless { it === this }?.findComponentActivity()
    else -> null
}
