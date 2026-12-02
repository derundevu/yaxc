package io.github.derundevu.yaxc.presentation.main

import androidx.activity.compose.BackHandler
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
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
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

        Column(
            modifier = Modifier
                .width(contentWidth)
                .fillMaxHeight()
                .padding(horizontal = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                YaxcIconButton(onClick = if (detailOnly) closeDetail else onBack) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.navigateBack),
                    )
                }
                Text(
                    text = stringResource(R.string.settings),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                if (!detailOnly) {
                    SettingsCategories(
                        selected = detail.takeIf { sideBySide },
                        onSelect = { selection = it },
                        onAction = onAction,
                        modifier = if (sideBySide) Modifier.width(categoryWidth) else Modifier.fillMaxWidth(),
                    )
                }
                if (sideBySide || detailOnly) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        pages.SaveableStateProvider(detail) {
                            when (detail) {
                                SettingsPage.Preferences -> SettingsEditor()
                                SettingsPage.About -> Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                        .padding(bottom = spacing.xl),
                                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Text(
                                        text = stringResource(detail.title),
                                        style = MaterialTheme.typography.headlineSmall,
                                        modifier = Modifier.semantics { heading() },
                                    )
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
    modifier: Modifier = Modifier,
) {
    val spacing = YaxcTheme.spacing
    Box(modifier.verticalScroll(rememberScrollState()).padding(bottom = spacing.xl)) {
        YaxcCard(contentPadding = PaddingValues(spacing.sm)) {
            Column(Modifier.selectableGroup()) {
                SettingsPage.entries.forEach { page ->
                    SettingsCategoryRow(
                        key = page.name,
                        title = stringResource(page.title),
                        icon = page.icon,
                        selected = selected?.let { it == page },
                        onClick = { onSelect(page) },
                    )
                }
            }
            YaxcDivider(Modifier.padding(vertical = spacing.xs))
            SettingsDestination.entries.forEach { destination ->
                SettingsCategoryRow(
                    key = if (destination == SettingsDestination.DeviceTransfer) "device-transfer" else destination.name,
                    title = stringResource(destination.title),
                    icon = destination.icon,
                    onClick = { onAction(destination.action) },
                )
            }
        }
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
