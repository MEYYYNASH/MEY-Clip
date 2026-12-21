package com.example.engine

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.sin

class GeminiStudioService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    sealed class ApiResult<out T> {
        data class Success<T>(val data: T) : ApiResult<T>()
        data class Error(val message: String) : ApiResult<Nothing>()
    }

    suspend fun testApiKey(apiKey: String): ApiResult<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return@withContext ApiResult.Error("API key is empty.")
        val start = System.currentTimeMillis()
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey")
            .get()
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = parseGeminiError(body, resp.code)
                    ApiResult.Error("Key test failed (${resp.code}): $errMsg")
                } else {
                    val count = runCatching { JSONObject(body).optJSONArray("models")?.length() ?: 0 }.getOrDefault(0)
                    ApiResult.Success("Verified ($count models reachable in ${elapsed}ms)")
                }
            }
        }.getOrElse { ApiResult.Error("Network error: ${it.localizedMessage ?: "Unknown"}") }
    }

    suspend fun generateKhmerStory(
        apiKey: String,
        prompt: String,
        onLog: (String) -> Unit
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ApiResult.Error("Save your GEMINI_API_KEY in Settings first.")
        }

        val models = listOf(
            "gemini-4-hydrogen" to "LOW",
            "gemini-3.5-flash-lite" to "MINIMAL"
        )

        var lastError = "Failed to reach Gemini API."
        for ((model, thinkingLevel) in models) {
            onLog("Calling Gemini ($model, thinking=$thinkingLevel)...")
            val payload = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put(
                        "text",
                        "You are MEY Studio, an expert Khmer storytelling, horror folklore, mystery, comedy, and short-form video scriptwriter. " +
                            "Respond primarily in natural, expressive Khmer (ភាសាខ្មែរ) with crisp structure, atmospheric pacing, and zero markdown clutter."
                    )))
                })
                put("contents", JSONArray().put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                }))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.85)
                    put("maxOutputTokens", 4096)
                    put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
                })
            }

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$cleanKey")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val attempt = runCatching {
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val text = extractTextFromResponse(body)
                        if (text.isNotBlank()) {
                            onLog("$model responded (${text.length} chars)")
                            return@withContext ApiResult.Success(text)
                        }
                        lastError = "$model returned empty text."
                        false
                    } else {
                        lastError = parseGeminiError(body, resp.code)
                        onLog("$model error ${resp.code}: $lastError")
                        resp.code == 429 || resp.code >= 500
                    }
                }
            }.getOrElse {
                lastError = it.localizedMessage ?: "Network timeout"
                onLog("$model exception: $lastError")
                true
            }
            if (!attempt) break
        }
        ApiResult.Error(lastError)
    }

    suspend fun generateConceptArt(
        apiKey: String,
        prompt: String,
        outFile: File,
        onLog: (String) -> Unit
    ): ApiResult<File> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ApiResult.Error("Save your GEMINI_API_KEY in Settings first.")
        }
        onLog("Calling gemini-nano-banana-2.1 for concept art...")
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            }))
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))
            })
        }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-nano-banana-2.1:generateContent?key=$cleanKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = parseGeminiError(body, resp.code)
                    onLog("Nano Banana error ${resp.code}: $err")
                    return@withContext ApiResult.Error(err)
                }
                val bytes = extractInlineImageBytes(body)
                    ?: return@withContext ApiResult.Error("No image returned by gemini-nano-banana-2.1.")
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { it.write(bytes) }
                onLog("Concept art saved (${bytes.size / 1024} KB)")
                ApiResult.Success(outFile)
            }
        }.getOrElse { ApiResult.Error("Concept art error: ${it.localizedMessage ?: "Unknown"}") }
    }

    /**
     * Synthesizes Khmer voiceover using Gemini 3.8 Flash TTS API when API key is available,
     * with clean fallback to Android TextToSpeech / procedural voice cadence WAV synthesis.
     */
    suspend fun synthesizeKhmerVoiceover(
        apiKey: String,
        text: String,
        voiceName: String,
        outRawWav: File,
        onLog: (String) -> Unit
    ): ApiResult<Pair<File, String>> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return@withContext ApiResult.Error("Enter Khmer script text first.")

        val cleanKey = apiKey.trim()
        if (cleanKey.isNotEmpty()) {
            val ttsModels = listOf("gemini-3.8-flash", "gemini-3.1-flash-tts-preview")
            for (model in ttsModels) {
                onLog("Attempting Gemini TTS ($model, voice=$voiceName)...")
                val payload = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", cleanText)))
                    }))
                    put("generationConfig", JSONObject().apply {
                        put("responseModalities", JSONArray().put("AUDIO"))
                        put("speechConfig", JSONObject().apply {
                            put("voiceConfig", JSONObject().apply {
                                put("prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName))
                            })
                        })
                    })
                }
                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$cleanKey")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                val audioHit = runCatching {
                    client.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val inline = extractInlineAudio(body)
                            if (inline != null) {
                                val (bytes, mime) = inline
                                outRawWav.parentFile?.mkdirs()
                                if (mime.contains("wav", ignoreCase = true) || isRiffWav(bytes)) {
                                    FileOutputStream(outRawWav).use { it.write(bytes) }
                                } else {
                                    writePcm16MonoAsWav(bytes, 24000, outRawWav)
                                }
                                onLog("Gemini TTS audio synthesized (${outRawWav.length() / 1024} KB)")
                                return@withContext ApiResult.Success(outRawWav to "Gemini TTS ($model)")
                            }
                        } else {
                            onLog("$model TTS returned ${resp.code}, checking fallback...")
                        }
                        null
                    }
                }.getOrNull()
                if (audioHit != null) return@withContext audioHit
            }
        }

        // Free Fallback 1: Android System TextToSpeech (Khmer km-KH or default engine)
        onLog("Using free on-device fallback TTS engine...")
        val sysOk = synthesizeWithAndroidTts(cleanText, outRawWav)
        if (sysOk && outRawWav.exists() && outRawWav.length() > 100) {
            onLog("Device TTS exported (${outRawWav.length() / 1024} KB)")
            return@withContext ApiResult.Success(outRawWav to "On-Device TTS Fallback")
        }

        // Free Fallback 2: Procedural Syllabic Cadence Narrator Tone WAV (ensures export/SRT always works on headless devices)
        onLog("Device lacks TTS engine; generating cadence reference track...")
        synthesizeCadenceFallbackWav(cleanText, outRawWav)
        ApiResult.Success(outRawWav to "Offline Cadence Fallback")
    }

    fun generateSrtSubtitles(text: String, totalDurationSec: Double): String {
        val segments = text
            .split(Regex("[។៕?!\\n]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(text.trim()) }

        val totalChars = segments.sumOf { it.length.coerceAtLeast(1) }.coerceAtLeast(1)
        val totalMs = (totalDurationSec.coerceAtLeast(1.0) * 1000.0).toLong()
        var cursorMs = 0L
        val sb = StringBuilder()

        segments.forEachIndexed { idx, line ->
            val sliceMs = if (idx == segments.lastIndex) {
                (totalMs - cursorMs).coerceAtLeast(600L)
            } else {
                ((line.length.toDouble() / totalChars) * totalMs).toLong().coerceAtLeast(700L)
            }
            val startStr = formatSrtTime(cursorMs)
            val endStr = formatSrtTime((cursorMs + sliceMs).coerceAtMost(totalMs.coerceAtLeast(cursorMs + 600L)))
            sb.append("${idx + 1}\n")
            sb.append("$startStr --> $endStr\n")
            sb.append("$line\n\n")
            cursorMs += sliceMs
        }
        return sb.toString().trim()
    }

    private fun formatSrtTime(ms: Long): String {
        val h = ms / 3_600_000
        val m = (ms % 3_600_000) / 60_000
        val s = (ms % 60_000) / 1000
        val rem = ms % 1000
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, rem)
    }

    private suspend fun synthesizeWithAndroidTts(text: String, outFile: File): Boolean =
        suspendCancellableCoroutine { cont ->
            var tts: TextToSpeech? = null
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    tts?.shutdown()
                    if (cont.isActive) cont.resume(false)
                    return@TextToSpeech
                }
                val engine = tts ?: return@TextToSpeech
                val kmLocale = Locale("km", "KH")
                val res = engine.setLanguage(kmLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.language = Locale.US
                }
                val utteranceId = "mey_tts_${System.currentTimeMillis()}"
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        engine.shutdown()
                        if (cont.isActive) cont.resume(true)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        engine.shutdown()
                        if (cont.isActive) cont.resume(false)
                    }
                })
                outFile.parentFile?.mkdirs()
                val rc = engine.synthesizeToFile(text, null, outFile, utteranceId)
                if (rc != TextToSpeech.SUCCESS) {
                    engine.shutdown()
                    if (cont.isActive) cont.resume(false)
                }
            }
            cont.invokeOnCancellation {
                runCatching { tts?.stop(); tts?.shutdown() }
            }
        }

    private fun synthesizeCadenceFallbackWav(text: String, outFile: File) {
        val sr = 22050
        val durSec = (text.length * 0.085).coerceIn(2.2, 12.0)
        val totalSamples = (sr * durSec).toInt()
        val pcm = ByteArrayOutputStream(totalSamples * 2)
        val buf = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sr
            val syllableGate = 0.45 + 0.55 * sin(2.0 * PI * 4.2 * t).coerceAtLeast(0.0)
            val f0 = 145.0 + 25.0 * sin(2.0 * PI * 1.4 * t)
            val sample = (sin(2.0 * PI * f0 * t) * 0.32 + sin(2.0 * PI * f0 * 2.0 * t) * 0.14) * syllableGate
            val s = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            buf.clear()
            buf.putShort(s)
            pcm.write(buf.array())
        }
        outFile.parentFile?.mkdirs()
        writePcm16MonoAsWav(pcm.toByteArray(), sr, outFile)
    }

    private fun isRiffWav(bytes: ByteArray): Boolean =
        bytes.size > 12 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()

    private fun writePcm16MonoAsWav(pcmData: ByteArray, sampleRate: Int, outFile: File) {
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + pcmData.size)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(pcmData.size)
        }.array()
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmData)
        }
    }

    private fun extractTextFromResponse(body: String): String {
        val json = JSONObject(body)
        val candidates = json.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.getJSONObject(i)
            if (!part.optBoolean("thought", false)) {
                val t = part.optString("text", "")
                if (t.isNotEmpty()) sb.append(t)
            }
        }
        return sb.toString().trim()
    }

    private fun extractInlineImageBytes(body: String): ByteArray? {
        val json = JSONObject(body)
        val candidates = json.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return null
        for (i in 0 until parts.length()) {
            val inlineData = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
            val mime = inlineData.optString("mimeType", "")
            val data = inlineData.optString("data", "")
            if (mime.startsWith("image/") && data.isNotEmpty()) {
                return Base64.decode(data, Base64.DEFAULT)
            }
        }
        return null
    }

    private fun extractInlineAudio(body: String): Pair<ByteArray, String>? {
        val json = JSONObject(body)
        val candidates = json.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return null
        for (i in 0 until parts.length()) {
            val inlineData = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
            val mime = inlineData.optString("mimeType", "")
            val data = inlineData.optString("data", "")
            if (mime.startsWith("audio/") && data.isNotEmpty()) {
                return Base64.decode(data, Base64.DEFAULT) to mime
            }
        }
        return null
    }

    private fun parseGeminiError(body: String, code: Int): String {
        return runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "HTTP $code"
    }
}
