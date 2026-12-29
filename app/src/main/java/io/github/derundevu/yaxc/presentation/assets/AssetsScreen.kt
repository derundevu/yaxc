package io.github.derundevu.yaxc.presentation.assets

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTonalTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcNavigationBarBottomPadding
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftFill
import io.github.derundevu.yaxc.presentation.routing.RoutingEditorFrame
import kotlin.math.roundToInt

@Immutable
data class AssetCardState(
    val title: String,
    val value: String = "",
    val details: String? = null,
    val note: String? = null,
    val isInstalled: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
)

@Composable
fun AssetsScreen(
    geoIpState: AssetCardState,
    geoSiteState: AssetCardState,
    antifilterState: AssetCardState,
    xrayCoreState: AssetCardState,
    selectedGeoProvider: Settings.GeoResourcesProvider,
    customGeoIpUrl: String,
    customGeoSiteUrl: String,
    onBack: () -> Unit,
    onGeoProviderSelected: (Settings.GeoResourcesProvider) -> Unit,
    onCustomGeoIpUrlChange: (String) -> Unit,
    onCustomGeoSiteUrlChange: (String) -> Unit,
    onApplyCustomGeoUrls: () -> Unit,
    onGeoIpDownload: () -> Unit,
    onGeoIpPick: () -> Unit,
    onGeoIpDelete: () -> Unit,
    onGeoSiteDownload: () -> Unit,
    onGeoSitePick: () -> Unit,
    onGeoSiteDelete: () -> Unit,
    onAntifilterDownload: () -> Unit,
    onAntifilterPick: () -> Unit,
    onAntifilterDelete: () -> Unit,
    onXrayCorePick: () -> Unit,
    onXrayCoreDelete: () -> Unit,
    focusedAssetFilename: String? = null,
    embedded: Boolean = false,
) {
    val spacing = YaxcTheme.spacing
    val scrollState = rememberScrollState()
    var focusHandled by rememberSaveable(focusedAssetFilename) { mutableStateOf(false) }
    var assetsGroupTop by remember(focusedAssetFilename) { mutableStateOf<Int?>(null) }
    var rowOffsetInGroup by remember(focusedAssetFilename) { mutableStateOf<Int?>(null) }
    val focusOffset = if (assetsGroupTop != null && rowOffsetInGroup != null) {
        assetsGroupTop!! + rowOffsetInGroup!!
    } else null

    LaunchedEffect(focusedAssetFilename, focusOffset) {
        val offset = focusOffset ?: return@LaunchedEffect
        if (!focusHandled) {
            scrollState.scrollTo(offset)
            focusHandled = true
        }
    }

    RoutingEditorFrame(
        embedded = embedded,
        title = textResource(R.string.assets),
        onBack = onBack,
        actions = {},
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("assets:list")
                    .padding(horizontal = spacing.md)
                    .padding(
                        top = spacing.md,
                        bottom = if (embedded) spacing.xl else spacing.xl + yaxcNavigationBarBottomPadding(),
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = textResource(R.string.assetsScreenLead),
                    style = MaterialTheme.typography.bodyLarge,
                    color = YaxcTheme.extendedColors.textMuted,
                )

                GeoResourcesProviderSelector(
                    selectedProvider = selectedGeoProvider,
                    customGeoIpUrl = customGeoIpUrl,
                    customGeoSiteUrl = customGeoSiteUrl,
                    onProviderSelected = onGeoProviderSelected,
                    onCustomGeoIpUrlChange = onCustomGeoIpUrlChange,
                    onCustomGeoSiteUrlChange = onCustomGeoSiteUrlChange,
                    onApplyCustomGeoUrls = onApplyCustomGeoUrls,
                )

                YaxcCard(
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        if (focusedAssetFilename != null && !focusHandled) {
                            assetsGroupTop = coordinates.positionInParent().y.roundToInt()
                        }
                    },
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    AssetRow(
                        state = geoIpState,
                        onPrimaryAction = onGeoIpDownload,
                        onSecondaryAction = onGeoIpPick,
                        onDelete = onGeoIpDelete,
                        modifier = Modifier.testTag("asset:geoip.dat").onGloballyPositioned { coordinates ->
                            if (focusedAssetFilename == "geoip.dat" && !focusHandled) {
                                rowOffsetInGroup = coordinates.positionInParent().y.roundToInt()
                            }
                        },
                    )
                    YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AssetRow(
                        state = geoSiteState,
                        onPrimaryAction = onGeoSiteDownload,
                        onSecondaryAction = onGeoSitePick,
                        onDelete = onGeoSiteDelete,
                        modifier = Modifier.testTag("asset:geosite.dat").onGloballyPositioned { coordinates ->
                            if (focusedAssetFilename == "geosite.dat" && !focusHandled) {
                                rowOffsetInGroup = coordinates.positionInParent().y.roundToInt()
                            }
                        },
                    )
                    YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AssetRow(
                        state = antifilterState,
                        onPrimaryAction = onAntifilterDownload,
                        onSecondaryAction = onAntifilterPick,
                        onDelete = onAntifilterDelete,
                    )
                    YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    AssetRow(
                        state = xrayCoreState,
                        onPrimaryAction = onXrayCorePick,
                        onSecondaryAction = null,
                        onDelete = onXrayCoreDelete,
                        primaryIcon = Icons.Outlined.FileOpen,
                    )
                }
            }
        }
    }
}

@Composable
private fun AssetRow(
    state: AssetCardState,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: (() -> Unit)?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    primaryIcon: ImageVector = Icons.Outlined.Download,
) {
    val spacing = YaxcTheme.spacing

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = YaxcTheme.extendedColors.textMuted,
                )
                state.details?.takeIf { it.isNotBlank() }?.let { details ->
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = YaxcTheme.extendedColors.textMuted,
                    )
                }
                state.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = YaxcTheme.extendedColors.warning,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ActionIcon(
                    icon = primaryIcon,
                    onClick = onPrimaryAction,
                    modifier = Modifier.testTag("asset:primary"),
                )
                onSecondaryAction?.let { secondaryAction ->
                    ActionIcon(
                        icon = Icons.Outlined.FileOpen,
                        onClick = secondaryAction,
                        modifier = Modifier.testTag("asset:pick"),
                    )
                }
                if (state.isInstalled) {
                    ActionIcon(
                        icon = Icons.Outlined.Delete,
                        onClick = onDelete,
                        tint = YaxcTheme.extendedColors.danger,
                        modifier = Modifier.testTag("asset:delete"),
                    )
                }
            }
        }

        if (state.isLoading) {
            LinearProgressIndicator(
                progress = { state.progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun GeoResourcesProviderSelector(
    selectedProvider: Settings.GeoResourcesProvider,
    customGeoIpUrl: String,
    customGeoSiteUrl: String,
    onProviderSelected: (Settings.GeoResourcesProvider) -> Unit,
    onCustomGeoIpUrlChange: (String) -> Unit,
    onCustomGeoSiteUrlChange: (String) -> Unit,
    onApplyCustomGeoUrls: () -> Unit,
) {
    val spacing = YaxcTheme.spacing

    AssetsCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = textResource(R.string.assetsGeoProviderTitle),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = textResource(R.string.assetsGeoProviderLead),
                style = MaterialTheme.typography.bodyMedium,
                color = YaxcTheme.extendedColors.textMuted,
            )
            val providers = listOf(
                Settings.GeoResourcesProvider.RunetFreedom to textResource(R.string.assetsGeoProviderRunetFreedom),
                Settings.GeoResourcesProvider.LoyalSoldier to textResource(R.string.assetsGeoProviderLoyalSoldier),
                Settings.GeoResourcesProvider.Custom to textResource(R.string.assetsGeoProviderCustom),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                providers.forEach { (provider, label) ->
                    GeoProviderButton(
                        label = label,
                        selected = selectedProvider == provider,
                        onClick = { onProviderSelected(provider) },
                    )
                }
            }

            if (selectedProvider == Settings.GeoResourcesProvider.Custom) {
                CustomGeoUrlsEditor(
                    geoIpUrl = customGeoIpUrl,
                    geoSiteUrl = customGeoSiteUrl,
                    onGeoIpUrlChange = onCustomGeoIpUrlChange,
                    onGeoSiteUrlChange = onCustomGeoSiteUrlChange,
                    onApply = onApplyCustomGeoUrls,
                )
            }
        }
    }
}

@Composable
private fun CustomGeoUrlsEditor(
    geoIpUrl: String,
    geoSiteUrl: String,
    onGeoIpUrlChange: (String) -> Unit,
    onGeoSiteUrlChange: (String) -> Unit,
    onApply: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(YaxcTheme.spacing.sm),
    ) {
        Text(
            text = textResource(R.string.assetsGeoCustomLead),
            style = MaterialTheme.typography.bodyMedium,
            color = YaxcTheme.extendedColors.textMuted,
        )
        YaxcTonalTextField(
            value = geoIpUrl,
            onValueChange = onGeoIpUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = textResource(R.string.assetsGeoIpUrlLabel)) },
            singleLine = true,
        )
        YaxcTonalTextField(
            value = geoSiteUrl,
            onValueChange = onGeoSiteUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = textResource(R.string.assetsGeoSiteUrlLabel)) },
            singleLine = true,
        )
        FilledTonalButton(
            onClick = onApply,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(text = textResource(R.string.assetsApplyCustomGeoUrls))
        }
    }
}

@Composable
private fun AssetsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    YaxcCard(
        modifier = modifier,
        contentPadding = YaxcTheme.paddings.section,
        content = content,
    )
}

@Composable
private fun GeoProviderButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLight = yaxcIsLightTheme()
    val selectedContainer = if (isLight) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
    }
    val selectedContent = if (isLight) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }

    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 34.dp),
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 6.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (selected) {
                selectedContainer
            } else {
                yaxcSoftFill(darkAlpha = 0.06f, lightAlpha = 0.55f)
            },
            contentColor = if (selected) {
                selectedContent
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = YaxcTheme.extendedColors.textMuted,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(38.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun textResource(id: Int, vararg args: Any): String {
    return androidx.compose.ui.res.stringResource(id, *args)
}
