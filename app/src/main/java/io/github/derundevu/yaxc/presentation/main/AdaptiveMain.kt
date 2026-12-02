package io.github.derundevu.yaxc.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.dto.SubscriptionMetadata
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcActionLabel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcAdaptivePanes
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcGlassPanel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenu
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenuItem
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogInitialFocus
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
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
                .width(if (isTv) 124.dp else 108.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MainBrandPill()
            MainFloatingSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = YaxcTheme.shapes.extraLarge,
                contentPadding = YaxcTheme.paddings.dense,
                shadowElevation = 14.dp,
            ) {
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
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(focusModifier)
                                .testTag("main:rail:${destination.name.lowercase()}")
                                .yaxcTvFocus(itemShape)
                                .clip(itemShape)
                                .selectable(selected = selected, role = Role.Tab) { onSelectTab(destination) },
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
                            } else {
                                Color.Transparent
                            },
                            contentColor = itemColor,
                            shape = itemShape,
                            border = if (selected) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            } else {
                                null
                            },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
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
            }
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
    liveRoutingSelected: Boolean,
    selectedSourceName: String,
    selectedSourceMetadata: SubscriptionMetadata?,
    selectedSourceLastRefreshedAt: Long?,
    selectedProfileName: String,
    pingState: MainPingState,
    onOpenConnectionAnalytics: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (MainAction) -> Unit,
    profiles: @Composable () -> Unit,
) {
    val spacing = YaxcTheme.spacing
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
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (sideBySide) {
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                        AdaptiveConnectHeading(stringResource(R.string.rootTabConnect))
                    }
                }
                AdaptiveConnectionPanel(
                    isRunning = isRunning,
                    isBlocked = isBlocked,
                    liveRoutingSelected = liveRoutingSelected,
                    selectedSourceName = selectedSourceName,
                    selectedSourceMetadata = selectedSourceMetadata,
                    selectedSourceLastRefreshedAt = selectedSourceLastRefreshedAt,
                    selectedProfileName = selectedProfileName,
                    pingState = pingState,
                    sideBySide = sideBySide,
                    onOpenConnectionAnalytics = onOpenConnectionAnalytics,
                    onRefresh = onRefresh,
                    onAction = onAction,
                )
            }
        },
        secondary = {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md).padding(top = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AdaptiveConnectHeading(stringResource(R.string.mainProfilesTitle), Modifier.weight(1f))
                    MainAddActionButton(
                        isTv = false,
                        showDeviceTransfer = true,
                        onAction = onAction,
                        modifier = Modifier.testTag("main:adaptive:add"),
                        showLabel = true,
                    )
                }
                profiles()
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

@Composable
private fun AdaptiveConnectionPanel(
    isRunning: Boolean,
    isBlocked: Boolean,
    liveRoutingSelected: Boolean,
    selectedSourceName: String,
    selectedSourceMetadata: SubscriptionMetadata?,
    selectedSourceLastRefreshedAt: Long?,
    selectedProfileName: String,
    pingState: MainPingState,
    sideBySide: Boolean,
    onOpenConnectionAnalytics: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (MainAction) -> Unit,
) {
    val spacing = YaxcTheme.spacing
    val accent = when {
        isBlocked -> MaterialTheme.colorScheme.error
        isRunning -> YaxcTheme.extendedColors.success
        else -> MaterialTheme.colorScheme.primary
    }
    val quickActionsLabel = stringResource(R.string.mainQuickActions)
    var quickActionsExpanded by remember { mutableStateOf(false) }

    YaxcGlassPanel(
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 10.dp),
        accentColor = accent,
        borderColor = accent.copy(alpha = if (isBlocked || isRunning) 0.44f else 0.22f),
        shadowElevation = 8.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val inline = !sideBySide && maxWidth >= 400.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(8.dp).background(
                                    if (isRunning || isBlocked) accent else YaxcTheme.extendedColors.textMuted,
                                    CircleShape,
                                ),
                            )
                            Text(
                                text = stringResource(
                                    when {
                                        isBlocked -> R.string.killSwitchBlocked
                                        isRunning -> R.string.mainStatusRunning
                                        else -> R.string.mainStatusStopped
                                    },
                                ),
                                modifier = Modifier.weight(1f, fill = false)
                                    .testTag(if (isBlocked) "main:kill-switch-blocked" else "main:adaptive:status"),
                                style = if (sideBySide) MaterialTheme.typography.titleLarge
                                    else MaterialTheme.typography.titleMedium,
                                color = if (isBlocked) accent else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = selectedProfileName.ifBlank { stringResource(R.string.mainNoSelectedProfile) },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selectedSourceName.isNotBlank() && selectedSourceName != selectedProfileName) {
                            Text(
                                text = selectedSourceName,
                                style = MaterialTheme.typography.bodySmall,
                                color = YaxcTheme.extendedColors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (inline) AdaptiveVpnAction(isRunning, onAction)
                }
                if (!inline) AdaptiveVpnAction(isRunning, onAction, Modifier.fillMaxWidth())
                if (isBlocked) {
                    TextButton(
                        onClick = { onAction(MainAction.ReconnectVpnClicked) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.connectionRetry)) }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    TextButton(
                        onClick = {
                            onAction(if (liveRoutingSelected) MainAction.OpenLiveRoutingClicked else MainAction.PingClicked)
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("main:connection-ping"),
                    ) {
                        YaxcActionLabel(
                            if (liveRoutingSelected) Icons.AutoMirrored.Outlined.AltRoute else Icons.Outlined.Speed,
                            stringResource(if (liveRoutingSelected) R.string.liveRouting else R.string.mainQuickActionPing),
                        )
                        if (!liveRoutingSelected && pingState != MainPingState.Idle) {
                            PingStateBadge(pingState, Modifier.padding(start = spacing.xs))
                        }
                    }
                    TextButton(
                        onClick = { onAction(MainAction.OpenConnectionInfoClicked) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { YaxcActionLabel(Icons.Outlined.Info, stringResource(R.string.mainConnectionInfo)) }
                    TextButton(
                        onClick = onOpenConnectionAnalytics,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("main:connection-analytics"),
                    ) { YaxcActionLabel(Icons.Outlined.Analytics, stringResource(R.string.connectionAnalyticsTitle)) }
                    Box {
                        IconButton(
                            onClick = { quickActionsExpanded = true },
                            modifier = Modifier.size(48.dp),
                        ) { Icon(Icons.Outlined.MoreVert, contentDescription = quickActionsLabel) }
                        MainActionMenu(quickActionsLabel, false, quickActionsExpanded, { quickActionsExpanded = false }) {
                            listOf(
                                mainMenuAction(R.string.mainBatchPingAction) { onAction(MainAction.PingAllProfilesClicked) },
                                mainMenuAction(R.string.refreshLinks, onRefresh),
                            )
                        }
                    }
                }

                val subscriptionSummary = subscriptionCardSummary(selectedSourceMetadata, selectedSourceLastRefreshedAt)
                if (subscriptionSummary != null) {
                    YaxcDivider()
                    Text(
                        text = subscriptionSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    selectedSourceMetadata?.let { metadata ->
                        SubscriptionTraffic(metadata)
                        metadata.announce?.takeIf { it.isNotBlank() }?.let { announce ->
                            Text(
                                text = announce,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("main:subscription-announce"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveVpnAction(isRunning: Boolean, onAction: (MainAction) -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = { onAction(MainAction.ToggleVpnClicked) },
        modifier = modifier.heightIn(min = 48.dp).testTag("main:adaptive:connect"),
    ) {
        YaxcActionLabel(
            Icons.Outlined.PowerSettingsNew,
            stringResource(if (isRunning) R.string.mainDisconnectVpn else R.string.mainConnectVpn),
        )
    }
}

internal data class MainMenuAction(val label: String, val onClick: () -> Unit)

@Composable
internal fun mainMenuAction(label: Int, onClick: () -> Unit) = MainMenuAction(stringResource(label), onClick)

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
        Dialog(onDismissRequest = onDismiss) {
            val menuActions = actions()
            YaxcGlassPanel(
                modifier = Modifier.widthIn(max = 420.dp),
                contentPadding = PaddingValues(18.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    menuActions.forEachIndexed { index, action ->
                        YaxcCard(
                            onClick = { onDismiss(); action.onClick() },
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier.yaxcDialogInitialFocus(index == 0),
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
                        .yaxcDialogAction(initialFocus = menuActions.isEmpty()),
                ) {
                    Text(stringResource(R.string.connectionDismiss))
                }
            }
        }
    } else {
        YaxcLiquidDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            actions().forEach { action ->
                YaxcLiquidDropdownMenuItem(text = action.label, onClick = { onDismiss(); action.onClick() })
            }
        }
    }
}
