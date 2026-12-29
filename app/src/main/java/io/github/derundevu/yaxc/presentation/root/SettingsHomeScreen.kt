package io.github.derundevu.yaxc.presentation.root

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.helper.AppUpdateUiState
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcIconButton
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvStandaloneFrame

@Composable
fun SettingsHomeScreen(
    appVersion: String,
    xrayVersion: String,
    tun2socksVersion: String,
    appUpdateState: AppUpdateUiState,
    onOpenAssets: () -> Unit,
    onOpenLinks: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallAppUpdate: () -> Unit,
    onSelectDestination: (RootDestination) -> Unit,
) {
    val spacing = YaxcTheme.spacing
    val density = LocalDensity.current
    val navigationBarBottom = WindowInsets.navigationBars.getBottom(density)
    val gestureNavigation = navigationBarBottom <= with(density) { 32.dp.roundToPx() }
    val reservedBottomInset = if (gestureNavigation) 0.dp else with(density) { navigationBarBottom.toDp() }
    val television = isYaxcTv()
    val layoutDirection = LocalLayoutDirection.current
    val slideOffset = with(density) { 28.dp.roundToPx() } * if (layoutDirection == LayoutDirection.Ltr) 1 else -1
    var showAbout by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showAbout) { showAbout = false }

    Scaffold(
        modifier = if (television) {
            Modifier.background(YaxcTheme.backgroundBrush).yaxcTvStandaloneFrame()
        } else Modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
        ),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (television) Modifier else Modifier.background(YaxcTheme.backgroundBrush)),
        ) {
            AnimatedContent(
                targetState = showAbout,
                transitionSpec = {
                    val offset = if (targetState) slideOffset else -slideOffset
                    (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { offset }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -offset })
                },
                label = "settings_home_about",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) { aboutVisible ->
                if (aboutVisible) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = spacing.md)
                            .padding(top = spacing.sm, bottom = spacing.xl + reservedBottomInset + 88.dp),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            YaxcIconButton(onClick = { showAbout = false }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = textResource(R.string.navigateBack),
                                )
                            }
                            Text(
                                text = textResource(R.string.tvSettingsAbout),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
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
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = spacing.md)
                            .padding(top = spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                        contentPadding = PaddingValues(bottom = spacing.xl + reservedBottomInset + 88.dp),
                    ) {
                        item {
                            Text(
                                text = textResource(R.string.settings),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        item {
                            Text(
                                text = textResource(R.string.settingsScreenLead),
                                style = MaterialTheme.typography.bodyLarge,
                                color = YaxcTheme.extendedColors.textMuted,
                            )
                        }
                        settingsHomeEntries(
                            onOpenAssets = onOpenAssets,
                            onOpenLinks = onOpenLinks,
                            onOpenLogs = onOpenLogs,
                            onOpenSettings = onOpenSettings,
                            appVersion = appVersion,
                            onOpenAbout = { showAbout = true },
                        )
                    }
                }
            }

            RootBottomBar(
                selectedDestination = RootDestination.Settings,
                onSelectDestination = onSelectDestination,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg + reservedBottomInset),
            )
        }
    }
}

internal fun LazyListScope.settingsHomeEntries(
    onOpenAssets: () -> Unit,
    onOpenLinks: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    showChevron: Boolean = false,
    appVersion: String? = null,
    onOpenAbout: (() -> Unit)? = null,
) {
    item(key = "settings-home-group") {
        YaxcCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            TonalNavigationRow(
                icon = Icons.Outlined.FolderOpen,
                title = textResource(R.string.assets),
                onClick = onOpenAssets,
                showChevron = showChevron,
            )
            YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
            TonalNavigationRow(
                icon = Icons.Outlined.Link,
                title = textResource(R.string.links),
                onClick = onOpenLinks,
                showChevron = showChevron,
            )
            YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
            TonalNavigationRow(
                icon = Icons.Outlined.Settings,
                title = textResource(R.string.preferences),
                onClick = onOpenSettings,
                showChevron = showChevron,
            )
            YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
            TonalNavigationRow(
                icon = Icons.Outlined.Terminal,
                title = textResource(R.string.logs),
                onClick = onOpenLogs,
                showChevron = showChevron,
            )
            if (onOpenAbout != null) {
                YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
                TonalNavigationRow(
                    icon = Icons.Outlined.Info,
                    title = textResource(R.string.tvSettingsAbout),
                    trailingText = appVersion,
                    onClick = onOpenAbout,
                    showChevron = showChevron,
                )
            }
        }
    }
}

@Composable
private fun textResource(id: Int): String {
    return androidx.compose.ui.res.stringResource(id)
}
