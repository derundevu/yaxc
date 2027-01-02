package io.github.derundevu.yaxc.service

import XrayCore.XrayCore
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.os.Process
import android.util.Log
import androidx.annotation.Keep
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import io.github.derundevu.yaxc.BuildConfig
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.Settings.AppsRoutingMode
import io.github.derundevu.yaxc.Yaxc
import io.github.derundevu.yaxc.activity.MainActivity
import io.github.derundevu.yaxc.database.YaxcDatabase
import io.github.derundevu.yaxc.dto.XrayConfig
import io.github.derundevu.yaxc.helper.ConfigHelper
import io.github.derundevu.yaxc.helper.ConnectionConfigHelper
import io.github.derundevu.yaxc.helper.LiveRoutingHelper
import io.github.derundevu.yaxc.helper.ConnectionFailure
import io.github.derundevu.yaxc.helper.ConnectionFailureState
import io.github.derundevu.yaxc.helper.FileHelper
import io.github.derundevu.yaxc.helper.TransparentProxyHelper
import io.github.derundevu.yaxc.helper.XrayValidationHelper
import io.github.derundevu.yaxc.service.RuntimeOptions.Mode as RuntimeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import org.json.JSONObject
import java.net.InetSocketAddress
import kotlin.coroutines.CoroutineContext
import kotlin.reflect.cast

internal sealed interface VpnWidgetRuntime {
    data object Unobserved : VpnWidgetRuntime
    data object Stopped : VpnWidgetRuntime
    data object Starting : VpnWidgetRuntime
    data object Blocked : VpnWidgetRuntime
    data object Unknown : VpnWidgetRuntime
    data class Connected(
        val mode: RuntimeMode,
        val profileName: String?,
        val liveRouting: Boolean,
    ) : VpnWidgetRuntime
}

@SuppressLint("VpnServicePolicy")
class TProxyService : VpnService() {

    companion object {
        private object NativeLibrary {
            init {
                System.loadLibrary("hev-socks5-tunnel")
            }

            fun ensureLoaded() = Unit
        }

        const val PKG_NAME = BuildConfig.APPLICATION_ID
        const val STATUS_VPN_SERVICE_ACTION_NAME = "$PKG_NAME.VpnStatus"
        const val STOP_VPN_SERVICE_ACTION_NAME = "$PKG_NAME.VpnStop"
        const val STOP_FAILED_SERVICE_ACTION_NAME = "$PKG_NAME.VpnStopFailed"
        const val START_VPN_SERVICE_ACTION_NAME = "$PKG_NAME.VpnStart"
        const val RESTART_VPN_SERVICE_ACTION_NAME = "$PKG_NAME.VpnRestart"
        const val NEW_CONFIG_SERVICE_ACTION_NAME = "$PKG_NAME.NewConfig"
        const val APPLY_ROUTING_SERVICE_ACTION_NAME = "$PKG_NAME.ApplyRouting"
        const val NETWORK_UPDATE_SERVICE_ACTION_NAME = "$PKG_NAME.NetworkUpdate"
        private const val VPN_SERVICE_NOTIFICATION_ID = 1
        private const val OPEN_MAIN_ACTIVITY_ACTION_ID = 2
        private const val STOP_VPN_SERVICE_ACTION_ID = 3
        private const val PROTECTED_MONITOR_ACTIVE_INTERVAL_MS = 5_000L
        private const val PROTECTED_MONITOR_BACKGROUND_INTERVAL_MS = 30_000L
        @Volatile
        private var serviceRunning: Boolean = false
        private val blockingState = MutableStateFlow(false)
        val isBlocking: StateFlow<Boolean> = blockingState.asStateFlow()
        private val widgetRuntimeState = MutableStateFlow<VpnWidgetRuntime>(VpnWidgetRuntime.Unobserved)
        internal val widgetRuntime = widgetRuntimeState.asStateFlow()

        fun isActive(): Boolean = serviceRunning

        fun status(context: Context) = startCommand(context, STATUS_VPN_SERVICE_ACTION_NAME)
        fun stop(context: Context) = startCommand(context, STOP_VPN_SERVICE_ACTION_NAME)
        fun restart(context: Context) = startCommand(context, RESTART_VPN_SERVICE_ACTION_NAME)
        fun newConfig(context: Context) = startCommand(context, NEW_CONFIG_SERVICE_ACTION_NAME)
        fun applyRouting(context: Context) = startCommand(context, APPLY_ROUTING_SERVICE_ACTION_NAME)

        fun start(context: Context, check: Boolean) {
            if (check && prepare(context) != null) {
                Log.e(
                    "TProxyService",
                    "Can't start: VpnService#prepare(): needs user permission"
                )
                ConnectionFailureState.report(
                    ConnectionFailure(context.getString(R.string.connectionPermissionRequired))
                )
                return
            }
            startCommand(context, START_VPN_SERVICE_ACTION_NAME, true)
        }

        private fun startCommand(context: Context, name: String, foreground: Boolean = false) {
            Intent(context, TProxyService::class.java).also {
                it.action = name
                if (foreground) {
                    context.startForegroundService(it)
                } else {
                    context.startService(it)
                }
            }
        }
    }

    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }
    private val connectivityManager by lazy { getSystemService(ConnectivityManager::class.java) }
    private val powerManager by lazy { getSystemService(PowerManager::class.java) }
    private val settings by lazy { Settings(applicationContext) }
    private val transparentProxyHelper by lazy { TransparentProxyHelper(this, settings) }
    private val configRepository by lazy { Yaxc::class.cast(application).configRepository }
    private val profileRepository by lazy { Yaxc::class.cast(application).profileRepository }
    private val database by lazy { YaxcDatabase.ref(applicationContext) }
    internal var commandDispatcher: CoroutineDispatcher = Dispatchers.IO
    private val scope by lazy { CoroutineScope(SupervisorJob() + commandDispatcher) }
    private val runtimeLock = Any()
    private var commandJob: Job? = null
    private var stopJob: Job? = null
    private var healthJob: Job? = null
    @Volatile
    private var configJob: Job? = null
    // Android service lifetime is owned by the main thread, independently of native teardown.
    private var latestStartId = 0
    private var startGeneration = 0L
    private var stopPending = false
    private var serviceDestroyed = false

    private var isRunning: Boolean = false
    private var tunDevice: ParcelFileDescriptor? = null
    private var coreOwned = false
    private var tunnelOwned = false
    private var cellularCallback: ConnectivityManager.NetworkCallback? = null
    private val tunOwnerPolicyCache = linkedMapOf<Int, Boolean>()
    private val uncertainConnectionUids = mutableSetOf<Int>()
    private var activeMode: RuntimeMode? = null
    private var activeConfig: RuntimeSnapshot? = null
    @Volatile
    private var activeProfileName: String? = null
    private var activeProfileIsLiveRouting = false
    @Volatile
    private var runtimeOptions: RuntimeOptions? = null
    @Volatile
    private var tunIdentityPackages: Map<Int, Set<String>> = emptyMap()
    private var connectionIdentityPackages: Map<String, Int> = emptyMap()
    private var connectionCapturedPackages: Map<String, Int> = emptyMap()
    private var powerReceiverRegistered = false
    @Volatile
    private var lastReportedScreenInteractive: Boolean? = null
    private val powerWake = Channel<Unit>(Channel.CONFLATED)
    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            syncPowerState()
        }
    }

    private class RuntimeSnapshot(
        val text: String,
        val options: RuntimeOptions,
        val restartKey: String,
        val identityPackages: Map<String, Int>,
    ) {
        val uidPackages: Map<Int, Set<String>> = identityPackages.entries.groupBy { it.value }
            .mapValues { (_, apps) -> apps.mapTo(mutableSetOf()) { it.key } }
        private val comparableText = ConnectionConfigHelper.runtimeComparison(text)

        override fun equals(other: Any?): Boolean = other is RuntimeSnapshot &&
            comparableText == other.comparableText && options == other.options &&
            restartKey == other.restartKey && identityPackages == other.identityPackages

        override fun hashCode(): Int {
            var hash = comparableText.hashCode()
            hash = 31 * hash + options.hashCode()
            hash = 31 * hash + restartKey.hashCode()
            return 31 * hash + identityPackages.hashCode()
        }
    }
    private data class ConfigCandidate(
        val name: String,
        val snapshot: RuntimeSnapshot,
        val liveRouting: Boolean,
    )

    /** Only the platform/native boundary is replaceable; command ownership stays in the service. */
    internal interface RuntimeBoundary {
        suspend fun validate(config: String): String
        fun startCore(config: XrayConfig, transparent: Boolean)
        fun stopCore(transparent: Boolean)
        fun coreRunning(): Boolean
        fun applyRouting(config: String): String
        fun establish(builder: Builder): ParcelFileDescriptor?
        fun startTunnel(configPath: String, fd: Int): Boolean
        fun stopTunnel(): Boolean
        fun tunnelRunning(): Boolean
        fun transparentRunning(): Boolean
        fun enableTransparent()
        fun disableTransparent()
        fun setScreenInteractive(interactive: Boolean) {}
    }

    internal var runtime: RuntimeBoundary = object : RuntimeBoundary {
        override suspend fun validate(config: String) = XrayValidationHelper.validate(this@TProxyService, config)
        override fun startCore(config: XrayConfig, transparent: Boolean) {
            if (transparent) {
                transparentProxyHelper.startService(checkNotNull(runtimeOptions?.transparent))
                Yaxc::class.cast(application).connectionRepository.unsupportedRuntime()
            } else {
                val repository = Yaxc::class.cast(application).connectionRepository
                val interactive = currentScreenInteractive()
                lastReportedScreenInteractive = interactive
                XrayCore.setScreenInteractive(interactive)
                repository.setScreenInteractive(interactive)
                repository.startNativeRuntime(XrayCore::setConnectionAnalyticsEnabled) {
                    val diagnostic = XrayCore.start(config.dir, config.file)
                    check(diagnostic.isEmpty()) { diagnostic }
                    repository.startRuntime(
                        connectionIdentityPackages,
                        XrayCore::connectionSnapshot,
                        XrayCore::clearConnectionHistory,
                        XrayCore::setConnectionAnalyticsEnabled,
                    )
                }
                connectionCapturedPackages = connectionIdentityPackages
            }
        }
        override fun stopCore(transparent: Boolean) {
            if (transparent) {
                transparentProxyHelper.stopService()
                Yaxc::class.cast(application).connectionRepository.endRuntime(null)
            } else {
                XrayCore.stop()
                val repository = Yaxc::class.cast(application).connectionRepository
                repository.endRuntime(if (repository.state.value.captureEnabled) XrayCore.connectionSnapshot() else null)
            }
        }
        override fun coreRunning(): Boolean = XrayCore.isCoreRunning()
        override fun applyRouting(config: String): String {
            val changedPackages = connectionCapturedPackages != connectionIdentityPackages
            val preceding = if (changedPackages && Yaxc::class.cast(application).connectionRepository.state.value.captureEnabled) {
                XrayCore.connectionSnapshot()
            } else null
            val diagnostic = XrayCore.applyRouting(config)
            if (diagnostic.isEmpty()) {
                if (changedPackages) {
                    Yaxc::class.cast(application).connectionRepository.updatePackages(connectionIdentityPackages, preceding)
                    connectionCapturedPackages = connectionIdentityPackages
                }
            }
            return diagnostic
        }
        override fun establish(builder: Builder) = builder.establish()
        override fun startTunnel(configPath: String, fd: Int): Boolean {
            NativeLibrary.ensureLoaded()
            return TProxyStartService(configPath, fd)
        }
        override fun stopTunnel(): Boolean {
            NativeLibrary.ensureLoaded()
            return TProxyStopService()
        }
        override fun tunnelRunning(): Boolean {
            NativeLibrary.ensureLoaded()
            return TProxyIsRunning()
        }
        override fun transparentRunning() = transparentProxyHelper.isRunning()
        override fun enableTransparent() {
            transparentProxyHelper.enableProxy()
            transparentProxyHelper.monitorNetwork()
        }
        override fun disableTransparent() = transparentProxyHelper.disableProxy()
        override fun setScreenInteractive(interactive: Boolean) {
            XrayCore.setScreenInteractive(interactive)
            Yaxc::class.cast(application).connectionRepository.setScreenInteractive(interactive)
        }
    }

    private external fun TProxyStartService(configPath: String, fd: Int): Boolean
    private external fun TProxyStopService(): Boolean
    private external fun TProxyIsRunning(): Boolean
    private external fun TProxyGetStats(): LongArray

    private fun currentScreenInteractive(): Boolean {
        val manager = powerManager ?: return true
        return manager.isInteractive && !manager.isDeviceIdleMode
    }

    private fun syncPowerState() {
        val interactive = currentScreenInteractive()
        if (lastReportedScreenInteractive == interactive) return
        lastReportedScreenInteractive = interactive
        powerWake.trySend(Unit)
        scope.launch { runtime.setScreenInteractive(interactive) }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(this, powerReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        powerReceiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        syncPowerState()
        latestStartId = startId
        val systemStart = intent == null || intent.action == SERVICE_INTERFACE
        val action = if (systemStart) START_VPN_SERVICE_ACTION_NAME else intent?.action
        if (action == START_VPN_SERVICE_ACTION_NAME || action == RESTART_VPN_SERVICE_ACTION_NAME) {
            startGeneration++
            stopPending = false
            val previousWidgetRuntime = widgetRuntimeState.value
            if (previousWidgetRuntime == VpnWidgetRuntime.Stopped || previousWidgetRuntime == VpnWidgetRuntime.Unobserved) {
                widgetRuntimeState.compareAndSet(previousWidgetRuntime, VpnWidgetRuntime.Starting)
            }
            startForeground(
                VPN_SERVICE_NOTIFICATION_ID,
                createNotification(activeProfileName ?: getString(R.string.connectionConnecting)),
            )
        }
        val generation = startGeneration
        when (action) {
            START_VPN_SERVICE_ACTION_NAME, RESTART_VPN_SERVICE_ACTION_NAME,
            NEW_CONFIG_SERVICE_ACTION_NAME, APPLY_ROUTING_SERVICE_ACTION_NAME -> {
                val previous = commandJob
                val previousStop = stopJob
                configJob?.cancel()
                ConnectionFailureState.clear()
                configJob = scope.launch {
                    try {
                        // Cancelling an intermediate config waiter must not let START overtake STOP.
                        if (previousStop !== previous) previousStop?.join()
                        previous?.join()
                        currentCoroutineContext().ensureActive()
                        configure(checkNotNull(action), generation, systemStart)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        currentCoroutineContext().ensureActive()
                        Log.e("TProxyService", "Connection operation failed", error)
                        val failure = ConnectionFailure.fromDiagnostic(
                            error.message?.takeIf { it.isNotBlank() } ?: getString(R.string.invalidProfile),
                            applicationContext.filesDir,
                        )
                        currentCoroutineContext().ensureActive()
                        ConnectionFailureState.report(failure)
                        synchronized(runtimeLock) {
                            if (hasProtection() && !isRunning) markBlocked()
                        }
                        if (!getIsRunning()) stopVpn(generation, notifyStop = false)
                        broadcastStatus()
                    } finally {
                        withContext(NonCancellable + Dispatchers.Main.immediate) {
                            finishPendingStop()
                        }
                    }
                }
                commandJob = configJob
            }
            STOP_VPN_SERVICE_ACTION_NAME -> enqueueStop()
            STATUS_VPN_SERVICE_ACTION_NAME -> scope.launch {
                broadcastStatus()
                withContext(Dispatchers.Main.immediate) {
                    if (!getIsRunning() && commandJob?.isActive != true) stopPending = true
                    finishPendingStop()
                }
            }
            NETWORK_UPDATE_SERVICE_ACTION_NAME -> scope.launch {
                transparentProxyHelper.networkUpdate()
                withContext(Dispatchers.Main.immediate) { finishPendingStop() }
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        enqueueStop()
    }

    override fun onDestroy() {
        serviceDestroyed = true
        stopPending = false
        if (powerReceiverRegistered) {
            runCatching { unregisterReceiver(powerReceiver) }
            powerReceiverRegistered = false
        }
        scope.cancel()
        if (!stopVpnInternal()) widgetRuntimeState.value = VpnWidgetRuntime.Unknown
        cellularCallback?.let { connectivityManager.unregisterNetworkCallback(it) }
        cellularCallback = null
        serviceRunning = getIsRunning()
        synchronized(tunOwnerPolicyCache) { tunOwnerPolicyCache.clear() }
        super.onDestroy()
    }


    private fun getIsRunning(): Boolean = synchronized(runtimeLock) {
        if (hasProtection()) return@synchronized true
        when (activeMode) {
            RuntimeMode.TRANSPARENT -> isRunning && runtime.transparentRunning()
            RuntimeMode.TUN -> isRunning && runtime.tunnelRunning()
            RuntimeMode.CORE -> isRunning
            null -> false
        }
    }

    private suspend fun configure(action: String, generation: Long, systemStart: Boolean) {
        if (action == START_VPN_SERVICE_ACTION_NAME && getIsRunning() && !blockingState.value &&
            (!systemStart || activeMode == RuntimeMode.TUN)) return
        if (isConditionalUpdate(action) && !getIsRunning()) {
            broadcastStatus()
            return
        }
        var validated: RuntimeSnapshot? = null
        var diagnostic = ""
        while (true) {
            var pending: RuntimeSnapshot? = null
            // Keep the selected connection, group members and global config in one committed database state.
            // Validation runs outside the transaction and runtime lock; STOP never waits for it.
            val complete = database.withTransaction {
                val selected = settings.selectedProfile
                val standalone = selected == LiveRoutingHelper.CONNECTION_PROFILE_ID
                val profile = if (selected > 0L && database.profileDao().indexOf(selected) != null) {
                    profileRepository.find(selected)
                } else null
                val options = RuntimeOptions.capture(settings, applicationContext.packageName)
                check(!systemStart || options.mode == RuntimeMode.TUN) {
                    "Android Always-on VPN requires VPN mode. Select VPN mode in yaxc settings."
                }
                if (!options.killSwitch && action == RESTART_VPN_SERVICE_ACTION_NAME) {
                    val context = currentCoroutineContext()
                    synchronized(runtimeLock) {
                        context.ensureActive()
                        if (blockingState.value) {
                            check(stopVpnInternal()) { "Failed to stop the previous VPN" }
                        }
                    }
                }
                if (options.killSwitch) {
                    val context = currentCoroutineContext()
                    synchronized(runtimeLock) {
                        context.ensureActive()
                        if (activeMode == null) {
                            establishProtection(
                                options,
                                if (standalone) getString(R.string.liveRouting) else profile?.name ?: getString(R.string.killSwitch),
                            )
                        }
                    }
                }
                val candidate = if (standalone || profile != null) {
                    if (action == APPLY_ROUTING_SERVICE_ACTION_NAME && !standalone) {
                        broadcastStatus()
                        return@withTransaction true
                    }
                    val packageUids = if (options.mode == RuntimeMode.TUN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        packageManager.getInstalledApplications(0).associate { app -> app.packageName to app.uid }
                    } else emptyMap()
                    // Ordinary profiles use only their own config and the shared Core Routing settings.
                    // A saved Live Routing plan must not affect or prevent their connection.
                    val base = ConfigHelper(
                        settings, configRepository.get(), profile?.config ?: "{}",
                        target = if (standalone) ConfigHelper.Target.LiveRoutingBase else ConfigHelper.Target.Profile,
                    ).toString()
                    val text = if (standalone) {
                        check(options.mode != RuntimeMode.TRANSPARENT) {
                            "Live proxy groups are unavailable in root mode. Use VPN or SOCKS mode."
                        }
                        val plan = LiveRoutingHelper.decode(settings.liveRoutingPlan)
                        check(plan.rules.none { rule -> rule.enabled && rule.packages.isNotEmpty() } ||
                            (options.mode == RuntimeMode.TUN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)) {
                            "Application rules require VPN mode on Android 10 or newer."
                        }
                        val profiles = plan.groups.flatMap { group -> group.profileIds }.distinct()
                            .mapNotNull { id ->
                                if (database.profileDao().indexOf(id) == null) null
                                else id to profileRepository.find(id)
                            }.toMap()
                        // Only outbound graphs come from members, never their global runtime settings.
                        LiveRoutingHelper.compile(
                            base, plan, profiles, packageUids, settings.socksUsername.trim(), settings.socksPassword.trim(),
                            pingAddress = settings.pingAddress.trim(),
                            healthIntervalSeconds = settings.liveRoutingHealthIntervalSeconds,
                        )
                    } else {
                        if (options.mode == RuntimeMode.TRANSPARENT) base else ConnectionConfigHelper.ordinary(
                            base, checkNotNull(profile), packageUids, settings.socksUsername.trim(), settings.socksPassword.trim(),
                        )
                    }
                    ConfigCandidate(
                        if (standalone) getString(R.string.liveRouting) else checkNotNull(profile).name,
                        RuntimeSnapshot(text, options, restartKey(base), packageUids),
                        liveRouting = standalone,
                    )
                } else null
                if (candidate == null) {
                    currentCoroutineContext().ensureActive()
                    check(action != APPLY_ROUTING_SERVICE_ACTION_NAME) {
                        "The selected default profile is missing. Live routing cannot replace the running session."
                    }
                    val hadRuntime = synchronized(runtimeLock) { activeMode != null }
                    currentCoroutineContext().ensureActive()
                    ConnectionFailureState.report(ConnectionFailure(getString(R.string.connectionMissingProfile)))
                    if (synchronized(runtimeLock) { hasProtection() }) {
                        broadcastStatus()
                        return@withTransaction true
                    }
                    check(stopVpn(generation, notifyStop = hadRuntime)) {
                        "Failed to stop the previous VPN"
                    }
                    broadcastStatus()
                    return@withTransaction true
                }
                val context = currentCoroutineContext()
                synchronized(runtimeLock) {
                    context.ensureActive()
                    if (isConditionalUpdate(action) && !getIsRunning()) {
                        broadcastStatus()
                        return@synchronized true
                    }
                    if (isConditionalUpdate(action) && !blockingState.value && candidate.snapshot == activeConfig) {
                        rememberActiveProfile(candidate)
                        notificationManager.notify(VPN_SERVICE_NOTIFICATION_ID, createNotification(candidate.name))
                        broadcastStatus()
                        return@synchronized true
                    }
                    if (action == APPLY_ROUTING_SERVICE_ACTION_NAME) {
                        check(canApplyRouting(candidate.snapshot)) {
                            "Other connection settings changed. Reconnect explicitly before applying live routing."
                        }
                    }
                    // Re-read after asynchronous validation. A newer committed edit must not be
                    // replaced by a stale candidate even when it did not send another command.
                    if (candidate.snapshot != validated) {
                        pending = candidate.snapshot
                        return@synchronized false
                    }
                    check(diagnostic.isEmpty()) { diagnostic }
                    applyCandidate(action, candidate, context)
                    true
                }
            }
            if (complete) {
                return
            }
            val snapshot = checkNotNull(pending)
            diagnostic = runtime.validate(snapshot.text)
            currentCoroutineContext().ensureActive()
            validated = snapshot
        }
    }

    private fun writeConfig(snapshot: RuntimeSnapshot): XrayConfig {
        val file = settings.xrayConfig()
        FileHelper.createOrUpdate(file, snapshot.text)
        return XrayConfig(applicationContext.filesDir.absolutePath, file.absolutePath)
    }

    private fun isConditionalUpdate(action: String) =
        action == NEW_CONFIG_SERVICE_ACTION_NAME || action == APPLY_ROUTING_SERVICE_ACTION_NAME

    private fun canApplyRouting(snapshot: RuntimeSnapshot): Boolean {
        val active = activeConfig ?: return false
        return activeMode != RuntimeMode.TRANSPARENT && isRunning && !blockingState.value && getIsRunning() &&
            active.options == snapshot.options && active.restartKey == snapshot.restartKey
    }

    /** Rules, balancers and outbound graphs are live; listeners, DNS and routing resolution are not. */
    private fun restartKey(text: String): String {
        val root = JSONObject(text)
        root.remove("outbounds")
        root.remove("_yaxcLiveHealth")
        root.remove(ConnectionConfigHelper.PROFILE_METADATA_KEY)
        root.optJSONObject("routing")?.let { routing ->
            routing.remove("rules")
            routing.remove("balancers")
        }
        return root.toString()
    }

    private fun applyCandidate(action: String, candidate: ConfigCandidate, context: CoroutineContext) {
        val snapshot = candidate.snapshot
        connectionIdentityPackages = snapshot.identityPackages
        if (isConditionalUpdate(action) && canApplyRouting(snapshot)) {
            val diagnostic = runtime.applyRouting(snapshot.text)
            check(diagnostic.isEmpty()) { diagnostic }
            // Publish only after the native routing snapshot commits. Never restart on rejection.
            activeConfig = snapshot
            tunIdentityPackages = snapshot.uidPackages
            rememberActiveProfile(candidate)
            writeConfig(snapshot)
            ConnectionFailureState.clear()
            notificationManager.notify(VPN_SERVICE_NOTIFICATION_ID, createNotification(candidate.name))
            broadcastStart(NEW_CONFIG_SERVICE_ACTION_NAME, candidate.name)
            return
        }
        if (snapshot.options.mode == RuntimeMode.TUN &&
            (snapshot.options.killSwitch || hasProtection())) {
            applyProtectedCandidate(candidate, context, action)
            return
        }
        if (
            isConditionalUpdate(action) && getIsRunning() &&
            activeConfig?.options == snapshot.options
        ) {
            try {
                val transparent = activeMode == RuntimeMode.TRANSPARENT
                runtime.stopCore(transparent)
                runtime.startCore(writeConfig(snapshot), transparent)
                context.ensureActive()
                activeConfig = snapshot
                tunIdentityPackages = snapshot.uidPackages
                rememberActiveProfile(candidate)
                notificationManager.notify(VPN_SERVICE_NOTIFICATION_ID, createNotification(candidate.name))
                broadcastStart(NEW_CONFIG_SERVICE_ACTION_NAME, candidate.name)
            } catch (error: Exception) {
                stopVpnInternal()
                throw error
            }
            return
        }
        if (activeMode != null) {
            check(stopVpnInternal()) {
                "Failed to stop the previous VPN"
            }
        }
        context.ensureActive()
        val config = writeConfig(snapshot)
        activeMode = snapshot.options.mode
        runtimeOptions = snapshot.options
        tunIdentityPackages = snapshot.uidPackages
        try {
            coreOwned = true
            runtime.startCore(config, activeMode == RuntimeMode.TRANSPARENT)
            context.ensureActive()
            startVPN(candidate, context, action)
        } catch (error: Exception) {
            stopVpnInternal()
            throw error
        }
    }

    private fun rememberActiveProfile(candidate: ConfigCandidate) {
        activeProfileName = candidate.name
        activeProfileIsLiveRouting = candidate.liveRouting
    }


    private fun startVPN(candidate: ConfigCandidate, context: CoroutineContext, action: String) {
        if (activeMode == RuntimeMode.TRANSPARENT) {
            runtime.enableTransparent()
        } else if (activeMode == RuntimeMode.TUN) {
            val options = checkNotNull(candidate.snapshot.options.tun)
            synchronized(tunOwnerPolicyCache) { tunOwnerPolicyCache.clear() }
            val result = runCatching {
                val tunName = options.name.ifBlank { getString(R.string.appName) }
                if (tunDevice == null) tunDevice = establishTun(options)

                /** Create, Update tun2socks config */
                val tun2socksConfig = arrayListOf(
                    "tunnel:",
                    "  name: $tunName",
                    "  mtu: ${options.mtu}",
                    "socks5:",
                    "  address: ${options.socksAddress}",
                    "  port: ${options.socksPort}",
                )
                if (options.socksUsername.isNotEmpty() && options.socksPassword.isNotEmpty()) {
                    tun2socksConfig.add("  username: ${options.socksUsername}")
                    tun2socksConfig.add("  password: ${options.socksPassword}")
                }
                tun2socksConfig.add(if (options.socksUdp) "  udp: udp" else "  udp: tcp")
                tun2socksConfig.add("")
                FileHelper.createOrUpdate(
                    settings.tun2socksConfig(),
                    tun2socksConfig.joinToString("\n")
                )

                /** Start tun2socks */
                tunnelOwned = true
                check(runtime.startTunnel(settings.tun2socksConfig().absolutePath, tunDevice!!.fd)) {
                    "Failed to start tun2socks worker"
                }
            }
            result.exceptionOrNull()?.let { error ->
                Log.e(
                    "TProxyService",
                    "Failed to start tun2socks VPN",
                    error
                )
                throw error
            }
        }
        context.ensureActive()

        /** Service Notification */
        val name = candidate.name
        rememberActiveProfile(candidate)

        /** Listen for cellular changes */
        if (cellularCallback == null) {
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .build()
            cellularCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val transparent = synchronized(runtimeLock) {
                        activeMode == RuntimeMode.TRANSPARENT && isRunning
                    }
                    if (transparent) this@TProxyService.transparentProxyHelper.networkUpdate()
                }
            }
            connectivityManager.registerNetworkCallback(request, cellularCallback!!)
        }

        /** Broadcast start event */
        isRunning = true
        serviceRunning = true
        activeConfig = candidate.snapshot
        blockingState.value = false
        notificationManager.notify(VPN_SERVICE_NOTIFICATION_ID, createNotification(name))
        monitorProtectedRuntime()
        ConnectionFailureState.clear()
        broadcastStart(
            if (action == NEW_CONFIG_SERVICE_ACTION_NAME) action else START_VPN_SERVICE_ACTION_NAME,
            name,
        )
    }

    private fun hasProtection(): Boolean =
        tunDevice != null && runtimeOptions?.killSwitch == true

    /** Must be called with runtimeLock held, including during asynchronous validation. */
    private fun establishProtection(candidate: ConfigCandidate) {
        establishProtection(candidate.snapshot.options, candidate.name)
        tunIdentityPackages = candidate.snapshot.uidPackages
    }

    private fun establishProtection(options: RuntimeOptions, name: String) {
        val device = establishTun(checkNotNull(options.tun))
        tunDevice = device
        activeMode = RuntimeMode.TUN
        runtimeOptions = options
        activeProfileName = name
        markBlocked()
    }

    private fun applyProtectedCandidate(candidate: ConfigCandidate, context: CoroutineContext, action: String) {
        val snapshot = candidate.snapshot
        if (activeMode != null && activeMode != RuntimeMode.TUN) {
            check(stopVpnInternal()) { "Failed to stop the previous VPN" }
        }
        if (tunDevice == null) establishProtection(candidate)
        check(stopForwarding()) { "Failed to stop the previous VPN" }
        markBlocked()
        try {
            context.ensureActive()
            val previousOptions = checkNotNull(runtimeOptions?.tun)
            val nextOptions = checkNotNull(snapshot.options.tun)
            if (!previousOptions.sameInterface(nextOptions)) {
                // Android replaces its interface only on successful establish. Keep our old
                // descriptor owned until then; a rejected replacement must remain fail-closed.
                val replacement = establishTun(nextOptions)
                val previous = tunDevice
                tunDevice = replacement
                runCatching { previous?.close() }
            }
            runtimeOptions = snapshot.options
            tunIdentityPackages = snapshot.uidPackages
            activeProfileName = candidate.name
            connectionIdentityPackages = snapshot.identityPackages
            context.ensureActive()
            val config = writeConfig(snapshot)
            coreOwned = true
            runtime.startCore(config, transparent = false)
            context.ensureActive()
            startVPN(candidate, context, action)
        } catch (error: Exception) {
            if (hasProtection()) {
                if (stopForwarding()) markBlocked()
            } else {
                stopVpnInternal()
            }
            throw error
        }
    }

    private fun markBlocked() {
        if (!hasProtection() || tunnelOwned) return
        isRunning = false
        serviceRunning = true
        blockingState.value = true
        notificationManager.notify(
            VPN_SERVICE_NOTIFICATION_ID,
            createNotification(activeProfileName ?: getString(R.string.killSwitch)),
        )
        broadcastStatus()
    }

    private fun monitorProtectedRuntime() {
        healthJob?.cancel()
        healthJob = null
        if (!hasProtection()) return
        while (powerWake.tryReceive().isSuccess) Unit
        healthJob = scope.launch {
            while (isActive) {
                val interactive = lastReportedScreenInteractive ?: currentScreenInteractive()
                val intervalMs = if (interactive) {
                    PROTECTED_MONITOR_ACTIVE_INTERVAL_MS
                } else {
                    PROTECTED_MONITOR_BACKGROUND_INTERVAL_MS
                }
                val woken = withTimeoutOrNull(intervalMs) {
                    powerWake.receive()
                    true
                } == true
                val stillInteractive = lastReportedScreenInteractive ?: currentScreenInteractive()
                if (woken && !stillInteractive) continue
                synchronized(runtimeLock) {
                    if (!hasProtection() || !isRunning) return@launch
                    val healthy = runCatching { runtime.coreRunning() && runtime.tunnelRunning() }
                        .getOrDefault(false)
                    if (!healthy) {
                        if (stopForwarding()) markBlocked()
                        else widgetRuntimeState.value = VpnWidgetRuntime.Unknown
                        ConnectionFailureState.report(
                            ConnectionFailure(getString(R.string.killSwitchRuntimeStopped)),
                        )
                        broadcastStatus()
                    }
                    if (healthy && widgetRuntimeState.value == VpnWidgetRuntime.Unknown) {
                        publishWidgetRuntime(running = true, confirmed = true)
                    }
                }
            }
        }
    }

    private fun establishTun(options: RuntimeOptions.Tun): ParcelFileDescriptor {
        val tun = Builder()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tun.setMetered(false)
        tun.setMtu(options.mtu)
        tun.setSession(options.name.ifBlank { getString(R.string.appName) })
        tun.addAddress(options.address, options.prefix)
        tun.addDnsServer(options.primaryDns)
        tun.addDnsServer(options.secondaryDns)
        options.ipv6?.let { ipv6 ->
            tun.addAddress(ipv6.address, ipv6.prefix)
            tun.addDnsServer(ipv6.primaryDns)
            tun.addDnsServer(ipv6.secondaryDns)
            tun.addRoute("::", 0)
        }
        if (options.bypassLan) {
            options.routes.forEach {
                val address = it.split('/')
                tun.addRoute(address[0], address[1].toInt())
            }
        } else {
            tun.addRoute("0.0.0.0", 0)
        }
        applyAppsRouting(tun, options)
        return checkNotNull(runtime.establish(tun)) { "tun#establish failed" }
    }

    private fun enqueueStop() {
        val previousStop = stopJob
        val generation = startGeneration
        configJob?.cancel()
        configJob = null
        // The isolated constructor cannot be interrupted; it must not delay active teardown.
        stopJob = scope.launch {
            previousStop?.join()
            stopVpn(generation, notifyStop = true)
        }
        commandJob = stopJob
    }

    private suspend fun stopVpn(generation: Long, notifyStop: Boolean): Boolean {
        if (!stopVpnInternal()) {
            synchronized(runtimeLock) { publishWidgetRuntime(getIsRunning()) }
            if (notifyStop) {
                sendBroadcast(Intent(STOP_FAILED_SERVICE_ACTION_NAME).setPackage(BuildConfig.APPLICATION_ID))
            }
            return false
        }
        withContext(NonCancellable + Dispatchers.Main.immediate) {
            if (serviceDestroyed) return@withContext
            if (generation == startGeneration) {
                stopPending = true
                finishPendingStop()
            }
            // A replacement runtime waits for this job, so STOP is acknowledged before its START.
            if (notifyStop) broadcastStop()
        }
        return true
    }

    private fun finishPendingStop() {
        if (serviceDestroyed || !stopPending) return
        // AMS may already know a newer start that onStartCommand has not received yet.
        if (stopSelfResult(latestStartId)) {
            stopPending = false
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    /** Stop/join forwarding without relinquishing Android's routing ownership. */
    private fun stopForwarding(): Boolean {
        if (tunnelOwned) {
            if (!runtime.stopTunnel()) {
                Log.e("TProxyService", "Failed to join tun2socks worker")
                return false
            }
            tunnelOwned = false
        }
        healthJob?.cancel()
        healthJob = null
        isRunning = false
        if (coreOwned) {
            runtime.stopCore(activeMode == RuntimeMode.TRANSPARENT)
            coreOwned = false
        }
        return true
    }

    private fun stopVpnInternal(): Boolean = synchronized(runtimeLock) {
        if (activeMode == RuntimeMode.TRANSPARENT) runtime.disableTransparent()
        if (!stopForwarding()) return false
        synchronized(tunOwnerPolicyCache) { tunOwnerPolicyCache.clear() }
        runCatching { tunDevice?.close() }
        tunDevice = null
        activeMode = null
        activeConfig = null
        activeProfileName = null
        activeProfileIsLiveRouting = false
        runtimeOptions = null
        tunIdentityPackages = emptyMap()
        serviceRunning = false
        blockingState.value = false
        if (widgetRuntimeState.value != VpnWidgetRuntime.Unobserved) {
            widgetRuntimeState.value = VpnWidgetRuntime.Stopped
        }
        return true
    }

    private fun applyAppsRouting(tun: Builder, options: RuntimeOptions.Tun) {
        when (options.appsRoutingMode) {
            AppsRoutingMode.Disabled -> {
                tun.addDisallowedApplication(applicationContext.packageName)
                return
            }

            AppsRoutingMode.Exclude -> {
                tun.addDisallowedApplication(applicationContext.packageName)
            }

            AppsRoutingMode.Include -> Unit
        }

        options.appsRouting.forEach { packageName ->
            val result = runCatching {
                when (options.appsRoutingMode) {
                    AppsRoutingMode.Disabled -> Unit
                    AppsRoutingMode.Exclude -> tun.addDisallowedApplication(packageName)
                    AppsRoutingMode.Include -> tun.addAllowedApplication(packageName)
                }
            }
            result.exceptionOrNull()?.let { error ->
                Log.w("TProxyService", "Skip apps routing package: $packageName", error)
            }
        }
    }

    @Keep
    private fun shouldUseTunConnectionOwnerCheck(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    }

    @Keep
    private fun tunConnectionOwnerUid(
        protocol: Int,
        localAddress: String,
        localPort: Int,
        remoteAddress: String,
        remotePort: Int,
    ): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return Process.INVALID_UID
        val options = runtimeOptions?.tun ?: return Process.INVALID_UID
        if (options.socksUsername.isEmpty() || options.socksPassword.isEmpty()) return Process.INVALID_UID
        val uid = runCatching {
            connectivityManager.getConnectionOwnerUid(
                protocol,
                InetSocketAddress(InetAddress.getByName(localAddress), localPort),
                InetSocketAddress(InetAddress.getByName(remoteAddress), remotePort),
            )
        }.getOrDefault(Process.INVALID_UID)
        // UIDs can be reused after uninstall. Never lend a removed app's identity to its replacement.
        val expected = tunIdentityPackages[uid] ?: return Process.INVALID_UID
        val stillInstalled = runCatching {
            val current = packageManager.getPackagesForUid(uid) ?: return@runCatching false
            if ((current.size != expected.size || !current.all { it in expected }) &&
                synchronized(tunOwnerPolicyCache) { uncertainConnectionUids.add(uid) }) {
                (applicationContext as Yaxc).connectionRepository.invalidateUid(uid)
            }
            // Keep the existing UID-based routing semantics. Analytics uncertainty
            // must never make a previously matched app rule fall through.
            current.any { it in expected }
        }.getOrDefault(false)
        return if (stillInstalled) uid else Process.INVALID_UID
    }

    @Keep
    private fun shouldAllowTunConnection(
        protocol: Int,
        localAddress: String,
        localPort: Int,
        remoteAddress: String,
        remotePort: Int,
    ): Boolean {
        val options = runtimeOptions?.tun
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || options?.ownerDefense != true) {
            return true
        }

        val local = runCatching {
            InetSocketAddress(InetAddress.getByName(localAddress), localPort)
        }.getOrElse {
            Log.w(
                "TProxyService",
                "tun0 defense failed to parse local address: $localAddress:$localPort",
                it,
            )
            return false
        }
        val remote = runCatching {
            InetSocketAddress(InetAddress.getByName(remoteAddress), remotePort)
        }.getOrElse {
            Log.w(
                "TProxyService",
                "tun0 defense failed to parse remote address: $remoteAddress:$remotePort",
                it,
            )
            return false
        }

        val ownerUid = runCatching {
            connectivityManager.getConnectionOwnerUid(protocol, local, remote)
        }.getOrElse {
            Log.w(
                "TProxyService",
                "tun0 defense failed to resolve owner uid for $localAddress:$localPort -> $remoteAddress:$remotePort",
                it,
            )
            return false
        }

        if (ownerUid == Process.INVALID_UID) {
            val isDnsBootstrapFlow = localPort == 53 ||
                localPort == 853 ||
                remotePort == 53 ||
                remotePort == 853
            if (isDnsBootstrapFlow) {
                return true
            }

            Log.w(
                "TProxyService",
                "tun0 defense blocked unresolved uid for $localAddress:$localPort -> $remoteAddress:$remotePort"
            )
            return false
        }

        if (ownerUid == Process.myUid() || ownerUid < Process.FIRST_APPLICATION_UID) {
            return true
        }

        synchronized(tunOwnerPolicyCache) {
            tunOwnerPolicyCache[ownerUid]?.let { return it }
        }

        val packages = packageManager.getPackagesForUid(ownerUid)
            ?.asSequence()
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            ?.toSet()
            .orEmpty()

        val allowedPackages = options.appsRouting

        val isAllowed = when (options.appsRoutingMode) {
            AppsRoutingMode.Disabled -> true
            AppsRoutingMode.Exclude -> packages.none {
                it == applicationContext.packageName || it in allowedPackages
            }
            AppsRoutingMode.Include -> packages.any { it in allowedPackages }
        }

        synchronized(tunOwnerPolicyCache) {
            tunOwnerPolicyCache[ownerUid] = isAllowed
        }

        if (!isAllowed) {
            Log.w(
                "TProxyService",
                "tun0 defense blocked uid=$ownerUid packages=$packages for $localAddress:$localPort -> $remoteAddress:$remotePort"
            )
        }

        return isAllowed
    }

    private fun broadcastStart(action: String, configName: String) {
        publishWidgetRuntime(running = true, confirmed = true)
        Intent(action).also {
            it.`package` = BuildConfig.APPLICATION_ID
            it.putExtra("profile", configName)
            sendBroadcast(it)
        }
    }

    private fun broadcastStop() {
        Intent(STOP_VPN_SERVICE_ACTION_NAME).also {
            it.`package` = BuildConfig.APPLICATION_ID
            sendBroadcast(it)
        }
    }

    private fun broadcastStatus() {
        Intent(STATUS_VPN_SERVICE_ACTION_NAME).also {
            it.`package` = BuildConfig.APPLICATION_ID
            synchronized(runtimeLock) {
                val running = getIsRunning()
                it.putExtra("isRunning", running)
                it.putExtra("isBlocked", blockingState.value)
                it.putExtra("profile", activeProfileName)
                publishWidgetRuntime(running)
            }
            sendBroadcast(it)
        }
    }

    // Called with runtimeLock held, so the profile and mode describe the same runtime.
    private fun publishWidgetRuntime(running: Boolean, confirmed: Boolean = false) {
        val mode = activeMode
        val previous = widgetRuntimeState.value
        widgetRuntimeState.value = when {
            blockingState.value -> VpnWidgetRuntime.Blocked
            previous == VpnWidgetRuntime.Unknown && !confirmed -> previous
            running && mode != null -> VpnWidgetRuntime.Connected(mode, activeProfileName, activeProfileIsLiveRouting)
            mode != null -> VpnWidgetRuntime.Unknown
            // A status request neither finishes pending validation nor proves a root helper's state.
            previous == VpnWidgetRuntime.Starting || previous == VpnWidgetRuntime.Unobserved -> previous
            else -> VpnWidgetRuntime.Stopped
        }
    }

    private fun createNotification(name: String): Notification {
        val pendingActivity = PendingIntent.getActivity(
            applicationContext,
            OPEN_MAIN_ACTIVITY_ACTION_ID,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val pendingStop = PendingIntent.getService(
            applicationContext,
            STOP_VPN_SERVICE_ACTION_ID,
            Intent(applicationContext, TProxyService::class.java).also {
                it.action = STOP_VPN_SERVICE_ACTION_NAME
            },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat
            .Builder(applicationContext, createNotificationChannel())
            .setSmallIcon(R.drawable.baseline_vpn_lock)
            .setContentTitle(if (blockingState.value) getString(R.string.killSwitchBlocked) else name)
            .setContentText(if (blockingState.value) name else null)
            .setContentIntent(pendingActivity)
            .addAction(0, getString(R.string.vpnStop), pendingStop)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel(): String {
        val id = "yaxcVpnServiceNotification"
        val name = "yaxc VPN Service"
        val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_LOW)
        notificationManager.createNotificationChannel(channel)
        return id
    }


}
