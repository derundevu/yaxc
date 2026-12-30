package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme

@Composable
internal fun YaxcDialogOption(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    initialFocus: Boolean = selected,
    leading: (@Composable () -> Unit)? = null,
) {
    YaxcDialogOption(selected = selected, onClick = onClick, initialFocus = initialFocus) {
        leading?.invoke()
        Text(text = title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun YaxcDialogOption(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    initialFocus: Boolean = selected,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val television = isYaxcTv()
    val isLight = yaxcIsLightTheme()
    val shape = if (television) MaterialTheme.shapes.large else MaterialTheme.shapes.small
    // Keep the remote focus ring outside the filled selection so both can be seen at once.
    val focusClearance = if (television) Modifier.padding(4.dp) else Modifier
    val containerColor = when {
        television && selected -> colors.primary
        television -> colors.surface.copy(alpha = 0.94f)
        selected && isLight -> colors.primaryContainer.copy(alpha = 0.72f)
        selected -> colors.primary.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val contentColor = when {
        television && selected -> colors.onPrimary
        !television && selected -> colors.primary
        else -> colors.onSurface
    }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .yaxcDialogAction(initialFocus = initialFocus, shape = shape)
            .then(focusClearance),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(YaxcTheme.paddings.section),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(YaxcTheme.spacing.sm),
        ) {
            if (!television) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(20.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.primary else Color.Transparent),
                )
            }
            content()
            if (selected) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}
