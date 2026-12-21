package com.example.ui.screens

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.AudioWaveformPlayer
import com.example.ui.components.MeyIcons
import com.example.ui.components.MonochromePillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmokedChip
import com.example.ui.components.SmokedGlassCard
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.MeyStudioViewModel
import com.example.viewmodel.VoiceStudioState
import java.util.Locale

@Composable
fun VoiceStudioScreen(
    state: VoiceStudioState,
    viewModel: MeyStudioViewModel,
    availableWidthDp: Int,
    onNavigateToAudioMaster: () -> Unit
) {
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
                VoiceEditorCard(state, viewModel)
            }
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VoiceOutputAndSrtCard(state, viewModel, onNavigateToAudioMaster)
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
            VoiceEditorCard(state, viewModel)
            VoiceOutputAndSrtCard(state, viewModel, onNavigateToAudioMaster)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceEditorCard(
    state: VoiceStudioState,
    viewModel: MeyStudioViewModel
) {
    val voices = listOf("Kore", "Puck", "Aoede", "Charon", "Fenrir")

    SmokedGlassCard(elevated = true) {
        SectionHeader(
            title = "Khmer AI Voiceover Studio",
            subtitle = "Gemini 3.8 Flash TTS + free offline fallback & auto SRT"
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.scriptText,
            onValueChange = viewModel::updateVoiceScript,
            label = { Text("Khmer Script (Noto Sans Khmer)") },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = NotoSansKhmerFamily,
                color = TextPrimary
            ),
            minLines = 5,
            maxLines = 10,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ActivePillBg,
                unfocusedBorderColor = GlassBorder,
                focusedLabelColor = TextPrimary,
                unfocusedLabelColor = TextDimmed
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("khmer_voice_script_input")
        )

        Spacer(Modifier.height(12.dp))
        Text("Gemini TTS Voice Persona", style = MaterialTheme.typography.bodyMedium, color = TextDimmed)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            voices.forEach { voice ->
                SmokedChip(
                    label = voice,
                    selected = state.selectedVoice == voice,
                    onClick = { viewModel.selectVoicePreset(voice) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Playback Speed", style = MaterialTheme.typography.bodyMedium, color = TextDimmed)
            Text(
                String.format(Locale.US, "%.2fx", state.speed),
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }
        Slider(
            value = state.speed,
            onValueChange = { viewModel.setVoiceSpeed(it) },
            valueRange = 0.75f..1.50f,
            colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg)
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmokedChip(
                label = "Export .WAV",
                selected = !state.exportMp3,
                onClick = { viewModel.setVoiceExportMp3(false) },
                modifier = Modifier.weight(1f)
            )
            SmokedChip(
                label = "Export .MP3",
                selected = state.exportMp3,
                onClick = { viewModel.setVoiceExportMp3(true) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))
        MonochromePillButton(
            text = if (state.isSynthesizing) "Synthesizing..." else "Synthesize Voiceover + SRT",
            icon = MeyIcons.VoiceMic,
            loading = state.isSynthesizing,
            onClick = { viewModel.synthesizeVoiceover() },
            modifier = Modifier.fillMaxWidth(),
            testTag = "synthesize_voice_button"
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
private fun VoiceOutputAndSrtCard(
    state: VoiceStudioState,
    viewModel: MeyStudioViewModel,
    onNavigateToAudioMaster: () -> Unit
) {
    SmokedGlassCard {
        SectionHeader(
            title = "Waveform Preview & Subtitles",
            subtitle = state.engineUsed ?: "Synthesize audio to preview waveform & .srt timestamps"
        )
        Spacer(Modifier.height(12.dp))

        val audioFile = state.outputAudioFile
        if (audioFile != null && audioFile.exists()) {
            AudioWaveformPlayer(
                audioFile = audioFile,
                title = audioFile.name,
                testTagPrefix = "voice_waveform"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonochromePillButton(
                    text = "Save Audio + SRT",
                    icon = MeyIcons.ExportDownload,
                    secondary = true,
                    onClick = { viewModel.exportVoiceAndSrt() },
                    modifier = Modifier.weight(1f),
                    testTag = "export_voice_srt_button"
                )
                MonochromePillButton(
                    text = "Send to Master",
                    icon = MeyIcons.AudioMaster,
                    onClick = {
                        viewModel.sendVoiceToAudioMaster()
                        onNavigateToAudioMaster()
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "send_voice_master_button"
                )
            }
        } else {
            Text(
                text = "No synthesized voiceover yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextDimmed
            )
        }

        if (state.srtContent.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                androidx.compose.material3.Icon(
                    imageVector = MeyIcons.Subtitles,
                    contentDescription = null,
                    tint = TextDimmed
                )
                Text("Generated .SRT Subtitles", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.srtContent,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = TextDimmed
            )
        }
    }
}
