package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme

internal val YaxcTvHorizontalMargin = 48.dp
internal val YaxcTvVerticalMargin = 28.dp
private val TvStandaloneMaxWidth = 800.dp

/** Call only on TV, outside the scaffold so its bars and body share the same frame. */
internal fun Modifier.yaxcTvStandaloneFrame(): Modifier = fillMaxSize()
    .padding(horizontal = YaxcTvHorizontalMargin, vertical = YaxcTvVerticalMargin)
    .wrapContentWidth()
    .widthIn(max = TvStandaloneMaxWidth)
    .fillMaxWidth()

@Composable
fun YaxcScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
    content: @Composable (PaddingValues) -> Unit,
) {
    val television = isYaxcTv()
    Scaffold(
        modifier = if (television) {
            modifier.background(YaxcTheme.backgroundBrush).yaxcTvStandaloneFrame()
        } else modifier,
        containerColor = Color.Transparent,
        contentColor = contentColor,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
        ),
        topBar = topBar,
        bottomBar = bottomBar,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (television) Modifier else Modifier.background(YaxcTheme.backgroundBrush))
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            content(PaddingValues())
        }
    }
}

@Composable
internal fun yaxcNavigationBarBottomPadding(): Dp =
    if (isYaxcTv()) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
