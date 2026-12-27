package com.wavelock.update

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.wavelock.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val notes: String,
    val releasePageUrl: String
)

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

/**
 * Zero-cost GitHub Releases OTA updater, in-app APK downloader/installer, and developer
 * contact/share helper backed directly by `https://github.com/Noname24-bot/WaveLock`.
 */
object WaveLockUpdateChecker {

    const val GITHUB_OWNER = "Noname24-bot"
    const val GITHUB_REPO = "WaveLock"
    const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val GITHUB_RELEASES_URL = "$GITHUB_REPO_URL/releases/latest"
    const val GITHUB_LATEST_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    const val DEVELOPER_NAME = "Thisum XXX"
    const val DEVELOPER_CONTACT = "0720676810"
    const val DEVELOPER_WHATSAPP_URL = "https://wa.me/94720676810"

    private val TAG_NAME_REGEX = Regex(""""tag_name"\s*:\s*"([^"\\]*(?:\\.[^"\\]*)*)"""")
    private val HTML_URL_REGEX = Regex(""""html_url"\s*:\s*"([^"\\]*(?:\\.[^"\\]*)*)"""")
    private val DRAFT_TRUE_REGEX = Regex(""""draft"\s*:\s*true\b""")
    private val PRERELEASE_TRUE_REGEX = Regex(""""prerelease"\s*:\s*true\b""")
    private val BODY_REGEX = Regex(""""body"\s*:\s*"([^"\\]*(?:\\.[^"\\]*)*)"""")
    private val ASSET_URL_REGEX = Regex(""""browser_download_url"\s*:\s*"([^"\\]*(?:\\.[^"\\]*)*)"""")
    private val ASSET_SIZE_REGEX = Regex(""""size"\s*:\s*(\d+)""")
    private val VERSION_NUMBER_REGEX = Regex("""\d+(?:\.\d+)*""")

    /**
     * Compares dotted semantic versions (e.g. `v1.10` > `v1.2`, `1.2.1` > `1.2`).
     */
    fun isVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = extractVersionParts(remoteVersion)
        val currentParts = extractVersionParts(currentVersion)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun extractVersionParts(raw: String): List<Int> {
        val match = VERSION_NUMBER_REGEX.find(raw.trim())?.value ?: return emptyList()
        return match.split('.').mapNotNull { it.toIntOrNull() }
    }

    /**
     * Parses a GitHub Releases `/releases/latest` JSON payload without Android-only
     * `org.json` dependencies so it runs identically on Android and JVM unit tests.
     */
    fun parseGitHubReleaseJson(
        rawJson: String,
        currentVersionName: String
    ): AppUpdateInfo? {
        if (rawJson.isBlank()) return null

        val assetsIdx = rawJson.indexOf("\"assets\"")
        val headerSection = if (assetsIdx > 0) rawJson.substring(0, assetsIdx) else rawJson
        val assetsSection = if (assetsIdx > 0) rawJson.substring(assetsIdx) else rawJson

        if (DRAFT_TRUE_REGEX.containsMatchIn(headerSection)) return null
        if (PRERELEASE_TRUE_REGEX.containsMatchIn(headerSection)) return null

        val tagName = TAG_NAME_REGEX.find(headerSection)?.groupValues?.getOrNull(1)
            ?.unescapeJson()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val cleanVersion = VERSION_NUMBER_REGEX.find(tagName)?.value
            ?: tagName.removePrefix("v").removePrefix("V").trim()

        if (!isVersionNewer(cleanVersion, currentVersionName)) return null

        val apkMatch = ASSET_URL_REGEX.findAll(assetsSection).firstOrNull { match ->
            val candidateUrl = match.groupValues.getOrNull(1)?.unescapeJson().orEmpty()
            candidateUrl.startsWith("https://") &&
                candidateUrl.substringBefore('?').endsWith(".apk", ignoreCase = true)
        } ?: return null

        val apkUrl = apkMatch.groupValues[1].unescapeJson()

        // Locate nearest `"size": N` appearing right before `browser_download_url` inside the asset object
        val lookbackStart = (apkMatch.range.first - 600).coerceAtLeast(0)
        val lookbackSlice = assetsSection.substring(lookbackStart, apkMatch.range.first)
        val apkSizeBytes = ASSET_SIZE_REGEX.findAll(lookbackSlice)
            .lastOrNull()
            ?.groupValues?.getOrNull(1)
            ?.toLongOrNull()
            ?: 0L

        val releasePageUrl = HTML_URL_REGEX.find(headerSection)?.groupValues?.getOrNull(1)
            ?.unescapeJson()
            ?.takeIf { it.startsWith("https://") }
            ?: GITHUB_RELEASES_URL

        // Release body can appear after assets array in GitHub's payload, so scan after assets or full JSON
        val rawBody = BODY_REGEX.findAll(rawJson)
            .lastOrNull()
            ?.groupValues?.getOrNull(1)
            ?.unescapeJson()
            ?.cleanReleaseNotes()
            ?.takeIf { it.isNotBlank() }
            ?: "New free WaveLock v$cleanVersion update is ready to install."

        return AppUpdateInfo(
            tagName = tagName,
            versionName = cleanVersion,
            apkUrl = apkUrl,
            apkSizeBytes = apkSizeBytes,
            notes = rawBody,
            releasePageUrl = releasePageUrl
        )
    }

    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): AppUpdateInfo? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(GITHUB_LATEST_API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "WaveLock-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseGitHubReleaseJson(body, currentVersionName)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Downloads the GitHub Release APK asset directly into app cache (`updates/`)
     * while following HTTPS redirects across `github.com` -> `release-assets.githubusercontent.com`.
     */
    suspend fun downloadApkToCache(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progress: Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        if (!update.apkUrl.startsWith("https://")) return@withContext null
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous cached updates to save storage
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

        val safeVer = update.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val tempFile = File(updatesDir, "WaveLock-v$safeVer.apk.tmp")
        val finalFile = File(updatesDir, "WaveLock-v$safeVer.apk")

        var currentUrl = update.apkUrl
        var conn: HttpURLConnection? = null
        try {
            var hops = 0
            while (hops < 6) {
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 10_000
                    readTimeout = 20_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "WaveLock-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location") ?: return@withContext null
                    val nextUrl = URL(URL(currentUrl), loc).toString()
                    if (!nextUrl.startsWith("https://")) return@withContext null
                    currentUrl = nextUrl
                    hops++
                    continue
                }
                if (code !in 200..299) return@withContext null
                break
            }

            val activeConn = conn ?: return@withContext null
            val contentLength = activeConn.contentLengthLong.takeIf { it > 0L }
                ?: update.apkSizeBytes
            var downloaded = 0L
            var lastEmit = 0L

            activeConn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 80L || (contentLength > 0L && downloaded >= contentLength)) {
                            lastEmit = now
                            val fraction = if (contentLength > 0L) {
                                (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0.5f
                            }
                            onProgress(downloaded, contentLength, fraction)
                        }
                    }
                    output.flush()
                }
            }

            if (!isValidApkFile(tempFile)) {
                runCatching { tempFile.delete() }
                return@withContext null
            }

            if (finalFile.exists()) finalFile.delete()
            val target = if (tempFile.renameTo(finalFile)) finalFile else tempFile
            onProgress(target.length(), target.length(), 1f)
            target
        } catch (_: Exception) {
            runCatching { tempFile.delete() }
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 100_000L) return false
        return runCatching {
            val header = ByteArray(4)
            file.inputStream().use { it.read(header) == 4 } &&
                header[0] == 0x50.toByte() && // 'P'
                header[1] == 0x4B.toByte() && // 'K'
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }.getOrDefault(false)
    }

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openUnknownSourcesSettings(context: Context) {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun launchApkInstall(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FAILED
        if (!canInstallPackages(context)) return InstallLaunchResult.NEEDS_PERMISSION
        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        }.getOrElse { InstallLaunchResult.FAILED }
    }

    fun openUrl(context: Context, url: String) {
        val safeUrl = if (url.startsWith("https://")) url else GITHUB_RELEASES_URL
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun dialDeveloper(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$DEVELOPER_CONTACT"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openWhatsApp(context: Context) {
        openUrl(context, DEVELOPER_WHATSAPP_URL)
    }

    fun copyDeveloperContact(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        cm.setPrimaryClip(ClipData.newPlainText("WaveLock Developer Contact", DEVELOPER_CONTACT))
        true
    }.getOrDefault(false)

    fun shareApp(context: Context) {
        val shareText = "WaveLock (100% Free) by $DEVELOPER_NAME — Smart 4G/5G Signal Band Lock for Dialog, SLT-Mobitel, Hutch & Airtel.\nDownload free from GitHub:\n$GITHUB_RELEASES_URL"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "WaveLock — Free 4G/5G Band Lock")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Share WaveLock").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    private fun String.unescapeJson(): String =
        replace("\\/", "/")
            .replace("\\\"", "\"")
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\\t", " ")
            .trim()

    private fun String.cleanReleaseNotes(): String {
        return lineSequence()
            .map {
                it.trim()
                    .replace("**", "")
                    .replace("`", "")
                    .removePrefix("###")
                    .removePrefix("##")
                    .removePrefix("#")
                    .removePrefix("-")
                    .removePrefix("*")
                    .trim()
            }
            .filter { it.isNotBlank() && it != "---" }
            .take(4)
            .joinToString(" · ")
            .take(220)
    }
}
