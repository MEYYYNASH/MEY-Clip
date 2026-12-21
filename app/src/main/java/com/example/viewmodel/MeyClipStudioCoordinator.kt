package com.example.viewmodel

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.ActorActionPreset
import com.example.data.CameraMoveType
import com.example.data.ExpressionPreset
import com.example.data.MediaStorageHelper
import com.example.data.ScriptBeatLine
import com.example.data.SecurePrefsManager
import com.example.data.TimelineProject
import com.example.data.db.AnimationProjectEntity
import com.example.data.db.MeyClipDatabase
import com.example.data.db.ProjectRepository
import com.example.engine.FFmpegStudioEngine
import com.example.engine.meyclip.AnimationRenderStage
import com.example.engine.meyclip.AudioWaveformAnalyzer
import com.example.engine.meyclip.MeyClipRenderPipeline
import com.example.engine.meyclip.RenderProgressSnapshot
import com.example.engine.meyclip.RenderQualityMode
import com.example.ui.components.AppUpdateUiState
import com.example.ui.components.LogLevel
import com.example.ui.screens.AnimationStudioState
import com.example.update.AppUpdateManager
import com.example.update.DownloadIntegrityResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class MeyClipStudioCoordinator(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val prefs: SecurePrefsManager,
    private val ffmpeg: FFmpegStudioEngine,
    private val appendLog: (String, String, LogLevel) -> Unit
) {
    private val database = MeyClipDatabase.getInstance(appContext)
    private val repository = ProjectRepository(database.projectDao())
    private val renderPipeline = MeyClipRenderPipeline(appContext, ffmpeg)

    private val _animationState = MutableStateFlow(AnimationStudioState())
    val animationState: StateFlow<AnimationStudioState> = _animationState.asStateFlow()

    private val _updateState = MutableStateFlow(
        AppUpdateUiState(
            repoSlug = prefs.getGithubRepo(),
            installedVersion = BuildConfig.VERSION_NAME
        )
    )
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private var saveProjectJob: Job? = null

    fun initialize() {
        scope.launch {
            runCatching { repository.ensureSeedProjects() }
                .onFailure { appendLog("DB", "Seed init warning: ${it.localizedMessage}", LogLevel.WARN) }

            repository.projects.collect { list ->
                val currentId = _animationState.value.activeProject.id
                val matching = list.firstOrNull { it.id == currentId } ?: list.firstOrNull()
                _animationState.update { st ->
                    val resolvedActive = if (list.isNotEmpty() && list.none { it.id == st.activeProject.id }) {
                        repository.decodeProject(list.first().projectJson)
                    } else {
                        st.activeProject
                    }
                    val existingMp4 = matching?.lastRenderedMp4Path?.let(::File)?.takeIf { it.exists() }
                    val existingThumb = matching?.lastThumbnailPath?.let(::File)?.takeIf { it.exists() }
                    st.copy(
                        activeProject = resolvedActive,
                        savedProjects = list,
                        renderedMp4File = st.renderedMp4File ?: existingMp4,
                        renderedThumbFile = st.renderedThumbFile ?: existingThumb
                    )
                }
            }
        }
        checkForAppUpdates(silent = true)
    }

    // --- OFFLINE 3D+2D PROJECT MANAGEMENT ---
    fun selectProject(entity: AnimationProjectEntity) {
        val decoded = repository.decodeProject(entity.projectJson)
        val mp4 = entity.lastRenderedMp4Path?.let(::File)?.takeIf { it.exists() }
        val thumb = entity.lastThumbnailPath?.let(::File)?.takeIf { it.exists() }
        _animationState.update {
            it.copy(
                activeProject = decoded,
                selectedBeatIndex = 0,
                renderedMp4File = mp4,
                renderedThumbFile = thumb,
                renderedSrtFile = null,
                statusMessage = "Loaded '${decoded.title}'",
                errorMessage = null
            )
        }
        appendLog("PROJECT", "Opened Room project '${decoded.title}'", LogLevel.INFO)
    }

    fun createNewProject() {
        val ts = System.currentTimeMillis()
        val newProj = TimelineProject(
            id = "proj_$ts",
            title = "គម្រោង MEY-CLIP ថ្មី",
            slug = "mey-clip-$ts"
        )
        scope.launch {
            repository.saveProject(newProj)
            _animationState.update {
                it.copy(
                    activeProject = newProj,
                    selectedBeatIndex = 0,
                    renderedMp4File = null,
                    renderedThumbFile = null,
                    renderedSrtFile = null,
                    statusMessage = "Created new offline MEY-CLIP project",
                    errorMessage = null
                )
            }
            appendLog("PROJECT", "Created Room project ${newProj.id}", LogLevel.SUCCESS)
        }
    }

    fun duplicateProject(sourceId: String) {
        scope.launch {
            val copy = repository.duplicateProject(sourceId)
            if (copy != null) {
                _animationState.update {
                    it.copy(
                        activeProject = copy,
                        selectedBeatIndex = 0,
                        renderedMp4File = null,
                        renderedThumbFile = null,
                        statusMessage = "Duplicated '${copy.title}'"
                    )
                }
                appendLog("PROJECT", "Duplicated project -> ${copy.id}", LogLevel.SUCCESS)
            }
        }
    }

    fun deleteProject(id: String) {
        scope.launch {
            repository.deleteProject(id)
            appendLog("PROJECT", "Deleted project $id", LogLevel.WARN)
        }
    }

    fun updateActiveProject(updated: TimelineProject) {
        _animationState.update {
            it.copy(
                activeProject = updated,
                renderedMp4File = null,
                errorMessage = null
            )
        }
        saveProjectJob?.cancel()
        saveProjectJob = scope.launch {
            delay(350L)
            repository.saveProject(updated)
        }
    }

    fun selectBeatIndex(index: Int) {
        _animationState.update {
            val maxIdx = (it.activeProject.beats.size - 1).coerceAtLeast(0)
            it.copy(selectedBeatIndex = index.coerceIn(0, maxIdx))
        }
    }

    fun addTimelineBeat() {
        val current = _animationState.value.activeProject
        val lastEnd = current.beats.lastOrNull()?.endSec ?: 0f
        val nextNum = current.beats.size + 1
        val newBeat = ScriptBeatLine(
            id = "s${String.format(Locale.US, "%02d", nextNum)}",
            startSec = lastEnd,
            endSec = (lastEnd + 2.8f).coerceAtMost(90f),
            khmerText = "ចំណុចពន្យល់ថ្មីទី $nextNum",
            heroAction = ActorActionPreset.POINT,
            heroExpression = ExpressionPreset.CURIOUS,
            cameraMove = CameraMoveType.FULL_ACTION
        )
        val updated = current.copy(beats = current.beats + newBeat)
        updateActiveProject(updated)
        selectBeatIndex(updated.beats.lastIndex)
    }

    fun attachVoiceAudioUri(uri: Uri) {
        scope.launch {
            _animationState.update { it.copy(statusMessage = "Analyzing voice waveform...", errorMessage = null) }
            runCatching {
                val file = MediaStorageHelper.copyUriToWorkFile(appContext, uri, "narration_voice", "wav")
                val label = MediaStorageHelper.queryDisplayName(appContext, uri) ?: file.name
                val analysis = AudioWaveformAnalyzer.analyzeAudio(appContext, file, ffmpeg)
                Triple(file, label, analysis)
            }.onSuccess { (file, label, analysis) ->
                val cur = _animationState.value.activeProject
                val syncedBeats = AudioWaveformAnalyzer.autoSyncBeatsToPeaks(
                    beats = cur.beats,
                    peaks = analysis.peaks,
                    totalDurationSec = analysis.durationSec
                )
                val updated = cur.copy(
                    customVoicePath = file.absolutePath,
                    customVoiceLabel = label,
                    waveformPeaks = analysis.peaks,
                    beats = syncedBeats
                )
                updateActiveProject(updated)
                _animationState.update {
                    it.copy(statusMessage = "Synced ${syncedBeats.size} beats to $label (${String.format(Locale.US, "%.1fs", analysis.durationSec)})")
                }
                appendLog("VOICE_SYNC", "Loaded $label & synced ${syncedBeats.size} beats", LogLevel.SUCCESS)
            }.onFailure { err ->
                _animationState.update { it.copy(errorMessage = err.localizedMessage) }
                appendLog("VOICE_SYNC", "Audio analyze failed: ${err.localizedMessage}", LogLevel.ERROR)
            }
        }
    }

    fun autoSyncBeatsToVoice() {
        val cur = _animationState.value.activeProject
        val peaks = cur.waveformPeaks
        if (peaks.isEmpty()) {
            _animationState.update { it.copy(errorMessage = "Import an audio track first to sync beats.") }
            return
        }
        val voiceFile = cur.customVoicePath?.let(::File)?.takeIf { it.exists() }
        scope.launch {
            val dur = if (voiceFile != null) {
                AudioWaveformAnalyzer.analyzeAudio(appContext, voiceFile, ffmpeg).durationSec
            } else cur.totalDurationSec
            val synced = AudioWaveformAnalyzer.autoSyncBeatsToPeaks(cur.beats, peaks, dur)
            updateActiveProject(cur.copy(beats = synced))
            _animationState.update {
                it.copy(statusMessage = "Snapped ${synced.size} beat cuts to voice pauses")
            }
            appendLog("VOICE_SYNC", "Re-snapped beats to speech valleys", LogLevel.SUCCESS)
        }
    }

    fun clearVoiceAudio() {
        val cur = _animationState.value.activeProject
        updateActiveProject(cur.copy(customVoicePath = null, customVoiceLabel = null, waveformPeaks = emptyList()))
        _animationState.update { it.copy(statusMessage = "Cleared custom narration track") }
    }

    fun renderMeyClipProject(qualityMode: RenderQualityMode = RenderQualityMode.FINAL_1080P_FULL) {
        val st = _animationState.value
        val activeStage = st.renderSnapshot.stage
        if (activeStage == AnimationRenderStage.LOADING ||
            activeStage == AnimationRenderStage.SKETCHING ||
            activeStage == AnimationRenderStage.PROCESSING
        ) return

        val project = st.activeProject
        val beatIdx = st.selectedBeatIndex
        scope.launch {
            repository.saveProject(project)
            _animationState.update {
                it.copy(
                    errorMessage = null,
                    statusMessage = "Starting ${qualityMode.label} local encoder..."
                )
            }
            val result = renderPipeline.renderProjectMp4AndThumbnail(
                project = project,
                qualityMode = qualityMode,
                selectedBeatIndex = beatIdx,
                onProgress = { snapshot ->
                    _animationState.update { it.copy(renderSnapshot = snapshot) }
                },
                onLog = { msg -> appendLog("MEY-CLIP", msg, LogLevel.INFO) }
            )

            result.onSuccess { (mp4, thumb, srt) ->
                repository.saveProject(project, mp4.absolutePath, thumb.absolutePath)
                _animationState.update {
                    it.copy(
                        renderedMp4File = mp4,
                        renderedThumbFile = thumb,
                        renderedSrtFile = srt,
                        renderSnapshot = RenderProgressSnapshot(
                            stage = AnimationRenderStage.COMPLETED,
                            progress = 1f,
                            currentFrame = it.renderSnapshot.totalFrames,
                            totalFrames = it.renderSnapshot.totalFrames,
                            label = "Animation Completed!"
                        ),
                        statusMessage = "Rendered ${qualityMode.label} (${mp4.length() / 1024} KB) + 4:5 Cover + SRT"
                    )
                }
                appendLog("MEY-CLIP", "Render complete: ${mp4.name}", LogLevel.SUCCESS)
            }.onFailure { err ->
                _animationState.update {
                    it.copy(
                        renderSnapshot = RenderProgressSnapshot(
                            stage = AnimationRenderStage.ERROR,
                            progress = 1f,
                            label = err.localizedMessage ?: "Render failed"
                        ),
                        errorMessage = err.localizedMessage ?: "MEY-CLIP render failed"
                    )
                }
                appendLog("MEY-CLIP", "Render error: ${err.localizedMessage}", LogLevel.ERROR)
            }
        }
    }

    fun dismissRenderOverlay() {
        _animationState.update { it.copy(renderSnapshot = RenderProgressSnapshot(stage = AnimationRenderStage.IDLE)) }
    }

    fun exportMeyClipOutputs() {
        val st = _animationState.value
        val mp4 = st.renderedMp4File ?: return
        val thumb = st.renderedThumbFile
        val srt = st.renderedSrtFile
        scope.launch {
            runCatching {
                val treeUri = prefs.getOutputTreeUri()
                val vPath = MediaStorageHelper.exportToDestination(
                    appContext, mp4, mp4.name, MediaStorageHelper.ExportKind.VIDEO, treeUri
                )
                if (thumb != null && thumb.exists()) {
                    MediaStorageHelper.exportToDestination(
                        appContext, thumb, thumb.name, MediaStorageHelper.ExportKind.IMAGE_JPG, treeUri
                    )
                }
                if (srt != null && srt.exists()) {
                    MediaStorageHelper.exportToDestination(
                        appContext, srt, srt.name, MediaStorageHelper.ExportKind.SUBTITLE_SRT, treeUri
                    )
                }
                vPath
            }.onSuccess { path ->
                _animationState.update { it.copy(statusMessage = "Exported MP4, Cover & SRT -> $path") }
                appendLog("EXPORT", "Exported MEY-CLIP bundle to $path", LogLevel.SUCCESS)
            }.onFailure { err ->
                _animationState.update { it.copy(errorMessage = err.localizedMessage) }
                appendLog("EXPORT", "Export failed: ${err.localizedMessage}", LogLevel.ERROR)
            }
        }
    }

    // --- GITHUB RELEASES SELF-UPDATER, SHA-256 & SIGNING VERIFIER ---
    fun updateGithubRepo(repoSlug: String) {
        prefs.saveGithubRepo(repoSlug)
        _updateState.update {
            it.copy(
                repoSlug = repoSlug,
                verifiedApkFile = null,
                shaVerified = null,
                shaStatusMessage = null,
                signingStatusMessage = null,
                isSignatureCompatible = null,
                errorMessage = null
            )
        }
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        val repo = _updateState.value.repoSlug.trim().ifBlank { "MEYYYNASH/MEY-Clip" }
        if (_updateState.value.isChecking) return
        scope.launch {
            _updateState.update {
                it.copy(isChecking = true, errorMessage = if (silent) it.errorMessage else null)
            }
            AppUpdateManager.checkLatestRelease(repo, BuildConfig.VERSION_NAME)
                .onSuccess { info ->
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            releaseInfo = info,
                            verifiedApkFile = null,
                            verifiedSha256 = null,
                            shaVerified = null,
                            shaStatusMessage = null,
                            signingStatusMessage = null,
                            isSignatureCompatible = null,
                            errorMessage = null
                        )
                    }
                    val tagInfo = if (info.isUpdateAvailable) {
                        "Update available: ${info.latestTag} (installed v${info.installedVersion})"
                    } else {
                        "Up to date (v${info.installedVersion}, latest ${info.latestTag})"
                    }
                    appendLog("UPDATER", tagInfo, if (info.isUpdateAvailable) LogLevel.SUCCESS else LogLevel.INFO)
                }
                .onFailure { err ->
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            errorMessage = if (silent) null else (err.localizedMessage ?: "Failed to check GitHub Releases")
                        )
                    }
                    if (!silent) {
                        appendLog("UPDATER", "Update check failed: ${err.localizedMessage}", LogLevel.ERROR)
                    }
                }
        }
    }

    fun downloadAndVerifyUpdate() {
        val st = _updateState.value
        val info = st.releaseInfo ?: return
        val downloadUrl = info.apkDownloadUrl ?: run {
            _updateState.update { it.copy(errorMessage = "Release ${info.latestTag} has no downloadable APK asset.") }
            return
        }
        val fileName = info.apkAssetName ?: "MEY-CLIP-${info.latestTag}.apk"
        if (st.isDownloading) return

        scope.launch {
            _updateState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    downloadedMb = 0f,
                    totalMb = (info.apkSizeBytes / (1024f * 1024f)).coerceAtLeast(0f),
                    verifiedApkFile = null,
                    shaVerified = null,
                    shaStatusMessage = "Downloading APK & computing SHA-256...",
                    signingStatusMessage = null,
                    isSignatureCompatible = null,
                    errorMessage = null
                )
            }
            val result = AppUpdateManager.downloadAndVerifyApk(
                context = appContext,
                downloadUrl = downloadUrl,
                fileName = fileName,
                expectedSha256 = info.expectedSha256
            ) { downBytes, totalBytes, frac ->
                _updateState.update {
                    it.copy(
                        downloadProgress = frac,
                        downloadedMb = downBytes / (1024f * 1024f),
                        totalMb = if (totalBytes > 0L) totalBytes / (1024f * 1024f) else it.totalMb
                    )
                }
            }

            when (result) {
                is DownloadIntegrityResult.Verified -> {
                    val shortHash = "${result.actualSha256.take(16)}...${result.actualSha256.takeLast(12)}"
                    val msg = if (result.expectedSha256 != null) {
                        "SHA-256 MATCH VERIFIED ($shortHash)"
                    } else {
                        "Downloaded SHA-256: $shortHash (no checksum file in release)"
                    }
                    val compat = result.signingCompat
                    _updateState.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            verifiedApkFile = result.file,
                            verifiedSha256 = result.actualSha256,
                            shaVerified = true,
                            shaStatusMessage = msg,
                            signingStatusMessage = compat?.statusMessage,
                            isSignatureCompatible = compat?.isCompatible,
                            errorMessage = if (compat?.isCompatible == false) compat.statusMessage else null
                        )
                    }
                    appendLog("UPDATER", msg, LogLevel.SUCCESS)
                    compat?.let {
                        appendLog("UPDATER_CERT", it.statusMessage, if (it.isCompatible) LogLevel.SUCCESS else LogLevel.WARN)
                    }
                }
                is DownloadIntegrityResult.IntegrityMismatch -> {
                    val msg = "SHA-256 MISMATCH! File deleted for security."
                    _updateState.update {
                        it.copy(
                            isDownloading = false,
                            verifiedApkFile = null,
                            shaVerified = false,
                            shaStatusMessage = "Expected ${result.expectedSha256.take(12)} != Actual ${result.actualSha256.take(12)}",
                            errorMessage = msg
                        )
                    }
                    appendLog("UPDATER", msg, LogLevel.ERROR)
                }
                is DownloadIntegrityResult.Failed -> {
                    _updateState.update {
                        it.copy(
                            isDownloading = false,
                            shaVerified = false,
                            errorMessage = result.message
                        )
                    }
                    appendLog("UPDATER", result.message, LogLevel.ERROR)
                }
            }
        }
    }

    fun installVerifiedApk() {
        val apk = _updateState.value.verifiedApkFile ?: return
        AppUpdateManager.launchOfficialPackageInstaller(appContext, apk)
            .onSuccess {
                appendLog("UPDATER", "Opened Android Package Installer for ${apk.name}", LogLevel.SUCCESS)
            }
            .onFailure { err ->
                _updateState.update { it.copy(errorMessage = err.localizedMessage) }
                appendLog("UPDATER", err.localizedMessage ?: "Installer blocked", LogLevel.WARN)
            }
    }
}
