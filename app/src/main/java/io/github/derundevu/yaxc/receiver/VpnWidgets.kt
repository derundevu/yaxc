package io.github.derundevu.yaxc.receiver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.VpnService
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import io.github.derundevu.yaxc.BuildConfig
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.Yaxc
import io.github.derundevu.yaxc.activity.MainActivity
import io.github.derundevu.yaxc.activity.VpnWidgetConsentActivity
import io.github.derundevu.yaxc.database.YaxcDatabase
import io.github.derundevu.yaxc.helper.LiveRoutingHelper
import io.github.derundevu.yaxc.helper.ToastHelper
import io.github.derundevu.yaxc.service.RuntimeOptions.Mode
import io.github.derundevu.yaxc.service.TProxyService
import io.github.derundevu.yaxc.service.VpnWidgetRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val START = "${BuildConfig.APPLICATION_ID}.WidgetStart"
private const val STOP = "${BuildConfig.APPLICATION_ID}.WidgetStop"

internal class VpnToggleWidgetProvider : VpnWidgetProvider()
internal class VpnStatusWidgetProvider : VpnWidgetProvider()

internal abstract class VpnWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            START -> (context.applicationContext as Yaxc).vpnWidgets.startFromWidget(goAsync())
            STOP -> (context.applicationContext as Yaxc).vpnWidgets.stop()
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        (context.applicationContext as Yaxc).vpnWidgets.refresh(goAsync())
    }

    override fun onDisabled(context: Context) {
        (context.applicationContext as Yaxc).vpnWidgets.refresh()
    }
}

/** Observes preferences and (only for a stopped 2×1 widget) the selected Room profile. */
internal class VpnWidgets(private val app: Yaxc) {
    private data class Targets(val revision: Long = 0, val compact: Boolean = false, val wide: Boolean = false)
    private data class Preferences(val nextMode: Mode, val selectedId: Long, val language: String)
    private data class Input(val targets: Targets, val runtime: VpnWidgetRuntime, val preferences: Preferences)
    private enum class Action { Start, Stop, Consent, OpenApp }

    private val manager = AppWidgetManager.getInstance(app)
    private val compact = ComponentName(app, VpnToggleWidgetProvider::class.java)
    private val wide = ComponentName(app, VpnStatusWidgetProvider::class.java)
    private val settings by lazy { Settings(app) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val targets = MutableStateFlow(Targets())
    private val renderedRevision = MutableStateFlow(0L)
    private var observer: Job? = null

    fun refresh(pending: BroadcastReceiver.PendingResult? = null) {
        val current = Targets(
            targets.value.revision + 1,
            manager.getAppWidgetIds(compact).isNotEmpty(),
            manager.getAppWidgetIds(wide).isNotEmpty(),
        )
        targets.value = current
        if (!current.compact && !current.wide) {
            observer?.cancel()
            observer = null
            pending?.finish()
            return
        }
        if (observer == null) observer = scope.launch { observe() }
        if (pending != null) scope.launch {
            try {
                // Keep the receiver alive for the first asynchronous Room result, not for the observer.
                withTimeoutOrNull(5_000) { renderedRevision.first { it >= current.revision } }
            } finally {
                pending.finish()
            }
        }
    }

    fun consentRequest(): Intent? = if (!canStop(TProxyService.widgetRuntime.value) && nextMode() == Mode.TUN) {
        VpnService.prepare(app)
    } else null

    fun startFromWidget(pending: BroadcastReceiver.PendingResult?) {
        scope.launch {
            try {
                start()
            } finally {
                pending?.finish()
            }
        }
    }

    suspend fun start() {
        // A click can outlive its RemoteViews. Never start a second session from an old Start action.
        val runtime = TProxyService.widgetRuntime.value
        if (canStop(runtime)) return
        if (runtime == VpnWidgetRuntime.Unobserved && rootMayBeRunning()) {
            refresh()
            ToastHelper.show(app, localizedContext().getString(R.string.vpnWidgetOpenApp))
            return
        }
        if (canStop(TProxyService.widgetRuntime.value)) return
        val vpnMode = nextMode() == Mode.TUN
        if (vpnMode && VpnService.prepare(app) != null) {
            // Consent can be revoked after a launcher cached its previous Start PendingIntent.
            refresh()
            ToastHelper.show(app, localizedContext().getString(R.string.connectionPermissionRequired))
            return
        }
        dispatch { TProxyService.start(app, check = vpnMode) }
    }

    fun stop() {
        if (canStop(TProxyService.widgetRuntime.value)) dispatch { TProxyService.stop(app) }
        else refresh()
    }

    private inline fun dispatch(command: () -> Unit) {
        try {
            command()
        } catch (error: IllegalStateException) {
            Log.w("VpnWidgets", "Android refused the widget's service command", error)
            ToastHelper.show(app, localizedContext().getString(R.string.vpnWidgetOpenApp))
        }
    }

    private fun canStop(runtime: VpnWidgetRuntime): Boolean = when (runtime) {
        VpnWidgetRuntime.Unobserved, VpnWidgetRuntime.Stopped -> TProxyService.isActive()
        else -> true
    }

    private fun nextMode() = when {
        settings.transparentProxy -> Mode.TRANSPARENT
        settings.tun2socks -> Mode.TUN
        else -> Mode.CORE
    }

    private fun preferences() = Preferences(nextMode(), settings.selectedProfile, settings.languageTag)

    private val preferenceUpdates = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                null, "selectedProfile", "tun2socks", "transparentProxy", "languageTag" -> trySend(preferences())
            }
        }
        settings.registerChangeListener(listener)
        trySend(preferences())
        awaitClose { settings.unregisterChangeListener(listener) }
    }

    private suspend fun rootMayBeRunning() = withContext(Dispatchers.IO) { settings.xrayCorePid().exists() }

    private suspend fun observe() {
        combine(targets, TProxyService.widgetRuntime, preferenceUpdates, ::Input).collectLatest { input ->
            // The TUN and normal core die with this process. A root helper's PID file is not proof
            // of a running session, but we cannot call that state stopped before the service reports.
            val runtime = if (input.runtime == VpnWidgetRuntime.Unobserved) {
                if (rootMayBeRunning()) VpnWidgetRuntime.Unknown else VpnWidgetRuntime.Stopped
            } else input.runtime
            val selected = input.preferences.selectedId
            if (input.targets.wide && runtime == VpnWidgetRuntime.Stopped && selected > 0) {
                YaxcDatabase.ref(app).profileDao().observeName(selected)
                    .catch { error ->
                        Log.w("VpnWidgets", "Could not read the selected profile name", error)
                        emit(null)
                    }
                    .collect { name -> render(input, runtime, name) }
            } else {
                render(input, runtime)
            }
        }
    }

    private fun localizedContext(): Context {
        val locale = settings.appLocales()[0] ?: return app
        val config = Configuration(app.resources.configuration)
        config.setLocale(locale)
        return app.createConfigurationContext(config)
    }

    private fun render(input: Input, runtime: VpnWidgetRuntime, selectedName: String? = null) {
        // Room can deliver an old result while a preference or a command result is being dispatched.
        if (input.targets != targets.value || input.runtime != TProxyService.widgetRuntime.value ||
            input.preferences != preferences()) return
        val text = localizedContext()
        val connected = runtime as? VpnWidgetRuntime.Connected
        val mode = when (connected?.mode ?: if (runtime == VpnWidgetRuntime.Blocked) Mode.TUN else input.preferences.nextMode) {
            Mode.TUN -> R.string.vpnWidgetModeVpn
            Mode.CORE -> R.string.vpnWidgetModeSocks
            Mode.TRANSPARENT -> R.string.vpnWidgetModeProxy
        }.let(text::getString)
        val (status, compactStatus, color) = when (runtime) {
            is VpnWidgetRuntime.Connected -> Triple(
                text.getString(R.string.vpnWidgetModeOn, mode), R.string.vpnWidgetOn, R.color.vpnWidgetOn,
            )
            VpnWidgetRuntime.Stopped -> Triple(
                text.getString(R.string.vpnWidgetModeOff, mode), R.string.vpnWidgetOff, R.color.vpnWidgetOff,
            )
            VpnWidgetRuntime.Starting -> Triple(
                text.getString(R.string.connectionConnecting), R.string.vpnWidgetStarting, R.color.vpnWidgetOff,
            )
            VpnWidgetRuntime.Blocked -> Triple(
                text.getString(R.string.vpnWidgetBlocked), R.string.vpnWidgetBlockedShort, R.color.vpnWidgetBlocked,
            )
            VpnWidgetRuntime.Unobserved, VpnWidgetRuntime.Unknown -> Triple(
                text.getString(R.string.vpnWidgetUnknown), R.string.vpnWidgetUnknownShort, R.color.vpnWidgetOff,
            )
        }
        val action = when {
            canStop(input.runtime) -> Action.Stop
            input.runtime == VpnWidgetRuntime.Unobserved && runtime == VpnWidgetRuntime.Unknown -> Action.OpenApp
            input.preferences.nextMode == Mode.TUN && VpnService.prepare(app) != null -> Action.Consent
            else -> Action.Start
        }
        val actionLabel = when (action) {
            Action.Stop -> text.getString(R.string.vpnWidgetStopAction, mode)
            Action.Consent -> text.getString(R.string.vpnWidgetConsentAction)
            Action.OpenApp -> text.getString(R.string.vpnWidgetOpenAction)
            Action.Start -> text.getString(R.string.vpnWidgetStartAction, mode)
        }
        val accessibleStatus = if (runtime == VpnWidgetRuntime.Blocked) text.getString(R.string.killSwitchTrafficBlocked) else status
        val activeName = if (connected?.liveRouting == true) text.getString(R.string.liveRouting)
            else connected?.profileName?.takeIf(String::isNotBlank)
        val detail = when (runtime) {
            is VpnWidgetRuntime.Connected -> activeName ?: text.getString(R.string.vpnWidgetProfileUnavailable)
            VpnWidgetRuntime.Stopped -> when {
                input.preferences.selectedId == LiveRoutingHelper.CONNECTION_PROFILE_ID ->
                    text.getString(R.string.vpnWidgetNextProfile, text.getString(R.string.liveRouting))
                input.preferences.selectedId <= 0 -> text.getString(R.string.vpnWidgetNoSelection)
                selectedName.isNullOrBlank() -> text.getString(R.string.vpnWidgetNextUnavailable)
                else -> text.getString(R.string.vpnWidgetNextProfile, selectedName)
            }
            VpnWidgetRuntime.Blocked -> text.getString(R.string.vpnWidgetNoActiveProfile)
            else -> null
        }
        if (input.targets.compact) {
            val views = views(R.layout.vpn_widget_toggle, compact, action, color)
            views.setTextViewText(R.id.vpn_widget_status, text.getString(compactStatus))
            views.setTextViewText(R.id.vpn_widget_mode, mode)
            views.setViewVisibility(R.id.vpn_widget_mode, if (runtime == VpnWidgetRuntime.Unknown) View.GONE else View.VISIBLE)
            views.setContentDescription(android.R.id.background, text.getString(R.string.vpnWidgetA11y, accessibleStatus, actionLabel))
            manager.updateAppWidget(compact, views)
        }
        if (input.targets.wide) {
            val views = views(R.layout.vpn_widget_status, wide, action, color)
            views.setTextViewText(R.id.vpn_widget_status, status)
            views.setTextViewText(R.id.vpn_widget_detail, detail)
            views.setViewVisibility(R.id.vpn_widget_detail, if (detail == null) View.GONE else View.VISIBLE)
            val accessibleDetail = activeName?.let { text.getString(R.string.vpnWidgetActiveProfile, it) } ?: detail
            val description = if (accessibleDetail == null) text.getString(R.string.vpnWidgetA11y, accessibleStatus, actionLabel)
                else text.getString(R.string.vpnWidgetA11yWithDetail, accessibleStatus, accessibleDetail, actionLabel)
            views.setContentDescription(android.R.id.background, description)
            manager.updateAppWidget(wide, views)
        }
        renderedRevision.value = input.targets.revision
    }

    private fun views(layout: Int, provider: ComponentName, action: Action, color: Int): RemoteViews {
        val click = when (action) {
            Action.Consent, Action.OpenApp -> {
                // A direct launcher-initiated activity PendingIntent avoids background launch restrictions.
                val activity = if (action == Action.Consent) VpnWidgetConsentActivity::class.java else MainActivity::class.java
                val intent = Intent(app, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                PendingIntent.getActivity(app, layout, intent, PendingIntent.FLAG_IMMUTABLE)
            }
            Action.Start, Action.Stop -> {
                // The component separates sizes; the action separates Start from Stop even for the same size.
                val intent = Intent(if (action == Action.Stop) STOP else START).setComponent(provider)
                PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            }
        }
        return RemoteViews(app.packageName, layout).apply {
            val tint = app.getColor(color)
            setTextColor(R.id.vpn_widget_status, tint)
            setInt(R.id.vpn_widget_icon, "setColorFilter", tint)
            setOnClickPendingIntent(android.R.id.background, click)
        }
    }
}
