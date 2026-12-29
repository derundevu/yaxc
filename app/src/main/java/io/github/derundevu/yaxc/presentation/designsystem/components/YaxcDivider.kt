package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke

@Composable
fun YaxcDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = yaxcSoftStroke(darkAlpha = 0.08f, lightAlpha = 0.55f),
    )
}
