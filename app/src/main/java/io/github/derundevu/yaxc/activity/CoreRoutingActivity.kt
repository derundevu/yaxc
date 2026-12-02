package io.github.derundevu.yaxc.activity

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.lifecycleScope
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.helper.CoreRoutingEditorMode
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.presentation.routing.CoreRoutingImportDialog
import io.github.derundevu.yaxc.presentation.routing.CoreRoutingScreen
import io.github.derundevu.yaxc.service.TProxyService
import io.github.derundevu.yaxc.viewmodel.CoreRoutingEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CoreRoutingActivity : AppCompatActivity() {

    private val draft: CoreRoutingEditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.navigationBarColor = Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            YaxcAppTheme {
                CoreRoutingEditor(host = this, draft = draft, onBack = ::finish)
            }
        }
    }
}

@Composable
internal fun CoreRoutingEditor(
    host: ComponentActivity,
    draft: CoreRoutingEditorViewModel,
    onBack: () -> Unit,
    embedded: Boolean = false,
) {
    val feedback = LocalYaxcFeedback.current
    val controls = remember(host, draft, feedback) { CoreRoutingControls(host, draft, feedback) }
    val scope = host.lifecycleScope
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { controls.syncAntifilterState() }
    val antifilter = controls.antifilter
    CoreRoutingScreen(
        editorMode = draft.editorMode,
        domainStrategy = draft.domainStrategy,
        rules = draft.rules,
        unsupportedRuleCount = draft.unsupportedRuleCount,
        isLoading = draft.isLoading,
        isBusy = draft.isBusy,
        savedRevision = draft.savedRevision,
        editorState = draft.document,
        antifilterEnabled = antifilter.enabled,
        antifilterInstalled = antifilter.installed,
        antifilterRouteCount = antifilter.routeCount,
        onBack = onBack,
        onSave = controls::saveCoreRouting,
        onAntifilterEnabledChange = controls::updateAntifilterEnabled,
        onImportFromClipboard = controls::importRulesFromClipboard,
        onExportJson = controls::exportRulesJson,
        onEditorModeChange = controls::switchCoreEditorMode,
        onDomainStrategyChange = draft::updateDomainStrategy,
        onRuleChange = draft::updateRule,
        onAddRule = draft::addRule,
        onMoveRule = draft::moveRule,
        onDeleteRule = draft::deleteRule,
        routingMode = draft.routingMode,
        onRoutingModeChange = draft::updateRoutingMode,
        onImportFromProfile = { scope.launch { draft.openProfileImport() } },
        embedded = embedded,
    )
    if (draft.importVisible) {
        CoreRoutingImportDialog(
            profiles = draft.importProfiles,
            preview = draft.importPreview,
            runtimeInboundTag = draft.runtimeInboundTag,
            busy = draft.isBusy,
            error = draft.importError,
            onDismiss = draft::closeProfileImport,
            onProfile = { id -> scope.launch { draft.previewProfile(id) } },
            onConfirm = { selected, outbounds, inbounds, replace, strategy ->
                scope.launch {
                    draft.importProfileRules(selected, outbounds, inbounds, replace, strategy)?.let { result ->
                        feedback.show(
                            host.getString(R.string.coreImportDraftResult, result.added, result.skipped),
                            FeedbackKind.Success,
                        )
                    }
                }
            },
        )
    }
}

private data class AntifilterRoutingState(val enabled: Boolean, val installed: Boolean, val routeCount: Int)

private class CoreRoutingControls(
    private val host: ComponentActivity,
    private val draft: CoreRoutingEditorViewModel,
    private val feedback: YaxcFeedbackState,
) {
    private val lifecycleScope = host.lifecycleScope
    private val settings = Settings(host.applicationContext)
    private val clipboardManager by lazy { host.getSystemService(ClipboardManager::class.java) }
    var antifilter by mutableStateOf(AntifilterRoutingState(enabled = false, installed = false, routeCount = 0))
        private set
    private var updatingAntifilter = false
    private var antifilterSync: Job? = null

    fun switchCoreEditorMode(mode: CoreRoutingEditorMode) {
        if (draft.isLoading || draft.isBusy) return
        lifecycleScope.launch {
            if (!draft.switchMode(mode)) showMessage(R.string.invalidConfig, FeedbackKind.Error)
        }
    }

    fun saveCoreRouting() {
        if (draft.isLoading || draft.isBusy) return
        lifecycleScope.launch {
            if (draft.save()) showMessage(R.string.routingSaved, FeedbackKind.Success)
            else showMessage(R.string.invalidConfig, FeedbackKind.Error)
        }
    }

    fun importRulesFromClipboard() {
        if (draft.isLoading || draft.isBusy) return
        val raw = runCatching {
            clipboardManager.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
        }.getOrDefault("")
        if (raw.isBlank()) {
            showMessage(R.string.routingClipboardEmpty, FeedbackKind.Warning)
            return
        }
        lifecycleScope.launch {
            val count = draft.importRules(raw)
            if (count == null) showMessage(R.string.routingImportFailed, FeedbackKind.Error)
            else feedback.show(host.getString(R.string.routingImportedCount, count), FeedbackKind.Success)
        }
    }

    fun exportRulesJson() {
        if (draft.isLoading || draft.isBusy) return
        lifecycleScope.launch {
            val json = draft.exportRules()
            if (json == null) {
                showMessage(R.string.routingExportFailed, FeedbackKind.Error)
            } else {
                clipboardManager.setPrimaryClip(ClipData.newPlainText(null, json))
                showMessage(R.string.routingExported, FeedbackKind.Success)
            }
        }
    }

    fun updateAntifilterEnabled(enabled: Boolean) {
        if (updatingAntifilter) return
        antifilterSync?.cancel()
        updatingAntifilter = true
        lifecycleScope.launch {
            try {
                val (state, changed) = withContext(Dispatchers.IO) {
                    val current = readAntifilterState()
                    if ((enabled && !current.installed) || current.enabled == enabled) {
                        current to false
                    } else {
                        settings.antifilterEnabled = enabled
                        current.copy(enabled = enabled) to true
                    }
                }
                antifilter = state
                if (enabled && !state.installed) showMessage(R.string.installAssetsFirst, FeedbackKind.Warning)
                if (changed && TProxyService.isActive()) TProxyService.restart(host.applicationContext)
            } finally {
                updatingAntifilter = false
            }
        }
    }

    fun syncAntifilterState() {
        if (updatingAntifilter) return
        antifilterSync?.cancel()
        antifilterSync = lifecycleScope.launch {
            antifilter = withContext(Dispatchers.IO) { readAntifilterState() }
        }
    }

    private fun readAntifilterState(): AntifilterRoutingState {
        val installed = settings.antifilterFile().exists()
        return AntifilterRoutingState(
            enabled = settings.antifilterEnabled,
            installed = installed,
            routeCount = if (installed) settings.installedAntifilterRouteCount else 0,
        )
    }

    private fun showMessage(message: Int, kind: FeedbackKind) {
        feedback.show(host.getString(message), kind)
    }
}
