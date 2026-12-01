package io.github.derundevu.yaxc.presentation.routing

import android.widget.ImageView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.input.key.Key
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
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcIconButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcMessageDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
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
) {
    val spacing = YaxcTheme.spacing
    val television = isYaxcTv()
    var query by rememberSaveable { mutableStateOf("") }
    var routingModeHelpVisible by rememberSaveable { mutableStateOf(false) }
    var showSystemApps by rememberSaveable { mutableStateOf(true) }
    var controlsHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // Keep the row order stable when a remote toggles an app.
    val sortSelection = if (isYaxcTv()) remember { selectedPackages } else selectedPackages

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

    YaxcScaffold(
        topBar = {
            YaxcTopAppBar(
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
                                tint = YaxcTheme.extendedColors.textMuted,
                            )
                        }
                        YaxcIconButton(onClick = onSave) {
                            Icon(
                                imageVector = Icons.Outlined.Done,
                                contentDescription = textResource(R.string.save),
                            )
                        }
                    }
                },
            )
        },
    ) {
        if (television) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 360.dp)
                        .weight(0.42f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .focusGroup()
                        .focusRestorer()
                        .padding(vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    AppsRoutingControls(
                        modifier = Modifier.fillMaxWidth(),
                        query = query,
                        onQueryChange = { query = it },
                        mode = appsRoutingMode,
                        onModeChange = onModeChange,
                        showSystemApps = showSystemApps,
                        onShowSystemAppsChange = { showSystemApps = it },
                        selectedCount = selectedPackages.size,
                        visibleCount = visiblePackages.size,
                        selectedVisibleCount = selectedVisibleCount,
                        selectionEnabled = !isLoading && !isFiltering && visiblePackages.isNotEmpty(),
                        onSelectionChange = { selected ->
                            if (!isLoading && !isFiltering && visiblePackages.isNotEmpty()) {
                                onSetPackagesSelected(visiblePackages, selected)
                            }
                        },
                    )
                    Button(
                        onClick = onSave,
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
                AppsListBlock(
                    modifier = Modifier.weight(0.58f).fillMaxHeight().padding(vertical = spacing.sm),
                    filteredApps = filteredApps,
                    isLoading = isLoading,
                    isFiltering = isFiltering,
                    selectedPackages = selectedPackages,
                    onTogglePackage = onTogglePackage,
                )
            }
        } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = spacing.md),
        ) {
            val listAreaHeight = (maxHeight - with(density) { controlsHeightPx.toDp() } - spacing.sm * 2)
                .coerceAtLeast(96.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                AppsRoutingControls(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { controlsHeightPx = it.height },
                    query = query,
                    onQueryChange = { query = it },
                    mode = appsRoutingMode,
                    onModeChange = onModeChange,
                    showSystemApps = showSystemApps,
                    onShowSystemAppsChange = { showSystemApps = it },
                    selectedCount = selectedPackages.size,
                    visibleCount = visiblePackages.size,
                    selectedVisibleCount = selectedVisibleCount,
                    selectionEnabled = !isLoading && !isFiltering && visiblePackages.isNotEmpty(),
                    onSelectionChange = { selected ->
                        if (!isLoading && !isFiltering && visiblePackages.isNotEmpty()) {
                            onSetPackagesSelected(visiblePackages, selected)
                        }
                    },
                )

                AppsListBlock(
                    modifier = Modifier.fillMaxWidth().height(listAreaHeight),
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
    onClick: () -> Unit,
) {
    val television = isYaxcTv()
    val shape = MaterialTheme.shapes.large
    YaxcCard(
        modifier = if (television) {
            Modifier.yaxcTvFocus(shape).clip(shape).toggleable(
                value = isSelected,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
        } else Modifier.clip(shape).clickable(onClick = onClick),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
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
                modifier = Modifier.size(48.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = YaxcTheme.extendedColors.textMuted,
                )
            }

            Checkbox(
                checked = isSelected,
                onCheckedChange = if (television) null else { _ -> onClick() },
            )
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
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth()
                .focusRequester(searchFocus)
                .then(fieldNavigation)
                .then(searchActivation),
            readOnly = television && !searchEditing,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                )
            },
            label = { Text(text = textResource(R.string.search)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            singleLine = true,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.large,
        ) {
            TabRow(selectedTabIndex = mode.tabIndex()) {
                AppsRoutingMode.entries.forEach { entry ->
                    Tab(
                        selected = mode == entry,
                        onClick = { onModeChange(entry) },
                        modifier = Modifier.yaxcTvFocus(),
                        text = { Text(text = textResource(entry.shortTitleRes())) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShowSystemAppsToggle(
                checked = showSystemApps,
                onCheckedChange = onShowSystemAppsChange,
                modifier = Modifier.weight(1f).testTag("apps-routing:show-system"),
            )
            VisibleAppsSelection(
                modifier = Modifier.weight(1f).testTag("apps-routing:select-visible"),
                selectedCount = selectedCount,
                visibleCount = visibleCount,
                selectedVisibleCount = selectedVisibleCount,
                enabled = selectionEnabled,
                onCheckedChange = onSelectionChange,
            )
        }
    }
}

@Composable
private fun ShowSystemAppsToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = YaxcTheme.spacing
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .yaxcTvFocus()
            .clip(MaterialTheme.shapes.medium)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = textResource(R.string.appsRoutingShowSystemApps),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = spacing.xs, top = spacing.xs, bottom = spacing.xs),
        )
    }
}

@Composable
private fun AppsListBlock(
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
            LazyColumn(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items(
                    items = filteredApps,
                    key = { it.packageName },
                ) { app ->
                    AppRoutingRow(
                        app = app,
                        isSelected = selectedPackages.contains(app.packageName),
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

private fun AppsRoutingMode.tabIndex(): Int = when (this) {
    AppsRoutingMode.Disabled -> 0
    AppsRoutingMode.Exclude -> 1
    AppsRoutingMode.Include -> 2
}

private fun AppsRoutingMode.shortTitleRes(): Int = when (this) {
    AppsRoutingMode.Disabled -> R.string.appsRoutingModeDisabledShort
    AppsRoutingMode.Exclude -> R.string.appsRoutingModeExcludeShort
    AppsRoutingMode.Include -> R.string.appsRoutingModeIncludeShort
}

