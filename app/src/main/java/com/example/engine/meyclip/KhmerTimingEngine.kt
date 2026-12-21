package com.example.engine.meyclip

import android.content.Context
import android.icu.text.BreakIterator
import com.example.data.ScriptBeatLine
import com.example.engine.FFmpegStudioEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object KhmerWordSegmenter {

    /**
     * Offline Khmer dictionary-based word segmentation using Android's native ICU BreakIterator
     * (mirrors Chrome Intl.Segmenter('km') without headless Chrome/Playwright).
     */
    fun segmentWords(text: String): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()

        val tokens = runCatching {
            val iterator = BreakIterator.getWordInstance(Locale("km", "KH"))
            iterator.setText(trimmed)
            val result = mutableListOf<String>()
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                val word = trimmed.substring(start, end).trim()
                if (word.isNotEmpty() && word.any { it.isLetterOrDigit() || isKhmerChar(it) }) {
                    result += word
                }
                start = end
                end = iterator.next()
            }
            result
        }.getOrElse { emptyList() }

        if (tokens.isNotEmpty()) return tokens

        // Deterministic fallback if running outside Android ICU runtime
        return trimmed.split(Regex("[\\s។៕!?]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun isKhmerChar(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x1780..0x17FF) || (code in 0x19E0..0x19FF)
    }
}

data class WaveformAnalysisResult(
    val peaks: List<Float>,
    val durationSec: Float
)

object AudioWaveformAnalyzer {

    /**
     * Extracts normalized [0..1] RMS amplitude bars and accurate duration from any audio file
     * by converting to temporary 8kHz mono s16le PCM via FFmpegKit (or reading raw WAV directly).
     */
    suspend fun analyzeAudio(
        context: Context,
        audioFile: File,
        ffmpeg: FFmpegStudioEngine,
        bins: Int = 56
    ): WaveformAnalysisResult = withContext(Dispatchers.IO) {
        val tempPcm = File(context.cacheDir, "pcm_${System.currentTimeMillis()}.wav")
        try {
            val cmd = "-y -i \"${audioFile.absolutePath}\" -ac 1 -ar 8000 -c:a pcm_s16le \"${tempPcm.absolutePath}\""
            val targetWav = when (ffmpeg.runFfmpeg(cmd) {}) {
                is FFmpegStudioEngine.Result.Success -> tempPcm
                is FFmpegStudioEngine.Result.Error -> audioFile
            }
            parseWavRmsEnvelope(targetWav, bins)
        } finally {
            tempPcm.delete()
        }
    }

    fun parseWavRmsEnvelope(wavFile: File, bins: Int = 56): WaveformAnalysisResult {
        if (!wavFile.exists() || wavFile.length() <= 44L) {
            return WaveformAnalysisResult(List(bins) { 0.15f }, 6.0f)
        }

        return RandomAccessFile(wavFile, "r").use { raf ->
            val header = ByteArray(44)
            raf.readFully(header)
            val sampleRate = readIntLE(header, 24).coerceAtLeast(8000)
            val channels = readShortLE(header, 22).coerceIn(1, 2)
            val dataBytes = (wavFile.length() - 44L).coerceAtLeast(2L)
            val totalSamples = (dataBytes / (2L * channels)).toInt().coerceAtLeast(1)
            val durationSec = (totalSamples.toFloat() / sampleRate.toFloat()).coerceIn(1.0f, 180f)

            val safeBins = bins.coerceIn(12, 128)
            val samplesPerBin = max(1, totalSamples / safeBins)
            val stepBytes = samplesPerBin * 2 * channels
            val buf = ByteArray(min(stepBytes, 16384))
            val rawPeaks = FloatArray(safeBins)
            var maxVal = 0.0001f

            for (b in 0 until safeBins) {
                var sumSq = 0.0
                var count = 0
                val readTarget = min(stepBytes, buf.size)
                val read = raf.read(buf, 0, readTarget)
                if (read <= 1) break
                var i = 0
                while (i + 1 < read) {
                    val sample = (buf[i].toInt() and 0xFF) or (buf[i + 1].toInt() shl 8)
                    val norm = sample / 32768.0
                    sumSq += norm * norm
                    count++
                    i += 2 * channels
                }
                val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
                rawPeaks[b] = rms
                if (rms > maxVal) maxVal = rms
            }

            val normalized = rawPeaks.map { (it / maxVal).coerceIn(0.06f, 1f) }
            WaveformAnalysisResult(normalized, durationSec)
        }
    }

    /**
     * Automatically aligns ScriptBeatLine startSec/endSec boundaries to the quietest
     * speech-pause valleys inside the measured audio envelope (offline wordAt approximation).
     */
    fun autoSyncBeatsToPeaks(
        beats: List<ScriptBeatLine>,
        peaks: List<Float>,
        totalDurationSec: Float
    ): List<ScriptBeatLine> {
        if (beats.isEmpty()) return beats
        val safeDur = totalDurationSec.coerceIn(3f, 90f)
        if (beats.size == 1 || peaks.size < beats.size * 2) {
            val step = safeDur / beats.size.toFloat()
            return beats.mapIndexed { idx, b ->
                b.copy(startSec = idx * step, endSec = (idx + 1) * step)
            }
        }

        // Character-weighted targets adjusted to nearest local energy valley in peaks[]
        val weights = beats.map { it.khmerText.length.coerceAtLeast(8).toFloat() }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val cuts = mutableListOf(0f)
        var accWeight = 0f

        for (i in 0 until beats.size - 1) {
            accWeight += weights[i]
            val idealRatio = (accWeight / totalWeight).coerceIn(0.08f, 0.92f)
            val idealIdx = (idealRatio * peaks.lastIndex).toInt()
            val searchRadius = max(1, peaks.size / (beats.size * 3))
            val low = (idealIdx - searchRadius).coerceAtLeast(1)
            val high = (idealIdx + searchRadius).coerceAtMost(peaks.lastIndex - 1)

            var bestIdx = idealIdx
            var bestAmp = Float.MAX_VALUE
            for (k in low..high) {
                if (peaks[k] < bestAmp) {
                    bestAmp = peaks[k]
                    bestIdx = k
                }
            }
            val snappedSec = ((bestIdx.toFloat() / peaks.lastIndex.toFloat()) * safeDur)
                .coerceIn(cuts.last() + 0.6f, safeDur - 0.6f * (beats.size - 1 - i))
            cuts += snappedSec
        }
        cuts += safeDur

        return beats.mapIndexed { idx, b ->
            b.copy(
                startSec = cuts[idx],
                endSec = cuts[idx + 1]
            )
        }
    }

    private fun readShortLE(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)
    }

    private fun readIntLE(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
    }
}
