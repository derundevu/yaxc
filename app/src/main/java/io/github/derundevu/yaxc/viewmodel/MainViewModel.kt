package io.github.derundevu.yaxc.viewmodel

import android.app.Application
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.Yaxc
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.dto.SubscriptionMetadata
import io.github.derundevu.yaxc.dto.ProfileList
import io.github.derundevu.yaxc.helper.ConnectionFailure
import io.github.derundevu.yaxc.helper.ConnectionFailureState
import io.github.derundevu.yaxc.helper.LiveRoutingHelper
import io.github.derundevu.yaxc.helper.LiveRoutingPlan
import io.github.derundevu.yaxc.helper.XrayBatchPingHelper
import io.github.derundevu.yaxc.helper.SubscriptionRefreshHelper
import io.github.derundevu.yaxc.presentation.main.MainAction
import io.github.derundevu.yaxc.presentation.main.MainEffect
import io.github.derundevu.yaxc.presentation.main.MainPingState
import io.github.derundevu.yaxc.presentation.main.MainProfileItem
import io.github.derundevu.yaxc.presentation.main.MainUiState
import io.github.derundevu.yaxc.service.TProxyService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MainViewModel(application: Application) : AndroidViewModel(application) {
    var inlineImportReport by mutableStateOf<SubscriptionRefreshHelper.RefreshResult?>(null)

    private data class SelectionState(
        val selectedTabId: Long,
        val selectedProfileId: Long,
        val globalRefreshIntervalMinutes: Int,
    )

    private data class ProfilePresentation(
        val profile: ProfileList,
        val summary: String,
        val serverLabel: String,
    )

    private data class RuntimeState(
        val isRunning: Boolean,
        val isBlocked: Boolean,
        val ping: MainPingSnapshot,
        val liveRouting: LiveRoutingPlan?,
    )

    private val settings = Settings(application)
    private val linkRepository by lazy { getApplication<Yaxc>().linkRepository }
    private val profileRepository by lazy { getApplication<Yaxc>().profileRepository }
    private val configRepository by lazy { getApplication<Yaxc>().configRepository }

    private val selectedTabId = MutableStateFlow(settings.selectedLink)
    private val selectedProfileId = MutableStateFlow(settings.selectedProfile)
    private val isRunning = MutableStateFlow(false)
    private val pingTracker = MainPingTracker(workerCount = XrayBatchPingHelper.workerCount)
    private val pingState = MutableStateFlow(pingTracker.snapshot)
    private val pingResultPattern = "(\\d+)\\s*(ms|мс)".toRegex(RegexOption.IGNORE_CASE)
    private val _effects = MutableSharedFlow<MainEffect>(extraBufferCapacity = 16)

    private val tabs = linkRepository.tabs.flowOn(Dispatchers.IO)
    private val allProfiles = profileRepository.all.onEach { profiles ->
        // Validate only authoritative Room snapshots, never stateIn's initial empty placeholder.
        profileRepository.normalizeIndices()
    }.flowOn(Dispatchers.IO).onEach { profiles ->
        val validProfileIds = profiles.map { it.id }.toSet()
        pingTracker.retain(validProfileIds)
        pingState.value = pingTracker.snapshot
        pumpPings()
        if (selectedProfileId.value > 0L && profiles.none { it.id == selectedProfileId.value }) {
            clearSelectedProfile()
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList(),
    )
    private val profilePresentations = allProfiles.map { profiles ->
        profiles.map(::presentProfile)
    }.flowOn(Dispatchers.Default)
    private val refreshLinksInterval = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "refreshLinksInterval") trySend(settings.refreshLinksIntervalMinutes)
        }
        settings.registerChangeListener(listener)
        trySend(settings.refreshLinksIntervalMinutes)
        awaitClose { settings.unregisterChangeListener(listener) }
    }.conflate()
    private val selection = combine(
        selectedTabId,
        selectedProfileId,
        refreshLinksInterval,
    ) { selectedTabId, selectedProfileId, globalRefreshIntervalMinutes ->
        SelectionState(
            selectedTabId = selectedTabId,
            selectedProfileId = selectedProfileId,
            globalRefreshIntervalMinutes = globalRefreshIntervalMinutes,
        )
    }
    private val liveRouting = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "liveRoutingPlan" || key == "transparentProxy") trySend(Unit)
        }
        settings.registerChangeListener(listener)
        trySend(Unit)
        awaitClose { settings.unregisterChangeListener(listener) }
    }.conflate().map {
        if (settings.transparentProxy) null
        else runCatching { LiveRoutingHelper.decode(settings.liveRoutingPlan) }.getOrNull()
    }.flowOn(Dispatchers.Default)
    private val runtime = combine(isRunning, pingState, liveRouting, TProxyService.isBlocking) { running, ping, plan, blocked ->
        RuntimeState(isRunning = running || blocked, isBlocked = blocked, ping = ping, liveRouting = plan)
    }

    val uiState = combine(
        tabs,
        profilePresentations,
        selection,
        runtime,
        ConnectionFailureState.failure,
    ) { tabs: List<Link>, profiles: List<ProfilePresentation>, selection: SelectionState, runtime: RuntimeState, failure: ConnectionFailure? ->
        val liveRoutingSelected = selection.selectedProfileId == LiveRoutingHelper.CONNECTION_PROFILE_ID
        val selectedPresentation = profiles.firstOrNull { it.profile.id == selection.selectedProfileId }
        val selectedProfile = selectedPresentation?.profile
        val selectedSourceId = selectedProfile?.link?.takeIf { linkId ->
            tabs.any { it.id == linkId }
        } ?: 0L
        val resolvedTabId = selection.selectedTabId.takeIf { selected ->
            selected == 0L || tabs.any { it.id == selected }
        } ?: 0L
        val cardSourceId = if (liveRoutingSelected) 0L
            else if (selectedSourceId != 0L) selectedSourceId else resolvedTabId
        val selectedSource = tabs.firstOrNull { it.id == cardSourceId }
        val selectedSourceName = if (liveRoutingSelected) application.getString(R.string.liveRouting)
            else selectedSource?.name ?: application.getString(R.string.mainNoSourceSelected)
        val selectedSourceMetadata = SubscriptionMetadata.fromJsonString(
            selectedSource?.subscriptionMetadata
        )
        val selectedSourceLastRefreshedAt = selectedSource
            ?.lastRefreshedAt
            ?.takeIf { it > 0L }
        val selectedSourceAutoUpdateMinutes = if (
            !liveRoutingSelected &&
            selectedSource != null &&
            selectedSource.address.isNotBlank()
        ) {
            SubscriptionRefreshHelper.resolveRefreshIntervalMinutes(
                manualIntervalMinutes = selectedSource.refreshIntervalMinutes,
                providerIntervalMinutes = selectedSourceMetadata?.updateIntervalMinutes,
                globalIntervalMinutes = selection.globalRefreshIntervalMinutes,
            )
        } else {
            null
        }
        val filteredProfiles = profiles
            .filter { resolvedTabId == 0L || it.profile.link == resolvedTabId }
            .map { presentation ->
                MainProfileItem(
                    profile = presentation.profile,
                    summary = presentation.summary,
                    pingState = runtime.ping.profiles[presentation.profile.id] ?: MainPingState.Idle,
                )
            }
        val selectedProfileName = if (liveRoutingSelected) application.getString(R.string.liveRoutingConnectionSelected)
            else selectedProfile?.name.orEmpty()
        val selectedProfilePingState = runtime.ping.profiles[selection.selectedProfileId]
            ?: MainPingState.Idle
        val selectedServerLabel = if (liveRoutingSelected) runtime.liveRouting?.defaultGroup?.name.orEmpty()
            else selectedPresentation?.serverLabel ?: application.getString(R.string.noValue)
        val socksAddress = settings.socksAddress.trim()
        val socksPort = settings.socksPort.trim()
        val socksUsername = settings.socksUsername.trim()
        val socksPassword = settings.socksPassword
        val pingAddress = settings.pingAddress.trim()

        MainUiState(
            tabs = tabs,
            selectedTabId = resolvedTabId,
            liveRoutingAvailable = runtime.liveRouting?.groups?.isNotEmpty() == true || liveRoutingSelected,
            liveRoutingDefaultGroupName = runtime.liveRouting?.defaultGroup?.name.orEmpty(),
            selectedSourceId = cardSourceId,
            selectedSourceName = selectedSourceName,
            selectedSourceMetadata = selectedSourceMetadata,
            selectedSourceLastRefreshedAt = selectedSourceLastRefreshedAt,
            selectedSourceAutoUpdateMinutes = selectedSourceAutoUpdateMinutes,
            filteredProfiles = filteredProfiles,
            selectedProfileId = selection.selectedProfileId,
            selectedProfileName = selectedProfileName,
            selectedServerLabel = selectedServerLabel,
            socksAddress = socksAddress,
            socksPort = socksPort,
            socksUsername = socksUsername,
            socksPassword = socksPassword,
            pingAddress = pingAddress,
            isRunning = runtime.isRunning,
            isBlocked = runtime.isBlocked,
            connectionFailure = failure,
            pingState = selectedProfilePingState,
            activeBatchPingSourceId = runtime.ping.sourceId,
            batchPingCompleted = runtime.ping.completed,
            batchPingTotal = runtime.ping.total,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        MainUiState(
            selectedSourceName = application.getString(R.string.mainNoSourceSelected),
            connectionFailure = ConnectionFailureState.failure.value,
        ),
    )
    val effects = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            tabs.collect { tabs ->
                if (selectedTabId.value != 0L && tabs.none { it.id == selectedTabId.value }) {
                    selectTab(0L)
                }
            }
        }
    }

    fun selectTab(linkId: Long) {
        val nextValue = if (selectedTabId.value == linkId) 0L else linkId
        settings.selectedLink = nextValue
        selectedTabId.value = nextValue
    }

    fun selectProfile(profileId: Long) {
        settings.selectedProfile = profileId
        selectedProfileId.value = profileId
    }

    fun clearSelectedProfile() {
        settings.selectedProfile = 0L
        selectedProfileId.value = 0L
    }

    fun updateVpnRunning(running: Boolean) {
        isRunning.value = running
    }

    private fun pumpPings() {
        while (true) {
            val request = pingTracker.takeNext() ?: break
            // Admission happens before launch: only active worker slots own coroutines.
            viewModelScope.launch {
                val result = try {
                    withContext(Dispatchers.IO) {
                        XrayBatchPingHelper.measureProfileDelay(
                            context = getApplication(),
                            settings = settings,
                            globalConfig = configRepository.get(),
                            profile = profileRepository.find(request.profileId),
                            options = XrayBatchPingHelper.Options.from(settings),
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    error.message ?: getApplication<Application>().getString(R.string.pingFailedGeneric)
                }
                pingTracker.complete(request.id, parsePingState(result))
                pingState.value = pingTracker.snapshot
                pumpPings()
            }
        }
    }

    private fun parsePingState(result: String): MainPingState {
        val pingLabel = pingResultPattern.matchEntire(result.trim())
            ?.groupValues
            ?.getOrNull(1)
            ?.let { "$it ms" }
        return if (pingLabel == null) {
            MainPingState.Error(
                getApplication<Application>().getString(R.string.mainPingFailedShort)
            )
        } else {
            MainPingState.Success(pingLabel)
        }
    }

    private fun requestSinglePing(profileId: Long) {
        if (!pingTracker.requestSingle(profileId)) {
            _effects.tryEmit(
                MainEffect.ShowMessage(
                    getApplication<Application>().getString(R.string.mainPingQueueFull)
                )
            )
            return
        }
        pingState.value = pingTracker.snapshot
        pumpPings()
    }

    private fun requestBatchPing(sourceId: Long?, profileIds: List<Long>) {
        if (profileIds.isEmpty()) {
            _effects.tryEmit(
                MainEffect.ShowMessage(
                    getApplication<Application>().getString(R.string.mainNoProfilesInSource)
                )
            )
            return
        }
        pingTracker.requestBatch(profileIds, sourceId)
        pingState.value = pingTracker.snapshot
        pumpPings()
    }

    fun onAction(action: MainAction) {
        when (action) {
            is MainAction.SelectTab -> selectTab(action.linkId)
            is MainAction.UpdateVpnStatus -> updateVpnRunning(action.isRunning)
            is MainAction.DismissConnectionFailure -> ConnectionFailureState.clear(action.failure)
            is MainAction.RetryConnectionFailure -> {
                if (ConnectionFailureState.clear(action.failure)) {
                    _effects.tryEmit(MainEffect.RetryConnection)
                }
            }
            is MainAction.OpenConnectionResources -> {
                if (ConnectionFailureState.failure.value !== action.failure) return
                val filename = action.failure.geodata?.filename ?: return
                if (filename == "geoip.dat" || filename == "geosite.dat") {
                    _effects.tryEmit(MainEffect.OpenConnectionResources(filename))
                }
            }
            is MainAction.SelectProfile -> {
                if (selectedProfileId.value == action.profileId) return
                if (action.profileId == LiveRoutingHelper.CONNECTION_PROFILE_ID && !uiState.value.liveRoutingAvailable) return
                selectProfile(action.profileId)
                if (uiState.value.isRunning && action.reloadRuntime) {
                    _effects.tryEmit(MainEffect.ReloadCurrentConfig)
                }
            }
            is MainAction.PingProfileClicked -> requestSinglePing(action.profileId)
            is MainAction.PingSourceClicked -> {
                requestBatchPing(
                    sourceId = action.linkId,
                    profileIds = allProfiles.value
                        .filter { it.link == action.linkId }
                        .map { it.id },
                )
            }
            is MainAction.RefreshSourceClicked -> {
                _effects.tryEmit(MainEffect.RefreshSelectedSource(action.linkId))
            }
            is MainAction.EditProfile -> {
                if (uiState.value.isRunning && !uiState.value.isBlocked && uiState.value.selectedProfileId == action.profile.id) {
                    return
                }
                _effects.tryEmit(MainEffect.OpenProfileEditor(action.profile.id))
            }
            is MainAction.RequestDeleteProfile -> {
                if (uiState.value.isRunning && uiState.value.selectedProfileId == action.profile.id) {
                    return
                }
                _effects.tryEmit(MainEffect.ConfirmDeleteProfile(action.profile))
            }
            is MainAction.ConfirmDeleteProfile -> {
                viewModelScope.launch {
                    val profile = profileRepository.find(action.profile.id)
                    profileRepository.remove(profile)
                    if (selectedProfileId.value == profile.id) clearSelectedProfile()
                    _effects.tryEmit(MainEffect.ReloadCurrentConfig)
                }
            }
            is MainAction.RequestRenameSource -> {
                val source = uiState.value.tabs.firstOrNull { it.id == action.sourceId } ?: return
                _effects.tryEmit(MainEffect.ShowRenameSourceDialog(source))
            }
            is MainAction.ConfirmRenameSource -> {
                val source = uiState.value.tabs.firstOrNull { it.id == action.sourceId } ?: return
                val nextName = action.name.trim()
                if (nextName.isBlank()) return
                viewModelScope.launch {
                    linkRepository.update(source.copy(name = nextName))
                }
            }
            is MainAction.RequestDeleteSource -> {
                val source = uiState.value.tabs.firstOrNull { it.id == action.sourceId } ?: return
                _effects.tryEmit(MainEffect.ConfirmDeleteSourceDialog(source))
            }
            is MainAction.ConfirmDeleteSource -> {
                val source = uiState.value.tabs.firstOrNull { it.id == action.sourceId } ?: return
                viewModelScope.launch {
                    linkRepository.delete(source)
                    _effects.tryEmit(MainEffect.ReloadCurrentConfig)
                }
            }
            is MainAction.CommitSourceOrder -> {
                val currentIds = uiState.value.tabs.map { it.id }
                if (action.orderedIds.isEmpty() || action.orderedIds == currentIds) return
                viewModelScope.launch {
                    linkRepository.reorder(action.orderedIds)
                }
            }
            MainAction.ToggleVpnClicked -> _effects.tryEmit(MainEffect.HandleToggleVpn)
            MainAction.ReconnectVpnClicked -> _effects.tryEmit(MainEffect.RetryConnection)
            MainAction.PingClicked -> {
                val profileId = selectedProfileId.value
                if (profileId <= 0L) return
                requestSinglePing(profileId)
            }
            MainAction.PingAllProfilesClicked -> {
                requestBatchPing(
                    sourceId = uiState.value.selectedTabId.takeIf { it != 0L },
                    profileIds = uiState.value.filteredProfiles.map { it.profile.id },
                )
            }
            MainAction.RefreshLinksClicked -> _effects.tryEmit(MainEffect.RefreshLinks)
            MainAction.NewProfileClicked -> _effects.tryEmit(MainEffect.OpenNewProfile)
            MainAction.NewSourceClicked -> _effects.tryEmit(MainEffect.OpenNewSource)
            MainAction.ScanQrCodeClicked -> _effects.tryEmit(MainEffect.RequestQrCodeScanner)
            MainAction.ImportFromClipboardClicked -> _effects.tryEmit(MainEffect.ImportFromClipboard)
            MainAction.OpenAssetsClicked -> _effects.tryEmit(MainEffect.OpenAssets)
            MainAction.OpenLinksClicked -> _effects.tryEmit(MainEffect.OpenLinks)
            MainAction.OpenLogsClicked -> _effects.tryEmit(MainEffect.OpenLogs)
            MainAction.OpenConnectionInfoClicked -> _effects.tryEmit(MainEffect.OpenConnectionInfo)
            MainAction.OpenAppsRoutingClicked -> _effects.tryEmit(MainEffect.OpenAppsRouting)
            MainAction.OpenCoreRoutingClicked -> _effects.tryEmit(MainEffect.OpenCoreRouting)
            MainAction.OpenLiveRoutingClicked -> _effects.tryEmit(MainEffect.OpenLiveRouting)
            MainAction.OpenConfigsClicked -> _effects.tryEmit(MainEffect.OpenConfigs)
            MainAction.OpenSettingsClicked -> _effects.tryEmit(MainEffect.OpenSettings)
            MainAction.OpenDeviceTransferClicked -> _effects.tryEmit(MainEffect.OpenDeviceTransfer)
        }
    }

    private fun presentProfile(profile: ProfileList): ProfilePresentation {
        val noValue = getApplication<Application>().getString(R.string.noValue)
        return runCatching {
            val root = JSONObject(profile.config)
            val outbounds = root.optJSONArray("outbounds") ?: JSONArray()
            val outbound = outbounds.optJSONObject(0) ?: JSONObject()
            val settings = outbound.optJSONObject("settings") ?: JSONObject()
            val streamSettings = outbound.optJSONObject("streamSettings") ?: JSONObject()
            val serverLabel = settings.optString("address").takeIf { it.isNotBlank() }
                ?: settings.optJSONArray("vnext")
                    ?.optJSONObject(0)
                    ?.optString("address")
                    ?.takeIf { it.isNotBlank() }
                ?: settings.optJSONArray("servers")
                    ?.optJSONObject(0)
                    ?.optString("address")
                    ?.takeIf { it.isNotBlank() }
                ?: streamSettings.optJSONObject("realitySettings")
                    ?.optString("serverName")
                    ?.takeIf { it.isNotBlank() }
                ?: noValue
            val protocol = outbound.optString("protocol").uppercase().takeIf { it.isNotBlank() }
            val network = streamSettings.optString("network").uppercase().takeIf { it.isNotBlank() }
            val security = streamSettings.optString("security").uppercase().takeIf { it.isNotBlank() }
            ProfilePresentation(
                profile = profile,
                summary = listOfNotNull(protocol, network, security).joinToString(" • ").ifBlank { noValue },
                serverLabel = serverLabel,
            )
        }.getOrElse { ProfilePresentation(profile, noValue, noValue) }
    }
}
