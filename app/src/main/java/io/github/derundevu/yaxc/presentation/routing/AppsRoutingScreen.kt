package io.github.derundevu.yaxc.presentation.routing

import android.widget.ImageView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings.AppsRoutingMode
import io.github.derundevu.yaxc.dto.AppList
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcActionLabel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcIconButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcMessageDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSearchField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabRow
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcNavigationBarBottomPadding
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun AppsRoutingScreen(
    apps: List<AppList>,
    isLoading: Boolean,
    selectedPackages: Set<String>,
    appsRoutingMode: AppsRoutingMode,
    onBack: () -> Unit,
    onModeChange: (AppsRoutingMode) -> Unit,
    onTogglePackage: (String) -> Unit,
    onSetPackagesSelected: (packages: Set<String>, selected: Boolean) -> Unit,
    onSave: () -> Unit,
    embedded: Boolean = false,
    isSaving: Boolean = false,
) {
    val spacing = YaxcTheme.spacing
    val television = isYaxcTv()
    var query by rememberSaveable { mutableStateOf("") }
    var routingModeHelpVisible by rememberSaveable { mutableStateOf(false) }
    var showSystemApps by rememberSaveable { mutableStateOf(true) }
    var controlsHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // Keep the row order stable when a remote toggles an app.
    val sortSelection = if (television) remember { selectedPackages } else selectedPackages
    val listState = rememberLazyListState()

    val filteredAppsState = remember(apps, query, showSystemApps) {
        mutableStateOf<List<AppList>?>(null)
    }
    LaunchedEffect(filteredAppsState, sortSelection) {
        filteredAppsState.value = withContext(Dispatchers.Default) {
            val keyword = query.trim()
            val selected = ArrayList<AppList>()
            val unselected = ArrayList<AppList>()
            apps.forEach { app ->
                if ((showSystemApps || !app.isSystem) &&
                    (keyword.isEmpty() || app.appName.contains(keyword, ignoreCase = true) ||
                        app.packageName.contains(keyword, ignoreCase = true))
                ) {
                    if (app.packageName in sortSelection) selected.add(app) else unselected.add(app)
                }
            }
            selected.addAll(unselected)
            selected
        }
    }
    val filteredApps = filteredAppsState.value.orEmpty()
    val isFiltering = filteredAppsState.value == null
    val visiblePackages = remember(filteredApps) {
        filteredApps.mapTo(mutableSetOf()) { it.packageName }
    }
    val selectedVisibleCount = remember(visiblePackages, selectedPackages) {
        visiblePackages.count { it in selectedPackages }
    }

    val selectionEnabled = !isLoading && !isFiltering && visiblePackages.isNotEmpty()
    val controls: @Composable (Modifier) -> Unit = { modifier ->
        AppsRoutingControls(
            modifier = modifier,
            query = query,
            onQueryChange = { query = it },
            mode = appsRoutingMode,
            onModeChange = onModeChange,
            showSystemApps = showSystemApps,
            onShowSystemAppsChange = { showSystemApps = it },
            selectedCount = selectedPackages.size,
            visibleCount = visiblePackages.size,
            selectedVisibleCount = selectedVisibleCount,
            selectionEnabled = selectionEnabled,
            onSelectionChange = { selected ->
                if (selectionEnabled) onSetPackagesSelected(visiblePackages, selected)
            },
        )
    }

    RoutingEditorFrame(
        embedded = embedded,
        title = textResource(R.string.appsRouting),
        subtitle = textResource(R.string.appsRoutingSelectedCount, selectedPackages.size),
        titleMaxLines = 1,
        onBack = onBack,
        actions = {
            if (!television) {
                YaxcIconButton(onClick = { routingModeHelpVisible = true }) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = textResource(R.string.appsRoutingModeHelp),
                        tint = if (embedded) LocalContentColor.current else YaxcTheme.extendedColors.textMuted,
                    )
                }
                if (embedded) {
                    TextButton(onClick = onSave, enabled = !isSaving) {
                        YaxcActionLabel(Icons.Outlined.Done, textResource(R.string.save))
                    }
                } else {
                    YaxcIconButton(onClick = onSave, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.Outlined.Done,
                            contentDescription = textResource(R.string.save),
                        )
                    }
                }
            }
        },
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .then(if (television) Modifier else Modifier.imePadding())
                .padding(horizontal = spacing.md),
        ) {
            if ((!embedded && television) || (embedded && maxWidth >= 640.dp)) {
                Row(
                    modifier = Modifier.fillMaxSize(),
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
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        controls(Modifier.fillMaxWidth())
                        if (television) {
                            Button(
                                onClick = onSave,
                                enabled = !isSaving,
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
                            TextButton(
                                onClick = { routingModeHelpVisible = true },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().yaxcTvFocus(MaterialTheme.shapes.medium),
                            ) {
                                Text(text = textResource(R.string.appsRoutingModeHelp))
                            }
                        }
                    }
                    AppsListBlock(
                        modifier = Modifier.weight(0.58f).fillMaxHeight().padding(top = spacing.sm),
                        listState = listState,
                        filteredApps = filteredApps,
                        isLoading = isLoading,
                        isFiltering = isFiltering,
                        selectedPackages = selectedPackages,
                        onTogglePackage = onTogglePackage,
                    )
                }
            } else {
                val listAreaHeight = (maxHeight - with(density) { controlsHeightPx.toDp() } - spacing.sm - spacing.xs)
                    .coerceAtLeast(96.dp)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    controls(Modifier.fillMaxWidth().onSizeChanged { controlsHeightPx = it.height })
                    AppsListBlock(
                        modifier = Modifier.fillMaxWidth().height(listAreaHeight),
                        listState = listState,
                        filteredApps = filteredApps,
                        isLoading = isLoading,
                        isFiltering = isFiltering,
                        selectedPackages = selectedPackages,
                        onTogglePackage = onTogglePackage,
                    )
                }
            }
        }

        if (routingModeHelpVisible) {
            YaxcMessageDialog(
                title = textResource(R.string.appsRoutingModeHelpTitle),
                message = textResource(R.string.appsRoutingModeHelpBody),
                confirmLabel = textResource(R.string.ok),
                onConfirm = { routingModeHelpVisible = false },
                onDismiss = { routingModeHelpVisible = false },
            )
        }
    }
}

@Composable
private fun AppRoutingRow(
    app: AppList,
    isSelected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val television = isYaxcTv()
    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AndroidView(
                factory = {
                    ImageView(it)
                },
                update = { it.setImageDrawable(app.appIcon) },
                modifier = Modifier.size(44.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = YaxcTheme.extendedColors.textMuted,
                )
            }

            Checkbox(
                checked = isSelected,
                onCheckedChange = if (television) null else { _ -> onClick() },
            )
        }
    }

    if (television) {
        val shape = MaterialTheme.shapes.large
        YaxcCard(
            modifier = Modifier.yaxcTvFocus(shape).clip(shape).toggleable(
                value = isSelected,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            rowContent()
        }
    } else {
        val radius = 22.dp
        val shape = when {
            isFirst && isLast -> RoundedCornerShape(radius)
            isFirst -> RoundedCornerShape(topStart = radius, topEnd = radius)
            isLast -> RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
            else -> RectangleShape
        }
        val baseColor = if (yaxcIsLightTheme()) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = baseColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            else androidx.compose.ui.graphics.Color.Transparent,
                        )
                        .clickable(onClick = onClick)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    rowContent()
                }
                if (!isLast) {
                    YaxcDivider(modifier = Modifier.padding(start = 74.dp, end = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun AppsRoutingControls(
    query: String,
    onQueryChange: (String) -> Unit,
    mode: AppsRoutingMode,
    onModeChange: (AppsRoutingMode) -> Unit,
    showSystemApps: Boolean,
    onShowSystemAppsChange: (Boolean) -> Unit,
    selectedCount: Int,
    visibleCount: Int,
    selectedVisibleCount: Int,
    selectionEnabled: Boolean,
    onSelectionChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = YaxcTheme.spacing
    val television = isYaxcTv()
    val keyboard = LocalSoftwareKeyboardController.current
    var searchEditing by rememberSaveable { mutableStateOf(!television) }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchEditing) {
        if (television && searchEditing) {
            searchFocus.requestFocus()
            keyboard?.show()
        }
    }
    // TV opens the search field only on Select, so focus alone never raises the keyboard.
    val searchActivation = if (television) {
        Modifier
            .onFocusChanged { if (!it.isFocused) searchEditing = false }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    !searchEditing && (event.key == Key.Enter || event.key == Key.DirectionCenter) -> {
                        searchEditing = true
                        true
                    }

                    searchEditing && event.key == Key.Back -> {
                        keyboard?.hide()
                        searchEditing = false
                        true
                    }

                    else -> false
                }
            }
    } else Modifier
    // TextField consumes vertical D-pad keys even with the TV keyboard closed.
    val fieldNavigation = if (television) {
        val focusManager = LocalFocusManager.current
        Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Previous)
                Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Next)
                else -> false
            }
        }
    } else Modifier
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        YaxcSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = textResource(R.string.search),
            modifier = Modifier.fillMaxWidth()
                .focusRequester(searchFocus)
                .then(fieldNavigation)
                .then(searchActivation),
            readOnly = television && !searchEditing,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )

        YaxcTabRow(
            options = AppsRoutingMode.entries.map { entry ->
                YaxcTabOption(
                    value = entry,
                    label = textResource(entry.shortTitleRes()),
                )
            },
            selected = mode,
            onSelect = onModeChange,
            compact = !television,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShowSystemAppsToggle(
                checked = showSystemApps,
                onCheckedChange = onShowSystemAppsChange,
                compact = !television,
                modifier = Modifier.weight(1f).testTag("apps-routing:show-system"),
            )
            VisibleAppsSelection(
                modifier = Modifier.weight(1f).testTag("apps-routing:select-visible"),
                selectedCount = selectedCount,
                visibleCount = visibleCount,
                selectedVisibleCount = selectedVisibleCount,
                enabled = selectionEnabled,
                onCheckedChange = onSelectionChange,
                compact = !television,
            )
        }
    }
}

@Composable
private fun ShowSystemAppsToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val spacing = YaxcTheme.spacing
    Row(
        modifier = modifier
            .heightIn(min = if (compact) 36.dp else 48.dp)
            .yaxcTvFocus()
            .clip(MaterialTheme.shapes.medium)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = if (compact) 4.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 0.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            modifier = if (compact) Modifier.size(20.dp) else Modifier,
        )
        Text(
            text = textResource(R.string.appsRoutingShowSystemApps),
            style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(
                start = if (compact) 0.dp else spacing.xs,
                top = if (compact) 2.dp else spacing.xs,
                bottom = if (compact) 2.dp else spacing.xs,
            ),
        )
    }
}

@Composable
private fun AppsListBlock(
    listState: LazyListState,
    filteredApps: List<AppList>,
    isLoading: Boolean,
    isFiltering: Boolean,
    selectedPackages: Set<String>,
    onTogglePackage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = YaxcTheme.spacing
    when {
        isLoading || isFiltering -> {
            Box(
                modifier = modifier,
                contentAlignment = Alignment.Center,
            ) {
                val loadingDescription = textResource(R.string.loading)
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = loadingDescription },
                )
            }
        }

        filteredApps.isEmpty() -> {
            Box(
                modifier = modifier,
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = textResource(R.string.noAppsFound),
                    style = MaterialTheme.typography.bodyLarge,
                    color = YaxcTheme.extendedColors.textMuted,
                )
            }
        }

        else -> {
            val television = isYaxcTv()
            val bottomInset = yaxcNavigationBarBottomPadding()
            LazyColumn(
                state = listState,
                modifier = modifier,
                contentPadding = PaddingValues(bottom = spacing.md + bottomInset),
                verticalArrangement = Arrangement.spacedBy(if (television) spacing.sm else 0.dp),
            ) {
                itemsIndexed(
                    items = filteredApps,
                    key = { _, item -> item.packageName },
                ) { index, app ->
                    AppRoutingRow(
                        app = app,
                        isSelected = selectedPackages.contains(app.packageName),
                        isFirst = index == 0,
                        isLast = index == filteredApps.lastIndex,
                        onClick = { onTogglePackage(app.packageName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun textResource(id: Int): String {
    return androidx.compose.ui.res.stringResource(id)
}

@Composable
private fun textResource(id: Int, arg: Int): String {
    return androidx.compose.ui.res.stringResource(id, arg)
}

private fun AppsRoutingMode.shortTitleRes(): Int = when (this) {
    AppsRoutingMode.Disabled -> R.string.appsRoutingModeDisabledShort
    AppsRoutingMode.Exclude -> R.string.appsRoutingModeExcludeShort
    AppsRoutingMode.Include -> R.string.appsRoutingModeIncludeShort
}

