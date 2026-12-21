package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.engine.VideoProbeInfo
import com.example.ui.components.MeyIcons
import com.example.ui.components.MonochromePillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmokedGlassCard
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SmokedDeep
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.InspectorState
import com.example.viewmodel.MeyStudioViewModel
import java.util.Locale

@Composable
fun InspectorScreen(
    state: InspectorState,
    viewModel: MeyStudioViewModel,
    availableWidthDp: Int,
    onSendFrameToCover: () -> Unit
) {
    val videoPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { viewModel.inspectVideoUri(it) }
    }

    val videoDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.inspectVideoUri(it) }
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
                    .weight(1.05f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ProbeMetricsCard(
                    state = state,
                    onPickGallery = {
                        videoPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onPickFile = { videoDocPicker.launch(arrayOf("video/*")) }
                )
            }
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FrameExtractorCard(state, viewModel, onSendFrameToCover)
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
            ProbeMetricsCard(
                state = state,
                onPickGallery = {
                    videoPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                onPickFile = { videoDocPicker.launch(arrayOf("video/*")) }
            )
            FrameExtractorCard(state, viewModel, onSendFrameToCover)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProbeMetricsCard(
    state: InspectorState,
    onPickGallery: () -> Unit,
    onPickFile: () -> Unit
) {
    SmokedGlassCard(elevated = true) {
        SectionHeader(
            title = "FFprobe & EBU R128 Inspector",
            subtitle = "Inspect codec, resolution, FPS, duration, size & LUFS"
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonochromePillButton(
                text = "Pick Video",
                icon = MeyIcons.Inspector,
                loading = state.isAnalyzing,
                onClick = onPickGallery,
                modifier = Modifier.weight(1f),
                testTag = "inspect_pick_gallery_button"
            )
            MonochromePillButton(
                text = "Browse MP4",
                icon = MeyIcons.Folder,
                secondary = true,
                enabled = !state.isAnalyzing,
                onClick = onPickFile,
                modifier = Modifier.weight(1f),
                testTag = "inspect_pick_file_button"
            )
        }

        state.statusMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = SignalReady)
        }
        state.errorMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = SignalDanger)
        }

        state.probeInfo?.let { info ->
            Spacer(Modifier.height(14.dp))
            BentoMetricsGrid(info)
        }
    }
}

@Composable
private fun BentoMetricsGrid(info: VideoProbeInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = info.fileName,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("CODEC", info.codec.uppercase(Locale.US), Modifier.weight(1f))
            MetricTile("RESOLUTION", "${info.width}×${info.height}", Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("FPS", String.format(Locale.US, "%.2f", info.fps), Modifier.weight(1f))
            MetricTile("DURATION", String.format(Locale.US, "%.2fs", info.durationSec), Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val mb = info.sizeBytes / (1024.0 * 1024.0)
            MetricTile("SIZE", String.format(Locale.US, "%.2f MB", mb), Modifier.weight(1f))
            MetricTile(
                "LOUDNESS",
                info.integratedLufs?.let { String.format(Locale.US, "%.1f LUFS", it) } ?: "No Audio",
                Modifier.weight(1f)
            )
        }
        if (info.truePeakDb != null || info.lraLu != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    "TRUE PEAK",
                    info.truePeakDb?.let { String.format(Locale.US, "%.1f dBFS", it) } ?: "—",
                    Modifier.weight(1f)
                )
                MetricTile(
                    "LRA RANGE",
                    info.lraLu?.let { String.format(Locale.US, "%.1f LU", it) } ?: "—",
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurface)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextDimmed)
        Spacer(Modifier.height(4.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    }
}

@Composable
private fun FrameExtractorCard(
    state: InspectorState,
    viewModel: MeyStudioViewModel,
    onSendFrameToCover: () -> Unit
) {
    val maxDur = (state.probeInfo?.durationSec?.toFloat() ?: 10f).coerceAtLeast(1f)
    SmokedGlassCard {
        SectionHeader(
            title = "Full-Res PNG Frame Extractor",
            subtitle = "Scrub timestamp and capture a crisp lossless PNG"
        )
        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Timestamp", style = MaterialTheme.typography.bodyMedium, color = TextDimmed)
            Text(
                String.format(Locale.US, "%.2fs / %.2fs", state.timestampSec.coerceAtMost(maxDur), maxDur),
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }
        Slider(
            value = state.timestampSec.coerceIn(0f, maxDur),
            onValueChange = { viewModel.setInspectorTimestamp(it) },
            valueRange = 0f..maxDur,
            enabled = state.pickedVideoFile != null,
            colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg)
        )

        MonochromePillButton(
            text = if (state.isExtractingFrame) "Extracting PNG..." else "Extract Still PNG",
            icon = MeyIcons.ImagePicker,
            loading = state.isExtractingFrame,
            enabled = state.pickedVideoFile != null,
            onClick = { viewModel.extractStillPng() },
            modifier = Modifier.fillMaxWidth(),
            testTag = "extract_frame_button"
        )

        state.extractedFrameFile?.let { png ->
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SmokedDeep)
                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = png,
                    contentDescription = "Extracted video frame PNG",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonochromePillButton(
                    text = "Save PNG",
                    icon = MeyIcons.ExportDownload,
                    secondary = true,
                    onClick = { viewModel.saveExtractedPngToGallery() },
                    modifier = Modifier.weight(1f),
                    testTag = "save_png_button"
                )
                MonochromePillButton(
                    text = "Use in Cover",
                    icon = MeyIcons.CoverStage,
                    onClick = {
                        viewModel.useFileAsCoverImage(png, png.name)
                        onSendFrameToCover()
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "send_png_cover_button"
                )
            }
        }
    }
}
