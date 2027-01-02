package io.github.derundevu.yaxc.presentation.designsystem.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.helper.ToastHelper
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class FeedbackKind { Info, Success, Warning, Error }

// Identity distinguishes consecutive events with the same text.
class FeedbackMessage(
    val message: String,
    val kind: FeedbackKind = FeedbackKind.Info,
)

@Stable
class YaxcFeedbackState {
    internal var currentMessage by mutableStateOf<FeedbackMessage?>(null)
        private set

    private var stopped = false
    private var hostLifecycle: Lifecycle? = null

    fun show(message: String, kind: FeedbackKind = FeedbackKind.Info) {
        // Activity results can arrive before this host's ON_START observer is dispatched.
        if (!stopped || hostLifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true) {
            currentMessage = FeedbackMessage(message, kind)
        }
    }

    internal fun consume(message: FeedbackMessage) {
        if (currentMessage === message) {
            currentMessage = null
        }
    }

    internal fun attach(lifecycle: Lifecycle) {
        hostLifecycle = lifecycle
    }

    internal fun detach(lifecycle: Lifecycle) {
        if (hostLifecycle === lifecycle) {
            hostLifecycle = null
            stop()
        }
    }

    internal fun start() {
        stopped = false
    }

    internal fun stop() {
        stopped = true
        currentMessage = null
    }
}

val LocalYaxcFeedback: ProvidableCompositionLocal<YaxcFeedbackState> = staticCompositionLocalOf {
    error("Yaxc feedback requires YaxcTheme")
}

@Composable
internal fun YaxcFeedbackHost(feedback: YaxcFeedbackState) {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(feedback, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        feedback.attach(lifecycle)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> feedback.start()
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> feedback.stop()
                else -> Unit
            }
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            feedback.start()
        } else if (lifecycle.currentState == Lifecycle.State.DESTROYED) {
            feedback.stop()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            feedback.detach(lifecycle)
        }
    }

    LaunchedEffect(feedback, lifecycleOwner, context) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { feedback.currentMessage }.collectLatest { message ->
                if (message != null) {
                    val duration = when (message.kind) {
                        FeedbackKind.Warning, FeedbackKind.Error -> Toast.LENGTH_LONG
                        FeedbackKind.Info, FeedbackKind.Success -> Toast.LENGTH_SHORT
                    }
                    ToastHelper.show(context, message.message, duration)
                    feedback.consume(message)
                }
            }
        }
    }
}

@Composable
fun YaxcTopActionToast(
    visible: Boolean,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    kind: FeedbackKind = FeedbackKind.Warning,
    autoDismissMillis: Long = 5_000L,
    toastTag: String = "yaxc:top-toast",
    actionTag: String = "$toastTag:action",
) {
    val accent = feedbackAccent(kind)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var swipingAway by remember { mutableStateOf(false) }
    var dragAxis by remember { mutableIntStateOf(0) } // 0 = undecided, 1 = horizontal, 2 = vertical
    var widthPx by remember { mutableIntStateOf(0) }
    var heightPx by remember { mutableIntStateOf(0) }
    var lastMessage by remember { mutableStateOf(message) }
    var lastActionLabel by remember { mutableStateOf(actionLabel) }
    if (visible) {
        lastMessage = message
        lastActionLabel = actionLabel
    }

    LaunchedEffect(visible, message) {
        if (visible) {
            swipingAway = false
            dragging = false
            dragAxis = 0
            offsetX.snapTo(0f)
            offsetY.snapTo(0f)
        }
    }

    LaunchedEffect(visible, message, dragging, swipingAway, autoDismissMillis) {
        if (!visible || dragging || swipingAway || autoDismissMillis <= 0L) return@LaunchedEffect
        delay(autoDismissMillis)
        latestOnDismiss()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
            ) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(durationMillis = 220, easing = FastOutLinearInEasing),
            ) + fadeOut(animationSpec = tween(160)),
        ) {
            val light = yaxcIsLightTheme()
            val containerColor = if (light) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .onSizeChanged {
                            widthPx = it.width
                            heightPx = it.height
                        }
                        .pointerInput(visible, message) {
                            val tracker = VelocityTracker()
                            detectDragGestures(
                                onDragStart = {
                                    dragging = true
                                    dragAxis = 0
                                    tracker.resetTracking()
                                },
                                onDragCancel = {
                                    dragging = false
                                    dragAxis = 0
                                    scope.launch {
                                        launch { offsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f)) }
                                        launch { offsetY.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f)) }
                                    }
                                },
                                onDragEnd = {
                                    val velocity = tracker.calculateVelocity()
                                    val dismissY = offsetY.value < -(heightPx * 0.28f).coerceAtLeast(24f) ||
                                        (dragAxis == 2 && velocity.y < -350f)
                                    val dismissX = abs(offsetX.value) > (widthPx * 0.25f).coerceAtLeast(72f) ||
                                        (dragAxis == 1 && abs(velocity.x) > 450f)
                                    dragging = false
                                    scope.launch {
                                        when {
                                            dismissY -> {
                                                swipingAway = true
                                                val target = -maxOf(heightPx.toFloat() * 1.4f, 160f)
                                                offsetY.animateTo(target, tween(160, easing = FastOutLinearInEasing))
                                                latestOnDismiss()
                                            }
                                            dismissX -> {
                                                swipingAway = true
                                                val sign = if (offsetX.value != 0f) {
                                                    if (offsetX.value > 0f) 1f else -1f
                                                } else if (velocity.x >= 0f) 1f else -1f
                                                val target = sign * maxOf(widthPx.toFloat() * 1.15f, 360f)
                                                offsetX.animateTo(target, tween(160, easing = FastOutLinearInEasing))
                                                latestOnDismiss()
                                            }
                                            else -> {
                                                dragAxis = 0
                                                launch { offsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f)) }
                                                launch { offsetY.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f)) }
                                            }
                                        }
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPointerInputChange(change)
                                    if (dragAxis == 0) {
                                        dragAxis = if (abs(dragAmount.y) > abs(dragAmount.x) && dragAmount.y < 0f) 2 else 1
                                    }
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        if (dragAxis == 2) {
                                            val nextY = (offsetY.value + dragAmount.y).coerceAtMost(0f)
                                            offsetY.snapTo(nextY)
                                        } else {
                                            offsetX.snapTo(offsetX.value + dragAmount.x)
                                        }
                                    }
                                },
                            )
                        },
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(toastTag)
                            .graphicsLayer {
                                translationX = offsetX.value
                                translationY = offsetY.value
                                val xProgress = if (widthPx > 0) abs(offsetX.value) / widthPx else 0f
                                val yProgress = if (heightPx > 0) (-offsetY.value).coerceAtLeast(0f) / heightPx else 0f
                                alpha = (1f - maxOf(xProgress, yProgress) * 0.65f).coerceIn(0f, 1f)
                            },
                        shape = RoundedCornerShape(20.dp),
                    color = containerColor,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 10.dp,
                    tonalElevation = 0.dp,
                    border = BorderStroke(0.5.dp, yaxcSoftStroke(darkAlpha = 0.14f, lightAlpha = 0.85f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = feedbackIcon(kind),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = lastMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onAction,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag(actionTag).yaxcTvFocus(CircleShape),
                        ) {
                            Text(
                                text = lastActionLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
fun YaxcMessageDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String? = null,
    kind: FeedbackKind = FeedbackKind.Info,
) {
    val accent = feedbackAccent(kind)
    FeedbackDialog(
        accent = accent,
        onDismissRequest = onDismiss,
        dismissible = true,
    ) {
        val scroll = rememberScrollState()
        val exitFocus = rememberYaxcDialogExitFocus()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .yaxcDialogScroll(scroll, exitFocus)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = feedbackIcon(kind),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(top = 2.dp).size(28.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .yaxcDialogAction(
                    initialFocus = dismissLabel == null,
                    shape = YaxcTheme.shapes.small,
                    focusRequester = exitFocus.takeIf { dismissLabel == null },
                ),
            shape = YaxcTheme.shapes.small,
        ) {
            Text(text = confirmLabel, textAlign = TextAlign.Center)
        }
        if (dismissLabel != null) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .yaxcDialogAction(initialFocus = true, shape = YaxcTheme.shapes.small, focusRequester = exitFocus),
                shape = YaxcTheme.shapes.small,
            ) {
                Text(text = dismissLabel, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun YaxcProgressDialog(
    title: String,
    message: String? = null,
    onCancel: (() -> Unit)? = null,
) {
    FeedbackDialog(
        accent = MaterialTheme.colorScheme.primary,
        onDismissRequest = {},
        dismissible = false,
    ) {
        val scroll = rememberScrollState()
        val exitFocus = if (onCancel != null) rememberYaxcDialogExitFocus() else null
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .yaxcDialogScroll(scroll, exitFocus, initialFocus = onCancel == null)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 3.dp,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (onCancel != null) {
            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .yaxcDialogAction(initialFocus = true, shape = YaxcTheme.shapes.small, focusRequester = exitFocus),
                shape = YaxcTheme.shapes.small,
            ) {
                Text(text = stringResource(R.string.cancel), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun FeedbackDialog(
    accent: Color,
    onDismissRequest: () -> Unit,
    dismissible: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
            usePlatformDefaultWidth = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            FeedbackPanel(
                accent = accent,
                modifier = Modifier.widthIn(max = 560.dp).heightIn(max = maxHeight),
                contentPadding = PaddingValues(20.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun FeedbackPanel(
    accent: Color,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    content: @Composable ColumnScope.() -> Unit,
) {
    val light = yaxcIsLightTheme()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = YaxcTheme.shapes.extraLarge,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 16.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(0.5.dp, yaxcSoftStroke(darkAlpha = 0.14f, lightAlpha = 0.8f)),
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.surface,
                    ),
                ),
            ),
        ) {
            Box(
                Modifier.matchParentSize().background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = if (light) 0.035f else 0.07f), Color.Transparent),
                        radius = 820f,
                    ),
                ),
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
private fun feedbackAccent(kind: FeedbackKind): Color = when (kind) {
    FeedbackKind.Info -> MaterialTheme.colorScheme.primary
    FeedbackKind.Success -> YaxcTheme.extendedColors.success
    FeedbackKind.Warning -> YaxcTheme.extendedColors.warning
    FeedbackKind.Error -> YaxcTheme.extendedColors.danger
}

private fun feedbackIcon(kind: FeedbackKind): ImageVector = when (kind) {
    FeedbackKind.Info -> Icons.Outlined.Info
    FeedbackKind.Success -> Icons.Outlined.CheckCircle
    FeedbackKind.Warning -> Icons.Outlined.WarningAmber
    FeedbackKind.Error -> Icons.Outlined.ErrorOutline
}
