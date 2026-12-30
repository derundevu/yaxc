package io.github.derundevu.yaxc.presentation.connectionanalytics

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogConfirmButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenu
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSearchField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSheetSection
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSheetSectionShape
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTonalTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcNavigationBarBottomPadding
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcBottomSheetContainerColor
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcClickable
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
import io.github.derundevu.yaxc.repository.ConnectionCaptureStatus
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionAnalyticsScreen(
    state: ConnectionAnalyticsState,
    onBack: () -> Unit,
    onQuery: (ConnectionAnalyticsQuery) -> Unit,
    onCaptureEnabled: (Boolean) -> Unit,
    onPersistence: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
) {
    val query = state.query
    val scopeKey = query.scopeKey
    val television = isYaxcTv()
    val context = LocalContext.current
    val iconCache = remember(context.applicationContext) { ConnectionIconCache(context) }
    val positions = rememberSaveable(saver = AnalyticsListPositions.Saver) { AnalyticsListPositions() }
    val focusManager = LocalFocusManager.current
    val slideOffset = with(LocalDensity.current) { 20.dp.roundToPx() } *
        if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    var filtersOpen by rememberSaveable(scopeKey) { mutableStateOf(false) }
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var capturedDetail by remember { mutableStateOf<ConnectionFlow?>(null) }
    val detail = detailId?.let { id ->
        state.flows.firstOrNull { it.record.id == id } ?: capturedDetail?.takeIf { it.record.id == id }
    }
    val changeQuery: (ConnectionAnalyticsQuery) -> Unit = {
        if (scopeKey != it.scopeKey) focusManager.clearFocus()
        onQuery(it)
    }
    val showFilters = {
        focusManager.clearFocus()
        filtersOpen = true
    }
    val showFlow: (ConnectionFlow) -> Unit = {
        capturedDetail = it
        detailId = it.record.id
    }
    val closeDetail = {
        detailId = null
        capturedDetail = null
    }
    val back = {
        when {
            detailId != null -> closeDetail()
            filtersOpen -> filtersOpen = false
            query.selection != null -> changeQuery(query.copy(selection = null))
            else -> onBack()
        }
    }
    BackHandler { back() }
    YaxcScaffold(
        modifier = Modifier.testTag("analytics:screen"),
        topBar = {
            YaxcTopAppBar(
                title = query.selection?.let { identityTitle(it) } ?: stringResource(R.string.connectionAnalyticsTitle),
                titleMaxLines = 1,
                onBack = back,
                backLabel = stringResource(R.string.ca_back),
                backModifier = Modifier.testTag("analytics:back"),
                actions = {
                    OutlinedButton(
                        onClick = { historyOpen = true },
                        modifier = Modifier
                            .padding(end = YaxcTheme.spacing.md)
                            .testTag("analytics:history")
                            .yaxcTvFocus(CircleShape),
                        border = analyticsControlBorder(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    ) {
                        Text(stringResource(R.string.ca_history))
                    }
                },
            )
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val wide = !television && maxWidth >= 720.dp
            if (wide) {
                val workspaceWidth = minOf(maxWidth, 1200.dp)
                val groupWidth = (workspaceWidth * 0.39f).coerceIn(320.dp, 440.dp)
                Row(
                    modifier = Modifier.width(workspaceWidth).fillMaxHeight().testTag("analytics:workspace"),
                    horizontalArrangement = Arrangement.spacedBy(YaxcTheme.spacing.sm),
                ) {
                    AnalyticsList(
                        state = state,
                        listState = positions.rememberPosition(query.grouping.rootScopeKey),
                        iconCache = iconCache,
                        onQuery = changeQuery,
                        onShowFilters = showFilters,
                        onShowFlow = showFlow,
                        modifier = Modifier.width(groupWidth),
                        isRoot = true,
                    )
                    if (query.selection == null) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            YaxcCard(
                                modifier = Modifier.fillMaxWidth().padding(
                                    start = YaxcTheme.spacing.md,
                                    end = YaxcTheme.spacing.md,
                                    top = YaxcTheme.spacing.sm,
                                ).testTag("analytics:select-group"),
                            ) {
                                Text(
                                    stringResource(R.string.ca_select_group),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = YaxcTheme.extendedColors.textMuted,
                                )
                            }
                        }
                    } else {
                        AnalyticsList(
                            state = state,
                            listState = positions.rememberPosition(scopeKey),
                            iconCache = iconCache,
                            onQuery = changeQuery,
                            onShowFilters = showFilters,
                            onShowFlow = showFlow,
                            selectedFlowId = detailId,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = state,
                    contentKey = { it.query.scopeKey },
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    transitionSpec = {
                        val enteringDetails = targetState.query.selection != null
                        if (enteringDetails == (initialState.query.selection != null)) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val offset = if (enteringDetails) slideOffset else -slideOffset
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { offset }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -offset })
                        }.using(null)
                    },
                    label = "connection analytics scope",
                ) { page ->
                    val pageKey = page.query.scopeKey
                    val active = pageKey == scopeKey
                    AnalyticsList(
                        state = page,
                        listState = positions.rememberPosition(pageKey),
                        iconCache = iconCache,
                        onQuery = { if (active) changeQuery(it) },
                        onShowFilters = { if (active) showFilters() },
                        onShowFlow = { if (active) showFlow(it) },
                        selectedFlowId = detailId,
                        active = active,
                    )
                }
            }
            if (detail != null) FlowDetail(detail, wide, closeDetail)
        }
    }
    if (filtersOpen && query.selection != null) {
        DetailFilters(state, onQuery) { filtersOpen = false }
    }
    if (historyOpen) HistoryDialog(state, onCaptureEnabled, onPersistence, onClearHistory) { historyOpen = false }
}

private val ConnectionGrouping.rootScopeKey: String get() = "$name:root"

private val ConnectionAnalyticsQuery.scopeKey: String
    get() = selection?.let { "${grouping.name}:${it.key}" } ?: grouping.rootScopeKey

// Only composed lists retain live state; inactive scopes keep their saved scroll anchors.
private class AnalyticsListPositions(private val anchors: MutableMap<String, IntArray> = mutableMapOf()) {
    private class Position(val state: LazyListState, var users: Int = 0)
    private val active = mutableMapOf<String, Position>()

    @Composable
    fun rememberPosition(scopeKey: String): LazyListState {
        val position = remember(this, scopeKey) {
            active[scopeKey] ?: Position(
                anchors[scopeKey]?.let { LazyListState(it[0], it[1]) } ?: LazyListState(),
            )
        }
        DisposableEffect(this, scopeKey, position) {
            active[scopeKey] = position
            position.users++
            onDispose {
                if (--position.users == 0) {
                    active.remove(scopeKey)
                    anchors[scopeKey] = position.state.anchor()
                }
            }
        }
        return position.state
    }

    companion object {
        val Saver = mapSaver<AnalyticsListPositions>(
            save = { positions ->
                positions.anchors.toMutableMap().apply {
                    positions.active.forEach { (key, position) -> put(key, position.state.anchor()) }
                }
            },
            restore = { saved -> AnalyticsListPositions(saved.mapValuesTo(mutableMapOf()) { it.value as IntArray }) },
        )

        private fun LazyListState.anchor(): IntArray = intArrayOf(firstVisibleItemIndex, firstVisibleItemScrollOffset)
    }
}

@Composable
private fun AnalyticsList(
    state: ConnectionAnalyticsState,
    listState: LazyListState,
    iconCache: ConnectionIconCache,
    onQuery: (ConnectionAnalyticsQuery) -> Unit,
    onShowFilters: () -> Unit,
    onShowFlow: (ConnectionFlow) -> Unit,
    modifier: Modifier = Modifier,
    selectedFlowId: String? = null,
    isRoot: Boolean = state.query.selection == null,
    active: Boolean = true,
) {
    val query = state.query
    val masterWithSelection = isRoot && query.selection != null
    val summaries = if (isRoot) state.overview.summaries else emptyList()
    val flows = if (isRoot) emptyList() else state.flows
    val spacing = YaxcTheme.spacing
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().then(
            if (active) Modifier.testTag(if (masterWithSelection) "analytics:groups" else "analytics:list")
            else Modifier.clearAndSetSemantics { hideFromAccessibility() },
        ),
        userScrollEnabled = active,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        contentPadding = PaddingValues(
            start = spacing.md,
            end = spacing.md,
            top = spacing.sm,
            bottom = spacing.xl + yaxcNavigationBarBottomPadding(),
        ),
    ) {
        item(key = "controls", contentType = "controls") {
            YaxcCard(
                contentPadding = YaxcTheme.paddings.section,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    if (isRoot) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            ConnectionGrouping.entries.forEach { group ->
                                AnalyticsFilterChip(
                                    selected = query.grouping == group,
                                    onClick = { if (group != query.grouping) onQuery(query.copy(grouping = group, selection = null)) },
                                    label = {
                                        Text(
                                            stringResource(
                                                if (group == ConnectionGrouping.App) {
                                                    R.string.connectionAnalyticsByApp
                                                } else {
                                                    R.string.connectionAnalyticsByConfig
                                                },
                                            ),
                                        )
                                    },
                                    modifier = Modifier.testTag("analytics:group:${group.name}"),
                                )
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            YaxcSearchField(
                                value = query.search,
                                onValueChange = { onQuery(query.copy(search = it)) },
                                placeholder = stringResource(R.string.ca_search),
                                modifier = Modifier.weight(1f).testTag("analytics:search"),
                            )
                            FilterButton(query, onShowFilters)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        ConnectionFilter.entries.forEach { filter ->
                            AnalyticsFilterChip(
                                selected = (if (isRoot) query.rootFilter else query.filter) == filter,
                                onClick = {
                                    onQuery(
                                        if (isRoot) query.copy(rootFilter = filter)
                                        else query.copy(filter = filter),
                                    )
                                },
                                label = { Text(stringResource(filterLabel(filter))) },
                                modifier = Modifier.testTag(
                                    if (masterWithSelection) "analytics:root-filter:${filter.name}" else "analytics:filter:${filter.name}",
                                ),
                            )
                        }
                    }
                    YaxcDivider(modifier = Modifier.padding(vertical = spacing.xs))
                    Totals(if (isRoot) state.overview.totals else state.totals)
                    if (isRoot) {
                        Text(
                            stringResource(
                                when (state.status) {
                                    ConnectionCaptureStatus.Running -> R.string.ca_running
                                    ConnectionCaptureStatus.Stopped -> R.string.ca_stopped
                                    ConnectionCaptureStatus.Disabled -> R.string.ca_disabled
                                    ConnectionCaptureStatus.Unsupported -> R.string.connectionAnalyticsUnsupported
                                    ConnectionCaptureStatus.Error -> R.string.connectionAnalyticsError
                                },
                            ),
                            modifier = Modifier.testTag("analytics:status"),
                            style = MaterialTheme.typography.bodySmall,
                            color = YaxcTheme.extendedColors.textMuted,
                        )
                    }
                    if (state.counters.nativeRejected > 0 || state.counters.historyRejected > 0 || state.error != null) {
                        Text(
                            stringResource(R.string.ca_incomplete),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        stringResource(R.string.ca_retained),
                        style = MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                }
            }
        }
        if (summaries.isEmpty() && flows.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                YaxcCard {
                    Text(
                        stringResource(
                            if (state.captureEnabled) {
                                R.string.connectionAnalyticsEmpty
                            } else {
                                R.string.ca_disabled_empty
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = YaxcTheme.extendedColors.textMuted,
                        modifier = Modifier.testTag("analytics:empty"),
                    )
                }
            }
        }
        items(summaries, key = { it.key }, contentType = { "summary" }) { summary ->
            val selected = query.selection?.key == summary.identity.key
            SummaryRow(summary, iconCache, selected.takeIf { masterWithSelection }) {
                if (!selected) {
                    onQuery(
                        ConnectionAnalyticsQuery(
                            grouping = query.grouping,
                            rootFilter = query.rootFilter,
                            selection = summary.identity,
                            filter = query.rootFilter,
                        ),
                    )
                }
            }
        }
        items(flows, key = { it.key }, contentType = { "flow" }) { flow ->
            FlowRow(flow, query.grouping, iconCache, flow.record.id == selectedFlowId) { onShowFlow(flow) }
        }
    }
}

@Composable
private fun analyticsControlBorder() = BorderStroke(
    1.dp,
    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
)

@Composable
private fun AnalyticsFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surface,
            labelColor = colors.onSurface,
            selectedContainerColor = colors.primary,
            selectedLabelColor = colors.onPrimary,
        ),
        border = if (selected) null else analyticsControlBorder(),
    )
}

private fun ConnectionAnalyticsQuery.advancedFilterCount(): Int =
    (if (oppositeKey != null) 1 else 0) +
        (if (protocol != ConnectionProtocol.All) 1 else 0) +
        (if (route != ConnectionRoute.All) 1 else 0) +
        (if (terminal != ConnectionTerminal.All) 1 else 0) +
        (if (period != ConnectionPeriod.All) 1 else 0)

@Composable
private fun FilterButton(query: ConnectionAnalyticsQuery, onClick: () -> Unit) {
    val count = query.advancedFilterCount()
    val description = if (count == 0) {
        stringResource(R.string.ca_filters)
    } else {
        stringResource(R.string.ca_filters_count, count)
    }
    val colors = MaterialTheme.colorScheme
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.testTag("analytics:filters").yaxcTvFocus(CircleShape),
        colors = IconButtonDefaults.outlinedIconButtonColors(
            containerColor = if (count > 0) colors.primary else colors.surface,
            contentColor = if (count > 0) colors.onPrimary else colors.onSurface,
        ),
        border = if (count > 0) null else analyticsControlBorder(),
    ) {
        BadgedBox(
            badge = {
                if (count > 0) {
                    Badge(
                        modifier = Modifier.clearAndSetSemantics {},
                        containerColor = colors.onPrimary,
                        contentColor = colors.primary,
                    ) { Text(count.toString()) }
                }
            },
        ) {
            Icon(
                Icons.Outlined.FilterList,
                contentDescription = description,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailFilters(state: ConnectionAnalyticsState, onQuery: (ConnectionAnalyticsQuery) -> Unit, onDismiss: () -> Unit) {
    val query = state.query
    val spacing = YaxcTheme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = yaxcBottomSheetContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("analytics:filters-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ca_filters),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.testTag("analytics:filters-done"),
                ) { Text(stringResource(R.string.ca_done)) }
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                val oppositeByKey = remember(state.oppositeIdentities) { state.oppositeIdentities.associateBy { it.key } }
                val oppositeKeys = remember(oppositeByKey) { listOf<String?>(null) + oppositeByKey.keys }
                val opposite = oppositeByKey[query.oppositeKey]
                Choice(
                    stringResource(if (query.grouping == ConnectionGrouping.App) R.string.ca_config else R.string.ca_app),
                    opposite?.let { identityTitle(it) } ?: stringResource(
                        if (query.oppositeKey == null) R.string.connectionAnalyticsAll else R.string.ca_unavailable_identity,
                    ),
                    oppositeKeys,
                    "opposite",
                    { key -> oppositeByKey[key]?.let { identityTitle(it) } ?: stringResource(R.string.connectionAnalyticsAll) },
                    { onQuery(query.copy(oppositeKey = it)) },
                )
                Choice(
                    stringResource(R.string.ca_protocol),
                    protocolTitle(query.protocol),
                    ConnectionProtocol.entries,
                    "protocol",
                    { protocolTitle(it) },
                    { onQuery(query.copy(protocol = it)) },
                )
                Choice(
                    stringResource(R.string.ca_route),
                    routeTitle(query.route),
                    ConnectionRoute.entries,
                    "route",
                    { routeTitle(it) },
                    { onQuery(query.copy(route = it)) },
                )
                Choice(
                    stringResource(R.string.ca_terminal),
                    terminalTitle(query.terminal),
                    ConnectionTerminal.entries,
                    "terminal",
                    { terminalTitle(it) },
                    { onQuery(query.copy(terminal = it)) },
                )
                Choice(
                    stringResource(R.string.ca_period),
                    periodTitle(query.period),
                    ConnectionPeriod.entries,
                    "period",
                    { periodTitle(it) },
                    { onQuery(query.copy(period = it)) },
                )
                TextButton(
                    onClick = {
                        onQuery(
                            query.copy(
                                oppositeKey = null,
                                protocol = ConnectionProtocol.All,
                                route = ConnectionRoute.All,
                                terminal = ConnectionTerminal.All,
                                period = ConnectionPeriod.All,
                            ),
                        )
                    },
                    enabled = query.advancedFilterCount() > 0,
                    modifier = Modifier.testTag("analytics:reset").align(Alignment.End),
                ) { Text(stringResource(R.string.ca_reset)) }
                YaxcDivider()
                Choice(
                    stringResource(R.string.ca_sort),
                    sortTitle(query.sort),
                    ConnectionSort.entries,
                    "sort",
                    { sortTitle(it) },
                    { onQuery(query.copy(sort = it)) },
                )
            }
        }
    }
}

@Composable
private fun <T> Choice(
    label: String,
    value: String,
    options: List<T>,
    tag: String,
    title: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        YaxcSheetSection(
            modifier = Modifier
                .yaxcClickable(shape = YaxcSheetSectionShape) { open = true }
                .semantics(mergeDescendants = true) {}
                .testTag("analytics:choice:$tag"),
            contentPadding = YaxcTheme.paddings.card,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = YaxcTheme.extendedColors.textMuted)
                    Text(
                        value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = YaxcTheme.extendedColors.textMuted,
                )
            }
        }
        YaxcLiquidDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(title(option)) },
                    onClick = { open = false; onSelect(option) },
                    modifier = Modifier.testTag("analytics:option:$tag:$index"),
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(summary: ConnectionSummary, cache: ConnectionIconCache, isSelected: Boolean?, onClick: () -> Unit) {
    AnalyticsRecordCard(summary.key, isSelected, onClick) {
        ConnectionAppIcon(summary.identity, cache)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                identityTitle(summary.identity),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val metadata = listOfNotNull(
                summary.identity.detail.takeIf { it.isNotEmpty() },
                if (summary.identity.sharedUid) stringResource(R.string.connectionAnalyticsSharedUid) else null,
            ).joinToString(" · ")
            if (metadata.isNotBlank()) {
                Text(
                    metadata,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                stringResource(
                    R.string.ca_summary,
                    summary.activeCount,
                    summary.totals.count - summary.activeCount,
                    summary.totals.upload,
                    summary.totals.download,
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FlowRow(
    flow: ConnectionFlow,
    grouping: ConnectionGrouping,
    cache: ConnectionIconCache,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val opposite = if (grouping == ConnectionGrouping.App) flow.config else flow.app
    AnalyticsRecordCard(flow.key, isSelected, onClick, minHeight = 52.dp) {
        if (opposite.kind == ConnectionIdentityKind.App) {
            ConnectionAppIcon(opposite, cache, 28.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                flow.endpoint.ifBlank { stringResource(R.string.connectionAnalyticsUnknownDestination) },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${stateTitle(flow.record.state)} · ${flow.record.protocol.uppercase()} · ${identityTitle(opposite)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${flow.started} · ↑ ${flow.upload} · ↓ ${flow.download}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AnalyticsRecordCard(
    key: String,
    isSelected: Boolean?,
    onClick: () -> Unit,
    minHeight: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    YaxcCard(
        modifier = Modifier.testTag(key)
            .then(if (isSelected != null) Modifier.semantics { selected = isSelected } else Modifier),
        onClick = onClick,
        containerColor = if (isSelected == true) lerp(colors.surface, colors.primary, 0.22f) else Color.Unspecified,
        border = if (isSelected == true) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            Icon(
                imageVector = if (isSelected == true) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isSelected == true) colors.primary else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Totals(totals: ConnectionTotals) {
    Text(
        stringResource(R.string.connectionAnalyticsTotals, totals.count, totals.upload, totals.download),
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (!totals.liveBytesExact) {
        Text(
            stringResource(R.string.connectionAnalyticsTotalsIncomplete),
            style = MaterialTheme.typography.bodySmall,
            color = YaxcTheme.extendedColors.textMuted,
        )
    }
}

@Composable
private fun HistoryDialog(
    state: ConnectionAnalyticsState,
    onCaptureEnabled: (Boolean) -> Unit,
    onPersistence: (Boolean) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = YaxcTheme.spacing
    YaxcDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.ca_history),
        confirmButton = {
            YaxcDialogConfirmButton(
                text = stringResource(R.string.ca_done),
                onClick = onDismiss,
                modifier = Modifier.yaxcDialogAction(initialFocus = true),
            )
        },
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).testTag("analytics:history-details"),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            YaxcSheetSection(contentPadding = YaxcTheme.paddings.section) {
                HistorySwitchRow(
                    title = stringResource(R.string.ca_capture),
                    subtitle = stringResource(R.string.ca_capture_hint),
                    checked = state.captureEnabled,
                    onCheckedChange = onCaptureEnabled,
                    modifier = Modifier.testTag("analytics:capture"),
                )
                YaxcDivider(modifier = Modifier.padding(vertical = spacing.xs))
                HistorySwitchRow(
                    title = stringResource(R.string.connectionAnalyticsPersistence),
                    subtitle = stringResource(R.string.connectionAnalyticsPrivacy),
                    checked = state.persistOnDisk,
                    onCheckedChange = onPersistence,
                    modifier = Modifier.testTag("analytics:persistence"),
                )
            }
            YaxcSheetSection(contentPadding = YaxcTheme.paddings.section) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        stringResource(R.string.ca_retention),
                        style = MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    YaxcDivider(modifier = Modifier.padding(vertical = spacing.xs))
                    val counters = state.counters
                    Text(stringResource(R.string.ca_native_evicted, counters.nativeEvicted), style = MaterialTheme.typography.bodySmall)
                    Text(
                        stringResource(R.string.ca_native_uncertainty),
                        style = MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    Text(stringResource(R.string.ca_history_evicted, counters.historyEvicted), style = MaterialTheme.typography.bodySmall)
                    Text(
                        stringResource(R.string.ca_rejected, counters.nativeRejected, counters.historyRejected),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (counters.nativeRejected > 0 || counters.historyRejected > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            YaxcTheme.extendedColors.textMuted
                        },
                    )
                    if (counters.unclassified > 0) {
                        Text(stringResource(R.string.ca_legacy_events, counters.unclassified), style = MaterialTheme.typography.bodySmall)
                    }
                    if (state.error != null) {
                        Text(
                            stringResource(R.string.connectionAnalyticsError),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            YaxcSheetSection(contentPadding = YaxcTheme.paddings.section) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    TextButton(
                        onClick = onClear,
                        enabled = state.hasClosedHistory || state.counters != io.github.derundevu.yaxc.repository.ConnectionHistoryCounters(),
                        modifier = Modifier.testTag("analytics:clear").yaxcDialogAction(),
                    ) { Text(stringResource(R.string.connectionAnalyticsClear)) }
                    Text(
                        stringResource(R.string.ca_clear_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistorySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurface,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
        }
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = YaxcTheme.extendedColors.textMuted,
        )
    }
}

private data class FlowDetailEntry(
    val label: String? = null,
    val value: String,
    val note: String? = null,
    val valueColor: Color? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlowDetail(flow: ConnectionFlow, wide: Boolean, onDismiss: () -> Unit) {
    val record = flow.record
    val spacing = YaxcTheme.spacing
    val locale = LocalConfiguration.current.locales[0]
    val ended = remember(record.endedAt, locale) {
        record.endedAt.takeIf { it > 0 }?.let {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM, locale).format(Date(it))
        }
    }
    val destinations = remember(record.destination, record.destinations) {
        (listOf(record.destination) + record.destinations)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
    }
    val routeValue = routeTitle(
        when (record.route) {
            "proxy" -> ConnectionRoute.Proxy
            "direct" -> ConnectionRoute.Direct
            "block" -> ConnectionRoute.Block
            else -> ConnectionRoute.Unknown
        },
    )
    val identityEntries = listOf(
        FlowDetailEntry(
            label = stringResource(R.string.ca_app),
            value = identityTitle(flow.app),
            note = listOfNotNull(
                flow.app.detail.takeIf { it.isNotBlank() },
                if (flow.app.sharedUid) stringResource(R.string.connectionAnalyticsSharedUid) else null,
            ).joinToString("\n").ifBlank { null },
        ),
        FlowDetailEntry(
            label = stringResource(R.string.ca_config),
            value = identityTitle(flow.config),
            note = flow.config.detail.takeIf { it.isNotBlank() },
        ),
    )
    val routeEntries = buildList {
        add(
            FlowDetailEntry(
                value = destinations.ifBlank { stringResource(R.string.connectionAnalyticsUnknownDestination) },
                note = if (record.destinationsTruncated) {
                    stringResource(R.string.connectionAnalyticsDestinationsTruncated)
                } else {
                    null
                },
            ),
        )
        record.domain.takeIf { it.isNotBlank() }?.let { domain ->
            add(FlowDetailEntry(value = stringResource(R.string.connectionAnalyticsDomain, domain)))
        }
        add(FlowDetailEntry(value = stringResource(R.string.connectionAnalyticsRoute, routeValue)))
        record.outboundTag.takeIf { it.isNotBlank() }?.let { tag ->
            add(FlowDetailEntry(value = stringResource(R.string.connectionAnalyticsOutbound, tag)))
        }
        add(
            FlowDetailEntry(
                value = stringResource(R.string.connectionAnalyticsProtocol, record.protocol),
                note = if (record.destinationKind == "association" || record.protocol == "udp") {
                    stringResource(R.string.connectionAnalyticsAssociation)
                } else {
                    null
                },
            ),
        )
    }
    val sessionEntries = buildList {
        add(
            FlowDetailEntry(
                value = stateTitle(record.state),
                valueColor = if (record.state == "error" || record.state == "blocked") {
                    MaterialTheme.colorScheme.error
                } else {
                    null
                },
            ),
        )
        add(FlowDetailEntry(value = stringResource(R.string.connectionAnalyticsStarted, flow.started)))
        ended?.let {
            add(FlowDetailEntry(value = stringResource(R.string.connectionAnalyticsEnded, it)))
        }
        add(
            FlowDetailEntry(
                value = stringResource(R.string.connectionAnalyticsBytes, flow.upload, flow.download),
                note = if (!record.liveBytesExact) stringResource(R.string.connectionAnalyticsDeferred) else null,
            ),
        )
        add(FlowDetailEntry(value = stringResource(R.string.ca_record_id, record.id)))
    }
    val details = listOfNotNull(
        stringResource(R.string.ca_record_id, record.id),
        stringResource(R.string.ca_app) + ": " + identityTitle(flow.app),
        flow.app.detail.takeIf { it.isNotBlank() },
        if (flow.app.sharedUid) stringResource(R.string.connectionAnalyticsSharedUid) else null,
        stringResource(R.string.ca_config) + ": " + identityTitle(flow.config),
        flow.config.detail.takeIf { it.isNotBlank() },
        stringResource(R.string.connectionAnalyticsRoute, routeValue),
        record.outboundTag.takeIf { it.isNotBlank() }?.let { stringResource(R.string.connectionAnalyticsOutbound, it) },
        stringResource(R.string.connectionAnalyticsProtocol, record.protocol),
        if (record.destinationKind == "association" || record.protocol == "udp") stringResource(R.string.connectionAnalyticsAssociation) else null,
        destinations.ifBlank { stringResource(R.string.connectionAnalyticsUnknownDestination) },
        record.domain.takeIf { it.isNotBlank() }?.let { stringResource(R.string.connectionAnalyticsDomain, it) },
        if (record.destinationsTruncated) stringResource(R.string.connectionAnalyticsDestinationsTruncated) else null,
        stateTitle(record.state),
        stringResource(R.string.connectionAnalyticsStarted, flow.started),
        ended?.let { stringResource(R.string.connectionAnalyticsEnded, it) },
        stringResource(R.string.connectionAnalyticsBytes, flow.upload, flow.download),
        if (!record.liveBytesExact) stringResource(R.string.connectionAnalyticsDeferred) else null,
    ).joinToString("\n\n")
    val clipboard = LocalClipboardManager.current
    val copyButton: @Composable () -> Unit = {
        TextButton(
            onClick = { clipboard.setText(AnnotatedString(details)) },
            modifier = Modifier.testTag("analytics:copy"),
        ) { Text(stringResource(R.string.ca_copy)) }
    }
    val scroll = rememberScrollState()
    val content: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier = modifier
                .verticalScroll(scroll)
                .padding(top = spacing.xs, bottom = spacing.xl)
                .semantics(mergeDescendants = true) {}
                .testTag("analytics:detail"),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            FlowDetailCard(entries = identityEntries)
            FlowDetailCard(entries = routeEntries)
            FlowDetailCard(entries = sessionEntries)
        }
    }
    if (wide) {
        YaxcDialog(
            onDismissRequest = onDismiss,
            title = stringResource(R.string.ca_detail),
            modifier = Modifier.testTag("analytics:detail-dialog"),
            dismissButton = copyButton,
            confirmButton = {
                YaxcDialogConfirmButton(
                    text = stringResource(R.string.ca_done),
                    onClick = onDismiss,
                    modifier = Modifier.testTag("analytics:detail-done"),
                )
            },
        ) {
            content(Modifier.heightIn(max = 460.dp))
        }
        return
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = yaxcBottomSheetContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("analytics:detail-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ca_detail),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                copyButton()
                TextButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.testTag("analytics:detail-done"),
                ) { Text(stringResource(R.string.ca_done)) }
            }
            content(Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun FlowDetailCard(entries: List<FlowDetailEntry>) {
    YaxcSheetSection(contentPadding = YaxcTheme.paddings.section) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) {
                YaxcDivider()
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = YaxcTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                entry.label?.let { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                }
                SelectionContainer {
                    Text(
                        entry.value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = entry.valueColor ?: MaterialTheme.colorScheme.onSurface,
                    )
                }
                entry.note?.let { note ->
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun identityTitle(identity: ConnectionIdentity): String = identity.title ?: stringResource(
    if (identity.kind == ConnectionIdentityKind.App) {
        R.string.connectionAnalyticsUnknownApp
    } else {
        R.string.connectionAnalyticsUnknownConfig
    },
)

private fun filterLabel(filter: ConnectionFilter): Int = when (filter) {
    ConnectionFilter.Active -> R.string.connectionAnalyticsActive
    ConnectionFilter.Closed -> R.string.connectionAnalyticsClosed
    ConnectionFilter.All -> R.string.connectionAnalyticsAll
}

@Composable
private fun stateTitle(state: String): String = stringResource(
    when (state) {
        "active" -> R.string.connectionAnalyticsActive
        "closed" -> R.string.connectionAnalyticsStateClosed
        "error" -> R.string.connectionAnalyticsStateError
        "blocked" -> R.string.connectionAnalyticsStateBlocked
        "interrupted" -> R.string.connectionAnalyticsStateInterrupted
        else -> R.string.connectionAnalyticsStateUnknown
    },
)

@Composable
private fun protocolTitle(value: ConnectionProtocol): String =
    if (value == ConnectionProtocol.All) stringResource(R.string.connectionAnalyticsAll) else value.name.uppercase()

@Composable
private fun routeTitle(value: ConnectionRoute): String = stringResource(
    when (value) {
        ConnectionRoute.All -> R.string.connectionAnalyticsAll
        ConnectionRoute.Proxy -> R.string.connectionAnalyticsProxy
        ConnectionRoute.Direct -> R.string.connectionAnalyticsDirect
        ConnectionRoute.Block -> R.string.connectionAnalyticsBlock
        ConnectionRoute.Unknown -> R.string.connectionAnalyticsUnknownRoute
    },
)

@Composable
private fun terminalTitle(value: ConnectionTerminal): String =
    if (value == ConnectionTerminal.All) stringResource(R.string.connectionAnalyticsAll) else stateTitle(value.name.lowercase())

@Composable
private fun periodTitle(value: ConnectionPeriod): String = stringResource(
    when (value) {
        ConnectionPeriod.All -> R.string.connectionAnalyticsAll
        ConnectionPeriod.FiveMinutes -> R.string.ca_period_five
        ConnectionPeriod.Hour -> R.string.ca_period_hour
        ConnectionPeriod.Day -> R.string.ca_period_day
    },
)

@Composable
private fun sortTitle(value: ConnectionSort): String = stringResource(
    when (value) {
        ConnectionSort.Newest -> R.string.ca_newest
        ConnectionSort.Traffic -> R.string.ca_traffic
        ConnectionSort.Duration -> R.string.ca_duration
    },
)
