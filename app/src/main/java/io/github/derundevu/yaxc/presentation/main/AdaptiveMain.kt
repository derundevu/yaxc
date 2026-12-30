package io.github.derundevu.yaxc.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcAdaptivePanes
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogDismissButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenu
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenuItem
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogInitialFocus
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftOnSurface

internal enum class MainRootTab { Connect, Routing, Settings }

internal class MainTvFocus {
    val rail = FocusRequester()
    val connect = FocusRequester()
    val add = FocusRequester()
    val profiles = FocusRequester()
    val content = FocusRequester()
}

@Composable
internal fun AdaptiveMain(
    tab: MainRootTab,
    onSelectTab: (MainRootTab) -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (MainTvFocus?) -> Unit,
) {
    val focus = if (isTv) remember { MainTvFocus() } else null
    val inputModeManager = LocalInputModeManager.current
    var focusOnEntry by remember { mutableStateOf(isTv) }
    BackHandler(enabled = isTv && tab != MainRootTab.Connect) {
        onSelectTab(MainRootTab.Connect)
        focusOnEntry = true
    }
    LaunchedEffect(focusOnEntry, tab) {
        if (focus != null && focusOnEntry) {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            (if (tab == MainRootTab.Connect) focus.connect else focus.rail).requestFocus()
            focusOnEntry = false
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(YaxcTheme.backgroundBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = if (isTv) 24.dp else 12.dp, vertical = if (isTv) 6.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isTv) 20.dp else 12.dp),
    ) {
        Column(
            modifier = Modifier
                .width(if (isTv) 112.dp else 96.dp)
                .fillMaxHeight()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MainBrandPill()
            Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier.fillMaxWidth().selectableGroup().focusGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val itemShape = YaxcTheme.shapes.large
                MainRootTab.entries.forEach { destination ->
                    val selected = tab == destination
                    val label = stringResource(
                        when (destination) {
                            MainRootTab.Connect -> R.string.rootTabConnect
                            MainRootTab.Routing -> R.string.rootTabRouting
                            MainRootTab.Settings -> R.string.rootTabSettings
                        },
                    )
                    val icon = when (destination) {
                        MainRootTab.Connect -> Icons.Outlined.ToggleOn
                        MainRootTab.Routing -> Icons.AutoMirrored.Outlined.AltRoute
                        MainRootTab.Settings -> Icons.Outlined.Settings
                    }
                    val focusModifier = if (focus != null) {
                        Modifier.then(if (selected) Modifier.focusRequester(focus.rail) else Modifier)
                            .focusProperties {
                                if (tab == MainRootTab.Connect) end = focus.connect
                            }
                    } else {
                        Modifier
                    }
                    val itemColor = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        yaxcSoftOnSurface(darkAlpha = 0.68f, lightAlpha = 0.66f)
                    }
                    val isLight = yaxcIsLightTheme()
                    val selectedFill = if (isLight) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(focusModifier)
                            .testTag("main:rail:${destination.name.lowercase()}")
                            .yaxcTvFocus(itemShape)
                            .clip(itemShape)
                            .selectable(selected = selected, role = Role.Tab) { onSelectTab(destination) },
                        color = if (selected) selectedFill else Color.Transparent,
                        contentColor = itemColor,
                        shape = itemShape,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = itemColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = label,
                                color = itemColor,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(top = if (isTv) 18.dp else 12.dp),
        ) { content(focus) }
    }
}

@Composable
internal fun AdaptiveConnect(
    isRunning: Boolean,
    isBlocked: Boolean,
    controls: @Composable () -> Unit,
    onAction: (MainAction) -> Unit,
    profiles: @Composable () -> Unit,
) {
    val spacing = YaxcTheme.spacing
    val headerMinHeight = 48.dp
    YaxcAdaptivePanes(
        primaryMinWidth = 304.dp,
        primaryMaxWidth = 408.dp,
        secondaryMinWidth = 368.dp,
        maxContentWidth = 1120.dp,
        maxStackedWidth = 680.dp,
        gap = spacing.lg,
        primaryAtEnd = true,
        primary = { sideBySide ->
            Column(
                modifier = Modifier.fillMaxWidth().fillMaxHeight()
                    .padding(start = spacing.md, top = spacing.xs, end = spacing.md, bottom = spacing.xl),
            ) {
                if (sideBySide || !isBlocked) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = if (sideBySide) headerMinHeight else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (sideBySide) {
                            AdaptiveConnectHeading(stringResource(R.string.rootTabConnect), Modifier.weight(1f))
                        }
                        if (!isBlocked) {
                            Text(
                                text = stringResource(if (isRunning) R.string.mainStatusRunning else R.string.mainStatusStopped),
                                modifier = Modifier.testTag("main:adaptive:status"),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isRunning) YaxcTheme.extendedColors.success else YaxcTheme.extendedColors.textMuted,
                                textAlign = if (sideBySide) TextAlign.End else TextAlign.Start,
                            )
                        }
                    }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(min = maxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(top = spacing.md),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        controls()
                    }
                }
            }
        },
        secondary = {
            val paneColor = if (yaxcIsLightTheme()) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.56f)
            }
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = spacing.md),
                shape = RoundedCornerShape(24.dp),
                color = paneColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md).padding(top = spacing.sm)
                            .heightIn(min = headerMinHeight),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AdaptiveConnectHeading(stringResource(R.string.mainProfilesTitle), Modifier.weight(1f))
                        MainAddActionButton(
                            isTv = false,
                            showDeviceTransfer = true,
                            onAction = onAction,
                            modifier = Modifier.testTag("main:adaptive:add"),
                        )
                    }
                    profiles()
                }
            }
        },
    )
}

@Composable
private fun AdaptiveConnectHeading(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.onBackground,
        style = MaterialTheme.typography.headlineSmall,
        modifier = modifier.semantics { heading() },
    )
}

internal data class MainMenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
internal fun mainMenuAction(
    label: Int,
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) = MainMenuAction(
    label = stringResource(label),
    icon = icon,
    isDestructive = isDestructive,
    onClick = onClick,
)

@Composable
internal fun MainActionMenu(
    title: String,
    isTv: Boolean,
    expanded: Boolean,
    onDismiss: () -> Unit,
    actions: @Composable () -> List<MainMenuAction>,
) {
    if (isTv) {
        if (!expanded) return
        val menuActions = actions()
        YaxcDialog(
            onDismissRequest = onDismiss,
            title = title,
            maxWidth = 420.dp,
            dismissButton = {
                YaxcDialogDismissButton(
                    text = stringResource(R.string.connectionDismiss),
                    onClick = onDismiss,
                    modifier = Modifier.yaxcDialogAction(
                        initialFocus = menuActions.isEmpty(),
                        shape = CircleShape,
                    ),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val itemShape = MaterialTheme.shapes.large
                menuActions.forEachIndexed { index, action ->
                    if (action.isDestructive && index > 0 && !menuActions[index - 1].isDestructive) {
                        YaxcDivider(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    val contentColor = if (action.isDestructive) {
                        YaxcTheme.extendedColors.danger
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    val iconColor = if (action.isDestructive) {
                        YaxcTheme.extendedColors.danger
                    } else {
                        YaxcTheme.extendedColors.textMuted
                    }
                    Surface(
                        onClick = { onDismiss(); action.onClick() },
                        shape = itemShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        contentColor = contentColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                            .yaxcDialogInitialFocus(index == 0)
                            .yaxcTvFocus(itemShape),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            action.icon?.let { icon ->
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = iconColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    } else {
        YaxcLiquidDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            val menuActions = actions()
            menuActions.forEachIndexed { index, action ->
                if (action.isDestructive && index > 0 && !menuActions[index - 1].isDestructive) {
                    YaxcDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                YaxcLiquidDropdownMenuItem(
                    text = action.label,
                    leadingIcon = action.icon,
                    isDestructive = action.isDestructive,
                    onClick = { onDismiss(); action.onClick() },
                )
            }
        }
    }
}
