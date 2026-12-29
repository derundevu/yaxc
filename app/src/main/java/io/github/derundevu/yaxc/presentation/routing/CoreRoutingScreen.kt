package io.github.derundevu.yaxc.presentation.routing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.editor.JsonEditorState
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.database.Config
import io.github.derundevu.yaxc.helper.CoreRoutingEditorMode
import io.github.derundevu.yaxc.helper.CoreRoutingRule
import io.github.derundevu.yaxc.helper.CoreRoutingTransport
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcActionBubble
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcActionLabel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcJsonEditor
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcIconButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenu
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenuItem
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcMessageDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSwitchRow
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabRow
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTonalTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTvMaterialControl
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun CoreRoutingScreen(
    editorMode: CoreRoutingEditorMode,
    domainStrategy: String,
    rules: List<CoreRoutingRule>,
    unsupportedRuleCount: Int,
    isLoading: Boolean,
    isBusy: Boolean,
    savedRevision: Int,
    editorState: JsonEditorState,
    antifilterEnabled: Boolean,
    antifilterInstalled: Boolean,
    antifilterRouteCount: Int,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onAntifilterEnabledChange: (Boolean) -> Unit,
    onImportFromClipboard: () -> Unit,
    onExportJson: () -> Unit,
    onEditorModeChange: (CoreRoutingEditorMode) -> Unit,
    onDomainStrategyChange: (String) -> Unit,
    onRuleChange: (CoreRoutingRule) -> Unit,
    onAddRule: () -> Unit,
    onMoveRule: (Int, Int) -> Unit,
    onDeleteRule: (String) -> Unit,
    routingMode: Config.Mode,
    onRoutingModeChange: (Config.Mode) -> Unit,
    onImportFromProfile: () -> Unit,
    embedded: Boolean = false,
) {
    val spacing = YaxcTheme.spacing
    val television = isYaxcTv()
    val density = LocalDensity.current
    val navigationBarBottom = WindowInsets.navigationBars.getBottom(density)
    val gestureNavigation = navigationBarBottom <= with(density) { 32.dp.roundToPx() }
    val reservedBottomInset = if (embedded || gestureNavigation) 0.dp else with(density) { navigationBarBottom.toDp() }
    var expandedRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var seenSavedRevision by rememberSaveable { mutableIntStateOf(savedRevision) }
    var previousRulesCount by remember { mutableIntStateOf(rules.size) }
    var actionsExpanded by remember { mutableStateOf(false) }
    var helpVisible by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val tvListState = if (television) listState else null
    val scope = rememberCoroutineScope()
    val dragHysteresisPx = with(density) { 16.dp.toPx() }
    val itemSpacingPx = with(density) { spacing.md.toPx() }
    val reorder = remember(listState, dragHysteresisPx, itemSpacingPx) {
        RoutingReorderState(listState, scope, dragHysteresisPx, itemSpacingPx)
    }
    val ruleKeys = remember(rules) { rules.map { it.id } }
    val orderedRules = remember(rules, reorder.previewOrder) { reorder.ordered(rules) { it.id } }

    LaunchedEffect(savedRevision) {
        if (savedRevision != seenSavedRevision && editorMode == CoreRoutingEditorMode.Visual) expandedRuleId = null
        seenSavedRevision = savedRevision
    }

    LaunchedEffect(rules.size) {
        if (rules.size > previousRulesCount && rules.isNotEmpty()) {
            expandedRuleId = rules.last().id
        } else if (expandedRuleId != null && rules.none { it.id == expandedRuleId }) {
            expandedRuleId = null
        }
        previousRulesCount = rules.size
    }

    reorder.synchronize(listOf(ruleKeys), !isLoading && !isBusy && editorMode == CoreRoutingEditorMode.Visual)

    RoutingEditorFrame(
        embedded = embedded,
        title = textResource(R.string.coreRouting),
        onBack = onBack,
        actions = {
            if (!television) {
                YaxcIconButton(onClick = { helpVisible = true }) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = textResource(R.string.coreRoutingHelp),
                    )
                }
                if (embedded) {
                    TextButton(onClick = onSave, enabled = !isLoading && !isBusy) {
                        YaxcActionLabel(Icons.Outlined.Done, textResource(R.string.save))
                    }
                }
                Box {
                    YaxcIconButton(
                        onClick = { actionsExpanded = true },
                        modifier = Modifier.testTag("core-routing:actions"),
                        enabled = !isLoading && !isBusy,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = null,
                        )
                    }
                    YaxcLiquidDropdownMenu(
                        expanded = actionsExpanded,
                        onDismissRequest = { actionsExpanded = false },
                    ) {
                        if (!embedded) {
                            YaxcLiquidDropdownMenuItem(
                                text = textResource(R.string.save),
                                leadingIcon = Icons.Outlined.Done,
                                onClick = {
                                    actionsExpanded = false
                                    onSave()
                                },
                            )
                        }
                        YaxcLiquidDropdownMenuItem(
                            text = textResource(R.string.coreImportTitle),
                            leadingIcon = Icons.Outlined.Download,
                            onClick = {
                                actionsExpanded = false
                                onImportFromProfile()
                            },
                        )
                        YaxcLiquidDropdownMenuItem(
                            text = textResource(R.string.routingImportFromClipboard),
                            leadingIcon = Icons.Outlined.ContentPaste,
                            onClick = {
                                actionsExpanded = false
                                onImportFromClipboard()
                            },
                        )
                        YaxcLiquidDropdownMenuItem(
                            text = textResource(R.string.routingExportJson),
                            leadingIcon = Icons.Outlined.ContentCopy,
                            onClick = {
                                actionsExpanded = false
                                onExportJson()
                            },
                        )
                    }
                }
            }
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
        if (((!embedded && television) || (embedded && maxWidth >= 680.dp)) && editorMode == CoreRoutingEditorMode.Visual) {
            val rulesFocus = if (television) remember { FocusRequester() } else null
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = if (television) 360.dp else 296.dp)
                        .weight(0.42f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .then(if (television) Modifier.focusGroup().focusRestorer() else Modifier)
                        .padding(vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    RoutingModeSection(
                        routingMode = routingMode,
                        onRoutingModeChange = onRoutingModeChange,
                        enabled = !isLoading && !isBusy,
                    )
                    CoreRoutingModeTabs(
                        editorMode = editorMode,
                        enabled = !isLoading && !isBusy,
                        onEditorModeChange = onEditorModeChange,
                    )
                    if (television || editorMode == CoreRoutingEditorMode.Visual) {
                        DomainStrategySection(
                            domainStrategy = domainStrategy,
                            onDomainStrategyChange = onDomainStrategyChange,
                            enabled = !isLoading && !isBusy,
                        )
                        if (unsupportedRuleCount > 0) {
                            UnsupportedRulesNote(unsupportedRuleCount)
                        }
                        AntifilterSection(
                            enabled = antifilterEnabled,
                            installed = antifilterInstalled,
                            routeCount = antifilterRouteCount,
                            onEnabledChange = onAntifilterEnabledChange,
                        )
                        AddRuleControl(
                            enabled = !isLoading && !isBusy,
                            onAddRule = onAddRule,
                            modifier = if (rulesFocus == null) Modifier else Modifier.focusProperties { right = rulesFocus },
                        )
                    }
                    if (television) {
                        Button(
                            onClick = onSave,
                            enabled = !isLoading && !isBusy,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .yaxcTvFocus(CircleShape),
                        ) {
                            Text(text = textResource(R.string.save))
                        }
                        OutlinedButton(
                            onClick = onImportFromProfile,
                            enabled = !isLoading && !isBusy,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .yaxcTvFocus(MaterialTheme.shapes.medium),
                        ) {
                            Text(text = textResource(R.string.coreImportTitle))
                        }
                        OutlinedButton(
                            onClick = onImportFromClipboard,
                            enabled = !isLoading && !isBusy,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .yaxcTvFocus(MaterialTheme.shapes.medium),
                        ) {
                            Text(text = textResource(R.string.routingImportFromClipboard))
                        }
                        OutlinedButton(
                            onClick = onExportJson,
                            enabled = !isLoading && !isBusy,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .yaxcTvFocus(MaterialTheme.shapes.medium),
                        ) {
                            Text(text = textResource(R.string.routingExportJson))
                        }
                        TextButton(
                            onClick = { helpVisible = true },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().yaxcTvFocus(MaterialTheme.shapes.medium),
                        ) {
                            Text(text = textResource(R.string.coreRoutingHelp))
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .then(if (rulesFocus == null) Modifier else Modifier
                            .focusRequester(rulesFocus).focusGroup().focusRestorer())
                        .padding(vertical = spacing.sm),
                ) {
                    if (editorMode == CoreRoutingEditorMode.Json) {
                        if (isLoading) {
                            LoadingCard(label = textResource(R.string.loadingConfig))
                        } else {
                            YaxcJsonEditor(
                                state = editorState,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        CoreRulesList(
                            listState = listState,
                            rules = rules,
                            orderedRules = orderedRules,
                            expandedRuleId = expandedRuleId,
                            television = television,
                            isLoading = isLoading,
                            isBusy = isBusy,
                            reorder = reorder,
                            ruleKeys = ruleKeys,
                            bottomInset = reservedBottomInset,
                            onToggleExpanded = { ruleId ->
                                expandedRuleId = if (expandedRuleId == ruleId) null else ruleId
                            },
                            onRuleChange = onRuleChange,
                            onMoveRule = onMoveRule,
                            onDeleteRule = onDeleteRule,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        } else {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
                    .padding(top = spacing.sm, bottom = spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                RoutingModeSection(
                    routingMode = routingMode,
                    onRoutingModeChange = onRoutingModeChange,
                    enabled = !isLoading && !isBusy,
                )
                CoreRoutingModeTabs(
                    editorMode = editorMode,
                    enabled = !isLoading && !isBusy,
                    onEditorModeChange = onEditorModeChange,
                )
            }
            if (editorMode == CoreRoutingEditorMode.Json) {
                if (isLoading) {
                    LoadingCard(label = textResource(R.string.loadingConfig))
                } else {
                    YaxcJsonEditor(
                        state = editorState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            } else {
                CoreRulesList(
                    listState = listState,
                    rules = rules,
                    orderedRules = orderedRules,
                    expandedRuleId = expandedRuleId,
                    television = television,
                    isLoading = isLoading,
                    isBusy = isBusy,
                    reorder = reorder,
                    ruleKeys = ruleKeys,
                    bottomInset = reservedBottomInset,
                    onToggleExpanded = { ruleId ->
                        expandedRuleId = if (expandedRuleId == ruleId) null else ruleId
                    },
                    onRuleChange = onRuleChange,
                    onMoveRule = onMoveRule,
                    onDeleteRule = onDeleteRule,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = spacing.md),
                    header = {

            item {
                YaxcTabRow(
                    options = domainStrategyOptions.map { strategy ->
                        YaxcTabOption(
                            value = strategy,
                            label = textResource(strategy.titleRes()),
                        )
                    },
                    selected = domainStrategy,
                    onSelect = onDomainStrategyChange,
                    enabled = !isLoading && !isBusy,
                )
            }

            if (unsupportedRuleCount > 0) {
                item {
                    YaxcCard {
                        Text(
                            text = textResource(R.string.coreRoutingUnsupportedRules, unsupportedRuleCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = YaxcTheme.extendedColors.textMuted,
                        )
                    }
                }
            }

            item {
                YaxcCard(contentPadding = PaddingValues(0.dp)) {
                    YaxcSwitchRow(
                        title = textResource(R.string.routingAntifilterTitle),
                        subtitle = if (antifilterInstalled) {
                            textResource(R.string.routingAntifilterEnabledLead, antifilterRouteCount)
                        } else {
                            textResource(R.string.routingAntifilterMissingLead)
                        },
                        checked = antifilterEnabled,
                        onCheckedChange = onAntifilterEnabledChange,
                        icon = Icons.Outlined.Public,
                        shape = if (television) MaterialTheme.shapes.extraLarge else RectangleShape,
                        contentPadding = YaxcTheme.paddings.card,
                    )
                }
            }

            item {
                YaxcTvMaterialControl {
                    FilledTonalButton(
                        onClick = onAddRule,
                        enabled = !isLoading && !isBusy,
                        modifier = Modifier.widthIn(min = 160.dp).yaxcTvFocus(ButtonDefaults.filledTonalShape),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                        )
                        Text(
                            text = textResource(R.string.routingAddRule),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

                    },
                )
            }
        }
        }
        }

        if (helpVisible) {
            YaxcMessageDialog(
                title = textResource(R.string.coreRouting),
                message = textResource(R.string.coreRoutingModesHelp),
                confirmLabel = textResource(R.string.ok),
                onConfirm = { helpVisible = false },
                onDismiss = { helpVisible = false },
            )
        }
    }
}

@Composable
private fun CoreRoutingModeTabs(
    editorMode: CoreRoutingEditorMode,
    enabled: Boolean,
    onEditorModeChange: (CoreRoutingEditorMode) -> Unit,
) {
    YaxcTabRow(
        options = CoreRoutingEditorMode.entries.map { mode ->
            YaxcTabOption(
                value = mode,
                label = when (mode) {
                    CoreRoutingEditorMode.Visual -> textResource(R.string.routingModeVisual)
                    CoreRoutingEditorMode.Json -> textResource(R.string.routingModeJson)
                },
            )
        },
        selected = editorMode,
        onSelect = onEditorModeChange,
        enabled = enabled,
    )
}

@Composable
private fun RoutingModeSection(
    routingMode: Config.Mode,
    onRoutingModeChange: (Config.Mode) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = YaxcTheme.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        YaxcTabRow(
            options = Config.Mode.entries.map { mode ->
                YaxcTabOption(
                    value = mode,
                    label = textResource(
                        when (mode) {
                            Config.Mode.Disable -> R.string.coreModeProfile
                            Config.Mode.Replace -> R.string.coreModeReplace
                            Config.Mode.Merge -> R.string.coreModeCombine
                        }
                    ),
                    testTag = "core-routing:mode:${mode.name}",
                )
            },
            selected = routingMode,
            onSelect = onRoutingModeChange,
            enabled = enabled,
        )
        Text(
            text = textResource(
                when (routingMode) {
                    Config.Mode.Disable -> R.string.coreModeProfileLead
                    Config.Mode.Replace -> R.string.coreModeReplaceLead
                    Config.Mode.Merge -> R.string.coreModeCombineLead
                }
            ),
            modifier = Modifier.padding(horizontal = spacing.xs),
            style = MaterialTheme.typography.bodySmall,
            color = YaxcTheme.extendedColors.textMuted,
        )
    }
}

@Composable
private fun DomainStrategySection(
    domainStrategy: String,
    onDomainStrategyChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    YaxcTabRow(
        modifier = modifier,
        options = domainStrategyOptions.map { strategy ->
            YaxcTabOption(
                value = strategy,
                label = textResource(strategy.titleRes()),
            )
        },
        selected = domainStrategy,
        onSelect = onDomainStrategyChange,
        enabled = enabled,
    )
}

@Composable
private fun UnsupportedRulesNote(count: Int) {
    YaxcCard {
        Text(
            text = textResource(R.string.coreRoutingUnsupportedRules, count),
            style = MaterialTheme.typography.bodyMedium,
            color = YaxcTheme.extendedColors.textMuted,
        )
    }
}

@Composable
private fun AntifilterSection(
    enabled: Boolean,
    installed: Boolean,
    routeCount: Int,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    YaxcCard(modifier = modifier, contentPadding = PaddingValues(0.dp)) {
        YaxcSwitchRow(
            title = textResource(R.string.routingAntifilterTitle),
            subtitle = if (installed) {
                textResource(R.string.routingAntifilterEnabledLead, routeCount)
            } else {
                textResource(R.string.routingAntifilterMissingLead)
            },
            checked = enabled,
            onCheckedChange = onEnabledChange,
            icon = Icons.Outlined.Public,
            shape = if (isYaxcTv()) MaterialTheme.shapes.extraLarge else RectangleShape,
            contentPadding = YaxcTheme.paddings.card,
        )
    }
}

@Composable
private fun AddRuleControl(
    enabled: Boolean,
    onAddRule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    YaxcTvMaterialControl {
        FilledTonalButton(
            onClick = onAddRule,
            enabled = enabled,
            modifier = modifier.widthIn(min = 160.dp).yaxcTvFocus(ButtonDefaults.filledTonalShape),
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
            )
            Text(
                text = textResource(R.string.routingAddRule),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun CoreRulesList(
    listState: LazyListState,
    rules: List<CoreRoutingRule>,
    orderedRules: List<CoreRoutingRule>,
    expandedRuleId: String?,
    television: Boolean,
    isLoading: Boolean,
    isBusy: Boolean,
    reorder: RoutingReorderState,
    ruleKeys: List<String>,
    bottomInset: Dp,
    onToggleExpanded: (String) -> Unit,
    onRuleChange: (CoreRoutingRule) -> Unit,
    onMoveRule: (Int, Int) -> Unit,
    onDeleteRule: (String) -> Unit,
    modifier: Modifier = Modifier,
    header: (LazyListScope.() -> Unit)? = null,
) {
    val spacing = YaxcTheme.spacing
    LazyColumn(
        state = listState,
        modifier = modifier.testTag("core-routing:content"),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
        contentPadding = PaddingValues(
            top = spacing.sm,
            bottom = spacing.xl + bottomInset,
        ),
    ) {
        header?.invoke(this)
        when {
            isLoading -> item {
                LoadingCard(label = textResource(R.string.loadingConfig))
            }

            rules.isEmpty() -> item {
                EmptyStateCard(
                    icon = Icons.Outlined.Route,
                    text = textResource(R.string.coreRoutingNoRules),
                )
            }

            else -> itemsIndexed(
                items = orderedRules,
                key = { _, item -> item.id },
            ) { _, rule ->
                val modelIndex = rules.indexOfFirst { it.id == rule.id }
                CoreRoutingRuleCard(
                    rule = rule,
                    isExpanded = expandedRuleId == rule.id,
                    dragging = reorder.isDragging,
                    reorderActive = reorder.activeKey != null,
                    onToggleExpanded = { onToggleExpanded(rule.id) },
                    onRuleChange = onRuleChange,
                    onToggleEnabled = { isEnabled ->
                        onRuleChange(rule.copy(enabled = isEnabled))
                    },
                    enabled = !isLoading && !isBusy,
                    index = modelIndex,
                    total = rules.size,
                    onMove = { to ->
                        moveRoutingItem(if (television) listState else null, rule.id, to - modelIndex) {
                            onMoveRule(modelIndex, to)
                        }
                    },
                    dragModifier = reorder.headerModifier(rule.id, ruleKeys, !isLoading && !isBusy, onMove = onMoveRule),
                    modifier = routingReorderItemModifier(reorder, rule.id)
                        .fillMaxWidth()
                        .testTag("core-routing:rule:${rule.id}"),
                    onDelete = { onDeleteRule(rule.id) },
                )
            }
        }
    }
}

@Composable
private fun CoreRoutingRuleCard(
    rule: CoreRoutingRule,
    isExpanded: Boolean,
    dragging: Boolean,
    reorderActive: Boolean,
    onToggleExpanded: () -> Unit,
    onRuleChange: (CoreRoutingRule) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    enabled: Boolean,
    index: Int,
    total: Int,
    onMove: (Int) -> Unit,
    dragModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    onDelete: () -> Unit,
) {
    val expandRotation by animateFloatAsState(
        targetValue = if (isExpanded && !dragging) 180f else 0f,
        animationSpec = tween(durationMillis = 240),
        label = "routing_rule_expand_rotation",
    )
    val television = isYaxcTv()
    val ruleName = rule.name.ifBlank { textResource(R.string.routingRuleName) }
    val moveUp = textResource(R.string.liveRoutingMoveUp, ruleName)
    val moveDown = textResource(R.string.liveRoutingMoveDown, ruleName)
    val headerTag = "core-routing:rule-header:${rule.id}"
    val expansionLabel = if (television) {
        textResource(if (isExpanded) R.string.liveRoutingCollapse else R.string.liveRoutingExpand)
    } else null
    val canReorder = enabled && !reorderActive
    val headerShape = MaterialTheme.shapes.medium
    val expandHeader = Modifier
        .yaxcTvFocus(headerShape)
        .clip(headerShape)
        .clickable(onClickLabel = expansionLabel, onClick = onToggleExpanded)
        .then(if (television) Modifier.padding(horizontal = 8.dp, vertical = 6.dp) else Modifier)
        .semantics {
            customActions = if (canReorder) buildList {
                if (index > 0) add(CustomAccessibilityAction(moveUp) { onMove(index - 1); true })
                if (index in 0 until total - 1) add(CustomAccessibilityAction(moveDown) { onMove(index + 1); true })
            } else emptyList()
        }

    YaxcCard(
        modifier = modifier.then(
            if (reorderActive) Modifier else Modifier.animateContentSize(
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 520f),
            ),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (television) Modifier else Modifier.testTag(headerTag))
                    .then(dragModifier)
                    .then(if (television) Modifier else expandHeader),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f)
                        .then(if (television) Modifier.testTag(headerTag).then(expandHeader) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = ruleName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = buildRuleSummary(rule),
                            style = MaterialTheme.typography.bodySmall,
                            color = YaxcTheme.extendedColors.textMuted,
                            maxLines = 1,
                        )
                    }
                    if (television) {
                        Icon(
                            Icons.Outlined.UnfoldMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.graphicsLayer { rotationZ = expandRotation },
                        )
                    }
                }
                if (television) {
                    RoutingMoveButtons(index, total, canReorder, moveUp, moveDown, onMove)
                }
                if (television) {
                    Box(
                        modifier = Modifier.yaxcTvFocus(CircleShape)
                            .clip(CircleShape)
                            .toggleable(
                                value = rule.enabled,
                                role = Role.Switch,
                                onValueChange = onToggleEnabled,
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Switch(checked = rule.enabled, onCheckedChange = null)
                    }
                } else {
                    Switch(checked = rule.enabled, onCheckedChange = onToggleEnabled)
                }
                if (!television) {
                    IconButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UnfoldMore,
                            contentDescription = null,
                            tint = YaxcTheme.extendedColors.textMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = expandRotation },
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = textResource(R.string.liveRoutingDeleteRule),
                            tint = YaxcTheme.extendedColors.danger,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    YaxcActionBubble(
                        icon = Icons.Outlined.DeleteOutline,
                        onClick = onDelete,
                        contentDescription = textResource(R.string.liveRoutingDeleteRule),
                    )
                }
            }

            if (!dragging) AnimatedVisibility(
                visible = isExpanded,
                enter = if (reorderActive) EnterTransition.None else expandVertically(
                    animationSpec = tween(durationMillis = 260),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = tween(durationMillis = 180, delayMillis = 40)),
                exit = if (reorderActive) ExitTransition.None else shrinkVertically(
                    animationSpec = tween(durationMillis = 220),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(animationSpec = tween(durationMillis = 120)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    YaxcTonalTextField(
                        value = rule.name,
                        onValueChange = { onRuleChange(rule.copy(name = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = textResource(R.string.routingRuleName)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )

                    Text(
                        text = textResource(R.string.routingRuleDomains),
                        style = MaterialTheme.typography.labelLarge,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    YaxcTonalTextField(
                        value = rule.domainsText,
                        onValueChange = { onRuleChange(rule.copy(domainsText = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = textResource(R.string.routingRuleDomains)) },
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )
                    FieldHint(text = textResource(R.string.routingRuleDomainsHint))

                    Text(
                        text = textResource(R.string.routingRuleIpValues),
                        style = MaterialTheme.typography.labelLarge,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    YaxcTonalTextField(
                        value = rule.ipsText,
                        onValueChange = { onRuleChange(rule.copy(ipsText = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = textResource(R.string.routingRuleIpValues)) },
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )
                    FieldHint(text = textResource(R.string.routingRuleIpHint))

                    YaxcTonalTextField(
                        value = rule.portsText,
                        onValueChange = { onRuleChange(rule.copy(portsText = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = textResource(R.string.routingRulePorts)) },
                        minLines = 1,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )
                    FieldHint(text = textResource(R.string.routingRulePortsHint))

                    YaxcTonalTextField(
                        value = rule.sourcePortsText,
                        onValueChange = { onRuleChange(rule.copy(sourcePortsText = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = textResource(R.string.routingRuleSourcePorts)) },
                        minLines = 1,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )
                    FieldHint(text = textResource(R.string.routingRuleSourcePortsHint))

                    YaxcTonalTextField(
                        value = rule.protocolsText,
                        onValueChange = { onRuleChange(rule.copy(protocolsText = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = textResource(R.string.routingRuleProtocols)) },
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )
                    FieldHint(text = textResource(R.string.routingRuleProtocolsHint))

                    Text(
                        text = textResource(R.string.routingRuleNetwork),
                        style = MaterialTheme.typography.labelLarge,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    YaxcTabRow(
                        options = CoreRoutingTransport.entries.map { transport ->
                            YaxcTabOption(
                                value = transport,
                                label = textResource(transport.titleRes()),
                            )
                        },
                        selected = rule.network,
                        onSelect = { onRuleChange(rule.copy(network = it)) },
                        enabled = enabled,
                        nested = true,
                    )

                    Text(
                        text = textResource(R.string.routingOutboundTag),
                        style = MaterialTheme.typography.labelLarge,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    YaxcTabRow(
                        options = outboundTagOptions.map { outboundTag ->
                            YaxcTabOption(
                                value = outboundTag,
                                label = textResource(outboundTag.titleRes()),
                            )
                        },
                        selected = rule.outboundTag,
                        onSelect = { onRuleChange(rule.copy(outboundTag = it)) },
                        enabled = enabled,
                        nested = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldHint(
    text: String,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = YaxcTheme.extendedColors.textMuted,
    )
}

@Composable
private fun LoadingCard(
    label: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = YaxcTheme.extendedColors.textMuted,
        )
    }
}

@Composable
private fun EmptyStateCard(
    icon: ImageVector,
    text: String,
) {
    YaxcCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private val domainStrategyOptions = listOf("IPIfNonMatch", "AsIs", "IPOnDemand")
private val outboundTagOptions = listOf("proxy", "direct", "block", "dns-out")

@Composable
private fun buildRuleSummary(rule: CoreRoutingRule): String {
    val matchers = buildList {
        if (rule.domainsText.isNotBlank()) add(textResource(R.string.routingMatchTypeDomain))
        if (rule.ipsText.isNotBlank()) add(textResource(R.string.routingMatchTypeIp))
        if (rule.portsText.isNotBlank()) add(textResource(R.string.routingMatchTypePort))
        if (rule.sourcePortsText.isNotBlank()) add(textResource(R.string.routingMatchTypeSourcePort))
        if (rule.protocolsText.isNotBlank()) add(textResource(R.string.routingMatchTypeProtocol))
    }.joinToString(" + ").ifBlank { textResource(R.string.noValue) }
    val status = textResource(
        if (rule.enabled) R.string.routingRuleStatusOn else R.string.routingRuleStatusOff
    )
    val transport = textResource(rule.network.titleRes())
    val outboundTag = textResource(rule.outboundTag.titleRes())
    return textResource(
        R.string.routingRuleSummary,
        matchers,
        transport,
        outboundTag,
        status,
    )
}

@Composable
private fun textResource(id: Int, vararg args: Any): String {
    return androidx.compose.ui.res.stringResource(id, *args)
}

private fun String.titleRes(): Int {
    return when (this) {
        "IPIfNonMatch" -> R.string.routingDomainStrategyIpIfNonMatch
        "AsIs" -> R.string.routingDomainStrategyAsIs
        "IPOnDemand" -> R.string.routingDomainStrategyIpOnDemand
        "proxy" -> R.string.routingOutboundProxy
        "direct" -> R.string.routingOutboundDirect
        "block" -> R.string.routingOutboundBlock
        "dns-out" -> R.string.routingOutboundDnsOut
        else -> R.string.noValue
    }
}

private fun CoreRoutingTransport.titleRes(): Int {
    return when (this) {
        CoreRoutingTransport.Any -> R.string.routingTransportAny
        CoreRoutingTransport.Tcp -> R.string.routingTransportTcp
        CoreRoutingTransport.Udp -> R.string.routingTransportUdp
    }
}
