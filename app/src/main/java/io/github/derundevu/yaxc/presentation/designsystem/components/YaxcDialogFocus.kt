package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Apply to one enabled focus target in the dialog content, not to the underlying screen. */
@Composable
internal fun Modifier.yaxcDialogInitialFocus(initialFocus: Boolean = true): Modifier {
    if (!initialFocus || !isYaxcTv()) return this
    val requester = remember { FocusRequester() }
    val window = LocalWindowInfo.current
    LaunchedEffect(requester) {
        withFrameNanos { }
        if (!requester.requestFocus()) {
            // A replacement dialog can be composed before Android hands its window focus.
            snapshotFlow { window.isWindowFocused }.first { it }
            withFrameNanos { }
            requester.requestFocus()
        }
    }
    return focusRequester(requester).focusProperties { canFocus = true }
}

@Composable
internal fun Modifier.yaxcDialogAction(
    initialFocus: Boolean = false,
    shape: Shape = CircleShape,
    focusRequester: FocusRequester? = null,
): Modifier {
    val modifier = if (focusRequester == null) this else this.focusRequester(focusRequester)
    return modifier.yaxcDialogInitialFocus(initialFocus).yaxcTvFocus(shape)
}

@Composable
internal fun rememberYaxcDialogExitFocus(): FocusRequester? = if (isYaxcTv()) remember { FocusRequester() } else null

/** A text-only scroll region: up/down scroll, left/right immediately return to the dialog action. */
@Composable
internal fun Modifier.yaxcDialogScroll(
    state: ScrollableState,
    exitFocus: FocusRequester?,
    initialFocus: Boolean = false,
): Modifier {
    if (!isYaxcTv() || !(state.canScrollForward || state.canScrollBackward)) return this
    val step = with(LocalDensity.current) { 72.dp.toPx() }
    val scope = rememberCoroutineScope()
    return yaxcDialogInitialFocus(initialFocus)
        .focusProperties {
            if (exitFocus != null) {
                left = exitFocus
                right = exitFocus
                down = exitFocus
            }
        }
        .yaxcTvFocus()
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val delta = when (event.key) {
                Key.DirectionUp -> if (state.canScrollBackward) -step else return@onPreviewKeyEvent false
                Key.DirectionDown -> if (state.canScrollForward) step else return@onPreviewKeyEvent false
                else -> return@onPreviewKeyEvent false
            }
            scope.launch { state.scroll { scrollBy(delta) } }
            true
        }
        .focusable()
}
