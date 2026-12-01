package io.github.derundevu.yaxc.presentation.designsystem.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcShapeDefaults

@Composable
fun Modifier.yaxcClickable(
    shape: Shape = YaxcShapeDefaults.medium,
    onClick: () -> Unit,
): Modifier = yaxcTvFocus(shape).clip(shape).clickable(onClick = onClick)

@Composable
internal fun isYaxcTv(): Boolean =
    (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION

/** Place before the focus target, after any external padding. */
@Composable
internal fun Modifier.yaxcTvFocus(shape: Shape = YaxcShapeDefaults.medium): Modifier {
    if (!isYaxcTv()) return this

    var focused by remember { mutableStateOf(false) }
    val target = onFocusChanged { focused = it.isFocused }
    if (!focused) return target

    val color = MaterialTheme.colorScheme.primary
    return target.background(color.copy(alpha = 0.14f), shape).border(3.dp, color, shape)
}

/** Keeps Material's layout space outside the visible control so the focus ring fits its shape. */
@Composable
internal fun YaxcTvMaterialControl(content: @Composable () -> Unit) {
    if (!isYaxcTv()) {
        content()
        return
    }

    val minimumSize = LocalMinimumInteractiveComponentSize.current
    Box(Modifier.sizeIn(minWidth = minimumSize, minHeight = minimumSize), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified, content = content)
    }
}

@Composable
internal fun YaxcIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit,
) {
    YaxcTvMaterialControl {
        IconButton(
            onClick = onClick,
            modifier = modifier.yaxcTvFocus(CircleShape),
            enabled = enabled,
            colors = colors,
            content = content,
        )
    }
}
