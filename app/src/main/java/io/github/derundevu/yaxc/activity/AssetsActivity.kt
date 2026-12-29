package io.github.derundevu.yaxc.activity

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import com.topjohnwu.superuser.Shell
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.helper.AntifilterHelper
import io.github.derundevu.yaxc.helper.DownloadHelper
import io.github.derundevu.yaxc.helper.replaceFileAtomically
import io.github.derundevu.yaxc.presentation.assets.AssetCardState
import io.github.derundevu.yaxc.presentation.assets.AssetsScreen
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.service.TProxyService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.UUID

class AssetsActivity : AppCompatActivity() {

    private val feedback = YaxcFeedbackState()
    private val model: AssetsEditorViewModel by viewModels { AssetsEditorViewModel.factory(application) }

    private val geoIpLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) {
        model.installPickedGeoIp(it)
    }
    private val geoSiteLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) {
        model.installPickedGeoSite(it)
    }
    private val antifilterLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) {
        model.installAntifilterFromUri(it)
    }
    private val xrayCoreLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) {
        model.installPickedXrayCore(it)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.enableYaxcEdgeToEdge()

        setContent {
            YaxcAppTheme(feedback = feedback) {
                window.YaxcSystemBarAppearance()
                AssetsEditor(
                    host = this,
                    onBack = ::finish,
                    focusedAssetFilename = intent.getStringExtra(EXTRA_FOCUS_ASSET),
                    model = model,
                    onGeoIpPick = { geoIpLauncher.launch(MIME_TYPE_OCTET_STREAM) },
                    onGeoSitePick = { geoSiteLauncher.launch(MIME_TYPE_OCTET_STREAM) },
                    onAntifilterPick = { antifilterLauncher.launch(MIME_TYPE_TEXT) },
                    onXrayCorePick = {
                        if (model.checkRootAccess()) xrayCoreLauncher.launch(MIME_TYPE_OCTET_STREAM)
                    },
                )
            }
        }
        model.setAssetStatus()
    }

    companion object {
        const val EXTRA_FOCUS_ASSET = "io.github.derundevu.yaxc.extra.FOCUS_ASSET"
        private const val MIME_TYPE_OCTET_STREAM = "application/octet-stream"
        private const val MIME_TYPE_TEXT = "text/*"
        private const val LOCAL_ASSET_SOURCE_URL = "file://local"
    }
}

@Composable
internal fun AssetsEditor(
    host: ComponentActivity,
    onBack: () -> Unit,
    focusedAssetFilename: String? = null,
    embedded: Boolean = false,
    model: AssetsEditorViewModel = remember(host) {
        ViewModelProvider(host, AssetsEditorViewModel.factory(host.application))[AssetsEditorViewModel::class.java]
    },
    onGeoIpPick: (() -> Unit)? = null,
    onGeoSitePick: (() -> Unit)? = null,
    onAntifilterPick: (() -> Unit)? = null,
    onXrayCorePick: (() -> Unit)? = null,
) {
    val feedback = LocalYaxcFeedback.current

    if (embedded) {
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.setAssetStatus() }
    }
    LaunchedEffect(model.notice) {
        model.notice?.let { notice ->
            feedback.show(notice.message, notice.kind)
            model.consumeNotice(notice)
        }
    }

    val geoIpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        model.installPickedGeoIp(it)
    }
    val geoSiteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        model.installPickedGeoSite(it)
    }
    val antifilterLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        model.installAntifilterFromUri(it)
    }
    val xrayCoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        model.installPickedXrayCore(it)
    }

    AssetsScreen(
        geoIpState = model.geoIpState,
        geoSiteState = model.geoSiteState,
        antifilterState = model.antifilterState,
        xrayCoreState = model.xrayCoreState,
        selectedGeoProvider = model.selectedGeoProvider,
        customGeoIpUrl = model.customGeoIpUrl,
        customGeoSiteUrl = model.customGeoSiteUrl,
        focusedAssetFilename = focusedAssetFilename,
        onBack = onBack,
        onGeoProviderSelected = model::selectGeoProvider,
        onCustomGeoIpUrlChange = model::updateCustomGeoIpUrl,
        onCustomGeoSiteUrlChange = model::updateCustomGeoSiteUrl,
        onApplyCustomGeoUrls = model::applyCustomGeoUrls,
        onGeoIpDownload = model::downloadGeoIp,
        onGeoIpPick = onGeoIpPick ?: { geoIpLauncher.launch(MIME_TYPE_OCTET_STREAM) },
        onGeoIpDelete = model::deleteGeoIp,
        onGeoSiteDownload = model::downloadGeoSite,
        onGeoSitePick = onGeoSitePick ?: { geoSiteLauncher.launch(MIME_TYPE_OCTET_STREAM) },
        onGeoSiteDelete = model::deleteGeoSite,
        onAntifilterDownload = model::downloadAntifilter,
        onAntifilterPick = onAntifilterPick ?: { antifilterLauncher.launch(MIME_TYPE_TEXT) },
        onAntifilterDelete = model::deleteAntifilter,
        onXrayCorePick = onXrayCorePick ?: {
            if (model.checkRootAccess()) xrayCoreLauncher.launch(MIME_TYPE_OCTET_STREAM)
        },
        onXrayCoreDelete = model::deleteXrayCore,
        embedded = embedded,
    )
}

private const val MIME_TYPE_OCTET_STREAM = "application/octet-stream"
private const val MIME_TYPE_TEXT = "text/*"
private const val LOCAL_ASSET_SOURCE_URL = "file://local"

internal data class AssetsNotice(
    val message: String,
    val kind: FeedbackKind,
)

internal class AssetsEditorViewModel(
    private val app: Application,
) : ViewModel() {

    private enum class AssetKind {
        GeoIp,
        GeoSite,
        Antifilter,
        XrayCore,
    }

    private val settings = Settings(app)
    private val assetJobs = mutableMapOf<AssetKind, Job>()

    var geoIpState by mutableStateOf(AssetCardState(title = ""))
        private set
    var geoSiteState by mutableStateOf(AssetCardState(title = ""))
        private set
    var antifilterState by mutableStateOf(AssetCardState(title = ""))
        private set
    var xrayCoreState by mutableStateOf(AssetCardState(title = ""))
        private set
    var selectedGeoProvider by mutableStateOf(settings.currentGeoResourcesProvider())
        private set
    var customGeoIpUrl by mutableStateOf(settings.customGeoIpAddress)
        private set
    var customGeoSiteUrl by mutableStateOf(settings.customGeoSiteAddress)
        private set
    var notice by mutableStateOf<AssetsNotice?>(null)
        private set

    init {
        setAssetStatus()
    }

    fun consumeNotice(consumed: AssetsNotice) {
        if (notice === consumed) notice = null
    }

    fun selectGeoProvider(provider: Settings.GeoResourcesProvider) {
        selectedGeoProvider = provider
        settings.setGeoResourcesProvider(provider)
        customGeoIpUrl = settings.customGeoIpAddress
        customGeoSiteUrl = settings.customGeoSiteAddress
        setAssetStatus()
    }

    fun updateCustomGeoIpUrl(value: String) {
        customGeoIpUrl = value
    }

    fun updateCustomGeoSiteUrl(value: String) {
        customGeoSiteUrl = value
    }

    fun applyCustomGeoUrls() {
        val geoIpUrl = customGeoIpUrl.trim()
        val geoSiteUrl = customGeoSiteUrl.trim()
        if (geoIpUrl.isBlank() || geoSiteUrl.isBlank()) {
            showNotice(R.string.assetsUrlEmpty, FeedbackKind.Warning)
        } else {
            settings.updateCustomGeoResources(
                geoIpAddress = geoIpUrl,
                geoSiteAddress = geoSiteUrl,
            )
            selectedGeoProvider = settings.currentGeoResourcesProvider()
            setAssetStatus()
        }
    }

    fun downloadGeoIp() {
        download(AssetKind.GeoIp, settings.geoIpAddress.trim(), geoIpFile())
    }

    fun installPickedGeoIp(uri: Uri?) {
        writeToFile(uri, geoIpFile(), AssetKind.GeoIp) {
            settings.installedGeoIpSourceLabel = app.getString(R.string.assetsSourceLocalFile)
            settings.installedGeoIpSourceUrl = LOCAL_ASSET_SOURCE_URL
            setAssetStatus()
        }
    }

    fun deleteGeoIp() {
        settings.installedGeoIpSourceLabel = ""
        settings.installedGeoIpSourceUrl = ""
        delete(geoIpFile())
    }

    fun downloadGeoSite() {
        download(AssetKind.GeoSite, settings.geoSiteAddress.trim(), geoSiteFile())
    }

    fun installPickedGeoSite(uri: Uri?) {
        writeToFile(uri, geoSiteFile(), AssetKind.GeoSite) {
            settings.installedGeoSiteSourceLabel = app.getString(R.string.assetsSourceLocalFile)
            settings.installedGeoSiteSourceUrl = LOCAL_ASSET_SOURCE_URL
            setAssetStatus()
        }
    }

    fun deleteGeoSite() {
        settings.installedGeoSiteSourceLabel = ""
        settings.installedGeoSiteSourceUrl = ""
        delete(geoSiteFile())
    }

    fun downloadAntifilter() {
        download(AssetKind.Antifilter, settings.antifilterAddress.trim(), newAntifilterTempFile())
    }

    fun deleteAntifilter() {
        settings.installedAntifilterSourceLabel = ""
        settings.installedAntifilterSourceUrl = ""
        settings.installedAntifilterRouteCount = 0
        delete(antifilterFile()) {
            restartIfAntifilterEnabled()
        }
    }

    fun checkRootAccess(): Boolean {
        val result = Shell.cmd("whoami").exec()
        if (result.isSuccess && result.out.first() == "root") return true
        showNotice(R.string.rootRequired, FeedbackKind.Warning)
        return false
    }

    fun installPickedXrayCore(uri: Uri?) {
        val file = settings.xrayCoreFile()
        writeToFile(uri, file, AssetKind.XrayCore) {
            makeExeFile(file)
            setAssetStatus()
        }
    }

    fun deleteXrayCore() {
        delete(settings.xrayCoreFile())
    }

    fun setAssetStatus() {
        val geoIp = geoIpFile()
        val geoIpExists = geoIp.exists()
        val selectedGeoIpUrl = settings.geoIpAddress.trim()
        val installedGeoIpLabel = if (geoIpExists) {
            settings.installedGeoIpSourceLabel.ifBlank { app.getString(R.string.noValue) }
        } else {
            app.getString(R.string.noValue)
        }
        val geoIpNeedsUpdate = geoIpExists &&
            settings.installedGeoIpSourceUrl.isNotBlank() &&
            settings.installedGeoIpSourceUrl.trim() != selectedGeoIpUrl
        geoIpState = geoIpState.copy(
            title = app.getString(R.string.geoIp),
            value = app.getString(R.string.assetsUpdatedAt, getFileDate(geoIp)),
            details = app.getString(R.string.assetsInstalledSource, installedGeoIpLabel),
            note = if (geoIpNeedsUpdate) app.getString(R.string.assetsUpdateRequired) else null,
            isInstalled = geoIpExists,
            isLoading = geoIpState.isLoading,
            progress = if (geoIpState.isLoading) geoIpState.progress else 0,
        )

        val geoSite = geoSiteFile()
        val geoSiteExists = geoSite.exists()
        val selectedGeoSiteUrl = settings.geoSiteAddress.trim()
        val installedGeoSiteLabel = if (geoSiteExists) {
            settings.installedGeoSiteSourceLabel.ifBlank { app.getString(R.string.noValue) }
        } else {
            app.getString(R.string.noValue)
        }
        val geoSiteNeedsUpdate = geoSiteExists &&
            settings.installedGeoSiteSourceUrl.isNotBlank() &&
            settings.installedGeoSiteSourceUrl.trim() != selectedGeoSiteUrl
        geoSiteState = geoSiteState.copy(
            title = app.getString(R.string.geoSite),
            value = app.getString(R.string.assetsUpdatedAt, getFileDate(geoSite)),
            details = app.getString(R.string.assetsInstalledSource, installedGeoSiteLabel),
            note = if (geoSiteNeedsUpdate) app.getString(R.string.assetsUpdateRequired) else null,
            isInstalled = geoSiteExists,
            isLoading = geoSiteState.isLoading,
            progress = if (geoSiteState.isLoading) geoSiteState.progress else 0,
        )

        val antifilter = antifilterFile()
        val antifilterExists = antifilter.exists()
        val selectedAntifilterUrl = settings.antifilterAddress.trim()
        val installedAntifilterLabel = if (antifilterExists) {
            settings.installedAntifilterSourceLabel.ifBlank { app.getString(R.string.noValue) }
        } else {
            app.getString(R.string.noValue)
        }
        val installedAntifilterUrl = settings.installedAntifilterSourceUrl.trim()
        val antifilterNeedsUpdate = antifilterExists &&
            installedAntifilterUrl.isNotBlank() &&
            installedAntifilterUrl != LOCAL_ASSET_SOURCE_URL &&
            installedAntifilterUrl != selectedAntifilterUrl
        antifilterState = antifilterState.copy(
            title = app.getString(R.string.antifilter),
            value = app.getString(R.string.assetsUpdatedAt, getFileDate(antifilter)),
            details = app.getString(
                R.string.assetsInstalledSourceWithRules,
                installedAntifilterLabel,
                if (antifilterExists) settings.installedAntifilterRouteCount else 0,
            ),
            note = if (antifilterNeedsUpdate) app.getString(R.string.assetsUpdateRequired) else null,
            isInstalled = antifilterExists,
            isLoading = antifilterState.isLoading,
            progress = if (antifilterState.isLoading) antifilterState.progress else 0,
        )

        val xrayCore = settings.xrayCoreFile()
        val xrayCoreExists = xrayCore.exists()
        xrayCoreState = xrayCoreState.copy(
            title = app.getString(R.string.xrayLabel),
            value = getXrayCoreVersion(xrayCore),
            isInstalled = xrayCoreExists,
            isLoading = false,
            progress = 0,
        )
    }

    private fun geoIpFile(): File = File(app.filesDir, "geoip.dat")
    private fun geoSiteFile(): File = File(app.filesDir, "geosite.dat")
    private fun antifilterFile(): File = settings.antifilterFile()
    private fun newAntifilterTempFile(): File = File(app.cacheDir, "antifilter-${UUID.randomUUID()}.lst")

    private fun showNotice(resId: Int, kind: FeedbackKind) {
        notice = AssetsNotice(app.getString(resId), kind)
    }

    private fun getFileDate(file: File): String {
        return if (file.exists()) {
            val date = Date(file.lastModified())
            @Suppress("SimpleDateFormat")
            SimpleDateFormat("yyyy/MM/dd HH:mm:ss").format(date)
        } else {
            app.getString(R.string.noValue)
        }
    }

    private fun getXrayCoreVersion(file: File): String {
        return getExeVersion(file, "${file.absolutePath} version")
    }

    private fun getExeVersion(file: File, cmd: String): String {
        val exists = file.exists()
        val invalid = {
            delete(file)
            app.getString(R.string.invalid)
        }
        return if (exists) {
            val result = Shell.cmd(cmd).exec()
            if (result.isSuccess) {
                val txt = result.out.first()
                val match = "Xray (.*?) ".toRegex().find(txt)
                match?.groups?.get(1)?.value ?: invalid()
            } else invalid()
        } else app.getString(R.string.noValue)
    }

    private fun download(kind: AssetKind, url: String, file: File) {
        if (isDownloadActive(kind)) {
            showNotice(R.string.anotherDownloadRunning, FeedbackKind.Info)
            return
        }

        if (url.isBlank()) {
            showNotice(R.string.assetsUrlEmpty, FeedbackKind.Warning)
            return
        }

        setDownloadState(kind, isLoading = true, progress = 0)

        val job = DownloadHelper(viewModelScope, url, file, object : DownloadHelper.DownloadListener {
            override fun onProgress(progress: Int) {
                updateProgress(kind, progress)
            }

            override fun onError(exception: Exception) {
                setDownloadState(kind, isLoading = false, progress = 0)
                if (kind == AssetKind.Antifilter) {
                    file.delete()
                }
                notice = AssetsNotice(
                    exception.message?.takeIf(String::isNotBlank) ?: app.getString(R.string.feedbackOperationFailed),
                    FeedbackKind.Error,
                )
                setAssetStatus()
            }

            override fun onComplete() {
                if (kind != AssetKind.Antifilter) {
                    setDownloadState(kind, isLoading = false, progress = 0)
                }
                when (kind) {
                    AssetKind.GeoIp -> {
                        settings.installedGeoIpSourceLabel = currentGeoProviderLabel()
                        settings.installedGeoIpSourceUrl = url.trim()
                    }

                    AssetKind.GeoSite -> {
                        settings.installedGeoSiteSourceLabel = currentGeoProviderLabel()
                        settings.installedGeoSiteSourceUrl = url.trim()
                    }

                    AssetKind.Antifilter -> {
                        installAntifilterTemp(
                            file = file,
                            sourceLabel = app.getString(R.string.assetsAntifilterSource),
                            sourceUrl = url.trim(),
                        )
                        return
                    }

                    AssetKind.XrayCore -> Unit
                }
                setAssetStatus()
            }
        }).start()
        assetJobs[kind] = job
        if (kind == AssetKind.Antifilter) {
            job.invokeOnCompletion { cause ->
                if (cause != null) file.delete()
            }
        }
    }

    private fun updateProgress(kind: AssetKind, progress: Int) {
        setDownloadState(kind, isLoading = true, progress = progress)
    }

    private fun setDownloadState(kind: AssetKind, isLoading: Boolean, progress: Int) {
        when (kind) {
            AssetKind.GeoIp -> geoIpState = geoIpState.copy(isLoading = isLoading, progress = progress)
            AssetKind.GeoSite -> geoSiteState = geoSiteState.copy(isLoading = isLoading, progress = progress)
            AssetKind.Antifilter -> antifilterState = antifilterState.copy(isLoading = isLoading, progress = progress)
            AssetKind.XrayCore -> xrayCoreState = xrayCoreState.copy(isLoading = isLoading, progress = progress)
        }
    }

    private fun isDownloadActive(kind: AssetKind): Boolean {
        return when (kind) {
            AssetKind.GeoIp -> geoIpState.isLoading
            AssetKind.GeoSite -> geoSiteState.isLoading
            AssetKind.Antifilter -> antifilterState.isLoading
            AssetKind.XrayCore -> xrayCoreState.isLoading
        }
    }

    private fun writeToFile(uri: Uri?, file: File, kind: AssetKind, cb: (() -> Unit)? = null) {
        if (uri == null || isDownloadActive(kind)) return
        setDownloadState(kind, isLoading = true, progress = 0)
        assetJobs[kind] = viewModelScope.launch {
            try {
                importAssetFromUri(app.contentResolver, uri, file)
                cb?.invoke()
                setAssetStatus()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                notice = AssetsNotice(
                    error.message?.takeIf(String::isNotBlank) ?: app.getString(R.string.feedbackOperationFailed),
                    FeedbackKind.Error,
                )
            } finally {
                if (assetJobs[kind] === currentCoroutineContext().job) {
                    setDownloadState(kind, isLoading = false, progress = 0)
                }
            }
        }
    }

    fun installAntifilterFromUri(uri: Uri?) {
        if (uri == null) return
        if (isDownloadActive(AssetKind.Antifilter)) return
        setDownloadState(AssetKind.Antifilter, isLoading = true, progress = 0)
        val tempFile = newAntifilterTempFile()
        assetJobs[AssetKind.Antifilter] = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        importAssetFromUri(app.contentResolver, uri, tempFile)
                        val job = currentCoroutineContext().job
                        Result.success(AntifilterHelper.installValidated(tempFile, antifilterFile()) {
                            job.ensureActive()
                        })
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Result.failure(error)
                    } finally {
                        tempFile.delete()
                    }
                }
                handleAntifilterInstallResult(
                    result = result,
                    sourceLabel = app.getString(R.string.assetsSourceLocalFile),
                    sourceUrl = LOCAL_ASSET_SOURCE_URL,
                )
            } finally {
                if (assetJobs[AssetKind.Antifilter] === currentCoroutineContext().job) {
                    setDownloadState(AssetKind.Antifilter, isLoading = false, progress = 0)
                }
            }
        }
    }

    private fun installAntifilterTemp(file: File, sourceLabel: String, sourceUrl: String) {
        assetJobs[AssetKind.Antifilter] = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        val job = currentCoroutineContext().job
                        Result.success(AntifilterHelper.installValidated(file, antifilterFile()) {
                            job.ensureActive()
                        })
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Result.failure(error)
                    } finally {
                        file.delete()
                    }
                }
                handleAntifilterInstallResult(result, sourceLabel, sourceUrl)
            } finally {
                if (assetJobs[AssetKind.Antifilter] === currentCoroutineContext().job) {
                    setDownloadState(AssetKind.Antifilter, isLoading = false, progress = 0)
                }
            }
        }
    }

    private fun handleAntifilterInstallResult(
        result: Result<Int>,
        sourceLabel: String,
        sourceUrl: String,
    ) {
        result.onSuccess { count ->
            settings.installedAntifilterSourceLabel = sourceLabel
            settings.installedAntifilterSourceUrl = sourceUrl
            settings.installedAntifilterRouteCount = count
            restartIfAntifilterEnabled()
        }.onFailure { error ->
            notice = AssetsNotice(
                error.message?.takeIf(String::isNotBlank) ?: app.getString(R.string.feedbackOperationFailed),
                FeedbackKind.Error,
            )
        }
        setAssetStatus()
    }

    private fun makeExeFile(file: File) {
        Shell.cmd("chown root:root ${file.absolutePath}").exec()
        Shell.cmd("chmod +x ${file.absolutePath}").exec()
    }

    private fun delete(file: File, cb: (() -> Unit)? = null) {
        val kind = when (file) {
            geoIpFile() -> AssetKind.GeoIp
            geoSiteFile() -> AssetKind.GeoSite
            antifilterFile() -> AssetKind.Antifilter
            else -> AssetKind.XrayCore
        }
        assetJobs.remove(kind)?.cancel()
        setDownloadState(kind, isLoading = false, progress = 0)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { file.delete() }
            cb?.invoke()
            setAssetStatus()
        }
    }

    private fun restartIfAntifilterEnabled() {
        if (settings.antifilterEnabled && TProxyService.isActive()) {
            TProxyService.restart(app)
        }
    }

    private fun currentGeoProviderLabel(): String {
        return when (settings.currentGeoResourcesProvider()) {
            Settings.GeoResourcesProvider.RunetFreedom -> app.getString(R.string.assetsGeoProviderRunetFreedom)
            Settings.GeoResourcesProvider.LoyalSoldier -> app.getString(R.string.assetsGeoProviderLoyalSoldier)
            Settings.GeoResourcesProvider.Custom -> app.getString(R.string.assetsGeoProviderCustom)
        }
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AssetsEditorViewModel(application) as T
            }
        }
    }
}

/** Shared by all local resource pickers; provider IO and commit never run on the main thread. */
internal suspend fun importAssetFromUri(resolver: ContentResolver, uri: Uri, target: File) {
    withContext(Dispatchers.IO) {
        replaceFileAtomically(target) { staged ->
            resolver.openInputStream(uri).use { input ->
                if (input == null) throw IOException("Could not open file")
                staged.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count == -1) break
                        output.write(buffer, 0, count)
                    }
                }
            }
            currentCoroutineContext().ensureActive()
        }
    }
}
