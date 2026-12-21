package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppUpdateUiState
import com.example.ui.components.GitHubReleaseUpdaterCard
import com.example.ui.components.MeyIcons
import com.example.ui.components.MonochromePillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmokedGlassCard
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.MeyStudioViewModel
import com.example.viewmodel.SettingsState

@Composable
fun SettingsScreen(
    state: SettingsState,
    updateState: AppUpdateUiState,
    viewModel: MeyStudioViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showKey by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setOutputFolderUri(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GitHubReleaseUpdaterCard(
            state = updateState,
            onRepoChange = viewModel::updateGithubRepo,
            onCheckUpdates = viewModel::checkForAppUpdates,
            onDownloadAndVerify = viewModel::downloadAndVerifyUpdate,
            onInstallApk = viewModel::installVerifiedApk
        )

        SmokedGlassCard(elevated = true) {
            SectionHeader(
                title = "Encrypted GEMINI_API_KEY (Optional)",
                subtitle = "Animation engine runs 100% offline. Key is only for optional Story/Voice tabs."
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.apiKeyInput,
                onValueChange = viewModel::updateApiKeyInput,
                label = { Text("Gemini API Key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { showKey = !showKey },
                        modifier = Modifier.testTag("toggle_api_key_visibility")
                    ) {
                        Icon(
                            imageVector = if (showKey) MeyIcons.EyeClosed else MeyIcons.EyeOpen,
                            contentDescription = if (showKey) "Hide API Key" else "Show API Key",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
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
                    .testTag("gemini_api_key_input")
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonochromePillButton(
                    text = "Save Key",
                    icon = MeyIcons.Check,
                    onClick = { viewModel.saveApiKey() },
                    modifier = Modifier.weight(1f),
                    testTag = "save_api_key_button"
                )
                MonochromePillButton(
                    text = if (state.isTestingKey) "Testing..." else "Test API Key",
                    icon = MeyIcons.KeyLock,
                    loading = state.isTestingKey,
                    secondary = true,
                    onClick = { viewModel.testApiKey() },
                    modifier = Modifier.weight(1f),
                    testTag = "test_api_key_button"
                )
            }

            if (state.isKeySaved) {
                Spacer(Modifier.height(8.dp))
                MonochromePillButton(
                    text = "Clear Saved Key",
                    icon = MeyIcons.Trash,
                    secondary = true,
                    onClick = { viewModel.clearApiKey() },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            state.keyTestResult?.let { msg ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (state.keyTestSuccess) {
                        true -> SignalReady
                        false -> SignalDanger
                        null -> TextDimmed
                    }
                )
            }
        }

        SmokedGlassCard {
            SectionHeader(
                title = "Output Directory (SAF / MediaStore)",
                subtitle = "Active destination: ${state.outputFolderLabel}"
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonochromePillButton(
                    text = "Select SAF Folder",
                    icon = MeyIcons.Folder,
                    onClick = { folderPicker.launch(null) },
                    modifier = Modifier.weight(1f),
                    testTag = "select_output_folder_button"
                )
                MonochromePillButton(
                    text = "Default MediaStore",
                    icon = MeyIcons.ExportDownload,
                    secondary = true,
                    onClick = { viewModel.resetOutputFolderDefault() },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SmokedGlassCard {
            SectionHeader(
                title = "MEY-CLIP v1.3.0 Runtime Stack",
                subtitle = "Offline 3D+2D studio & GitHub Releases updater"
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "• Native Offline Animation: ICU Khmer word segmentation, 3D prop gaze/IK tracking, 0.34s pose blends & cam3d\n" +
                    "• Local Video Encoder: 540p fast shot preview & 1080x1920 @ 30fps MediaCodec H.264 + MediaMuxer\n" +
                    "• SoundReal FFmpegKit: Waveform beat-sync, voice ducking, multi-beat adelay foley & -14 LUFS\n" +
                    "• Room Local DB: Offline animation project storage & duplication\n" +
                    "• GitHub Releases Updater: SemVer + SHA-256 + APK signing certificate verifier",
                style = MaterialTheme.typography.bodyMedium,
                color = TextDimmed
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}
