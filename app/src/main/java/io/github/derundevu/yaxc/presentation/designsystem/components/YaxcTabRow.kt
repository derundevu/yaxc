package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftFill
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke

data class YaxcTabOption<T>(
    val value: T,
    val label: String,
    val testTag: String? = null,
)

@Composable
fun <T> YaxcTabRow(
    options: List<YaxcTabOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    nested: Boolean = false,
    compact: Boolean = false,
) {
    val selectedIndex = options.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val television = isYaxcTv()
    val shape = MaterialTheme.shapes.large
    val horizontalTabPadding = if (options.size >= 4) 4.dp else 8.dp
    val containerColor = if (nested) {
        yaxcSoftFill(darkAlpha = 0.06f, lightAlpha = 0.55f)
    } else if (yaxcIsLightTheme()) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f)
    }
    val border = if (nested) {
        BorderStroke(0.5.dp, yaxcSoftStroke(darkAlpha = 0.12f, lightAlpha = 0.72f))
    } else {
        null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = shape,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = border,
    ) {
        val tabs: @Composable () -> Unit = {
            options.forEachIndexed { index, option ->
                val isSelected = option.value == selected
                val tag = option.testTag?.let { Modifier.testTag(it) } ?: Modifier
                val tabModifier = if (television) {
                    val tabShape = when {
                        options.size == 1 -> shape
                        index == 0 -> shape.copy(topEnd = ZeroCornerSize, bottomEnd = ZeroCornerSize)
                        index == options.lastIndex -> shape.copy(topStart = ZeroCornerSize, bottomStart = ZeroCornerSize)
                        else -> RectangleShape
                    }
                    tag.yaxcTvFocus(tabShape).then(
                        if (isSelected) Modifier.background(MaterialTheme.colorScheme.primaryContainer, tabShape)
                        else Modifier,
                    )
                } else tag
                Tab(
                    selected = isSelected,
                    onClick = { onSelect(option.value) },
                    enabled = enabled,
                    modifier = tabModifier,
                    selectedContentColor = if (television) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.primary,
                    unselectedContentColor = YaxcTheme.extendedColors.textMuted,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (compact) 38.dp else 48.dp)
                            .padding(horizontal = horizontalTabPadding, vertical = if (compact) 4.dp else 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        // On TV, use fill for the selected tab and reserve the outline for remote focus.
        if (television) {
            TabRow(
                selectedTabIndex = selectedIndex,
                modifier = Modifier.clip(shape),
                containerColor = Color.Transparent,
                indicator = {},
                divider = {},
                tabs = tabs,
            )
        } else {
            TabRow(
                selectedTabIndex = selectedIndex,
                modifier = Modifier.clip(shape),
                containerColor = Color.Transparent,
                tabs = tabs,
            )
        }
    }
}
