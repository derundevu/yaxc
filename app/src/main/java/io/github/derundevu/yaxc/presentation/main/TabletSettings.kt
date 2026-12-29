package io.github.derundevu.yaxc.presentation.main

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.activity.AssetsEditor
import io.github.derundevu.yaxc.activity.DeviceTransferEditor
import io.github.derundevu.yaxc.activity.LinksEditor
import io.github.derundevu.yaxc.activity.LogsEditor
import io.github.derundevu.yaxc.helper.AppUpdateUiState
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcIconButton
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftOnSurface
import io.github.derundevu.yaxc.presentation.root.AppVersionsPanel
import io.github.derundevu.yaxc.presentation.settings.SettingsEditor

private enum class SettingsPage(
    val key: String,
    val title: Int,
    val icon: ImageVector,
    val fallbackAction: MainAction? = null,
) {
    DeviceTransfer("device-transfer", R.string.deviceTransferTitle, Icons.Outlined.QrCodeScanner, MainAction.OpenDeviceTransferClicked),
    Assets("assets", R.string.assets, Icons.Outlined.FolderOpen, MainAction.OpenAssetsClicked),
    Links("links", R.string.links, Icons.Outlined.Link, MainAction.OpenLinksClicked),
    Preferences("preferences", R.string.preferences, Icons.Outlined.Settings),
    Logs("logs", R.string.logs, Icons.Outlined.Terminal, MainAction.OpenLogsClicked),
    About("about", R.string.tvSettingsAbout, Icons.Outlined.Info),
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
        val host = LocalActivity.current as? ComponentActivity
        var selection by rememberSaveable {
            mutableStateOf<SettingsPage?>(if (sideBySide) SettingsPage.Preferences else null)
        }
        val detail = selection ?: SettingsPage.Preferences
        val detailOnly = !sideBySide && selection != null
        val closeDetail = { selection = null }
        val onSelectPage: (SettingsPage) -> Unit = { page ->
            val fallback = page.fallbackAction
            if (host == null && fallback != null) {
                onAction(fallback)
            } else {
                selection = page
            }
        }
        BackHandler(onBack = if (detailOnly) closeDetail else onBack)

        val renderDetail: @Composable (SettingsPage) -> Unit = { currentDetail ->
            pages.SaveableStateProvider(currentDetail.key) {
                when (currentDetail) {
                    SettingsPage.DeviceTransfer -> if (host != null) {
                        DeviceTransferEditor(host = host, onBack = closeDetail, embedded = true)
                    }
                    SettingsPage.Assets -> if (host != null) {
                        AssetsEditor(host = host, onBack = closeDetail, embedded = true)
                    }
                    SettingsPage.Links -> if (host != null) {
                        LinksEditor(host = host, onBack = closeDetail, embedded = true)
                    }
                    SettingsPage.Preferences -> SettingsEditor()
                    SettingsPage.Logs -> if (host != null) {
                        LogsEditor(host = host, onBack = closeDetail, embedded = true)
                    }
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
                    onSelect = onSelectPage,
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
                        onSelect = onSelectPage,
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
                SettingsCategoryList(selected = selected, onSelect = onSelect)
            }
        }
    } else {
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(top = spacing.xs, bottom = spacing.xl),
        ) {
            SettingsCategoryList(selected = selected, onSelect = onSelect)
        }
    }
}

@Composable
private fun SettingsCategoryList(
    selected: SettingsPage?,
    onSelect: (SettingsPage) -> Unit,
) {
    YaxcCard(
        modifier = Modifier.selectableGroup(),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        SettingsPage.entries.forEachIndexed { index, page ->
            if (index > 0) {
                YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
            SettingsCategoryRow(
                key = page.key,
                title = stringResource(page.title),
                icon = page.icon,
                selected = selected?.let { it == page },
                onClick = { onSelect(page) },
            )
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
    val isSelected = selected == true
    val isLight = yaxcIsLightTheme()
    val scheme = MaterialTheme.colorScheme
    val rowBg = when {
        isSelected && isLight -> scheme.primaryContainer.copy(alpha = 0.56f)
        isSelected -> scheme.primary.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val rowShape = RoundedCornerShape(14.dp)
    val baseModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 2.dp)
        .testTag("main:tablet:settings:$key")
        .clip(rowShape)
        .background(rowBg)
        .then(
            if (selected == null) {
                Modifier.clickable(onClick = onClick)
            } else {
                Modifier.selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            },
        )
        .heightIn(min = 48.dp)
        .padding(horizontal = 10.dp, vertical = 10.dp)

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (selected != null) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) scheme.primary else Color.Transparent),
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) scheme.primary else yaxcSoftOnSurface(darkAlpha = 0.72f, lightAlpha = 0.70f),
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isSelected) scheme.onSurface else yaxcSoftOnSurface(darkAlpha = 0.88f, lightAlpha = 0.88f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected == null) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = YaxcTheme.extendedColors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
