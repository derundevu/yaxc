package io.github.derundevu.yaxc.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.helper.AppUpdateUiState
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcIconButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSettingsRow
import io.github.derundevu.yaxc.presentation.root.AppVersionsPanel
import io.github.derundevu.yaxc.presentation.settings.SettingsEditor

private enum class SettingsPage(val title: Int, val icon: ImageVector) {
    Preferences(R.string.preferences, Icons.Outlined.Settings),
    About(R.string.tvSettingsAbout, Icons.Outlined.Info),
}

private enum class SettingsDestination(val title: Int, val icon: ImageVector, val action: MainAction) {
    Links(R.string.links, Icons.Outlined.Link, MainAction.OpenLinksClicked),
    Assets(R.string.assets, Icons.Outlined.FolderOpen, MainAction.OpenAssetsClicked),
    Logs(R.string.logs, Icons.Outlined.Terminal, MainAction.OpenLogsClicked),
    DeviceTransfer(R.string.deviceTransferTitle, Icons.Outlined.QrCodeScanner, MainAction.OpenDeviceTransferClicked),
}

@Composable
internal fun TabletSettings(
    appVersion: String,
    xrayVersion: String,
    tun2socksVersion: String,
    appUpdateState: AppUpdateUiState,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallAppUpdate: () -> Unit,
    onAction: (MainAction) -> Unit,
    onBack: () -> Unit,
) {
    val spacing = YaxcTheme.spacing
    val pages = rememberSaveableStateHolder()
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().testTag("main:tablet:settings"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val contentWidth = minOf(maxWidth, 1080.dp)
        val minDetailWidth = 360.dp
        val categoryWidth = minOf(272.dp, contentWidth - minDetailWidth - spacing.lg - spacing.md * 2)
        val sideBySide = categoryWidth >= 244.dp
        var selection by rememberSaveable {
            mutableStateOf<SettingsPage?>(if (sideBySide) SettingsPage.Preferences else null)
        }
        val detail = selection ?: SettingsPage.Preferences
        val detailOnly = !sideBySide && selection != null
        val closeDetail = { selection = null }
        BackHandler(onBack = if (detailOnly) closeDetail else onBack)

        val renderDetail: @Composable (SettingsPage) -> Unit = { currentDetail ->
            pages.SaveableStateProvider(currentDetail) {
                when (currentDetail) {
                    SettingsPage.Preferences -> SettingsEditor()
                    SettingsPage.About -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(bottom = spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(currentDetail.title),
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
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
        }

        if (sideBySide) {
            Row(
                modifier = Modifier
                    .width(contentWidth)
                    .fillMaxHeight()
                    .padding(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                SettingsCategories(
                    selected = detail,
                    onSelect = { selection = it },
                    onAction = onAction,
                    centered = true,
                    modifier = Modifier.width(categoryWidth).fillMaxHeight(),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = spacing.xs),
                ) {
                    Crossfade(
                        targetState = detail,
                        animationSpec = tween(180),
                        label = "tablet_settings_page",
                    ) { currentDetail ->
                        renderDetail(currentDetail)
                    }
                }
            }
        } else {
            Crossfade(
                targetState = detailOnly,
                animationSpec = tween(180),
                label = "tablet_settings_pane",
                modifier = Modifier
                    .width(contentWidth)
                    .fillMaxHeight()
                    .padding(horizontal = spacing.md),
            ) { showDetail ->
                if (showDetail) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            YaxcIconButton(onClick = closeDetail) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.navigateBack),
                                )
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            renderDetail(detail)
                        }
                    }
                } else {
                    SettingsCategories(
                        selected = null,
                        onSelect = { selection = it },
                        onAction = onAction,
                        centered = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategories(
    selected: SettingsPage?,
    onSelect: (SettingsPage) -> Unit,
    onAction: (MainAction) -> Unit,
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = YaxcTheme.spacing
    if (centered) {
        BoxWithConstraints(modifier) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = spacing.md),
                verticalArrangement = Arrangement.Center,
            ) {
                SettingsCategoryList(selected = selected, onSelect = onSelect, onAction = onAction)
            }
        }
    } else {
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(top = spacing.xs, bottom = spacing.xl),
        ) {
            SettingsCategoryList(selected = selected, onSelect = onSelect, onAction = onAction)
        }
    }
}

@Composable
private fun SettingsCategoryList(
    selected: SettingsPage?,
    onSelect: (SettingsPage) -> Unit,
    onAction: (MainAction) -> Unit,
) {
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsCategoryRow(
            key = "device-transfer",
            title = stringResource(SettingsDestination.DeviceTransfer.title),
            icon = SettingsDestination.DeviceTransfer.icon,
            onClick = { onAction(SettingsDestination.DeviceTransfer.action) },
        )
        SettingsCategoryRow(
            key = SettingsDestination.Assets.name,
            title = stringResource(SettingsDestination.Assets.title),
            icon = SettingsDestination.Assets.icon,
            onClick = { onAction(SettingsDestination.Assets.action) },
        )
        SettingsCategoryRow(
            key = SettingsDestination.Links.name,
            title = stringResource(SettingsDestination.Links.title),
            icon = SettingsDestination.Links.icon,
            onClick = { onAction(SettingsDestination.Links.action) },
        )
        SettingsCategoryRow(
            key = SettingsPage.Preferences.name,
            title = stringResource(SettingsPage.Preferences.title),
            icon = SettingsPage.Preferences.icon,
            selected = selected?.let { it == SettingsPage.Preferences },
            onClick = { onSelect(SettingsPage.Preferences) },
        )
        SettingsCategoryRow(
            key = SettingsDestination.Logs.name,
            title = stringResource(SettingsDestination.Logs.title),
            icon = SettingsDestination.Logs.icon,
            onClick = { onAction(SettingsDestination.Logs.action) },
        )
        SettingsCategoryRow(
            key = SettingsPage.About.name,
            title = stringResource(SettingsPage.About.title),
            icon = SettingsPage.About.icon,
            selected = selected?.let { it == SettingsPage.About },
            onClick = { onSelect(SettingsPage.About) },
        )
    }
}

@Composable
private fun SettingsCategoryRow(
    key: String,
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    selected: Boolean? = null,
) {
    val shape = YaxcTheme.shapes.large
    val modifier = Modifier.testTag("main:tablet:settings:${key.lowercase()}")
    YaxcSettingsRow(
        title = title,
        icon = icon,
        shape = shape,
        modifier = if (selected == null) modifier else modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        onClick = onClick.takeIf { selected == null },
        contentPadding = PaddingValues(horizontal = YaxcTheme.spacing.sm),
        trailing = if (selected == null) {
            {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = YaxcTheme.extendedColors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else null,
    )
}
