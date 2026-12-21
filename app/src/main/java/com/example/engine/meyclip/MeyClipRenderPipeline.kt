package com.example.engine.meyclip

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.MediaStorageHelper
import com.example.data.TimelineProject
import com.example.engine.FFmpegStudioEngine
import com.example.engine.SfxMixTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

enum class AnimationRenderStage {
    IDLE,
    LOADING,
    SKETCHING,
    PROCESSING,
    COMPLETED,
    ERROR
}

data class RenderProgressSnapshot(
    val stage: AnimationRenderStage = AnimationRenderStage.IDLE,
    val progress: Float = 0f,
    val currentFrame: Int = 0,
    val totalFrames: Int = 0,
    val label: String = ""
)

enum class RenderQualityMode(
    val label: String,
    val width: Int,
    val height: Int,
    val bitrate: Int
) {
    DRAFT_540P_SHOT("Fast 540p Shot", 540, 960, 2_200_000),
    DRAFT_540P_FULL("540p Full Draft", 540, 960, 2_600_000),
    FINAL_1080P_FULL("1080x1920 Final", 1080, 1920, 6_000_000)
}

class MeyClipRenderPipeline(
    private val context: Context,
    private val ffmpeg: FFmpegStudioEngine
) {

    /**
     * Hardware MediaCodec + MediaMuxer local MP4 renderer (1080x1920 or 540x960 @ 30fps, H.264)
     * followed by FFmpegKit SoundReal -14 LUFS voice + ducked ambience + per-beat foley & .srt output.
     */
    suspend fun renderProjectMp4AndThumbnail(
        project: TimelineProject,
        qualityMode: RenderQualityMode = RenderQualityMode.FINAL_1080P_FULL,
        selectedBeatIndex: Int = 0,
        onProgress: (RenderProgressSnapshot) -> Unit,
        onLog: (String) -> Unit
    ): Result<Triple<File, File, File>> = withContext(Dispatchers.Default) {
        runCatching {
            val width = qualityMode.width
            val height = qualityMode.height
            val fps = 30

            val rangeStartSec: Float
            val rangeEndSec: Float
            if (qualityMode == RenderQualityMode.DRAFT_540P_SHOT && project.beats.isNotEmpty()) {
                val beat = project.beats[selectedBeatIndex.coerceIn(0, project.beats.lastIndex)]
                rangeStartSec = beat.startSec
                rangeEndSec = beat.endSec.coerceAtLeast(beat.startSec + 1.0f)
            } else {
                rangeStartSec = 0f
                rangeEndSec = project.totalDurationSec
            }

            val durationSec = (rangeEndSec - rangeStartSec).coerceAtLeast(1.0f)
            val totalFrames = (durationSec * fps).toInt().coerceIn(30, 2700)

            onProgress(RenderProgressSnapshot(AnimationRenderStage.LOADING, 0.04f, 0, totalFrames, "Initializing ${qualityMode.label}..."))
            val khmerTf = ResourcesCompat.getFont(context, R.font.noto_sans_khmer) ?: Typeface.DEFAULT_BOLD
            val koulenTf = ResourcesCompat.getFont(context, R.font.koulen) ?: khmerTf

            onProgress(RenderProgressSnapshot(AnimationRenderStage.SKETCHING, 0.14f, 0, totalFrames, "Sketching 3D+2D Stage..."))
            val rendersDir = File(context.filesDir, "mey_clip_renders").apply { mkdirs() }
            val silentVideoFile = File(rendersDir, "${project.slug}_video_${System.currentTimeMillis()}.mp4")
            val masteredAudioFile = File(rendersDir, "${project.slug}_audio_${System.currentTimeMillis()}.wav")
            val tagMode = if (width == 540) "540p" else "1080x1920"
            val finalMp4File = File(rendersDir, "${project.slug}_${tagMode}_${System.currentTimeMillis()}.mp4")
            val thumbFile = File(rendersDir, "${project.slug}_thumb_${System.currentTimeMillis()}.jpg")
            val thumbFeed4x5 = File(rendersDir, "${project.slug}_thumb4x5_${System.currentTimeMillis()}.jpg")
            val srtFile = File(rendersDir, "${project.slug}.srt")

            onLog("MediaCodec H.264 encoding ${width}x${height} @ ${fps}fps ($totalFrames frames, ${rangeStartSec}s..${rangeEndSec}s)")
            encodeFramesWithMediaCodec(
                outputMp4 = silentVideoFile,
                width = width,
                height = height,
                fps = fps,
                bitrate = qualityMode.bitrate,
                totalFrames = totalFrames
            ) { frameIdx, canvas ->
                val tSec = rangeStartSec + (frameIdx.toFloat() / fps.toFloat())
                World3D.renderStage3DFrame(
                    canvas = canvas,
                    width = width.toFloat(),
                    height = height.toFloat(),
                    project = project,
                    tSec = tSec,
                    khmerTypeface = khmerTf,
                    koulenTypeface = koulenTf
                )
                if (frameIdx % 4 == 0 || frameIdx == totalFrames - 1) {
                    val fraction = (frameIdx + 1).toFloat() / totalFrames.toFloat()
                    val overall = 0.20f + fraction * 0.62f
                    val pct = (overall * 100).toInt().coerceIn(20, 82)
                    onProgress(
                        RenderProgressSnapshot(
                            stage = AnimationRenderStage.PROCESSING,
                            progress = overall,
                            currentFrame = frameIdx + 1,
                            totalFrames = totalFrames,
                            label = "Rendering ${qualityMode.label}... $pct%"
                        )
                    )
                }
            }

            // SoundReal Multi-Beat Audio Mixing (-14 LUFS loudnorm)
            onProgress(RenderProgressSnapshot(AnimationRenderStage.PROCESSING, 0.86f, totalFrames, totalFrames, "Mixing Voice + Foley (-14 LUFS)..."))
            val ambFile = withContext(Dispatchers.IO) { MediaStorageHelper.getSfxFile(context, "khmer_night_ambience.wav") }
            val voiceFile = project.customVoicePath?.let(::File)?.takeIf { it.exists() && rangeStartSec == 0f }

            val spotEvents = withContext(Dispatchers.IO) {
                project.beats.mapNotNull { beat ->
                    if (beat.startSec in rangeStartSec..rangeEndSec) {
                        val asset = MediaStorageHelper.bundledSfxList.firstOrNull { it.id == beat.sfxId }
                        asset?.let {
                            MediaStorageHelper.getSfxFile(context, it.assetName) to (beat.startSec - rangeStartSec)
                        }
                    } else null
                }
            }

            val audioRes = ffmpeg.mixTimelineSoundReal(
                voiceFile = voiceFile,
                ambienceFile = ambFile,
                spotEvents = spotEvents,
                targetDurationSec = durationSec,
                outputFile = masteredAudioFile,
                onLog = onLog
            )

            if (audioRes is FFmpegStudioEngine.Result.Success) {
                val muxCmd = "-y -i \"${silentVideoFile.absolutePath}\" -i \"${masteredAudioFile.absolutePath}\" " +
                    "-c:v copy -c:a aac -b:a 192k -shortest -movflags +faststart \"${finalMp4File.absolutePath}\""
                val muxRes = ffmpeg.runFfmpeg(muxCmd, onLog)
                if (muxRes !is FFmpegStudioEngine.Result.Success) {
                    silentVideoFile.copyTo(finalMp4File, overwrite = true)
                }
                silentVideoFile.delete()
                masteredAudioFile.delete()
            } else {
                silentVideoFile.copyTo(finalMp4File, overwrite = true)
                silentVideoFile.delete()
            }

            // Export SRT file from project beats
            withContext(Dispatchers.IO) {
                srtFile.writeText(buildProjectSrt(project))
            }

            // Generate 1080x1920 + 4:5 Feed Crop Cover Thumbnails (ThumbKit style)
            onProgress(RenderProgressSnapshot(AnimationRenderStage.PROCESSING, 0.94f, totalFrames, totalFrames, "Generating 4:5 Cover Thumbnail..."))
            generateCoverThumbnails(project, thumbFile, thumbFeed4x5, khmerTf, koulenTf)

            onProgress(RenderProgressSnapshot(AnimationRenderStage.COMPLETED, 1.0f, totalFrames, totalFrames, "Animation Completed!"))
            Triple(finalMp4File, thumbFile, srtFile)
        }
    }

    private fun encodeFramesWithMediaCodec(
        outputMp4: File,
        width: Int,
        height: Int,
        fps: Int,
        bitrate: Int,
        totalFrames: Int,
        drawFrame: (Int, Canvas) -> Unit
    ) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var muxer: MediaMuxer? = null
        var trackIndex = -1
        var muxerStarted = false

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()
            muxer = MediaMuxer(outputMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            var encodedFrameCount = 0L

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted) { "Format changed twice" }
                            trackIndex = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val encodedData = encoder.getOutputBuffer(outIdx)
                            if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                val fixedPtsInfo = MediaCodec.BufferInfo().apply {
                                    set(
                                        bufferInfo.offset,
                                        bufferInfo.size,
                                        (encodedFrameCount * 1_000_000L) / fps.toLong(),
                                        bufferInfo.flags
                                    )
                                }
                                muxer.writeSampleData(trackIndex, encodedData, fixedPtsInfo)
                                encodedFrameCount++
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            for (i in 0 until totalFrames) {
                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    drawFrame(i, canvas)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(false)
            }
            drainEncoder(true)
            inputSurface.release()
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun buildProjectSrt(project: TimelineProject): String {
        val sb = StringBuilder()
        project.beats.forEachIndexed { idx, beat ->
            sb.append("${idx + 1}\n")
            sb.append("${formatSrtTime(beat.startSec)} --> ${formatSrtTime(beat.endSec)}\n")
            sb.append("${beat.khmerText.trim()}\n\n")
        }
        return sb.toString()
    }

    private fun formatSrtTime(sec: Float): String {
        val totalMs = (sec * 1000f).toLong().coerceAtLeast(0L)
        val h = totalMs / 3_600_000L
        val m = (totalMs % 3_600_000L) / 60_000L
        val s = (totalMs % 60_000L) / 1000L
        val ms = totalMs % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, ms)
    }

    private fun generateCoverThumbnails(
        project: TimelineProject,
        fullThumbJpg: File,
        feed4x5Jpg: File,
        khmerTf: Typeface,
        koulenTf: Typeface
    ) {
        val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        World3D.renderStage3DFrame(
            canvas = c,
            width = 1080f,
            height = 1920f,
            project = project,
            tSec = (project.totalDurationSec * 0.25f),
            khmerTypeface = khmerTf,
            koulenTypeface = koulenTf
        )

        // ThumbKit 2-line Koulen extruded cover headline inside 4:5 safe crop (y 285..1635)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = koulenTf
            textSize = 98f
            textAlign = Paint.Align.CENTER
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val hookText = project.title.take(26)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 22f
        p.color = Color.rgb(16, 20, 32)
        c.drawText(hookText, 540f, 440f, p)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 360f, 0f, 460f, Color.rgb(255, 240, 120), Color.rgb(245, 165, 36), Shader.TileMode.CLAMP)
        c.drawText(hookText, 540f, 440f, p)
        p.shader = null

        // Small ThumbBrand badge inside bottom-right of 4:5 crop
        val brandRect = RectF(740f, 1525f, 990f, 1595f)
        p.color = Color.argb(225, 18, 22, 34)
        c.drawRoundRect(brandRect, 20f, 20f, p)
        p.color = Color.rgb(245, 200, 76)
        p.textSize = 38f
        c.drawText("MEY-CLIP", 865f, 1573f, p)

        FileOutputStream(fullThumbJpg).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }

        // 4:5 FEED45 crop (y = 285..1635 -> 1080x1350)
        val crop4x5 = Bitmap.createBitmap(bmp, 0, 285, 1080, 1350)
        FileOutputStream(feed4x5Jpg).use { crop4x5.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        crop4x5.recycle()
        bmp.recycle()
    }
}
