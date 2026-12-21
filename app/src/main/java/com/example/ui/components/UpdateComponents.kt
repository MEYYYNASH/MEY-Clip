package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SignalWarn
import com.example.ui.theme.SmokedBase
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.update.AppUpdateManager
import com.example.update.ReleaseUpdateInfo
import java.io.File
import java.util.Locale

data class AppUpdateUiState(
    val repoSlug: String = "MEYYYNASH/MEY-Clip",
    val installedVersion: String = BuildConfig.VERSION_NAME,
    val isChecking: Boolean = false,
    val releaseInfo: ReleaseUpdateInfo? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedMb: Float = 0f,
    val totalMb: Float = 0f,
    val verifiedApkFile: File? = null,
    val verifiedSha256: String? = null,
    val shaStatusMessage: String? = null,
    val shaVerified: Boolean? = null,
    val signingStatusMessage: String? = null,
    val isSignatureCompatible: Boolean? = null,
    val errorMessage: String? = null
)

@Composable
fun GitHubReleaseUpdaterCard(
    state: AppUpdateUiState,
    onRepoChange: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadAndVerify: () -> Unit,
    onInstallApk: () -> Unit
) {
    val context = LocalContext.current

    SmokedGlassCard(elevated = true) {
        SectionHeader(
            title = "GitHub Releases App Updater",
            subtitle = "Installed v${state.installedVersion} • SHA-256 integrity verified",
            trailing = {
                val badgeText = when {
                    state.releaseInfo?.isUpdateAvailable == true -> "NEW ${state.releaseInfo.latestTag}"
                    state.releaseInfo != null -> "UP TO DATE"
                    else -> "v${state.installedVersion}"
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.releaseInfo?.isUpdateAvailable == true) SignalReady else TextDimmed
                )
            }
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.repoSlug,
            onValueChange = onRepoChange,
            label = { Text("GitHub Releases Repo (owner/repo)") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                color = TextPrimary
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ActivePillBg,
                unfocusedBorderColor = GlassBorder,
                focusedLabelColor = TextPrimary,
                unfocusedLabelColor = TextDimmed
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("github_repo_input")
        )

        Spacer(Modifier.height(10.dp))
        MonochromePillButton(
            text = if (state.isChecking) "Checking GitHub Releases..." else "Check for Update",
            icon = MeyIcons.Inspector,
            loading = state.isChecking,
            onClick = onCheckUpdates,
            modifier = Modifier.fillMaxWidth(),
            testTag = "check_update_button"
        )

        state.releaseInfo?.let { info ->
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SmokedBase.copy(alpha = 0.75f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = info.releaseTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = info.publishedAt,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextDimmed
                    )
                }

                Text(
                    text = info.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextDimmed,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )

                val expectedShaText = info.expectedSha256?.let {
                    "${it.take(16)}...${it.takeLast(12)} (${info.shaSourceLabel})"
                } ?: "No SHA-256 digest in release"
                Text(
                    text = "Expected SHA-256: $expectedShaText",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (info.expectedSha256 != null) SignalReady else SignalWarn
                )

                if (info.apkAssetName != null && info.apkDownloadUrl != null) {
                    val sizeMb = info.apkSizeBytes / (1024f * 1024f)
                    Text(
                        text = "APK: ${info.apkAssetName} (${String.format(Locale.US, "%.1f", sizeMb)} MB)",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }

            if (state.isDownloading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { state.downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = SignalReady,
                    trackColor = GlassSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = String.format(
                        Locale.US,
                        "Downloading & hashing... %.1f / %.1f MB (%d%%)",
                        state.downloadedMb,
                        state.totalMb,
                        (state.downloadProgress * 100).toInt()
                    ),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDimmed
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (info.apkDownloadUrl != null && state.verifiedApkFile == null) {
                    MonochromePillButton(
                        text = if (state.isDownloading) "Downloading..." else "Download & Verify SHA",
                        icon = MeyIcons.ExportDownload,
                        loading = state.isDownloading,
                        onClick = onDownloadAndVerify,
                        modifier = Modifier.weight(1f),
                        testTag = "download_verify_apk_button"
                    )
                } else if (state.verifiedApkFile != null && state.shaVerified == true) {
                    MonochromePillButton(
                        text = "Install APK (Official)",
                        icon = MeyIcons.Check,
                        onClick = onInstallApk,
                        modifier = Modifier.weight(1f),
                        testTag = "install_verified_apk_button"
                    )
                }

                MonochromePillButton(
                    text = "Release Page",
                    icon = MeyIcons.Share,
                    secondary = true,
                    onClick = { AppUpdateManager.openReleasePage(context, info.htmlUrl) },
                    modifier = Modifier.weight(0.7f),
                    testTag = "open_github_release_button"
                )
            }
        }

        state.shaStatusMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = if (state.shaVerified == true) MeyIcons.Check else MeyIcons.KeyLock,
                    contentDescription = null,
                    tint = if (state.shaVerified == true) SignalReady else SignalWarn,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = msg,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.shaVerified == true) SignalReady else SignalWarn
                )
            }
        }

        state.signingStatusMessage?.let { certMsg ->
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = if (state.isSignatureCompatible != false) MeyIcons.Check else MeyIcons.KeyLock,
                    contentDescription = null,
                    tint = if (state.isSignatureCompatible != false) SignalReady else SignalDanger,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = certMsg,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isSignatureCompatible != false) SignalReady else SignalDanger
                )
            }
        }

        state.errorMessage?.let { err ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.labelMedium,
                color = SignalDanger
            )
        }
    }
}
