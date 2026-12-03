package io.github.derundevu.yaxc.presentation.routing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar

@Composable
internal fun RoutingEditorFrame(
    embedded: Boolean,
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    titleMaxLines: Int = Int.MAX_VALUE,
    backEnabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    if (embedded) {
        val spacing = YaxcTheme.spacing
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            color = YaxcTheme.extendedColors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                actions()
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    } else {
        YaxcScaffold(
            contentColor = contentColor,
            topBar = {
                YaxcTopAppBar(
                    title = title,
                    subtitle = subtitle,
                    titleMaxLines = titleMaxLines,
                    onBack = onBack,
                    backEnabled = backEnabled,
                    actions = actions,
                )
            },
        ) { content() }
    }
}
