package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.MediaStorageHelper
import com.example.engine.KhmerSceneRenderer
import com.example.engine.VillageScenePreset
import com.example.ui.components.FannedPresetDeck
import com.example.ui.components.FannedPresetItem
import com.example.ui.components.MeyIcons
import com.example.ui.components.MonochromePillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmokedChip
import com.example.ui.components.SmokedGlassCard
import com.example.ui.components.StageVideoPlayer
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderStrong
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.KoulenDisplayFamily
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SmokedBase
import com.example.ui.theme.SmokedDeep
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.CoverMode
import com.example.viewmodel.CoverStageState
import com.example.viewmodel.MeyStudioViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun CoverStageScreen(
    state: CoverStageState,
    viewModel: MeyStudioViewModel,
    availableWidthDp: Int
) {
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { viewModel.loadCoverImageFromUri(it) }
    }

    val videoMergePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.prependCoverToPickedVideo(it) }
    }

    val isExpandedBento = availableWidthDp >= 860
    val isMediumTwoCol = availableWidthDp in 600..859

    if (isExpandedBento) {
        // 3-Column Bento Workspace: Stage | Quick Matrix & Controls | Cascading Inspector & Fanned Deck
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
                StagePreviewCard(state = state, viewModel = viewModel)
            }
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CoverMatrixControlsCard(
                    state = state,
                    viewModel = viewModel,
                    onPickImage = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
            }
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CoverPresetAndExportCard(
                    state = state,
                    viewModel = viewModel,
                    onPickFullVideo = { videoMergePicker.launch(arrayOf("video/*")) }
                )
            }
        }
    } else if (isMediumTwoCol) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StagePreviewCard(state = state, viewModel = viewModel)
            }
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CoverMatrixControlsCard(
                    state = state,
                    viewModel = viewModel,
                    onPickImage = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                CoverPresetAndExportCard(
                    state = state,
                    viewModel = viewModel,
                    onPickFullVideo = { videoMergePicker.launch(arrayOf("video/*")) }
                )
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
            StagePreviewCard(state = state, viewModel = viewModel)
            CoverMatrixControlsCard(
                state = state,
                viewModel = viewModel,
                onPickImage = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )
            CoverPresetAndExportCard(
                state = state,
                viewModel = viewModel,
                onPickFullVideo = { videoMergePicker.launch(arrayOf("video/*")) }
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StagePreviewCard(
    state: CoverStageState,
    viewModel: MeyStudioViewModel
) {
    val activeVideo = state.mergedVideoFile ?: state.generatedCoverFile
    SmokedGlassCard(elevated = true) {
        SectionHeader(
            title = "9:16 Stage Preview",
            subtitle = if (activeVideo != null) {
                "Media3 Live Playback (${activeVideo.name})"
            } else if (state.mode == CoverMode.VECTOR_2D) {
                "2D Vector Canvas • 1080x1920 @ 30fps"
            } else {
                "Mode 2: Ken Burns + Mist + HarfBuzz"
            }
        )
        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 310.dp)
                .align(Alignment.CenterHorizontally)
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(18.dp))
                .background(SmokedDeep)
                .border(1.dp, GlassBorderStrong, RoundedCornerShape(18.dp))
        ) {
            if (activeVideo != null && activeVideo.exists()) {
                StageVideoPlayer(
                    videoFile = activeVideo,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (state.mode == CoverMode.VECTOR_2D) {
                Live2DScenePreview(
                    preset = state.selectedPreset,
                    khmerTitle = state.khmerTitle,
                    useKoulen = state.useKoulenFont
                )
            } else {
                Mode2ImagePreview(state = state)
            }
        }

        if (state.isRendering) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { state.renderProgress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = ActivePillBg,
                trackColor = GlassSurface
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
    }
}

@Composable
private fun Live2DScenePreview(
    preset: VillageScenePreset,
    khmerTitle: String,
    useKoulen: Boolean
) {
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(preset) {
        while (true) {
            progress = (progress + 0.015f) % 1f
            delay(45L)
        }
    }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(preset, progress) {
        previewBitmap = KhmerSceneRenderer.renderPreviewBitmap(preset, progress, 360, 640)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        previewBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "2D Cambodian folklore animation preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (khmerTitle.isNotBlank()) {
            Text(
                text = khmerTitle,
                fontFamily = if (useKoulen) KoulenDisplayFamily else NotoSansKhmerFamily,
                fontSize = 20.sp,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 28.dp)
                    .background(SmokedBase.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun Mode2ImagePreview(state: CoverStageState) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (state.selectedImageFile != null) {
            AsyncImage(
                model = state.selectedImageFile,
                contentDescription = "Selected cover image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (state.khmerTitle.isNotBlank()) {
                Text(
                    text = state.khmerTitle,
                    fontFamily = if (state.useKoulenFont) KoulenDisplayFamily else NotoSansKhmerFamily,
                    fontSize = 20.sp,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(18.dp)
                        .background(SmokedBase.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = MeyIcons.ImagePicker,
                    contentDescription = null,
                    tint = TextDimmed,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "Pick any PNG or JPG to animate with Ken Burns, lightning, mist & Khmer title",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextDimmed,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverMatrixControlsCard(
    state: CoverStageState,
    viewModel: MeyStudioViewModel,
    onPickImage: () -> Unit
) {
    SmokedGlassCard {
        SectionHeader(
            title = "Cover Engine Mode",
            subtitle = "Choose pure 2D Canvas sprites or animate a photo"
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmokedChip(
                label = "2D Vector Scene",
                selected = state.mode == CoverMode.VECTOR_2D,
                onClick = { viewModel.setCoverMode(CoverMode.VECTOR_2D) },
                icon = MeyIcons.CoverStage,
                modifier = Modifier.weight(1f),
                testTag = "mode_vector_2d_chip"
            )
            SmokedChip(
                label = "Animate Image",
                selected = state.mode == CoverMode.ANIMATE_IMAGE,
                onClick = { viewModel.setCoverMode(CoverMode.ANIMATE_IMAGE) },
                icon = MeyIcons.ImagePicker,
                modifier = Modifier.weight(1f),
                testTag = "mode_animate_image_chip"
            )
        }

        if (state.mode == CoverMode.ANIMATE_IMAGE) {
            Spacer(Modifier.height(12.dp))
            MonochromePillButton(
                text = state.selectedImageName ?: "Pick Gallery PNG / JPG",
                icon = MeyIcons.ImagePicker,
                onClick = onPickImage,
                secondary = true,
                modifier = Modifier.fillMaxWidth(),
                testTag = "pick_cover_image_button"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Lightning Flash Pulse", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = state.enableLightning,
                    onCheckedChange = { viewModel.setMode2Toggles(lightning = it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = SmokedBase, checkedTrackColor = ActivePillBg)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Drifting Mist Overlay", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = state.enableMist,
                    onCheckedChange = { viewModel.setMode2Toggles(mist = it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = SmokedBase, checkedTrackColor = ActivePillBg)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.khmerTitle,
            onValueChange = viewModel::updateCoverTitle,
            label = { Text("Khmer Title Overlay (HarfBuzz)") },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = if (state.useKoulenFont) KoulenDisplayFamily else NotoSansKhmerFamily,
                color = TextPrimary
            ),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ActivePillBg,
                unfocusedBorderColor = GlassBorder,
                focusedLabelColor = TextPrimary,
                unfocusedLabelColor = TextDimmed
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cover_khmer_title_input")
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmokedChip(
                label = "Koulen Display",
                selected = state.useKoulenFont,
                onClick = { viewModel.setUseKoulenFont(true) },
                modifier = Modifier.weight(1f)
            )
            SmokedChip(
                label = "Noto Sans Khmer",
                selected = !state.useKoulenFont,
                onClick = { viewModel.setUseKoulenFont(false) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Duration", style = MaterialTheme.typography.bodyMedium, color = TextDimmed)
            Text(
                String.format(Locale.US, "%.1f sec • 30fps", state.durationSec),
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }
        Slider(
            value = state.durationSec,
            onValueChange = { viewModel.setCoverDuration((it * 2).toInt() / 2f) },
            valueRange = 3.0f..5.0f,
            steps = 3,
            colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg)
        )

        Spacer(Modifier.height(8.dp))
        Text("SFX Mix (-14 LUFS)", style = MaterialTheme.typography.bodyMedium, color = TextDimmed)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MediaStorageHelper.bundledSfxList.forEach { asset ->
                SmokedChip(
                    label = asset.title,
                    selected = state.selectedSfx.id == asset.id,
                    onClick = { viewModel.selectCoverSfx(asset) }
                )
            }
        }
    }
}

@Composable
private fun CoverPresetAndExportCard(
    state: CoverStageState,
    viewModel: MeyStudioViewModel,
    onPickFullVideo: () -> Unit
) {
    val presetItems = remember {
        VillageScenePreset.entries.map {
            FannedPresetItem(id = it.id, title = it.title, subtitle = it.subtitle, tag = it.tag)
        }
    }

    SmokedGlassCard {
        SectionHeader(
            title = "Fanned Preset Deck",
            subtitle = "Cambodian folklore 2D scenes & atmospheres"
        )
        Spacer(Modifier.height(12.dp))
        FannedPresetDeck(
            items = presetItems,
            selectedId = state.selectedPreset.id,
            onSelect = { item ->
                VillageScenePreset.entries.firstOrNull { it.id == item.id }?.let {
                    viewModel.selectScenePreset(it)
                }
            }
        )

        Spacer(Modifier.height(16.dp))
        MonochromePillButton(
            text = if (state.isRendering) "Rendering MP4..." else "Generate 9:16 Cover MP4",
            icon = MeyIcons.CoverStage,
            loading = state.isRendering,
            onClick = { viewModel.renderCoverVideo() },
            modifier = Modifier.fillMaxWidth(),
            testTag = "render_cover_button"
        )

        Spacer(Modifier.height(10.dp))
        MonochromePillButton(
            text = "Prepend Cover to Full MP4",
            icon = MeyIcons.MergeVideo,
            secondary = true,
            enabled = state.generatedCoverFile != null && !state.isRendering,
            onClick = onPickFullVideo,
            modifier = Modifier.fillMaxWidth(),
            testTag = "prepend_cover_button"
        )

        val activeVideo = state.mergedVideoFile ?: state.generatedCoverFile
        if (activeVideo != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonochromePillButton(
                    text = "Save Gallery",
                    icon = MeyIcons.ExportDownload,
                    secondary = true,
                    onClick = { viewModel.saveActiveCoverToGallery() },
                    modifier = Modifier.weight(1f),
                    testTag = "save_cover_gallery_button"
                )
                MonochromePillButton(
                    text = "Share",
                    icon = MeyIcons.Share,
                    secondary = true,
                    onClick = { viewModel.shareActiveCover() },
                    modifier = Modifier.weight(1f),
                    testTag = "share_cover_button"
                )
            }
        }
    }
}
