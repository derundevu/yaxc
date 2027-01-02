package io.github.derundevu.yaxc.service

import android.content.Intent
import android.net.VpnService
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.database.Config as StoredConfig
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.database.Profile
import io.github.derundevu.yaxc.dto.XrayConfig
import io.github.derundevu.yaxc.helper.ConnectionFailure
import io.github.derundevu.yaxc.helper.ConnectionFailureState
import io.github.derundevu.yaxc.helper.AppDomainRule
import io.github.derundevu.yaxc.helper.LiveRoutingHelper
import io.github.derundevu.yaxc.helper.LiveRoutingPlan
import io.github.derundevu.yaxc.helper.ProxyGroup
import io.github.derundevu.yaxc.helper.ProxyGroupStrategy
import io.github.derundevu.yaxc.helper.SubscriptionHttpServer
import io.github.derundevu.yaxc.helper.SubscriptionRefreshHelper
import io.github.derundevu.yaxc.testing.RegressionApplication
import io.github.derundevu.yaxc.testing.RoomTestSupport
import java.io.File
import io.github.derundevu.yaxc.testing.VpnBuilderShadow
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowVpnService

@RunWith(RobolectricTestRunner::class)
@Config(application = RegressionApplication::class, sdk = [34], shadows = [VpnBuilderShadow::class])
@LooperMode(LooperMode.Mode.PAUSED)
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TProxyServiceLifecycleTest : RoomTestSupport() {
    private val scheduler = TestCoroutineScheduler()
    private lateinit var controller: ServiceController<TProxyService>
    private lateinit var service: TProxyService
    private lateinit var boundary: OwnedRuntime
    private lateinit var profile: Profile
    private var destroyed = false
    private var startId = 0

    @Before
    fun createService() {
        ConnectionFailureState.clear()
        settings.tun2socks = true
        settings.killSwitch = false
        profile = Profile(id = 42, name = "Synthetic local profile", config = profileConfig("first"))
        runBlocking { database.profileDao().insert(profile) }
        settings.selectedProfile = profile.id
        settings.xrayConfig().delete()
        controller = Robolectric.buildService(TProxyService::class.java).create()
        service = controller.get()
        boundary = OwnedRuntime()
        service.commandDispatcher = StandardTestDispatcher(scheduler)
        service.runtime = boundary
    }

    @After
    fun releaseService() {
        boundary.validationGate?.complete("")
        boundary.allowStop = true
        if (!destroyed) controller.destroy()
        scheduler.runCurrent()
        shadowOf(Looper.getMainLooper()).idle()
        boundary.close()
        settings.xrayConfig().delete()
        settings.tun2socksConfig().delete()
        ConnectionFailureState.clear()
    }

    @Test
    fun protectedMissingInitialSelectionStillEstablishesFailClosedInterface() {
        settings.killSwitch = true
        settings.selectedProfile = 0
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertBlocked(boundary.devices.single())
        assertEquals(0, boundary.validations)
        assertEquals(0, boundary.coreStarts)
        assertFalse(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun protectedSystemStartupRejectionRemainsForegroundWithOwnedInterface() {
        settings.killSwitch = true
        boundary.diagnostic = "System start validation rejection"
        service.onStartCommand(null, 0, ++startId)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertBlocked(boundary.devices.single())
        assertFalse(shadowOf(service).isStoppedBySelf)
        assertFalse(shadowOf(service).isForegroundStopped)
        assertEquals(0, boundary.coreStarts)
    }

    @Test
    fun protectedSuccessfulRestartAndSocksChangesReusePlatformInterface() {
        startProtected()
        val device = boundary.devices.single()
        boundary.onCoreStop = {
            device.assertTraffic("same descriptor owned while stopping core")
            assertFalse(boundary.workerRunning)
        }
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.coreStarts == 2 && boundary.workerRunning && !TProxyService.isBlocking.value }
        settings.socksPort = "19081"
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.coreStarts == 3 && boundary.workerRunning && !TProxyService.isBlocking.value }
        assertSame(device, boundary.devices.single())
        assertEquals(3, boundary.tunnelStarts)
        assertEquals(2, boundary.tunnelStops)
        assertTrue(settings.tun2socksConfig().readText().contains("port: 19081"))
    }

    @Test
    fun disablingBlockedProtectionReleasesInterfaceEvenWhenNextValidationRejects() {
        settings.killSwitch = true
        boundary.diagnostic = "Reject protected start"
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        val device = boundary.devices.single()
        assertBlocked(device)
        settings.killSwitch = false
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 2 && ConnectionFailureState.failure.value != null }
        device.assertClosed()
        assertFalse(TProxyService.isActive())
        assertFalse(TProxyService.isBlocking.value)
        assertEquals(1, boundary.devices.size)
        assertEquals(0, boundary.coreStarts)
    }

    @Test
    fun protectedValidationFailureOwnsInterfaceBeforeCoreAndExplicitStopReleasesIt() {
        settings.killSwitch = true
        boundary.diagnostic = "Synthetic validation rejection"
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        val device = boundary.devices.single()
        assertBlocked(device)
        assertEquals(0, boundary.coreStarts)
        assertEquals(0, boundary.tunnelStarts)
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { !TProxyService.isActive() }
        device.assertClosed()
        assertFalse(TProxyService.isBlocking.value)
        assertEquals(0, boundary.tunnelStops)
    }

    @Test
    fun protectedRestartFailureRetainsSameDescriptorAndConfigChangeRecoversIt() {
        startProtected()
        val device = boundary.devices.single()
        boundary.onCoreStart = {
            device.assertTraffic("descriptor retained before replacement core starts")
            assertTrue(TProxyService.isBlocking.value)
            assertFalse(boundary.workerRunning)
        }
        boundary.failCoreStart = true
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertBlocked(device)
        assertEquals(1, boundary.devices.size)
        boundary.failCoreStart = false
        updateProfileConfig("recover-protected-runtime")
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.workerRunning && !TProxyService.isBlocking.value }
        assertEquals(1, boundary.devices.size)
        assertSame(device, boundary.devices.single())
        assertTrue(boundary.coreRunning)
        assertNull(ConnectionFailureState.failure.value)
        device.assertTraffic("recovered forwarding retains interface")
    }

    @Test
    fun protectedFailedInterfaceReplacementRetainsOldDescriptorUntilSuccessfulEstablish() {
        startProtected()
        val old = boundary.devices.single()
        settings.tunMtu += 100
        boundary.denyEstablish = true
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertBlocked(old)
        assertEquals(1, boundary.devices.size)
        assertEquals(1, boundary.coreStarts)
        boundary.denyEstablish = false
        boundary.onEstablish = {
            old.assertTraffic("old interface survives until successful establish")
            assertFalse(boundary.workerRunning)
        }
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.workerRunning && !TProxyService.isBlocking.value }
        old.assertClosed()
        assertEquals(2, boundary.devices.size)
        boundary.devices.last().assertTraffic("new interface forwarding")
    }

    @Test
    fun protectedHealthyValidationRejectionLeavesActualForwardingUnchanged() {
        startProtected()
        val device = boundary.devices.single()
        boundary.diagnostic = "Reject candidate without stopping live core"
        updateProfileConfig("invalid-new-candidate")
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertFalse(TProxyService.isBlocking.value)
        assertTrue(boundary.workerRunning)
        assertTrue(boundary.coreRunning)
        assertEquals(0, boundary.coreStops)
        assertEquals(0, boundary.tunnelStops)
        device.assertTraffic("healthy runtime survives rejected validation")
    }

    @Test
    fun widgetRuntimeKeepsTheAppliedProfileWhenTheSelectedReplacementFails() {
        startProtected()
        val applied = VpnWidgetRuntime.Connected(RuntimeOptions.Mode.TUN, profile.name, liveRouting = false)
        assertEquals(applied, TProxyService.widgetRuntime.value)

        val replacement = profile.copy(id = 43, name = "Selected replacement", config = profileConfig("replacement"))
        runBlocking { database.profileDao().insert(replacement) }
        settings.selectedProfile = replacement.id
        boundary.diagnostic = "Reject the replacement"
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertEquals(applied, TProxyService.widgetRuntime.value)

        boundary.coreRunning = false
        scheduler.advanceTimeBy(5_000)
        scheduler.runCurrent()
        assertEquals(VpnWidgetRuntime.Blocked, TProxyService.widgetRuntime.value)

        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { TProxyService.widgetRuntime.value == VpnWidgetRuntime.Stopped }
    }

    @Test
    fun protectedStandaloneCoreDeathBlocksWithoutAnyUiCommandAndCanReconnect() {
        startProtected()
        val device = boundary.devices.single()
        boundary.coreRunning = false
        scheduler.advanceTimeBy(5_000)
        scheduler.runCurrent()
        assertBlocked(device)
        assertNotNull(ConnectionFailureState.failure.value)
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.workerRunning && !TProxyService.isBlocking.value }
        assertSame(device, boundary.devices.single())
        device.assertTraffic("explicit START recovers blocked ownership")
    }

    @Test
    fun protectedStandaloneWorkerDeathBlocksAndExplicitStopCancelsMonitor() {
        startProtected()
        val device = boundary.devices.single()
        boundary.workerRunning = false
        scheduler.advanceTimeBy(5_000)
        scheduler.runCurrent()
        assertBlocked(device)
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { !TProxyService.isActive() }
        device.assertClosed()
        val stops = boundary.coreStops
        scheduler.advanceTimeBy(10_000)
        scheduler.runCurrent()
        assertEquals(stops, boundary.coreStops)
        assertFalse(TProxyService.isBlocking.value)
    }

    @Test
    fun protectedMonitorBacksOffWhileScreenOffAndChecksImmediatelyOnScreenOn() {
        val powerManager = app.getSystemService(PowerManager::class.java)
        startProtected()
        val device = boundary.devices.single()

        shadowOf(powerManager).setIsInteractive(false)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        scheduler.runCurrent()

        boundary.coreRunning = false
        scheduler.advanceTimeBy(10_000)
        scheduler.runCurrent()
        assertFalse("Screen-off backoff should suppress 5s polling", TProxyService.isBlocking.value)

        // Turning screen on checks liveness immediately instead of waiting for the full 30s background interval.
        shadowOf(powerManager).setIsInteractive(true)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        shadowOf(Looper.getMainLooper()).idle()
        scheduler.runCurrent()
        assertBlocked(device)
    }

    @Test
    fun protectedBlockedSelectionDisappearanceRetainsDescriptorAndLaterSelectionRecovers() {
        settings.killSwitch = true
        boundary.allowStart = false
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        val device = boundary.devices.single()
        assertBlocked(device)
        settings.selectedProfile = 0
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value?.diagnostic == app.getString(R.string.connectionMissingProfile) }
        assertBlocked(device)
        settings.selectedProfile = profile.id
        boundary.allowStart = true
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.workerRunning && !TProxyService.isBlocking.value }
        assertSame(device, boundary.devices.single())
    }

    @Test
    fun protectedStopDuringUninterruptibleValidationCannotPublishStaleStartOrFailure() {
        settings.killSwitch = true
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 1 }
        val first = boundary.devices.single()
        assertBlocked(first)
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        scheduler.runCurrent()
        first.assertClosed()
        assertFalse(TProxyService.isActive())
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        boundary.validationGate = null
        gate.complete("stale validation failure")
        pumpUntil {
            boundary.workerRunning && !TProxyService.isBlocking.value &&
                broadcasts().count { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME } == 1
        }
        assertEquals(2, boundary.devices.size)
        assertEquals(1, boundary.coreStarts)
        assertNull(ConnectionFailureState.failure.value)
        assertEquals(1, broadcasts().count { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME })
    }

    @Test
    fun protectedStopDuringNativeStartNeverPublishesCompletedConnection() {
        settings.killSwitch = true
        boundary.onTunnelStart = { command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME) }
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { shadowOf(service).isStoppedBySelf }
        boundary.devices.single().assertClosed()
        assertFalse(TProxyService.isActive())
        assertFalse(TProxyService.isBlocking.value)
        assertFalse(boundary.workerRunning)
        assertFalse(boundary.coreRunning)
        assertFalse(broadcasts().any { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME })
    }

    @Test
    fun disablingProtectionWhileBlockedUsesNewPolicyAndClosesTunOnFailedRecovery() {
        settings.killSwitch = true
        boundary.allowStart = false
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        val device = boundary.devices.single()
        assertBlocked(device)
        settings.killSwitch = false
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.coreStarts == 2 && ConnectionFailureState.failure.value != null }
        device.assertClosed()
        assertFalse(TProxyService.isBlocking.value)
        assertFalse(boundary.coreRunning)
    }

    @Test
    fun protectedStopRefusalPreservesWorkerAndDescriptorOwnershipUntilExplicitRetry() {
        startProtected()
        val device = boundary.devices.single()
        boundary.allowStop = false
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertTrue(boundary.workerRunning)
        assertTrue(boundary.coreRunning)
        assertFalse(TProxyService.isBlocking.value)
        assertEquals(1, boundary.tunnelStops)
        assertEquals(1, boundary.coreStarts)
        device.assertTraffic("unjoined worker still owns descriptor")
        boundary.allowStop = true
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { !TProxyService.isActive() }
        device.assertClosed()
    }

    @Test
    fun protectedRevokeReleasesRetainedInterface() {
        settings.killSwitch = true
        boundary.diagnostic = "Retain before revoke"
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        val device = boundary.devices.single()
        assertBlocked(device)
        service.onRevoke()
        pumpUntil { !TProxyService.isActive() }
        device.assertClosed()
        assertFalse(TProxyService.isBlocking.value)
    }

    @Test
    fun protectedDestroyReleasesRetainedInterfaceAndPreservesDiagnostic() {
        settings.killSwitch = true
        boundary.diagnostic = "Retain before destroy"
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        val device = boundary.devices.single()
        val failure = ConnectionFailureState.failure.value
        controller.destroy()
        destroyed = true
        device.assertClosed()
        assertFalse(TProxyService.isActive())
        assertFalse(TProxyService.isBlocking.value)
        assertSame(failure, ConnectionFailureState.failure.value)
    }

    @Test
    fun idleStatusBroadcastDoesNotStartVpnAndStopsIdleService() {
        command(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        pumpUntil { shadowOf(service).isStoppedBySelf }
        assertTrue(boundary.devices.isEmpty())
        assertEquals(0, boundary.validations)
        assertEquals(0, boundary.coreStarts)
        assertFalse(broadcasts().single().getBooleanExtra("isRunning", true))
    }

    @Test
    fun androidAlwaysOnAndStickyNullStartUseSavedProfileInTunMode() {
        command(VpnService.SERVICE_INTERFACE)
        pumpUntil { boundary.workerRunning }
        val device = boundary.devices.single()
        service.onStartCommand(null, 0, ++startId)
        scheduler.runCurrent()
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.devices.size)
        device.assertTraffic("system start owns selected VPN")
    }

    @Test
    fun androidAlwaysOnRejectsCoreOnlySettingsInsteadOfStartingUnprotectedCore() {
        settings.tun2socks = false
        command(VpnService.SERVICE_INTERFACE)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertEquals(0, boundary.coreStarts)
        assertEquals(0, boundary.validations)
        assertTrue(boundary.devices.isEmpty())
        assertFalse(TProxyService.isActive())
        assertFalse(settings.tun2socks)
    }

    @Test
    fun killSwitchOffDoesNotInstallBackgroundFailureMonitor() {
        startAndAwait()
        boundary.coreRunning = false
        scheduler.advanceTimeBy(5_000)
        scheduler.runCurrent()
        assertFalse(TProxyService.isBlocking.value)
        assertTrue(boundary.workerRunning)
        assertEquals(0, boundary.tunnelStops)
        assertNull(ConnectionFailureState.failure.value)
    }

    private fun startProtected() {
        settings.killSwitch = true
        startAndAwait()
    }

    private fun assertBlocked(device: Device) {
        assertTrue(TProxyService.isActive())
        assertTrue(TProxyService.isBlocking.value)
        assertFalse(boundary.coreRunning)
        assertFalse(boundary.workerRunning)
        // Pipe transport proves the descriptor remains open, not that a worker forwards it.
        device.assertTraffic("retained protective descriptor")
        assertTrue(lastStatus())
        assertTrue(broadcasts().last { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME }
            .getBooleanExtra("isBlocked", false))
    }

    @Test
    fun persistedCaptureOffAndHotPreferenceChangesNeverReplaceForwardingRuntime() {
        settings.connectionAnalyticsEnabled = false
        startAndAwait()
        val device = boundary.devices.single()
        val config = settings.xrayConfig().readBytes()
        settings.connectionAnalyticsEnabled = true
        shadowOf(Looper.getMainLooper()).idle()
        scheduler.runCurrent()
        settings.connectionAnalyticsEnabled = false
        shadowOf(Looper.getMainLooper()).idle()
        scheduler.runCurrent()
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        assertArrayEquals(config, settings.xrayConfig().readBytes())
        device.assertTraffic("capture preference never restarts forwarding")
        assertFalse(settings.connectionAnalyticsEnabled)
    }

    @Test
    fun blockedStartThenStopCannotPublishLateValidationOrResurrectRuntime() {
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        settings.xrayConfig().writeText("previous config remains untouched")
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 1 }
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        scheduler.runCurrent()
        assertFalse(TProxyService.isActive())
        assertFalse(boundary.coreRunning)

        gate.complete("late rejected validation")
        pumpUntil { shadowOf(service).isStoppedBySelf }
        assertFalse(TProxyService.isActive())
        assertEquals(0, boundary.coreStarts)
        assertEquals(0, boundary.tunnelStarts)
        assertTrue(boundary.devices.isEmpty())
        assertNull(ConnectionFailureState.failure.value)
        assertEquals("previous config remains untouched", settings.xrayConfig().readText())
        assertFalse(broadcasts().any { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME })
        assertFalse(lastStatus())
        assertTrue(shadowOf(service).isForegroundStopped)
    }

    @Test
    fun unchangedReloadAcknowledgesStatusWithoutReplacingOwnedRuntimeOrRewritingConfig() {
        startAndAwait()
        val device = boundary.devices.single()
        val stored = settings.xrayConfig().readBytes()
        assertTrue(settings.xrayConfig().setLastModified(1_600_000_000_000L))
        val timestamp = settings.xrayConfig().lastModified()
        val before = broadcasts().size
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(before).any { it.action in reloadAcknowledgements } }

        val acknowledged = broadcasts().drop(before)
        assertEquals(listOf(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME), acknowledged.map { it.action })
        assertTrue(acknowledged.single().getBooleanExtra("isRunning", false))
        assertEquals(profile.name, acknowledged.single().getStringExtra("profile"))
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("unchanged established tunnel")
        assertArrayEquals(stored, settings.xrayConfig().readBytes())
        assertEquals(timestamp, settings.xrayConfig().lastModified())
        assertEquals("19080", settings.socksPort)
        assertEquals(19080, JSONObject(boundary.appliedConfig!!).getJSONArray("inbounds").getJSONObject(0).getInt("port"))
        assertTrue(settings.tun2socksConfig().readText().contains("port: 19080"))
    }

    @Test
    fun renamedProfileAndUnselectedProfileMutationKeepTheSameRunningSession() {
        startAndAwait()
        val device = boundary.devices.single()
        val stored = settings.xrayConfig().readBytes()
        assertTrue(settings.xrayConfig().setLastModified(1_600_000_000_000L))
        val timestamp = settings.xrayConfig().lastModified()
        profile.name = "Renamed without reconnecting"
        runBlocking { database.profileDao().update(profile) }
        assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        assertEquals(profile.name, broadcasts().last().getStringExtra("profile"))

        val other = Profile(id = 43, name = "Unselected", config = profileConfig("unselected"))
        runBlocking {
            database.profileDao().insert(other)
            database.profileDao().update(other.copy(name = "Refreshed unselected", config = profileConfig("refreshed")))
        }
        assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        assertEquals(profile.name, broadcasts().last().getStringExtra("profile"))
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("metadata and unselected profile do not reconnect")
        assertArrayEquals(stored, settings.xrayConfig().readBytes())
        assertEquals(timestamp, settings.xrayConfig().lastModified())
    }

    @Test
    fun activeAndGlobalConfigChangesReloadCoreExactlyOnceAndKeepTheTunnel() {
        startAndAwait()
        val device = boundary.devices.single()
        updateProfileConfig("active-change")
        assertReloadAcknowledgement(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        assertEquals("active-change", JSONObject(boundary.appliedConfig!!).getString("regressionMarker"))
        assertEquals(2, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        assertEquals(2, boundary.coreStarts)

        runBlocking {
            val global = database.configDao().get()!!
            database.configDao().update(global.copy(dns = """{"queryStrategy":"UseIPv4"}""", dnsMode = StoredConfig.Mode.Replace))
        }
        assertReloadAcknowledgement(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        assertEquals("UseIPv4", JSONObject(boundary.appliedConfig!!).getJSONObject("dns").getString("queryStrategy"))
        assertEquals(3, boundary.coreStarts)
        assertEquals(2, boundary.coreStops)
        assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        assertEquals(3, boundary.coreStarts)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("core reload keeps tunnel ownership")
        assertEquals(boundary.appliedConfig, settings.xrayConfig().readText())
    }

    @Test
    fun ordinaryProfileStartsWithMissingLiveMemberAndKeepsItsOwnRoutesOnReload() {
        val missing = ProxyGroup(id = "missing", name = "Removed subscription member", profileIds = listOf(999))
        val plan = LiveRoutingHelper.encode(LiveRoutingPlan(
            groups = listOf(missing),
            rules = listOf(AppDomainRule(id = "block", domains = listOf("full:fixture.invalid"), target = "block")),
        ))
        settings.liveRoutingPlan = plan
        settings.pingAddress = "not-an-http-url"
        startAndAwait()
        val device = boundary.devices.single()
        assertNull(ConnectionFailureState.failure.value)
        assertEquals("first", JSONObject(boundary.appliedConfig!!).getString("regressionMarker"))

        updateProfileConfig("ordinary-after-refresh")
        assertReloadAcknowledgement(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        assertEquals("ordinary-after-refresh", JSONObject(boundary.appliedConfig!!).getString("regressionMarker"))
        assertEquals(plan, settings.liveRoutingPlan)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("missing Live Routing member does not block ordinary reload")
        assertNull(ConnectionFailureState.failure.value)
    }

    @Test
    fun savedLiveRulesAndBrokenPlanCannotChangeOrdinarySessionThroughLiveApply() {
        startAndAwait()
        val device = boundary.devices.single()
        val applied = settings.xrayConfig().readBytes()
        val originalMtu = settings.tunMtu
        val group = ProxyGroup(id = "dormant", profileIds = listOf(profile.id), checkAvailability = true)
        val plans = listOf(
            LiveRoutingHelper.encode(LiveRoutingPlan(
                groups = listOf(group),
                rules = listOf(AppDomainRule(id = "block", domains = listOf("full:fixture.invalid"), target = "block")),
            )),
            """{"groups":[{"id":"missing","profileIds":[999]}]}""",
            "not valid JSON",
        )
        settings.tunMtu = 1500
        plans.forEach { plan ->
            settings.liveRoutingPlan = plan
            val before = broadcasts().size
            command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
            pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME } }
            assertNull(ConnectionFailureState.failure.value)
            assertArrayEquals(applied, settings.xrayConfig().readBytes())
            assertEquals(plan, settings.liveRoutingPlan)
        }
        settings.tunMtu = originalMtu
        assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("dormant Live Routing never replaces ordinary routes")
    }

    @Test
    fun missingLiveMemberRejectsIndependentStartButAllowsOrdinaryProfileWithoutEditingThePlan() {
        val plan = LiveRoutingHelper.encode(LiveRoutingPlan(
            groups = listOf(ProxyGroup(id = "missing", profileIds = listOf(profile.id, 999))),
        ))
        settings.liveRoutingPlan = plan
        settings.selectedProfile = LiveRoutingHelper.CONNECTION_PROFILE_ID
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null && shadowOf(service).isStoppedBySelf }
        assertTrue(ConnectionFailureState.failure.value!!.diagnostic.contains("missing profile 999"))
        assertEquals(0, boundary.validations)
        assertEquals(0, boundary.coreStarts)
        assertEquals(0, boundary.tunnelStarts)
        assertFalse(TProxyService.isActive())

        settings.selectedProfile = profile.id
        startAndAwait()
        assertNull(ConnectionFailureState.failure.value)
        assertEquals(plan, settings.liveRoutingPlan)
        boundary.devices.single().assertTraffic("ordinary connection recovers without changing missing membership")
    }

    @Test
    fun liveRuleUpdatesAndRejectionPreserveCoreTunnelAndLastAppliedConfig() {
        val plan = selectIndependentRouting()
        startAndAwait()
        val device = boundary.devices.single()
        settings.liveRoutingPlan = LiveRoutingHelper.encode(plan.copy(rules = listOf(
            AppDomainRule(id = "test-rule", domains = listOf("full:fixture.invalid"), target = "block"),
        )))
        val before = broadcasts().size
        command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
        val applied = settings.xrayConfig().readBytes()
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("live rules preserve session")

        boundary.routingDiagnostic = "Controlled native route rejection"
        settings.liveRoutingPlan = LiveRoutingHelper.encode(plan.copy(rules = listOf(
            AppDomainRule(id = "test-rule", domains = listOf("full:fixture.invalid"), target = "direct"),
        )))
        val rejectedBefore = broadcasts().size
        command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(rejectedBefore).any { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME } }
        assertNotNull(ConnectionFailureState.failure.value)
        assertArrayEquals(applied, settings.xrayConfig().readBytes())
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(0, boundary.tunnelStops)
        device.assertTraffic("rejected live rules preserve session")
    }

    @Test
    fun availabilityTogglePriorityAndConfiguredProbeUrlHotApplyWithoutReplacingEstablishedTunnel() {
        runBlocking { database.profileDao().insert(Profile(id = 43, name = "Backup", config = profileConfig("backup"))) }
        val original = ProxyGroup(id = "health", name = "Controlled health", profileIds = listOf(42, 43), selectedProfileId = 42)
        fun saveGroup(group: ProxyGroup) {
            settings.liveRoutingPlan = LiveRoutingHelper.encode(LiveRoutingPlan(
                groups = listOf(group),
                rules = listOf(AppDomainRule(id = "explicit-group", domains = listOf("full:health.test"), target = group.id)),
            ))
        }
        fun apply() {
            val before = broadcasts().size
            command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
            pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
            assertNull(ConnectionFailureState.failure.value)
        }
        saveGroup(original)
        settings.selectedProfile = LiveRoutingHelper.CONNECTION_PROFILE_ID
        settings.pingAddress = "http://127.0.0.1:18881/first"
        startAndAwait()
        val device = boundary.devices.single()
        assertFalse(JSONObject(boundary.appliedConfig!!).has("_yaxcLiveHealth"))

        val enabled = original.copy(checkAvailability = true)
        saveGroup(enabled)
        apply()
        val first = JSONObject(boundary.appliedConfig!!)
        val metadata = first.getJSONObject("_yaxcLiveHealth")
        assertEquals(settings.pingAddress, metadata.getString("url"))
        val group = metadata.getJSONArray("groups").getJSONObject(0)
        val balancer = first.getJSONObject("routing").getJSONArray("balancers").getJSONObject(0)
        assertEquals(group.getString("balancerTag"), first.getJSONObject("routing").getJSONArray("rules").getJSONObject(0).getString("balancerTag"))
        assertEquals(listOf(group.getString("blockTag")), (0 until balancer.getJSONArray("selector").length())
            .map { balancer.getJSONArray("selector").getString(it) })
        assertFalse(balancer.has("fallbackTag"))
        val members = group.getJSONArray("members")
        assertEquals(listOf(42L, 43L), (0 until members.length()).map { members.getJSONObject(it).getLong("profileId") })
        assertEquals(LiveRoutingHelper.profileFingerprint(profile.config), members.getJSONObject(0).getString("fingerprint"))
        device.assertTraffic("enabling checks retains established traffic while new routes start blocked")

        settings.pingAddress = "https://probe.invalid/new?test=hot"
        saveGroup(enabled.copy(selectedProfileId = 43))
        apply()
        val updated = JSONObject(boundary.appliedConfig!!)
        val updatedHealth = updated.getJSONObject("_yaxcLiveHealth")
        assertEquals(settings.pingAddress, updatedHealth.getString("url"))
        val updatedMembers = updatedHealth.getJSONArray("groups").getJSONObject(0).getJSONArray("members")
        assertEquals(listOf(43L, 42L), (0 until updatedMembers.length()).map { updatedMembers.getJSONObject(it).getLong("profileId") })
        assertEquals(first.getJSONArray("outbounds").toString(), updated.getJSONArray("outbounds").toString())
        device.assertTraffic("probe endpoint and preferred member update remain routing-only")

        val lastApplied = settings.xrayConfig().readBytes()
        settings.pingAddress = "not-an-http-url"
        val rejectedBefore = broadcasts().size
        command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(rejectedBefore).any { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME } }
        assertNotNull(ConnectionFailureState.failure.value)
        assertArrayEquals(lastApplied, settings.xrayConfig().readBytes())
        assertEquals(updated.toString(), boundary.appliedConfig)
        device.assertTraffic("invalid health endpoint cannot replace running routes")

        saveGroup(original.copy(selectedProfileId = 43))
        apply()
        val disabled = JSONObject(boundary.appliedConfig!!)
        assertFalse(disabled.has("_yaxcLiveHealth"))
        assertFalse(disabled.getJSONObject("routing").has("balancers"))
        assertTrue(disabled.getJSONObject("routing").getJSONArray("rules").getJSONObject(0)
            .getString("outboundTag").contains("profile.43."))
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("opting out restores legacy selection without reconnect")
    }

    @Test
    fun healthSettingsChangedDuringValidationCommitOnlyLatestCoherentMetadata() {
        val group = ProxyGroup(id = "health", name = "Health", profileIds = listOf(profile.id), checkAvailability = true)
        settings.liveRoutingPlan = LiveRoutingHelper.encode(LiveRoutingPlan(groups = listOf(group)))
        settings.selectedProfile = LiveRoutingHelper.CONNECTION_PROFILE_ID
        settings.pingAddress = "http://127.0.0.1:18881/start"
        settings.liveRoutingHealthIntervalSeconds = 5
        startAndAwait()
        val device = boundary.devices.single()
        val initialValidations = boundary.validations
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        settings.pingAddress = "http://127.0.0.1:18881/stale"
        settings.liveRoutingHealthIntervalSeconds = 15
        val beforeApply = broadcasts().size
        command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == initialValidations + 1 }
        settings.pingAddress = "http://127.0.0.1:18881/latest"
        settings.liveRoutingHealthIntervalSeconds = 8
        gate.complete("")
        pumpUntil { broadcasts().drop(beforeApply).any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
        assertEquals(settings.pingAddress, JSONObject(boundary.appliedConfig!!).getJSONObject("_yaxcLiveHealth")
            .getString("url"))
        assertEquals(8, JSONObject(boundary.appliedConfig!!).getJSONObject("_yaxcLiveHealth")
            .getInt("intervalSeconds"))
        assertEquals(initialValidations + 2, boundary.validations)
        assertEquals(boundary.appliedConfig, settings.xrayConfig().readText())
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("stale probe URL validation cannot replace the latest saved endpoint")
    }

    @Test
    fun explicitLiveApplyNeverReconnectsForUnappliedPlatformSettings() {
        selectIndependentRouting()
        startAndAwait()
        val device = boundary.devices.single()
        val applied = settings.xrayConfig().readBytes()
        settings.tunMtu = 1500
        val before = broadcasts().size
        command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME } }
        assertNotNull(ConnectionFailureState.failure.value)
        assertArrayEquals(applied, settings.xrayConfig().readBytes())
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("explicit live apply refuses reconnect")
    }

    @Test
    fun missingDefaultProfileRejectsLiveApplyWithoutStoppingTheAppliedSession() {
        startAndAwait()
        val device = boundary.devices.single()
        val applied = settings.xrayConfig().readBytes()
        settings.selectedProfile = 0L
        val before = broadcasts().size
        command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME } }
        assertNotNull(ConnectionFailureState.failure.value)
        assertTrue(TProxyService.isActive())
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        assertArrayEquals(applied, settings.xrayConfig().readBytes())
        device.assertTraffic("missing selection cannot tear down live apply")
    }

    @Test
    fun independentRoutingStartsFromSentinelWithGlobalSettingsAndNoSelectedRoomProfile() {
        selectIndependentRouting()
        runBlocking {
            database.configDao().insert(StoredConfig(
                dns = """{"queryStrategy":"UseIPv4","hosts":{"global.test":"192.0.2.9"}}""",
                dnsMode = StoredConfig.Mode.Replace,
                routing = """{"domainStrategy":"IPOnDemand","rules":[
                    {"domain":["full:core.proxy.test"],"outboundTag":"proxy"},
                    {"domain":["full:core.direct.test"],"outboundTag":"direct"},
                    {"domain":["full:core.block.test"],"outboundTag":"block"}
                ]}""",
                routingMode = StoredConfig.Mode.Merge,
            ))
        }
        startAndAwait()
        val root = JSONObject(boundary.appliedConfig!!)
        assertEquals(LiveRoutingHelper.CONNECTION_PROFILE_ID, settings.selectedProfile)
        assertNull(runBlocking { database.profileDao().indexOf(settings.selectedProfile) })
        assertFalse(root.has("regressionMarker"))
        assertFalse(root.has("policy"))
        assertEquals("UseIPv4", root.getJSONObject("dns").getString("queryStrategy"))
        assertEquals("192.0.2.9", root.getJSONObject("dns").getJSONObject("hosts").getString("global.test"))
        assertFalse(root.getJSONObject("dns").getJSONObject("hosts").has("member.test"))
        val inbound = root.getJSONArray("inbounds").getJSONObject(0)
        assertEquals("socks", inbound.getString("protocol"))
        assertEquals(19080, inbound.getInt("port"))
        assertEquals("IPOnDemand", root.getJSONObject("routing").getString("domainStrategy"))
        val outbounds = root.getJSONArray("outbounds")
        assertEquals(6, outbounds.length())
        val firstMember = (0 until outbounds.length()).map { outbounds.getJSONObject(it) }
            .filter { it.getString("tag").contains("profile.42.") }
        assertEquals(2, firstMember.size)
        assertEquals(firstMember[1].getString("tag"),
            firstMember[0].getJSONObject("streamSettings").getJSONObject("sockopt").getString("dialerProxy"))
        val rules = root.getJSONObject("routing").getJSONArray("rules")
        val nativeRules = (0 until rules.length()).map { rules.getJSONObject(it) }
        val defaultTarget = nativeRules.last().getString("outboundTag")
        assertTrue(defaultTarget.contains("profile.42."))
        assertEquals(defaultTarget, nativeRules.first().getString("outboundTag"))
        assertEquals(defaultTarget, nativeRules.single {
            it.optJSONArray("domain")?.optString(0) == "full:core.proxy.test"
        }.getString("outboundTag"))
        assertEquals(defaultTarget, nativeRules.single { it.optString("port") == "53" }.getString("outboundTag"))
        assertEquals("direct", nativeRules.single {
            it.optJSONArray("domain")?.optString(0) == "full:core.direct.test"
        }.getString("outboundTag"))
        assertEquals("block", nativeRules.single {
            it.optJSONArray("domain")?.optString(0) == "full:core.block.test"
        }.getString("outboundTag"))
        assertEquals(app.getString(R.string.liveRouting),
            broadcasts().last { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME }.getStringExtra("profile"))
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.tunnelStarts)
        boundary.devices.single().assertTraffic("independent connection owns its tunnel")
    }

    @Test
    fun independentDefaultAndStrategyChangesHotApplyWithoutChangingGlobalRuntimeOrSessions() {
        val plan = selectIndependentRouting()
        startAndAwait()
        val device = boundary.devices.single()
        val original = JSONObject(boundary.appliedConfig!!)
        val defaults = listOf(
            plan.copy(defaultGroupId = "balanced"),
            plan.copy(defaultGroupId = "balanced", groups = plan.groups.map {
                if (it.id == "balanced") it.copy(strategy = ProxyGroupStrategy.Random) else it
            }),
        )
        defaults.forEachIndexed { index, update ->
            settings.liveRoutingPlan = LiveRoutingHelper.encode(update)
            val before = broadcasts().size
            command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
            pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
            val root = JSONObject(boundary.appliedConfig!!)
            listOf("inbounds", "dns", "outbounds").forEach { key ->
                assertEquals(original.get(key).toString(), root.get(key).toString())
            }
            val routing = root.getJSONObject("routing")
            val rules = routing.getJSONArray("rules")
            val target = routing.getJSONArray("balancers").getJSONObject(0)
            assertEquals(if (index == 0) "roundrobin" else "random", target.getJSONObject("strategy").getString("type"))
            val balancer = target.getString("tag")
            listOf(rules.getJSONObject(0), rules.getJSONObject(rules.length() - 1)).forEach {
                assertEquals(balancer, it.getString("balancerTag"))
                assertFalse(it.has("outboundTag"))
            }
            val dnsRule = (0 until rules.length()).map { rules.getJSONObject(it) }.single { it.optString("port") == "53" }
            assertEquals(balancer, dnsRule.getString("balancerTag"))
            assertFalse(dnsRule.has("outboundTag"))
            assertNull(ConnectionFailureState.failure.value)
            assertEquals(1, boundary.coreStarts)
            assertEquals(0, boundary.coreStops)
            assertEquals(1, boundary.tunnelStarts)
            assertEquals(0, boundary.tunnelStops)
            assertSame(device, boundary.devices.single())
            assertEquals(boundary.appliedConfig, settings.xrayConfig().readText())
            device.assertTraffic("default group and strategy change retain session $index")
        }
    }

    @Test
    fun independentLiveApplyRejectsStaleDefaultMissingGroupAndMissingMemberWithoutDirectFallback() {
        val plan = selectIndependentRouting()
        startAndAwait()
        val device = boundary.devices.single()
        val applied = settings.xrayConfig().readBytes()
        val invalidPlans = listOf(
            JSONObject(LiveRoutingHelper.encode(plan)).put("defaultGroupId", "deleted").toString(),
            "{}",
            LiveRoutingHelper.encode(plan.copy(groups = plan.groups.map {
                if (it.id == "first") it.copy(profileIds = listOf(999L)) else it
            })),
        )
        invalidPlans.forEach { raw ->
            settings.liveRoutingPlan = raw
            val before = broadcasts().size
            command(TProxyService.APPLY_ROUTING_SERVICE_ACTION_NAME)
            pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME } }
            assertNotNull(ConnectionFailureState.failure.value)
            assertTrue(TProxyService.isActive())
            assertArrayEquals(applied, settings.xrayConfig().readBytes())
            assertEquals(1, boundary.coreStarts)
            assertEquals(0, boundary.coreStops)
            assertEquals(0, boundary.tunnelStops)
            assertSame(device, boundary.devices.single())
            device.assertTraffic("invalid independent plan retains last committed routes")
        }
    }

    @Test
    fun independentStartWithoutGroupsRejectsBeforeValidationOrRuntimeAcquisition() {
        settings.selectedProfile = LiveRoutingHelper.CONNECTION_PROFILE_ID
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null && shadowOf(service).isStoppedBySelf }
        assertTrue(ConnectionFailureState.failure.value!!.diagnostic.contains("default proxy group"))
        assertEquals(0, boundary.validations)
        assertEquals(0, boundary.coreStarts)
        assertEquals(0, boundary.tunnelStarts)
        assertTrue(boundary.devices.isEmpty())
        assertFalse(TProxyService.isActive())
    }

    @Test
    fun independentDefaultChangedDuringValidationPublishesOnlyTheLatestCoherentSnapshot() {
        val plan = selectIndependentRouting()
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 1 }
        settings.liveRoutingPlan = LiveRoutingHelper.encode(plan.copy(defaultGroupId = "balanced"))
        gate.complete("")
        pumpUntil { TProxyService.isActive() }
        val routing = JSONObject(boundary.appliedConfig!!).getJSONObject("routing")
        val rules = routing.getJSONArray("rules")
        assertEquals(routing.getJSONArray("balancers").getJSONObject(0).getString("tag"),
            rules.getJSONObject(rules.length() - 1).getString("balancerTag"))
        assertEquals(2, boundary.validations)
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.tunnelStarts)
        assertNull(ConnectionFailureState.failure.value)
    }

    @Test
    fun changedPlatformTunOptionValidatesBeforeReplacingTunnelAndAppliesExactlyOnce() {
        startAndAwait()
        val old = boundary.devices.single()
        val applied = settings.xrayConfig().readBytes()
        settings.tunMtu = 1500
        boundary.diagnostic = "reject changed TUN options"
        assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        assertNotNull(ConnectionFailureState.failure.value)
        assertSame(old, boundary.devices.single())
        assertEquals(1, boundary.coreStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(0, boundary.tunnelStops)
        old.assertTraffic("invalid platform option candidate preserves owner")
        assertArrayEquals(applied, settings.xrayConfig().readBytes())

        boundary.diagnostic = ""
        assertReloadAcknowledgement(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        old.assertClosed()
        assertEquals(2, boundary.devices.size)
        assertEquals(2, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertEquals(2, boundary.tunnelStarts)
        assertEquals(1, boundary.tunnelStops)
        assertTrue(settings.tun2socksConfig().readText().contains("mtu: 1500"))
        boundary.devices.last().assertTraffic("replacement honors changed TUN options")
        assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        assertEquals(2, boundary.coreStarts)
        assertEquals(2, boundary.devices.size)
    }

    @Test
    fun clearingSelectedProfileOnReloadStopsOwnedRuntimeInsteadOfKeepingStaleCore() {
        startAndAwait()
        settings.selectedProfile = 0L
        assertMissingSelectionStopsRuntime()
    }

    @Test
    fun deletingSelectedProfileOnReloadStopsOwnedRuntimeInsteadOfKeepingStaleCore() {
        startAndAwait()
        runBlocking { database.profileDao().delete(profile) }
        assertMissingSelectionStopsRuntime()
    }

    @Test
    fun preallocatedEphemeralSocksPortStaysStableAcrossConditionalComparisons() {
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        settings.socksPort = port.toString()
        startAndAwait()
        val applied = settings.xrayConfig().readBytes()
        repeat(3) {
            assertReloadAcknowledgement(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
            assertEquals(port.toString(), settings.socksPort)
            assertEquals(port, JSONObject(boundary.appliedConfig!!).getJSONArray("inbounds").getJSONObject(0).getInt("port"))
            assertTrue(settings.tun2socksConfig().readText().contains("port: $port"))
            assertArrayEquals(applied, settings.xrayConfig().readBytes())
        }
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.coreStops)
        assertEquals(0, boundary.tunnelStops)
    }

    @Test
    fun invalidReloadAndRestartKeepTheSameLiveTunnelAndAppliedConfig() {
        startAndAwait()
        val device = boundary.devices.single()
        val applied = boundary.appliedConfig
        val stored = settings.xrayConfig().readText()
        val starts = boundary.coreStarts
        updateProfileConfig("invalid-candidate")
        for (action in listOf(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME, TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)) {
            boundary.diagnostic = "synthetic invalid candidate"
            command(action)
            pumpUntil { ConnectionFailureState.failure.value != null }
            assertTrue(TProxyService.isActive())
            assertTrue(boundary.coreRunning)
            assertEquals(applied, boundary.appliedConfig)
            assertEquals(stored, settings.xrayConfig().readText())
            assertEquals(starts, boundary.coreStarts)
            assertEquals(0, boundary.tunnelStops)
            assertSame(device, boundary.devices.single())
            device.assertTraffic("candidate rejected: $action")
            assertTrue(lastStatus())
        }
    }

    @Test
    fun duplicateStartsDoNotAcquireAnotherDescriptorAndStopsAreIdempotent() {
        startAndAwait()
        repeat(4) { command(TProxyService.START_VPN_SERVICE_ACTION_NAME) }
        scheduler.runCurrent()
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(1, boundary.devices.size)
        boundary.devices.single().assertTraffic("still one tunnel")
        repeat(3) { command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME) }
        pumpUntil { !TProxyService.isActive() }
        scheduler.runCurrent()
        assertEquals(1, boundary.tunnelStops)
        assertEquals(1, boundary.coreStops)
        boundary.devices.single().assertClosed()
        assertFalse(boundary.coreRunning)
        assertFalse(lastStatus())
    }

    @Test
    fun queuedStopMustRunBeforeFollowingStartAcquiresANewTunnel() {
        startAndAwait()
        val first = boundary.devices.single()
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        // Ownership flips before the start broadcast is sent; the assertion below needs the broadcast.
        pumpUntil {
            boundary.devices.size == 2 && TProxyService.isActive() &&
                broadcasts().count { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME } >= 2
        }
        first.assertClosed()
        boundary.devices.last().assertTraffic("second lifecycle")
        assertEquals(2, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertEquals(1, boundary.tunnelStops)
        assertTrue(boundary.coreRunning)
        assertFalse("An older STOP must not stop the newer service start", shadowOf(service).isStoppedBySelf)
        assertFalse("An older STOP must not remove the newer foreground notification", shadowOf(service).isForegroundStopped)
        assertEquals(
            listOf(
                TProxyService.START_VPN_SERVICE_ACTION_NAME,
                TProxyService.STOP_VPN_SERVICE_ACTION_NAME,
                TProxyService.START_VPN_SERVICE_ACTION_NAME,
            ),
            broadcasts().map { it.action }.filter {
                it == TProxyService.START_VPN_SERVICE_ACTION_NAME || it == TProxyService.STOP_VPN_SERVICE_ACTION_NAME
            },
        )
    }

    @Test
    @Config(shadows = [VpnBuilderShadow::class, PendingStartServiceShadow::class])
    fun startRecordedByAndroidBeforeItsCallbackSurvivesOlderStopCompletion() {
        startAndAwait()
        val first = boundary.devices.single()
        val platform = shadowOf(service) as PendingStartServiceShadow
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        // AMS has accepted the next START, but its callback is still queued on the main thread.
        platform.requestedStartId = startId + 1
        pumpUntil { broadcasts().any { it.action == TProxyService.STOP_VPN_SERVICE_ACTION_NAME } }
        first.assertClosed()
        assertFalse(TProxyService.isActive())
        assertFalse(platform.isStoppedBySelf)
        assertFalse(platform.isForegroundStopped)

        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.devices.size == 2 && TProxyService.isActive() }
        boundary.devices.last().assertTraffic("AMS-queued start retained foreground ownership")
        assertFalse(platform.isStoppedBySelf)
        assertFalse(platform.isForegroundStopped)
    }

    @Test
    @Config(shadows = [VpnBuilderShadow::class, PendingStartServiceShadow::class])
    fun queuedStatusCompletesPendingStopWithoutLeavingAnIdleForegroundService() {
        startAndAwait()
        val platform = shadowOf(service) as PendingStartServiceShadow
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        platform.requestedStartId = startId + 1
        pumpUntil { broadcasts().any { it.action == TProxyService.STOP_VPN_SERVICE_ACTION_NAME } }
        assertFalse(platform.isStoppedBySelf)
        val before = broadcasts().size

        command(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        pumpUntil { platform.isStoppedBySelf }
        assertTrue(platform.isForegroundStopped)
        val status = broadcasts().drop(before).single { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME }
        assertFalse(status.getBooleanExtra("isRunning", true))
        assertFalse(boundary.coreRunning)
        assertEquals(1, boundary.coreStarts)
        boundary.devices.single().assertClosed()
    }

    @Test
    fun foregroundStartDoesNotWaitForAnOlderNativeStop() {
        service.commandDispatcher = Dispatchers.IO
        startAndAwait()
        val stoppingCore = CountDownLatch(1)
        val releaseCore = CountDownLatch(1)
        boundary.onCoreStop = {
            stoppingCore.countDown()
            check(releaseCore.await(15, TimeUnit.SECONDS)) { "Controlled native stop was not released" }
        }
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        assertTrue(stoppingCore.await(5, TimeUnit.SECONDS))
        val callbacks = Executors.newSingleThreadExecutor()
        val started = callbacks.submit { command(TProxyService.START_VPN_SERVICE_ACTION_NAME) }
        try {
            started.get(5, TimeUnit.SECONDS)
            assertEquals("Foreground acknowledgement must precede native teardown completion", 1L, releaseCore.count)
        } finally {
            releaseCore.countDown()
            started.get(5, TimeUnit.SECONDS)
            boundary.onCoreStop = null
            callbacks.shutdownNow()
        }
        pumpUntil { boundary.devices.size == 2 && TProxyService.isActive() }
        boundary.devices.last().assertTraffic("foreground start survived pending native stop")
        assertFalse(shadowOf(service).isStoppedBySelf)
        assertFalse(shadowOf(service).isForegroundStopped)
    }

    @Test
    fun newerRestartCancelsBlockedReloadWithoutPublishingItsFailure() {
        startAndAwait()
        val old = boundary.devices.single()
        updateProfileConfig("obsolete-blocked-candidate")
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 2 }
        profile.config = profileConfig("newest")
        runBlocking { database.profileDao().update(profile) }
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        boundary.validationGate = null
        gate.complete("obsolete error")
        pumpUntil { boundary.devices.size == 2 && TProxyService.isActive() }
        old.assertClosed()
        boundary.devices.last().assertTraffic("newest config")
        assertEquals("newest", JSONObject(boundary.appliedConfig!!).getString("regressionMarker"))
        assertNull(ConnectionFailureState.failure.value)
        assertFalse(broadcasts().any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME })
    }

    @Test
    fun nativeStartFailureJoinsWorkerClosesTunStopsCoreAndPublishesInactiveFailure() {
        boundary.allowStart = false
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null && shadowOf(service).isStoppedBySelf }
        assertFalse(TProxyService.isActive())
        assertFalse(boundary.coreRunning)
        assertFalse(boundary.workerRunning)
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(1, boundary.tunnelStops)
        boundary.devices.single().assertClosed()
        assertFalse(lastStatus())
        assertFalse(broadcasts().any { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME })
    }

    @Test
    fun stopArrivingDuringNativeStartCannotPublishACompletedStart() {
        boundary.onTunnelStart = { command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME) }
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { shadowOf(service).isStoppedBySelf }
        assertFalse(TProxyService.isActive())
        assertFalse(boundary.coreRunning)
        assertFalse(boundary.workerRunning)
        boundary.devices.single().assertClosed()
        assertEquals(1, boundary.tunnelStops)
        assertNull(ConnectionFailureState.failure.value)
        assertFalse(broadcasts().any { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME })
        assertFalse(lastStatus())
    }

    @Test
    fun failedEstablishReleasesCoreWithoutCallingNativeOrClaimingRunning() {
        boundary.denyEstablish = true
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertFalse(TProxyService.isActive())
        assertFalse(boundary.coreRunning)
        assertTrue(boundary.devices.isEmpty())
        assertEquals(0, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertEquals(1, boundary.coreStops)
        assertFalse(lastStatus())
    }

    @Test
    fun nativeStopRefusalKeepsLiveDescriptorCoreStatusAndNotificationUntilRetry() {
        startAndAwait()
        val device = boundary.devices.single()
        boundary.allowStop = false
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.tunnelStops == 1 }
        assertTrue(TProxyService.isActive())
        assertTrue(boundary.coreRunning)
        assertTrue(boundary.workerRunning)
        device.assertTraffic("worker still owns fd")
        assertEquals(0, boundary.coreStops)
        assertFalse(shadowOf(service).isForegroundStopped)
        assertFalse(broadcasts().any { it.action == TProxyService.STOP_VPN_SERVICE_ACTION_NAME })
        assertTrue(lastStatus())
        boundary.allowStop = true
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { !TProxyService.isActive() }
        device.assertClosed()
        assertEquals(2, boundary.tunnelStops)
        assertEquals(1, boundary.coreStops)
    }

    @Test
    fun failedStartWithUnjoinedWorkerCannotReplaceItsStillOwnedDescriptor() {
        boundary.allowStart = false
        boundary.allowStop = false
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        val device = boundary.devices.single()
        assertTrue(boundary.coreRunning)
        assertFalse(TProxyService.isActive())
        device.assertTraffic("retained partial-start ownership")
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(1, boundary.devices.size)
        device.assertTraffic("retry cannot overwrite unjoined fd")
        boundary.allowStop = true
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { !boundary.coreRunning }
        device.assertClosed()
        assertFalse(TProxyService.isActive())
    }

    @Test
    fun restartCannotAcquireReplacementWhenPreviousWorkerRefusesToStop() {
        startAndAwait()
        val device = boundary.devices.single()
        boundary.allowStop = false
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null }
        assertTrue(TProxyService.isActive())
        assertEquals(1, boundary.devices.size)
        assertEquals(1, boundary.coreStarts)
        device.assertTraffic("restart refused")
        assertTrue(lastStatus())
    }

    @Test
    fun editedTransparentPreferenceCannotRedirectTunTeardown() {
        startAndAwait()
        val device = boundary.devices.single()
        settings.transparentProxy = true
        settings.tun2socks = false
        service.onRevoke()
        pumpUntil { !TProxyService.isActive() }
        device.assertClosed()
        assertFalse(boundary.coreRunning)
        assertEquals(listOf(false), boundary.stoppedCoreModes)
        assertEquals(0, boundary.transparentDisables)
        assertFalse(TProxyService.isActive())
    }

    @Test
    fun editedTunPreferenceCannotRedirectTransparentTeardown() {
        settings.transparentProxy = true
        startAndAwait()
        assertTrue(boundary.transparentEnabled)
        assertTrue(boundary.devices.isEmpty())
        settings.transparentProxy = false
        settings.tun2socks = true
        service.onRevoke()
        pumpUntil { !TProxyService.isActive() }
        assertFalse(boundary.transparentEnabled)
        assertFalse(boundary.coreRunning)
        assertEquals(listOf(true), boundary.stoppedCoreModes)
        assertEquals(1, boundary.transparentDisables)
        assertEquals(0, boundary.tunnelStops)
        assertFalse(TProxyService.isActive())
    }

    @Test
    fun successfulModeSwitchStopsOldTunBeforeStartingTransparentRuntime() {
        startAndAwait()
        val device = boundary.devices.single()
        settings.transparentProxy = true
        command(TProxyService.RESTART_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.transparentEnabled && TProxyService.isActive() }
        device.assertClosed()
        assertEquals(listOf(false), boundary.stoppedCoreModes)
        assertEquals(listOf(false, true), boundary.startedCoreModes)
        assertEquals(1, boundary.tunnelStops)
        assertEquals(1, boundary.devices.size)
    }

    @Test
    fun destroyReleasesOwnedRuntimeButDoesNotDismissConnectionFailure() {
        startAndAwait()
        val device = boundary.devices.single()
        val failure = ConnectionFailure("synthetic persistent diagnostic")
        ConnectionFailureState.report(failure)
        settings.transparentProxy = true
        controller.destroy()
        destroyed = true
        device.assertClosed()
        assertFalse(boundary.coreRunning)
        assertFalse(TProxyService.isActive())
        assertSame(failure, ConnectionFailureState.failure.value)
        assertEquals(listOf(false), boundary.stoppedCoreModes)
    }

    @Test
    fun destroyDuringValidationCannotPublishALateFailureOrCreateRuntime() {
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 1 }
        val failure = ConnectionFailure("failure survives owner destruction")
        ConnectionFailureState.report(failure)
        controller.destroy()
        destroyed = true
        gate.complete("obsolete diagnostic")
        scheduler.runCurrent()
        assertEquals(0, boundary.coreStarts)
        assertTrue(boundary.devices.isEmpty())
        assertFalse(TProxyService.isActive())
        assertSame(failure, ConnectionFailureState.failure.value)
        assertFalse(broadcasts().any { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME })
    }

    @Test
    fun revokeDuringValidationPreventsLateStartAndLeavesExistingFailureUntouched() {
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 1 }
        val failure = ConnectionFailure("unrelated failure must survive cancellation")
        ConnectionFailureState.report(failure)
        service.onRevoke()
        gate.complete("")
        scheduler.runCurrent()
        assertFalse(boundary.coreRunning)
        assertEquals(0, boundary.coreStarts)
        assertFalse(TProxyService.isActive())
        assertSame(failure, ConnectionFailureState.failure.value)
        assertTrue(boundary.devices.isEmpty())
    }

    @Test
    fun coreOnlyRuntimeDoesNotLoadTunNativeEvenWhenStoppedAfterPreferenceChange() {
        settings.tun2socks = false
        startAndAwait()
        assertTrue(boundary.coreRunning)
        assertTrue(boundary.devices.isEmpty())
        settings.tun2socks = true
        assertTrue(lastStatus())
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        pumpUntil { !TProxyService.isActive() }
        assertEquals(0, boundary.tunnelStops)
        assertEquals(0, boundary.tunnelStarts)
        assertEquals(1, boundary.coreStops)
    }

    @Test
    fun missingSelectedProfileReportsFailureWithoutNativeOrDescriptorAcquisition() {
        settings.selectedProfile = 0
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil { ConnectionFailureState.failure.value != null && shadowOf(service).isStoppedBySelf }
        assertFalse(TProxyService.isActive())
        assertEquals(0, boundary.validations)
        assertEquals(0, boundary.coreStarts)
        assertTrue(boundary.devices.isEmpty())
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun notificationStopActionDispatchesRealServiceStopCommand() {
        startAndAwait()
        val notification = shadowOf(service).lastForegroundNotification
        assertNotNull(notification)
        while (shadowOf(app).nextStartedService != null) {
            // Isolate this notification action from preceding tile updates.
        }
        notification.actions.single().actionIntent.send()
        val dispatched = shadowOf(app).nextStartedService
        assertEquals(TProxyService.STOP_VPN_SERVICE_ACTION_NAME, dispatched.action)
        assertEquals(TProxyService::class.java.name, dispatched.component!!.className)
        service.onStartCommand(dispatched, 0, ++startId)
        pumpUntil { !TProxyService.isActive() }
        boundary.devices.single().assertClosed()
        assertFalse(boundary.coreRunning)
    }

    @Test
    fun stopReleasesActiveRuntimeBeforeUninterruptibleReloadValidationCompletes() {
        startAndAwait()
        val device = boundary.devices.single()
        val stored = settings.xrayConfig().readBytes()
        updateProfileConfig("blocked-before-stop")
        val gate = CompletableDeferred<String>()
        boundary.validationGate = gate
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 2 }
        command(TProxyService.STOP_VPN_SERVICE_ACTION_NAME)
        scheduler.runCurrent()
        assertFalse("STOP must not wait for a different process's native constructor", TProxyService.isActive())
        assertFalse(boundary.coreRunning)
        device.assertClosed()
        assertFalse(gate.isCompleted)
        gate.complete("")
        scheduler.runCurrent()
        assertEquals(1, boundary.coreStarts)
        assertNull(ConnectionFailureState.failure.value)
        assertArrayEquals(stored, settings.xrayConfig().readBytes())
        assertFalse(broadcasts().any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME })
    }

    @Test
    fun overlappingConditionalReloadsApplyOnlyLatestCandidateOnce() {
        startAndAwait()
        val device = boundary.devices.single()
        val gate = CompletableDeferred<String>()
        updateProfileConfig("obsolete")
        boundary.validationGate = gate
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 2 }
        device.assertTraffic("old core remains usable while validating")
        updateProfileConfig("latest")
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        boundary.validationGate = null
        gate.complete("obsolete validation error")
        pumpUntil { broadcasts().any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
        assertEquals("latest", JSONObject(boundary.appliedConfig!!).getString("regressionMarker"))
        assertEquals(2, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertEquals(1, broadcasts().count { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME })
        assertEquals(1, boundary.tunnelStarts)
        assertEquals(0, boundary.tunnelStops)
        assertSame(device, boundary.devices.single())
        device.assertTraffic("latest conditional reload converged")
        assertNull(ConnectionFailureState.failure.value)
    }

    @Test
    fun databaseChangeDuringBlockedConditionalReloadConvergesWithoutAnotherCommand() {
        startAndAwait()
        val device = boundary.devices.single()
        val gate = CompletableDeferred<String>()
        updateProfileConfig("validated-but-obsolete")
        boundary.validationGate = gate
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 2 }
        updateProfileConfig("latest-without-another-command")
        boundary.validationGate = null
        gate.complete("")
        pumpUntil { broadcasts().any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
        assertEquals("latest-without-another-command", JSONObject(boundary.appliedConfig!!).getString("regressionMarker"))
        assertEquals(boundary.appliedConfig, settings.xrayConfig().readText())
        assertEquals(2, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertEquals(1, broadcasts().count { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME })
        assertSame(device, boundary.devices.single())
        assertEquals(0, boundary.tunnelStops)
        device.assertTraffic("latest database candidate without a second command")
        assertNull(ConnectionFailureState.failure.value)
    }

    @Test
    fun settingsChangedDuringBlockedValidationApplyLatestTunOptionsOnlyOnce() {
        startAndAwait()
        val old = boundary.devices.single()
        val gate = CompletableDeferred<String>()
        updateProfileConfig("changed-core-and-later-tun-options")
        boundary.validationGate = gate
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 2 }
        settings.tunMtu = 1600
        boundary.validationGate = null
        gate.complete("")
        pumpUntil { broadcasts().any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
        old.assertClosed()
        assertEquals(2, boundary.devices.size)
        assertEquals(2, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertEquals(2, boundary.tunnelStarts)
        assertEquals(1, boundary.tunnelStops)
        assertTrue(settings.tun2socksConfig().readText().contains("mtu: 1600"))
        boundary.devices.last().assertTraffic("latest TUN options after validation rendezvous")
        assertEquals(1, broadcasts().count { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME })
        assertNull(ConnectionFailureState.failure.value)
    }

    @Test
    fun selectionDeletedDuringBlockedChangedValidationCannotPublishOrKeepStaleRuntime() {
        startAndAwait()
        val device = boundary.devices.single()
        val stored = settings.xrayConfig().readBytes()
        val gate = CompletableDeferred<String>()
        updateProfileConfig("removed-before-validation-completes")
        boundary.validationGate = gate
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { boundary.validations == 2 }
        runBlocking { database.profileDao().delete(profile) }
        gate.complete("")
        pumpUntil { broadcasts().any { it.action == TProxyService.STOP_VPN_SERVICE_ACTION_NAME } }
        device.assertClosed()
        assertFalse(boundary.coreRunning)
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertArrayEquals(stored, settings.xrayConfig().readBytes())
        assertFalse(broadcasts().any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME })
        assertTrue(broadcasts().any { it.action == TProxyService.STOP_VPN_SERVICE_ACTION_NAME })
    }

    @Test
    fun cancellingRefreshBatchAfterFirstCommitReconcilesCommittedActiveConfigExactlyOnce() {
        SubscriptionHttpServer().use { server ->
            val first = Link(name = "Committed source", address = server.url)
            val second = Link(name = "Cancelled source", address = server.url)
            val third = Link(name = "Never requested source", address = server.url)
            val unselected = Profile(
                name = "Previously unselected",
                config = profileConfig("still-unselected"),
                index = 0,
            )
            runBlocking {
                first.id = database.linkDao().insertAtEnd(first)
                second.id = database.linkDao().insertAtEnd(second)
                third.id = database.linkDao().insertAtEnd(third)
                profile.linkId = first.id
                profile.index = 1
                database.profileDao().update(profile)
                unselected.linkId = first.id
                unselected.id = database.profileDao().insert(unselected)
            }
            startAndAwait()
            val device = boundary.devices.single()
            while (shadowOf(app).nextStartedService != null) {
                // Observe only the reconciliation dispatched by this actual HTTP refresh.
            }
            // A unique source label keeps the selected identity while its config changes.
            // Cancellation must still reconcile that committed edit rather than skip by ID.
            val changedSelected = JSONObject(profileConfig("committed-before-cancel")).put("remarks", profile.name)
            val unchangedUnselected = JSONObject(unselected.config).put("remarks", unselected.name)
            server.enqueue("[$unchangedUnselected,$changedSelected]")
            val held = server.enqueue(JSONObject(profileConfig("must-not-commit")).put("remarks", "Cancelled").toString(), held = true)
            val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val pending = refreshScope.async { SubscriptionRefreshHelper(app, settings).refreshLinks() }
            try {
                pumpUntil { held.request.isDone }
                held.awaitRequest()
                assertEquals(
                    "committed-before-cancel",
                    runBlocking { JSONObject(database.profileDao().find(profile.id).config).getString("regressionMarker") },
                )
                assertEquals(profile.id, settings.selectedProfile)
                assertEquals(
                    "still-unselected",
                    runBlocking { JSONObject(database.profileDao().find(unselected.id).config).getString("regressionMarker") },
                )
                pending.cancel()
                held.release()
                pumpUntil { pending.isCompleted }
                assertTrue(pending.isCancelled)
                assertEquals(2, server.requestCount.get())
                assertTrue(runBlocking { database.profileDao().linkProfiles(second.id).isEmpty() })
                assertEquals(0L, runBlocking { database.linkDao().find(second.id)!!.lastRefreshedAt })
                assertEquals(0L, runBlocking { database.linkDao().find(third.id)!!.lastRefreshedAt })
                val reconciliations = buildList {
                    while (true) {
                        val dispatched = shadowOf(app).nextStartedService ?: break
                        if (dispatched.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME) add(dispatched)
                    }
                }
                assertEquals("A partially committed batch must reconcile exactly once", 1, reconciliations.size)
                service.onStartCommand(reconciliations.single(), 0, ++startId)
                pumpUntil { broadcasts().any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME } }
                assertEquals("committed-before-cancel", JSONObject(boundary.appliedConfig!!).getString("regressionMarker"))
                assertEquals(2, boundary.coreStarts)
                assertEquals(1, boundary.coreStops)
                assertEquals(1, boundary.tunnelStarts)
                assertEquals(0, boundary.tunnelStops)
                assertSame(device, boundary.devices.single())
                device.assertTraffic("committed refresh survives later source cancellation")
                assertNull(ConnectionFailureState.failure.value)
            } finally {
                pending.cancel()
                held.release()
                refreshScope.cancel()
                pumpUntil { pending.isCompleted }
            }
        }
    }

    private fun updateProfileConfig(marker: String) {
        profile.config = profileConfig(marker)
        runBlocking { database.profileDao().update(profile) }
    }

    private fun selectIndependentRouting(): LiveRoutingPlan {
        fun memberConfig(id: Long) = """{
            "regressionMarker":"member-$id",
            "dns":{"queryStrategy":"UseIPv6","hosts":{"member.test":"192.0.2.8"}},
            "inbounds":[{"protocol":"http","port":19999}],
            "routing":{"rules":[{"network":"tcp,udp","outboundTag":"direct"}]},
            "policy":{"levels":{"0":{"connIdle":123}}},
            "outbounds":[
                {"tag":"proxy","protocol":"socks","settings":{"servers":[{"address":"192.0.2.$id","port":1080}]},
                    "streamSettings":{"sockopt":{"dialerProxy":"hop"}}},
                {"tag":"hop","protocol":"freedom"}
            ]
        }"""
        profile.config = memberConfig(profile.id)
        runBlocking {
            database.profileDao().update(profile)
            database.profileDao().insert(Profile(id = 43, name = "Other member", config = memberConfig(43)))
        }
        val plan = LiveRoutingPlan(
            groups = listOf(
                ProxyGroup(id = "first", name = "First default", profileIds = listOf(profile.id)),
                ProxyGroup(id = "balanced", name = "Balanced default", profileIds = listOf(profile.id, 43),
                    strategy = ProxyGroupStrategy.RoundRobin),
            ),
            rules = listOf(AppDomainRule(id = "live-proxy", domains = listOf("full:live.proxy.test"), target = "proxy")),
        )
        settings.liveRoutingPlan = LiveRoutingHelper.encode(plan)
        settings.selectedProfile = LiveRoutingHelper.CONNECTION_PROFILE_ID
        return plan
    }

    private fun assertReloadAcknowledgement(action: String) {
        val before = broadcasts().size
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(before).any { it.action in reloadAcknowledgements } }
        assertEquals(listOf(action), broadcasts().drop(before).map { it.action })
    }

    private fun assertMissingSelectionStopsRuntime() {
        val device = boundary.devices.single()
        val stored = settings.xrayConfig().readBytes()
        val before = broadcasts().size
        command(TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().drop(before).any { it.action == TProxyService.STOP_VPN_SERVICE_ACTION_NAME } }
        assertFalse(TProxyService.isActive())
        assertFalse(boundary.coreRunning)
        device.assertClosed()
        assertEquals(1, boundary.coreStarts)
        assertEquals(1, boundary.coreStops)
        assertEquals(1, boundary.tunnelStops)
        assertArrayEquals(stored, settings.xrayConfig().readBytes())
        assertFalse(broadcasts().drop(before).any { it.action == TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME })
        assertFalse(lastStatus())
    }

    private fun startAndAwait() {
        val starts = broadcasts().count { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME }
        command(TProxyService.START_VPN_SERVICE_ACTION_NAME)
        pumpUntil {
            TProxyService.isActive() &&
                broadcasts().count { it.action == TProxyService.START_VPN_SERVICE_ACTION_NAME } > starts
        }
    }

    private fun command(action: String) {
        service.onStartCommand(Intent(app, TProxyService::class.java).setAction(action), 0, ++startId)
    }

    private fun lastStatus(): Boolean {
        val previous = broadcasts().count { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME }
        command(TProxyService.STATUS_VPN_SERVICE_ACTION_NAME)
        pumpUntil { broadcasts().count { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME } > previous }
        return broadcasts().last { it.action == TProxyService.STATUS_VPN_SERVICE_ACTION_NAME }
            .getBooleanExtra("isRunning", false)
    }

    private fun broadcasts(): List<Intent> = shadowOf(app).broadcastIntents.toList()

    private fun pumpUntil(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!condition()) {
            scheduler.runCurrent()
            shadowOf(Looper.getMainLooper()).idle()
            check(System.nanoTime() < deadline) {
                "Service did not reach ownership state; failure=${ConnectionFailureState.failure.value?.diagnostic}; " +
                    "core=${boundary.coreRunning}, worker=${boundary.workerRunning}"
            }
            Thread.sleep(1)
        }
        scheduler.runCurrent()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private class Device : AutoCloseable {
        private val pipe = ParcelFileDescriptor.createPipe()
        val tun: ParcelFileDescriptor = pipe[0]
        private val input = FileInputStream(tun.fileDescriptor)
        private val output = FileOutputStream(pipe[1].fileDescriptor)

        fun assertTraffic(value: String) {
            val bytes = value.toByteArray()
            output.write(bytes)
            output.flush()
            val actual = ByteArray(bytes.size)
            var offset = 0
            while (offset < actual.size) {
                val count = input.read(actual, offset, actual.size - offset)
                check(count > 0) { "Owned tunnel stopped transporting bytes" }
                offset += count
            }
            assertArrayEquals(bytes, actual)
            assertTrue(tun.fd >= 0)
        }

        fun assertClosed() {
            assertThrows(IllegalStateException::class.java) { tun.fd }
        }

        override fun close() {
            runCatching { input.close() }
            runCatching { output.close() }
            pipe.forEach { runCatching { it.close() } }
        }
    }

    @Implements(VpnService::class)
    class PendingStartServiceShadow : ShadowVpnService() {
        var requestedStartId = 0

        @Implementation
        override fun stopSelfResult(startId: Int): Boolean {
            if (startId != requestedStartId) return false
            return super.stopSelfResult(startId)
        }
    }

    private class OwnedRuntime : TProxyService.RuntimeBoundary, AutoCloseable {
        val devices = mutableListOf<Device>()
        val startedCoreModes = mutableListOf<Boolean>()
        val stoppedCoreModes = mutableListOf<Boolean>()
        var validationGate: CompletableDeferred<String>? = null
        var diagnostic = ""
        var routingDiagnostic = ""
        var validations = 0
        var onTunnelStart: (() -> Unit)? = null
        var onCoreStop: (() -> Unit)? = null
        var onCoreStart: (() -> Unit)? = null
        var onEstablish: (() -> Unit)? = null
        var failCoreStart = false
        var coreRunning = false
        var workerRunning = false
        var transparentEnabled = false
        var appliedConfig: String? = null
        var coreStarts = 0
        var coreStops = 0
        var tunnelStarts = 0
        var tunnelStops = 0
        var transparentDisables = 0
        var allowStart = true
        var allowStop = true
        var denyEstablish = false

        override suspend fun validate(config: String): String {
            JSONObject(config)
            validations++
            val gate = validationGate
            return if (gate == null) diagnostic else withContext(NonCancellable) { gate.await() }
        }

        override fun startCore(config: XrayConfig, transparent: Boolean) {
            check(!coreRunning) { "Overlapping core ownership" }
            appliedConfig = File(config.file).readText()
            JSONObject(appliedConfig!!)
            coreRunning = true
            coreStarts++
            startedCoreModes += transparent
            onCoreStart?.invoke()
            check(!failCoreStart) { "Synthetic core start failure" }
        }

        override fun stopCore(transparent: Boolean) {
            check(coreStarts > coreStops) { "Core stopped without ownership" }
            assertEquals(startedCoreModes.last(), transparent)
            onCoreStop?.invoke()
            coreRunning = false
            coreStops++
            stoppedCoreModes += transparent
        }

        override fun applyRouting(config: String): String {
            check(coreRunning)
            if (routingDiagnostic.isEmpty()) appliedConfig = config
            return routingDiagnostic
        }

        override fun establish(builder: VpnService.Builder): ParcelFileDescriptor? {
            if (denyEstablish) return null
            check(!workerRunning) { "Replacing an interface before joining its worker" }
            onEstablish?.invoke()
            return Device().also { devices += it }.tun
        }

        override fun startTunnel(configPath: String, fd: Int): Boolean {
            check(coreRunning)
            assertEquals(devices.last().tun.fd, fd)
            assertTrue(File(configPath).readText().contains("address: 127.0.0.1"))
            tunnelStarts++
            workerRunning = allowStart
            onTunnelStart?.invoke()
            return allowStart
        }

        override fun stopTunnel(): Boolean {
            // A real stop joins the worker before the service may close its descriptor.
            assertTrue(devices.last().tun.fd >= 0)
            tunnelStops++
            if (allowStop) workerRunning = false
            return allowStop
        }

        override fun tunnelRunning() = workerRunning
        override fun coreRunning() = coreRunning
        override fun transparentRunning() = coreRunning && transparentEnabled
        override fun enableTransparent() {
            check(coreRunning)
            transparentEnabled = true
        }
        override fun disableTransparent() {
            transparentEnabled = false
            transparentDisables++
        }
        override fun close() = devices.forEach { it.close() }
    }

    private companion object {
        val reloadAcknowledgements = setOf(
            TProxyService.STATUS_VPN_SERVICE_ACTION_NAME,
            TProxyService.NEW_CONFIG_SERVICE_ACTION_NAME,
            TProxyService.START_VPN_SERVICE_ACTION_NAME,
            TProxyService.STOP_VPN_SERVICE_ACTION_NAME,
        )

        fun profileConfig(marker: String) = """{"regressionMarker":"$marker","outbounds":[{"protocol":"freedom","tag":"direct"}]}"""
    }
}
