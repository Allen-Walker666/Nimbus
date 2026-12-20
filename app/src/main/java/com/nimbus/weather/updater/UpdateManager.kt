package com.nimbus.weather.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.local.WeatherPreferencesDataStore
import com.example.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(
        val progressPercent: Int,
        val downloadedMb: Float,
        val totalMb: Float,
    ) : DownloadState

    data class ReadyToInstall(val apkFile: File) : DownloadState
    data class Error(val message: String) : DownloadState
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val release: GitHubRelease,
        val latestVersion: String,
        val apkAsset: GitHubAsset,
    ) : UpdateCheckResult

    data object UpToDate : UpdateCheckResult
    data object SkippedThrottle : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

class UpdateManager(
    private val context: Context,
    private val dataStore: WeatherPreferencesDataStore,
) {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val json = NetworkModule.json

    suspend fun checkForUpdate(force: Boolean): UpdateCheckResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force) {
            val lastCheck = dataStore.getLastUpdateCheckMillis()
            if (lastCheck > 0L && now - lastCheck < CHECK_INTERVAL_MS) {
                return@withContext UpdateCheckResult.SkippedThrottle
            }
        }

        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Nimbus-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                dataStore.setLastUpdateCheckMillis(now)

                if (response.code == 404) {
                    return@withContext UpdateCheckResult.UpToDate
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error(
                        "Ошибка GitHub API: HTTP ${response.code}"
                    )
                }

                val bodyString = response.body?.string().orEmpty()
                if (bodyString.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Пустой ответ от GitHub Releases")
                }

                val release = json.decodeFromString(GitHubRelease.serializer(), bodyString)
                val remoteVersion = normalizeVersion(release.tag_name)
                val currentVersion = normalizeVersion(BuildConfig.VERSION_NAME)

                if (!isNewerVersion(remoteVersion, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate
                }

                val apkAsset = release.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                } ?: return@withContext UpdateCheckResult.Error(
                    "Найдена версия $remoteVersion, но APK-файл отсутствует в релизе"
                )

                val cleanedBody = cleanReleaseBody(release.body)
                val resolvedChangelog = if (cleanedBody.isNotBlank()) {
                    cleanedBody
                } else {
                    fetchRecentCommitChangelog().ifBlank {
                        "• Плановое обновление и исправление ошибок"
                    }
                }

                UpdateCheckResult.UpdateAvailable(
                    release = release.copy(body = resolvedChangelog),
                    latestVersion = remoteVersion,
                    apkAsset = apkAsset,
                )
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error(
                t.localizedMessage ?: "Не удалось проверить обновления"
            )
        }
    }

    private fun fetchRecentCommitChangelog(): String {
        return runCatching {
            val request = Request.Builder()
                .url(RECENT_COMMITS_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Nimbus-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use ""
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@use ""

                val commits = json.decodeFromString(
                    ListSerializer(GitHubCommitItem.serializer()),
                    body,
                )
                commits.mapNotNull { item ->
                    val firstLine = item.commit.message
                        .lineSequence()
                        .firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (firstLine.isBlank() || firstLine.contains("[skip ci]", ignoreCase = true)) {
                        null
                    } else {
                        "• $firstLine"
                    }
                }.take(5).joinToString("\n")
            }
        }.getOrDefault("")
    }

    fun downloadApk(asset: GitHubAsset): Flow<DownloadState> = flow {
        emit(DownloadState.Downloading(progressPercent = 0, downloadedMb = 0f, totalMb = 0f))
        try {
            val request = Request.Builder()
                .url(asset.browser_download_url)
                .header("User-Agent", "Nimbus-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    emit(DownloadState.Error("Ошибка загрузки APK: HTTP ${response.code}"))
                    return@flow
                }

                val body = response.body ?: run {
                    emit(DownloadState.Error("Пустой файл обновления"))
                    return@flow
                }

                val totalBytes = if (body.contentLength() > 0L) body.contentLength() else asset.size
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val targetFile = File(updatesDir, UPDATE_APK_NAME)
                if (targetFile.exists()) targetFile.delete()

                val tempFile = File(updatesDir, "$UPDATE_APK_NAME.part")
                if (tempFile.exists()) tempFile.delete()

                var downloadedBytes = 0L
                val buffer = ByteArray(16 * 1024)
                var lastEmitTime = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 100L) {
                                lastEmitTime = now
                                val percent = if (totalBytes > 0L) {
                                    ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                } else {
                                    0
                                }
                                emit(
                                    DownloadState.Downloading(
                                        progressPercent = percent,
                                        downloadedMb = downloadedBytes / BYTES_IN_MB,
                                        totalMb = (totalBytes.coerceAtLeast(downloadedBytes)) / BYTES_IN_MB,
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val actualSize = targetFile.length()
                if (actualSize <= MIN_VALID_APK_BYTES) {
                    targetFile.delete()
                    emit(
                        DownloadState.Error(
                            "Скачанный APK повреждён или слишком мал ($actualSize байт)"
                        )
                    )
                    return@flow
                }

                val finalSizeMb = actualSize / BYTES_IN_MB
                emit(DownloadState.Downloading(100, finalSizeMb, finalSizeMb))
                emit(DownloadState.ReadyToInstall(targetFile))
            }
        } catch (t: Throwable) {
            emit(
                DownloadState.Error(
                    t.localizedMessage ?: "Ошибка скачивания обновления"
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun installApk(apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= MIN_VALID_APK_BYTES) {
            return false
        }
        if (!canRequestPackageInstalls()) {
            openInstallPermissionSettings()
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(installIntent)
        return true
    }

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/Allen-Walker666/Nimbus/releases/latest"
        const val RECENT_COMMITS_URL =
            "https://api.github.com/repos/Allen-Walker666/Nimbus/commits?per_page=5"
        private const val UPDATE_APK_NAME = "Nimbus-update.apk"
        private const val MIN_VALID_APK_BYTES = 1_000_000L
        private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
        private const val BYTES_IN_MB = 1024f * 1024f

        private val COMPARE_URL_REGEX = Regex("""https?://github\.com/\S+/compare/\S+""", RegexOption.IGNORE_CASE)
        private val COMMIT_PREFIX_REGEX = Regex("""^(feat|fix|chore|refactor|docs|style|perf|test|build|ci)(\([^)]*\))?!?:\s*""", RegexOption.IGNORE_CASE)
        private val MARKDOWN_HEADING_REGEX = Regex("""^#{1,6}\s*""")
        private val LEADING_BULLET_REGEX = Regex("""^[•*\-]\s*""")

        fun parseChangelogBullets(rawBody: String): List<String> {
            if (rawBody.isBlank()) return emptyList()
            return rawBody.lineSequence()
                .mapNotNull { line ->
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) return@mapNotNull null
                    if (trimmed.contains("Full Changelog", ignoreCase = true) ||
                        trimmed.contains("compare/", ignoreCase = true) ||
                        trimmed.contains("[skip ci]", ignoreCase = true) ||
                        COMPARE_URL_REGEX.containsMatchIn(trimmed)
                    ) {
                        return@mapNotNull null
                    }
                    // Drop markdown headings like "### Что нового..." so dialog stays a clean bullet list
                    if (MARKDOWN_HEADING_REGEX.containsMatchIn(trimmed)) {
                        return@mapNotNull null
                    }
                    var cleaned = COMPARE_URL_REGEX.replace(trimmed, "")
                        .replace("**", "")
                        .replace("###", "")
                        .replace("##", "")
                        .trim()
                    cleaned = LEADING_BULLET_REGEX.replace(cleaned, "").trim()
                    cleaned = COMMIT_PREFIX_REGEX.replace(cleaned, "").trim()
                    cleaned = cleaned.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(java.util.Locale.forLanguageTag("ru-RU")) else ch.toString()
                    }
                    cleaned.takeIf { it.isNotBlank() }
                }
                .distinct()
                .toList()
        }

        fun cleanReleaseBody(rawBody: String): String {
            return parseChangelogBullets(rawBody).joinToString("\n") { "• $it" }
        }

        fun normalizeVersion(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
        }

        fun isNewerVersion(remote: String, current: String): Boolean {
            val remoteParts = normalizeVersion(remote)
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
            val currentParts = normalizeVersion(current)
                .split('.')
                .map { it.toIntOrNull() ?: 0 }

            val maxLen = maxOf(remoteParts.size, currentParts.size, 3)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }
    }
}
