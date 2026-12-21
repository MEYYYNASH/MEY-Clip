package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BundledSfxAsset
import com.example.data.MediaStorageHelper
import com.example.data.SecurePrefsManager
import com.example.data.TimelineProject
import com.example.data.db.AnimationProjectEntity
import com.example.engine.FFmpegStudioEngine
import com.example.engine.GeminiStudioService
import com.example.engine.KhmerSceneRenderer
import com.example.engine.SfxMixTrack
import com.example.engine.VideoProbeInfo
import com.example.engine.VillageScenePreset
import com.example.ui.components.AppUpdateUiState
import com.example.ui.components.LogLevel
import com.example.ui.components.StudioLogEntry
import com.example.ui.screens.AnimationStudioState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class CoverMode { VECTOR_2D, ANIMATE_IMAGE }

data class CoverStageState(
    val mode: CoverMode = CoverMode.VECTOR_2D,
    val selectedPreset: VillageScenePreset = VillageScenePreset.HAUNTED_STILT_VILLAGE,
    val khmerTitle: String = "រឿងខ្មោចភូមិឈើបុរាណ",
    val useKoulenFont: Boolean = true,
    val durationSec: Float = 4.0f,
    val selectedImageFile: File? = null,
    val selectedImageName: String? = null,
    val enableLightning: Boolean = true,
    val enableMist: Boolean = true,
    val selectedSfx: BundledSfxAsset = MediaStorageHelper.bundledSfxList.first(),
    val isRendering: Boolean = false,
    val renderProgress: Float = 0f,
    val generatedCoverFile: File? = null,
    val mergedVideoFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class VoiceStudioState(
    val scriptText: String = "នៅយប់ស្ងាត់មួយ នាភូមិឈើបុរាណក្បែរព្រៃត្នោត សំឡេងខ្យល់បក់លាយឡំនឹងស្រមោលអាថ៌កំបាំងបានចាប់ផ្តើមលេចឡើង។",
    val selectedVoice: String = "Kore",
    val speed: Float = 1.0f,
    val exportMp3: Boolean = false,
    val isSynthesizing: Boolean = false,
    val outputAudioFile: File? = null,
    val engineUsed: String? = null,
    val srtContent: String = "",
    val srtFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class AudioMasterState(
    val voiceFile: File? = null,
    val voiceLabel: String = "None (optional)",
    val voiceVolume: Float = 1.0f,
    val ambienceAsset: BundledSfxAsset = MediaStorageHelper.bundledSfxList[0],
    val ambienceVolume: Float = 0.45f,
    val impactAsset: BundledSfxAsset? = MediaStorageHelper.bundledSfxList[2],
    val impactVolume: Float = 0.75f,
    val durationSec: Float = 12.0f,
    val exportMp3: Boolean = true,
    val isMastering: Boolean = false,
    val masteredFile: File? = null,
    val masteredLufs: Double? = null,
    val previewingAssetId: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class InspectorState(
    val pickedVideoFile: File? = null,
    val isAnalyzing: Boolean = false,
    val probeInfo: VideoProbeInfo? = null,
    val timestampSec: Float = 1.0f,
    val isExtractingFrame: Boolean = false,
    val extractedFrameFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class StoryStudioState(
    val customPrompt: String = "",
    val activePresetId: String = "horror_ideas",
    val isGeneratingText: Boolean = false,
    val generatedText: String = "",
    val isGeneratingArt: Boolean = false,
    val conceptArtFile: File? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class SettingsState(
    val apiKeyInput: String = "",
    val isKeySaved: Boolean = false,
    val isTestingKey: Boolean = false,
    val keyTestResult: String? = null,
    val keyTestSuccess: Boolean? = null,
    val outputFolderLabel: String = "Movies/MEY_Studio (MediaStore)",
    val outputTreeUri: String? = null
)

class MeyStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = SecurePrefsManager(appContext)
    private val ffmpeg = FFmpegStudioEngine(appContext)
    private val gemini = GeminiStudioService(appContext)

    private val logIdCounter = AtomicLong(1)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _logs = MutableStateFlow<List<StudioLogEntry>>(emptyList())
    val logs: StateFlow<List<StudioLogEntry>> = _logs.asStateFlow()

    private val _consoleExpanded = MutableStateFlow(false)
    val consoleExpanded: StateFlow<Boolean> = _consoleExpanded.asStateFlow()

    private val _coverState = MutableStateFlow(CoverStageState())
    val coverState: StateFlow<CoverStageState> = _coverState.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceStudioState())
    val voiceState: StateFlow<VoiceStudioState> = _voiceState.asStateFlow()

    private val _audioState = MutableStateFlow(AudioMasterState())
    val audioState: StateFlow<AudioMasterState> = _audioState.asStateFlow()

    private val _inspectorState = MutableStateFlow(InspectorState())
    val inspectorState: StateFlow<InspectorState> = _inspectorState.asStateFlow()

    private val _storyState = MutableStateFlow(StoryStudioState())
    val storyState: StateFlow<StoryStudioState> = _storyState.asStateFlow()

    private val _settingsState = MutableStateFlow(
        SettingsState(
            apiKeyInput = prefs.getApiKey(),
            isKeySaved = prefs.getApiKey().isNotEmpty(),
            outputFolderLabel = prefs.getOutputFolderLabel(),
            outputTreeUri = prefs.getOutputTreeUri()
        )
    )
    val settingsState: StateFlow<SettingsState> = _settingsState.asStateFlow()

    private val coordinator = MeyClipStudioCoordinator(
        appContext = appContext,
        scope = viewModelScope,
        prefs = prefs,
        ffmpeg = ffmpeg,
        appendLog = ::appendLog
    )

    val animationState: StateFlow<AnimationStudioState> = coordinator.animationState
    val updateState: StateFlow<AppUpdateUiState> = coordinator.updateState

    init {
        coordinator.initialize()
        viewModelScope.launch {
            runCatching { MediaStorageHelper.ensureBundledResources(appContext) }
                .onSuccess { (koulen, noto) ->
                    appendLog("INIT", "Fonts ready: ${koulen.name}, ${noto.name}; 4 SFX assets unpacked", LogLevel.SUCCESS)
                }
                .onFailure {
                    appendLog("INIT", "Resource unpack warning: ${it.localizedMessage}", LogLevel.WARN)
                }
        }
    }

    fun appendLog(tag: String, message: String, level: LogLevel = LogLevel.INFO) {
        val entry = StudioLogEntry(
            id = logIdCounter.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            tag = tag,
            message = message,
            level = level
        )
        _logs.update { current -> (current + entry).takeLast(180) }
    }

    fun toggleConsole() {
        _consoleExpanded.update { !it }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    // --- COVER STAGE ---
    fun setCoverMode(mode: CoverMode) {
        _coverState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun selectScenePreset(preset: VillageScenePreset) {
        _coverState.update { it.copy(selectedPreset = preset, khmerTitle = preset.title, errorMessage = null) }
    }

    fun updateCoverTitle(title: String) {
        _coverState.update { it.copy(khmerTitle = title) }
    }

    fun setUseKoulenFont(useKoulen: Boolean) {
        _coverState.update { it.copy(useKoulenFont = useKoulen) }
    }

    fun setCoverDuration(seconds: Float) {
        _coverState.update { it.copy(durationSec = seconds.coerceIn(3.0f, 5.0f)) }
    }

    fun setMode2Toggles(lightning: Boolean? = null, mist: Boolean? = null) {
        _coverState.update {
            it.copy(
                enableLightning = lightning ?: it.enableLightning,
                enableMist = mist ?: it.enableMist
            )
        }
    }

    fun selectCoverSfx(asset: BundledSfxAsset) {
        _coverState.update { it.copy(selectedSfx = asset) }
    }

    fun loadCoverImageFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                MediaStorageHelper.copyUriToWorkFile(appContext, uri, "cover_img", "png")
            }.onSuccess { file ->
                val name = MediaStorageHelper.queryDisplayName(appContext, uri) ?: file.name
                _coverState.update {
                    it.copy(
                        mode = CoverMode.ANIMATE_IMAGE,
                        selectedImageFile = file,
                        selectedImageName = name,
                        errorMessage = null
                    )
                }
                appendLog("COVER", "Loaded gallery image: $name", LogLevel.INFO)
            }.onFailure { err ->
                _coverState.update { it.copy(errorMessage = err.localizedMessage) }
                appendLog("COVER", "Failed to load image: ${err.localizedMessage}", LogLevel.ERROR)
            }
        }
    }

    fun useFileAsCoverImage(file: File, label: String) {
        _coverState.update {
            it.copy(
                mode = CoverMode.ANIMATE_IMAGE,
                selectedImageFile = file,
                selectedImageName = label,
                errorMessage = null
            )
        }
        appendLog("COVER", "Loaded image into Mode 2: $label", LogLevel.SUCCESS)
    }

    fun renderCoverVideo() {
        val st = _coverState.value
        if (st.isRendering) return
        if (st.mode == CoverMode.ANIMATE_IMAGE && st.selectedImageFile == null) {
            _coverState.update { it.copy(errorMessage = "Pick a PNG/JPG image from Gallery first.") }
            return
        }

        viewModelScope.launch {
            _coverState.update { it.copy(isRendering = true, renderProgress = 0.05f, errorMessage = null, statusMessage = "Preparing frames...") }
            val outDir = File(appContext.filesDir, "renders").apply { mkdirs() }
            val outFile = File(outDir, "mey_cover_${System.currentTimeMillis()}.mp4")
            val sfxFile = withContext(Dispatchers.IO) {
                MediaStorageHelper.getSfxFile(appContext, st.selectedSfx.assetName)
            }

            val result = if (st.mode == CoverMode.VECTOR_2D) {
                val framesDir = File(appContext.cacheDir, "frames_2d")
                appendLog("2D", "Rendering ${st.selectedPreset.name} Canvas frames (${st.durationSec}s @ 30fps)...")
                KhmerSceneRenderer.exportAnimationFrames(
                    outputDir = framesDir,
                    preset = st.selectedPreset,
                    durationSec = st.durationSec,
                    fps = 30
                ) { p ->
                    _coverState.update { it.copy(renderProgress = 0.05f + p * 0.45f, statusMessage = "Drawing 2D vectors ${(p * 100).toInt()}%...") }
                }
                _coverState.update { it.copy(renderProgress = 0.55f, statusMessage = "Encoding 1080x1920 MP4 + -14 LUFS mix...") }
                ffmpeg.renderMode1CoverVideo(
                    framesDir = framesDir,
                    sfxAudioFile = sfxFile,
                    khmerTitle = st.khmerTitle,
                    useKoulenFont = st.useKoulenFont,
                    durationSec = st.durationSec,
                    outputFile = outFile
                ) { msg -> appendLog("FFMPEG", msg) }
            } else {
                _coverState.update { it.copy(renderProgress = 0.35f, statusMessage = "Applying Ken Burns + Mist + HarfBuzz Khmer title...") }
                ffmpeg.renderMode2ImageCoverVideo(
                    imageFile = st.selectedImageFile!!,
                    sfxAudioFile = sfxFile,
                    khmerTitle = st.khmerTitle,
                    useKoulenFont = st.useKoulenFont,
                    durationSec = st.durationSec,
                    enableLightning = st.enableLightning,
                    enableMist = st.enableMist,
                    outputFile = outFile
                ) { msg -> appendLog("FFMPEG", msg) }
            }

            when (result) {
                is FFmpegStudioEngine.Result.Success -> {
                    _coverState.update {
                        it.copy(
                            isRendering = false,
                            renderProgress = 1f,
                            generatedCoverFile = result.value,
                            mergedVideoFile = null,
                            statusMessage = "Rendered 1080x1920 MP4 (${result.value.length() / 1024} KB)"
                        )
                    }
                    appendLog("COVER", "Cover ready: ${result.value.name}", LogLevel.SUCCESS)
                }
                is FFmpegStudioEngine.Result.Error -> {
                    _coverState.update { it.copy(isRendering = false, renderProgress = 0f, errorMessage = result.message) }
                    appendLog("COVER", result.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun prependCoverToPickedVideo(uri: Uri) {
        val cover = _coverState.value.generatedCoverFile
        if (cover == null || !cover.exists()) {
            _coverState.update { it.copy(errorMessage = "Render a 3-5s Cover MP4 first before merging.") }
            return
        }
        viewModelScope.launch {
            _coverState.update { it.copy(isRendering = true, statusMessage = "Copying full MP4...", errorMessage = null) }
            val fullVideo = runCatching {
                MediaStorageHelper.copyUriToWorkFile(appContext, uri, "full_vid", "mp4")
            }.getOrElse { err ->
                _coverState.update { it.copy(isRendering = false, errorMessage = err.localizedMessage) }
                return@launch
            }
            val outDir = File(appContext.filesDir, "renders").apply { mkdirs() }
            val merged = File(outDir, "mey_merged_${System.currentTimeMillis()}.mp4")
            _coverState.update { it.copy(statusMessage = "Concatenating Cover + Full MP4...") }
            when (val res = ffmpeg.prependCoverToVideo(cover, fullVideo, merged) { appendLog("CONCAT", it) }) {
                is FFmpegStudioEngine.Result.Success -> {
                    _coverState.update {
                        it.copy(
                            isRendering = false,
                            mergedVideoFile = res.value,
                            statusMessage = "Prepended Cover! Output: ${res.value.length() / 1024} KB"
                        )
                    }
                    appendLog("CONCAT", "Merged video ready: ${res.value.name}", LogLevel.SUCCESS)
                }
                is FFmpegStudioEngine.Result.Error -> {
                    _coverState.update { it.copy(isRendering = false, errorMessage = res.message) }
                    appendLog("CONCAT", res.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun saveActiveCoverToGallery() {
        val file = _coverState.value.mergedVideoFile ?: _coverState.value.generatedCoverFile ?: return
        viewModelScope.launch {
            runCatching {
                MediaStorageHelper.exportToDestination(
                    appContext, file, file.name, MediaStorageHelper.ExportKind.VIDEO, prefs.getOutputTreeUri()
                )
            }.onSuccess { path ->
                _coverState.update { it.copy(statusMessage = "Saved to $path") }
                appendLog("EXPORT", "Video saved to $path", LogLevel.SUCCESS)
            }.onFailure { err ->
                _coverState.update { it.copy(errorMessage = err.localizedMessage) }
                appendLog("EXPORT", "Save failed: ${err.localizedMessage}", LogLevel.ERROR)
            }
        }
    }

    fun shareActiveCover() {
        val file = _coverState.value.mergedVideoFile ?: _coverState.value.generatedCoverFile ?: return
        MediaStorageHelper.shareFile(appContext, file, "video/mp4", "Share MEY Studio Video")
    }

    // --- VOICE STUDIO ---
    fun updateVoiceScript(text: String) {
        _voiceState.update { it.copy(scriptText = text) }
    }

    fun selectVoicePreset(voice: String) {
        _voiceState.update { it.copy(selectedVoice = voice) }
    }

    fun setVoiceSpeed(speed: Float) {
        _voiceState.update { it.copy(speed = speed.coerceIn(0.75f, 1.5f)) }
    }

    fun setVoiceExportMp3(mp3: Boolean) {
        _voiceState.update { it.copy(exportMp3 = mp3) }
    }

    fun synthesizeVoiceover() {
        val st = _voiceState.value
        if (st.isSynthesizing) return
        viewModelScope.launch {
            _voiceState.update { it.copy(isSynthesizing = true, errorMessage = null, statusMessage = "Synthesizing Khmer voiceover...") }
            val workDir = File(appContext.filesDir, "voice").apply { mkdirs() }
            val rawWav = File(workDir, "raw_tts_${System.currentTimeMillis()}.wav")

            when (val res = gemini.synthesizeKhmerVoiceover(
                apiKey = prefs.getApiKey(),
                text = st.scriptText,
                voiceName = st.selectedVoice,
                outRawWav = rawWav
            ) { appendLog("VOICE", it) }) {
                is GeminiStudioService.ApiResult.Success -> {
                    val (synthesized, engineLabel) = res.data
                    val ext = if (st.exportMp3) "mp3" else "wav"
                    val finalFile = File(workDir, "mey_voice_${System.currentTimeMillis()}.$ext")
                    val processRes = if (st.speed != 1.0f || st.exportMp3) {
                        ffmpeg.convertAndSpeedAudio(synthesized, st.speed, finalFile, st.exportMp3) { appendLog("FFMPEG", it) }
                    } else {
                        synthesized.copyTo(finalFile, overwrite = true)
                        FFmpegStudioEngine.Result.Success(finalFile)
                    }

                    when (processRes) {
                        is FFmpegStudioEngine.Result.Success -> {
                            val probe = ffmpeg.inspectMedia(processRes.value, processRes.value.name) {}
                            val duration = (probe as? FFmpegStudioEngine.Result.Success)?.value?.durationSec
                                ?: (st.scriptText.length * 0.085).coerceAtLeast(2.5)
                            val srt = gemini.generateSrtSubtitles(st.scriptText, duration)
                            val srtFile = File(workDir, "${processRes.value.nameWithoutExtension}.srt")
                            withContext(Dispatchers.IO) { srtFile.writeText(srt) }

                            _voiceState.update {
                                it.copy(
                                    isSynthesizing = false,
                                    outputAudioFile = processRes.value,
                                    engineUsed = engineLabel,
                                    srtContent = srt,
                                    srtFile = srtFile,
                                    statusMessage = "Ready via $engineLabel (${String.format(Locale.US, "%.1f", duration)}s)"
                                )
                            }
                            appendLog("VOICE", "Voice + SRT exported via $engineLabel", LogLevel.SUCCESS)
                        }
                        is FFmpegStudioEngine.Result.Error -> {
                            _voiceState.update { it.copy(isSynthesizing = false, errorMessage = processRes.message) }
                            appendLog("VOICE", processRes.message, LogLevel.ERROR)
                        }
                    }
                }
                is GeminiStudioService.ApiResult.Error -> {
                    _voiceState.update { it.copy(isSynthesizing = false, errorMessage = res.message) }
                    appendLog("VOICE", res.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun exportVoiceAndSrt() {
        val st = _voiceState.value
        val audio = st.outputAudioFile ?: return
        val srt = st.srtFile
        viewModelScope.launch {
            runCatching {
                val audioKind = if (audio.extension == "mp3") MediaStorageHelper.ExportKind.AUDIO_MP3 else MediaStorageHelper.ExportKind.AUDIO_WAV
                val aPath = MediaStorageHelper.exportToDestination(appContext, audio, audio.name, audioKind, prefs.getOutputTreeUri())
                val sPath = if (srt != null && srt.exists()) {
                    MediaStorageHelper.exportToDestination(appContext, srt, srt.name, MediaStorageHelper.ExportKind.SUBTITLE_SRT, prefs.getOutputTreeUri())
                } else null
                aPath to sPath
            }.onSuccess { (aPath, sPath) ->
                _voiceState.update { it.copy(statusMessage = "Exported $aPath" + (if (sPath != null) " + SRT" else "")) }
                appendLog("EXPORT", "Saved $aPath", LogLevel.SUCCESS)
            }.onFailure { err ->
                _voiceState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    fun sendVoiceToAudioMaster() {
        val file = _voiceState.value.outputAudioFile ?: return
        _audioState.update {
            it.copy(
                voiceFile = file,
                voiceLabel = file.name,
                errorMessage = null,
                statusMessage = "Voice track loaded into mixer"
            )
        }
        appendLog("AUDIO", "Routed ${file.name} to Audio Master", LogLevel.SUCCESS)
    }

    // --- AUDIO MASTER ---
    fun pickVoiceTrackUri(uri: Uri) {
        viewModelScope.launch {
            runCatching { MediaStorageHelper.copyUriToWorkFile(appContext, uri, "voice_in", "wav") }
                .onSuccess { f ->
                    val name = MediaStorageHelper.queryDisplayName(appContext, uri) ?: f.name
                    _audioState.update { it.copy(voiceFile = f, voiceLabel = name, errorMessage = null) }
                    appendLog("AUDIO", "Loaded voice track: $name", LogLevel.INFO)
                }
                .onFailure { e -> _audioState.update { it.copy(errorMessage = e.localizedMessage) } }
        }
    }

    fun clearVoiceTrack() {
        _audioState.update { it.copy(voiceFile = null, voiceLabel = "None (optional)") }
    }

    fun updateAudioMixer(
        voiceVol: Float? = null,
        ambience: BundledSfxAsset? = null,
        ambienceVol: Float? = null,
        impact: BundledSfxAsset? = null,
        clearImpact: Boolean = false,
        impactVol: Float? = null,
        duration: Float? = null,
        mp3: Boolean? = null
    ) {
        _audioState.update {
            it.copy(
                voiceVolume = voiceVol ?: it.voiceVolume,
                ambienceAsset = ambience ?: it.ambienceAsset,
                ambienceVolume = ambienceVol ?: it.ambienceVolume,
                impactAsset = if (clearImpact) null else (impact ?: it.impactAsset),
                impactVolume = impactVol ?: it.impactVolume,
                durationSec = duration ?: it.durationSec,
                exportMp3 = mp3 ?: it.exportMp3
            )
        }
    }

    fun setPreviewingAssetId(id: String?) {
        _audioState.update { it.copy(previewingAssetId = id) }
    }

    fun masterAudioMinus14Lufs() {
        val st = _audioState.value
        if (st.isMastering) return
        viewModelScope.launch {
            _audioState.update { it.copy(isMastering = true, errorMessage = null, statusMessage = "Mixing & normalizing to -14 LUFS...") }
            val ambFile = withContext(Dispatchers.IO) { MediaStorageHelper.getSfxFile(appContext, st.ambienceAsset.assetName) }
            val impFile = st.impactAsset?.let { withContext(Dispatchers.IO) { MediaStorageHelper.getSfxFile(appContext, it.assetName) } }

            val outDir = File(appContext.filesDir, "masters").apply { mkdirs() }
            val ext = if (st.exportMp3) "mp3" else "wav"
            val outFile = File(outDir, "mey_master_14lufs_${System.currentTimeMillis()}.$ext")

            val res = ffmpeg.masterAudioMix(
                voiceTrack = st.voiceFile?.let { SfxMixTrack(it, st.voiceVolume, loop = false) },
                ambienceTrack = SfxMixTrack(ambFile, st.ambienceVolume, loop = true),
                impactTrack = impFile?.let { SfxMixTrack(it, st.impactVolume, loop = false) },
                targetDurationSec = st.durationSec,
                outputFile = outFile,
                exportMp3 = st.exportMp3
            ) { appendLog("MASTER", it) }

            when (res) {
                is FFmpegStudioEngine.Result.Success -> {
                    val probe = ffmpeg.inspectMedia(res.value, res.value.name) { appendLog("EBUR128", it) }
                    val lufs = (probe as? FFmpegStudioEngine.Result.Success)?.value?.integratedLufs
                    _audioState.update {
                        it.copy(
                            isMastering = false,
                            masteredFile = res.value,
                            masteredLufs = lufs,
                            statusMessage = "Mastered (${lufs?.let { l -> String.format(Locale.US, "%.1f LUFS", l) } ?: "-14 LUFS target"})"
                        )
                    }
                    appendLog("MASTER", "Exported ${res.value.name}", LogLevel.SUCCESS)
                }
                is FFmpegStudioEngine.Result.Error -> {
                    _audioState.update { it.copy(isMastering = false, errorMessage = res.message) }
                    appendLog("MASTER", res.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun exportMasteredAudio() {
        val file = _audioState.value.masteredFile ?: return
        viewModelScope.launch {
            val kind = if (file.extension == "mp3") MediaStorageHelper.ExportKind.AUDIO_MP3 else MediaStorageHelper.ExportKind.AUDIO_WAV
            runCatching {
                MediaStorageHelper.exportToDestination(appContext, file, file.name, kind, prefs.getOutputTreeUri())
            }.onSuccess { path ->
                _audioState.update { it.copy(statusMessage = "Saved to $path") }
                appendLog("EXPORT", "Master saved to $path", LogLevel.SUCCESS)
            }.onFailure { err ->
                _audioState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    // --- INSPECTOR ---
    fun inspectVideoUri(uri: Uri) {
        viewModelScope.launch {
            _inspectorState.update { it.copy(isAnalyzing = true, errorMessage = null, extractedFrameFile = null, statusMessage = "Probing media streams...") }
            val workFile = runCatching {
                MediaStorageHelper.copyUriToWorkFile(appContext, uri, "inspect_vid", "mp4")
            }.getOrElse { err ->
                _inspectorState.update { it.copy(isAnalyzing = false, errorMessage = err.localizedMessage) }
                return@launch
            }
            val displayName = MediaStorageHelper.queryDisplayName(appContext, uri) ?: workFile.name
            when (val res = ffmpeg.inspectMedia(workFile, displayName) { appendLog("PROBE", it) }) {
                is FFmpegStudioEngine.Result.Success -> {
                    _inspectorState.update {
                        it.copy(
                            pickedVideoFile = workFile,
                            isAnalyzing = false,
                            probeInfo = res.value,
                            timestampSec = (res.value.durationSec.toFloat() * 0.25f).coerceAtLeast(0f),
                            statusMessage = "Inspected ${res.value.width}x${res.value.height} • ${res.value.codec}"
                        )
                    }
                    appendLog("PROBE", "Metadata + EBU R128 complete", LogLevel.SUCCESS)
                }
                is FFmpegStudioEngine.Result.Error -> {
                    _inspectorState.update { it.copy(isAnalyzing = false, errorMessage = res.message) }
                    appendLog("PROBE", res.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun setInspectorTimestamp(sec: Float) {
        _inspectorState.update { it.copy(timestampSec = sec) }
    }

    fun extractStillPng() {
        val st = _inspectorState.value
        val video = st.pickedVideoFile ?: return
        if (st.isExtractingFrame) return
        viewModelScope.launch {
            _inspectorState.update { it.copy(isExtractingFrame = true, errorMessage = null) }
            val outDir = File(appContext.filesDir, "frames_png").apply { mkdirs() }
            val pngFile = File(outDir, "frame_${System.currentTimeMillis()}.png")
            when (val res = ffmpeg.extractFramePng(video, st.timestampSec.toDouble(), pngFile) { appendLog("FRAME", it) }) {
                is FFmpegStudioEngine.Result.Success -> {
                    _inspectorState.update {
                        it.copy(
                            isExtractingFrame = false,
                            extractedFrameFile = res.value,
                            statusMessage = "Extracted PNG @ ${String.format(Locale.US, "%.2fs", st.timestampSec)}"
                        )
                    }
                    appendLog("FRAME", "PNG saved (${res.value.length() / 1024} KB)", LogLevel.SUCCESS)
                }
                is FFmpegStudioEngine.Result.Error -> {
                    _inspectorState.update { it.copy(isExtractingFrame = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun saveExtractedPngToGallery() {
        val png = _inspectorState.value.extractedFrameFile ?: return
        viewModelScope.launch {
            runCatching {
                MediaStorageHelper.exportToDestination(
                    appContext, png, png.name, MediaStorageHelper.ExportKind.IMAGE_PNG, prefs.getOutputTreeUri()
                )
            }.onSuccess { path ->
                _inspectorState.update { it.copy(statusMessage = "PNG saved to $path") }
                appendLog("EXPORT", "PNG exported to $path", LogLevel.SUCCESS)
            }.onFailure { err ->
                _inspectorState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    // --- STORY STUDIO ---
    fun updateStoryCustomPrompt(prompt: String) {
        _storyState.update { it.copy(customPrompt = prompt) }
    }

    fun runStoryPreset(presetId: String, prompt: String) {
        if (_storyState.value.isGeneratingText) return
        viewModelScope.launch {
            _storyState.update { it.copy(activePresetId = presetId, isGeneratingText = true, errorMessage = null, statusMessage = "Generating Khmer story...") }
            val extra = _storyState.value.customPrompt.trim()
            val fullPrompt = if (extra.isNotEmpty()) "$prompt\n\nTopic/Context: $extra" else prompt
            when (val res = gemini.generateKhmerStory(prefs.getApiKey(), fullPrompt) { appendLog("GEMINI", it) }) {
                is GeminiStudioService.ApiResult.Success -> {
                    _storyState.update {
                        it.copy(
                            isGeneratingText = false,
                            generatedText = res.data,
                            statusMessage = "Generated (${res.data.length} chars)"
                        )
                    }
                    appendLog("GEMINI", "Story script ready", LogLevel.SUCCESS)
                }
                is GeminiStudioService.ApiResult.Error -> {
                    _storyState.update { it.copy(isGeneratingText = false, errorMessage = res.message) }
                    appendLog("GEMINI", res.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun generateConceptArtPreview() {
        val st = _storyState.value
        if (st.isGeneratingArt) return
        val topic = st.customPrompt.trim().ifEmpty {
            st.generatedText.lines().firstOrNull { it.isNotBlank() }?.take(120)
                ?: "Moonlit Cambodian stilt village with swaying sugar palms, atmospheric fog, cinematic dark horror illustration"
        }
        viewModelScope.launch {
            _storyState.update { it.copy(isGeneratingArt = true, errorMessage = null, statusMessage = "Rendering concept art via Nano Banana 2.1...") }
            val outFile = File(appContext.filesDir, "concept_art_${System.currentTimeMillis()}.png")
            val artPrompt = "Cinematic 9:16 vertical dark folklore illustration: $topic. Atmospheric moonlit shadows, no text."
            when (val res = gemini.generateConceptArt(prefs.getApiKey(), artPrompt, outFile) { appendLog("NANO_BANANA", it) }) {
                is GeminiStudioService.ApiResult.Success -> {
                    _storyState.update {
                        it.copy(
                            isGeneratingArt = false,
                            conceptArtFile = res.data,
                            statusMessage = "Concept art ready"
                        )
                    }
                    appendLog("NANO_BANANA", "Artwork ready: ${res.data.name}", LogLevel.SUCCESS)
                }
                is GeminiStudioService.ApiResult.Error -> {
                    _storyState.update { it.copy(isGeneratingArt = false, errorMessage = res.message) }
                    appendLog("NANO_BANANA", res.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun sendStoryToVoiceStudio(): String {
        val text = _storyState.value.generatedText.trim()
        if (text.isNotEmpty()) {
            _voiceState.update { it.copy(scriptText = text, errorMessage = null) }
            appendLog("STORY", "Sent ${text.length} chars to Khmer Voice Studio", LogLevel.SUCCESS)
        }
        return text
    }

    // --- SETTINGS ---
    fun updateApiKeyInput(value: String) {
        _settingsState.update { it.copy(apiKeyInput = value, keyTestResult = null, keyTestSuccess = null) }
    }

    fun saveApiKey() {
        val key = _settingsState.value.apiKeyInput.trim()
        prefs.saveApiKey(key)
        _settingsState.update {
            it.copy(
                apiKeyInput = key,
                isKeySaved = key.isNotEmpty(),
                keyTestResult = if (key.isNotEmpty()) "Saved encrypted via AES256-GCM" else "Cleared key",
                keyTestSuccess = key.isNotEmpty()
            )
        }
        appendLog("SECURITY", if (key.isNotEmpty()) "API key encrypted & saved" else "API key cleared", LogLevel.SUCCESS)
    }

    fun clearApiKey() {
        prefs.clearApiKey()
        _settingsState.update {
            it.copy(apiKeyInput = "", isKeySaved = false, keyTestResult = "Key removed", keyTestSuccess = null)
        }
        appendLog("SECURITY", "API key cleared from EncryptedSharedPreferences", LogLevel.WARN)
    }

    fun testApiKey() {
        val key = _settingsState.value.apiKeyInput.trim()
        viewModelScope.launch {
            _settingsState.update { it.copy(isTestingKey = true, keyTestResult = "Pinging Gemini API...") }
            when (val res = gemini.testApiKey(key)) {
                is GeminiStudioService.ApiResult.Success -> {
                    prefs.saveApiKey(key)
                    _settingsState.update {
                        it.copy(
                            isTestingKey = false,
                            isKeySaved = true,
                            keyTestResult = res.data,
                            keyTestSuccess = true
                        )
                    }
                    appendLog("GEMINI", res.data, LogLevel.SUCCESS)
                }
                is GeminiStudioService.ApiResult.Error -> {
                    _settingsState.update {
                        it.copy(
                            isTestingKey = false,
                            keyTestResult = res.message,
                            keyTestSuccess = false
                        )
                    }
                    appendLog("GEMINI", res.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun setOutputFolderUri(uri: Uri) {
        val label = uri.lastPathSegment ?: uri.toString()
        prefs.saveOutputTreeUri(uri.toString())
        prefs.saveOutputFolderLabel("SAF: $label")
        _settingsState.update {
            it.copy(outputTreeUri = uri.toString(), outputFolderLabel = "SAF: $label")
        }
        appendLog("STORAGE", "Output directory updated to SAF: $label", LogLevel.SUCCESS)
    }

    fun resetOutputFolderDefault() {
        prefs.saveOutputTreeUri(null)
        val def = "Movies/MEY_Studio (MediaStore)"
        prefs.saveOutputFolderLabel(def)
        _settingsState.update { it.copy(outputTreeUri = null, outputFolderLabel = def) }
        appendLog("STORAGE", "Reset output directory to $def", LogLevel.INFO)
    }

    // --- MEY-CLIP OFFLINE STUDIO & UPDATER DELEGATES ---
    fun selectAnimationProject(entity: AnimationProjectEntity) = coordinator.selectProject(entity)
    fun createNewAnimationProject() = coordinator.createNewProject()
    fun duplicateAnimationProject(id: String) = coordinator.duplicateProject(id)
    fun deleteAnimationProject(id: String) = coordinator.deleteProject(id)
    fun updateActiveAnimationProject(project: TimelineProject) = coordinator.updateActiveProject(project)
    fun selectBeatIndex(index: Int) = coordinator.selectBeatIndex(index)
    fun addTimelineBeat() = coordinator.addTimelineBeat()
    fun attachVoiceAudioUri(uri: Uri) = coordinator.attachVoiceAudioUri(uri)
    fun autoSyncBeatsToVoice() = coordinator.autoSyncBeatsToVoice()
    fun clearVoiceAudio() = coordinator.clearVoiceAudio()
    fun renderMeyClipProject(qualityMode: com.example.engine.meyclip.RenderQualityMode = com.example.engine.meyclip.RenderQualityMode.FINAL_1080P_FULL) =
        coordinator.renderMeyClipProject(qualityMode)
    fun dismissRenderOverlay() = coordinator.dismissRenderOverlay()
    fun exportMeyClipOutputs() = coordinator.exportMeyClipOutputs()

    fun updateGithubRepo(slug: String) = coordinator.updateGithubRepo(slug)
    fun checkForAppUpdates() = coordinator.checkForAppUpdates(silent = false)
    fun downloadAndVerifyUpdate() = coordinator.downloadAndVerifyUpdate()
    fun installVerifiedApk() = coordinator.installVerifiedApk()
}
