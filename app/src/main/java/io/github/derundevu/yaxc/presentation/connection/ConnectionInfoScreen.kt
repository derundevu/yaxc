package io.github.derundevu.yaxc.presentation.connection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.dto.SubscriptionMetadata
import io.github.derundevu.yaxc.helper.HttpHelper
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcGlassPanel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSettingsRow
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcNavigationBarBottomPadding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress

@Immutable
data class ConnectionInfoScreenState(
    val selectedSourceName: String,
    val selectedProfileName: String,
    val selectedSourceMetadata: SubscriptionMetadata?,
    val selectedSourceAutoUpdateMinutes: Int? = null,
    val selectedServerLabel: String,
    val socksAddress: String,
    val socksPort: String,
    val socksUsername: String,
    val socksPassword: String,
    val pingAddress: String,
)

private sealed interface ResolveFieldState {
    data object Empty : ResolveFieldState
    data object Loading : ResolveFieldState
    data class Loaded(val value: String) : ResolveFieldState
    data object Failed : ResolveFieldState
}

private data class ConnectionInfoItem(
    val label: String,
    val value: String,
    val valueColor: Color? = null,
    val modifier: Modifier = Modifier,
    val trailing: (@Composable () -> Unit)? = null,
)

@Composable
fun ConnectionInfoScreen(
    state: ConnectionInfoScreenState,
    onBack: () -> Unit,
) {
    ConnectionInfoScreen(
        state = state,
        onBack = onBack,
        resolveServer = { target ->
            withContext(Dispatchers.IO) {
                InetAddress.getAllByName(target)
                    .mapNotNull { it.hostAddress?.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString(", ")
            }
        },
        resolveExitIp = { address, port, username, password ->
            withContext(Dispatchers.IO) {
                HttpHelper.resolveExitIpViaSocks(
                    socksAddress = address,
                    socksPort = port,
                    socksUsername = username,
                    socksPassword = password,
                )
            }
        },
    )
}

@Composable
internal fun ConnectionInfoScreen(
    state: ConnectionInfoScreenState,
    onBack: () -> Unit,
    resolveServer: suspend (String) -> String,
    resolveExitIp: suspend (
        socksAddress: String,
        socksPort: String,
        socksUsername: String,
        socksPassword: String,
    ) -> String,
) {
    val spacing = YaxcTheme.spacing
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val noValue = textResource(R.string.noValue)
    val checkingLabel = textResource(R.string.editorChecking)
    val resolveFailed = textResource(R.string.mainConnectionResolveFailed)
    val mutedColor = YaxcTheme.extendedColors.textMuted
    val errorColor = MaterialTheme.colorScheme.error

    val trafficUsedValue = state.selectedSourceMetadata
        ?.usedBytes
        ?.let(::formatBytesCompact)
        ?: noValue
    val trafficLimitValue = state.selectedSourceMetadata
        ?.totalBytes
        ?.let { totalBytes ->
            if (totalBytes == 0L) {
                textResource(R.string.mainSubscriptionUnlimited)
            } else {
                formatBytesCompact(totalBytes)
            }
        }
        ?: noValue
    val expiresAtValue = state.selectedSourceMetadata
        ?.expireAtEpochSeconds
        ?.takeIf { it > 0L }
        ?.let(::formatExpiryDateTime)
        ?: noValue
    val daysLeftValue = state.selectedSourceMetadata
        ?.expireAtEpochSeconds
        ?.takeIf { it > 0L }
        ?.let { formatDaysLeftFull(it) }
        ?: noValue
    val autoUpdateMinutes = state.selectedSourceAutoUpdateMinutes
        ?: state.selectedSourceMetadata?.updateIntervalMinutes
    val autoUpdateValue = autoUpdateMinutes
        ?.let { formatAutoUpdateFull(it) }
        ?: noValue

    val resolvedServerState by produceState<ResolveFieldState>(
        initialValue = if (state.selectedServerLabel.trim().let { it.isBlank() || it == noValue }) {
            ResolveFieldState.Empty
        } else {
            ResolveFieldState.Loading
        },
        state.selectedServerLabel,
        noValue,
    ) {
        val target = state.selectedServerLabel.trim()
        value = if (target.isBlank() || target == noValue) {
            ResolveFieldState.Empty
        } else {
            value = ResolveFieldState.Loading
            try {
                val resolved = resolveServer(target).trim()
                if (resolved.isBlank()) ResolveFieldState.Empty else ResolveFieldState.Loaded(resolved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                ResolveFieldState.Failed
            }
        }
    }

    val exitIpState by produceState<ResolveFieldState>(
        initialValue = if (state.socksAddress.trim().isBlank() || state.socksPort.trim().isBlank()) {
            ResolveFieldState.Empty
        } else {
            ResolveFieldState.Loading
        },
        state.socksAddress,
        state.socksPort,
        state.socksUsername,
        state.socksPassword,
    ) {
        val address = state.socksAddress.trim()
        val port = state.socksPort.trim()
        value = if (address.isBlank() || port.isBlank()) {
            ResolveFieldState.Empty
        } else {
            value = ResolveFieldState.Loading
            try {
                val resolved = resolveExitIp(
                    address,
                    port,
                    state.socksUsername.trim(),
                    state.socksPassword,
                ).trim()
                if (resolved.isBlank()) ResolveFieldState.Empty else ResolveFieldState.Loaded(resolved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                ResolveFieldState.Failed
            }
        }
    }

    val overviewItems = listOf(
        ConnectionInfoItem(
            label = textResource(R.string.connectionInfoSourceLabel),
            value = state.selectedSourceName.ifBlank { noValue },
            valueColor = if (state.selectedSourceName.isBlank()) mutedColor else null,
        ),
        ConnectionInfoItem(
            label = textResource(R.string.mainSelectedProfileLabel),
            value = state.selectedProfileName.ifBlank { textResource(R.string.mainNoSelectedProfile) },
            valueColor = if (state.selectedProfileName.isBlank()) mutedColor else null,
        ),
        ConnectionInfoItem(
            label = textResource(R.string.mainServerAddress),
            value = state.selectedServerLabel.ifBlank { noValue },
            valueColor = if (state.selectedServerLabel.isBlank()) mutedColor else null,
        ),
        resolveFieldItem(
            label = textResource(R.string.mainResolvedAddress),
            fieldState = resolvedServerState,
            emptyValue = noValue,
            loadingValue = checkingLabel,
            failedValue = resolveFailed,
            mutedColor = mutedColor,
            errorColor = errorColor,
            testTag = "connection-info:resolved-server",
        ),
        resolveFieldItem(
            label = textResource(R.string.mainExitAddress),
            fieldState = exitIpState,
            emptyValue = noValue,
            loadingValue = checkingLabel,
            failedValue = resolveFailed,
            mutedColor = mutedColor,
            errorColor = errorColor,
            testTag = "connection-info:exit-ip",
        ),
    )

    val subscriptionItems = if (state.selectedSourceMetadata != null || autoUpdateMinutes != null) {
        val metadata = state.selectedSourceMetadata
        buildList<ConnectionInfoItem> {
            add(
                ConnectionInfoItem(
                    label = textResource(R.string.mainSubscriptionTrafficUsed),
                    value = trafficUsedValue,
                    valueColor = if (metadata?.usedBytes == null) mutedColor else null,
                ),
            )
            add(
                ConnectionInfoItem(
                    label = textResource(R.string.mainSubscriptionTrafficLimit),
                    value = trafficLimitValue,
                    valueColor = if (metadata?.totalBytes == null) mutedColor else null,
                ),
            )
            add(
                ConnectionInfoItem(
                    label = textResource(R.string.mainSubscriptionDaysLeft),
                    value = daysLeftValue,
                    valueColor = if (metadata?.expireAtEpochSeconds?.takeIf { it > 0L } == null) mutedColor else null,
                ),
            )
            add(
                ConnectionInfoItem(
                    label = textResource(R.string.mainSubscriptionExpiresAt),
                    value = expiresAtValue,
                    valueColor = if (metadata?.expireAtEpochSeconds?.takeIf { it > 0L } == null) mutedColor else null,
                ),
            )
            add(
                ConnectionInfoItem(
                    label = textResource(R.string.mainSubscriptionAutoUpdate),
                    value = autoUpdateValue,
                    valueColor = if (autoUpdateMinutes == null) mutedColor else null,
                ),
            )
            metadata?.supportUrl?.takeIf { it.isNotBlank() }?.let { supportUrl ->
                add(
                    ConnectionInfoItem(
                        label = textResource(R.string.mainSubscriptionSupportUrl),
                        value = supportUrl,
                    ),
                )
            }
            metadata?.profileWebPageUrl?.takeIf { it.isNotBlank() }?.let { webPageUrl ->
                add(
                    ConnectionInfoItem(
                        label = textResource(R.string.mainSubscriptionWebPage),
                        value = webPageUrl,
                    ),
                )
            }
        }
    } else {
        null
    }

    val hasPassword = state.socksPassword.isNotBlank()
    val passwordValue = when {
        !hasPassword -> noValue
        showPassword -> state.socksPassword
        else -> textResource(R.string.mainConnectionPasswordHidden)
    }
    val proxyItems = listOf(
        ConnectionInfoItem(
            label = textResource(R.string.socksAddress),
            value = state.socksAddress.ifBlank { noValue },
            valueColor = if (state.socksAddress.isBlank()) mutedColor else null,
        ),
        ConnectionInfoItem(
            label = textResource(R.string.socksPort),
            value = state.socksPort.ifBlank { noValue },
            valueColor = if (state.socksPort.isBlank()) mutedColor else null,
        ),
        ConnectionInfoItem(
            label = textResource(R.string.socksUsername),
            value = state.socksUsername.ifBlank { noValue },
            valueColor = if (state.socksUsername.isBlank()) mutedColor else null,
        ),
        ConnectionInfoItem(
            label = textResource(R.string.socksPassword),
            value = passwordValue,
            valueColor = if (!hasPassword || !showPassword) mutedColor else null,
            modifier = Modifier.testTag("connection-info:password"),
            trailing = if (hasPassword) {
                {
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.testTag("connection-info:password-toggle"),
                    ) {
                        Icon(
                            imageVector = if (showPassword) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = textResource(
                                if (showPassword) {
                                    R.string.settingsHidePassword
                                } else {
                                    R.string.settingsShowPassword
                                },
                            ),
                            tint = mutedColor,
                        )
                    }
                }
            } else {
                null
            },
        ),
        ConnectionInfoItem(
            label = textResource(R.string.pingAddress),
            value = state.pingAddress.ifBlank { noValue },
            valueColor = if (state.pingAddress.isBlank()) mutedColor else null,
        ),
    )

    YaxcScaffold(
        topBar = {
            YaxcTopAppBar(
                title = textResource(R.string.mainConnectionInfo),
                onBack = onBack,
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("connection-info:list")
                    .padding(horizontal = spacing.md)
                    .padding(top = spacing.md, bottom = spacing.xl + yaxcNavigationBarBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Text(
                    text = textResource(R.string.connectionInfoScreenLead),
                    style = MaterialTheme.typography.bodyLarge,
                    color = mutedColor,
                )

                ConnectionInfoSection(
                    title = textResource(R.string.connectionInfoOverviewSection),
                    items = overviewItems,
                    hero = true,
                    modifier = Modifier.testTag("connection-info:overview"),
                )

                if (subscriptionItems != null) {
                    ConnectionInfoSection(
                        title = textResource(R.string.connectionInfoSubscriptionSection),
                        items = subscriptionItems,
                        modifier = Modifier.testTag("connection-info:subscription"),
                    )
                }

                ConnectionInfoSection(
                    title = textResource(R.string.connectionInfoProxySection),
                    items = proxyItems,
                    modifier = Modifier.testTag("connection-info:proxy"),
                )
            }
        }
    }
}

private fun resolveFieldItem(
    label: String,
    fieldState: ResolveFieldState,
    emptyValue: String,
    loadingValue: String,
    failedValue: String,
    mutedColor: Color,
    errorColor: Color,
    testTag: String,
): ConnectionInfoItem {
    return when (fieldState) {
        ResolveFieldState.Empty -> ConnectionInfoItem(
            label = label,
            value = emptyValue,
            valueColor = mutedColor,
            modifier = Modifier.testTag(testTag),
        )
        ResolveFieldState.Loading -> ConnectionInfoItem(
            label = label,
            value = loadingValue,
            valueColor = mutedColor,
            modifier = Modifier.testTag(testTag),
            trailing = {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(16.dp)
                        .testTag("$testTag:loading"),
                    strokeWidth = 2.dp,
                )
            },
        )
        is ResolveFieldState.Loaded -> ConnectionInfoItem(
            label = label,
            value = fieldState.value,
            modifier = Modifier.testTag(testTag),
        )
        ResolveFieldState.Failed -> ConnectionInfoItem(
            label = label,
            value = failedValue,
            valueColor = errorColor,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun ConnectionInfoSection(
    title: String,
    items: List<ConnectionInfoItem>,
    modifier: Modifier = Modifier,
    hero: Boolean = false,
) {
    val spacing = YaxcTheme.spacing
    val rowPadding = PaddingValues(horizontal = 14.dp, vertical = spacing.xs)
    val rows: @Composable () -> Unit = {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                YaxcDivider(modifier = Modifier.padding(horizontal = 14.dp))
            }
            YaxcSettingsRow(
                title = item.label,
                modifier = item.modifier,
                contentPadding = rowPadding,
                trailing = { ConnectionInfoValue(item) },
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = YaxcTheme.extendedColors.textMuted,
            modifier = Modifier.padding(horizontal = spacing.xs),
        )
        if (hero) {
            YaxcGlassPanel(
                modifier = modifier,
                contentPadding = PaddingValues(vertical = 4.dp),
                shadowElevation = 10.dp,
            ) {
                rows()
            }
        } else {
            YaxcCard(modifier = modifier, contentPadding = PaddingValues(vertical = 4.dp)) {
                rows()
            }
        }
    }
}

@Composable
private fun ConnectionInfoValue(item: ConnectionInfoItem) {
    Row(
        modifier = Modifier.layout { measurable, constraints ->
            // The shared row measures trailing content first; leave room for its title.
            val value = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth / 2))
            layout(value.width, value.height) { value.placeRelative(0, 0) }
        },
        horizontalArrangement = Arrangement.spacedBy(YaxcTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionContainer(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = item.value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = item.valueColor ?: MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
            )
        }
        item.trailing?.invoke()
    }
}

@Composable
private fun textResource(id: Int): String {
    return androidx.compose.ui.res.stringResource(id)
}
