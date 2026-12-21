package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.ActorActionPreset
import com.example.data.CameraMoveType
import com.example.data.ExpressionPreset
import com.example.data.MediaStorageHelper
import com.example.data.MoodPreset
import com.example.data.OutfitPreset
import com.example.data.TimelineProject
import com.example.data.World3DPreset
import com.example.data.db.AnimationProjectEntity
import com.example.engine.meyclip.RenderProgressSnapshot
import com.example.engine.meyclip.RenderQualityMode
import com.example.engine.meyclip.World3D
import com.example.ui.components.MeyIcons
import com.example.ui.components.MonochromePillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmokedChip
import com.example.ui.components.SmokedGlassCard
import com.example.ui.components.StageVideoPlayer
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderStrong
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KoulenDisplayFamily
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SmokedBase
import com.example.ui.theme.SmokedDeep
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

data class AnimationStudioState(
    val activeProject: TimelineProject = TimelineProject(),
    val savedProjects: List<AnimationProjectEntity> = emptyList(),
    val selectedBeatIndex: Int = 0,
    val renderSnapshot: RenderProgressSnapshot = RenderProgressSnapshot(),
    val renderedMp4File: File? = null,
    val renderedThumbFile: File? = null,
    val renderedSrtFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@Composable
fun AnimationStudioScreen(
    state: AnimationStudioState,
    availableWidthDp: Int,
    onSelectProject: (AnimationProjectEntity) -> Unit,
    onNewProject: () -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onUpdateProject: (TimelineProject) -> Unit,
    onSelectBeatIndex: (Int) -> Unit,
    onAddBeat: () -> Unit,
    onPickVoiceAudio: (Uri) -> Unit,
    onAutoSyncBeats: () -> Unit,
    onClearVoiceAudio: () -> Unit,
    onRenderMp4: (RenderQualityMode) -> Unit,
    onExportOutputs: () -> Unit
) {
    var previewTimeSec by remember(state.activeProject.id) { mutableFloatStateOf(0.6f) }
    var isPlayingStage by remember { mutableStateOf(true) }
    var selectedQuality by remember { mutableStateOf(RenderQualityMode.FINAL_1080P_FULL) }

    val voicePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) onPickVoiceAudio(uri)
    }

    LaunchedEffect(isPlayingStage, state.activeProject.totalDurationSec, state.renderedMp4File) {
        while (isPlayingStage && state.renderedMp4File == null) {
            previewTimeSec = (previewTimeSec + 0.05f) % state.activeProject.totalDurationSec
            delay(50L)
        }
    }

    val isExpandedBento = availableWidthDp >= 860
    val isMediumTwoCol = availableWidthDp in 600..859

    if (isExpandedBento) {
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
                StudioViewportCard(
                    state = state,
                    previewTimeSec = previewTimeSec,
                    isPlaying = isPlayingStage,
                    selectedQuality = selectedQuality,
                    onSelectQuality = { selectedQuality = it },
                    onScrub = { previewTimeSec = it },
                    onTogglePlay = { isPlayingStage = !isPlayingStage },
                    onRenderMp4 = { onRenderMp4(selectedQuality) },
                    onExportOutputs = onExportOutputs
                )
            }
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VoiceWaveformSyncCard(
                    project = state.activeProject,
                    previewTimeSec = previewTimeSec,
                    onPickAudio = { voicePicker.launch("audio/*") },
                    onAutoSync = onAutoSyncBeats,
                    onClearAudio = onClearVoiceAudio
                )
                ProjectDatabaseCard(state, onSelectProject, onNewProject, onDuplicateProject, onDeleteProject)
                WorldAndCharacterCard(state.activeProject, onUpdateProject)
            }
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TimelineBeatsEditorCard(
                    project = state.activeProject,
                    selectedIndex = state.selectedBeatIndex,
                    onSelectBeat = { idx ->
                        onSelectBeatIndex(idx)
                        state.activeProject.beats.getOrNull(idx)?.let { previewTimeSec = it.startSec + 0.5f }
                    },
                    onUpdateProject = onUpdateProject,
                    onAddBeat = onAddBeat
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
                StudioViewportCard(
                    state = state,
                    previewTimeSec = previewTimeSec,
                    isPlaying = isPlayingStage,
                    selectedQuality = selectedQuality,
                    onSelectQuality = { selectedQuality = it },
                    onScrub = { previewTimeSec = it },
                    onTogglePlay = { isPlayingStage = !isPlayingStage },
                    onRenderMp4 = { onRenderMp4(selectedQuality) },
                    onExportOutputs = onExportOutputs
                )
                VoiceWaveformSyncCard(
                    project = state.activeProject,
                    previewTimeSec = previewTimeSec,
                    onPickAudio = { voicePicker.launch("audio/*") },
                    onAutoSync = onAutoSyncBeats,
                    onClearAudio = onClearVoiceAudio
                )
                ProjectDatabaseCard(state, onSelectProject, onNewProject, onDuplicateProject, onDeleteProject)
            }
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                WorldAndCharacterCard(state.activeProject, onUpdateProject)
                TimelineBeatsEditorCard(
                    project = state.activeProject,
                    selectedIndex = state.selectedBeatIndex,
                    onSelectBeat = { idx ->
                        onSelectBeatIndex(idx)
                        state.activeProject.beats.getOrNull(idx)?.let { previewTimeSec = it.startSec + 0.5f }
                    },
                    onUpdateProject = onUpdateProject,
                    onAddBeat = onAddBeat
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
            StudioViewportCard(
                state = state,
                previewTimeSec = previewTimeSec,
                isPlaying = isPlayingStage,
                selectedQuality = selectedQuality,
                onSelectQuality = { selectedQuality = it },
                onScrub = { previewTimeSec = it },
                onTogglePlay = { isPlayingStage = !isPlayingStage },
                onRenderMp4 = { onRenderMp4(selectedQuality) },
                onExportOutputs = onExportOutputs
            )
            VoiceWaveformSyncCard(
                project = state.activeProject,
                previewTimeSec = previewTimeSec,
                onPickAudio = { voicePicker.launch("audio/*") },
                onAutoSync = onAutoSyncBeats,
                onClearAudio = onClearVoiceAudio
            )
            WorldAndCharacterCard(state.activeProject, onUpdateProject)
            TimelineBeatsEditorCard(
                project = state.activeProject,
                selectedIndex = state.selectedBeatIndex,
                onSelectBeat = { idx ->
                    onSelectBeatIndex(idx)
                    state.activeProject.beats.getOrNull(idx)?.let { previewTimeSec = it.startSec + 0.5f }
                },
                onUpdateProject = onUpdateProject,
                onAddBeat = onAddBeat
            )
            ProjectDatabaseCard(state, onSelectProject, onNewProject, onDuplicateProject, onDeleteProject)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioViewportCard(
    state: AnimationStudioState,
    previewTimeSec: Float,
    isPlaying: Boolean,
    selectedQuality: RenderQualityMode,
    onSelectQuality: (RenderQualityMode) -> Unit,
    onScrub: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onRenderMp4: () -> Unit,
    onExportOutputs: () -> Unit
) {
    val context = LocalContext.current
    val khmerTf = remember { ResourcesCompat.getFont(context, R.font.noto_sans_khmer) ?: Typeface.DEFAULT_BOLD }
    val koulenTf = remember { ResourcesCompat.getFont(context, R.font.koulen) ?: khmerTf }
    var stageBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(state.activeProject, previewTimeSec) {
        val bmp = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        World3D.renderStage3DFrame(
            canvas = c,
            width = 360f,
            height = 640f,
            project = state.activeProject,
            tSec = previewTimeSec,
            khmerTypeface = khmerTf,
            koulenTypeface = koulenTf
        )
        stageBitmap = bmp
    }

    SmokedGlassCard(elevated = true) {
        SectionHeader(
            title = "MEY-CLIP Offline 3D+2D Stage",
            subtitle = "${state.activeProject.worldPreset.title} • 1080x1920 @ 30fps (No AI)"
        )
        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 300.dp)
                .align(Alignment.CenterHorizontally)
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(18.dp))
                .background(SmokedDeep)
                .border(1.dp, GlassBorderStrong, RoundedCornerShape(18.dp))
        ) {
            val mp4 = state.renderedMp4File
            if (mp4 != null && mp4.exists()) {
                StageVideoPlayer(videoFile = mp4, modifier = Modifier.fillMaxSize())
            } else {
                stageBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "MEY-CLIP live 3D world and 2D bean-head preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("stage_play_pause_button")
            ) {
                androidx.compose.material3.Icon(
                    imageVector = if (isPlaying) MeyIcons.Pause else MeyIcons.Play,
                    contentDescription = if (isPlaying) "Pause Stage Preview" else "Play Stage Preview",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Slider(
                value = previewTimeSec.coerceIn(0f, state.activeProject.totalDurationSec),
                onValueChange = onScrub,
                valueRange = 0f..state.activeProject.totalDurationSec.coerceAtLeast(1f),
                colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = String.format(Locale.US, "%.1fs", previewTimeSec),
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelMedium,
                color = TextDimmed
            )
        }

        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RenderQualityMode.entries.forEach { mode ->
                SmokedChip(
                    label = mode.label,
                    selected = selectedQuality == mode,
                    onClick = { onSelectQuality(mode) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        MonochromePillButton(
            text = "Render ${selectedQuality.label}",
            icon = MeyIcons.CoverStage,
            onClick = onRenderMp4,
            modifier = Modifier.fillMaxWidth(),
            testTag = "render_mey_clip_mp4_button"
        )

        if (state.renderedMp4File != null) {
            Spacer(Modifier.height(8.dp))
            MonochromePillButton(
                text = "Save MP4 + Thumbnail + SRT",
                icon = MeyIcons.ExportDownload,
                secondary = true,
                onClick = onExportOutputs,
                modifier = Modifier.fillMaxWidth(),
                testTag = "export_mey_clip_outputs_button"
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorldAndCharacterCard(
    project: TimelineProject,
    onUpdateProject: (TimelineProject) -> Unit
) {
    SmokedGlassCard {
        SectionHeader(
            title = "3D World, Lighting & 2D Cast",
            subtitle = "Procedural sets modeled per script (no ready-made AI video)"
        )
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = project.title,
            onValueChange = { onUpdateProject(project.copy(title = it)) },
            label = { Text("Khmer Explainer Title (Koulen)") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = KoulenDisplayFamily,
                color = TextPrimary
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ActivePillBg,
                unfocusedBorderColor = GlassBorder,
                focusedLabelColor = TextPrimary,
                unfocusedLabelColor = TextDimmed
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))
        Text("3D Environment Set", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            World3DPreset.entries.forEach { preset ->
                SmokedChip(
                    label = preset.title,
                    selected = project.worldPreset == preset,
                    onClick = { onUpdateProject(project.copy(worldPreset = preset)) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Mood Lighting Arc", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MoodPreset.entries.forEach { mood ->
                SmokedChip(
                    label = mood.label,
                    selected = project.moodPreset == mood,
                    onClick = { onUpdateProject(project.copy(moodPreset = mood)) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Hero Bean-Head Costume", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutfitPreset.entries.forEach { outfit ->
                SmokedChip(
                    label = outfit.label,
                    selected = project.hero.outfit == outfit,
                    onClick = { onUpdateProject(project.copy(hero = project.hero.copy(outfit = outfit))) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Unique Crowd Extras (${project.hero.crowdCount})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Slider(
                value = project.hero.crowdCount.toFloat(),
                onValueChange = { onUpdateProject(project.copy(hero = project.hero.copy(crowdCount = it.toInt()))) },
                valueRange = 0f..4f,
                steps = 3,
                colors = SliderDefaults.colors(thumbColor = ActivePillBg, activeTrackColor = ActivePillBg),
                modifier = Modifier.fillMaxWidth(0.55f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Word-by-Word Koulen Subtitles", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Switch(
                checked = project.enableWordSubtitles,
                onCheckedChange = { onUpdateProject(project.copy(enableWordSubtitles = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = SmokedBase, checkedTrackColor = ActivePillBg)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Foreground Leaves & God-Rays", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Switch(
                checked = project.enableGodRays && project.enableForegroundLeaves,
                onCheckedChange = { onUpdateProject(project.copy(enableGodRays = it, enableForegroundLeaves = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = SmokedBase, checkedTrackColor = ActivePillBg)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineBeatsEditorCard(
    project: TimelineProject,
    selectedIndex: Int,
    onSelectBeat: (Int) -> Unit,
    onUpdateProject: (TimelineProject) -> Unit,
    onAddBeat: () -> Unit
) {
    val beats = project.beats
    val safeIndex = selectedIndex.coerceIn(0, (beats.size - 1).coerceAtLeast(0))
    val beat = beats.getOrNull(safeIndex)

    SmokedGlassCard {
        SectionHeader(
            title = "Shot Plan & Pose Timeline",
            subtitle = "0.34s smooth action blends + Hollywood cam3d presets",
            trailing = {
                SmokedChip(
                    label = "+ Beat",
                    selected = false,
                    onClick = onAddBeat,
                    testTag = "add_timeline_beat_button"
                )
            }
        )
        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            beats.forEachIndexed { idx, b ->
                SmokedChip(
                    label = "${b.id.uppercase()} (${String.format(Locale.US, "%.1fs", b.endSec - b.startSec)})",
                    selected = idx == safeIndex,
                    onClick = { onSelectBeat(idx) }
                )
            }
        }

        if (beat != null) {
            fun patchBeat(transform: (com.example.data.ScriptBeatLine) -> com.example.data.ScriptBeatLine) {
                val updated = beats.toMutableList()
                updated[safeIndex] = transform(beat)
                onUpdateProject(project.copy(beats = updated))
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = beat.khmerText,
                onValueChange = { txt -> patchBeat { it.copy(khmerText = txt) } },
                label = { Text("Khmer Narration / Word-by-Word Subtitle") },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = NotoSansKhmerFamily,
                    color = TextPrimary
                ),
                minLines = 2,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ActivePillBg,
                    unfocusedBorderColor = GlassBorder,
                    focusedLabelColor = TextPrimary,
                    unfocusedLabelColor = TextDimmed
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = beat.badgeText,
                onValueChange = { txt -> patchBeat { it.copy(badgeText = txt) } },
                label = { Text("Top SAFE Callout Badge (optional)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = NotoSansKhmerFamily,
                    color = TextPrimary
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ActivePillBg,
                    unfocusedBorderColor = GlassBorder,
                    focusedLabelColor = TextPrimary,
                    unfocusedLabelColor = TextDimmed
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            Text("Character Action (CharacterActions)", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActorActionPreset.entries.forEach { act ->
                    SmokedChip(
                        label = act.label,
                        selected = beat.heroAction == act,
                        onClick = { patchBeat { it.copy(heroAction = act) } }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Facial Expression", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpressionPreset.entries.forEach { exp ->
                    SmokedChip(
                        label = exp.label,
                        selected = beat.heroExpression == exp,
                        onClick = { patchBeat { it.copy(heroExpression = exp) } }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Hollywood Camera Move (cam3d)", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraMoveType.entries.forEach { camMove ->
                    SmokedChip(
                        label = camMove.label,
                        selected = beat.cameraMove == camMove,
                        onClick = { patchBeat { it.copy(cameraMove = camMove) } }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Beat Spot Foley SFX (SoundReal adelay)", style = MaterialTheme.typography.labelMedium, color = TextDimmed)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MediaStorageHelper.bundledSfxList.forEach { sfx ->
                    SmokedChip(
                        label = sfx.title,
                        selected = beat.sfxId == sfx.id,
                        onClick = { patchBeat { it.copy(sfxId = sfx.id) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceWaveformSyncCard(
    project: TimelineProject,
    previewTimeSec: Float,
    onPickAudio: () -> Unit,
    onAutoSync: () -> Unit,
    onClearAudio: () -> Unit
) {
    SmokedGlassCard {
        SectionHeader(
            title = "Offline Voice Track & Beat Sync",
            subtitle = project.customVoiceLabel ?: "Optional .wav/.mp3 narration (auto-snaps beats & ducks ambience)"
        )
        Spacer(Modifier.height(10.dp))

        if (project.waveformPeaks.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SmokedBase)
                    .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val peaks = project.waveformPeaks
                val barW = (size.width / peaks.size.toFloat()) * 0.68f
                val step = size.width / peaks.size.toFloat()
                val playRatio = (previewTimeSec / project.totalDurationSec).coerceIn(0f, 1f)
                peaks.forEachIndexed { i, amp ->
                    val x = i * step
                    val h = (amp * size.height).coerceAtLeast(4f)
                    val top = (size.height - h) * 0.5f
                    val barRatio = i.toFloat() / peaks.size.toFloat()
                    drawRect(
                        color = if (barRatio <= playRatio) SignalReady else ActivePillBg.copy(alpha = 0.45f),
                        topLeft = Offset(x, top),
                        size = Size(barW, h)
                    )
                }
                // Beat cut markers
                project.beats.dropLast(1).forEach { b ->
                    val cx = (b.endSec / project.totalDurationSec).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = ActivePillBg,
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 2f
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonochromePillButton(
                text = if (project.customVoicePath != null) "Replace Voice" else "Import Voice (.wav/.mp3)",
                icon = MeyIcons.VoiceMic,
                onClick = onPickAudio,
                modifier = Modifier.weight(1f),
                testTag = "import_studio_voice_button"
            )
            if (project.waveformPeaks.isNotEmpty()) {
                MonochromePillButton(
                    text = "Snap Beats",
                    icon = MeyIcons.AudioMaster,
                    secondary = true,
                    onClick = onAutoSync,
                    modifier = Modifier.weight(0.7f),
                    testTag = "snap_beats_voice_button"
                )
            }
        }
        if (project.customVoicePath != null) {
            Spacer(Modifier.height(6.dp))
            MonochromePillButton(
                text = "Remove Custom Narration",
                icon = MeyIcons.Trash,
                secondary = true,
                onClick = onClearAudio,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ProjectDatabaseCard(
    state: AnimationStudioState,
    onSelectProject: (AnimationProjectEntity) -> Unit,
    onNewProject: () -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    SmokedGlassCard {
        SectionHeader(
            title = "Saved Room Projects (Offline)",
            subtitle = "${state.savedProjects.size} local MEY-CLIP projects",
            trailing = {
                SmokedChip(
                    label = "+ New",
                    selected = false,
                    onClick = onNewProject,
                    testTag = "new_mey_clip_project_button"
                )
            }
        )
        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.savedProjects.forEach { entity ->
                val isCurrent = entity.id == state.activeProject.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) ActivePillBg.copy(alpha = 0.16f) else SmokedBase.copy(alpha = 0.65f))
                        .border(1.dp, if (isCurrent) ActivePillBg else GlassBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entity.title,
                            fontFamily = NotoSansKhmerFamily,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entity.worldPreset} • ${String.format(Locale.US, "%.1fs", entity.durationSec)}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextDimmed
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isCurrent) {
                            SmokedChip(
                                label = "Open",
                                selected = false,
                                onClick = { onSelectProject(entity) }
                            )
                        } else {
                            Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = SignalReady)
                        }
                        IconButton(onClick = { onDuplicateProject(entity.id) }) {
                            androidx.compose.material3.Icon(
                                imageVector = MeyIcons.MergeVideo,
                                contentDescription = "Duplicate project",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (state.savedProjects.size > 1) {
                            IconButton(onClick = { onDeleteProject(entity.id) }) {
                                androidx.compose.material3.Icon(
                                    imageVector = MeyIcons.Trash,
                                    contentDescription = "Delete project",
                                    tint = TextDimmed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
