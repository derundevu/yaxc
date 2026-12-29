package io.github.derundevu.yaxc.presentation.scanner

import android.graphics.drawable.GradientDrawable
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.budiyev.android.codescanner.CodeScannerView
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke

// Button and pinch zoom adjust requested camera indices; the library clamps them
// to the camera's range, which is not exposed by its public API.
internal enum class ScannerZoom(@StringRes val label: Int) {
    Less(R.string.scannerZoomLess),
    More(R.string.scannerZoomMore),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScannerScreen(
    @StringRes title: Int,
    @StringRes lead: Int,
    onBack: () -> Unit,
    onZoomRequested: (ScannerZoom) -> Unit,
    onScannerViewReady: (CodeScannerView) -> Unit,
    canZoomOut: Boolean = true,
    canZoomIn: Boolean = true,
) {
    val spacing = YaxcTheme.spacing

    YaxcScaffold(
        topBar = {
            YaxcTopAppBar(
                title = stringResource(title),
                onBack = onBack,
            )
        },
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(spacing.md),
        ) {
            val sideBySide = maxWidth > maxHeight && maxWidth >= 480.dp
            val viewportSize = if (sideBySide) {
                minOf(maxHeight, (maxWidth - spacing.lg) * 0.48f, 480.dp)
            } else {
                minOf(maxWidth, maxHeight * 0.48f, 480.dp)
                    .coerceAtLeast(minOf(maxWidth, 160.dp))
            }
            val instructionsWidth = if (sideBySide) {
                minOf(maxWidth - viewportSize - spacing.lg, 420.dp)
            } else {
                minOf(maxWidth, 480.dp)
            }
            val textAlign = if (sideBySide) TextAlign.Start else TextAlign.Center

            FlowRow(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(spacing.md, Alignment.CenterVertically),
                maxItemsInEachRow = if (sideBySide) 2 else 1,
            ) {
                ScannerViewport(
                    modifier = Modifier.size(viewportSize).align(Alignment.CenterVertically),
                    onScannerViewReady = onScannerViewReady,
                )

                Column(
                    modifier = Modifier.width(instructionsWidth).align(Alignment.CenterVertically),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    ScannerZoomControls(
                        centered = !sideBySide,
                        canZoomOut = canZoomOut,
                        canZoomIn = canZoomIn,
                        onZoomRequested = onZoomRequested,
                    )
                    Text(
                        text = stringResource(lead),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = textAlign,
                        modifier = Modifier.width(instructionsWidth),
                    )
                    Text(
                        text = stringResource(R.string.scannerFrameHint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = YaxcTheme.extendedColors.textMuted,
                        textAlign = textAlign,
                        modifier = Modifier.width(instructionsWidth),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScannerZoomControls(
    centered: Boolean,
    canZoomOut: Boolean,
    canZoomIn: Boolean,
    onZoomRequested: (ScannerZoom) -> Unit,
) {
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start
    Text(
        text = stringResource(R.string.scannerZoom),
        style = MaterialTheme.typography.titleSmall,
        textAlign = textAlign,
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            YaxcTheme.spacing.xs,
            if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ),
    ) {
        val pillBg = if (yaxcIsLightTheme()) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
        }
        for (zoom in ScannerZoom.entries) {
            val enabled = when (zoom) {
                ScannerZoom.Less -> canZoomOut
                ScannerZoom.More -> canZoomIn
            }
            FilledTonalButton(
                onClick = { onZoomRequested(zoom) },
                enabled = enabled,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = pillBg,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Text(stringResource(zoom.label))
            }
        }
    }
    Text(
        text = stringResource(R.string.scannerZoomHint),
        style = MaterialTheme.typography.bodyMedium,
        color = YaxcTheme.extendedColors.textMuted,
        textAlign = textAlign,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ScannerViewport(
    modifier: Modifier,
    onScannerViewReady: (CodeScannerView) -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val density = LocalDensity.current
    val cornerRadius = shape.topStart.toPx(Size.Zero, density)
    val frameColor = MaterialTheme.colorScheme.primary.toArgb()
    val frameThickness = with(density) { 2.dp.roundToPx() }
    val frameCornersSize = with(density) { 24.dp.roundToPx() }
    val frameCornersRadius = with(density) { 8.dp.roundToPx() }

    AndroidView(
        factory = { context ->
            CodeScannerView(context).apply {
                background = GradientDrawable().apply {
                    setColor(android.graphics.Color.BLACK)
                    this.cornerRadius = cornerRadius
                }
                clipToOutline = true
                maskColor = Color.Black.copy(alpha = 0.48f).toArgb()
                this.frameThickness = frameThickness
                this.frameCornersSize = frameCornersSize
                this.frameCornersRadius = frameCornersRadius
                isFrameCornersCapRounded = true
                // Periodic autofocus is restored automatically after a tap.
                isAutoFocusButtonVisible = false
                setFrameAspectRatio(1f, 1f)
                frameSize = 0.66f
                frameVerticalBias = 0.5f
            }.also(onScannerViewReady)
        },
        update = { view -> view.frameColor = frameColor },
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .border(0.5.dp, yaxcSoftStroke(darkAlpha = 0.14f, lightAlpha = 0.78f), shape),
    )
}
