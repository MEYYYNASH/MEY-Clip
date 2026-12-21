package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MediaStorageHelper
import com.example.ui.components.AudioWaveformPlayer
import com.example.ui.components.MeyIcons
import com.example.ui.components.MonochromePillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmokedChip
import com.example.ui.components.SmokedGlassCard
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.AudioMasterState
import com.example.viewmodel.MeyStudioViewModel
import java.util.Locale

@Composable
fun AudioMasterScreen(
    state: AudioMasterState,
    viewModel: MeyStudioViewModel,
    availableWidthDp: Int
) {
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.pickVoiceTrackUri(it) }
    }

    val isTwoCol = availableWidthDp >= 720
    if (isTwoCol) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MixerChannelsCard(state, viewModel, onPickVoice = { audioPicker.launch(arrayOf("audio/*")) })
            }
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BundledSfxAuditionCard(state, viewModel)
                MasterOutputCard(state, viewModel)
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MixerChannelsCard(state, viewModel, onPickVoice = { audioPicker.launch(arrayOf("audio/*")) })
            BundledSfxAuditionCard(state, viewModel)
            MasterOutputCard(state, viewModel)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MixerChannelsCard(
    state: AudioMasterState,
    viewModel: MeyStudioViewModel,
    onPickVoice: () -> Unit
) {
    SmokedGlassCard(elevated = true) {
        SectionHeader(
            title = "-14 LUFS Audio Master Mixer",
            subtitle = "Voice + Looping Ambience + Impact SFX -> EBU R128"
        )
        Spacer(Modifier.height(12.dp))

        // Channel 1: Voice
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ch 1 • Voice: ${state.voiceLabel}", style = MaterialTheme.typography.labelLarge, color = TextPrimary, modifier = Modifier.weight(1f))
            Text("${(state.voiceVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MonochromePillButton(
                text = "Pick Audio",
                icon = MeyIcons.Folder,
                secondary = true,
                onClick = onPickVoice,
                modifier = Modifier.weight(1f)
            )
            if (state.voiceFile != null) {
                MonochromePillButton(
                    text = "Clear",
                    icon = MeyIcons.Trash,
                    secondary = true,
                    onClick = { viewModel.clearVoiceTrack() }
                )
            }
        }
        Slider(
            value = state.voiceVolume,
            onValueChange = { viewModel.updateAudioMixer(voiceVol = it) },
            valueRange = 0f..1.5f,
            colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg)
        )

        // Channel 2: Ambience
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Ch 2 • Looping Ambience", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Text("${(state.ambienceVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MediaStorageHelper.bundledSfxList.forEach { asset ->
                SmokedChip(
                    label = asset.title,
                    selected = state.ambienceAsset.id == asset.id,
                    onClick = { viewModel.updateAudioMixer(ambience = asset) }
                )
            }
        }
        Slider(
            value = state.ambienceVolume,
            onValueChange = { viewModel.updateAudioMixer(ambienceVol = it) },
            valueRange = 0f..1.2f,
            colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg)
        )

        // Channel 3: Impact SFX
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Ch 3 • Impact Sting SFX", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Text("${(state.impactVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmokedChip(
                label = "Off",
                selected = state.impactAsset == null,
                onClick = { viewModel.updateAudioMixer(clearImpact = true) }
            )
            MediaStorageHelper.bundledSfxList.filter { it.id != "ambience_night" }.forEach { asset ->
                SmokedChip(
                    label = asset.title,
                    selected = state.impactAsset?.id == asset.id,
                    onClick = { viewModel.updateAudioMixer(impact = asset) }
                )
            }
        }
        Slider(
            value = state.impactVolume,
            onValueChange = { viewModel.updateAudioMixer(impactVol = it) },
            valueRange = 0f..1.5f,
            colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg)
        )

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Mix Duration", style = MaterialTheme.typography.bodyMedium, color = TextDimmed)
            Text(String.format(Locale.US, "%.0fs", state.durationSec), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        }
        Slider(
            value = state.durationSec,
            onValueChange = { viewModel.updateAudioMixer(duration = it) },
            valueRange = 4f..60f,
            colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmokedChip(
                label = "Master .MP3",
                selected = state.exportMp3,
                onClick = { viewModel.updateAudioMixer(mp3 = true) },
                modifier = Modifier.weight(1f)
            )
            SmokedChip(
                label = "Master .WAV",
                selected = !state.exportMp3,
                onClick = { viewModel.updateAudioMixer(mp3 = false) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))
        MonochromePillButton(
            text = if (state.isMastering) "Normalizing -14 LUFS..." else "Master & Normalize (-14 LUFS)",
            icon = MeyIcons.AudioMaster,
            loading = state.isMastering,
            onClick = { viewModel.masterAudioMinus14Lufs() },
            modifier = Modifier.fillMaxWidth(),
            testTag = "master_audio_button"
        )

        state.statusMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = SignalReady)
        }
        state.errorMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = SignalDanger)
        }
    }
}

@Composable
private fun BundledSfxAuditionCard(
    state: AudioMasterState,
    viewModel: MeyStudioViewModel
) {
    val context = LocalContext.current
    SmokedGlassCard {
        SectionHeader(
            title = "Bundled Royalty-Free SFX",
            subtitle = "Pre-bundled horror, mystery & cinematic assets"
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MediaStorageHelper.bundledSfxList.forEach { asset ->
                val sfxFile = remember(asset.assetName) {
                    MediaStorageHelper.getSfxFile(context, asset.assetName)
                }
                AudioWaveformPlayer(
                    audioFile = sfxFile,
                    title = "${asset.title} (${asset.category} • ${asset.durationLabel})",
                    testTagPrefix = "sfx_${asset.id}"
                )
            }
        }
    }
}

@Composable
private fun MasterOutputCard(
    state: AudioMasterState,
    viewModel: MeyStudioViewModel
) {
    SmokedGlassCard {
        SectionHeader(
            title = "Mastered Output (-14 LUFS)",
            subtitle = state.masteredLufs?.let {
                "Verified EBU R128 Integrated: ${String.format(Locale.US, "%.1f LUFS", it)}"
            } ?: "Run mastering to preview normalized track"
        )
        Spacer(Modifier.height(10.dp))
        val file = state.masteredFile
        if (file != null && file.exists()) {
            AudioWaveformPlayer(
                audioFile = file,
                title = file.name,
                testTagPrefix = "mastered_player"
            )
            Spacer(Modifier.height(10.dp))
            MonochromePillButton(
                text = "Export Mastered Audio",
                icon = MeyIcons.ExportDownload,
                secondary = true,
                onClick = { viewModel.exportMasteredAudio() },
                modifier = Modifier.fillMaxWidth(),
                testTag = "export_mastered_button"
            )
        } else {
            Text(
                text = "Target: -14.0 LUFS • TP -1.0 dBFS • LRA 7 LU",
                style = MaterialTheme.typography.labelMedium,
                color = TextDimmed
            )
        }
    }
}
