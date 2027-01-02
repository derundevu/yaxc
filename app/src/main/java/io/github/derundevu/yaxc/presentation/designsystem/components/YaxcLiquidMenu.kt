package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke

@Composable
fun YaxcLiquidDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shadowElevation: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isLight = yaxcIsLightTheme()
    val containerColor = if (isLight) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f)
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = shadowElevation,
        border = BorderStroke(0.5.dp, yaxcSoftStroke(darkAlpha = 0.12f, lightAlpha = 0.85f)),
        content = content,
    )
}

@Composable
fun YaxcLiquidDropdownMenuItem(
    text: String,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val itemColor = if (isDestructive) {
        YaxcTheme.extendedColors.danger
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        },
        leadingIcon = leadingIcon?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        modifier = Modifier.yaxcTvFocus(),
        onClick = onClick,
        enabled = enabled,
        colors = MenuDefaults.itemColors(
            textColor = itemColor,
            leadingIconColor = itemColor,
        ),
    )
}
