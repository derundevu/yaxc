package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun YaxcAdaptivePanes(
    modifier: Modifier = Modifier,
    primaryMinWidth: Dp,
    primaryMaxWidth: Dp,
    secondaryMinWidth: Dp,
    maxContentWidth: Dp,
    maxStackedWidth: Dp,
    gap: Dp,
    primaryAtEnd: Boolean = false,
    primary: @Composable (sideBySide: Boolean) -> Unit,
    secondary: @Composable () -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val contentWidth = minOf(maxWidth, maxContentWidth)
        val usableWidth = contentWidth - gap
        if (usableWidth >= primaryMinWidth + secondaryMinWidth) {
            val primaryWidth = (usableWidth * 0.39f).coerceIn(
                primaryMinWidth,
                minOf(primaryMaxWidth, usableWidth - secondaryMinWidth),
            )
            Row(
                modifier = Modifier.width(contentWidth),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top,
            ) {
                val primaryPane: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.width(primaryWidth),
                        propagateMinConstraints = true,
                    ) {
                        primary(true)
                    }
                }
                val secondaryPane: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        propagateMinConstraints = true,
                    ) {
                        secondary()
                    }
                }
                if (primaryAtEnd) {
                    secondaryPane()
                    primaryPane()
                } else {
                    primaryPane()
                    secondaryPane()
                }
            }
        } else {
            val boundedHeight = constraints.hasBoundedHeight
            val primaryMaxHeight = maxHeight * 0.55f
            Column(
                modifier = Modifier.width(minOf(contentWidth, maxStackedWidth)),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(max = primaryMaxHeight),
                    propagateMinConstraints = true,
                ) {
                    primary(false)
                }
                Box(
                    modifier = if (boundedHeight) {
                        Modifier.weight(1f).fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    propagateMinConstraints = true,
                ) {
                    secondary()
                }
            }
        }
    }
}

@Composable
internal fun YaxcActionLabel(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Text(text = label)
    }
}
