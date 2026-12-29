package io.github.derundevu.yaxc.presentation.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcActionLabel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogConfirmButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogDismissButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcJsonEditor
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSheetSection
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabRow
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTonalTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.rememberYaxcDialogExitFocus
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcBottomSheetContainerColor
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogScroll
import io.github.derundevu.yaxc.presentation.editor.JsonEditorState

internal val ProfileEditorMaxWidth = 1200.dp

data class ProfileSourceOption(
    val linkId: Long?,
    val name: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    title: String,
    editorMode: ProfileEditorMode = ProfileEditorMode.Visual,
    name: String,
    selectedSourceId: Long?,
    availableSources: List<ProfileSourceOption>,
    isLoading: Boolean,
    isSaving: Boolean,
    editorState: JsonEditorState,
    visualConfig: ProfileVisualConfig = ProfileVisualConfig(),
    onBack: () -> Unit,
    onSave: () -> Unit,
    onEditorModeChange: (ProfileEditorMode) -> Unit = {},
    onNameChange: (String) -> Unit,
    onSourceChange: (Long?) -> Unit,
    onVisualConfigChange: ((ProfileVisualConfig) -> ProfileVisualConfig) -> Unit = {},
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val spacing = YaxcTheme.spacing
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val safeDrawing = WindowInsets.safeDrawing
    val safeSides = with(density) {
        (safeDrawing.getLeft(this, direction) + safeDrawing.getRight(this, direction)).toDp()
    }
    val wide = !isYaxcTv() && maxWidth - safeSides >= 840.dp
    var sourcePickerOpen by rememberSaveable { mutableStateOf(false) }
    var detailsOpen by rememberSaveable { mutableStateOf(false) }
    var helpOpen by rememberSaveable { mutableStateOf(false) }
    val selectedSourceName = availableSources.firstOrNull { it.linkId == selectedSourceId }?.name
        ?: availableSources.firstOrNull()?.name.orEmpty()

    YaxcScaffold(
        topBar = {
            YaxcTopAppBar(
                title = title,
                onBack = onBack,
                actions = {
                    if (!wide || editorMode == ProfileEditorMode.Json) {
                        IconButton(onClick = { detailsOpen = true }, enabled = !isLoading) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = textResource(R.string.profileDetails),
                            )
                        }
                    }
                    IconButton(onClick = { helpOpen = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = textResource(R.string.profileHelpTitle),
                        )
                    }
                    if (wide) {
                        TextButton(onClick = onSave, enabled = !isLoading && !isSaving) {
                            YaxcActionLabel(Icons.Outlined.Done, textResource(R.string.save))
                        }
                    } else {
                        IconButton(onClick = onSave, enabled = !isLoading && !isSaving) {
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
        val workspace = if (wide) {
            Modifier.padding(horizontal = spacing.xl).wrapContentWidth()
                .widthIn(max = ProfileEditorMaxWidth).fillMaxWidth()
        } else {
            Modifier
        }
        Column(modifier = Modifier.fillMaxSize().then(workspace)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (wide) 0.dp else spacing.md)
                    .padding(
                        top = if (wide) spacing.md else spacing.sm,
                        bottom = if (wide) spacing.md else spacing.xs,
                    ),
                horizontalAlignment = if (wide) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                YaxcTabRow(
                    options = ProfileEditorMode.entries.map { mode ->
                        YaxcTabOption(
                            value = mode,
                            label = when (mode) {
                                ProfileEditorMode.Visual -> textResource(R.string.routingModeVisual)
                                ProfileEditorMode.Json -> textResource(R.string.routingModeJson)
                            },
                            testTag = "profile-editor:mode:${mode.name}",
                        )
                    },
                    modifier = if (wide) Modifier.widthIn(max = 360.dp) else Modifier,
                    selected = editorMode,
                    onSelect = onEditorModeChange,
                    enabled = !isLoading && !isSaving,
                )
            }

            if (isLoading) {
                Text(
                    text = textResource(R.string.loadingProfile),
                    style = MaterialTheme.typography.bodyMedium,
                    color = YaxcTheme.extendedColors.textMuted,
                    modifier = Modifier.padding(spacing.md),
                )
            } else if (editorMode == ProfileEditorMode.Json) {
                YaxcJsonEditor(
                    state = editorState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                ProfileVisualEditor(
                    name = name,
                    selectedSourceName = selectedSourceName,
                    visualConfig = visualConfig,
                    enabled = !isSaving,
                    onNameChange = onNameChange,
                    onOpenSourcePicker = { sourcePickerOpen = true },
                    onVisualConfigChange = onVisualConfigChange,
                    modifier = Modifier.weight(1f),
                    wide = wide,
                )
            }
        }
    }

    if (detailsOpen) {
        val closeDetails = { detailsOpen = false }
        if (wide) {
            YaxcDialog(
                onDismissRequest = closeDetails,
                title = textResource(R.string.profileDetails),
                confirmButton = {
                    YaxcDialogConfirmButton(
                        text = textResource(R.string.close),
                        onClick = closeDetails,
                    )
                },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    ProfileDetailsFields(name, selectedSourceName, onNameChange) { sourcePickerOpen = true }
                }
            }
        } else {
            ModalBottomSheet(
                onDismissRequest = closeDetails,
                containerColor = yaxcBottomSheetContainerColor(),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.md)
                        .padding(bottom = spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Text(
                        text = textResource(R.string.profileDetails),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    YaxcSheetSection {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                            ProfileDetailsFields(name, selectedSourceName, onNameChange) { sourcePickerOpen = true }
                        }
                    }
                }
            }
        }
    }

    if (sourcePickerOpen) {
        val initialSource = availableSources.firstOrNull { it.linkId == selectedSourceId } ?: availableSources.firstOrNull()
        YaxcDialog(
            onDismissRequest = { sourcePickerOpen = false },
            title = textResource(R.string.profileSourceDialogTitle),
            dismissButton = {
                YaxcDialogDismissButton(
                    text = textResource(R.string.close),
                    onClick = { sourcePickerOpen = false },
                    modifier = Modifier.yaxcDialogAction(initialFocus = initialSource == null),
                )
            },
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                availableSources.forEachIndexed { index, source ->
                    if (index > 0) YaxcDivider()
                    YaxcDialogOption(
                        title = source.name,
                        selected = source.linkId == selectedSourceId,
                        initialFocus = source == initialSource,
                        onClick = {
                            onSourceChange(source.linkId)
                            sourcePickerOpen = false
                        },
                    )
                }
            }
        }
    }

    if (helpOpen) {
        val closeFocus = rememberYaxcDialogExitFocus()
        YaxcDialog(
            onDismissRequest = { helpOpen = false },
            title = textResource(R.string.profileHelpTitle),
            confirmButton = {
                YaxcDialogConfirmButton(
                    text = textResource(R.string.close),
                    onClick = { helpOpen = false },
                    modifier = Modifier.yaxcDialogAction(initialFocus = true, focusRequester = closeFocus),
                )
            },
        ) {
            val scroll = rememberScrollState()
            Text(
                text = textResource(R.string.profileHelpBody),
                modifier = Modifier.yaxcDialogScroll(scroll, closeFocus).verticalScroll(scroll),
            )
        }
    }
}

@Composable
private fun ProfileDetailsFields(
    name: String,
    selectedSourceName: String,
    onNameChange: (String) -> Unit,
    onOpenSourcePicker: () -> Unit,
) {
    YaxcTonalTextField(
        value = name,
        onValueChange = onNameChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(text = textResource(R.string.profileName)) },
        singleLine = true,
    )
    SourceField(value = selectedSourceName, onClick = onOpenSourcePicker)
}

@Composable
private fun textResource(id: Int): String {
    return androidx.compose.ui.res.stringResource(id)
}

@Composable
private fun SourceField(
    value: String,
    onClick: () -> Unit,
) {
    YaxcTonalTextField(
        value = value,
        onValueChange = {},
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        label = { Text(text = textResource(R.string.profileSource)) },
        supportingText = { Text(text = textResource(R.string.profileSourceHint)) },
        readOnly = true,
        singleLine = true,
        trailingIcon = {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
            )
        },
    )
}
