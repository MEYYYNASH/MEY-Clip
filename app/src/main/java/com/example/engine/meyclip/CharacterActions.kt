package com.example.engine.meyclip

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.data.ActorActionPreset
import com.example.data.ExpressionPreset
import com.example.data.OutfitPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ActorPoseState(
    val legLAngle: Float = 0f,
    val legRAngle: Float = 0f,
    val armLAngle: Float = 15f,
    val armRAngle: Float = -15f,
    val elbowLAngle: Float = 10f,
    val elbowRAngle: Float = -10f,
    val bodyLeanDeg: Float = 0f,
    val hipDropRatio: Float = 0f,     // 0 standing, 0.25..0.38 for sit/kneel/crouch
    val yOffRatio: Float = 0f,        // vertical bounce / hop off ground
    val eyeOpen: Float = 1.0f,
    val happyEyes: Boolean = false,
    val gazeOffsetX: Float = 0.28f,   // NEVER stare dead-on at camera (User Rule 2026-11-26)
    val gazeOffsetY: Float = -0.05f,
    val mouthKind: ExpressionPreset = ExpressionPreset.CURIOUS,
    val blush: Boolean = false,
    val sweat: Boolean = false
)

object CharacterActions {

    private val skinPalette = intArrayOf(
        0xFFEBC6A5.toInt(),
        0xFFDAAE8A.toInt(),
        0xFFC69872.toInt(),
        0xFFB08260.toInt()
    )

    fun poseFor(
        action: ActorActionPreset,
        expr: ExpressionPreset,
        tSec: Float,
        seed: Int = 1
    ): ActorPoseState {
        val waveSlow = MotionEngine.swave(tSec, 1.5f, seed * 0.7f)
        val waveWalk = MotionEngine.swave(tSec, 2.2f, seed * 0.5f)
        val waveRun = MotionEngine.swave(tSec, 3.2f, seed * 0.3f)

        val base = when (action) {
            ActorActionPreset.IDLE_ALIVE -> ActorPoseState(
                armLAngle = 14f + waveSlow * 4f,
                armRAngle = -14f - waveSlow * 4f,
                bodyLeanDeg = waveSlow * 1.5f,
                yOffRatio = abs(waveSlow) * 0.01f,
                gazeOffsetX = 0.32f
            )
            ActorActionPreset.WALK -> ActorPoseState(
                legLAngle = waveWalk * 26f,
                legRAngle = -waveWalk * 26f,
                armLAngle = -waveWalk * 24f + 10f,
                armRAngle = waveWalk * 24f - 10f,
                bodyLeanDeg = 4f,
                yOffRatio = abs(sin(tSec * 2.2f * 2f * PI.toFloat())) * 0.035f,
                gazeOffsetX = 0.42f
            )
            ActorActionPreset.RUN -> ActorPoseState(
                legLAngle = waveRun * 40f,
                legRAngle = -waveRun * 40f,
                armLAngle = -waveRun * 38f + 16f,
                armRAngle = waveRun * 38f - 16f,
                elbowLAngle = 45f,
                elbowRAngle = -45f,
                bodyLeanDeg = 10f,
                yOffRatio = abs(sin(tSec * 3.2f * 2f * PI.toFloat())) * 0.06f,
                gazeOffsetX = 0.46f
            )
            ActorActionPreset.POINT -> ActorPoseState(
                armLAngle = 16f,
                armRAngle = -112f + waveSlow * 5f,
                elbowRAngle = -10f,
                bodyLeanDeg = -3f,
                gazeOffsetX = 0.45f,
                gazeOffsetY = -0.14f
            )
            ActorActionPreset.THINK -> ActorPoseState(
                armLAngle = 20f,
                armRAngle = -132f,
                elbowRAngle = -78f,
                bodyLeanDeg = -4f,
                gazeOffsetX = -0.38f,
                gazeOffsetY = -0.45f
            )
            ActorActionPreset.EUREKA_HOP -> ActorPoseState(
                legLAngle = 12f,
                legRAngle = -12f,
                armLAngle = 135f,
                armRAngle = -135f,
                yOffRatio = abs(MotionEngine.swave(tSec, 2.0f)) * 0.14f,
                eyeOpen = 1.25f,
                happyEyes = true,
                gazeOffsetX = 0.35f,
                gazeOffsetY = -0.25f
            )
            ActorActionPreset.SHOCK -> ActorPoseState(
                armLAngle = 115f,
                armRAngle = -115f,
                elbowLAngle = 40f,
                elbowRAngle = -40f,
                bodyLeanDeg = -8f,
                yOffRatio = abs(MotionEngine.swave(tSec, 2.6f)) * 0.09f,
                eyeOpen = 1.35f,
                sweat = true,
                gazeOffsetX = -0.34f
            )
            ActorActionPreset.SIT -> ActorPoseState(
                legLAngle = 65f,
                legRAngle = 58f,
                armLAngle = 24f,
                armRAngle = -24f,
                hipDropRatio = 0.30f,
                gazeOffsetX = 0.30f
            )
            ActorActionPreset.KNEEL -> ActorPoseState(
                legLAngle = 45f,
                legRAngle = -35f,
                armLAngle = 28f,
                armRAngle = -68f,
                hipDropRatio = 0.24f,
                gazeOffsetX = 0.35f
            )
            ActorActionPreset.CROUCH -> ActorPoseState(
                legLAngle = 50f,
                legRAngle = -45f,
                armLAngle = 34f,
                armRAngle = -34f,
                bodyLeanDeg = 8f,
                hipDropRatio = 0.32f,
                gazeOffsetX = 0.40f
            )
            ActorActionPreset.ANXIOUS_SEARCH -> ActorPoseState(
                legLAngle = waveWalk * 14f,
                legRAngle = -waveWalk * 14f,
                armLAngle = 58f + waveSlow * 12f,
                armRAngle = -58f + waveSlow * 12f,
                bodyLeanDeg = 6f,
                sweat = true,
                gazeOffsetX = if (waveSlow >= 0f) 0.52f else -0.52f
            )
            ActorActionPreset.CROSS_ARMS -> ActorPoseState(
                armLAngle = 78f,
                armRAngle = -78f,
                elbowLAngle = -65f,
                elbowRAngle = 65f,
                bodyLeanDeg = -2f,
                gazeOffsetX = -0.36f
            )
        }

        val eyeOpenExpr = when (expr) {
            ExpressionPreset.OOH, ExpressionPreset.SCREAM -> 1.32f
            ExpressionPreset.CURIOUS -> 1.15f
            ExpressionPreset.WORRIED -> 0.85f
            else -> base.eyeOpen
        }

        return base.copy(
            happyEyes = expr == ExpressionPreset.HAPPY_EYES || base.happyEyes,
            eyeOpen = eyeOpenExpr,
            mouthKind = expr,
            blush = expr == ExpressionPreset.HAPPY_EYES || expr == ExpressionPreset.GRIN,
            sweat = expr == ExpressionPreset.WORRIED || expr == ExpressionPreset.SCREAM || base.sweat
        )
    }

    /**
     * Smooth 0.34s pose blending matching poseTimeline() from Actions.tsx (never 1-frame teleports).
     */
    fun blendPoses(a: ActorPoseState, b: ActorPoseState, rawT: Float): ActorPoseState {
        val t = MotionEngine.pwSmooth(rawT)
        return ActorPoseState(
            legLAngle = MotionEngine.lerp(a.legLAngle, b.legLAngle, t),
            legRAngle = MotionEngine.lerp(a.legRAngle, b.legRAngle, t),
            armLAngle = MotionEngine.lerp(a.armLAngle, b.armLAngle, t),
            armRAngle = MotionEngine.lerp(a.armRAngle, b.armRAngle, t),
            elbowLAngle = MotionEngine.lerp(a.elbowLAngle, b.elbowLAngle, t),
            elbowRAngle = MotionEngine.lerp(a.elbowRAngle, b.elbowRAngle, t),
            bodyLeanDeg = MotionEngine.lerp(a.bodyLeanDeg, b.bodyLeanDeg, t),
            hipDropRatio = MotionEngine.lerp(a.hipDropRatio, b.hipDropRatio, t),
            yOffRatio = MotionEngine.lerp(a.yOffRatio, b.yOffRatio, t),
            eyeOpen = MotionEngine.lerp(a.eyeOpen, b.eyeOpen, t),
            happyEyes = if (t < 0.5f) a.happyEyes else b.happyEyes,
            gazeOffsetX = MotionEngine.lerp(a.gazeOffsetX, b.gazeOffsetX, t).let {
                // Gaze enforcement: never allow looking dead-center at lens (|x| < 0.14)
                if (abs(it) < 0.15f) 0.25f else it
            },
            gazeOffsetY = MotionEngine.lerp(a.gazeOffsetY, b.gazeOffsetY, t),
            mouthKind = if (t < 0.5f) a.mouthKind else b.mouthKind,
            blush = if (t < 0.5f) a.blush else b.blush,
            sweat = if (t < 0.5f) a.sweat else b.sweat
        )
    }

    /**
     * Draws a flat 2D MEY-CLIP bean-head figure as a real card INSIDE the 3D scene:
     * - Ground contact shadow + mood-angled silhouette shadow
     * - Mood-lit clothes & rim highlight
     * - Unique deterministic face & hair
     */
    fun drawActor3DCard(
        canvas: Canvas,
        feetProjected: ProjectedPoint,
        heightMeters: Float,
        pose: ActorPoseState,
        outfit: OutfitPreset,
        skinToneIdx: Int,
        hairIdx: Int,
        mood: MotionEngine.MoodState,
        isCrowdExtra: Boolean = false
    ) {
        val totalPx = (heightMeters * feetProjected.pixelsPerMeter).coerceIn(28f, 1300f)
        val groundX = feetProjected.screenX
        val groundY = feetProjected.screenY

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val inkColor = Color.rgb(20, 24, 34)
        val outlineWidth = (totalPx * 0.022f).coerceIn(1.6f, 5.5f)

        // 1. Real Ground Contact Blob + Long Directional Mood Shadow (true feet y=0)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(62, 16, 20, 32)
        canvas.drawOval(
            RectF(groundX - totalPx * 0.22f, groundY - totalPx * 0.045f, groundX + totalPx * 0.22f, groundY + totalPx * 0.035f),
            paint
        )
        // Silhouette shadow stretch toward back-right
        val shadowPath = Path().apply {
            moveTo(groundX - totalPx * 0.14f, groundY)
            lineTo(groundX + totalPx * 0.52f, groundY + totalPx * 0.11f)
            lineTo(groundX + totalPx * 0.64f, groundY + totalPx * 0.06f)
            lineTo(groundX + totalPx * 0.12f, groundY - totalPx * 0.01f)
            close()
        }
        paint.color = Color.argb(34, 15, 22, 38)
        canvas.drawPath(shadowPath, paint)

        // Vertical offset for hop & hipDrop
        val hopPx = pose.yOffRatio * totalPx
        val dropPx = pose.hipDropRatio * totalPx
        val hipY = groundY - totalPx * 0.42f - hopPx + dropPx
        val shoulderY = hipY - totalPx * 0.24f
        val headCenterY = shoulderY - totalPx * 0.21f
        val headRx = totalPx * 0.21f
        val headRy = totalPx * 0.19f

        canvas.save()
        canvas.rotate(pose.bodyLeanDeg, groundX, hipY)

        // Tint clothes softly with world mood light (never pasted sticker look)
        val shirtColor = MotionEngine.lerpColor(outfit.shirtColorHex.toInt(), mood.keyLightColor, 0.16f)
        val pantsColor = MotionEngine.lerpColor(outfit.pantsColorHex.toInt(), mood.keyLightColor, 0.10f)
        val skinColor = MotionEngine.lerpColor(skinPalette[skinToneIdx.mod(skinPalette.size)], mood.keyLightColor, 0.10f)

        // 2. Legs & Shoes
        val legLen = (groundY - hopPx - hipY).coerceAtLeast(totalPx * 0.16f)
        drawLimb(canvas, groundX - totalPx * 0.08f, hipY, legLen, pose.legLAngle, pantsColor, inkColor, totalPx * 0.065f, outlineWidth)
        drawLimb(canvas, groundX + totalPx * 0.08f, hipY, legLen, pose.legRAngle, pantsColor, inkColor, totalPx * 0.065f, outlineWidth)

        // Back arm (Left)
        drawLimb(canvas, groundX - totalPx * 0.12f, shoulderY + totalPx * 0.02f, totalPx * 0.24f, pose.armLAngle, shirtColor, inkColor, totalPx * 0.052f, outlineWidth)

        // 3. Rounded Torso + Collar/Krama Accent
        val torsoRect = RectF(groundX - totalPx * 0.135f, shoulderY, groundX + totalPx * 0.135f, hipY + totalPx * 0.04f)
        paint.style = Paint.Style.FILL
        paint.color = shirtColor
        canvas.drawRoundRect(torsoRect, totalPx * 0.07f, totalPx * 0.07f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = outlineWidth
        paint.color = inkColor
        canvas.drawRoundRect(torsoRect, totalPx * 0.07f, totalPx * 0.07f, paint)

        // Outfit scarf/tie accent
        paint.style = Paint.Style.FILL
        paint.color = outfit.accentHex.toInt()
        canvas.drawRoundRect(
            RectF(groundX - totalPx * 0.09f, shoulderY - totalPx * 0.01f, groundX + totalPx * 0.09f, shoulderY + totalPx * 0.045f),
            totalPx * 0.03f, totalPx * 0.03f, paint
        )

        // Front arm (Right) + hand
        drawLimb(canvas, groundX + totalPx * 0.12f, shoulderY + totalPx * 0.02f, totalPx * 0.24f, pose.armRAngle, shirtColor, inkColor, totalPx * 0.052f, outlineWidth)

        // 4. Iconic MEY-CLIP Bean-Head FigureV2
        val headRect = RectF(groundX - headRx, headCenterY - headRy, groundX + headRx, headCenterY + headRy)
        paint.style = Paint.Style.FILL
        paint.color = skinColor
        canvas.drawRoundRect(headRect, headRy * 0.85f, headRy * 0.85f, paint)

        // Crisp rim highlight on top-left of bean head
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = outlineWidth * 0.9f
        paint.color = Color.argb(110, 255, 252, 235)
        canvas.drawArc(
            RectF(headRect.left + outlineWidth, headRect.top + outlineWidth, headRect.right - outlineWidth, headRect.bottom - outlineWidth),
            195f, 95f, false, paint
        )

        // Ink outline around bean head
        paint.color = inkColor
        paint.strokeWidth = outlineWidth
        canvas.drawRoundRect(headRect, headRy * 0.85f, headRy * 0.85f, paint)

        // Hair style (no mustaches on ponytail/female crowd extras!)
        paint.style = Paint.Style.FILL
        paint.color = if (isCrowdExtra && hairIdx % 5 == 4) Color.rgb(125, 130, 140) else Color.rgb(24, 26, 36)
        when (hairIdx.mod(4)) {
            0 -> {
                // Classic combed tuft
                canvas.drawArc(RectF(headRect.left - totalPx * 0.01f, headRect.top - totalPx * 0.04f, headRect.right + totalPx * 0.01f, headCenterY - headRy * 0.1f), 180f, 180f, true, paint)
            }
            1 -> {
                // Side wave + top cap
                val hp = Path().apply {
                    moveTo(headRect.left, headCenterY - headRy * 0.15f)
                    quadTo(groundX, headRect.top - totalPx * 0.09f, headRect.right, headCenterY - headRy * 0.2f)
                    quadTo(groundX + headRx * 0.2f, headRect.top + headRy * 0.28f, headRect.left, headCenterY - headRy * 0.15f)
                    close()
                }
                canvas.drawPath(hp, paint)
            }
            2 -> {
                // Ponytail / bun (explicitly clean face)
                canvas.drawCircle(headRect.left - totalPx * 0.04f, headCenterY - headRy * 0.35f, totalPx * 0.06f, paint)
                canvas.drawArc(RectF(headRect.left, headRect.top - totalPx * 0.03f, headRect.right, headCenterY - headRy * 0.15f), 180f, 180f, true, paint)
            }
            else -> {
                // Scientist spiky crown
                canvas.drawArc(RectF(headRect.left, headRect.top - totalPx * 0.05f, headRect.right, headCenterY - headRy * 0.18f), 175f, 190f, true, paint)
            }
        }

        // 5. Eyes & Gaze (looking into the scene, never camera!)
        val eyeY = headCenterY - headRy * 0.08f
        val eyeDx = headRx * 0.38f
        val eyeR = totalPx * 0.042f * pose.eyeOpen.coerceIn(0.6f, 1.35f)
        val gazeShiftX = pose.gazeOffsetX * eyeR * 0.48f
        val gazeShiftY = pose.gazeOffsetY * eyeR * 0.35f

        if (pose.happyEyes) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = outlineWidth
            paint.color = inkColor
            canvas.drawArc(RectF(groundX - eyeDx - eyeR, eyeY - eyeR * 0.5f, groundX - eyeDx + eyeR, eyeY + eyeR), 195f, 150f, false, paint)
            canvas.drawArc(RectF(groundX + eyeDx - eyeR, eyeY - eyeR * 0.5f, groundX + eyeDx + eyeR, eyeY + eyeR), 195f, 150f, false, paint)
        } else {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawCircle(groundX - eyeDx, eyeY, eyeR, paint)
            canvas.drawCircle(groundX + eyeDx, eyeY, eyeR, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = outlineWidth * 0.7f
            paint.color = inkColor
            canvas.drawCircle(groundX - eyeDx, eyeY, eyeR, paint)
            canvas.drawCircle(groundX + eyeDx, eyeY, eyeR, paint)

            // Pupils shifted toward 3D scene target
            paint.style = Paint.Style.FILL
            canvas.drawCircle(groundX - eyeDx + gazeShiftX, eyeY + gazeShiftY, eyeR * 0.48f, paint)
            canvas.drawCircle(groundX + eyeDx + gazeShiftX, eyeY + gazeShiftY, eyeR * 0.48f, paint)
        }

        // Brows
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = outlineWidth * 0.85f
        paint.color = inkColor
        val browY = eyeY - eyeR * 1.45f
        val browTilt = if (pose.mouthKind == ExpressionPreset.WORRIED || pose.mouthKind == ExpressionPreset.SCREAM) -totalPx * 0.018f else totalPx * 0.008f
        canvas.drawLine(groundX - eyeDx - eyeR, browY - browTilt, groundX - eyeDx + eyeR, browY + browTilt, paint)
        canvas.drawLine(groundX + eyeDx - eyeR, browY + browTilt, groundX + eyeDx + eyeR, browY - browTilt, paint)

        // Blush
        if (pose.blush) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(95, 240, 105, 115)
            canvas.drawOval(RectF(groundX - eyeDx - eyeR * 1.1f, eyeY + eyeR * 1.1f, groundX - eyeDx + eyeR * 0.7f, eyeY + eyeR * 1.8f), paint)
            canvas.drawOval(RectF(groundX + eyeDx - eyeR * 0.7f, eyeY + eyeR * 1.1f, groundX + eyeDx + eyeR * 1.1f, eyeY + eyeR * 1.8f), paint)
        }

        // Mouth
        val mouthY = headCenterY + headRy * 0.36f
        paint.color = inkColor
        when (pose.mouthKind) {
            ExpressionPreset.HAPPY_EYES, ExpressionPreset.GRIN -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(214, 78, 86)
                canvas.drawArc(RectF(groundX - eyeR * 1.4f, mouthY - eyeR * 0.6f, groundX + eyeR * 1.4f, mouthY + eyeR * 1.2f), 0f, 180f, true, paint)
            }
            ExpressionPreset.OOH, ExpressionPreset.SCREAM -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(165, 42, 54)
                val rx = eyeR * 0.9f
                val ry = if (pose.mouthKind == ExpressionPreset.SCREAM) eyeR * 1.3f else eyeR * 0.95f
                canvas.drawOval(RectF(groundX - rx, mouthY - ry * 0.5f, groundX + rx, mouthY + ry * 0.8f), paint)
            }
            ExpressionPreset.WORRIED -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = outlineWidth * 0.9f
                canvas.drawArc(RectF(groundX - eyeR * 1.1f, mouthY, groundX + eyeR * 1.1f, mouthY + eyeR), 195f, 150f, false, paint)
            }
            ExpressionPreset.CURIOUS -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = outlineWidth * 0.9f
                canvas.drawLine(groundX - eyeR * 0.85f, mouthY, groundX + eyeR * 0.85f, mouthY - totalPx * 0.008f, paint)
            }
        }

        // Sweat drop on shock/worried
        if (pose.sweat) {
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(130, 210, 255)
            canvas.drawCircle(headRect.right - totalPx * 0.04f, eyeY - eyeR, totalPx * 0.025f, paint)
        }

        canvas.restore()
    }

    private fun drawLimb(
        canvas: Canvas,
        startX: Float,
        startY: Float,
        length: Float,
        angleDeg: Float,
        fillColor: Int,
        inkColor: Int,
        thickness: Float,
        outlineWidth: Float
    ) {
        val rad = (90f + angleDeg) * (PI.toFloat() / 180f)
        val endX = startX + cos(rad) * length
        val endY = startY + sin(rad) * length
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        paint.color = inkColor
        paint.strokeWidth = thickness + outlineWidth * 1.4f
        canvas.drawLine(startX, startY, endX, endY, paint)

        paint.color = fillColor
        paint.strokeWidth = thickness
        canvas.drawLine(startX, startY, endX, endY, paint)
    }
}
