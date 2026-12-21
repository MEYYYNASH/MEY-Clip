package com.example.engine.meyclip

import com.example.data.CameraMoveType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

data class CameraState(
    val position: Vec3,
    val yawDeg: Float,
    val pitchDeg: Float,
    val rollDeg: Float,
    val focalLengthMm: Float,
    val frameHeightM: Float,
    val aperture: Float = 1.0f
)

data class ProjectedPoint(
    val screenX: Float,
    val screenY: Float,
    val depthMeters: Float,
    val pixelsPerMeter: Float
)

object CameraEngine {

    /**
     * Builds Hollywood 9:16 portrait camera trajectory respecting MEY-CLIP rules:
     * - Keep character framing roomy (FS 3.1h..WS 5.2h) so wide bean heads never hit walls
     * - Every shot motivates movement smoothly without jitters
     */
    fun evaluateCamera(
        move: CameraMoveType,
        heroFeet: Vec3,
        beatProgress: Float,
        tSec: Float
    ): CameraState {
        val u = MotionEngine.pwSmooth(beatProgress)
        val breathX = MotionEngine.swave(tSec, 0.35f) * 0.04f
        val breathY = MotionEngine.swave(tSec, 0.45f, 1.1f) * 0.025f

        val baseDist = when (move) {
            CameraMoveType.ESTABLISHING -> MotionEngine.lerp(9.8f, 6.2f, u)
            CameraMoveType.WIDE_STORY -> MotionEngine.lerp(6.4f, 5.6f, u)
            CameraMoveType.FULL_ACTION -> MotionEngine.lerp(5.2f, 4.7f, u)
            CameraMoveType.PUSH_IN -> MotionEngine.lerp(5.2f, 3.6f, u)
            CameraMoveType.HERO_LOW -> MotionEngine.lerp(4.9f, 4.1f, u)
            CameraMoveType.HIGH_ANGLE -> MotionEngine.lerp(6.4f, 5.8f, u)
            CameraMoveType.ORBIT -> 5.2f
            CameraMoveType.OVER_SHOULDER -> MotionEngine.lerp(4.6f, 4.1f, u)
            CameraMoveType.DOLLY_ZOOM -> MotionEngine.lerp(5.4f, 3.8f, MotionEngine.springSettle(beatProgress))
            CameraMoveType.SNAP_ZOOM -> {
                val snap = if (beatProgress < 0.35f) 0f else MotionEngine.springSettle((beatProgress - 0.35f) / 0.28f)
                MotionEngine.lerp(5.5f, 3.6f, snap)
            }
            CameraMoveType.CRANE_UP -> MotionEngine.lerp(5.0f, 8.0f, u)
            CameraMoveType.DUTCH -> MotionEngine.lerp(4.8f, 4.3f, u)
        }

        val yawDeg = when (move) {
            CameraMoveType.ESTABLISHING -> MotionEngine.lerp(-16f, -6f, u)
            CameraMoveType.ORBIT -> MotionEngine.lerp(-18f, 18f, u)
            CameraMoveType.OVER_SHOULDER -> -24f
            CameraMoveType.HERO_LOW -> MotionEngine.lerp(14f, 6f, u)
            CameraMoveType.CRANE_UP -> MotionEngine.lerp(0f, 10f, u)
            else -> MotionEngine.lerp(-7f, 7f, u)
        }

        val pitchDeg = when (move) {
            CameraMoveType.ESTABLISHING -> MotionEngine.lerp(14f, 6f, u)
            CameraMoveType.HERO_LOW -> -14f
            CameraMoveType.HIGH_ANGLE -> 30f
            CameraMoveType.CRANE_UP -> MotionEngine.lerp(4f, 22f, u)
            else -> move.pitchDeg
        }

        val rollDeg = if (move == CameraMoveType.DUTCH) {
            MotionEngine.lerp(8f, 13f, u) + MotionEngine.swave(tSec, 1.2f) * 1.2f
        } else 0f

        val focalMm = when (move) {
            CameraMoveType.DOLLY_ZOOM -> MotionEngine.lerp(28f, 58f, MotionEngine.springSettle(beatProgress))
            else -> move.lensMm.toFloat()
        }

        val yawRad = yawDeg * (PI.toFloat() / 180f)
        val pitchRad = pitchDeg * (PI.toFloat() / 180f)

        val focusHeight = heroFeet.y + 1.15f + if (move == CameraMoveType.CRANE_UP) u * 1.2f else 0f
        val camY = (focusHeight + sin(pitchRad) * baseDist * 0.65f + breathY).coerceAtLeast(0.45f)
        val camX = heroFeet.x + sin(yawRad) * baseDist + breathX +
            if (move == CameraMoveType.OVER_SHOULDER) -0.45f else 0f
        val camZ = heroFeet.z + cos(yawRad) * baseDist

        return CameraState(
            position = Vec3(camX, camY, camZ),
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            rollDeg = rollDeg,
            focalLengthMm = focalMm,
            frameHeightM = move.frameHeightM,
            aperture = if (focalMm >= 50f) 1.6f else 0.75f
        )
    }

    /**
     * Projects any 3D world point (1 unit = 1m) into portrait 9:16 screen pixels.
     */
    fun projectPoint(
        world: Vec3,
        cam: CameraState,
        viewportW: Float,
        viewportH: Float
    ): ProjectedPoint? {
        val dx = world.x - cam.position.x
        val dy = world.y - cam.position.y
        val dz = world.z - cam.position.z

        // Rotate around Y (yaw) so camera looks toward -Z in camera space
        val yawRad = -cam.yawDeg * (PI.toFloat() / 180f)
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        val rx = dx * cosY - dz * sinY
        val rz = dx * sinY + dz * cosY

        // Rotate around X (pitch)
        val pitchRad = -cam.pitchDeg * (PI.toFloat() / 180f)
        val cosP = cos(pitchRad)
        val sinP = sin(pitchRad)
        val ry = dy * cosP - rz * sinP
        val camDepth = -(dy * sinP + rz * cosP)

        if (camDepth <= 0.45f) return null // Keep >= 0.45m from lens (Gotcha rule)

        // Vertical perspective matching 35mm-85mm full-frame portrait sensor (36mm x 24mm vertical = 36mm height)
        val fovFactor = (cam.focalLengthMm / 34f).coerceIn(0.65f, 2.4f)
        val pixelsPerMeter = (viewportH * 0.46f * fovFactor) / camDepth

        // Apply Dutch roll around frame center (540, 902) normalized to viewport
        val centerX = viewportW * 0.5f
        val centerY = viewportH * 0.47f
        val rawPx = rx * pixelsPerMeter
        val rawPy = -ry * pixelsPerMeter

        val rollRad = cam.rollDeg * (PI.toFloat() / 180f)
        val finalX: Float
        val finalY: Float
        if (rollRad != 0f) {
            val cr = cos(rollRad)
            val sr = sin(rollRad)
            finalX = centerX + (rawPx * cr - rawPy * sr)
            finalY = centerY + (rawPx * sr + rawPy * cr)
        } else {
            finalX = centerX + rawPx
            finalY = centerY + rawPy
        }

        return ProjectedPoint(
            screenX = finalX,
            screenY = finalY,
            depthMeters = camDepth,
            pixelsPerMeter = pixelsPerMeter
        )
    }
}
