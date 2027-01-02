package io.github.derundevu.yaxc.presentation.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.activity.ConfigsActivity
import io.github.derundevu.yaxc.helper.ConfigHelper
import io.github.derundevu.yaxc.helper.LiveRoutingHelper
import io.github.derundevu.yaxc.helper.PingAddressPresets
import io.github.derundevu.yaxc.helper.SubscriptionRefreshScheduler
import io.github.derundevu.yaxc.helper.TransparentProxyHelper
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.YaxcThemeStyle
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcActionLabel
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcCard
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogConfirmButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogDismissButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFlatTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcScaffold
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSettingsRow
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcSwitchRow
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabRow
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTonalTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopAppBar
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcClickable
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcNavigationBarBottomPadding
import io.github.derundevu.yaxc.presentation.designsystem.yaxcThemePreviewColors
import io.github.derundevu.yaxc.service.TProxyService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

@Immutable
data class SettingsFormState(
    val socksAddress: String,
    val socksPort: String,
    val socksUsername: String,
    val socksPassword: String,
    val userAgent: String,
    val xHwid: String,
    val pingAddress: String,
    val pingType: String,
    val pingTimeout: String,
    val refreshLinksInterval: String,
    val bypassLan: Boolean,
    val enableIpV6: Boolean,
    val socksUdp: Boolean,
    val blockQuic: Boolean = false,
    val tun2socks: Boolean,
    val tunOwnerDefense: Boolean,
    val bootAutoStart: Boolean,
    val refreshLinksOnOpen: Boolean,
    val primaryDns: String,
    val secondaryDns: String,
    val primaryDnsV6: String,
    val secondaryDnsV6: String,
    val encryptedDns: String,
    val tunName: String,
    val tunMtu: String,
    val tunAddress: String,
    val tunPrefix: String,
    val tunAddressV6: String,
    val tunPrefixV6: String,
    val hotspotInterface: String,
    val tetheringInterface: String,
    val tproxyAddress: String,
    val tproxyPort: String,
    val tproxyBypassWiFi: String,
    val tproxyAutoConnect: Boolean,
    val tproxyHotspot: Boolean,
    val tproxyTethering: Boolean,
    val transparentProxy: Boolean,
    val languageTag: String,
    val themeStyle: String,
    val liveRoutingHealthInterval: String,
    val killSwitch: Boolean,
) {
    companion object {
        val Saver: Saver<SettingsFormState, Any> = listSaver(
            save = {
                listOf(
                    it.socksAddress,
                    it.socksPort,
                    it.socksUsername,
                    it.socksPassword,
                    it.userAgent,
                    it.pingAddress,
                    it.pingType,
                    it.pingTimeout,
                    it.refreshLinksInterval,
                    it.bypassLan,
                    it.enableIpV6,
                    it.socksUdp,
                    it.tun2socks,
                    it.tunOwnerDefense,
                    it.bootAutoStart,
                    it.refreshLinksOnOpen,
                    it.primaryDns,
                    it.secondaryDns,
                    it.primaryDnsV6,
                    it.secondaryDnsV6,
                    it.tunName,
                    it.tunMtu,
                    it.tunAddress,
                    it.tunPrefix,
                    it.tunAddressV6,
                    it.tunPrefixV6,
                    it.hotspotInterface,
                    it.tetheringInterface,
                    it.tproxyAddress,
                    it.tproxyPort,
                    it.tproxyBypassWiFi,
                    it.tproxyAutoConnect,
                    it.tproxyHotspot,
                    it.tproxyTethering,
                    it.transparentProxy,
                    it.languageTag,
                    it.themeStyle,
                    it.xHwid,
                    it.liveRoutingHealthInterval,
                    it.killSwitch,
                    it.encryptedDns,
                    it.blockQuic,
                )
            },
            restore = { values ->
                SettingsFormState(
                    socksAddress = values[0] as String,
                    socksPort = values[1] as String,
                    socksUsername = values[2] as String,
                    socksPassword = values[3] as String,
                    userAgent = values[4] as String,
                    xHwid = values.getOrNull(37) as? String ?: "",
                    pingAddress = values[5] as String,
                    pingType = values.getOrNull(6) as? String ?: Settings.PingType.Get.value,
                    pingTimeout = values[7] as String,
                    refreshLinksInterval = values[8] as String,
                    bypassLan = values[9] as Boolean,
                    enableIpV6 = values[10] as Boolean,
                    socksUdp = values[11] as Boolean,
                    tun2socks = values[12] as Boolean,
                    tunOwnerDefense = values.getOrNull(13) as? Boolean ?: false,
                    bootAutoStart = values.getOrNull(14) as? Boolean ?: false,
                    refreshLinksOnOpen = values.getOrNull(15) as? Boolean ?: false,
                    primaryDns = values.getOrNull(16) as? String ?: "",
                    secondaryDns = values.getOrNull(17) as? String ?: "",
                    primaryDnsV6 = values.getOrNull(18) as? String ?: "",
                    secondaryDnsV6 = values.getOrNull(19) as? String ?: "",
                    encryptedDns = values.getOrNull(40) as? String ?: "",
                    tunName = values.getOrNull(20) as? String ?: "",
                    tunMtu = values.getOrNull(21) as? String ?: "",
                    tunAddress = values.getOrNull(22) as? String ?: "",
                    tunPrefix = values.getOrNull(23) as? String ?: "",
                    tunAddressV6 = values.getOrNull(24) as? String ?: "",
                    tunPrefixV6 = values.getOrNull(25) as? String ?: "",
                    hotspotInterface = values.getOrNull(26) as? String ?: "",
                    tetheringInterface = values.getOrNull(27) as? String ?: "",
                    tproxyAddress = values.getOrNull(28) as? String ?: "",
                    tproxyPort = values.getOrNull(29) as? String ?: "",
                    tproxyBypassWiFi = values.getOrNull(30) as? String ?: "",
                    tproxyAutoConnect = values.getOrNull(31) as? Boolean ?: false,
                    tproxyHotspot = values.getOrNull(32) as? Boolean ?: false,
                    tproxyTethering = values.getOrNull(33) as? Boolean ?: false,
                    transparentProxy = values.getOrNull(34) as? Boolean ?: false,
                    languageTag = values.getOrNull(35) as? String ?: "system",
                    themeStyle = values.getOrNull(36) as? String ?: io.github.derundevu.yaxc.presentation.designsystem.YaxcThemeStyle.System.value,
                    liveRoutingHealthInterval = values.getOrNull(38) as? String
                        ?: Settings.DEFAULT_LIVE_ROUTING_HEALTH_INTERVAL_SECONDS.toString(),
                    killSwitch = values.getOrNull(39) as? Boolean ?: false,
                    blockQuic = values.getOrNull(41) as? Boolean ?: false,
                )
            },
        )

        fun from(settings: Settings) = SettingsFormState(
            socksAddress = settings.socksAddress,
            socksPort = settings.socksPort,
            socksUsername = settings.socksUsername,
            socksPassword = settings.socksPassword,
            userAgent = settings.userAgent,
            xHwid = settings.xHwid,
            pingAddress = settings.pingAddress,
            pingType = settings.pingType.value,
            pingTimeout = settings.pingTimeout.toString(),
            refreshLinksInterval = settings.refreshLinksIntervalMinutes.toString(),
            bypassLan = settings.bypassLan,
            enableIpV6 = settings.enableIpV6,
            socksUdp = settings.socksUdp,
            blockQuic = settings.blockQuic,
            tun2socks = settings.tun2socks,
            tunOwnerDefense = settings.tunOwnerDefense,
            bootAutoStart = settings.bootAutoStart,
            refreshLinksOnOpen = settings.refreshLinksOnOpen,
            primaryDns = settings.primaryDns,
            secondaryDns = settings.secondaryDns,
            primaryDnsV6 = settings.primaryDnsV6,
            secondaryDnsV6 = settings.secondaryDnsV6,
            encryptedDns = settings.encryptedDns,
            tunName = settings.tunName,
            tunMtu = settings.tunMtu.toString(),
            tunAddress = settings.tunAddress,
            tunPrefix = settings.tunPrefix.toString(),
            tunAddressV6 = settings.tunAddressV6,
            tunPrefixV6 = settings.tunPrefixV6.toString(),
            hotspotInterface = settings.hotspotInterface,
            tetheringInterface = settings.tetheringInterface,
            tproxyAddress = settings.tproxyAddress,
            tproxyPort = settings.tproxyPort.toString(),
            tproxyBypassWiFi = settings.tproxyBypassWiFi.joinToString(", "),
            tproxyAutoConnect = settings.tproxyAutoConnect,
            tproxyHotspot = settings.tproxyHotspot,
            tproxyTethering = settings.tproxyTethering,
            transparentProxy = settings.transparentProxy,
            languageTag = settings.languageTag,
            themeStyle = settings.themeStyle.value,
            liveRoutingHealthInterval = settings.liveRoutingHealthIntervalSeconds.toString(),
            killSwitch = settings.killSwitch,
        )
    }
}

private val SettingsDraftSaver = Saver<SettingsFormState?, Any>(
    save = { form -> form?.let { with(SettingsFormState.Saver) { save(it) } } },
    restore = SettingsFormState.Saver::restore,
)

@Composable
internal fun SettingsEditor(
    onBack: (() -> Unit)? = null,
    onApplied: ((appearanceChanged: Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val feedback = LocalYaxcFeedback.current
    val settings = remember(context) { Settings(context.applicationContext) }
    val editor = remember(context, settings, feedback) { SettingsEditorActions(context, settings, feedback) }
    val scope = LocalLifecycleOwner.current.lifecycleScope
    val focus = LocalFocusManager.current
    val finishApply by rememberUpdatedState(onApplied)
    var savedForm by remember(settings) { mutableStateOf(SettingsFormState.from(settings)) }
    var draft by rememberSaveable(stateSaver = SettingsDraftSaver) { mutableStateOf<SettingsFormState?>(null) }
    var tunRoutes by remember(settings) { mutableStateOf(settings.tunRoutes.toList()) }
    val formState = draft ?: savedForm
    val embedded = onBack == null

    if (embedded) {
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            savedForm = SettingsFormState.from(settings)
            tunRoutes = settings.tunRoutes.toList()
        }
    }

    SettingsAppearanceHost { captureAppearance ->
        SettingsScreen(
            formState = formState,
            generatedXHwid = settings.generatedXHwid,
            tunRoutes = tunRoutes,
            onFormStateChange = { edited ->
                if (editor.validateKillSwitch(edited)) draft = edited.takeUnless { it == savedForm }
            },
            onTunRoutesSave = { routes ->
                tunRoutes = routes.sorted()
                settings.tunRoutes = routes.toSet()
            },
            onBack = onBack,
            onSave = {
                editor.applySettings(formState, scope, embedded, captureAppearance) { appearanceChanged ->
                    if (draft == null || draft == formState) {
                        draft = null
                        if (embedded) focus.clearFocus()
                    }
                    savedForm = SettingsFormState.from(settings)
                    finishApply?.invoke(appearanceChanged)
                }
            },
            onSystemVpnSettings = editor::openSystemVpnSettings,
            onOpenCoreDns = { context.startActivity(ConfigsActivity.openDns(context)) },
            saveEnabled = !editor.isApplying && (!embedded || draft != null),
        )
    }
}

private class SettingsEditorActions(
    private val context: Context,
    private val settings: Settings,
    private val feedback: YaxcFeedbackState,
) {
    var isApplying by mutableStateOf(false)
        private set

    fun validateKillSwitch(formState: SettingsFormState): Boolean {
        if (formState.killSwitch && (formState.transparentProxy || !formState.tun2socks)) {
            feedback.show(context.getString(R.string.settingsKillSwitchRequiresVpn), FeedbackKind.Warning)
            return false
        }
        return true
    }

    fun applySettings(
        formState: SettingsFormState,
        scope: CoroutineScope,
        embedded: Boolean,
        captureAppearance: suspend (localeTag: String?) -> Unit,
        onApplied: (appearanceChanged: Boolean) -> Unit,
    ) {
        if (isApplying || !validateKillSwitch(formState)) return

        if (formState.transparentProxy && !settings.xrayCoreFile().exists()) {
            feedback.show(context.getString(R.string.installAssetsFirst), FeedbackKind.Warning)
            return
        }

        val pingTimeout = formState.pingTimeout.toIntOrNull()
            ?: return showInvalidNumber(R.string.pingTimeout)
        val refreshLinksIntervalMinutes = formState.refreshLinksInterval.toIntOrNull()
            ?: return showInvalidNumber(R.string.refreshLinksInterval)
        val healthIntervalSeconds = formState.liveRoutingHealthInterval.toIntOrNull()
        if (healthIntervalSeconds == null ||
            healthIntervalSeconds !in Settings.MIN_LIVE_ROUTING_HEALTH_INTERVAL_SECONDS..Settings.MAX_LIVE_ROUTING_HEALTH_INTERVAL_SECONDS
        ) {
            feedback.show(
                context.getString(
                    R.string.liveRoutingHealthIntervalInvalid,
                    Settings.MIN_LIVE_ROUTING_HEALTH_INTERVAL_SECONDS,
                    Settings.MAX_LIVE_ROUTING_HEALTH_INTERVAL_SECONDS,
                ),
                FeedbackKind.Warning,
            )
            return
        }
        val tunMtu = formState.tunMtu.toIntOrNull()
            ?: return showInvalidNumber(R.string.tunMtu)
        val tunPrefix = formState.tunPrefix.toIntOrNull()
            ?: return showInvalidNumber(R.string.tunPrefix)
        val tunPrefixV6 = formState.tunPrefixV6.toIntOrNull()
            ?: return showInvalidNumber(R.string.tunPrefixV6)
        val tproxyPort = formState.tproxyPort.toIntOrNull()
            ?: return showInvalidNumber(R.string.tproxyPort)

        val oldSocksAddress = settings.socksAddress
        val oldSocksPort = settings.socksPort
        val oldSocksUsername = settings.socksUsername
        val oldSocksPassword = settings.socksPassword
        val oldPrimaryDns = settings.primaryDns
        val oldSecondaryDns = settings.secondaryDns
        val oldEncryptedDns = settings.encryptedDns.trim()
        val oldBypassLan = settings.bypassLan
        val oldEnableIpV6 = settings.enableIpV6
        val oldPrimaryDnsV6 = settings.primaryDnsV6
        val oldSecondaryDnsV6 = settings.secondaryDnsV6
        val oldSocksUdp = settings.socksUdp
        val oldBlockQuic = settings.blockQuic
        val oldTun2socks = settings.tun2socks
        val oldKillSwitch = settings.killSwitch
        val oldTunOwnerDefense = settings.tunOwnerDefense
        val oldTunName = settings.tunName
        val oldTunMtu = settings.tunMtu
        val oldTunAddress = settings.tunAddress
        val oldTunPrefix = settings.tunPrefix
        val oldTunAddressV6 = settings.tunAddressV6
        val oldTunPrefixV6 = settings.tunPrefixV6
        val oldHotspotInterface = settings.hotspotInterface
        val oldTetheringInterface = settings.tetheringInterface
        val oldTproxyAddress = settings.tproxyAddress
        val oldTproxyPort = settings.tproxyPort
        val oldTproxyBypassWiFi = settings.tproxyBypassWiFi
        val oldTproxyAutoConnect = settings.tproxyAutoConnect
        val oldTproxyHotspot = settings.tproxyHotspot
        val oldTproxyTethering = settings.tproxyTethering
        val oldTransparentProxy = settings.transparentProxy
        val oldLanguageTag = settings.languageTag
        val oldThemeStyle = settings.themeStyle
        val oldPingAddress = settings.pingAddress.trim()
        val oldHealthIntervalSeconds = settings.liveRoutingHealthIntervalSeconds

        val newSocksAddress = formState.socksAddress.trim()
        val newSocksPort = formState.socksPort.trim()
        val newSocksUsername = formState.socksUsername.trim()
        val newSocksPassword = formState.socksPassword
        val newUserAgent = formState.userAgent.trim()
        val newXHwid = formState.xHwid.trim().ifBlank { settings.generatedXHwid }
        val newPingAddress = formState.pingAddress.trim()
        val newPingType = Settings.PingType.fromValue(formState.pingType)
        val newPrimaryDns = formState.primaryDns.trim()
        val newSecondaryDns = formState.secondaryDns.trim()
        val newPrimaryDnsV6 = formState.primaryDnsV6.trim()
        val newSecondaryDnsV6 = formState.secondaryDnsV6.trim()
        val newEncryptedDns = formState.encryptedDns.trim()
        val newTunName = formState.tunName.trim()
        val newTunAddress = formState.tunAddress.trim()
        val newTunAddressV6 = formState.tunAddressV6.trim()
        val newHotspotInterface = formState.hotspotInterface.trim()
        val newTetheringInterface = formState.tetheringInterface.trim()
        val newTproxyAddress = formState.tproxyAddress.trim()
        val newLanguageTag = formState.languageTag.trim().ifBlank { "system" }
        val newThemeStyle = YaxcThemeStyle.fromValue(formState.themeStyle)
        val newTproxyBypassWiFi = formState.tproxyBypassWiFi
            .split(",")
            .map(String::trim)
            .filter(String::isNotBlank)
            .toSet()

        if (!isValidIpv4Address(newPrimaryDns)) {
            return showInvalidIpAddress(R.string.primaryDns)
        }
        if (!isValidIpv4Address(newSecondaryDns)) {
            return showInvalidIpAddress(R.string.secondaryDns)
        }
        if (!isValidIpv6Address(newPrimaryDnsV6)) {
            return showInvalidIpAddress(R.string.primaryDnsV6)
        }
        if (!isValidIpv6Address(newSecondaryDnsV6)) {
            return showInvalidIpAddress(R.string.secondaryDnsV6)
        }
        if (newEncryptedDns.isNotEmpty() && ConfigHelper.encryptedDnsResolver(newEncryptedDns) == null) {
            return showInvalidIpAddress(R.string.encryptedDns)
        }

        val vpnSettingsChanged = oldSocksAddress != newSocksAddress ||
                oldSocksPort != newSocksPort ||
                oldSocksUsername != newSocksUsername ||
                oldSocksPassword != newSocksPassword ||
                oldPrimaryDns != newPrimaryDns ||
                oldSecondaryDns != newSecondaryDns ||
                oldEncryptedDns != newEncryptedDns ||
                oldBypassLan != formState.bypassLan ||
                oldEnableIpV6 != formState.enableIpV6 ||
                oldPrimaryDnsV6 != newPrimaryDnsV6 ||
                oldSecondaryDnsV6 != newSecondaryDnsV6 ||
                oldSocksUdp != formState.socksUdp ||
                oldBlockQuic != formState.blockQuic ||
                oldTun2socks != formState.tun2socks ||
                oldKillSwitch != formState.killSwitch ||
                oldTunOwnerDefense != formState.tunOwnerDefense ||
                oldTunName != newTunName ||
                oldTunMtu != tunMtu ||
                oldTunAddress != newTunAddress ||
                oldTunPrefix != tunPrefix ||
                oldTunAddressV6 != newTunAddressV6 ||
                oldTunPrefixV6 != tunPrefixV6 ||
                oldHotspotInterface != newHotspotInterface ||
                oldTetheringInterface != newTetheringInterface ||
                oldTproxyAddress != newTproxyAddress ||
                oldTproxyPort != tproxyPort ||
                oldTproxyBypassWiFi != newTproxyBypassWiFi ||
                oldTproxyAutoConnect != formState.tproxyAutoConnect ||
                oldTproxyHotspot != formState.tproxyHotspot ||
                oldTproxyTethering != formState.tproxyTethering ||
                oldTransparentProxy != formState.transparentProxy

        val restartService = vpnSettingsChanged && TProxyService.isActive()
        val languageChanged = oldLanguageTag != newLanguageTag
        val appearanceChanged = languageChanged || oldThemeStyle != newThemeStyle

        isApplying = true
        scope.launch {
            // The embedded editor does not return through MainActivity.onResume().
            if (embedded && formState.transparentProxy && !oldTransparentProxy) {
                withContext(Dispatchers.IO) { TransparentProxyHelper(context, settings).install() }
            }
            if (appearanceChanged) captureAppearance(newLanguageTag.takeIf { languageChanged })
            settings.socksAddress = newSocksAddress
            settings.socksPort = newSocksPort
            settings.socksUsername = newSocksUsername
            settings.socksPassword = newSocksPassword
            settings.userAgent = newUserAgent
            settings.xHwid = newXHwid
            settings.pingAddress = newPingAddress
            settings.pingType = newPingType
            settings.pingTimeout = pingTimeout
            settings.refreshLinksIntervalMinutes = refreshLinksIntervalMinutes
            settings.liveRoutingHealthIntervalSeconds = healthIntervalSeconds
            settings.bypassLan = formState.bypassLan
            settings.enableIpV6 = formState.enableIpV6
            settings.socksUdp = formState.socksUdp
            settings.blockQuic = formState.blockQuic
            settings.tun2socks = formState.tun2socks
            settings.killSwitch = formState.killSwitch
            settings.tunOwnerDefense = formState.tunOwnerDefense
            settings.bootAutoStart = formState.bootAutoStart
            settings.refreshLinksOnOpen = formState.refreshLinksOnOpen
            settings.primaryDns = newPrimaryDns
            settings.secondaryDns = newSecondaryDns
            settings.primaryDnsV6 = newPrimaryDnsV6
            settings.secondaryDnsV6 = newSecondaryDnsV6
            settings.encryptedDns = newEncryptedDns
            settings.tunName = newTunName
            settings.tunMtu = tunMtu
            settings.tunAddress = newTunAddress
            settings.tunPrefix = tunPrefix
            settings.tunAddressV6 = newTunAddressV6
            settings.tunPrefixV6 = tunPrefixV6
            settings.hotspotInterface = newHotspotInterface
            settings.tetheringInterface = newTetheringInterface
            settings.tproxyAddress = newTproxyAddress
            settings.tproxyPort = tproxyPort
            settings.tproxyBypassWiFi = newTproxyBypassWiFi
            settings.tproxyAutoConnect = formState.tproxyAutoConnect
            settings.tproxyHotspot = formState.tproxyHotspot
            settings.tproxyTethering = formState.tproxyTethering
            settings.transparentProxy = formState.transparentProxy
            settings.languageTag = newLanguageTag
            settings.themeStyle = newThemeStyle
            SubscriptionRefreshScheduler.sync(context, settings)

            if (restartService) {
                TProxyService.restart(context)
            } else if ((oldPingAddress != settings.pingAddress.trim() ||
                    oldHealthIntervalSeconds != healthIntervalSeconds) &&
                settings.selectedProfile == LiveRoutingHelper.CONNECTION_PROFILE_ID && TProxyService.isActive()
            ) {
                val healthEnabled = withContext(Dispatchers.IO) {
                    runCatching { LiveRoutingHelper.decode(settings.liveRoutingPlan).groups.any { it.checkAvailability } }
                        .getOrDefault(false)
                }
                if (healthEnabled && TProxyService.isActive()) TProxyService.applyRouting(context)
            }

            onApplied(appearanceChanged)
            // Commit the draft before the locale configuration reaches the visible editor.
            if (languageChanged) AppCompatDelegate.setApplicationLocales(settings.appLocales())
        }.invokeOnCompletion { isApplying = false }
    }

    fun openSystemVpnSettings() {
        try {
            context.startActivity(Intent(android.provider.Settings.ACTION_VPN_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                feedback.show(context.getString(R.string.settingsSystemVpnUnavailable), FeedbackKind.Warning)
            }
        }
    }

    private fun showInvalidNumber(labelRes: Int) {
        feedback.show(
            context.getString(R.string.invalidNumberValue, context.getString(labelRes)),
            FeedbackKind.Warning,
        )
    }

    private fun showInvalidIpAddress(labelRes: Int) {
        feedback.show(
            context.getString(R.string.invalidIpAddressValue, context.getString(labelRes)),
            FeedbackKind.Warning,
        )
    }

    private fun isValidIpv4Address(value: String): Boolean {
        if (value.isBlank()) return false
        val parts = value.split('.')
        if (parts.size != 4) return false
        if (parts.any { it.isBlank() || (it.length > 1 && it.startsWith('0')) }) return false
        if (parts.any { part -> part.toIntOrNull()?.let { it in 0..255 } != true }) return false
        return parseAddress(value) is Inet4Address
    }

    private fun isValidIpv6Address(value: String): Boolean {
        if (value.isBlank() || ':' !in value) return false
        return parseAddress(value) is Inet6Address
    }

    private fun parseAddress(value: String): InetAddress? {
        return runCatching { InetAddress.getByName(value) }.getOrNull()
    }
}

private enum class SettingsTab(val titleRes: Int) {
    Basic(R.string.settingsTabBasic),
    Advanced(R.string.settingsTabAdvanced),
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun SettingsScreen(
    formState: SettingsFormState,
    generatedXHwid: String,
    tunRoutes: List<String>,
    onFormStateChange: (SettingsFormState) -> Unit,
    onTunRoutesSave: (List<String>) -> Unit,
    onBack: (() -> Unit)?,
    onSave: () -> Unit,
    onSystemVpnSettings: () -> Unit,
    onOpenCoreDns: () -> Unit,
    saveEnabled: Boolean = true,
) {
    val spacing = YaxcTheme.spacing
    var selectedTab by rememberSaveable { mutableStateOf(SettingsTab.Basic) }
    var showTunRoutesDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showPingTypeDialog by rememberSaveable { mutableStateOf(false) }
    var showPingPresetDialog by rememberSaveable { mutableStateOf(false) }
    var showDnsPresetDialog by rememberSaveable { mutableStateOf(false) }
    var tunRoutesDraft by rememberSaveable { mutableStateOf(tunRoutes.joinToString("\n")) }

    if (showTunRoutesDialog) {
        YaxcDialog(
            onDismissRequest = { showTunRoutesDialog = false },
            header = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = textResource(R.string.tunRoutes),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            confirmButton = {
                YaxcDialogConfirmButton(
                    text = textResource(R.string.save),
                    modifier = Modifier.yaxcDialogAction(),
                    onClick = {
                        val routes = tunRoutesDraft.lines()
                            .map(String::trim)
                            .filter(String::isNotBlank)
                        onTunRoutesSave(routes)
                        showTunRoutesDialog = false
                    },
                )
            },
            dismissButton = {
                YaxcDialogDismissButton(
                    text = textResource(R.string.close),
                    onClick = { showTunRoutesDialog = false },
                    modifier = Modifier.yaxcDialogAction(initialFocus = true),
                )
            },
        ) {
            YaxcTonalTextField(
                value = tunRoutesDraft,
                onValueChange = { tunRoutesDraft = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 8,
                maxLines = 12,
            )
        }
    }

    if (showLanguageDialog) {
        YaxcDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = textResource(R.string.settingsLanguageTitle),
            confirmButton = {
                YaxcDialogDismissButton(
                    text = textResource(R.string.close),
                    onClick = { showLanguageDialog = false },
                    modifier = Modifier.yaxcDialogAction(),
                )
            },
        ) {
            Column {
                YaxcDialogOption(
                    title = textResource(R.string.settingsLanguageSystem),
                    selected = formState.languageTag == "system",
                    initialFocus = formState.languageTag != "en" && formState.languageTag != "ru",
                    onClick = {
                        onFormStateChange(formState.copy(languageTag = "system"))
                        showLanguageDialog = false
                    },
                    leading = {
                        Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(24.dp))
                    },
                )
                YaxcDivider()
                YaxcDialogOption(
                    title = textResource(R.string.settingsLanguageEnglish),
                    selected = formState.languageTag == "en",
                    onClick = {
                        onFormStateChange(formState.copy(languageTag = "en"))
                        showLanguageDialog = false
                    },
                    leading = { LanguageFlag(R.drawable.ic_flag_gb) },
                )
                YaxcDivider()
                YaxcDialogOption(
                    title = textResource(R.string.settingsLanguageRussian),
                    selected = formState.languageTag == "ru",
                    onClick = {
                        onFormStateChange(formState.copy(languageTag = "ru"))
                        showLanguageDialog = false
                    },
                    leading = { LanguageFlag(R.drawable.ic_flag_ru) },
                )
            }
        }
    }

    if (showThemeDialog) {
        YaxcDialog(
            onDismissRequest = { showThemeDialog = false },
            title = textResource(R.string.settingsThemeTitle),
            confirmButton = {
                YaxcDialogDismissButton(
                    text = textResource(R.string.close),
                    onClick = { showThemeDialog = false },
                    modifier = Modifier.yaxcDialogAction(),
                )
            },
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                val selectedStyle = YaxcThemeStyle.fromValue(formState.themeStyle)
                YaxcThemeStyle.entries.forEachIndexed { index, style ->
                    if (index > 0) YaxcDivider()
                    val titleRes = when (style) {
                        YaxcThemeStyle.System -> R.string.settingsThemeSystem
                        YaxcThemeStyle.MidnightBlue -> R.string.settingsThemeMidnightBlue
                        YaxcThemeStyle.Graphite -> R.string.settingsThemeGraphite
                        YaxcThemeStyle.Mint -> R.string.settingsThemeMint
                        YaxcThemeStyle.LightSlate -> R.string.settingsThemeLightSlate
                    }
                    YaxcDialogOption(
                        title = textResource(titleRes),
                        selected = style == selectedStyle,
                        onClick = {
                            onFormStateChange(formState.copy(themeStyle = style.value))
                            showThemeDialog = false
                        },
                        leading = { ThemeSwatch(style) },
                    )
                }
            }
        }
    }

    val formContent: @Composable (Modifier) -> Unit = { modifier ->
        val television = isYaxcTv()
        val tabBar: @Composable (Modifier) -> Unit = { tabModifier ->
            YaxcTabRow(
                options = SettingsTab.entries.map { tab ->
                    YaxcTabOption(
                        value = tab,
                        label = textResource(tab.titleRes),
                        testTag = "settings:tab:${tab.name.lowercase()}",
                    )
                },
                selected = selectedTab,
                onSelect = { selectedTab = it },
                modifier = tabModifier.shadow(6.dp, MaterialTheme.shapes.large, clip = false),
            )
        }
        val tabBody: @Composable () -> Unit = {
            when (selectedTab) {
                SettingsTab.Basic -> BasicSettingsTab(
                    formState = formState,
                    generatedXHwid = generatedXHwid,
                    onFormStateChange = onFormStateChange,
                    onLanguageClick = { showLanguageDialog = true },
                    onThemeClick = { showThemeDialog = true },
                    onPingPresetClick = { showPingPresetDialog = true },
                    onPingTypeClick = { showPingTypeDialog = true },
                    onSystemVpnSettings = onSystemVpnSettings,
                )

                SettingsTab.Advanced -> AdvancedSettingsTab(
                    formState = formState,
                    tunRoutes = tunRoutes,
                    onFormStateChange = onFormStateChange,
                    onDnsPresetClick = { showDnsPresetDialog = true },
                    onOpenCoreDns = onOpenCoreDns,
                    onTunRoutesClick = {
                        tunRoutesDraft = tunRoutes.joinToString("\n")
                        showTunRoutesDialog = true
                    },
                )
            }
        }
        if (television) {
            // Keep TV tabs above the scrollable Column so SubcomposeLayout bounds do not block DPAD_DOWN.
            Column(modifier = modifier) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    tabBar(Modifier.widthIn(max = 440.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(top = spacing.xs, bottom = spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    tabBody()
                }
            }
        } else {
            SubcomposeLayout(modifier) { constraints ->
                val sideGap = spacing.lg.roundToPx()
                val topGap = spacing.sm.roundToPx()
                val tabWidth = minOf(440.dp.roundToPx(), (constraints.maxWidth - 2 * sideGap).coerceAtLeast(0))
                val tabs = subcompose("tabs") {
                    tabBar(Modifier)
                }.single().measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = tabWidth))
                val formTop = (topGap + tabs.height).toDp() + spacing.sm
                val form = subcompose("form") {
                    val navBarBottom = yaxcNavigationBarBottomPadding()
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = formTop, bottom = spacing.xl + navBarBottom),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        tabBody()
                    }
                }.single().measure(constraints)
                layout(form.width, form.height) {
                    form.placeRelative(0, 0)
                    tabs.placeRelative((form.width - tabs.width) / 2, topGap)
                }
            }
        }
    }

    if (onBack != null) {
        YaxcScaffold(
            topBar = {
                YaxcTopAppBar(
                    title = textResource(R.string.preferences),
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = onSave, enabled = saveEnabled) {
                            Icon(
                                imageVector = Icons.Outlined.Done,
                                contentDescription = textResource(R.string.save),
                            )
                        }
                    },
                )
            },
        ) {
            formContent(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = spacing.md),
            )
        }
    } else {
        Column(Modifier.fillMaxSize().imePadding()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = textResource(R.string.preferences),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TextButton(onClick = onSave, enabled = saveEnabled) {
                    YaxcActionLabel(Icons.Outlined.Done, textResource(R.string.save))
                }
            }
            Box(Modifier.weight(1f)) {
                formContent(Modifier.fillMaxSize())
            }
        }
    }

    if (showDnsPresetDialog) {
        val selectedPreset = remember(
            formState.primaryDns,
            formState.secondaryDns,
            formState.primaryDnsV6,
            formState.secondaryDnsV6,
            formState.encryptedDns,
        ) { findMatchingDnsPreset(formState) }
        YaxcDialog(
            onDismissRequest = { showDnsPresetDialog = false },
            title = textResource(R.string.settingsDnsPresetTitle),
            confirmButton = {
                YaxcDialogDismissButton(
                    text = textResource(R.string.close),
                    onClick = { showDnsPresetDialog = false },
                    modifier = Modifier.yaxcDialogAction(initialFocus = true),
                )
            },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .testTag("settings:dns-preset-list"),
            ) {
                itemsIndexed(
                    items = popularDnsPresets,
                    key = { _, item -> item.id },
                ) { index, preset ->
                    if (index > 0) YaxcDivider()
                    DnsPresetOption(
                        preset = preset,
                        selected = selectedPreset?.id == preset.id,
                        onClick = {
                            onFormStateChange(formState.withDnsPreset(preset))
                            showDnsPresetDialog = false
                        },
                    )
                }
            }
        }
    }

    if (showPingPresetDialog) {
        val selectedPreset = PingAddressPresets.matching(formState.pingAddress)
        YaxcDialog(
            onDismissRequest = { showPingPresetDialog = false },
            title = textResource(R.string.settingsPingPresetTitle),
            confirmButton = {
                YaxcDialogDismissButton(
                    text = textResource(R.string.close),
                    onClick = { showPingPresetDialog = false },
                    modifier = Modifier.yaxcDialogAction(initialFocus = true),
                )
            },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    .testTag("settings:ping-preset-list"),
            ) {
                itemsIndexed(PingAddressPresets.popular, key = { _, item -> item.id }) { index, preset ->
                    if (index > 0) YaxcDivider()
                    val selected = selectedPreset == preset
                    YaxcDialogOption(
                        selected = selected,
                        onClick = {
                            onFormStateChange(formState.copy(pingAddress = preset.url))
                            showPingPresetDialog = false
                        },
                        modifier = Modifier.testTag("settings:ping-preset:${preset.id}"),
                        initialFocus = false,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(text = preset.provider, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = preset.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) LocalContentColor.current else YaxcTheme.extendedColors.textMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPingTypeDialog) {
        YaxcDialog(
            onDismissRequest = { showPingTypeDialog = false },
            title = textResource(R.string.pingType),
            confirmButton = {
                YaxcDialogDismissButton(
                    text = textResource(R.string.close),
                    onClick = { showPingTypeDialog = false },
                    modifier = Modifier.yaxcDialogAction(),
                )
            },
        ) {
            Column {
                YaxcDialogOption(
                    title = textResource(R.string.pingTypeHead),
                    selected = formState.pingType == Settings.PingType.Head.value,
                    initialFocus = formState.pingType != Settings.PingType.Get.value && formState.pingType != Settings.PingType.Tcp.value,
                    onClick = {
                        onFormStateChange(formState.copy(pingType = Settings.PingType.Head.value))
                        showPingTypeDialog = false
                    },
                )
                YaxcDivider()
                YaxcDialogOption(
                    title = textResource(R.string.pingTypeGet),
                    selected = formState.pingType == Settings.PingType.Get.value,
                    onClick = {
                        onFormStateChange(formState.copy(pingType = Settings.PingType.Get.value))
                        showPingTypeDialog = false
                    },
                )
                YaxcDivider()
                YaxcDialogOption(
                    title = textResource(R.string.pingTypeTcp),
                    selected = formState.pingType == Settings.PingType.Tcp.value,
                    onClick = {
                        onFormStateChange(formState.copy(pingType = Settings.PingType.Tcp.value))
                        showPingTypeDialog = false
                    },
                )
            }
        }
    }
}

@Composable
private fun BasicSettingsTab(
    formState: SettingsFormState,
    generatedXHwid: String,
    onFormStateChange: (SettingsFormState) -> Unit,
    onLanguageClick: () -> Unit,
    onThemeClick: () -> Unit,
    onPingPresetClick: () -> Unit,
    onPingTypeClick: () -> Unit,
    onSystemVpnSettings: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    val feedback = LocalYaxcFeedback.current
    val resources = LocalResources.current
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val copyToClipboard: (Int, String) -> Unit = { labelRes, value ->
        clipboardManager.setText(AnnotatedString(value))
        feedback.show(
            resources.getString(R.string.settingsValueCopied, resources.getString(labelRes)),
            FeedbackKind.Success,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(YaxcTheme.spacing.md)) {
        SettingsGroup(title = textResource(R.string.settingsLanguageSection)) {
            SettingsRow(
                title = textResource(R.string.settingsLanguageTitle),
                subtitle = textResource(R.string.settingsLanguageLead),
                value = textResource(
                    if (formState.languageTag == "system") {
                        R.string.settingsLanguageOptionSystemShort
                    } else if (formState.languageTag == "ru") {
                        R.string.settingsLanguageOptionRuShort
                    } else {
                        R.string.settingsLanguageOptionEnShort
                    }
                ),
                icon = Icons.Outlined.Language,
                position = SettingsCardPosition.Top,
                onClick = onLanguageClick,
            )
            SettingsDivider()
            SettingsRow(
                title = textResource(R.string.settingsThemeTitle),
                subtitle = textResource(R.string.settingsThemeLead),
                value = textResource(
                    when (formState.themeStyle) {
                        YaxcThemeStyle.MidnightBlue.value -> R.string.settingsThemeMidnightBlueShort
                        YaxcThemeStyle.Graphite.value -> R.string.settingsThemeGraphiteShort
                        YaxcThemeStyle.Mint.value -> R.string.settingsThemeMintShort
                        YaxcThemeStyle.LightSlate.value -> R.string.settingsThemeLightSlateShort
                        else -> R.string.settingsThemeSystemShort
                    }
                ),
                icon = Icons.Outlined.Tune,
                position = SettingsCardPosition.Bottom,
                onClick = onThemeClick,
            )
        }

        // Option 2 (flat inline inputs inside card) for comparison
        SettingsGroup(title = textResource(R.string.settingsSectionConnection)) {
            SettingsTextField(
                label = textResource(R.string.socksAddress),
                value = formState.socksAddress,
                onValueChange = { onFormStateChange(formState.copy(socksAddress = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.socksPort),
                value = formState.socksPort,
                onValueChange = { onFormStateChange(formState.copy(socksPort = it)) },
                keyboardType = KeyboardType.Number,
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.socksUsername),
                value = formState.socksUsername,
                onValueChange = { onFormStateChange(formState.copy(socksUsername = it)) },
                helperText = textResource(R.string.settingsSocksUsernameLead),
                trailingContent = {
                    SettingsFieldIconAction(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = textResource(R.string.settingsCopyUsername),
                        onClick = { copyToClipboard(R.string.socksUsername, formState.socksUsername) },
                    )
                },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.socksPassword),
                value = formState.socksPassword,
                onValueChange = { onFormStateChange(formState.copy(socksPassword = it)) },
                keyboardType = KeyboardType.Password,
                isPassword = !passwordVisible,
                helperText = textResource(R.string.settingsSocksPasswordLead),
                trailingContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        SettingsFieldIconAction(
                            imageVector = if (passwordVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = textResource(
                                if (passwordVisible) {
                                    R.string.settingsHidePassword
                                } else {
                                    R.string.settingsShowPassword
                                }
                            ),
                            onClick = { passwordVisible = !passwordVisible },
                        )
                        SettingsFieldIconAction(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = textResource(R.string.settingsCopyPassword),
                            onClick = { copyToClipboard(R.string.socksPassword, formState.socksPassword) },
                        )
                    }
                },
            )
        }

        SettingsGroup(title = textResource(R.string.settingsSectionResources)) {
            SettingsTextField(
                label = textResource(R.string.settingsUserAgent),
                value = formState.userAgent,
                onValueChange = { onFormStateChange(formState.copy(userAgent = it)) },
                helperText = textResource(R.string.settingsUserAgentLead),
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.settingsXHwid),
                value = formState.xHwid,
                onValueChange = { onFormStateChange(formState.copy(xHwid = it)) },
                helperText = textResource(R.string.settingsXHwidLead),
                trailingContent = {
                    SettingsFieldIconAction(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = textResource(R.string.settingsResetXHwid),
                        onClick = { onFormStateChange(formState.copy(xHwid = generatedXHwid)) },
                    )
                },
            )
            SettingsDivider()
            SettingsRow(
                title = textResource(R.string.settingsPingPresetTitle),
                subtitle = textResource(R.string.settingsPingPresetLead),
                value = PingAddressPresets.matching(formState.pingAddress)?.provider
                    ?: textResource(R.string.settingsDnsPresetCustom),
                icon = Icons.Outlined.Speed,
                modifier = Modifier.testTag("settings:ping-preset"),
                onClick = onPingPresetClick,
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.pingAddress),
                value = formState.pingAddress,
                onValueChange = { onFormStateChange(formState.copy(pingAddress = it)) },
                helperText = textResource(R.string.settingsPingAddressLead),
            )
            SettingsDivider()
            SettingsRow(
                title = textResource(R.string.pingType),
                subtitle = textResource(R.string.settingsPingTypeLead),
                value = when (formState.pingType) {
                    Settings.PingType.Head.value -> textResource(R.string.pingTypeHead)
                    Settings.PingType.Tcp.value -> textResource(R.string.pingTypeTcp)
                    else -> textResource(R.string.pingTypeGet)
                },
                icon = Icons.Outlined.Speed,
                onClick = onPingTypeClick,
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.pingTimeout),
                value = formState.pingTimeout,
                onValueChange = { onFormStateChange(formState.copy(pingTimeout = it)) },
                keyboardType = KeyboardType.Number,
                helperText = textResource(R.string.settingsPingTimeoutLead),
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.refreshLinksInterval),
                value = formState.refreshLinksInterval,
                onValueChange = { onFormStateChange(formState.copy(refreshLinksInterval = it)) },
                keyboardType = KeyboardType.Number,
                helperText = textResource(R.string.settingsRefreshLinksIntervalLead),
            )
        }

        SettingsGroup(title = textResource(R.string.liveRouting)) {
            SettingsTextField(
                label = textResource(R.string.liveRoutingHealthInterval),
                value = formState.liveRoutingHealthInterval,
                onValueChange = { onFormStateChange(formState.copy(liveRoutingHealthInterval = it)) },
                keyboardType = KeyboardType.Number,
                helperText = resources.getString(
                    R.string.liveRoutingHealthIntervalHint,
                    Settings.MIN_LIVE_ROUTING_HEALTH_INTERVAL_SECONDS,
                    Settings.MAX_LIVE_ROUTING_HEALTH_INTERVAL_SECONDS,
                ),
            )
        }

        SettingsGroup(
            title = textResource(R.string.settingsSectionVpnProtection),
            description = textResource(R.string.settingsKillSwitchLead),
        ) {
            SettingsSwitch(
                title = textResource(R.string.killSwitch),
                checked = formState.killSwitch,
                onCheckedChange = { onFormStateChange(formState.copy(killSwitch = it)) },
                icon = Icons.Outlined.Security,
                position = SettingsCardPosition.Top,
            )
            SettingsDivider()
            SettingsRow(
                title = textResource(R.string.settingsSystemVpnProtection),
                subtitle = textResource(R.string.settingsConfigureInAndroid),
                icon = Icons.Outlined.SettingsEthernet,
                onClick = onSystemVpnSettings,
            )
            Text(
                text = textResource(R.string.settingsSystemVpnProtectionLead),
                style = MaterialTheme.typography.bodySmall,
                color = YaxcTheme.extendedColors.textMuted,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            )
        }

        SettingsGroup(title = textResource(R.string.settingsSectionBehavior)) {
            SettingsSwitch(
                title = textResource(R.string.bypassLan),
                checked = formState.bypassLan,
                onCheckedChange = { onFormStateChange(formState.copy(bypassLan = it)) },
                icon = Icons.Outlined.Tune,
                subtitle = textResource(R.string.settingsBypassLanLead),
                position = SettingsCardPosition.Top,
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.enableIpV6),
                checked = formState.enableIpV6,
                onCheckedChange = { onFormStateChange(formState.copy(enableIpV6 = it)) },
                icon = Icons.Outlined.Public,
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.socksUdp),
                checked = formState.socksUdp,
                onCheckedChange = { onFormStateChange(formState.copy(socksUdp = it)) },
                icon = Icons.Outlined.Sync,
                subtitle = textResource(R.string.settingsSocksUdpLead),
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.blockQuic),
                checked = formState.blockQuic,
                onCheckedChange = { onFormStateChange(formState.copy(blockQuic = it)) },
                icon = Icons.Outlined.Tune,
                subtitle = textResource(R.string.settingsBlockQuicLead),
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.tun2socks),
                checked = formState.tun2socks,
                onCheckedChange = { onFormStateChange(formState.copy(tun2socks = it)) },
                icon = Icons.Outlined.SettingsEthernet,
                subtitle = textResource(R.string.settingsTun2socksLead),
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.bootAutoStart),
                checked = formState.bootAutoStart,
                onCheckedChange = { onFormStateChange(formState.copy(bootAutoStart = it)) },
                icon = Icons.Outlined.Save,
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.refreshLinksOnOpen),
                checked = formState.refreshLinksOnOpen,
                onCheckedChange = {
                    onFormStateChange(formState.copy(refreshLinksOnOpen = it))
                },
                icon = Icons.Outlined.Sync,
                position = SettingsCardPosition.Bottom,
            )
        }
    }
}

@Composable
private fun LanguageFlag(drawable: Int) {
    val shape = RoundedCornerShape(2.dp)
    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = Modifier
            .size(width = 24.dp, height = 16.dp)
            .clip(shape)
            .border(1.dp, LocalContentColor.current.copy(alpha = 0.3f), shape),
    )
}

@Composable
private fun ThemeSwatch(style: YaxcThemeStyle) {
    val preview = yaxcThemePreviewColors(style)
    val shape = YaxcTheme.shapes.circle
    Canvas(
        modifier = Modifier
            .size(24.dp)
            .clip(shape)
            .border(1.dp, LocalContentColor.current.copy(alpha = 0.4f), shape),
    ) {
        val band = size.width / 3f
        drawRect(preview.surface)
        drawRect(preview.primaryContainer, topLeft = Offset(band, 0f), size = Size(band, size.height))
        drawRect(preview.primary, topLeft = Offset(band * 2f, 0f), size = Size(band, size.height))
    }
}

@Composable
private fun DnsPresetOption(
    preset: DnsPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val encryptedLabel = preset.encryptedDns.ifBlank {
        textResource(R.string.settingsDnsPresetPlainOnly)
    }
    YaxcDialogOption(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.testTag("settings:dns-preset:${preset.id}"),
        initialFocus = false,
    ) {
        val detailColor = if (selected) LocalContentColor.current else YaxcTheme.extendedColors.textMuted
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = textResource(preset.nameRes),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = textResource(preset.summaryRes),
                style = MaterialTheme.typography.bodySmall,
                color = detailColor,
            )
            Text(
                text = "${preset.primaryDns}, ${preset.secondaryDns} • $encryptedLabel",
                style = MaterialTheme.typography.labelSmall,
                color = detailColor,
            )
        }
    }
}

@Composable
private fun AdvancedSettingsTab(
    formState: SettingsFormState,
    tunRoutes: List<String>,
    onFormStateChange: (SettingsFormState) -> Unit,
    onDnsPresetClick: () -> Unit,
    onOpenCoreDns: () -> Unit,
    onTunRoutesClick: () -> Unit,
) {
    val selectedDnsPreset = remember(
        formState.primaryDns,
        formState.secondaryDns,
        formState.primaryDnsV6,
        formState.secondaryDnsV6,
        formState.encryptedDns,
    ) { findMatchingDnsPreset(formState) }

    Column(verticalArrangement = Arrangement.spacedBy(YaxcTheme.spacing.md)) {
        // Option 2 (flat inline inputs inside card) for comparison
        SettingsGroup(title = textResource(R.string.settingsSectionDns)) {
            SettingsRow(
                title = textResource(R.string.settingsDnsPresetTitle),
                subtitle = textResource(R.string.settingsDnsPresetLead),
                value = textResource(selectedDnsPreset?.nameRes ?: R.string.settingsDnsPresetCustom),
                icon = Icons.Outlined.Dns,
                modifier = Modifier.testTag("settings:dns-preset"),
                position = SettingsCardPosition.Top,
                onClick = onDnsPresetClick,
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.primaryDns),
                value = formState.primaryDns,
                onValueChange = { onFormStateChange(formState.copy(primaryDns = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.secondaryDns),
                value = formState.secondaryDns,
                onValueChange = { onFormStateChange(formState.copy(secondaryDns = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.primaryDnsV6),
                value = formState.primaryDnsV6,
                onValueChange = { onFormStateChange(formState.copy(primaryDnsV6 = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.secondaryDnsV6),
                value = formState.secondaryDnsV6,
                onValueChange = { onFormStateChange(formState.copy(secondaryDnsV6 = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.encryptedDns),
                value = formState.encryptedDns,
                onValueChange = { onFormStateChange(formState.copy(encryptedDns = it)) },
            )
            SettingsDivider()
            SettingsRow(
                title = textResource(R.string.configCoreDns),
                subtitle = textResource(R.string.configCoreDnsDescription),
                icon = Icons.Outlined.Tune,
                position = SettingsCardPosition.Bottom,
                onClick = onOpenCoreDns,
            )
        }

        // Option 1 (compact 44dp tonal boxes) for comparison
        SettingsGroup(title = textResource(R.string.settingsSectionTunnel)) {
            SettingsTextField(
                label = textResource(R.string.tunName),
                value = formState.tunName,
                onValueChange = { onFormStateChange(formState.copy(tunName = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tunMtu),
                value = formState.tunMtu,
                onValueChange = { onFormStateChange(formState.copy(tunMtu = it)) },
                keyboardType = KeyboardType.Number,
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tunAddress),
                value = formState.tunAddress,
                onValueChange = { onFormStateChange(formState.copy(tunAddress = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tunPrefix),
                value = formState.tunPrefix,
                onValueChange = { onFormStateChange(formState.copy(tunPrefix = it)) },
                keyboardType = KeyboardType.Number,
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tunAddressV6),
                value = formState.tunAddressV6,
                onValueChange = { onFormStateChange(formState.copy(tunAddressV6 = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tunPrefixV6),
                value = formState.tunPrefixV6,
                onValueChange = { onFormStateChange(formState.copy(tunPrefixV6 = it)) },
                keyboardType = KeyboardType.Number,
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.settingsTunOwnerDefense),
                checked = formState.tunOwnerDefense,
                onCheckedChange = { onFormStateChange(formState.copy(tunOwnerDefense = it)) },
                icon = Icons.Outlined.Security,
                subtitle = textResource(
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        R.string.settingsTunOwnerDefenseLead
                    } else {
                        R.string.settingsTunOwnerDefenseUnsupported
                    }
                ),
                enabled = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q,
                position = SettingsCardPosition.Bottom,
            )
        }

        SettingsGroup(title = textResource(R.string.settingsSectionInterfaces)) {
            SettingsTextField(
                label = textResource(R.string.hotspotInterface),
                value = formState.hotspotInterface,
                onValueChange = { onFormStateChange(formState.copy(hotspotInterface = it)) },
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tetheringInterface),
                value = formState.tetheringInterface,
                onValueChange = { onFormStateChange(formState.copy(tetheringInterface = it)) },
            )
        }

        SettingsGroup(
            title = textResource(R.string.settingsSectionTransparentProxy),
            description = textResource(R.string.settingsSectionTransparentProxyLead),
        ) {
            SettingsTextField(
                label = textResource(R.string.tproxyAddress),
                value = formState.tproxyAddress,
                onValueChange = { onFormStateChange(formState.copy(tproxyAddress = it)) },
                helperText = textResource(R.string.settingsTproxyAddressLead),
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tproxyPort),
                value = formState.tproxyPort,
                onValueChange = { onFormStateChange(formState.copy(tproxyPort = it)) },
                keyboardType = KeyboardType.Number,
                helperText = textResource(R.string.settingsTproxyPortLead),
            )
            SettingsDivider()
            SettingsTextField(
                label = textResource(R.string.tproxyBypassWiFi),
                value = formState.tproxyBypassWiFi,
                onValueChange = { onFormStateChange(formState.copy(tproxyBypassWiFi = it)) },
                helperText = textResource(R.string.settingsTproxyBypassWifiLead),
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.tproxyAutoConnect),
                checked = formState.tproxyAutoConnect,
                onCheckedChange = {
                    onFormStateChange(formState.copy(tproxyAutoConnect = it))
                },
                icon = Icons.Outlined.Speed,
                subtitle = textResource(R.string.settingsTproxyAutoConnectLead),
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.tproxyHotspot),
                checked = formState.tproxyHotspot,
                onCheckedChange = { onFormStateChange(formState.copy(tproxyHotspot = it)) },
                icon = Icons.Outlined.Public,
                subtitle = textResource(R.string.settingsTproxyHotspotLead),
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.tproxyTethering),
                checked = formState.tproxyTethering,
                onCheckedChange = {
                    onFormStateChange(formState.copy(tproxyTethering = it))
                },
                icon = Icons.Outlined.Sync,
                subtitle = textResource(R.string.settingsTproxyTetheringLead),
            )
            SettingsDivider()
            SettingsSwitch(
                title = textResource(R.string.transparentProxy),
                checked = formState.transparentProxy,
                onCheckedChange = {
                    onFormStateChange(formState.copy(transparentProxy = it))
                },
                icon = Icons.Outlined.Security,
                subtitle = textResource(R.string.settingsTransparentProxyLead),
                position = SettingsCardPosition.Bottom,
            )
        }

        SettingsGroup(title = textResource(R.string.settingsSectionRoutes)) {
            SettingsRow(
                title = textResource(R.string.tunRoutes),
                subtitle = if (tunRoutes.isEmpty()) {
                    textResource(R.string.noTunRoutesConfigured)
                } else {
                    textResource(R.string.settingsRoutesConfigured, tunRoutes.size)
                },
                value = textResource(R.string.configure),
                icon = Icons.Outlined.Tune,
                position = SettingsCardPosition.Single,
                onClick = onTunRoutesClick,
            )
        }
    }
}

private val SettingsRowPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)

private enum class SettingsCardPosition {
    Top,
    Middle,
    Bottom,
    Single,
}

@Composable
private fun SettingsCardPosition.rowShape(): Shape {
    val cardShape = MaterialTheme.shapes.extraLarge
    return when (this) {
        SettingsCardPosition.Top -> cardShape.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
        SettingsCardPosition.Middle -> RectangleShape
        SettingsCardPosition.Bottom -> cardShape.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
        SettingsCardPosition.Single -> cardShape
    }
}

@Composable
private fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    position: SettingsCardPosition = SettingsCardPosition.Middle,
    onClick: (() -> Unit)? = null,
) {
    YaxcSettingsRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        value = value,
        icon = icon,
        enabled = enabled,
        onClick = onClick,
        shape = position.rowShape(),
        contentPadding = SettingsRowPadding,
    )
}

@Composable
private fun SettingsSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    position: SettingsCardPosition = SettingsCardPosition.Middle,
) {
    YaxcSwitchRow(
        title = title,
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        subtitle = subtitle,
        icon = icon,
        enabled = enabled,
        shape = position.rowShape(),
        contentPadding = SettingsRowPadding,
    )
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    YaxcCard(
        modifier = modifier,
        contentPadding = PaddingValues(0.dp),
        content = content,
    )
}

@Composable
private fun SettingsGroup(
    title: String,
    description: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsSection(title = title, description = description)
        SettingsCard(content = content)
    }
}

@Composable
private fun SettingsSection(
    title: String,
    description: String? = null,
) {
    Column(
        modifier = Modifier.padding(horizontal = YaxcTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = YaxcTheme.extendedColors.textMuted,
        )
        description?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = YaxcTheme.extendedColors.textMuted,
            )
        }
    }
}

@Composable
private fun SettingsTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    helperText: String? = null,
    trailingContent: @Composable (() -> Unit)? = null,
) {
    val visualTransformation = if (isPassword) {
        PasswordVisualTransformation()
    } else {
        androidx.compose.ui.text.input.VisualTransformation.None
    }
    YaxcFlatTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        helperText = helperText,
        trailingContent = trailingContent,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
    )
}

@Composable
private fun SettingsFieldIconAction(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .yaxcClickable(shape = CircleShape, onClick = onClick)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SettingsDivider() {
    YaxcDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun textResource(id: Int): String {
    return androidx.compose.ui.res.stringResource(id)
}

@Composable
private fun textResource(id: Int, arg0: Int): String {
    return androidx.compose.ui.res.stringResource(id, arg0)
}
