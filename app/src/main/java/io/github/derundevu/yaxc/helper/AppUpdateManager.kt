package io.github.derundevu.yaxc.helper

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.derundevu.yaxc.BuildConfig
import io.github.derundevu.yaxc.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateAsset(
    val name: String,
    val downloadUrl: String,
)

data class AppUpdateRelease(
    val versionName: String,
    val htmlUrl: String,
    val asset: AppUpdateAsset,
    val releaseNotes: String? = null,
)

data class AppUpdateUiState(
    val isChecking: Boolean = true,
    val isUpToDate: Boolean = false,
    val availableRelease: AppUpdateRelease? = null,
    val pendingVersion: String? = null,
    val isDownloading: Boolean = false,
    val isReadyToInstall: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val errorMessage: String? = null,
)

class AppUpdateManager(
    private val context: Context,
    private val settings: Settings,
    private val releasesUrl: String = RELEASES_LATEST_URL,
) {

    companion object {
        private const val RELEASES_LATEST_URL =
            "https://api.github.com/repos/derundevu/yaxc/releases/latest"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private val RELEASE_APK_FOOTER_MARKER =
            Regex("(?m)^(?:Not sure which APK to choose\\?|Signed APKs:|All APKs share versionCode:)")
        // Both activities can own a manager for the same persisted download.
        private val downloadMutex = Mutex()
    }

    private val downloadManager by lazy { context.getSystemService(DownloadManager::class.java) }

    var uiState by mutableStateOf(AppUpdateUiState())
        private set

    suspend fun refresh() {
        try {
            syncPendingDownloadState()
            uiState = uiState.copy(isChecking = true, errorMessage = null)

            val release = try {
                fetchLatestRelease()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                uiState = uiState.copy(
                    isChecking = false,
                    isUpToDate = false,
                    availableRelease = null,
                    errorMessage = error.message ?: "Update check failed",
                )
                return
            }

            syncPendingDownloadState()
            uiState = uiState.copy(
                isChecking = false,
                isUpToDate = release == null,
                availableRelease = release,
                errorMessage = if (release == null && uiState.errorMessage != null) null else uiState.errorMessage,
            )
        } catch (cancelled: CancellationException) {
            uiState = uiState.copy(isChecking = false)
            throw cancelled
        }
    }

    suspend fun startDownload(): Boolean = downloadMutex.withLock {
        val release = uiState.availableRelease ?: return@withLock false
        syncPendingDownloadStateLocked()
        if (settings.appUpdatePendingVersion == release.versionName) {
            if (uiState.isDownloading || uiState.isReadyToInstall) return@withLock true
        }

        clearPendingDownload(removeFromDownloadManager = true)
        // Commit the ID even if the activity stops while enqueue is in flight.
        withContext(Dispatchers.IO) {
            val request = DownloadManager.Request(Uri.parse(release.asset.downloadUrl))
                .setTitle("yaxc ${release.versionName}")
                .setDescription(release.asset.name)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setMimeType(APK_MIME_TYPE)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(
                    context,
                    Environment.DIRECTORY_DOWNLOADS,
                    release.asset.name,
                )
            withContext(NonCancellable) {
                val downloadId = downloadManager.enqueue(request)
                settings.appUpdateDownloadId = downloadId
                settings.appUpdatePendingVersion = release.versionName
            }
        }
        uiState = uiState.copy(
            pendingVersion = release.versionName,
            isDownloading = true,
            isReadyToInstall = false,
            downloadedBytes = 0L,
            totalBytes = null,
            errorMessage = null,
        )
        true
    }

    suspend fun syncPendingDownloadState() = downloadMutex.withLock {
        syncPendingDownloadStateLocked()
    }

    private suspend fun syncPendingDownloadStateLocked() {
        val pendingVersion = settings.appUpdatePendingVersion.takeIf { it.isNotBlank() }
        val downloadId = settings.appUpdateDownloadId
        if (pendingVersion != null && !isVersionNewer(pendingVersion, BuildConfig.VERSION_NAME)) {
            clearPendingDownload(removeFromDownloadManager = true)
            uiState = uiState.copy(
                pendingVersion = null,
                isDownloading = false,
                isReadyToInstall = false,
                downloadedBytes = 0L,
                totalBytes = null,
            )
            return
        }

        if (downloadId == 0L || pendingVersion == null) {
            clearPendingDownload(removeFromDownloadManager = downloadId != 0L)
            uiState = uiState.copy(
                pendingVersion = null,
                isDownloading = false,
                isReadyToInstall = false,
                downloadedBytes = 0L,
                totalBytes = null,
            )
            return
        }

        val download = withContext(Dispatchers.IO) { queryDownloadState(downloadId) }
        when (download.state) {
            DownloadState.Running -> {
                uiState = uiState.copy(
                    pendingVersion = pendingVersion,
                    isDownloading = true,
                    isReadyToInstall = false,
                    downloadedBytes = download.downloadedBytes,
                    totalBytes = download.totalBytes,
                )
            }

            DownloadState.Successful -> {
                uiState = uiState.copy(
                    pendingVersion = pendingVersion,
                    isDownloading = false,
                    isReadyToInstall = true,
                    downloadedBytes = download.downloadedBytes,
                    totalBytes = download.totalBytes,
                )
            }

            DownloadState.Missing,
            DownloadState.Failed,
            -> {
                clearPendingDownload(removeFromDownloadManager = download.state == DownloadState.Failed)
                uiState = uiState.copy(
                    pendingVersion = null,
                    isDownloading = false,
                    isReadyToInstall = false,
                    downloadedBytes = 0L,
                    totalBytes = null,
                )
            }
        }
    }

    suspend fun handleDownloadComplete(downloadId: Long) = downloadMutex.withLock {
        if (downloadId == 0L || downloadId != settings.appUpdateDownloadId) return@withLock
        syncPendingDownloadStateLocked()
    }

    suspend fun installDownloadedUpdate(): Intent? = downloadMutex.withLock {
        syncPendingDownloadStateLocked()
        if (!uiState.isReadyToInstall) return@withLock null
        val downloadId = settings.appUpdateDownloadId
        if (downloadId == 0L) return@withLock null
        val uri = withContext(Dispatchers.IO) {
            downloadManager.getUriForDownloadedFile(downloadId)
        } ?: return@withLock null
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private suspend fun fetchLatestRelease(): AppUpdateRelease? = withContext(Dispatchers.IO) {
        val connection = URL(releasesUrl).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "yaxc/${BuildConfig.VERSION_NAME}")
        connection.setRequestProperty("Connection", "close")

        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Update check failed: HTTP $code")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val payload = JSONObject(body)
            val versionName = payload.optString("tag_name")
                .ifBlank { payload.optString("name") }
                .trim()
                .removePrefix("v")

            if (versionName.isBlank() || !isVersionNewer(versionName, BuildConfig.VERSION_NAME)) {
                return@withContext null
            }

            val asset = selectBestAsset(payload.optJSONArray("assets"))
                ?: throw IllegalStateException("No compatible APK found in the latest release")

            AppUpdateRelease(
                versionName = versionName,
                htmlUrl = payload.optString("html_url"),
                asset = asset,
                releaseNotes = extractReleaseNotes(payload.optString("body")),
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun selectBestAsset(assets: JSONArray?): AppUpdateAsset? {
        if (assets == null) return null
        val assetList = buildList {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name").trim()
                val url = asset.optString("browser_download_url").trim()
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                    add(AppUpdateAsset(name = name, downloadUrl = url))
                }
            }
        }
        if (assetList.isEmpty()) return null

        val preferredAbis = Build.SUPPORTED_ABIS.mapNotNull(::normalizeAbi)
        preferredAbis.forEach { abi ->
            val token = Regex("(^|[^a-z0-9_])${Regex.escape(abi)}([^a-z0-9_]|$)", RegexOption.IGNORE_CASE)
            assetList.firstOrNull { token.containsMatchIn(it.name) }?.let { return it }
        }
        return null
    }

    private fun extractReleaseNotes(rawBody: String): String? {
        val normalized = rawBody.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return null
        val footerStart = RELEASE_APK_FOOTER_MARKER.find(normalized)?.range?.first
        val content = if (footerStart != null) normalized.substring(0, footerStart).trim() else normalized
        return content.takeIf { it.isNotEmpty() }
    }

    private fun queryDownloadState(downloadId: Long): DownloadSnapshot {
        val cursor = downloadManager.query(
            DownloadManager.Query().setFilterById(downloadId)
        ) ?: return DownloadSnapshot(DownloadState.Missing)

        cursor.use {
            if (!it.moveToFirst()) return DownloadSnapshot(DownloadState.Missing)
            val state = when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_PENDING,
                DownloadManager.STATUS_RUNNING,
                DownloadManager.STATUS_PAUSED,
                -> DownloadState.Running

                DownloadManager.STATUS_SUCCESSFUL -> DownloadState.Successful
                DownloadManager.STATUS_FAILED -> DownloadState.Failed
                else -> DownloadState.Missing
            }
            return DownloadSnapshot(
                state = state,
                downloadedBytes = it.getLong(
                    it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                ).coerceAtLeast(0L),
                totalBytes = it.getLong(
                    it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                ).takeIf { total -> total > 0L },
            )
        }
    }

    private suspend fun clearPendingDownload(removeFromDownloadManager: Boolean = false) {
        val downloadId = settings.appUpdateDownloadId
        if (removeFromDownloadManager && downloadId != 0L) {
            withContext(Dispatchers.IO) {
                runCatching { downloadManager.remove(downloadId) }
            }
        }
        settings.appUpdateDownloadId = 0L
        settings.appUpdatePendingVersion = ""
    }

    private fun normalizeAbi(abi: String): String? {
        return when {
            abi.contains("arm64", ignoreCase = true) -> "arm64-v8a"
            abi.contains("armeabi", ignoreCase = true) -> "armeabi-v7a"
            abi.contains("x86_64", ignoreCase = true) -> "x86_64"
            abi.equals("x86", ignoreCase = true) -> "x86"
            else -> null
        }
    }

    private data class DownloadSnapshot(
        val state: DownloadState,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long? = null,
    )

    private enum class DownloadState {
        Running,
        Successful,
        Failed,
        Missing,
    }
}

internal fun isVersionNewer(candidate: String, current: String): Boolean {
    val left = parseVersionParts(candidate) ?: return false
    val right = parseVersionParts(current) ?: return false
    val maxSize = maxOf(left.size, right.size)
    for (index in 0 until maxSize) {
        val leftPart = left.getOrElse(index) { "0" }
        val rightPart = right.getOrElse(index) { "0" }
        if (leftPart.length != rightPart.length) return leftPart.length > rightPart.length
        if (leftPart != rightPart) return leftPart > rightPart
    }
    return false
}

private fun parseVersionParts(version: String): List<String>? {
    val core = version.trim().removePrefix("v").substringBefore('-').substringBefore('+')
    val parts = core.split('.')
    if (parts.any { it.isEmpty() || it.any { char -> char !in '0'..'9' } }) return null
    return parts.map { it.trimStart('0').ifEmpty { "0" } }
}
