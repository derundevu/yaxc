package io.github.derundevu.yaxc.presentation.configs

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.database.Config
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcAdaptivePanes
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogConfirmButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcJsonEditor
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenu
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcLiquidDropdownMenuItem
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcNavigationBarBottomPadding
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.rememberYaxcDialogExitFocus
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogScroll
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.editor.JsonEditorState
import kotlinx.coroutines.CancellationException

enum class ConfigSection(
    @StringRes val titleRes: Int,
    val isArray: Boolean,
) {
    Log(R.string.configSectionLog, false),
    Dns(R.string.configSectionDns, false),
    Inbounds(R.string.configSectionInbounds, true),
    Outbounds(R.string.configSectionOutbounds, true),
    Routing(R.string.configSectionRouting, false),
}

internal data class DnsPreview(val connection: String, val json: String, val noUpstreams: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfigsScreen(
    selectedSection: ConfigSection,
    currentMode: Config.Mode,
    isLoading: Boolean,
    isSaving: Boolean,
    editorState: JsonEditorState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onSectionSelected: (ConfigSection) -> Unit,
    onModeSelected: (Config.Mode) -> Unit,
    loadDnsPreview: suspend () -> DnsPreview?,
) {
    var modeMenuOpen by remember { mutableStateOf(false) }
    var dnsPreviewOpen by remember { mutableStateOf(false) }
    if (dnsPreviewOpen) {
        EffectiveDnsDialog(loadDnsPreview, onDismiss = { dnsPreviewOpen = false })
    }
    YaxcScaffold(
        topBar = {
            YaxcTopAppBar(
                title = textResource(R.string.configs),
                onBack = onBack,
                actions = {
                    Box {
                        TextButton(onClick = { modeMenuOpen = true }, enabled = !isLoading) {
                            Text(text = textResource(currentMode.titleRes()))
                        }
                        YaxcLiquidDropdownMenu(
                            expanded = modeMenuOpen,
                            onDismissRequest = { modeMenuOpen = false },
                        ) {
                            Config.Mode.entries.forEach { mode ->
                                YaxcLiquidDropdownMenuItem(
                                    text = textResource(mode.titleRes()),
                                    onClick = {
                                        modeMenuOpen = false
                                        onModeSelected(mode)
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onSave, enabled = !isLoading && !isSaving) {
                        Icon(Icons.Outlined.Done, contentDescription = textResource(R.string.save))
                    }
                },
            )
        },
    ) {
        val workspace: @Composable () -> Unit = {
            ConfigsWorkspace(
                selectedSection = selectedSection,
                isLoading = isLoading,
                isSaving = isSaving,
                editorState = editorState,
                onDnsPreview = { dnsPreviewOpen = true },
            )
        }
        if (isYaxcTv()) {
            Column(Modifier.fillMaxSize()) {
                ConfigSectionTabs(selectedSection, onSectionSelected)
                workspace()
            }
        } else {
            YaxcAdaptivePanes(
                primaryMinWidth = 176.dp,
                primaryMaxWidth = 224.dp,
                secondaryMinWidth = 528.dp,
                maxContentWidth = Dp.Infinity,
                maxStackedWidth = Dp.Infinity,
                gap = YaxcTheme.spacing.md,
                primary = { sideBySide ->
                    if (sideBySide) ConfigSectionList(selectedSection, onSectionSelected)
                    else ConfigSectionTabs(selectedSection, onSectionSelected)
                },
                secondary = workspace,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigSectionTabs(selectedSection: ConfigSection, onSelect: (ConfigSection) -> Unit) {
    SecondaryScrollableTabRow(
        selectedTabIndex = selectedSection.ordinal,
        modifier = Modifier.fillMaxWidth(),
        containerColor = Color.Transparent,
    ) {
        ConfigSection.entries.forEach { section ->
            Tab(
                selected = section == selectedSection,
                onClick = { onSelect(section) },
                text = { Text(textResource(section.titleRes)) },
            )
        }
    }
}

@Composable
private fun ConfigSectionList(selectedSection: ConfigSection, onSelect: (ConfigSection) -> Unit) {
    val spacing = YaxcTheme.spacing
    val colors = MaterialTheme.colorScheme
    val shape = YaxcTheme.shapes.large
    Box(
        Modifier.imePadding().verticalScroll(rememberScrollState())
            .padding(start = spacing.md, top = spacing.sm, bottom = spacing.sm + yaxcNavigationBarBottomPadding()),
    ) {
        YaxcCard(contentPadding = PaddingValues(spacing.sm)) {
            val isLight = yaxcIsLightTheme()
            val selectedFill = if (isLight) {
                colors.primaryContainer.copy(alpha = 0.72f)
            } else {
                colors.primary.copy(alpha = 0.16f)
            }
            Column(Modifier.selectableGroup()) {
                ConfigSection.entries.forEach { section ->
                    val selected = section == selectedSection
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(shape)
                            .background(if (selected) selectedFill else Color.Transparent)
                            .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(section) })
                            .heightIn(min = 48.dp)
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = textResource(section.titleRes),
                            color = if (selected) colors.primary else colors.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigsWorkspace(
    selectedSection: ConfigSection,
    isLoading: Boolean,
    isSaving: Boolean,
    editorState: JsonEditorState,
    onDnsPreview: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (isLoading) {
            Text(
                text = textResource(R.string.loadingConfig),
                style = MaterialTheme.typography.bodyMedium,
                color = YaxcTheme.extendedColors.textMuted,
                modifier = Modifier.padding(YaxcTheme.spacing.md),
            )
        } else {
            if (selectedSection == ConfigSection.Dns) {
                TextButton(onClick = onDnsPreview, enabled = !isSaving) {
                    Text(textResource(R.string.configDnsPreview))
                }
            }
            YaxcJsonEditor(
                state = editorState,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

private sealed interface DnsPreviewState {
    data object Loading : DnsPreviewState
    data object Unavailable : DnsPreviewState
    data object Failed : DnsPreviewState
    data class Ready(val preview: DnsPreview) : DnsPreviewState
}

@Composable
private fun EffectiveDnsDialog(loadPreview: suspend () -> DnsPreview?, onDismiss: () -> Unit) {
    val result by produceState<DnsPreviewState>(DnsPreviewState.Loading) {
        value = try {
            loadPreview()?.let(DnsPreviewState::Ready) ?: DnsPreviewState.Unavailable
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DnsPreviewState.Failed
        }
    }
    val closeFocus = rememberYaxcDialogExitFocus()
    YaxcDialog(
        onDismissRequest = onDismiss,
        title = textResource(R.string.configDnsPreview),
        confirmButton = {
            YaxcDialogConfirmButton(
                text = textResource(R.string.close),
                onClick = onDismiss,
                modifier = Modifier.yaxcDialogAction(initialFocus = true, focusRequester = closeFocus),
            )
        },
    ) {
        val scroll = rememberScrollState()
        Column(Modifier.yaxcDialogScroll(scroll, closeFocus).verticalScroll(scroll)) {
            when (val state = result) {
                DnsPreviewState.Loading -> Text(textResource(R.string.loadingConfig))
                DnsPreviewState.Failed -> Text(textResource(R.string.configDnsPreviewFailed))
                DnsPreviewState.Unavailable -> Text(textResource(R.string.configDnsPreviewNoSelection))
                is DnsPreviewState.Ready -> {
                    val preview = state.preview
                    Text(
                        stringResource(R.string.configDnsPreviewConnection, preview.connection),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        textResource(R.string.configDnsPreviewDescription),
                        modifier = Modifier.padding(vertical = YaxcTheme.spacing.sm),
                        style = MaterialTheme.typography.bodySmall,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                    if (preview.noUpstreams) Text(textResource(R.string.configDnsPreviewSystemDefault))
                    if (isYaxcTv()) Text(preview.json, fontFamily = FontFamily.Monospace)
                    else SelectionContainer {
                        Text(preview.json, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
private fun textResource(id: Int): String = stringResource(id)

private fun Config.Mode.titleRes(): Int = when (this) {
    Config.Mode.Disable -> R.string.configModeDisable
    Config.Mode.Replace -> R.string.configModeReplace
    Config.Mode.Merge -> R.string.configModeMerge
}
