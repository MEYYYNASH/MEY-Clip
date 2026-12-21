package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val digest: String? = null
)

data class ReleaseUpdateInfo(
    val installedVersion: String,
    val latestTag: String,
    val normalizedVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkAssetName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val expectedSha256: String?,
    val shaSourceLabel: String,
    val isUpdateAvailable: Boolean
)

data class SigningCompatibilityResult(
    val isCompatible: Boolean,
    val installedCertSha256: String?,
    val apkCertSha256: String?,
    val statusMessage: String
)

sealed class DownloadIntegrityResult {
    data class Verified(
        val file: File,
        val actualSha256: String,
        val expectedSha256: String?,
        val signingCompat: SigningCompatibilityResult? = null
    ) : DownloadIntegrityResult()
    data class IntegrityMismatch(val expectedSha256: String, val actualSha256: String) : DownloadIntegrityResult()
    data class Failed(val message: String) : DownloadIntegrityResult()
}

object AppUpdateManager {
    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun normalizeVersion(rawTag: String): String {
        return rawTag.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .trim()
    }

    /**
     * Compares dotted semantic versions like "1.2.0" vs "1.0.0" or "v1.2.5".
     * Returns > 0 if candidate > current, 0 if equal, < 0 if older.
     */
    fun compareSemVer(candidateRaw: String, currentRaw: String): Int {
        val a = normalizeVersion(candidateRaw).split('.').map { it.toIntOrNull() ?: 0 }
        val b = normalizeVersion(currentRaw).split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun parseSha256FromSumsFile(content: String, targetFileName: String): String? {
        val lines = content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
        for (line in lines) {
            val match = Regex("""^([A-Fa-f0-9]{64})\s+\*?(.+)$""").find(line) ?: continue
            val hash = match.groupValues[1].lowercase()
            val name = match.groupValues[2].trim()
            if (name == targetFileName || name.endsWith("/$targetFileName")) {
                return hash
            }
        }
        // Fallback: if single release-apk entry exists
        for (line in lines) {
            val match = Regex("""^([A-Fa-f0-9]{64})\s+\*?(.+-release\.apk)$""").find(line)
            if (match != null) return match.groupValues[1].lowercase()
        }
        return null
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun checkLatestRelease(
        repoSlug: String,
        installedVersion: String = BuildConfig.VERSION_NAME
    ): Result<ReleaseUpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanedRepo = repoSlug.trim().removePrefix("https://github.com/").trim('/')
            val release = fetchBestRelease(cleanedRepo)
                ?: error("No published GitHub releases found for $cleanedRepo")

            val apkAsset = release.assets.firstOrNull {
                it.name.endsWith("-release.apk", ignoreCase = true)
            } ?: release.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true)
            }

            val shaAsset = release.assets.firstOrNull {
                it.name.equals("SHA256SUMS.txt", ignoreCase = true) ||
                    it.name.endsWith(".sha256", ignoreCase = true)
            }

            var expectedSha: String? = null
            var shaSource = "Not provided in release"

            // 1. Check SHA256SUMS.txt asset uploaded by release-apk.yml
            if (apkAsset != null && shaAsset != null && shaAsset.browserDownloadUrl.isNotBlank()) {
                val sumsText = fetchTextUrl(shaAsset.browserDownloadUrl)
                if (sumsText != null) {
                    val parsed = parseSha256FromSumsFile(sumsText, apkAsset.name)
                    if (parsed != null) {
                        expectedSha = parsed
                        shaSource = shaAsset.name
                    }
                }
            }

            // 2. Fallback to GitHub asset native digest field ("sha256:<hex>")
            if (expectedSha == null && apkAsset?.digest != null) {
                val d = apkAsset.digest.removePrefix("sha256:").trim().lowercase()
                if (d.matches(Regex("^[a-f0-9]{64}$"))) {
                    expectedSha = d
                    shaSource = "GitHub Asset Digest"
                }
            }

            // 3. Fallback: inline SHA-256 in release body notes
            if (expectedSha == null) {
                val bodyMatch = Regex("""\b([A-Fa-f0-9]{64})\b""").find(release.body)
                if (bodyMatch != null) {
                    expectedSha = bodyMatch.groupValues[1].lowercase()
                    shaSource = "Release Notes"
                }
            }

            val normLatest = normalizeVersion(release.tagName)
            val isNewer = compareSemVer(normLatest, installedVersion) > 0

            ReleaseUpdateInfo(
                installedVersion = installedVersion,
                latestTag = release.tagName,
                normalizedVersion = normLatest,
                releaseTitle = release.name.ifBlank { "MEY-CLIP ${release.tagName}" },
                releaseNotes = release.body.ifBlank { "Signed MEY-CLIP release build." },
                publishedAt = release.publishedAt.take(10),
                htmlUrl = release.htmlUrl,
                apkAssetName = apkAsset?.name,
                apkDownloadUrl = apkAsset?.browserDownloadUrl,
                apkSizeBytes = apkAsset?.size ?: 0L,
                expectedSha256 = expectedSha,
                shaSourceLabel = shaSource,
                isUpdateAvailable = isNewer
            )
        }
    }

    private fun fetchBestRelease(repoSlug: String): GitHubReleaseDto? {
        val latestReq = Request.Builder()
            .url("https://api.github.com/repos/$repoSlug/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MEY-CLIP-Updater/${BuildConfig.VERSION_NAME}")
            .build()

        client.newCall(latestReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val body = resp.body?.string().orEmpty()
                if (body.isNotBlank()) return json.decodeFromString<GitHubReleaseDto>(body)
            }
        }

        val listReq = Request.Builder()
            .url("https://api.github.com/repos/$repoSlug/releases?per_page=10")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MEY-CLIP-Updater/${BuildConfig.VERSION_NAME}")
            .build()

        client.newCall(listReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("GitHub API HTTP ${resp.code}: ${resp.message}")
            }
            val body = resp.body?.string().orEmpty()
            val list = json.decodeFromString<List<GitHubReleaseDto>>(body)
            return list.firstOrNull { !it.draft }
        }
    }

    private fun fetchTextUrl(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MEY-CLIP-Updater/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        expectedSha256: String?,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progress: Float) -> Unit
    ): DownloadIntegrityResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.filesDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, fileName)
        val tempFile = File(updatesDir, "$fileName.part")

        try {
            val req = Request.Builder()
                .url(downloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "MEY-CLIP-Updater/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext DownloadIntegrityResult.Failed("Download failed (HTTP ${resp.code})")
                }
                val body = resp.body ?: return@withContext DownloadIntegrityResult.Failed("Empty APK stream")
                val total = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val fraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            onProgress(downloaded, total, fraction)
                        }
                    }
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!expectedSha256.isNullOrBlank()) {
                    val normalizedExpected = expectedSha256.trim().lowercase()
                    if (actualSha != normalizedExpected) {
                        tempFile.delete()
                        return@withContext DownloadIntegrityResult.IntegrityMismatch(
                            expectedSha256 = normalizedExpected,
                            actualSha256 = actualSha
                        )
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                val compat = verifyApkSigningCompatibility(context, targetFile)
                DownloadIntegrityResult.Verified(
                    file = targetFile,
                    actualSha256 = actualSha,
                    expectedSha256 = expectedSha256?.lowercase(),
                    signingCompat = compat
                )
            }
        } catch (e: Exception) {
            tempFile.delete()
            DownloadIntegrityResult.Failed(e.localizedMessage ?: "Download interrupted")
        }
    }

    @Suppress("DEPRECATION")
    fun verifyApkSigningCompatibility(context: Context, apkFile: File): SigningCompatibilityResult {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val installedPkg = pm.getPackageInfo(context.packageName, flags)
            val archivePkg = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return SigningCompatibilityResult(false, null, null, "Could not parse downloaded APK archive.")

            fun firstCertSha256(info: android.content.pm.PackageInfo): String? {
                val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val sInfo = info.signingInfo ?: return null
                    val signers = if (sInfo.hasMultipleSigners()) sInfo.apkContentsSigners else sInfo.signingCertificateHistory
                    signers?.firstOrNull()?.toByteArray()
                } else {
                    info.signatures?.firstOrNull()?.toByteArray()
                } ?: return null
                val md = MessageDigest.getInstance("SHA-256")
                return md.digest(sigBytes).joinToString("") { "%02x".format(it) }
            }

            val installedSha = firstCertSha256(installedPkg)
            val archiveSha = firstCertSha256(archivePkg)
            if (installedSha == null || archiveSha == null) {
                return SigningCompatibilityResult(true, installedSha, archiveSha, "Signing certificate check unavailable; letting installer verify.")
            }
            val matches = installedSha.equals(archiveSha, ignoreCase = true)
            if (matches) {
                SigningCompatibilityResult(
                    isCompatible = true,
                    installedCertSha256 = installedSha,
                    apkCertSha256 = archiveSha,
                    statusMessage = "APK signing certificate matches installed build (${archiveSha.take(12)}...)."
                )
            } else {
                SigningCompatibilityResult(
                    isCompatible = false,
                    installedCertSha256 = installedSha,
                    apkCertSha256 = archiveSha,
                    statusMessage = "Signing key mismatch (Installed ${installedSha.take(10)} vs APK ${archiveSha.take(10)}). Uninstall old app or configure permanent KEYSTORE_BASE64 in GitHub Secrets."
                )
            }
        }.getOrElse {
            SigningCompatibilityResult(true, null, null, "Signing check skipped: ${it.localizedMessage}")
        }
    }

    fun launchOfficialPackageInstaller(context: Context, apkFile: File): Result<Unit> {
        return runCatching {
            val certCheck = verifyApkSigningCompatibility(context, apkFile)
            if (!certCheck.isCompatible) {
                error(certCheck.statusMessage)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                error("Enable 'Install unknown apps' for MEY-CLIP, then tap Install APK again.")
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }
    }

    fun openReleasePage(context: Context, url: String) {
        if (url.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
