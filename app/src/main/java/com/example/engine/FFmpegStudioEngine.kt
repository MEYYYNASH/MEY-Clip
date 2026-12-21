package com.example.engine

import android.content.Context
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import com.example.data.MediaStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

data class VideoProbeInfo(
    val fileName: String,
    val codec: String,
    val width: Int,
    val height: Int,
    val fps: Double,
    val durationSec: Double,
    val sizeBytes: Long,
    val integratedLufs: Double?,
    val truePeakDb: Double?,
    val lraLu: Double?
)

data class SfxMixTrack(
    val file: File,
    val volume: Float,
    val loop: Boolean
)

class FFmpegStudioEngine(private val context: Context) {

    sealed class Result<out T> {
        data class Success<T>(val value: T) : Result<T>()
        data class Error(val message: String) : Result<Nothing>()
    }

    private fun escapeFilterText(text: String): String {
        return text
            .replace("\\", "\\\\")
            .replace(":", "\\:")
            .replace("'", "\\'")
            .replace("\n", " ")
    }

    private fun escapeFilterPath(path: String): String {
        return path
            .replace("\\", "\\\\")
            .replace(":", "\\:")
            .replace("'", "\\'")
    }

    suspend fun runFfmpeg(
        command: String,
        onLog: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        onLog("ffmpeg $command")
        suspendCancellableCoroutine { cont ->
            val session = FFmpegKit.executeAsync(
                command,
                { completed ->
                    val code = completed.returnCode
                    if (ReturnCode.isSuccess(code)) {
                        cont.resume(Result.Success(completed.output ?: ""))
                    } else if (ReturnCode.isCancel(code)) {
                        cont.resume(Result.Error("FFmpeg job cancelled"))
                    } else {
                        val tail = completed.allLogsAsString.orEmpty().lines().takeLast(8).joinToString("\n")
                        cont.resume(Result.Error("FFmpeg failed (code=$code): $tail"))
                    }
                },
                { log ->
                    val msg = log.message?.trim().orEmpty()
                    if (msg.isNotEmpty() && !msg.startsWith("frame=")) {
                        onLog(msg)
                    }
                },
                { /* stats handled optionally */ }
            )
            cont.invokeOnCancellation {
                FFmpegKit.cancel(session.sessionId)
            }
        }
    }

    /**
     * Mode 1: Compile rendered 2D Canvas frames + HarfBuzz Khmer title + -14 LUFS SFX audio into 1080x1920 30fps MP4.
     */
    suspend fun renderMode1CoverVideo(
        framesDir: File,
        sfxAudioFile: File,
        khmerTitle: String,
        useKoulenFont: Boolean,
        durationSec: Float,
        outputFile: File,
        onLog: (String) -> Unit
    ): Result<File> {
        val (koulenFont, notoFont) = MediaStorageHelper.ensureBundledResources(context)
        val fontFile = if (useKoulenFont) koulenFont else notoFont
        FFmpegKitConfig.setFontDirectory(context, fontFile.parentFile?.absolutePath ?: context.filesDir.absolutePath, null)

        val titleClean = khmerTitle.trim()
        val drawTextFilter = if (titleClean.isNotEmpty()) {
            ",drawtext=fontfile='${escapeFilterPath(fontFile.absolutePath)}':text='${escapeFilterText(titleClean)}':fontcolor=0xE6E6E6:fontsize=64:borderw=4:bordercolor=0x111218@0.85:shadowx=0:shadowy=4:shadowcolor=0x000000@0.75:x=(w-text_w)/2:y=h*0.12"
        } else ""

        val vf = "scale=1080:1920:flags=lanczos,fps=30,format=yuv420p$drawTextFilter"
        val af = "aloop=loop=-1:size=2000000,atrim=0:${String.format(Locale.US, "%.2f", durationSec)},loudnorm=I=-14:TP=-1.0:LRA=7"

        val cmd = buildString {
            append("-y -framerate 30 -i \"${framesDir.absolutePath}/frame_%04d.jpg\" ")
            append("-i \"${sfxAudioFile.absolutePath}\" ")
            append("-t ${String.format(Locale.US, "%.2f", durationSec)} ")
            append("-vf \"$vf\" -af \"$af\" ")
            append("-c:v libx264 -preset veryfast -crf 20 -pix_fmt yuv420p ")
            append("-c:a aac -b:a 192k -ar 44100 -ac 2 -movflags +faststart ")
            append("\"${outputFile.absolutePath}\"")
        }

        return when (val r = runFfmpeg(cmd, onLog)) {
            is Result.Success -> Result.Success(outputFile)
            is Result.Error -> r
        }
    }

    /**
     * Mode 2: Animate existing PNG/JPG with Ken Burns zoompan, lightning flash, drifting mist overlay,
     * HarfBuzz-shaped Khmer title overlay, and -14 LUFS horror/story SFX audio mix.
     */
    suspend fun renderMode2ImageCoverVideo(
        imageFile: File,
        sfxAudioFile: File,
        khmerTitle: String,
        useKoulenFont: Boolean,
        durationSec: Float,
        enableLightning: Boolean,
        enableMist: Boolean,
        outputFile: File,
        onLog: (String) -> Unit
    ): Result<File> {
        val (koulenFont, notoFont) = MediaStorageHelper.ensureBundledResources(context)
        val fontFile = if (useKoulenFont) koulenFont else notoFont
        FFmpegKitConfig.setFontDirectory(context, fontFile.parentFile?.absolutePath ?: context.filesDir.absolutePath, null)

        val mistFile = File(context.cacheDir, "work/mist_overlay.png").apply { parentFile?.mkdirs() }
        if (enableMist && (!mistFile.exists() || mistFile.length() == 0L)) {
            KhmerSceneRenderer.generateMistOverlayPng(mistFile)
        }

        val frames = (durationSec * 30f).toInt().coerceIn(90, 150)
        val zoomFilter = "scale=2160:3840:force_original_aspect_ratio=increase,crop=2160:3840,zoompan=z='min(zoom+0.0018,1.28)':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=$frames:s=1080x1920:fps=30"
        val flashFilter = if (enableLightning) {
            ",eq=brightness='if(between(t,1.2,1.34)+between(t,2.7,2.82),0.32,0)'"
        } else ""
        val titleClean = khmerTitle.trim()
        val drawTextFilter = if (titleClean.isNotEmpty()) {
            ",drawtext=fontfile='${escapeFilterPath(fontFile.absolutePath)}':text='${escapeFilterText(titleClean)}':fontcolor=0xE6E6E6:fontsize=66:borderw=4:bordercolor=0x111218@0.9:shadowx=0:shadowy=4:shadowcolor=0x000000@0.8:x=(w-text_w)/2:y=h*0.13"
        } else ""

        val af = "aloop=loop=-1:size=2000000,atrim=0:${String.format(Locale.US, "%.2f", durationSec)},loudnorm=I=-14:TP=-1.0:LRA=7"

        val cmd = if (enableMist) {
            val filterComplex = "[0:v]$zoomFilter$flashFilter[bg];[1:v]scale=1280:1920,format=rgba[mist];[bg][mist]overlay=x='-t*42':y='0':shortest=1$drawTextFilter,format=yuv420p[vout]"
            buildString {
                append("-y -loop 1 -i \"${imageFile.absolutePath}\" ")
                append("-loop 1 -i \"${mistFile.absolutePath}\" ")
                append("-i \"${sfxAudioFile.absolutePath}\" ")
                append("-filter_complex \"$filterComplex\" ")
                append("-map \"[vout]\" -map 2:a ")
                append("-af \"$af\" ")
                append("-t ${String.format(Locale.US, "%.2f", durationSec)} ")
                append("-c:v libx264 -preset veryfast -crf 20 -pix_fmt yuv420p ")
                append("-c:a aac -b:a 192k -ar 44100 -ac 2 -movflags +faststart ")
                append("\"${outputFile.absolutePath}\"")
            }
        } else {
            val vf = "$zoomFilter$flashFilter$drawTextFilter,format=yuv420p"
            buildString {
                append("-y -loop 1 -i \"${imageFile.absolutePath}\" ")
                append("-i \"${sfxAudioFile.absolutePath}\" ")
                append("-vf \"$vf\" -af \"$af\" ")
                append("-t ${String.format(Locale.US, "%.2f", durationSec)} ")
                append("-c:v libx264 -preset veryfast -crf 20 -pix_fmt yuv420p ")
                append("-c:a aac -b:a 192k -ar 44100 -ac 2 -movflags +faststart ")
                append("\"${outputFile.absolutePath}\"")
            }
        }

        return when (val r = runFfmpeg(cmd, onLog)) {
            is Result.Success -> Result.Success(outputFile)
            is Result.Error -> r
        }
    }

    /**
     * Prepend/Concatenate the generated 3-5s cover MP4 onto any full MP4 video from phone storage.
     */
    suspend fun prependCoverToVideo(
        coverFile: File,
        mainVideoFile: File,
        outputFile: File,
        onLog: (String) -> Unit
    ): Result<File> {
        val probeMain = FFprobeKit.getMediaInformation(mainVideoFile.absolutePath)
        val hasAudio = probeMain.mediaInformation?.streams?.any { it.type == "audio" } == true

        val cmd = if (hasAudio) {
            val fc = "[0:v]scale=1080:1920:force_original_aspect_ratio=decrease,pad=1080:1920:(ow-iw)/2:(oh-ih)/2,setsar=1,fps=30[v0];" +
                "[1:v]scale=1080:1920:force_original_aspect_ratio=decrease,pad=1080:1920:(ow-iw)/2:(oh-ih)/2,setsar=1,fps=30[v1];" +
                "[0:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo[a0];" +
                "[1:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo[a1];" +
                "[v0][a0][v1][a1]concat=n=2:v=1:a=1[vout][aout]"
            "-y -i \"${coverFile.absolutePath}\" -i \"${mainVideoFile.absolutePath}\" " +
                "-filter_complex \"$fc\" -map \"[vout]\" -map \"[aout]\" " +
                "-c:v libx264 -preset veryfast -crf 21 -pix_fmt yuv420p -c:a aac -b:a 192k -movflags +faststart " +
                "\"${outputFile.absolutePath}\""
        } else {
            val fc = "[0:v]scale=1080:1920:force_original_aspect_ratio=decrease,pad=1080:1920:(ow-iw)/2:(oh-ih)/2,setsar=1,fps=30[v0];" +
                "[1:v]scale=1080:1920:force_original_aspect_ratio=decrease,pad=1080:1920:(ow-iw)/2:(oh-ih)/2,setsar=1,fps=30[v1];" +
                "[v0][v1]concat=n=2:v=1:a=0[vout]"
            "-y -i \"${coverFile.absolutePath}\" -i \"${mainVideoFile.absolutePath}\" " +
                "-filter_complex \"$fc\" -map \"[vout]\" -map 0:a? " +
                "-c:v libx264 -preset veryfast -crf 21 -pix_fmt yuv420p -c:a aac -b:a 192k -movflags +faststart " +
                "\"${outputFile.absolutePath}\""
        }

        return when (val r = runFfmpeg(cmd, onLog)) {
            is Result.Success -> Result.Success(outputFile)
            is Result.Error -> r
        }
    }

    /**
     * Adjust audio playback speed via FFmpeg atempo and optionally export to .wav or .mp3.
     */
    suspend fun convertAndSpeedAudio(
        inputFile: File,
        speed: Float,
        outputFile: File,
        isMp3: Boolean,
        onLog: (String) -> Unit
    ): Result<File> {
        val clamped = speed.coerceIn(0.6f, 1.8f)
        val codecArgs = if (isMp3) "-c:a libmp3lame -b:a 192k" else "-c:a pcm_s16le -ar 44100 -ac 2"
        val cmd = "-y -i \"${inputFile.absolutePath}\" -af \"atempo=${String.format(Locale.US, "%.2f", clamped)}\" $codecArgs \"${outputFile.absolutePath}\""
        return when (val r = runFfmpeg(cmd, onLog)) {
            is Result.Success -> Result.Success(outputFile)
            is Result.Error -> r
        }
    }

    /**
     * Mix voice track + looping background ambience + impact SFX with volume sliders and
     * FFmpeg EBU R128 loudness normalization (loudnorm=I=-14:TP=-1.0:LRA=7).
     */
    suspend fun masterAudioMix(
        voiceTrack: SfxMixTrack?,
        ambienceTrack: SfxMixTrack?,
        impactTrack: SfxMixTrack?,
        targetDurationSec: Float,
        outputFile: File,
        exportMp3: Boolean,
        onLog: (String) -> Unit
    ): Result<File> {
        val inputs = mutableListOf<String>()
        val filterChains = mutableListOf<String>()
        val mixLabels = mutableListOf<String>()

        var idx = 0
        if (voiceTrack != null) {
            inputs += "-i \"${voiceTrack.file.absolutePath}\""
            filterChains += "[$idx:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo,volume=${String.format(Locale.US, "%.2f", voiceTrack.volume)}[a$idx]"
            mixLabels += "[a$idx]"
            idx++
        }
        if (ambienceTrack != null) {
            inputs += "-i \"${ambienceTrack.file.absolutePath}\""
            val loopPart = if (ambienceTrack.loop) "aloop=loop=-1:size=2000000," else ""
            filterChains += "[$idx:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo,${loopPart}atrim=0:${String.format(Locale.US, "%.2f", targetDurationSec)},volume=${String.format(Locale.US, "%.2f", ambienceTrack.volume)}[a$idx]"
            mixLabels += "[a$idx]"
            idx++
        }
        if (impactTrack != null) {
            inputs += "-i \"${impactTrack.file.absolutePath}\""
            filterChains += "[$idx:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo,volume=${String.format(Locale.US, "%.2f", impactTrack.volume)}[a$idx]"
            mixLabels += "[a$idx]"
            idx++
        }

        if (idx == 0) return Result.Error("Select at least one audio layer to master.")

        val mixChain = if (idx == 1) {
            "${mixLabels[0]}loudnorm=I=-14:TP=-1.0:LRA=7[aout]"
        } else {
            "${mixLabels.joinToString("")}amix=inputs=$idx:duration=longest:dropout_transition=2,loudnorm=I=-14:TP=-1.0:LRA=7[aout]"
        }
        filterChains += mixChain

        val codecArgs = if (exportMp3) "-c:a libmp3lame -b:a 192k" else "-c:a pcm_s16le -ar 44100 -ac 2"
        val cmd = "-y ${inputs.joinToString(" ")} -filter_complex \"${filterChains.joinToString(";")}\" -map \"[aout]\" $codecArgs \"${outputFile.absolutePath}\""
        return when (val r = runFfmpeg(cmd, onLog)) {
            is Result.Success -> Result.Success(outputFile)
            is Result.Error -> r
        }
    }

    /**
     * Multi-beat SoundReal pipeline:
     * Mixes optional voice track (1.0), looped ducked ambience bed (0.20 under speech / 0.36 without),
     * and up to 8 beat-synced spot foley events delayed via FFmpeg adelay to exact beat timestamps,
     * followed by EBU R128 -14 LUFS loudnorm.
     */
    suspend fun mixTimelineSoundReal(
        voiceFile: File?,
        ambienceFile: File,
        spotEvents: List<Pair<File, Float>>,
        targetDurationSec: Float,
        outputFile: File,
        onLog: (String) -> Unit
    ): Result<File> {
        val inputs = mutableListOf<String>()
        val chains = mutableListOf<String>()
        val labels = mutableListOf<String>()
        var idx = 0

        val hasVoice = voiceFile != null && voiceFile.exists() && voiceFile.length() > 0L
        if (hasVoice) {
            inputs += "-i \"${voiceFile!!.absolutePath}\""
            chains += "[$idx:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo,atrim=0:${String.format(Locale.US, "%.2f", targetDurationSec)},volume=1.0[a$idx]"
            labels += "[a$idx]"
            idx++
        }

        val ambVol = if (hasVoice) 0.20f else 0.36f
        inputs += "-i \"${ambienceFile.absolutePath}\""
        chains += "[$idx:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo,aloop=loop=-1:size=2000000,atrim=0:${String.format(Locale.US, "%.2f", targetDurationSec)},volume=${String.format(Locale.US, "%.2f", ambVol)}[a$idx]"
        labels += "[a$idx]"
        idx++

        spotEvents.take(8).forEach { (sfxFile, atSec) ->
            if (sfxFile.exists() && atSec < targetDurationSec) {
                val delayMs = (atSec * 1000f).toLong().coerceAtLeast(0L)
                inputs += "-i \"${sfxFile.absolutePath}\""
                chains += "[$idx:a]aresample=44100,aformat=sample_fmts=fltp:channel_layouts=stereo,adelay=${delayMs}|${delayMs},volume=0.42[a$idx]"
                labels += "[a$idx]"
                idx++
            }
        }

        val mixChain = if (labels.size == 1) {
            "${labels[0]}loudnorm=I=-14:TP=-1.0:LRA=7[aout]"
        } else {
            "${labels.joinToString("")}amix=inputs=${labels.size}:duration=longest:dropout_transition=1,atrim=0:${String.format(Locale.US, "%.2f", targetDurationSec)},loudnorm=I=-14:TP=-1.0:LRA=7[aout]"
        }
        chains += mixChain

        val cmd = "-y ${inputs.joinToString(" ")} -filter_complex \"${chains.joinToString(";")}\" -map \"[aout]\" -c:a pcm_s16le -ar 44100 -ac 2 \"${outputFile.absolutePath}\""
        return when (val r = runFfmpeg(cmd, onLog)) {
            is Result.Success -> Result.Success(outputFile)
            is Result.Error -> r
        }
    }

    /**
     * Run ffprobe + ebur128 loudness analysis on any local MP4/audio file.
     */
    suspend fun inspectMedia(
        file: File,
        displayName: String,
        onLog: (String) -> Unit
    ): Result<VideoProbeInfo> = withContext(Dispatchers.IO) {
        onLog("ffprobe ${file.name}")
        val session = FFprobeKit.getMediaInformation(file.absolutePath)
        val info = session.mediaInformation
            ?: return@withContext Result.Error("FFprobe could not read media metadata.")

        val videoStream = info.streams?.firstOrNull { it.type == "video" }
        val audioStream = info.streams?.firstOrNull { it.type == "audio" }
        val codec = videoStream?.codec ?: audioStream?.codec ?: "unknown"
        val width = videoStream?.width?.toInt() ?: 0
        val height = videoStream?.height?.toInt() ?: 0
        val fpsRaw = videoStream?.averageFrameRate ?: videoStream?.realFrameRate ?: "0/1"
        val fps = parseFraction(fpsRaw)
        val duration = info.duration?.toDoubleOrNull() ?: 0.0

        var integratedLufs: Double? = null
        var truePeak: Double? = null
        var lra: Double? = null

        if (audioStream != null) {
            onLog("ffmpeg ebur128 loudness scan...")
            val eburSession = FFmpegKit.execute("-nostats -i \"${file.absolutePath}\" -filter_complex ebur128=peak=true -f null -")
            val logs = eburSession.allLogsAsString.orEmpty()
            val summaryBlock = logs.substringAfterLast("Summary:", "")
            Regex("""I:\s*(-?\d+(?:\.\d+)?)\s*LUFS""").find(summaryBlock)?.let {
                integratedLufs = it.groupValues[1].toDoubleOrNull()
            }
            Regex("""LRA:\s*(-?\d+(?:\.\d+)?)\s*LU""").find(summaryBlock)?.let {
                lra = it.groupValues[1].toDoubleOrNull()
            }
            Regex("""Peak:\s*(-?\d+(?:\.\d+)?)\s*dBFS""").find(summaryBlock)?.let {
                truePeak = it.groupValues[1].toDoubleOrNull()
            }
            onLog("ebur128 -> I=${integratedLufs ?: "N/A"} LUFS, LRA=${lra ?: "N/A"} LU")
        }

        Result.Success(
            VideoProbeInfo(
                fileName = displayName,
                codec = codec,
                width = width,
                height = height,
                fps = fps,
                durationSec = duration,
                sizeBytes = file.length(),
                integratedLufs = integratedLufs,
                truePeakDb = truePeak,
                lraLu = lra
            )
        )
    }

    /**
     * Extract a full-res still PNG at any timestamp.
     */
    suspend fun extractFramePng(
        videoFile: File,
        timestampSec: Double,
        outputPng: File,
        onLog: (String) -> Unit
    ): Result<File> {
        val ts = String.format(Locale.US, "%.3f", timestampSec.coerceAtLeast(0.0))
        val cmd = "-y -ss $ts -i \"${videoFile.absolutePath}\" -frames:v 1 -q:v 1 \"${outputPng.absolutePath}\""
        return when (val r = runFfmpeg(cmd, onLog)) {
            is Result.Success -> Result.Success(outputPng)
            is Result.Error -> r
        }
    }

    private fun parseFraction(frac: String): Double {
        val parts = frac.split('/')
        if (parts.size == 2) {
            val num = parts[0].toDoubleOrNull() ?: return 0.0
            val den = parts[1].toDoubleOrNull() ?: return 0.0
            if (den != 0.0) return num / den
        }
        return frac.toDoubleOrNull() ?: 0.0
    }
}
