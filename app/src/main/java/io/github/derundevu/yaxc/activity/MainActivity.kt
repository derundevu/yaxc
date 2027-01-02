package io.github.derundevu.yaxc.activity

import XrayCore.XrayCore
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.derundevu.yaxc.BuildConfig
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.dto.ProfileList
import io.github.derundevu.yaxc.helper.AppUpdateManager
import io.github.derundevu.yaxc.helper.LinkHelper
import io.github.derundevu.yaxc.helper.InlineProfileImportHelper
import io.github.derundevu.yaxc.helper.SubscriptionRefreshHelper
import io.github.derundevu.yaxc.helper.TransparentProxyHelper
import io.github.derundevu.yaxc.presentation.main.MainAction
import io.github.derundevu.yaxc.presentation.main.MainEffect
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogConfirmButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogDismissButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcMessageDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTonalTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTopActionToast
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.main.MainScreen
import io.github.derundevu.yaxc.presentation.links.SubscriptionRefreshDialog
import io.github.derundevu.yaxc.service.TProxyService
import io.github.derundevu.yaxc.transfer.DeviceTransferTransport
import io.github.derundevu.yaxc.viewmodel.MainViewModel
import io.github.derundevu.yaxc.viewmodel.ConnectionAnalyticsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI

class MainActivity : AppCompatActivity() {

    private val clipboardManager by lazy { getSystemService(ClipboardManager::class.java) }
    private val settings by lazy { Settings(applicationContext) }
    private val appUpdateManager by lazy { AppUpdateManager(applicationContext, settings) }
    private var appUpdateScope: CoroutineScope? = null
    private val transparentProxyHelper by lazy { TransparentProxyHelper(this, settings) }
    private val mainViewModel: MainViewModel by viewModels()
    private val connectionAnalyticsViewModel: ConnectionAnalyticsViewModel by viewModels()
    private var subscriptionRefreshJob: Job? = null
    private val feedback = YaxcFeedbackState()
    private var linksOperationActive = false
    private var pendingDialog by mutableStateOf<MainDialog?>(null)
    private var pendingSubscriptionWarnings by mutableStateOf<List<SubscriptionRefreshHelper.SourceWarning>>(emptyList())
    private var warningsToastVisible by mutableStateOf(false)
    private var warningsDialogOpen by mutableStateOf(false)

    private sealed interface MainDialog {
        data class DeleteProfile(val profile: ProfileList) : MainDialog
        data class RenameSource(val source: Link) : MainDialog
        data class DeleteSource(val source: Link) : MainDialog
    }

    private var cameraPermission = registerForActivityResult(RequestPermission()) {
        if (!it) {
            feedback.show(getString(R.string.scannerCameraPermissionDenied), FeedbackKind.Error)
            return@registerForActivityResult
        }
        scannerLauncher.launch(Intent(applicationContext, ScannerActivity::class.java))
    }
    private val notificationPermission = registerForActivityResult(RequestPermission()) {
        requestVpnStart()
    }
    private val linksManager = registerForActivityResult(StartActivityForResult()) {
        linksOperationActive = false
        LinksManagerActivity.readFeedback(it.data)?.let { message ->
            feedback.show(message.message, message.kind)
        }
    }
    private var scannerLauncher = registerForActivityResult(StartActivityForResult()) {
        if (it.resultCode != RESULT_OK) return@registerForActivityResult
        val code = it.data?.getStringExtra("link").orEmpty()
        if (DeviceTransferTransport.isTransferCode(code)) {
            startActivity(DeviceTransferActivity.intent(this, code))
        } else {
            processLink(code)
        }
    }
    private val vpnLauncher = registerForActivityResult(StartActivityForResult()) {
        if (it.resultCode != RESULT_OK) {
            feedback.show(getString(R.string.connectionPermissionRequired), FeedbackKind.Error)
            return@registerForActivityResult
        }
        startVpnService()
    }

    private val vpnServiceEventReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (context == null || intent == null) return
            when (intent.action) {
                TProxyService.START_VPN_SERVICE_ACTION_NAME -> {
                    mainViewModel.onAction(MainAction.UpdateVpnStatus(true))
                }
                TProxyService.STOP_VPN_SERVICE_ACTION_NAME -> {
                    mainViewModel.onAction(MainAction.UpdateVpnStatus(false))
                }
                TProxyService.STATUS_VPN_SERVICE_ACTION_NAME -> {
                    intent.getBooleanExtra("isRunning", false).let { running ->
                        mainViewModel.onAction(MainAction.UpdateVpnStatus(running))
                    }
                }
            }
        }
    }

    private val appUpdateDownloadReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val downloadId = intent?.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, 0L) ?: 0L
            appUpdateScope?.launch { appUpdateManager.handleDownloadComplete(downloadId) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.enableYaxcEdgeToEdge()

        setContent {
            val uiState = mainViewModel.uiState.collectAsStateWithLifecycle().value
            val connectionAnalytics = connectionAnalyticsViewModel.uiState.collectAsStateWithLifecycle().value
            YaxcAppTheme(feedback = feedback) {
                window.YaxcSystemBarAppearance()
                MainScreen(
                    tabs = uiState.tabs,
                    selectedTabId = uiState.selectedTabId,
                    selectedSourceId = uiState.selectedSourceId,
                    liveRoutingAvailable = uiState.liveRoutingAvailable,
                    liveRoutingDefaultGroupName = uiState.liveRoutingDefaultGroupName,
                    isRunning = uiState.isRunning,
                    isBlocked = uiState.isBlocked,
                    connectionFailure = uiState.connectionFailure,
                    selectedSourceName = uiState.selectedSourceName,
                    selectedSourceMetadata = uiState.selectedSourceMetadata,
                    selectedSourceLastRefreshedAt = uiState.selectedSourceLastRefreshedAt,
                    selectedSourceAutoUpdateMinutes = uiState.selectedSourceAutoUpdateMinutes,
                    selectedProfileName = uiState.selectedProfileName,
                    selectedServerLabel = uiState.selectedServerLabel,
                    socksAddress = uiState.socksAddress,
                    socksPort = uiState.socksPort,
                    socksUsername = uiState.socksUsername,
                    socksPassword = uiState.socksPassword,
                    pingAddress = uiState.pingAddress,
                    pingState = uiState.pingState,
                    profiles = uiState.filteredProfiles,
                    selectedProfileId = uiState.selectedProfileId,
                    activeBatchPingSourceId = uiState.activeBatchPingSourceId,
                    batchPingCompleted = uiState.batchPingCompleted,
                    batchPingTotal = uiState.batchPingTotal,
                    appVersion = BuildConfig.VERSION_NAME,
                    xrayVersion = remember { XrayCore.version() },
                    tun2socksVersion = remember { getString(R.string.tun2socksVersion) },
                    appUpdateState = appUpdateManager.uiState,
                    onCheckAppUpdate = ::checkAppUpdate,
                    onDownloadAppUpdate = ::downloadAppUpdate,
                    onInstallAppUpdate = ::installAppUpdate,
                    connectionAnalytics = connectionAnalytics,
                    onConnectionQuery = connectionAnalyticsViewModel::setQuery,
                    onConnectionCaptureEnabled = connectionAnalyticsViewModel::setCaptureEnabled,
                    onConnectionPersistence = connectionAnalyticsViewModel::setPersistence,
                    onClearConnectionHistory = connectionAnalyticsViewModel::clearHistory,
                    onConnectionAnalyticsVisibility = connectionAnalyticsViewModel::setVisible,
                    onAction = mainViewModel::onAction,
                )
                MainDialogs()
                SubscriptionWarningToastOverlay()
            }
        }

        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainViewModel.effects.collectLatest(::handleEffect)
            }
        }

        lifecycleScope.launch {
            var initialUpdateCheckComplete = false
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                appUpdateScope = this
                try {
                    launch {
                        if (!initialUpdateCheckComplete) {
                            appUpdateManager.refresh()
                            initialUpdateCheckComplete = true
                        }
                    }
                    while (isActive) {
                        appUpdateManager.syncPendingDownloadState()
                        delay(APP_UPDATE_POLL_INTERVAL_MS)
                    }
                } finally {
                    appUpdateScope = null
                }
            }
        }

        if (savedInstanceState == null) intent?.data?.let { deepLink ->
            val pathSegments = deepLink.pathSegments
            if (pathSegments.isNotEmpty()) processLink(pathSegments[0])
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            if (settings.transparentProxy) transparentProxyHelper.install()
        }
    }

    override fun onStart() {
        super.onStart()
        IntentFilter().also {
            it.addAction(TProxyService.START_VPN_SERVICE_ACTION_NAME)
            it.addAction(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
            it.addAction(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(vpnServiceEventReceiver, it, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(vpnServiceEventReceiver, it)
            }
        }
        Intent(this, TProxyService::class.java).also {
            it.action = TProxyService.STATUS_VPN_SERVICE_ACTION_NAME
            startService(it)
        }
        IntentFilter(android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE).also {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(appUpdateDownloadReceiver, it, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(appUpdateDownloadReceiver, it)
            }
        }
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { settings.pendingSubscriptionWarnings() }
            updatePendingSubscriptionWarnings(loaded)
            if (settings.refreshLinksOnOpen) refreshDueSubscriptions()
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(vpnServiceEventReceiver)
        unregisterReceiver(appUpdateDownloadReceiver)
    }

    private fun downloadAppUpdate() {
        appUpdateScope?.launch { appUpdateManager.startDownload() }
    }

    private fun checkAppUpdate() {
        appUpdateScope?.launch {
            appUpdateManager.refresh()
        }
    }

    private fun installAppUpdate() {
        appUpdateScope?.launch {
            appUpdateManager.installDownloadedUpdate()?.let(::startInstallerIntent)
        }
    }

    private fun startInstallerIntent(intent: Intent) {
        runCatching { startActivity(intent) }
            .onFailure {
                feedback.show(getString(R.string.appUpdateInstallUnavailable), FeedbackKind.Error)
            }
    }

    private fun handleToggleVpnRequest() {
        if (mainViewModel.uiState.value.isRunning || TProxyService.isActive()) {
            TProxyService.stop(applicationContext)
        } else {
            requestVpnStart()
        }
    }

    private fun requestVpnStart() {
        if (!settings.tun2socks || settings.transparentProxy) {
            startVpnService()
            return
        }

        if (!hasPostNotification()) return
        val permission = VpnService.prepare(this)
        if (permission == null) {
            startVpnService()
        } else {
            vpnLauncher.launch(permission)
        }
    }

    private fun handleEffect(effect: MainEffect) {
        when (effect) {
            MainEffect.HandleToggleVpn -> handleToggleVpnRequest()
            MainEffect.RetryConnection -> {
                if (TProxyService.isBlocking.value) {
                    TProxyService.restart(applicationContext)
                } else if (TProxyService.isActive()) {
                    TProxyService.newConfig(applicationContext)
                } else {
                    requestVpnStart()
                }
            }
            is MainEffect.OpenConnectionResources -> {
                startActivity(
                    Intent(applicationContext, AssetsActivity::class.java)
                        .putExtra(AssetsActivity.EXTRA_FOCUS_ASSET, effect.filename)
                )
            }
            MainEffect.RefreshLinks -> refreshLinks()
            is MainEffect.RefreshSelectedSource -> refreshSource(effect.linkId)
            MainEffect.OpenNewProfile -> {
                startActivity(
                    ProfileActivity.getIntent(
                        context = applicationContext,
                        linkId = mainViewModel.uiState.value.selectedTabId.takeIf { it != 0L },
                    )
                )
            }
            MainEffect.OpenNewSource -> {
                openLinksManager(LinksManagerActivity.openLink(applicationContext))
            }
            MainEffect.RequestQrCodeScanner -> {
                cameraPermission.launch(android.Manifest.permission.CAMERA)
            }
            MainEffect.ImportFromClipboard -> importFromClipboard()
            MainEffect.OpenAssets -> {
                startActivity(Intent(applicationContext, AssetsActivity::class.java))
            }
            MainEffect.OpenLinks -> {
                startActivity(Intent(applicationContext, LinksActivity::class.java))
            }
            MainEffect.OpenLogs -> {
                startActivity(Intent(applicationContext, LogsActivity::class.java))
            }
            MainEffect.OpenConnectionInfo -> {
                openConnectionInfo()
            }
            MainEffect.OpenAppsRouting -> {
                startActivity(Intent(applicationContext, AppsRoutingActivity::class.java))
            }
            MainEffect.OpenCoreRouting -> {
                startActivity(Intent(applicationContext, CoreRoutingActivity::class.java))
            }
            MainEffect.OpenLiveRouting -> {
                startActivity(Intent(applicationContext, LiveRoutingActivity::class.java))
            }
            MainEffect.OpenConfigs -> {
                startActivity(Intent(applicationContext, ConfigsActivity::class.java))
            }
            MainEffect.OpenSettings -> {
                startActivity(Intent(applicationContext, SettingsActivity::class.java))
            }
            MainEffect.OpenDeviceTransfer -> {
                startActivity(DeviceTransferActivity.intent(this))
            }
            MainEffect.ReloadCurrentConfig -> TProxyService.newConfig(applicationContext)
            is MainEffect.OpenProfileEditor -> {
                startActivity(ProfileActivity.getIntent(applicationContext, effect.profileId))
            }
            is MainEffect.ConfirmDeleteProfile -> pendingDialog = MainDialog.DeleteProfile(effect.profile)
            is MainEffect.ShowRenameSourceDialog -> pendingDialog = MainDialog.RenameSource(effect.source)
            is MainEffect.ConfirmDeleteSourceDialog -> pendingDialog = MainDialog.DeleteSource(effect.source)
            is MainEffect.ShowMessage -> feedback.show(effect.message)
        }
    }

    private fun openConnectionInfo() {
        val uiState = mainViewModel.uiState.value
        startActivity(
            ConnectionInfoActivity.getIntent(
                context = applicationContext,
                selectedSourceName = uiState.selectedSourceName,
                selectedProfileName = uiState.selectedProfileName,
                selectedSourceMetadataJson = uiState.selectedSourceMetadata?.toJsonString(),
                selectedSourceAutoUpdateMinutes = uiState.selectedSourceAutoUpdateMinutes,
                selectedServerLabel = uiState.selectedServerLabel,
                socksAddress = uiState.socksAddress,
                socksPort = uiState.socksPort,
                socksUsername = uiState.socksUsername,
                socksPassword = uiState.socksPassword,
                pingAddress = uiState.pingAddress,
            )
        )
    }

    private fun startVpnService() {
        TProxyService.start(applicationContext, false)
    }


    private fun processLink(link: String) {
        val normalizedLink = link.trim()
        // Profile imports also accept JSON and base64, so a URI is not required.
        val uri = runCatching { URI(normalizedLink) }.getOrNull()
        if (uri != null && (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true))) {
            openLink(uri)
            return
        }
        val linkId = mainViewModel.uiState.value.selectedTabId.takeIf { it != 0L }
        lifecycleScope.launch {
            val parsed = try {
                SubscriptionRefreshHelper(applicationContext, settings).parseProfiles(Link(), normalizedLink)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                feedback.show(getString(R.string.invalidLink), FeedbackKind.Error)
                return@launch
            }
            if (parsed.profiles.isEmpty()) {
                mainViewModel.inlineImportReport = SubscriptionRefreshHelper.RefreshResult(
                    1, 0, 1, warnings = listOf(SubscriptionRefreshHelper.SourceWarning(
                        0, getString(R.string.profileImportTitle), parsed.skippedProfiles,
                    )),
                )
            } else if (parsed.profiles.size == 1 && parsed.skippedProfiles.isEmpty()) {
                val profile = parsed.profiles.single()
                startActivity(ProfileActivity.getIntent(
                    context = applicationContext, name = profile.name, config = profile.config, linkId = linkId,
                ))
            } else {
                try {
                    mainViewModel.inlineImportReport = InlineProfileImportHelper.append(applicationContext, settings, parsed, linkId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    feedback.show(getString(R.string.feedbackOperationFailed), FeedbackKind.Error)
                }
            }
        }
    }

    private fun importFromClipboard() {
        runCatching {
            clipboardManager.primaryClip!!.getItemAt(0).text.toString()
        }.getOrNull()?.let { processLink(it) }
    }

    private fun refreshLinks() {
        openLinksManager(LinksManagerActivity.refreshLinks(applicationContext))
    }

    private fun openLinksManager(intent: Intent) {
        if (linksOperationActive) return
        linksOperationActive = true
        try {
            linksManager.launch(intent)
        } catch (error: Exception) {
            linksOperationActive = false
            throw error
        }
    }

    private fun updatePendingSubscriptionWarnings(loaded: List<SubscriptionRefreshHelper.SourceWarning>) {
        if (loaded.isEmpty()) {
            pendingSubscriptionWarnings = emptyList()
            warningsToastVisible = false
            warningsDialogOpen = false
            return
        }
        val changed = loaded != pendingSubscriptionWarnings
        pendingSubscriptionWarnings = loaded
        if (!warningsDialogOpen && (changed || !warningsToastVisible)) {
            warningsToastVisible = true
        }
    }

    private fun refreshDueSubscriptions() {
        if (subscriptionRefreshJob?.isActive == true) return
        subscriptionRefreshJob = lifecycleScope.launch {
            try {
                SubscriptionRefreshHelper(applicationContext, settings).refreshDueLinks()
                val loaded = withContext(Dispatchers.IO) { settings.pendingSubscriptionWarnings() }
                updatePendingSubscriptionWarnings(loaded)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A later refresh can retry; previously queued skipped-entry reports stay intact.
            }
        }
    }

    private fun acknowledgeWarnings(
        warnings: List<SubscriptionRefreshHelper.SourceWarning>,
        onAcknowledged: () -> Unit = {},
    ) {
        lifecycleScope.launch {
            withContext(NonCancellable) {
                val remaining = withContext(Dispatchers.IO) {
                    settings.acknowledgeSubscriptionWarnings(warnings)
                    settings.pendingSubscriptionWarnings()
                }
                pendingSubscriptionWarnings = remaining
                if (remaining.isEmpty()) {
                    warningsToastVisible = false
                    warningsDialogOpen = false
                }
                onAcknowledged()
            }
        }
    }

    private fun refreshSource(linkId: Long) {
        openLinksManager(LinksManagerActivity.refreshLink(applicationContext, linkId))
    }

    @Composable
    private fun MainDialogs() {
        mainViewModel.inlineImportReport?.let { report ->
            SubscriptionRefreshDialog(
                result = report,
                titleRes = R.string.profileImportTitle,
                warningsOnly = report.refreshed == 0,
                onClose = {
                    acknowledgeWarnings(report.warnings) { mainViewModel.inlineImportReport = null }
                },
            )
            return
        }
        val warnings = pendingSubscriptionWarnings
        if (warningsDialogOpen && pendingDialog == null && warnings.isNotEmpty()) {
            SubscriptionRefreshDialog(
                result = SubscriptionRefreshHelper.RefreshResult(0, 0, 0, warnings = warnings),
                titleRes = R.string.subscriptionSkippedTitle,
                warningsOnly = true,
                onClose = {
                    warningsDialogOpen = false
                    acknowledgeWarnings(warnings)
                },
            )
            return
        }
        when (val dialog = pendingDialog) {
            is MainDialog.DeleteProfile -> YaxcMessageDialog(
                title = getString(R.string.deleteProfileDialogTitle, dialog.profile.index + 1),
                message = getString(R.string.deleteProfileDialogMessage, dialog.profile.name),
                confirmLabel = getString(R.string.deleteProfile),
                dismissLabel = getString(R.string.cancel),
                kind = FeedbackKind.Warning,
                onDismiss = { pendingDialog = null },
                onConfirm = {
                    pendingDialog = null
                    mainViewModel.onAction(MainAction.ConfirmDeleteProfile(dialog.profile))
                },
            )
            is MainDialog.DeleteSource -> YaxcMessageDialog(
                title = getString(R.string.deleteSource),
                message = getString(R.string.deleteSourceDialogMessage, dialog.source.name),
                confirmLabel = getString(R.string.deleteSource),
                dismissLabel = getString(R.string.cancel),
                kind = FeedbackKind.Warning,
                onDismiss = { pendingDialog = null },
                onConfirm = {
                    pendingDialog = null
                    mainViewModel.onAction(MainAction.ConfirmDeleteSource(dialog.source.id))
                },
            )
            is MainDialog.RenameSource -> {
                var name by rememberSaveable(dialog.source.id) { mutableStateOf(dialog.source.name) }
                YaxcDialog(
                    onDismissRequest = { pendingDialog = null },
                    title = getString(R.string.renameSource),
                    confirmButton = {
                        YaxcDialogConfirmButton(
                            text = getString(R.string.save),
                            enabled = name.isNotBlank(),
                            modifier = Modifier.yaxcDialogAction(),
                            onClick = {
                                pendingDialog = null
                                mainViewModel.onAction(MainAction.ConfirmRenameSource(dialog.source.id, name))
                            },
                        )
                    },
                    dismissButton = {
                        YaxcDialogDismissButton(
                            text = getString(R.string.cancel),
                            onClick = { pendingDialog = null },
                            modifier = Modifier.yaxcDialogAction(initialFocus = true),
                        )
                    },
                ) {
                    YaxcTonalTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(getString(R.string.profileName)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            null -> Unit
        }
    }

    private fun openLink(uri: URI) {
        val link = Link()
        link.name = LinkHelper.remark(uri, getString(R.string.newLink))
        link.address = uri.toString()
        val intent = LinksManagerActivity.openLink(applicationContext, link)
        openLinksManager(intent)
    }


    private fun hasPostNotification(): Boolean {
        val sharedPref = getSharedPreferences("app", MODE_PRIVATE)
        val key = "request_notification_permission"
        val askedBefore = sharedPref.getBoolean(key, false)
        if (askedBefore) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sharedPref.edit().putBoolean(key, true).apply()
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            return false
        }
        return true
    }

    @Composable
    private fun SubscriptionWarningToastOverlay() {
        val warnings = pendingSubscriptionWarnings
        YaxcTopActionToast(
            visible = warningsToastVisible && !warningsDialogOpen && pendingDialog == null && warnings.isNotEmpty(),
            message = androidx.compose.ui.res.stringResource(R.string.subscriptionUpdateWarningsBanner),
            actionLabel = androidx.compose.ui.res.stringResource(R.string.subscriptionUpdateWarningsOpen),
            onAction = {
                warningsToastVisible = false
                warningsDialogOpen = true
            },
            onDismiss = {
                warningsToastVisible = false
                acknowledgeWarnings(warnings)
            },
            toastTag = "main:subscription-warning-toast",
            actionTag = "main:subscription-warning-toast:open",
        )
    }

    private companion object {
        const val APP_UPDATE_POLL_INTERVAL_MS = 1_500L
    }
}
