package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class VillageScenePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val skyTop: Int,
    val skyBottom: Int,
    val moonColor: Int,
    val eyeGlowColor: Int
) {
    HAUNTED_STILT_VILLAGE(
        id = "haunted_village",
        title = "ភូមិឈើបុរាណ",
        subtitle = "Moonlit Stilt Village & Arb",
        tag = "HORROR 2D",
        skyTop = Color.rgb(10, 12, 22),
        skyBottom = Color.rgb(26, 30, 48),
        moonColor = Color.rgb(236, 238, 245),
        eyeGlowColor = Color.rgb(255, 42, 52)
    ),
    CURSED_PALM_GROVE(
        id = "palm_grove",
        title = "ព្រៃត្នោតអាថ៌កំបាំង",
        subtitle = "Swaying Sugar Palms & Mist",
        tag = "MYSTERY 2D",
        skyTop = Color.rgb(12, 16, 20),
        skyBottom = Color.rgb(22, 34, 38),
        moonColor = Color.rgb(218, 235, 228),
        eyeGlowColor = Color.rgb(255, 68, 48)
    ),
    BLOOD_MOON_SHACK(
        id = "blood_moon",
        title = "យប់ព្រះចន្ទក្រហម",
        subtitle = "Crimson Moon & Flashlight",
        tag = "FOLKLORE 2D",
        skyTop = Color.rgb(18, 9, 14),
        skyBottom = Color.rgb(42, 18, 24),
        moonColor = Color.rgb(235, 118, 118),
        eyeGlowColor = Color.rgb(255, 30, 30)
    )
}

/**
 * Pure 2D Vector Sprite & Scene Renderer for Mode 1 (no AI photo required).
 * Renders layered Cambodian stilt village, swaying sugar palms, floating ghostly spirit
 * with glowing red eyes/organs, terrified 2D villagers, flashlight cone, and drifting mist.
 */
object KhmerSceneRenderer {

    fun renderPreviewBitmap(
        preset: VillageScenePreset,
        progress: Float,
        width: Int = 540,
        height: Int = 960
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawSceneFrame(canvas, width.toFloat(), height.toFloat(), preset, progress)
        return bitmap
    }

    suspend fun exportAnimationFrames(
        outputDir: File,
        preset: VillageScenePreset,
        durationSec: Float,
        fps: Int = 30,
        width: Int = 720,
        height: Int = 1280,
        onProgress: (Float) -> Unit
    ): Int = withContext(Dispatchers.Default) {
        outputDir.mkdirs()
        outputDir.listFiles()?.forEach { it.delete() }

        val totalFrames = (durationSec * fps).toInt().coerceIn(30, 180)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        for (i in 0 until totalFrames) {
            val t = i.toFloat() / totalFrames.toFloat()
            drawSceneFrame(canvas, width.toFloat(), height.toFloat(), preset, t)
            val frameFile = File(outputDir, String.format("frame_%04d.jpg", i))
            FileOutputStream(frameFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            if (i % 6 == 0 || i == totalFrames - 1) {
                onProgress((i + 1).toFloat() / totalFrames.toFloat())
            }
        }
        bitmap.recycle()
        totalFrames
    }

    /**
     * Generates a semi-transparent procedural mist & lightning overlay PNG for Mode 2.
     */
    fun generateMistOverlayPng(outFile: File, width: Int = 1080, height: Int = 1920): File {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0..7) {
            val cx = width * (0.15f + (i % 4) * 0.25f)
            val cy = height * (0.62f + (i / 4) * 0.18f)
            val r = width * (0.42f + (i % 3) * 0.1f)
            p.shader = RadialGradient(
                cx, cy, r,
                intArrayOf(Color.argb(68, 225, 232, 245), Color.argb(0, 225, 232, 245)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, r, p)
        }
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return outFile
    }

    fun drawSceneFrame(
        canvas: Canvas,
        w: Float,
        h: Float,
        preset: VillageScenePreset,
        progress: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val phase = progress * 2f * PI.toFloat()

        // 1. Night Sky Gradient
        paint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.78f,
            preset.skyTop, preset.skyBottom, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Subtle Stars
        paint.color = Color.argb(140, 230, 235, 255)
        for (s in 0..28) {
            val sx = ((s * 173 + 41) % 100) / 100f * w
            val sy = ((s * 97 + 19) % 45) / 100f * h
            val twinkle = 0.5f + 0.5f * sin(phase * 2f + s)
            paint.alpha = (60 + twinkle * 120).toInt()
            canvas.drawCircle(sx, sy, w * 0.0022f, paint)
        }
        paint.alpha = 255

        // 2. Full Moon & Atmospheric Halo
        val moonX = w * 0.72f
        val moonY = h * 0.19f
        val moonR = w * 0.115f
        paint.shader = RadialGradient(
            moonX, moonY, moonR * 3.1f,
            intArrayOf(
                Color.argb(90, Color.red(preset.moonColor), Color.green(preset.moonColor), Color.blue(preset.moonColor)),
                Color.argb(0, 17, 18, 24)
            ),
            floatArrayOf(0.15f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(moonX, moonY, moonR * 3.1f, paint)
        paint.shader = null
        paint.color = preset.moonColor
        canvas.drawCircle(moonX, moonY, moonR, paint)

        // Drifting Night Clouds
        paint.color = Color.argb(55, 10, 12, 18)
        val cloudShift = progress * w * 0.25f
        canvas.drawOval(RectF(w * 0.1f + cloudShift, h * 0.14f, w * 0.65f + cloudShift, h * 0.21f), paint)
        canvas.drawOval(RectF(w * 0.45f - cloudShift * 0.7f, h * 0.23f, w * 0.98f - cloudShift * 0.7f, h * 0.29f), paint)

        // 3. Distant Hills & Swaying Cambodian Sugar Palms (ត្នោត)
        val horizonY = h * 0.72f
        paint.color = Color.rgb(15, 18, 27)
        val hillPath = Path().apply {
            moveTo(0f, horizonY)
            quadTo(w * 0.25f, horizonY - h * 0.05f, w * 0.55f, horizonY - h * 0.01f)
            quadTo(w * 0.82f, horizonY - h * 0.06f, w, horizonY - h * 0.015f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(hillPath, paint)

        drawSugarPalm(canvas, w * 0.14f, horizonY + h * 0.01f, h * 0.32f, sin(phase) * 0.06f, paint)
        drawSugarPalm(canvas, w * 0.24f, horizonY + h * 0.02f, h * 0.25f, sin(phase + 0.8f) * 0.05f, paint)
        drawSugarPalm(canvas, w * 0.88f, horizonY + h * 0.01f, h * 0.34f, sin(phase + 1.4f) * 0.065f, paint)

        // 4. Cambodian Stilt Houses (ផ្ទះឈើបុរាណ)
        drawKhmerStiltHouse(canvas, w * 0.06f, horizonY + h * 0.04f, w * 0.34f, h * 0.16f, lampFlicker = 0.75f + 0.25f * sin(phase * 3f))
        drawKhmerStiltHouse(canvas, w * 0.62f, horizonY + h * 0.06f, w * 0.30f, h * 0.14f, lampFlicker = 0.65f + 0.35f * cos(phase * 2.5f))

        // Foreground Earth
        paint.color = Color.rgb(9, 10, 15)
        canvas.drawRect(0f, horizonY + h * 0.05f, w, h, paint)

        // 5. Floating Ghostly Spirit with Glowing Red Eyes & Organs (ខ្មោចអាប)
        val ghostX = w * (0.34f + 0.14f * sin(phase))
        val ghostY = h * (0.43f + 0.035f * cos(phase * 2f))
        drawKhmerGhostSpirit(canvas, ghostX, ghostY, w * 0.15f, preset.eyeGlowColor, phase)

        // 6. Terrified 2D Villagers & Sweeping Flashlight Cone
        val villagerBaseX = w * (0.70f - 0.06f * sin(phase * 0.5f))
        val villagerBaseY = h * 0.83f
        val beamAngle = -148f + 16f * sin(phase)
        drawFlashlightCone(canvas, villagerBaseX - w * 0.04f, villagerBaseY - h * 0.055f, w * 0.62f, beamAngle)
        drawTerrifiedVillager(canvas, villagerBaseX, villagerBaseY, h * 0.11f, facingLeft = true, wobble = sin(phase * 3f) * 3f)
        drawTerrifiedVillager(canvas, villagerBaseX + w * 0.11f, villagerBaseY + h * 0.015f, h * 0.095f, facingLeft = true, wobble = cos(phase * 3f) * 3f)

        // 7. Drifting Ground Mist Ribbons
        for (m in 0..3) {
            val mx = ((progress * 0.4f + m * 0.28f) % 1.3f - 0.15f) * w
            val my = h * (0.77f + m * 0.045f)
            paint.shader = RadialGradient(
                mx, my, w * 0.36f,
                intArrayOf(Color.argb(65, 210, 218, 232), Color.argb(0, 210, 218, 232)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawOval(RectF(mx - w * 0.36f, my - h * 0.04f, mx + w * 0.36f, my + h * 0.05f), paint)
        }
        paint.shader = null

        // 8. Lightning Flash Pulse (subtle dramatic flicker near 45% and 82%)
        val flashAlpha = when {
            progress in 0.42f..0.46f -> ((0.46f - progress) / 0.04f * 75f).toInt()
            progress in 0.80f..0.84f -> ((0.84f - progress) / 0.04f * 55f).toInt()
            else -> 0
        }
        if (flashAlpha > 0) {
            paint.color = Color.argb(flashAlpha, 230, 240, 255)
            canvas.drawRect(0f, 0f, w, h, paint)
        }

        // 9. Cinematic Vignette
        paint.shader = RadialGradient(
            w / 2f, h / 2f, h * 0.65f,
            intArrayOf(Color.TRANSPARENT, Color.argb(150, 5, 6, 10)),
            floatArrayOf(0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    private fun drawSugarPalm(
        canvas: Canvas,
        baseX: Float,
        baseY: Float,
        height: Float,
        swayRad: Float,
        paint: Paint
    ) {
        paint.color = Color.rgb(10, 12, 18)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = height * 0.032f
        val topX = baseX + sin(swayRad) * height * 0.35f
        val topY = baseY - height
        val trunk = Path().apply {
            moveTo(baseX, baseY)
            quadTo(baseX + sin(swayRad) * height * 0.12f, baseY - height * 0.55f, topX, topY)
        }
        canvas.drawPath(trunk, paint)

        // Fan-shaped sugar palm fronds
        paint.strokeWidth = height * 0.015f
        val frondCount = 9
        for (i in 0 until frondCount) {
            val angle = (-150f + i * (180f / (frondCount - 1))) * (PI.toFloat() / 180f) + swayRad
            val len = height * 0.24f
            val ex = topX + cos(angle) * len
            val ey = topY + sin(angle) * len + height * 0.05f
            val frond = Path().apply {
                moveTo(topX, topY)
                quadTo((topX + ex) / 2f, topY + sin(angle) * len * 0.3f, ex, ey)
            }
            canvas.drawPath(frond, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawKhmerStiltHouse(
        canvas: Canvas,
        x: Float,
        baseY: Float,
        width: Float,
        height: Float,
        lampFlicker: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val stiltH = height * 0.42f
        val bodyH = height * 0.36f
        val roofH = height * 0.36f
        val bodyTop = baseY - stiltH - bodyH

        // Wooden stilts
        paint.color = Color.rgb(12, 13, 19)
        paint.strokeWidth = width * 0.035f
        for (i in 0..3) {
            val sx = x + width * (0.12f + i * 0.25f)
            canvas.drawLine(sx, baseY - stiltH, sx, baseY + height * 0.18f, paint)
        }

        // Main timber cabin
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(20, 22, 31)
        canvas.drawRect(x + width * 0.06f, bodyTop, x + width * 0.94f, baseY - stiltH, paint)

        // Steep Khmer gabled roof
        paint.color = Color.rgb(13, 15, 22)
        val roof = Path().apply {
            moveTo(x - width * 0.04f, bodyTop + bodyH * 0.12f)
            lineTo(x + width * 0.5f, bodyTop - roofH)
            lineTo(x + width * 1.04f, bodyTop + bodyH * 0.12f)
            close()
        }
        canvas.drawPath(roof, paint)

        // Glowing warm oil-lamp window
        val wx = x + width * 0.36f
        val wy = bodyTop + bodyH * 0.28f
        val ww = width * 0.26f
        val wh = bodyH * 0.45f
        paint.color = Color.argb((190 * lampFlicker).toInt().coerceIn(80, 240), 245, 175, 78)
        canvas.drawRect(wx, wy, wx + ww, wy + wh, paint)
    }

    private fun drawKhmerGhostSpirit(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        eyeGlowColor: Int,
        phase: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Spectral aura
        paint.shader = RadialGradient(
            cx, cy, size * 1.6f,
            intArrayOf(Color.argb(65, 210, 225, 240), Color.argb(0, 17, 18, 24)),
            floatArrayOf(0.1f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, size * 1.6f, paint)
        paint.shader = null

        // Floating tattered shroud & head
        paint.color = Color.argb(215, 218, 224, 234)
        canvas.drawCircle(cx, cy - size * 0.45f, size * 0.34f, paint)

        val robe = Path().apply {
            moveTo(cx - size * 0.36f, cy - size * 0.22f)
            lineTo(cx + size * 0.36f, cy - size * 0.22f)
            lineTo(cx + size * 0.44f, cy + size * 0.65f)
            lineTo(cx + size * 0.16f, cy + size * 0.48f)
            lineTo(cx, cy + size * 0.72f)
            lineTo(cx - size * 0.18f, cy + size * 0.50f)
            lineTo(cx - size * 0.44f, cy + size * 0.68f)
            close()
        }
        canvas.drawPath(robe, paint)

        // Hair strands
        paint.color = Color.rgb(18, 19, 25)
        val hair = Path().apply {
            moveTo(cx - size * 0.35f, cy - size * 0.42f)
            quadTo(cx, cy - size * 0.92f, cx + size * 0.36f, cy - size * 0.40f)
            lineTo(cx + size * 0.39f, cy + size * 0.12f)
            lineTo(cx + size * 0.25f, cy - size * 0.28f)
            lineTo(cx - size * 0.25f, cy - size * 0.28f)
            lineTo(cx - size * 0.38f, cy + size * 0.15f)
            close()
        }
        canvas.drawPath(hair, paint)

        // Glowing crimson eyes
        val eyePulse = 0.75f + 0.25f * sin(phase * 3f)
        paint.shader = RadialGradient(
            cx, cy - size * 0.42f, size * 0.32f,
            intArrayOf(Color.argb((180 * eyePulse).toInt(), 255, 35, 45), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy - size * 0.42f, size * 0.32f, paint)
        paint.shader = null

        paint.color = eyeGlowColor
        canvas.drawCircle(cx - size * 0.11f, cy - size * 0.43f, size * 0.055f, paint)
        canvas.drawCircle(cx + size * 0.11f, cy - size * 0.43f, size * 0.055f, paint)

        // Pulsing glowing red spectral organs trailing below (Arb motif)
        val organY = cy + size * 0.85f
        paint.shader = RadialGradient(
            cx, organY, size * 0.48f,
            intArrayOf(Color.argb((200 * eyePulse).toInt(), 255, 38, 48), Color.TRANSPARENT),
            floatArrayOf(0.1f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, organY, size * 0.48f, paint)
        paint.shader = null
        paint.color = Color.rgb(235, 45, 58)
        canvas.drawOval(RectF(cx - size * 0.13f, organY - size * 0.18f, cx + size * 0.13f, organY + size * 0.12f), paint)
    }

    private fun drawFlashlightCone(
        canvas: Canvas,
        originX: Float,
        originY: Float,
        length: Float,
        angleDeg: Float
    ) {
        val rad = angleDeg * (PI.toFloat() / 180f)
        val spread = 0.24f
        val x1 = originX + cos(rad - spread) * length
        val y1 = originY + sin(rad - spread) * length
        val x2 = originX + cos(rad + spread) * length
        val y2 = originY + sin(rad + spread) * length

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                originX, originY, length,
                intArrayOf(
                    Color.argb(145, 255, 248, 214),
                    Color.argb(40, 220, 228, 245),
                    Color.argb(0, 220, 228, 245)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val cone = Path().apply {
            moveTo(originX, originY)
            lineTo(x1, y1)
            lineTo(x2, y2)
            close()
        }
        canvas.drawPath(cone, paint)
    }

    private fun drawTerrifiedVillager(
        canvas: Canvas,
        cx: Float,
        footY: Float,
        height: Float,
        facingLeft: Boolean,
        wobble: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dir = if (facingLeft) -1f else 1f
        val bodyTop = footY - height * 0.72f

        // Legs running
        paint.color = Color.rgb(24, 26, 36)
        paint.strokeWidth = height * 0.11f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(cx - height * 0.08f, footY - height * 0.34f, cx - height * 0.22f + wobble, footY, paint)
        canvas.drawLine(cx + height * 0.08f, footY - height * 0.34f, cx + height * 0.20f - wobble, footY, paint)

        // Sampot / Torso
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(42, 46, 62)
        canvas.drawRoundRect(
            RectF(cx - height * 0.17f, bodyTop, cx + height * 0.17f, footY - height * 0.28f),
            height * 0.08f, height * 0.08f, paint
        )

        // Head + panicked eyes
        val headY = bodyTop - height * 0.16f
        paint.color = Color.rgb(200, 168, 140)
        canvas.drawCircle(cx, headY, height * 0.16f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(cx + dir * height * 0.06f, headY - height * 0.02f, height * 0.035f, paint)
        paint.color = Color.BLACK
        canvas.drawCircle(cx + dir * height * 0.07f, headY - height * 0.02f, height * 0.016f, paint)

        // Raised arm holding flashlight
        paint.color = Color.rgb(200, 168, 140)
        paint.strokeWidth = height * 0.08f
        canvas.drawLine(cx, bodyTop + height * 0.1f, cx + dir * height * 0.26f, bodyTop - height * 0.04f, paint)
    }
}
