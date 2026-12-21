package com.example.engine.meyclip

import com.example.data.MoodPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

object MotionEngine {

    /**
     * Deterministic PRNG matching the MEY-CLIP specification (mulberry32).
     */
    fun mulberry32(seed: Int): () -> Float {
        var a = seed
        return {
            a = (a + 0x6D2B79F5.toInt())
            var t = (a xor (a ushr 15)) * (1 or a)
            t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
            ((t xor (t ushr 14)) ushr 0).toFloat() / 4294967296f
        }
    }

    /**
     * Cubic smoothstep [0..1] -> [0..1] matching pwSmooth().
     */
    fun pwSmooth(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    /**
     * Slow-in / fast-middle / slow-out shaped organic wave matching swave().
     */
    fun swave(tSec: Float, freqHz: Float, phase: Float = 0f): Float {
        val raw = sin(tSec * freqHz * 2f * PI.toFloat() + phase)
        val u = (raw + 1f) * 0.5f
        val shaped = pwSmooth(u)
        return shaped * 2f - 1f
    }

    fun easeOutBack(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
    }

    fun anticipate(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.25f) {
            -0.18f * sin((x / 0.25f) * PI.toFloat())
        } else {
            pwSmooth((x - 0.25f) / 0.75f)
        }
    }

    fun springSettle(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        if (x >= 1f) return 1f
        return 1f - kotlin.math.exp(-7.5f * x) * cos(16f * x)
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val u = t.coerceIn(0f, 1f)
        val a1 = (c1 ushr 24) and 0xFF
        val r1 = (c1 ushr 16) and 0xFF
        val g1 = (c1 ushr 8) and 0xFF
        val b1 = c1 and 0xFF

        val a2 = (c2 ushr 24) and 0xFF
        val r2 = (c2 ushr 16) and 0xFF
        val g2 = (c2 ushr 8) and 0xFF
        val b2 = c2 and 0xFF

        val a = (a1 + (a2 - a1) * u).toInt().coerceIn(0, 255)
        val r = (r1 + (r2 - r1) * u).toInt().coerceIn(0, 255)
        val g = (g1 + (g2 - g1) * u).toInt().coerceIn(0, 255)
        val b = (b1 + (b2 - b1) * u).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    data class MoodState(
        val skyTop: Int,
        val skyBottom: Int,
        val groundColor: Int,
        val keyLightColor: Int,
        val keyIntensity: Float,
        val hemiIntensity: Float,
        val fogAlpha: Float
    )

    fun moodAt(preset: MoodPreset, globalProgress: Float): MoodState {
        // Subtle sunlit breathing arc across scene without ever turning dark/muddy
        val warmthLift = sin(globalProgress * PI.toFloat()).coerceIn(0f, 1f) * 0.12f
        val skyT = lerpColor(preset.skyTopHex.toInt(), preset.skyBottomHex.toInt(), warmthLift)
        return MoodState(
            skyTop = skyT,
            skyBottom = preset.skyBottomHex.toInt(),
            groundColor = preset.groundHex.toInt(),
            keyLightColor = preset.keyLightColorHex.toInt(),
            keyIntensity = preset.keyIntensity.coerceAtLeast(1.65f),
            hemiIntensity = preset.hemiIntensity.coerceAtLeast(1.55f),
            fogAlpha = preset.fogAlpha
        )
    }
}
