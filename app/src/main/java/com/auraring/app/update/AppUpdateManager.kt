package com.auraring.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.auraring.app.data.RingLocalStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val version: String,
    val tagName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkName: String,
    val sizeBytes: Long
)

sealed class AppUpdateState {
    data object Idle : AppUpdateState()
    data object Checking : AppUpdateState()
    data class Available(val release: ReleaseInfo) : AppUpdateState()
    data class Downloading(
        val release: ReleaseInfo,
        val progress: Float,
        val downloadedMb: Float,
        val totalMb: Float
    ) : AppUpdateState()
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File) : AppUpdateState()
    data class NeedsInstallPermission(val release: ReleaseInfo) : AppUpdateState()
    data class UpToDate(val currentVersion: String) : AppUpdateState()
    data class Error(val message: String, val release: ReleaseInfo? = null) : AppUpdateState()
}

class AppUpdateManager(
    private val context: Context,
    private val store: RingLocalStore
) {
    private val latestReleaseApi = "https://api.github.com/repos/2738720/AuraRing/releases/latest"

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    fun getCurrentVersionName(): String {
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    suspend fun checkForUpdates(manual: Boolean) {
        if (!manual && !store.isAutoUpdateCheckEnabled()) return
        if (_state.value is AppUpdateState.Downloading) return

        if (manual) {
            _state.value = AppUpdateState.Checking
        }

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(latestReleaseApi).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "AuraRing-Android/${getCurrentVersionName()}")
                    connectTimeout = 8_000
                    readTimeout = 10_000
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        throw IllegalStateException("GitHub returned HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseLatestRelease(body)
                } finally {
                    conn.disconnect()
                }
            }
        }

        result.onSuccess { release ->
            val current = getCurrentVersionName()
            if (release != null && compareVersions(release.version, current) > 0) {
                if (!manual && store.getSkippedUpdateVersion() == release.version) {
                    _state.value = AppUpdateState.Idle
                } else {
                    _state.value = AppUpdateState.Available(release)
                }
            } else if (manual) {
                _state.value = AppUpdateState.UpToDate(current)
            }
        }.onFailure { err ->
            if (manual) {
                _state.value = AppUpdateState.Error(
                    err.message ?: "Unable to reach GitHub Releases."
                )
            }
        }
    }

    suspend fun downloadAndInstall(release: ReleaseInfo) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            _state.value = AppUpdateState.NeedsInstallPermission(release)
            return
        }

        _state.value = AppUpdateState.Downloading(
            release = release,
            progress = 0f,
            downloadedMb = 0f,
            totalMb = release.sizeBytes / (1024f * 1024f)
        )

        val downloadResult = withContext(Dispatchers.IO) {
            runCatching {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { it.delete() }
                val destFile = File(updatesDir, release.apkName)

                val conn = openFollowingRedirects(release.apkUrl)
                try {
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
                    val totalMb = total.coerceAtLeast(1L) / (1024f * 1024f)
                    var downloaded = 0L
                    var lastEmit = 0L

                    conn.inputStream.use { input ->
                        FileOutputStream(destFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                output.write(buf, 0, n)
                                downloaded += n
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 120L || downloaded >= total) {
                                    lastEmit = now
                                    val progress = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
                                    _state.value = AppUpdateState.Downloading(
                                        release = release,
                                        progress = progress,
                                        downloadedMb = downloaded / (1024f * 1024f),
                                        totalMb = totalMb
                                    )
                                }
                            }
                        }
                    }
                    destFile
                } finally {
                    conn.disconnect()
                }
            }
        }

        downloadResult.onSuccess { file ->
            _state.value = AppUpdateState.ReadyToInstall(release, file)
            launchInstaller(file)
        }.onFailure { err ->
            _state.value = AppUpdateState.Error(
                message = err.message ?: "Failed to download update.",
                release = release
            )
        }
    }

    fun launchInstaller(apkFile: File) {
        if (!apkFile.exists()) {
            _state.value = AppUpdateState.Error("Downloaded APK not found.")
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun skipVersion(version: String) {
        store.setSkippedUpdateVersion(version)
        _state.value = AppUpdateState.Idle
    }

    fun postponeUpdate() {
        _state.value = AppUpdateState.Idle
    }

    fun dismiss() {
        _state.value = AppUpdateState.Idle
    }

    private fun parseLatestRelease(json: String): ReleaseInfo? {
        val obj = JSONObject(json)
        if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) return null
        val tag = obj.optString("tag_name", "").trim()
        if (tag.isBlank()) return null
        val version = tag.removePrefix("v").removePrefix("V")
        val notes = obj.optString("body", "").trim()
        val assets = obj.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name", "")
            val url = a.optString("browser_download_url", "")
            val size = a.optLong("size", 0L)
            if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                return ReleaseInfo(
                    version = version,
                    tagName = tag,
                    releaseNotes = notes,
                    apkUrl = url,
                    apkName = name,
                    sizeBytes = size
                )
            }
        }
        return null
    }

    private fun openFollowingRedirects(urlStr: String, depth: Int = 0): HttpURLConnection {
        if (depth > 5) throw IllegalStateException("Too many redirects")
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "AuraRing-Android/${getCurrentVersionName()}")
            connectTimeout = 10_000
            readTimeout = 30_000
        }
        val code = conn.responseCode
        if (code in listOf(301, 302, 303, 307, 308)) {
            val loc = conn.getHeaderField("Location")
            conn.disconnect()
            if (loc.isNullOrBlank()) throw IllegalStateException("Redirect missing Location")
            return openFollowingRedirects(loc, depth + 1)
        }
        if (code !in 200..299) {
            conn.disconnect()
            throw IllegalStateException("Download failed with HTTP $code")
        }
        return conn
    }

    internal fun compareVersions(remote: String, local: String): Int {
        val rParts = remote.substringBefore("-").split(".").mapNotNull { it.toIntOrNull() }
        val lParts = local.substringBefore("-").split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}
