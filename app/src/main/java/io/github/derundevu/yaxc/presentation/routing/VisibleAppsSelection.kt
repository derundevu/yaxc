package io.github.derundevu.yaxc.presentation.routing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus

@Composable
internal fun VisibleAppsSelection(
    selectedCount: Int,
    visibleCount: Int,
    selectedVisibleCount: Int,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val state = when {
        visibleCount == 0 || selectedVisibleCount == 0 -> ToggleableState.Off
        selectedVisibleCount == visibleCount -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 36.dp else 48.dp)
            .yaxcTvFocus()
            .clip(MaterialTheme.shapes.medium)
            .triStateToggleable(
                state = state,
                enabled = enabled && visibleCount > 0,
                role = Role.Checkbox,
                onClick = { onCheckedChange(state != ToggleableState.On) },
            )
            .padding(horizontal = if (compact) 4.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 0.dp),
    ) {
        TriStateCheckbox(
            state = state,
            onClick = null,
            enabled = enabled && visibleCount > 0,
            modifier = if (compact) Modifier.size(20.dp) else Modifier,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(
                    horizontal = if (compact) 0.dp else YaxcTheme.spacing.sm,
                    vertical = if (compact) 2.dp else YaxcTheme.spacing.xs,
                ),
        ) {
            Text(
                text = stringResource(R.string.appsRoutingSelectAllVisible),
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.appsRoutingSelectionSummary, selectedCount, visibleCount),
                style = MaterialTheme.typography.labelSmall,
                color = YaxcTheme.extendedColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
