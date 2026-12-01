package io.github.derundevu.yaxc.presentation.main

import XrayCore.XrayCore
import androidx.activity.compose.BackHandler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.dto.SubscriptionMetadata
import io.github.derundevu.yaxc.helper.AppUpdateUiState
import io.github.derundevu.yaxc.helper.ConnectionFailure
import io.github.derundevu.yaxc.helper.GeodataProblem
import io.github.derundevu.yaxc.helper.LiveRoutingHelper
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftFill
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftOnSurface
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcActionBubble
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcGlassPanel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcVectorBorderShape
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenu
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenuItem
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcClickable
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSettingsRow
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.root.AppVersionsPanel
import io.github.derundevu.yaxc.presentation.root.routingHomeEntries
import io.github.derundevu.yaxc.presentation.root.settingsHomeEntries
import io.github.derundevu.yaxc.presentation.connectionanalytics.ConnectionAnalyticsScreen
import io.github.derundevu.yaxc.presentation.connectionanalytics.ConnectionAnalyticsState
import io.github.derundevu.yaxc.presentation.connectionanalytics.ConnectionAnalyticsQuery
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private const val MAIN_FLOATING_BAR_WIDTH_FRACTION = 0.94f
private val MAIN_BOTTOM_CONNECT_ROW_BOTTOM_OFFSET = 82.dp
private val MAIN_TOP_CONTROL_HEIGHT = 40.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    tabs: List<Link>,
    selectedTabId: Long,
    selectedSourceId: Long,
    liveRoutingAvailable: Boolean,
    liveRoutingDefaultGroupName: String,
    isRunning: Boolean,
    isBlocked: Boolean,
    connectionFailure: ConnectionFailure?,
    selectedSourceName: String,
    selectedSourceMetadata: SubscriptionMetadata?,
    selectedSourceLastRefreshedAt: Long?,
    selectedProfileName: String,
    selectedServerLabel: String,
    socksAddress: String,
    socksPort: String,
    socksUsername: String,
    socksPassword: String,
    pingAddress: String,
    pingState: MainPingState,
    profiles: List<MainProfileItem>,
    selectedProfileId: Long,
    activeBatchPingSourceId: Long?,
    batchPingCompleted: Int,
    batchPingTotal: Int,
    appVersion: String,
    xrayVersion: String,
    tun2socksVersion: String,
    appUpdateState: AppUpdateUiState,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallAppUpdate: () -> Unit,
    connectionAnalytics: ConnectionAnalyticsState,
    onConnectionQuery: (ConnectionAnalyticsQuery) -> Unit,
    onConnectionCaptureEnabled: (Boolean) -> Unit,
    onConnectionPersistence: (Boolean) -> Unit,
    onClearConnectionHistory: () -> Unit,
    onConnectionAnalyticsVisibility: (Boolean) -> Unit,
    onAction: (MainAction) -> Unit,
) {
    val spacing = YaxcTheme.spacing
    val density = LocalDensity.current
    val navigationBarBottom = WindowInsets.navigationBars.getBottom(density)
    val liveRoutingSelected = selectedProfileId == LiveRoutingHelper.CONNECTION_PROFILE_ID
    val gestureNavigation = navigationBarBottom <= with(density) { 32.dp.roundToPx() }
    val reservedBottomInset = if (gestureNavigation) 0.dp else with(density) { navigationBarBottom.toDp() }
    val topContentPadding = MAIN_TOP_CONTROL_HEIGHT + spacing.md * 2
    val connectBottomPadding = 162.dp + reservedBottomInset
    val tabBottomPadding = 112.dp + reservedBottomInset
    val connectListState = rememberLazyListState()
    val analyticsSavedState = rememberSaveableStateHolder()
    var analyticsVisible by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = analyticsVisible) { analyticsVisible = false }
    val reportAnalyticsVisibility = rememberUpdatedState(onConnectionAnalyticsVisibility)
    val analyticsLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(analyticsVisible, analyticsLifecycle) {
        val report = { reportAnalyticsVisibility.value(analyticsVisible && analyticsLifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
        val observer = LifecycleEventObserver { _, _ -> report() }
        analyticsLifecycle.addObserver(observer)
        report()
        onDispose {
            analyticsLifecycle.removeObserver(observer)
            reportAnalyticsVisibility.value(false)
        }
    }
    var rootTab by rememberSaveable { mutableStateOf(MainRootTab.Connect) }
    val adaptiveState = rememberSaveableStateHolder()
    val isTv = isYaxcTv()

    val renderTab: @Composable (MainRootTab, Dp, Dp, Boolean, Float, MainTvFocus?) -> Unit =
        { tab, topPadding, bottomPadding, showConnectionCard, collapseProgress, focus ->
            when (tab) {
                MainRootTab.Connect -> ConnectContent(
                    tabs = tabs,
                    selectedTabId = selectedTabId,
                    liveRoutingAvailable = liveRoutingAvailable,
                    liveRoutingDefaultGroupName = liveRoutingDefaultGroupName,
                    isRunning = isRunning,
                    isBlocked = isBlocked,
                    selectedSourceName = selectedSourceName,
                    selectedSourceMetadata = selectedSourceMetadata,
                    selectedSourceLastRefreshedAt = selectedSourceLastRefreshedAt,
                    selectedProfileName = selectedProfileName,
                    pingState = pingState,
                    profiles = profiles,
                    selectedProfileId = selectedProfileId,
                    activeBatchPingSourceId = activeBatchPingSourceId,
                    batchPingCompleted = batchPingCompleted,
                    batchPingTotal = batchPingTotal,
                    listState = connectListState,
                    collapseProgress = collapseProgress,
                    onOpenConnectionAnalytics = { analyticsVisible = true },
                    onAction = onAction,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    showConnectionCard = showConnectionCard,
                    tvFocus = focus,
                )

                MainRootTab.Routing -> RoutingContent(
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    onOpenAppsRouting = { onAction(MainAction.OpenAppsRoutingClicked) },
                    onOpenCoreRouting = { onAction(MainAction.OpenCoreRoutingClicked) },
                    onOpenLiveRouting = { onAction(MainAction.OpenLiveRoutingClicked) },
                )

                MainRootTab.Settings -> SettingsContent(
                    appVersion = appVersion,
                    xrayVersion = xrayVersion,
                    tun2socksVersion = tun2socksVersion,
                    appUpdateState = appUpdateState,
                    onCheckAppUpdate = onCheckAppUpdate,
                    onDownloadAppUpdate = onDownloadAppUpdate,
                    onInstallAppUpdate = onInstallAppUpdate,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    onOpenAssets = { onAction(MainAction.OpenAssetsClicked) },
                    onOpenLinks = { onAction(MainAction.OpenLinksClicked) },
                    onOpenLogs = { onAction(MainAction.OpenLogsClicked) },
                    onOpenSettings = { onAction(MainAction.OpenSettingsClicked) },
                    onOpenDeviceTransfer = { onAction(MainAction.OpenDeviceTransferClicked) },
                )
            }
        }

    val analyticsContent: @Composable () -> Unit = {
        Surface(modifier = Modifier.fillMaxSize()) {
            analyticsSavedState.SaveableStateProvider("analytics") {
                ConnectionAnalyticsScreen(
                    state = connectionAnalytics,
                    onBack = { analyticsVisible = false },
                    onQuery = onConnectionQuery,
                    onCaptureEnabled = onConnectionCaptureEnabled,
                    onPersistence = onConnectionPersistence,
                    onClearHistory = onClearConnectionHistory,
                )
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (isTv && analyticsVisible) {
            analyticsContent()
        } else if (isTv) {
            @OptIn(ExperimentalComposeUiApi::class)
            TvMainShell(
                tab = rootTab,
                onSelectTab = { rootTab = it },
                onAction = onAction,
            ) { focus ->
                adaptiveState.SaveableStateProvider(rootTab) {
                    when (rootTab) {
                        MainRootTab.Connect -> Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight()
                                    .focusRequester(focus.profiles)
                                    .focusRestorer()
                                    .focusGroup(),
                            ) {
                                renderTab(MainRootTab.Connect, 16.dp, 40.dp, false, 0f, focus)
                            }
                            TvConnectControlPane(
                                isRunning = isRunning,
                                isBlocked = isBlocked,
                                selectedSourceName = selectedSourceName,
                                selectedSourceMetadata = selectedSourceMetadata,
                                selectedSourceLastRefreshedAt = selectedSourceLastRefreshedAt,
                                selectedProfileName = selectedProfileName,
                                pingState = pingState,
                                focus = focus,
                                onToggleVpn = { onAction(MainAction.ToggleVpnClicked) },
                                onPingCurrent = {
                                    onAction(if (liveRoutingSelected) MainAction.OpenLiveRoutingClicked else MainAction.PingClicked)
                                },
                                onOpenConnectionAnalytics = { analyticsVisible = true },
                                onOpenConnectionInfo = { onAction(MainAction.OpenConnectionInfoClicked) },
                                onRefresh = {
                                    onAction(
                                        if (selectedSourceId != 0L) MainAction.RefreshSourceClicked(selectedSourceId)
                                        else MainAction.RefreshLinksClicked,
                                    )
                                },
                                onReconnect = { onAction(MainAction.ReconnectVpnClicked) },
                                modifier = Modifier.weight(0.46f),
                            )
                        }

                        MainRootTab.Routing -> TvRoutingPane(
                            focus = focus,
                            onOpenAppsRouting = { onAction(MainAction.OpenAppsRoutingClicked) },
                            onOpenCoreRouting = { onAction(MainAction.OpenCoreRoutingClicked) },
                            onOpenLiveRouting = { onAction(MainAction.OpenLiveRoutingClicked) },
                        )

                        MainRootTab.Settings -> TvSettingsPane(
                            focus = focus,
                            appVersion = appVersion,
                            xrayVersion = xrayVersion,
                            tun2socksVersion = tun2socksVersion,
                            appUpdateState = appUpdateState,
                            onCheckAppUpdate = onCheckAppUpdate,
                            onDownloadAppUpdate = onDownloadAppUpdate,
                            onInstallAppUpdate = onInstallAppUpdate,
                            onOpenDeviceTransfer = { onAction(MainAction.OpenDeviceTransferClicked) },
                            onOpenAssets = { onAction(MainAction.OpenAssetsClicked) },
                            onOpenLinks = { onAction(MainAction.OpenLinksClicked) },
                            onOpenSettings = { onAction(MainAction.OpenSettingsClicked) },
                            onOpenLogs = { onAction(MainAction.OpenLogsClicked) },
                        )
                    }
                }
            }
        } else if (maxWidth >= 600.dp) {
            val twoPanes = maxWidth >= 840.dp && maxHeight >= 480.dp
            AdaptiveMain(
                tab = rootTab,
                onSelectTab = { rootTab = it },
                isTv = false,
                modifier = if (analyticsVisible) Modifier.clearAndSetSemantics {} else Modifier,
            ) { focus ->
                adaptiveState.SaveableStateProvider(rootTab) {
                    if (rootTab == MainRootTab.Connect) {
                        val quickActions: @Composable () -> List<MainMenuAction> = {
                            listOf(
                                mainMenuAction(R.string.connectionAnalyticsOpen) { analyticsVisible = true },
                                mainMenuAction(R.string.mainConnectionInfo) { onAction(MainAction.OpenConnectionInfoClicked) },
                                mainMenuAction(R.string.mainQuickActionPing) {
                                    onAction(if (liveRoutingSelected) MainAction.OpenLiveRoutingClicked else MainAction.PingClicked)
                                },
                                mainMenuAction(R.string.mainBatchPingAction) { onAction(MainAction.PingAllProfilesClicked) },
                                mainMenuAction(R.string.refreshLinks) {
                                    onAction(if (selectedSourceId != 0L) MainAction.RefreshSourceClicked(selectedSourceId)
                                        else MainAction.RefreshLinksClicked)
                                },
                            )
                        }
                        if (twoPanes) {
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                                AdaptiveConnectionControls(
                                    isRunning = isRunning,
                                    isBlocked = isBlocked,
                                    selectedProfileName = selectedProfileName,
                                    isTv = isTv,
                                    focus = focus,
                                    actions = quickActions,
                                    onAction = onAction,
                                    modifier = Modifier.weight(1f).fillMaxSize(),
                                    connectionCard = {
                                        ConnectionTopCard(
                                            isRunning = isRunning,
                                            isBlocked = isBlocked,
                                            selectedSourceName = selectedSourceName,
                                            selectedSourceMetadata = selectedSourceMetadata,
                                            selectedSourceLastRefreshedAt = selectedSourceLastRefreshedAt,
                                            selectedProfileName = selectedProfileName,
                                            pingState = pingState,
                                            collapseProgress = 0f,
                                            onOpenConnectionAnalytics = { analyticsVisible = true },
                                            onPingCurrent = {
                                                onAction(if (liveRoutingSelected) MainAction.OpenLiveRoutingClicked else MainAction.PingClicked)
                                            },
                                            onOpenConnectionInfo = { onAction(MainAction.OpenConnectionInfoClicked) },
                                            onReconnect = { onAction(MainAction.ReconnectVpnClicked) },
                                            onResizingChanged = {},
                                        )
                                    },
                                )
                                Column(Modifier.widthIn(max = 640.dp).weight(1.15f, fill = false).fillMaxSize().focusGroup()) {
                                    AdaptiveProfileHeading(isTv, focus, onAction)
                                    renderTab(rootTab, 16.dp, 28.dp, false, 0f, focus)
                                }
                            }
                        } else {
                            Box(Modifier.fillMaxSize()) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 640.dp)
                                        .fillMaxSize()
                                        .align(Alignment.TopCenter),
                                ) {
                                    AdaptiveProfileHeading(isTv = false, focus = null, onAction = onAction)
                                    renderTab(rootTab, 16.dp, 108.dp, true, 0f, null)
                                }
                                MainBottomConnectRow(
                                    visible = true,
                                    isRunning = isRunning,
                                    isBlocked = isBlocked,
                                    selectedSourceName = selectedSourceName,
                                    selectedProfileName = selectedProfileName,
                                    pingState = pingState,
                                    onToggleVpn = { onAction(MainAction.ToggleVpnClicked) },
                                    onPingCurrent = {
                                        onAction(if (liveRoutingSelected) MainAction.OpenLiveRoutingClicked else MainAction.PingClicked)
                                    },
                                    onPingAll = { onAction(MainAction.PingAllProfilesClicked) },
                                    onRefreshSource = {
                                        if (selectedSourceId != 0L) onAction(MainAction.RefreshSourceClicked(selectedSourceId))
                                        else onAction(MainAction.RefreshLinksClicked)
                                    },
                                    connectButtonModifier = Modifier.testTag("main:adaptive:connect"),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .zIndex(3f)
                                        .widthIn(max = 580.dp)
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                )
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                                Text(
                                    textResource(if (rootTab == MainRootTab.Routing) R.string.rootTabRouting else R.string.rootTabSettings),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    style = MaterialTheme.typography.headlineMedium,
                                    modifier = Modifier.padding(horizontal = spacing.md)
                                        .padding(top = spacing.xs)
                                        .semantics { heading() },
                                )
                                Text(
                                    textResource(
                                        if (rootTab == MainRootTab.Routing) R.string.routingScreenLead
                                        else R.string.settingsScreenLead,
                                    ),
                                    color = YaxcTheme.extendedColors.textMuted,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
                                )
                                renderTab(rootTab, 12.dp, 24.dp, false, 0f, focus)
                            }
                        }
                    }
                }
            }
        } else {
            val shouldCollapseControls by remember(connectListState, density) {
                derivedStateOf {
                    val collapseTriggerPx = with(density) { 124.dp.roundToPx() }
                    connectListState.firstVisibleItemIndex > 0 ||
                        connectListState.firstVisibleItemScrollOffset >= collapseTriggerPx
                }
            }
            val collapseProgress by animateFloatAsState(
                targetValue = if (shouldCollapseControls) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 520f),
                label = "main_control_bar_collapse",
            )
            val backdropBaseColor = MaterialTheme.colorScheme.background
            val backdrop = rememberLayerBackdrop {
                drawRect(backdropBaseColor)
                drawContent()
            }
            val pagerState = rememberPagerState(initialPage = rootTab.ordinal, pageCount = { MainRootTab.entries.size })
            val compactTab = MainRootTab.entries[pagerState.currentPage]
            val coroutineScope = rememberCoroutineScope()
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.currentPage }.collect { rootTab = MainRootTab.entries[it] }
            }
            Scaffold(
                modifier = if (analyticsVisible) Modifier.clearAndSetSemantics {} else Modifier,
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                ),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
            ) { innerPadding ->
                Box(
                    modifier = Modifier.fillMaxSize().background(YaxcTheme.backgroundBrush).padding(innerPadding),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize().clipToBounds().layerBackdrop(backdrop = backdrop),
                        beyondViewportPageCount = 1,
                    ) { page ->
                        val tab = MainRootTab.entries[page]
                        renderTab(
                            tab,
                            topContentPadding,
                            if (tab == MainRootTab.Connect) connectBottomPadding else tabBottomPadding,
                            true,
                            if (tab == MainRootTab.Connect) collapseProgress else 0f,
                            null,
                        )
                    }
                    MainTopChrome(
                        showAddActions = compactTab == MainRootTab.Connect,
                        onNewProfile = { onAction(MainAction.NewProfileClicked) },
                        onNewSource = { onAction(MainAction.NewSourceClicked) },
                        onScanQr = { onAction(MainAction.ScanQrCodeClicked) },
                        onImportClipboard = { onAction(MainAction.ImportFromClipboardClicked) },
                        modifier = Modifier.align(Alignment.TopCenter).zIndex(3f)
                            .padding(horizontal = spacing.md, vertical = spacing.md),
                    )
                    MainBottomConnectRow(
                        visible = compactTab == MainRootTab.Connect,
                        isRunning = isRunning,
                        isBlocked = isBlocked,
                        selectedSourceName = selectedSourceName,
                        selectedProfileName = selectedProfileName,
                        pingState = pingState,
                        onToggleVpn = { onAction(MainAction.ToggleVpnClicked) },
                        onPingCurrent = {
                            onAction(if (liveRoutingSelected) MainAction.OpenLiveRoutingClicked else MainAction.PingClicked)
                        },
                        onPingAll = { onAction(MainAction.PingAllProfilesClicked) },
                        onRefreshSource = {
                            if (selectedSourceId != 0L) onAction(MainAction.RefreshSourceClicked(selectedSourceId))
                            else onAction(MainAction.RefreshLinksClicked)
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).zIndex(3f)
                            .padding(horizontal = spacing.lg)
                            .padding(bottom = spacing.lg + reservedBottomInset + MAIN_BOTTOM_CONNECT_ROW_BOTTOM_OFFSET),
                    )
                    MainLiquidTabBar(
                        selectedTab = compactTab,
                        onSelectTab = { tab ->
                            if (pagerState.currentPage != tab.ordinal) {
                                coroutineScope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).zIndex(2f)
                            .padding(horizontal = spacing.lg)
                            .padding(bottom = spacing.lg + reservedBottomInset),
                    )
                }
            }
        }
        if (!isTv) {
            AnimatedVisibility(
                visible = analyticsVisible,
                enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
            ) { analyticsContent() }
        }
    }

    connectionFailure?.let { failure ->
        key(failure) {
            ConnectionFailureDialog(failure = failure, onAction = onAction)
        }
    }
}

@Composable
private fun ConnectionFailureDialog(
    failure: ConnectionFailure,
    onAction: (MainAction) -> Unit,
) {
    val isTv = isYaxcTv()
    val geodata = failure.geodata?.takeIf {
        it.filename == "geoip.dat" || it.filename == "geosite.dat"
    }
    var showDiagnostic by rememberSaveable(failure) { mutableStateOf(geodata == null) }
    val geodataMessage = when (geodata?.problem) {
        GeodataProblem.Missing -> stringResource(
            R.string.connectionGeodataMissing,
            geodata.filename,
        )
        GeodataProblem.Invalid -> stringResource(
            R.string.connectionGeodataInvalid,
            geodata.filename,
        )
        GeodataProblem.MissingGroup -> {
            val group = geodata.group?.takeIf { it.isNotBlank() }
            if (group != null) {
                stringResource(R.string.connectionGeodataMissingGroup, geodata.filename, group)
            } else {
                stringResource(R.string.connectionGeodataMissingUnknownGroup, geodata.filename)
            }
        }
        GeodataProblem.Unreadable -> stringResource(
            R.string.connectionGeodataUnreadable,
            geodata.filename,
        )
        null -> null
    }

    AlertDialog(
        onDismissRequest = { if (isTv) onAction(MainAction.DismissConnectionFailure(failure)) },
        icon = {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text(text = stringResource(R.string.connectionFailedTitle)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .testTag("connection-failure:body")
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(YaxcTheme.spacing.sm),
            ) {
                if (geodataMessage != null) {
                    Text(
                        text = geodataMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.connectionGeodataRecovery),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = { onAction(MainAction.OpenConnectionResources(failure)) },
                        modifier = Modifier.fillMaxWidth().yaxcTvFocus(CircleShape),
                    ) {
                        Text(text = stringResource(R.string.connectionResources))
                    }
                    TextButton(
                        onClick = { showDiagnostic = !showDiagnostic },
                        modifier = Modifier.yaxcTvFocus(CircleShape),
                    ) {
                        Text(text = stringResource(R.string.connectionDiagnostic))
                    }
                }
                if (showDiagnostic) {
                    SelectionContainer {
                        Text(
                            text = failure.diagnostic,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAction(MainAction.RetryConnectionFailure(failure)) },
                modifier = Modifier.padding(if (isTv) 4.dp else 0.dp).yaxcDialogAction(shape = CircleShape),
            ) {
                Text(text = stringResource(R.string.connectionRetry))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onAction(MainAction.DismissConnectionFailure(failure)) },
                modifier = Modifier.yaxcDialogAction(initialFocus = true, shape = CircleShape),
            ) {
                Text(text = stringResource(R.string.connectionDismiss))
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = isTv,
            dismissOnClickOutside = false,
        ),
    )
}

private fun reorderedSourceIds(
    startOrder: List<Long>,
    draggedSourceId: Long,
    targetIndex: Int,
): List<Long> {
    val sourceIndex = startOrder.indexOf(draggedSourceId)
    if (startOrder.size < 2 || sourceIndex < 0 || sourceIndex == targetIndex) return startOrder
    return startOrder.toMutableList().apply {
        val source = removeAt(sourceIndex)
        add(targetIndex.coerceIn(0, size), source)
    }
}

private fun draggedTargetIndex(
    startOrder: List<Long>,
    draggedSourceId: Long,
    currentTargetIndex: Int,
    draggedCenterY: Float,
    sourceCenters: Map<Long, Float>,
    hysteresisPx: Float,
): Int {
    val remainingIds = startOrder.filter { it != draggedSourceId }
    if (remainingIds.isEmpty()) return 0
    var targetIndex = currentTargetIndex.coerceIn(0, remainingIds.size)

    while (targetIndex > 0) {
        val previousCenter = sourceCenters[remainingIds[targetIndex - 1]] ?: break
        if (draggedCenterY >= previousCenter - hysteresisPx) break
        targetIndex -= 1
    }
    while (targetIndex < remainingIds.size) {
        val nextCenter = sourceCenters[remainingIds[targetIndex]] ?: break
        if (draggedCenterY <= nextCenter + hysteresisPx) break
        targetIndex += 1
    }

    return targetIndex
}

private fun sourceHeaderKey(sourceId: Long): String = "source:$sourceId:header"

/**
 * The surface occupies only the source's visible bounds. Its virtual outline keeps
 * offscreen corners outside the viewport; profile content stays in keyed lazy items.
 */
@Composable
private fun ExpandedSourceBackground(
    listState: LazyListState,
    headerIndex: Int,
    bodyCount: Int,
    headerHeightPx: Int,
    bodyStridePx: Int,
    bottomPaddingPx: Float,
    horizontalPadding: androidx.compose.ui.unit.Dp,
) {
    val baseShape = YaxcTheme.shapes.extraLarge
    val density = LocalDensity.current
    // Keep the virtual corners, border and elevation shadow well outside the viewport
    // before using the same cached outline for every position in the group's middle.
    val edgeBleed = with(density) { 96.dp.toPx() }
    val geometry by remember(listState, headerIndex, bodyCount, headerHeightPx, bodyStridePx, bottomPaddingPx, edgeBleed) {
        derivedStateOf(structuralEqualityPolicy()) {
            expandedSourceGeometry(listState, headerIndex, bodyCount, headerHeightPx, bodyStridePx, bottomPaddingPx, edgeBleed)
        }
    }
    val bounds: Modifier
    val shape: Shape
    val current = geometry ?: return
    when (current) {
        ExpandedSourceGeometry.Middle -> {
            bounds = Modifier.fillMaxSize()
            shape = remember(baseShape, edgeBleed) {
                SourceViewportShape(baseShape, top = -edgeBleed, bottom = edgeBleed, bottomRelativeToSize = true)
            }
        }
        is ExpandedSourceGeometry.Edges -> {
            bounds = Modifier.offset { IntOffset(0, current.visibleTop) }
                .fillMaxWidth()
                .height(with(density) { current.visibleHeight.toDp() })
            shape = if (current.clipped) SourceViewportShape(baseShape, current.top, current.bottom) else baseShape
        }
    }
    YaxcGlassPanel(
        modifier = bounds.padding(horizontal = horizontalPadding),
        shape = shape,
        contentPadding = PaddingValues(0.dp),
    ) {}
}

private sealed interface ExpandedSourceGeometry {
    data object Middle : ExpandedSourceGeometry

    data class Edges(
        val visibleTop: Int,
        val visibleHeight: Float,
        val top: Float,
        val bottom: Float,
        val clipped: Boolean,
    ) : ExpandedSourceGeometry
}

private fun expandedSourceGeometry(
    listState: LazyListState,
    headerIndex: Int,
    bodyCount: Int,
    headerHeightPx: Int,
    bodyStridePx: Int,
    bottomPaddingPx: Float,
    edgeBleed: Float,
): ExpandedSourceGeometry? {
    val layout = listState.layoutInfo
    val footerIndex = headerIndex + bodyCount + 1
    val visibleItems = layout.visibleItemsInfo
    var anchorIndex = -1
    var anchorOffset = 0
    var measuredHeaderHeight = headerHeightPx
    var measuredStride = bodyStridePx
    var hasMeasuredStride = false
    // Single-line profile cards share their stride even at non-default font scales.
    for (i in visibleItems.indices) {
        val item = visibleItems[i]
        if (item.index !in headerIndex..footerIndex) continue
        if (anchorIndex < 0) {
            anchorIndex = item.index
            anchorOffset = item.offset
        }
        if (item.index == headerIndex) {
            measuredHeaderHeight = item.size
        } else if (item.index < footerIndex && !hasMeasuredStride) {
            measuredStride = item.size
            hasMeasuredStride = true
        }
    }
    if (anchorIndex < 0) return null
    val anchorWithinSource = when (anchorIndex) {
        headerIndex -> 0
        footerIndex -> measuredHeaderHeight + bodyCount * measuredStride
        else -> measuredHeaderHeight + (anchorIndex - headerIndex - 1) * measuredStride
    }
    val sourceTop = anchorOffset + layout.beforeContentPadding - anchorWithinSource
    val sourceBottom = sourceTop + measuredHeaderHeight + bodyCount * measuredStride + bottomPaddingPx
    val viewportHeight = layout.viewportSize.height
    val visibleTop = sourceTop.coerceIn(0, viewportHeight)
    val visibleHeight = sourceBottom.coerceAtMost(viewportHeight.toFloat()) - visibleTop
    if (visibleHeight <= 0f) return null

    val top = if (measuredHeaderHeight == 0 && anchorIndex > headerIndex) -viewportHeight.toFloat()
        else (sourceTop - visibleTop).toFloat().coerceAtLeast(-viewportHeight.toFloat())
    if (visibleTop == 0 && top <= -edgeBleed && sourceBottom >= viewportHeight + edgeBleed) {
        return ExpandedSourceGeometry.Middle
    }
    return ExpandedSourceGeometry.Edges(
        visibleTop = visibleTop,
        visibleHeight = visibleHeight,
        top = top,
        bottom = (sourceBottom - visibleTop).coerceAtMost(viewportHeight * 2f),
        clipped = sourceTop < 0 || sourceBottom > viewportHeight,
    )
}

// Clip vertically to the scrolling viewport while allowing card elevation shadows to bleed horizontally.
private val VerticalViewportClipShape: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val horizontalBleed = with(density) { 48.dp.toPx() }
        return Outline.Rectangle(Rect(-horizontalBleed, 0f, size.width + horizontalBleed, size.height))
    }
}

private data class SourceViewportShape(
    val shape: Shape,
    val top: Float,
    val bottom: Float,
    val bottomRelativeToSize: Boolean = false,
) : YaxcVectorBorderShape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val virtualBottom = if (bottomRelativeToSize) size.height + bottom else bottom
        if (virtualBottom <= top) return Outline.Rectangle(Rect.Zero)
        val offset = Offset(0f, top)
        return when (val outline = shape.createOutline(Size(size.width, virtualBottom - top), layoutDirection, density)) {
            is Outline.Rectangle -> Outline.Rectangle(outline.rect.translate(offset))
            is Outline.Rounded -> with(outline.roundRect) {
                val translated = RoundRect(
                    left = left,
                    top = top + offset.y,
                    right = right,
                    bottom = bottom + offset.y,
                    topLeftCornerRadius = topLeftCornerRadius,
                    topRightCornerRadius = topRightCornerRadius,
                    bottomRightCornerRadius = bottomRightCornerRadius,
                    bottomLeftCornerRadius = bottomLeftCornerRadius,
                )
                // Keep the translated contour for the clip and hardware shadow.
                Outline.Generic(Path().apply { addRoundRect(translated) })
            }
            is Outline.Generic -> Outline.Generic(Path().apply { addPath(outline.path, offset) })
        }
    }
}

@Composable
private fun ConnectContent(
    tabs: List<Link>,
    selectedTabId: Long,
    isRunning: Boolean,
    isBlocked: Boolean,
    liveRoutingAvailable: Boolean,
    liveRoutingDefaultGroupName: String,
    selectedSourceName: String,
    selectedSourceMetadata: SubscriptionMetadata?,
    selectedSourceLastRefreshedAt: Long?,
    selectedProfileName: String,
    pingState: MainPingState,
    profiles: List<MainProfileItem>,
    selectedProfileId: Long,
    activeBatchPingSourceId: Long?,
    batchPingCompleted: Int,
    batchPingTotal: Int,
    listState: LazyListState,
    collapseProgress: Float,
    onOpenConnectionAnalytics: () -> Unit,
    onAction: (MainAction) -> Unit,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    showConnectionCard: Boolean,
    tvFocus: MainTvFocus?,
) {
    val spacing = YaxcTheme.spacing
    val liveRoutingSelected = selectedProfileId == LiveRoutingHelper.CONNECTION_PROFILE_ID
    val isTv = tvFocus != null
    val liveRoutingBeforeSources = liveRoutingAvailable && !isTv
    val sourceHeaderOffset = (if (showConnectionCard) 1 else 0) + (if (liveRoutingBeforeSources) 1 else 0)
    val density = LocalDensity.current
    val panelPadding = YaxcTheme.paddings.regular
    val layoutDirection = LocalLayoutDirection.current
    val panelStartPadding = panelPadding.calculateStartPadding(layoutDirection)
    val panelEndPadding = panelPadding.calculateEndPadding(layoutDirection)
    val panelTopPadding = panelPadding.calculateTopPadding()
    val panelBottomPadding = panelPadding.calculateBottomPadding()
    val sourceSpacingPx = with(density) { spacing.md.toPx() }
    val dragHysteresisPx = with(density) { 16.dp.toPx() }
    val overscrollEffect = if (isTv) null else rememberOverscrollEffect()
    val scrollOnlyEffect = remember(overscrollEffect) { overscrollEffect?.withoutVisualEffect() }
    var headerContentHeightPx by remember(density) { mutableIntStateOf(0) }
    var profileStridePx by remember(density) { mutableIntStateOf(0) }
    var emptyBodyHeightPx by remember(density) { mutableIntStateOf(0) }
    var connectionCardResizing by remember { mutableStateOf(false) }
    val collapsedSourceHeightPx = headerContentHeightPx +
        with(density) { (panelTopPadding + panelBottomPadding).roundToPx() }
    val tabIds = remember(tabs) { tabs.map { it.id } }
    val tabsById = remember(tabs) { tabs.associateBy { it.id } }
    var localSourceOrder by remember { mutableStateOf<List<Long>?>(null) }
    var draggingSourceId by remember { mutableStateOf<Long?>(null) }
    var draggedCenterY by remember { mutableFloatStateOf(0f) }
    var draggingTargetIndex by remember { mutableIntStateOf(-1) }
    var dragStartOrder by remember { mutableStateOf(emptyList<Long>()) }
    var dragStartCenters by remember { mutableStateOf(emptyMap<Long, Float>()) }
    val orderedTabs = remember(tabs, tabsById, localSourceOrder) {
        val sourceOrder = localSourceOrder ?: return@remember tabs
        val usedIds = mutableSetOf<Long>()
        buildList {
            sourceOrder.forEach { sourceId ->
                val tab = tabsById[sourceId]
                if (tab != null && usedIds.add(sourceId)) add(tab)
            }
            tabs.forEach { tab ->
                if (usedIds.add(tab.id)) add(tab)
            }
        }
    }
    val orderedTabIds = remember(orderedTabs) { orderedTabs.map { it.id } }
    val currentTabIds = rememberUpdatedState(tabIds)
    val currentOrderedTabIds = rememberUpdatedState(orderedTabIds)
    val currentCollapsedSourceHeight = rememberUpdatedState(collapsedSourceHeightPx)
    val currentSelectedTabId = rememberUpdatedState(selectedTabId)
    val currentBodyCount = rememberUpdatedState(profiles.size.coerceAtLeast(1))
    val currentSourceHeaderOffset = rememberUpdatedState(sourceHeaderOffset)

    fun finishSourceDrag(cancelled: Boolean) {
        val sourceId = draggingSourceId ?: return
        val finalOrder = if (cancelled) currentTabIds.value else
            localSourceOrder ?: currentOrderedTabIds.value
        val sourceIndex = finalOrder.indexOf(sourceId)
        val expandedIndex = finalOrder.indexOf(currentSelectedTabId.value)
        val headerIndex = currentSourceHeaderOffset.value + sourceIndex + if (expandedIndex in 0 until sourceIndex) {
            currentBodyCount.value + 1
        } else {
            0
        }
        // Keep the handle under the finger when the selected subscription expands again.
        val restoredCenter = if (cancelled) dragStartCenters[sourceId] ?: draggedCenterY else draggedCenterY
        listState.requestScrollToItem(
            index = headerIndex.coerceAtLeast(0),
            scrollOffset = -(restoredCenter - currentCollapsedSourceHeight.value / 2f).roundToInt(),
        )
        if (!cancelled && finalOrder != currentTabIds.value) {
            onAction(MainAction.CommitSourceOrder(finalOrder))
        } else {
            localSourceOrder = null
        }
        draggingSourceId = null
        draggedCenterY = 0f
        draggingTargetIndex = -1
        dragStartOrder = emptyList()
        dragStartCenters = emptyMap()
    }

    fun moveSource(sourceId: Long, delta: Int) {
        val order = currentOrderedTabIds.value
        val sourceIndex = order.indexOf(sourceId)
        val targetIndex = sourceIndex + delta
        if (sourceIndex < 0 || targetIndex !in order.indices) return
        val reordered = reorderedSourceIds(order, sourceId, targetIndex)
        val selectedIndex = reordered.indexOf(selectedTabId)
        val headerIndex = sourceHeaderOffset + targetIndex + if (selectedIndex in 0 until targetIndex) {
            profiles.size.coerceAtLeast(1) + 1
        } else 0
        val currentOffset = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == sourceHeaderKey(sourceId) }?.offset
        if (currentOffset != null) {
            listState.requestScrollToItem(headerIndex, -currentOffset)
        }
        localSourceOrder = reordered
        onAction(MainAction.CommitSourceOrder(reordered))
    }

    LaunchedEffect(tabIds) {
        val knownIds = tabIds.toSet()
        if (draggingSourceId != null && draggingSourceId !in knownIds) {
            draggingSourceId = null
            draggedCenterY = 0f
            draggingTargetIndex = -1
            dragStartOrder = emptyList()
            dragStartCenters = emptyMap()
            localSourceOrder = null
        } else {
            localSourceOrder = localSourceOrder?.let { sourceOrder ->
                val normalizedOrder = sourceOrder.filter(knownIds::contains) +
                    tabIds.filterNot(sourceOrder::contains)
                when {
                    normalizedOrder.isEmpty() -> null
                    draggingSourceId == null && normalizedOrder == tabIds -> null
                    else -> normalizedOrder
                }
            }
        }
    }

    val liveRoutingEntry: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item(key = "live-routing", contentType = "live_routing") {
            LiveRoutingConnectionCard(
                isSelected = liveRoutingSelected,
                defaultGroupName = liveRoutingDefaultGroupName,
                onSelect = { onAction(MainAction.SelectProfile(LiveRoutingHelper.CONNECTION_PROFILE_ID)) },
                onConfigure = { onAction(MainAction.OpenLiveRoutingClicked) },
                tvFocus = tvFocus,
            )
            Spacer(Modifier.height(spacing.md))
        }
    }

    // Stretch the glass and the lazy content together; only the list handles scroll events.
    Box(modifier = Modifier.fillMaxSize().clip(VerticalViewportClipShape).overscroll(overscrollEffect)) {
        val expandedSourceIndex = orderedTabIds.indexOf(selectedTabId)
        if (expandedSourceIndex >= 0 && draggingSourceId == null) {
            ExpandedSourceBackground(
                listState = listState,
                headerIndex = sourceHeaderOffset + expandedSourceIndex,
                bodyCount = profiles.size.coerceAtLeast(1),
                headerHeightPx = if (headerContentHeightPx == 0) 0 else {
                    headerContentHeightPx + with(density) { panelTopPadding.roundToPx() }
                },
                bodyStridePx = if (profiles.isEmpty()) emptyBodyHeightPx else profileStridePx,
                bottomPaddingPx = with(density) { panelBottomPadding.toPx() },
                horizontalPadding = spacing.md,
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("main:profiles"),
            state = listState,
            overscrollEffect = scrollOnlyEffect,
            contentPadding = PaddingValues(
                start = spacing.md,
                end = spacing.md,
                top = topPadding,
                bottom = bottomPadding,
            ),
        ) {
            if (showConnectionCard) {
                item(key = "connection", contentType = "connection") {
                    ConnectionTopCard(
                        isRunning = isRunning,
                        isBlocked = isBlocked,
                        selectedSourceName = selectedSourceName,
                        selectedSourceMetadata = selectedSourceMetadata,
                        selectedSourceLastRefreshedAt = selectedSourceLastRefreshedAt,
                        selectedProfileName = selectedProfileName,
                        pingState = pingState,
                        collapseProgress = collapseProgress,
                        onOpenConnectionAnalytics = onOpenConnectionAnalytics,
                        onPingCurrent = {
                            onAction(if (liveRoutingSelected) MainAction.OpenLiveRoutingClicked else MainAction.PingClicked)
                        },
                        onOpenConnectionInfo = { onAction(MainAction.OpenConnectionInfoClicked) },
                        onReconnect = { onAction(MainAction.ReconnectVpnClicked) },
                        onResizingChanged = { connectionCardResizing = it },
                    )
                    Spacer(Modifier.height(spacing.md))
                }
            }

            if (liveRoutingBeforeSources) liveRoutingEntry()

            orderedTabs.forEachIndexed { sourceIndex, source ->
                val isExpanded = source.id == selectedTabId && draggingSourceId == null
                item(key = sourceHeaderKey(source.id), contentType = "source_header") {
                    val isDragging = draggingSourceId == source.id
                    val placementModifier = if (isDragging) Modifier else Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        // The card already moves the list through intermediate layouts.
                        placementSpec = if (connectionCardResizing) null else spring(dampingRatio = 0.86f, stiffness = 520f),
                    )
                    val dragModifier = if (isTv) Modifier else Modifier.pointerInput(source.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                val sourceOrder = currentOrderedTabIds.value
                                val initialIndex = sourceOrder.indexOf(source.id).coerceAtLeast(0)
                                val header = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                    it.key == sourceHeaderKey(source.id)
                                } ?: return@detectDragGesturesAfterLongPress
                                val height = currentCollapsedSourceHeight.value.toFloat()
                                val center = header.offset + height / 2f
                                // Reordering temporarily collapses the selected source. Measuring a
                                // header as if it were the whole expanded group gives wrong slots,
                                // and a thousand-row group cannot be moved with a screen-sized drag.
                                dragStartCenters = sourceOrder.mapIndexed { index, id ->
                                    id to center + (index - initialIndex) * (height + sourceSpacingPx)
                                }.toMap()
                                dragStartOrder = sourceOrder
                                localSourceOrder = sourceOrder
                                draggingTargetIndex = initialIndex
                                draggedCenterY = center
                                draggingSourceId = source.id
                                listState.requestScrollToItem(
                                    index = currentSourceHeaderOffset.value + initialIndex,
                                    scrollOffset = -header.offset,
                                )
                            },
                            onDragCancel = { finishSourceDrag(cancelled = true) },
                            onDragEnd = { finishSourceDrag(cancelled = false) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val sourceId = draggingSourceId
                                    ?: return@detectDragGesturesAfterLongPress
                                draggedCenterY += dragAmount.y
                                val nextTargetIndex = draggedTargetIndex(
                                    startOrder = dragStartOrder,
                                    draggedSourceId = sourceId,
                                    draggedCenterY = draggedCenterY,
                                    currentTargetIndex = draggingTargetIndex,
                                    sourceCenters = dragStartCenters,
                                    hysteresisPx = dragHysteresisPx,
                                )
                                if (nextTargetIndex != draggingTargetIndex) {
                                    localSourceOrder = reorderedSourceIds(
                                        startOrder = dragStartOrder,
                                        draggedSourceId = sourceId,
                                        targetIndex = nextTargetIndex,
                                    )
                                    draggingTargetIndex = nextTargetIndex
                                }
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .then(placementModifier)
                            .graphicsLayer {
                                val header = if (isDragging) {
                                    listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                        it.key == sourceHeaderKey(source.id)
                                    }
                                } else null
                                translationY = if (header != null) {
                                    draggedCenterY - header.offset - currentCollapsedSourceHeight.value / 2f
                                } else 0f
                            }
                            .zIndex(if (isDragging) 3f else 0f)
                            .padding(bottom = if (isExpanded) 0.dp else spacing.md),
                    ) {
                        if (!isExpanded) {
                            YaxcGlassPanel(
                                modifier = Modifier.matchParentSize(),
                                contentPadding = PaddingValues(0.dp),
                                shadowElevation = if (isDragging) 24.dp else 12.dp,
                            ) {}
                        }
                        SourceGroupHeader(
                            source = source,
                            isExpanded = isExpanded,
                            tvFocus = tvFocus,
                            onMoveUp = if (isTv && sourceIndex > 0) ({ moveSource(source.id, -1) }) else null,
                            onMoveDown = if (isTv && sourceIndex < orderedTabs.lastIndex) ({ moveSource(source.id, 1) }) else null,
                            batchPingCompleted = batchPingCompleted,
                            batchPingTotal = batchPingTotal,
                            isBatchPingRunning = activeBatchPingSourceId == source.id,
                            onToggleExpanded = { onAction(MainAction.SelectTab(source.id)) },
                            onRefresh = { onAction(MainAction.RefreshSourceClicked(source.id)) },
                            onPingAll = { onAction(MainAction.PingSourceClicked(source.id)) },
                            onRenameSource = { onAction(MainAction.RequestRenameSource(source.id)) },
                            onDeleteSource = { onAction(MainAction.RequestDeleteSource(source.id)) },
                            dragModifier = dragModifier,
                            modifier = Modifier.padding(
                                start = panelStartPadding,
                                end = panelEndPadding,
                                top = panelTopPadding,
                                bottom = if (isExpanded) 0.dp else panelBottomPadding,
                            ),
                            onHeaderHeight = { headerContentHeightPx = it },
                        )
                    }
                }
                if (isExpanded) {
                    items(
                        items = profiles,
                        key = { "profile:${it.profile.id}" },
                        contentType = { "profile" },
                    ) { profile ->
                        Box(
                            modifier = Modifier
                                .animateItem(placementSpec = null)
                                .onSizeChanged { profileStridePx = it.height }
                                .padding(start = panelStartPadding, end = panelEndPadding, top = 8.dp),
                        ) {
                            ProfileCard(
                                profile = profile,
                                tvFocus = tvFocus,
                                isSelected = profile.profile.id == selectedProfileId,
                                onSelect = { onAction(MainAction.SelectProfile(profile.profile.id)) },
                                onPing = { onAction(MainAction.PingProfileClicked(profile.profile.id)) },
                                onEdit = { onAction(MainAction.EditProfile(profile.profile)) },
                                onDelete = { onAction(MainAction.RequestDeleteProfile(profile.profile)) },
                            )
                        }
                    }
                    if (profiles.isEmpty()) {
                        item(key = "source:${source.id}:empty", contentType = "source_empty") {
                            Text(
                                text = textResource(R.string.mainNoProfilesInSource),
                                style = MaterialTheme.typography.bodyMedium,
                                color = YaxcTheme.extendedColors.textMuted,
                                modifier = Modifier
                                    .onSizeChanged { emptyBodyHeightPx = it.height }
                                    .padding(start = panelStartPadding, end = panelEndPadding, top = 8.dp),
                            )
                        }
                    }
                    item(key = "source:${source.id}:footer", contentType = "source_footer") {
                        Spacer(Modifier.height(panelBottomPadding + spacing.md))
                    }
                }
            }
            if (tabs.isEmpty() && (!liveRoutingAvailable || isTv)) {
                item(key = "empty_sources") {
                    EmptySourcesCard(tvFocus = tvFocus, onAddSource = { onAction(MainAction.NewSourceClicked) })
                    Spacer(Modifier.height(spacing.md))
                }
            }
            if (liveRoutingAvailable && !liveRoutingBeforeSources) liveRoutingEntry()
        }
    }
}

@Composable
private fun LiveRoutingConnectionCard(
    isSelected: Boolean,
    defaultGroupName: String,
    onSelect: () -> Unit,
    onConfigure: () -> Unit,
    tvFocus: MainTvFocus?,
) {
    val accent = if (isSelected) YaxcTheme.extendedColors.success else MaterialTheme.colorScheme.primary
    val shape = MaterialTheme.shapes.large
    val selectModifier = Modifier.testTag("main:live-routing")
        .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
    YaxcGlassPanel(
        modifier = if (tvFocus == null) selectModifier else Modifier,
        contentPadding = YaxcTheme.paddings.regular,
        accentColor = accent,
        accentAlpha = if (isSelected) 0.22f else 0.08f,
        borderColor = if (isSelected) accent.copy(alpha = 0.46f)
            else yaxcSoftStroke(darkAlpha = 0.12f, lightAlpha = 0.92f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.AutoMirrored.Outlined.AltRoute, contentDescription = null, tint = accent)
            Column(
                modifier = Modifier.weight(1f).then(
                    if (tvFocus == null) Modifier else Modifier
                        .yaxcTvFocus(shape)
                        .clip(shape)
                        .then(selectModifier)
                        .padding(6.dp),
                ),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(R.string.liveRouting),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.liveRoutingConnectionLead),
                    style = MaterialTheme.typography.bodySmall,
                    color = YaxcTheme.extendedColors.textMuted,
                )
                Text(
                    text = if (defaultGroupName.isNotBlank()) {
                        stringResource(R.string.liveRoutingDefaultGroupLabel, defaultGroupName)
                    } else stringResource(R.string.liveRoutingMissingGroup),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (defaultGroupName.isNotBlank()) YaxcTheme.extendedColors.textMuted
                        else MaterialTheme.colorScheme.error,
                )
            }
            IconButton(
                onClick = onConfigure,
                modifier = Modifier.testTag("main:live-routing:settings")
                    .then(if (tvFocus == null) Modifier else Modifier.focusProperties { end = tvFocus.connect })
                    .yaxcTvFocus(CircleShape),
            ) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.liveRouting),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun RoutingContent(
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onOpenAppsRouting: () -> Unit,
    onOpenCoreRouting: () -> Unit,
    onOpenLiveRouting: () -> Unit,
) {
    val spacing = YaxcTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.md,
            end = spacing.md,
            top = topPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        routingHomeEntries(onOpenAppsRouting, onOpenCoreRouting, onOpenLiveRouting)
    }
}

@Composable
private fun SettingsContent(
    appVersion: String,
    xrayVersion: String,
    tun2socksVersion: String,
    appUpdateState: AppUpdateUiState,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallAppUpdate: () -> Unit,
    topPadding: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onOpenAssets: () -> Unit,
    onOpenLinks: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDeviceTransfer: () -> Unit,
) {
    val spacing = YaxcTheme.spacing
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.md,
            end = spacing.md,
            top = topPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item(key = "device-transfer") {
            YaxcCard(onClick = onOpenDeviceTransfer) {
                YaxcSettingsRow(
                    title = textResource(R.string.deviceTransferTitle),
                    icon = Icons.Outlined.QrCodeScanner,
                )
            }
        }
        settingsHomeEntries(onOpenAssets, onOpenLinks, onOpenLogs, onOpenSettings, showChevron = true)
        item {
            AppVersionsPanel(
                appVersion = appVersion,
                xrayVersion = xrayVersion,
                tun2socksVersion = tun2socksVersion,
                updateState = appUpdateState,
                onCheckUpdate = onCheckAppUpdate,
                onDownloadUpdate = onDownloadAppUpdate,
                onInstallUpdate = onInstallAppUpdate,
            )
        }
    }
}

@Composable
internal fun ConnectionTopCard(
    isRunning: Boolean,
    isBlocked: Boolean,
    selectedSourceName: String,
    selectedSourceMetadata: SubscriptionMetadata?,
    selectedSourceLastRefreshedAt: Long?,
    selectedProfileName: String,
    pingState: MainPingState,
    collapseProgress: Float,
    onPingCurrent: () -> Unit,
    onOpenConnectionAnalytics: () -> Unit,
    onOpenConnectionInfo: () -> Unit,
    onReconnect: () -> Unit,
    onResizingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var contentHeightPx by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        onDispose { onResizingChanged(false) }
    }
    val analyticsDescription = stringResource(R.string.connectionAnalyticsOpen)
    val subscriptionSummary = subscriptionCardSummary(
        metadata = selectedSourceMetadata,
        lastRefreshedAt = selectedSourceLastRefreshedAt,
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.992f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 720f),
        label = "main_control_bar_scale",
    )
    val shadowElevation = 20.dp * (1f - collapseProgress)

    YaxcGlassPanel(
        modifier = modifier.graphicsLayer {
            alpha = 1f - collapseProgress * 0.38f
            scaleX = pressScale
            scaleY = pressScale
        }.testTag("main:connection-analytics")
            .semantics { contentDescription = analyticsDescription }
            .yaxcClickable(shape = MaterialTheme.shapes.extraLarge, onClick = onOpenConnectionAnalytics),
        shape = MaterialTheme.shapes.extraLarge,
        contentPadding = PaddingValues(16.dp),
        accentColor = if (isBlocked) {
            MaterialTheme.colorScheme.error
        } else if (isRunning) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        },
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isRunning) 0.24f else 0.16f),
        shadowElevation = shadowElevation,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().animateContentSize(
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 520f),
                finishedListener = { _, _ -> onResizingChanged(false) },
            ).onSizeChanged {
                if (contentHeightPx != 0 && contentHeightPx != it.height) onResizingChanged(true)
                contentHeightPx = it.height
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = selectedSourceName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = selectedProfileName.ifBlank { textResource(R.string.mainNoSelectedProfile) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = YaxcTheme.extendedColors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (isBlocked) {
                        Text(
                            text = textResource(R.string.killSwitchBlocked),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("main:kill-switch-blocked"),
                        )
                        TextButton(onClick = onReconnect, modifier = Modifier.yaxcTvFocus(CircleShape)) {
                            Text(textResource(R.string.connectionRetry))
                        }
                    }

                    if (!subscriptionSummary.isNullOrBlank()) {
                        Text(
                            text = subscriptionSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = YaxcTheme.extendedColors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .height(20.dp)
                            .widthIn(min = 44.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        PingStateBadge(pingState = pingState)
                    }
                }

                YaxcActionBubble(
                    icon = Icons.Outlined.Speed,
                    onClick = onPingCurrent,
                    contentDescription = textResource(R.string.mainQuickActionPing),
                    modifier = Modifier.testTag("main:connection-ping"),
                )
                YaxcActionBubble(
                    icon = Icons.Outlined.Info,
                    onClick = onOpenConnectionInfo,
                    contentDescription = textResource(R.string.mainConnectionInfo),
                )
            }
            selectedSourceMetadata?.let { metadata ->
                SubscriptionTraffic(metadata)
                metadata.announce?.takeIf { it.isNotBlank() }?.let { announce ->
                    Text(
                        text = announce,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .testTag("main:subscription-announce"),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SubscriptionTraffic(metadata: SubscriptionMetadata) {
    val usedBytes = metadata.usedBytes
    val totalBytes = metadata.totalBytes
    if (usedBytes == null && totalBytes == null) return

    val usedLabel = usedBytes?.let { formatTrafficGigabytes(it) } ?: textResource(R.string.noValue)
    val limitLabel = when (totalBytes) {
        null -> textResource(R.string.noValue)
        0L -> textResource(R.string.mainSubscriptionUnlimitedSymbol)
        else -> formatTrafficGigabytes(totalBytes)
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.mainSubscriptionUsageShort, usedLabel, limitLabel),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("main:subscription-traffic"),
        )
        if (usedBytes != null && totalBytes != null && totalBytes > 0L) {
            LinearProgressIndicator(
                progress = { (usedBytes.toDouble() / totalBytes).coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().height(6.dp).testTag("main:subscription-traffic-progress"),
                color = if (usedBytes >= totalBytes) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun formatTrafficGigabytes(bytes: Long): String {
    val locale = Locale.getDefault()
    val value = remember(bytes, locale) {
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 2
        }.format(bytes / 1_073_741_824.0)
    }
    return stringResource(R.string.mainSubscriptionGigabytes, value)
}

@Composable
internal fun subscriptionCardSummary(
    metadata: SubscriptionMetadata?,
    lastRefreshedAt: Long?,
): String? {
    if (metadata == null && lastRefreshedAt == null) return null
    val parts = buildList {
        metadata?.let { value ->
            formatDaysLeftShort(value.expireAtEpochSeconds)?.let(::add)
            value.updateIntervalMinutes?.let { interval ->
                add(formatAutoUpdateShort(interval))
            }
        }
        add(formatLastRefreshShort(lastRefreshedAt))
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
}


@Composable
private fun formatDaysLeftShort(expireAtEpochSeconds: Long?): String? {
    val expireAt = expireAtEpochSeconds?.takeIf { it > 0L } ?: return null
    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    if (expireAt <= now.epochSecond) {
        return stringResource(R.string.mainSubscriptionExpired)
    }
    val expireDate = Instant.ofEpochSecond(expireAt).atZone(zone).toLocalDate()
    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(zone), expireDate)
    return when {
        daysLeft <= 0L -> stringResource(R.string.mainSubscriptionToday)
        else -> stringResource(R.string.mainSubscriptionDaysShort, daysLeft)
    }
}

@Composable
private fun formatAutoUpdateShort(minutes: Int): String {
    return if (minutes % 60 == 0) {
        stringResource(R.string.mainSubscriptionAutoUpdateHoursShort, minutes / 60)
    } else {
        stringResource(R.string.mainSubscriptionAutoUpdateShort, minutes)
    }
}

@Composable
private fun formatLastRefreshShort(lastRefreshedAt: Long?): String {
    val label = lastRefreshedAt
        ?.let { Instant.ofEpochMilli(it) }
        ?.atZone(ZoneId.systemDefault())
        ?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        ?: textResource(R.string.noValue)
    return stringResource(R.string.mainSubscriptionLastRefreshShort, label)
}


@Composable
internal fun FloatingConnectButton(
    isRunning: Boolean,
    isBlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    iconSize: Dp = 26.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 640f),
        label = "floating_connect_scale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isBlocked) {
            MaterialTheme.colorScheme.errorContainer
        } else if (isRunning) {
            lerp(
                mainFloatingContainerColor(),
                YaxcTheme.extendedColors.success,
                if (yaxcIsLightTheme()) 0.26f else 0.22f,
            ).copy(alpha = if (yaxcIsLightTheme()) 0.98f else 0.96f)
        } else {
            mainFloatingContainerColor()
        },
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
        label = "floating_connect_color",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isBlocked) {
            MaterialTheme.colorScheme.error
        } else if (isRunning) {
            YaxcTheme.extendedColors.success.copy(alpha = if (yaxcIsLightTheme()) 0.50f else 0.42f)
        } else {
            mainFloatingBorderColor()
        },
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
        label = "floating_connect_border",
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isBlocked -> MaterialTheme.colorScheme.error
            isRunning -> YaxcTheme.extendedColors.success
            else -> yaxcSoftOnSurface(darkAlpha = 0.94f, lightAlpha = 0.90f)
        },
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
        label = "floating_connect_icon",
    )

    Box(
        modifier = modifier
            .shadow(16.dp, CircleShape, clip = false)
            .scale(scale),
    ) {
        MainFloatingSurface(
            modifier = Modifier
                .size(size)
                .yaxcTvFocus(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
            shape = CircleShape,
            contentPadding = YaxcTheme.paddings.none,
            containerColor = containerColor,
            borderColor = borderColor,
            shadowElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.PowerSettingsNew,
                    contentDescription = if (isRunning) textResource(R.string.vpnStop) else textResource(R.string.vpnStart),
                    tint = iconTint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
private fun MainLiquidTabBar(
    selectedTab: MainRootTab,
    onSelectTab: (MainRootTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = when (selectedTab) {
        MainRootTab.Connect -> 0
        MainRootTab.Routing -> 1
        MainRootTab.Settings -> 2
    }
    val gap = 8.dp

    MainFloatingSurface(
        modifier = modifier.fillMaxWidth(MAIN_FLOATING_BAR_WIDTH_FRACTION),
        shape = YaxcTheme.shapes.pill,
        contentPadding = YaxcTheme.paddings.dense,
        shadowElevation = 14.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(0.dp),
        ) {
            val tabWidth = (maxWidth - gap * 2) / 3
            val animatedOffset by animateDpAsState(
                targetValue = (tabWidth + gap) * selectedIndex,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                label = "main_tab_indicator_offset",
            )

            Box(
                modifier = Modifier
                    .width(tabWidth)
                    .padding(vertical = 0.dp)
                    .offset(x = animatedOffset),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f),
                    shape = YaxcTheme.shapes.pill,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                ) {}
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                MainBottomTabItem(
                    icon = Icons.Outlined.ToggleOn,
                    label = textResource(R.string.rootTabConnect),
                    selected = selectedTab == MainRootTab.Connect,
                    onClick = { onSelectTab(MainRootTab.Connect) },
                    modifier = Modifier.weight(1f),
                )
                MainBottomTabItem(
                    icon = Icons.AutoMirrored.Outlined.AltRoute,
                    label = textResource(R.string.rootTabRouting),
                    selected = selectedTab == MainRootTab.Routing,
                    onClick = { onSelectTab(MainRootTab.Routing) },
                    modifier = Modifier.weight(1f),
                )
                MainBottomTabItem(
                    icon = Icons.Outlined.Settings,
                    label = textResource(R.string.rootTabSettings),
                    selected = selectedTab == MainRootTab.Settings,
                    onClick = { onSelectTab(MainRootTab.Settings) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MainTopChrome(
    showAddActions: Boolean,
    onNewProfile: () -> Unit,
    onNewSource: () -> Unit,
    onScanQr: () -> Unit,
    onImportClipboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        MainBrandPill()

        Spacer(modifier = Modifier.weight(1f))

        if (showAddActions) {
            MainAddActionButton(
                isTv = false,
                showDeviceTransfer = false,
                onAction = { action ->
                    when (action) {
                        MainAction.NewProfileClicked -> onNewProfile()
                        MainAction.NewSourceClicked -> onNewSource()
                        MainAction.ScanQrCodeClicked -> onScanQr()
                        MainAction.ImportFromClipboardClicked -> onImportClipboard()
                        else -> Unit
                    }
                },
            )
        }
    }
}

@Composable
internal fun MainAddActionButton(
    isTv: Boolean,
    showDeviceTransfer: Boolean,
    onAction: (MainAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = textResource(R.string.mainAddActions)
    Box {
        var actionsExpanded by remember { mutableStateOf(false) }

        MainFloatingSurface(
            modifier = modifier.yaxcClickable(
                shape = YaxcTheme.shapes.pill,
                onClick = { actionsExpanded = true },
            ),
            shape = YaxcTheme.shapes.pill,
            contentPadding = YaxcTheme.paddings.none,
        ) {
            if (isTv) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 46.dp)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            } else {
                Box(
                    modifier = Modifier.size(MAIN_TOP_CONTROL_HEIGHT),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        MainActionMenu(label, isTv, actionsExpanded, onDismiss = { actionsExpanded = false }) {
            buildList {
                if (showDeviceTransfer) {
                    add(mainMenuAction(R.string.deviceTransferTitle) { onAction(MainAction.OpenDeviceTransferClicked) })
                }
                add(mainMenuAction(R.string.newProfile) { onAction(MainAction.NewProfileClicked) })
                add(mainMenuAction(R.string.newSource) { onAction(MainAction.NewSourceClicked) })
                if (!isTv) add(mainMenuAction(R.string.scanQrCode) { onAction(MainAction.ScanQrCodeClicked) })
                add(mainMenuAction(R.string.fromClipboard) { onAction(MainAction.ImportFromClipboardClicked) })
            }
        }
    }
}

@Composable
internal fun MainBrandPill(modifier: Modifier = Modifier) {
    MainFloatingSurface(
        modifier = modifier,
        shape = YaxcTheme.shapes.pill,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.height(MAIN_TOP_CONTROL_HEIGHT - 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.size(18.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_brand_x_stroke),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                )
                Image(
                    painter = painterResource(R.drawable.ic_brand_x_accent),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.tertiary),
                )
            }
            Text(
                text = textResource(R.string.appName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun MainBottomConnectRow(
    visible: Boolean,
    isRunning: Boolean,
    isBlocked: Boolean,
    selectedSourceName: String,
    selectedProfileName: String,
    pingState: MainPingState,
    onToggleVpn: () -> Unit,
    onPingCurrent: () -> Unit,
    onPingAll: () -> Unit,
    onRefreshSource: () -> Unit,
    modifier: Modifier = Modifier,
    connectButtonModifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)) +
            scaleIn(initialScale = 0.82f, animationSpec = tween(220)) +
            slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(180)) +
            scaleOut(targetScale = 0.82f, animationSpec = tween(180)) +
            slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(180)),
        modifier = modifier.fillMaxWidth(MAIN_FLOATING_BAR_WIDTH_FRACTION),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniControlBar(
                selectedSourceName = selectedSourceName,
                selectedProfileName = if (isBlocked) textResource(R.string.killSwitchBlocked) else selectedProfileName,
                pingState = pingState,
                onPingCurrent = onPingCurrent,
                onPingAll = onPingAll,
                onRefreshSource = onRefreshSource,
                modifier = Modifier.weight(1f),
            )

            FloatingConnectButton(
                isRunning = isRunning,
                isBlocked = isBlocked,
                onClick = onToggleVpn,
                modifier = connectButtonModifier,
            )
        }
    }
}

@Composable
private fun MiniControlBar(
    selectedSourceName: String,
    selectedProfileName: String,
    pingState: MainPingState,
    onPingCurrent: () -> Unit,
    onPingAll: () -> Unit,
    onRefreshSource: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var actionsExpanded by remember { mutableStateOf(false) }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
        label = "mini_control_bar_scale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (pressed) {
            mainFloatingContainerColor(pressed = true)
        } else {
            mainFloatingContainerColor()
        },
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 560f),
        label = "mini_control_bar_color",
    )

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onPingCurrent,
                    onLongClick = { actionsExpanded = true },
                ),
            shape = YaxcTheme.shapes.pill,
            color = containerColor,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, mainFloatingBorderColor()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = selectedSourceName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = selectedProfileName.ifBlank { textResource(R.string.mainNoSelectedProfile) },
                            style = MaterialTheme.typography.bodySmall,
                            color = YaxcTheme.extendedColors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier.widthIn(min = 40.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            PingStateBadge(pingState = pingState)
                        }
                    }
                }
            }
        }

        YaxcLiquidDropdownMenu(
            expanded = actionsExpanded,
            onDismissRequest = { actionsExpanded = false },
        ) {
            YaxcLiquidDropdownMenuItem(
                text = textResource(R.string.mainBatchPingAction),
                onClick = {
                    actionsExpanded = false
                    onPingAll()
                },
            )
            YaxcLiquidDropdownMenuItem(
                text = textResource(R.string.updateSource),
                onClick = {
                    actionsExpanded = false
                    onRefreshSource()
                },
            )
        }
    }
}

@Composable
private fun MainBottomTabItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 700f),
        label = "main_tab_scale",
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        color = Color.Transparent,
        shape = YaxcTheme.shapes.pill,
        border = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    yaxcSoftOnSurface(darkAlpha = 0.68f, lightAlpha = 0.66f)
                },
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    yaxcSoftOnSurface(darkAlpha = 0.68f, lightAlpha = 0.66f)
                },
            )
        }
    }
}

@Composable
internal fun MainFloatingSurface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentPadding: PaddingValues? = null,
    containerColor: Color = mainFloatingContainerColor(),
    borderColor: Color = mainFloatingBorderColor(),
    shadowElevation: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolvedShape = shape ?: YaxcTheme.shapes.pill
    val resolvedContentPadding = contentPadding ?: YaxcTheme.paddings.regular
    Surface(
        modifier = modifier,
        shape = resolvedShape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = shadowElevation,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(
            modifier = Modifier.padding(resolvedContentPadding),
            content = content,
        )
    }
}

@Composable
@ReadOnlyComposable
internal fun mainFloatingContainerColor(pressed: Boolean = false): Color {
    val scheme = MaterialTheme.colorScheme
    val isLight = yaxcIsLightTheme()
    val base = if (isLight) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh
    val accent = if (isLight) scheme.primaryContainer else scheme.primaryContainer.copy(alpha = 0.86f)
    val blend = when {
        isLight && pressed -> 0.28f
        isLight -> 0.20f
        pressed -> 0.22f
        else -> 0.14f
    }
    val alpha = if (isLight) 0.98f else 0.96f
    return lerp(base, accent, blend).copy(alpha = alpha)
}

@Composable
@ReadOnlyComposable
internal fun mainFloatingBorderColor(): Color {
    val scheme = MaterialTheme.colorScheme
    val base = YaxcTheme.extendedColors.cardBorder
    val accent = scheme.primary.copy(alpha = if (yaxcIsLightTheme()) 0.34f else 0.28f)
    return lerp(base, accent, if (yaxcIsLightTheme()) 0.5f else 0.36f)
}


@Composable
private fun SourceGroupHeader(
    source: Link,
    isExpanded: Boolean,
    tvFocus: MainTvFocus?,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    isBatchPingRunning: Boolean,
    batchPingCompleted: Int,
    batchPingTotal: Int,
    onToggleExpanded: () -> Unit,
    onRefresh: () -> Unit,
    onPingAll: () -> Unit,
    onRenameSource: () -> Unit,
    onDeleteSource: () -> Unit,
    onHeaderHeight: (Int) -> Unit,
    dragModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    var actionsExpanded by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.large
    val selection = Modifier.testTag("source:${source.id}").yaxcClickable(shape = shape, onClick = onToggleExpanded)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (tvFocus == null) selection else Modifier)
            .onSizeChanged { onHeaderHeight(it.height) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .then(if (tvFocus == null) {
                    dragModifier.testTag("source:${source.id}:drag")
                } else {
                    Modifier.semantics { selected = isExpanded }
                        .then(selection)
                        .heightIn(min = 54.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tvFocus != null) {
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Outlined.ExpandMore
                    } else {
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight
                    },
                    contentDescription = null,
                    tint = if (isExpanded) MaterialTheme.colorScheme.primary else YaxcTheme.extendedColors.textMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = source.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (isBatchPingRunning) {
            Text(
                text = "$batchPingCompleted/$batchPingTotal",
                style = MaterialTheme.typography.labelSmall,
                color = YaxcTheme.extendedColors.textMuted,
                maxLines = 1,
            )
        }
        if (tvFocus == null) {
            YaxcActionBubble(
                icon = Icons.Outlined.WifiTethering,
                onClick = onPingAll,
                contentDescription = textResource(R.string.mainBatchPingAction),
                loading = isBatchPingRunning,
            )
            YaxcActionBubble(
                icon = Icons.Outlined.Refresh,
                onClick = onRefresh,
                contentDescription = textResource(R.string.refreshLinks),
            )
        }
        Box {
            val menuTag = Modifier.testTag("source:${source.id}:menu")
            val title = textResource(R.string.mainSourceActions)
            YaxcActionBubble(
                icon = Icons.Outlined.MoreVert,
                onClick = { actionsExpanded = true },
                contentDescription = title,
                emphasizePress = true,
                containerSize = if (tvFocus != null) 44.dp else 40.dp,
                iconSize = if (tvFocus != null) 20.dp else 18.dp,
                modifier = menuTag.then(
                    if (tvFocus == null) Modifier else Modifier.focusProperties { end = tvFocus.connect },
                ),
            )
            MainActionMenu(title, tvFocus != null, actionsExpanded, onDismiss = { actionsExpanded = false }) {
                buildList {
                    if (tvFocus != null) {
                        add(mainMenuAction(R.string.mainBatchPingAction, onPingAll))
                        add(mainMenuAction(R.string.refreshLinks, onRefresh))
                        if (onMoveUp != null) add(mainMenuAction(R.string.mainMoveSourceUp, onMoveUp))
                        if (onMoveDown != null) add(mainMenuAction(R.string.mainMoveSourceDown, onMoveDown))
                    }
                    add(mainMenuAction(R.string.renameSource, onRenameSource))
                    add(mainMenuAction(R.string.deleteSource, onDeleteSource))
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: MainProfileItem,
    tvFocus: MainTvFocus?,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPing: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = LocalYaxcFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.988f else 1f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 760f),
        label = "profile_card_scale",
    )
    val accentColor by animateColorAsState(
        targetValue = if (isSelected) {
            YaxcTheme.extendedColors.success
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
        label = "profile_card_accent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            YaxcTheme.extendedColors.success.copy(alpha = 0.46f)
        } else {
            yaxcSoftStroke(darkAlpha = 0.12f, lightAlpha = 0.92f)
        },
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
        label = "profile_card_border",
    )
    val accentAlpha by animateFloatAsState(
        targetValue = if (isSelected) 0.22f else 0.08f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
        label = "profile_card_accent_alpha",
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (isSelected) 20.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
        label = "profile_card_shadow",
    )

    val shape = MaterialTheme.shapes.large
    val selection = Modifier.testTag("profile:${profile.profile.id}")
        .semantics { selected = isSelected }
        .scale(pressScale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onSelect,
        )
    YaxcGlassPanel(
        modifier = if (tvFocus == null) selection else Modifier,
        shape = MaterialTheme.shapes.large,
        contentPadding = YaxcTheme.paddings.regular,
        accentColor = accentColor,
        accentAlpha = accentAlpha,
        borderColor = borderColor,
        shadowElevation = shadowElevation,
    ) {
        var actionsExpanded by remember { mutableStateOf(false) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f).then(
                    if (tvFocus == null) Modifier else Modifier
                        .yaxcTvFocus(shape).then(selection).heightIn(min = 56.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (tvFocus != null) {
                    Icon(
                        imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) YaxcTheme.extendedColors.success else YaxcTheme.extendedColors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = profile.profile.name,
                        style = if (tvFocus != null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = profile.summary,
                        style = if (tvFocus != null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            PingStateBadge(
                pingState = profile.pingState,
                modifier = Modifier.padding(start = 4.dp, end = 2.dp),
            )

            Box {
                val menuTag = Modifier.testTag("profile:${profile.profile.id}:menu")
                val title = textResource(R.string.mainProfileActions)
                YaxcActionBubble(
                    icon = Icons.Outlined.MoreVert,
                    onClick = { actionsExpanded = true },
                    contentDescription = title,
                    emphasizePress = true,
                    containerSize = if (tvFocus != null) 44.dp else 34.dp,
                    iconSize = if (tvFocus != null) 20.dp else 16.dp,
                    modifier = menuTag.then(
                        if (tvFocus == null) Modifier else Modifier.focusProperties { end = tvFocus.connect },
                    ),
                )
                MainActionMenu(title, tvFocus != null, actionsExpanded, onDismiss = { actionsExpanded = false }) {
                    listOf(
                        mainMenuAction(R.string.mainPingProfileAction, onPing),
                        mainMenuAction(R.string.editProfile, onEdit),
                        mainMenuAction(R.string.copyProfileJson) {
                            copyProfileJson(context, profile.profile.config, feedback)
                        },
                        mainMenuAction(R.string.copyProfileDeepLink) {
                            copyProfileDeepLink(context, scope, profile.profile.config, feedback)
                        },
                        mainMenuAction(R.string.deleteProfile, onDelete),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PingStateBadge(
    pingState: MainPingState,
    modifier: Modifier = Modifier,
) {
    when (pingState) {
        MainPingState.Idle -> {
            Text(
                text = textResource(R.string.noValue),
                style = MaterialTheme.typography.bodySmall,
                color = YaxcTheme.extendedColors.textMuted,
                modifier = modifier,
            )
        }

        MainPingState.Loading -> {
            CircularProgressIndicator(
                modifier = modifier.size(14.dp),
                strokeWidth = 2.dp,
            )
        }

        is MainPingState.Success -> {
            Text(
                text = pingState.label,
                style = MaterialTheme.typography.bodySmall,
                color = YaxcTheme.extendedColors.success,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = modifier,
            )
        }

        is MainPingState.Error -> {
            Text(
                text = pingState.label,
                style = MaterialTheme.typography.bodySmall,
                color = YaxcTheme.extendedColors.danger,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun EmptySourcesCard(tvFocus: MainTvFocus?, onAddSource: () -> Unit) {
    YaxcGlassPanel {
        Text(
            text = textResource(R.string.mainNoSources),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = textResource(R.string.mainNoSourcesHint),
            style = MaterialTheme.typography.bodyMedium,
            color = YaxcTheme.extendedColors.textMuted,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (tvFocus != null) {
            TextButton(
                onClick = onAddSource,
                modifier = Modifier.focusProperties { start = tvFocus.connect }.yaxcTvFocus(CircleShape),
            ) { Text(textResource(R.string.newSource)) }
        }
    }
}

private fun copyProfileJson(
    context: Context,
    config: String,
    feedback: YaxcFeedbackState,
) {
    val clipboardManager = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboardManager.setPrimaryClip(
        ClipData.newPlainText("profile-json", config),
    )
    feedback.show(context.getString(R.string.profileJsonCopied), FeedbackKind.Success)
}

private fun copyProfileDeepLink(
    context: Context,
    scope: CoroutineScope,
    config: String,
    feedback: YaxcFeedbackState,
) {
    scope.launch {
        val shareLink = withContext(Dispatchers.Default) {
            XrayCore.share(config).trim()
        }
        if (shareLink.isBlank()) {
            feedback.show(context.getString(R.string.profileDeepLinkUnavailable), FeedbackKind.Error)
            return@launch
        }
        val clipboardManager = context.getSystemService(ClipboardManager::class.java) ?: return@launch
        clipboardManager.setPrimaryClip(
            ClipData.newPlainText("profile-deep-link", shareLink),
        )
        feedback.show(context.getString(R.string.profileDeepLinkCopied), FeedbackKind.Success)
    }
}

@Composable
private fun textResource(id: Int): String = stringResource(id)

@Composable
private fun textResource(id: Int, arg0: Int): String = stringResource(id, arg0)
