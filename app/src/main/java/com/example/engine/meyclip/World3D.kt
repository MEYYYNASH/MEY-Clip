package com.example.engine.meyclip

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.ActorActionPreset
import com.example.data.ExpressionPreset
import com.example.data.OutfitPreset
import com.example.data.ScriptBeatLine
import com.example.data.TimelineProject
import com.example.data.World3DPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class RenderSceneSample(
    val beatIndex: Int,
    val currentBeat: ScriptBeatLine,
    val beatProgress: Float,
    val pose: ActorPoseState,
    val camera: CameraState,
    val mood: MotionEngine.MoodState
)

object World3D {

    fun heroPropPositionFor(preset: World3DPreset): Vec3 = when (preset) {
        World3DPreset.KHMER_STILT_VILLAGE -> Vec3(1.15f, 0.55f, -1.2f)
        World3DPreset.RICE_PADDY_MORNING -> Vec3(-2.5f, 2.2f, -4.8f)
        World3DPreset.SCIENCE_LAB -> Vec3(-1.4f, 1.0f, -1.9f)
        World3DPreset.CAMBODIAN_STREET -> Vec3(-2.4f, 1.6f, -4.0f)
        World3DPreset.ANGKOR_TEMPLE -> Vec3(0f, 2.8f, -7.2f)
    }

    fun sampleTimelineAt(
        project: TimelineProject,
        tSec: Float,
        viewportW: Float = 1080f,
        viewportH: Float = 1920f
    ): RenderSceneSample {
        val beats = project.beats.ifEmpty { TimelineProject.defaultMoonExplainerBeats() }
        val beatIdx = beats.indexOfFirst { tSec >= it.startSec && tSec <= it.endSec }
            .let { if (it >= 0) it else beats.lastIndex }
        val beat = beats[beatIdx]
        val beatDur = (beat.endSec - beat.startSec).coerceAtLeast(0.25f)
        val beatProgress = ((tSec - beat.startSec) / beatDur).coerceIn(0f, 1f)

        val heroX = if (beat.heroAction == ActorActionPreset.WALK || beat.heroAction == ActorActionPreset.RUN) {
            sin(tSec * 0.85f) * 0.85f
        } else 0f
        val heroFeet = Vec3(heroX, 0f, 0f)
        val camera = CameraEngine.evaluateCamera(beat.cameraMove, heroFeet, beatProgress, tSec)
        val mood = MotionEngine.moodAt(project.moodPreset, (tSec / project.totalDurationSec).coerceIn(0f, 1f))

        // Project real 3D hero prop -> 2D screen target (useProject() parity)
        val propProj = CameraEngine.projectPoint(heroPropPositionFor(project.worldPreset), camera, viewportW, viewportH)
        val headProj = CameraEngine.projectPoint(Vec3(heroX, 1.45f, 0f), camera, viewportW, viewportH)

        fun applyPropTarget(raw: ActorPoseState, action: ActorActionPreset): ActorPoseState {
            if (propProj == null || headProj == null) return raw
            val dx = (propProj.screenX - headProj.screenX) / (viewportW * 0.35f)
            val dy = (propProj.screenY - headProj.screenY) / (viewportH * 0.30f)
            val enforcedGazeX = dx.coerceIn(-0.65f, 0.65f).let {
                if (abs(it) < 0.16f) (if (it >= 0f) 0.24f else -0.24f) else it
            }
            val aimedArmR = if (action == ActorActionPreset.POINT) {
                val deg = (kotlin.math.atan2((propProj.screenY - headProj.screenY).toDouble(), (propProj.screenX - headProj.screenX).toDouble()) * 180.0 / PI).toFloat()
                (deg - 90f).coerceIn(-145f, -55f)
            } else raw.armRAngle
            return raw.copy(
                gazeOffsetX = enforcedGazeX,
                gazeOffsetY = dy.coerceIn(-0.45f, 0.35f),
                armRAngle = aimedArmR
            )
        }

        val targetPose = applyPropTarget(
            CharacterActions.poseFor(beat.heroAction, beat.heroExpression, tSec, seed = 1),
            beat.heroAction
        )
        val elapsedInBeat = (tSec - beat.startSec).coerceAtLeast(0f)
        val finalPose = if (beatIdx > 0 && elapsedInBeat < 0.34f) {
            val prevBeat = beats[beatIdx - 1]
            val prevPose = applyPropTarget(
                CharacterActions.poseFor(prevBeat.heroAction, prevBeat.heroExpression, tSec, seed = 1),
                prevBeat.heroAction
            )
            CharacterActions.blendPoses(prevPose, targetPose, elapsedInBeat / 0.34f)
        } else {
            targetPose
        }

        return RenderSceneSample(
            beatIndex = beatIdx,
            currentBeat = beat,
            beatProgress = beatProgress,
            pose = finalPose,
            camera = camera,
            mood = mood
        )
    }

    fun renderStage3DFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: TimelineProject,
        tSec: Float,
        khmerTypeface: Typeface,
        koulenTypeface: Typeface
    ) {
        val sample = sampleTimelineAt(project, tSec, width, height)
        val cam = sample.camera
        val mood = sample.mood
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Bright vivid Sky Dome gradient (never dark/muddy)
        val horizonPx = height * 0.55f
        paint.shader = LinearGradient(0f, 0f, 0f, horizonPx, mood.skyTop, mood.skyBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width, horizonPx + 24f, paint)
        paint.shader = null

        val orbX = width * 0.76f
        val orbY = height * 0.16f
        paint.shader = RadialGradient(
            orbX, orbY, width * 0.28f,
            intArrayOf(Color.argb(145, 255, 248, 220), Color.TRANSPARENT),
            floatArrayOf(0.2f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(orbX, orbY, width * 0.28f, paint)
        paint.shader = null
        paint.color = Color.argb(242, 255, 250, 234)
        canvas.drawCircle(orbX, orbY, width * 0.082f, paint)

        paint.color = Color.argb(165, 255, 255, 255)
        val cloudShift = ((tSec * 14f) % (width * 0.5f))
        canvas.drawOval(RectF(width * 0.06f + cloudShift * 0.4f, height * 0.11f, width * 0.42f + cloudShift * 0.4f, height * 0.17f), paint)
        canvas.drawOval(RectF(width * 0.52f - cloudShift * 0.3f, height * 0.20f, width * 0.90f - cloudShift * 0.3f, height * 0.25f), paint)

        // Distant hills closing horizon
        paint.color = MotionEngine.lerpColor(mood.groundColor, mood.skyBottom, 0.40f)
        val hills = Path().apply {
            moveTo(0f, horizonPx)
            quadTo(width * 0.28f, horizonPx - height * 0.055f, width * 0.55f, horizonPx - height * 0.015f)
            quadTo(width * 0.80f, horizonPx - height * 0.065f, width, horizonPx - height * 0.02f)
            lineTo(width, horizonPx + 30f)
            lineTo(0f, horizonPx + 30f)
            close()
        }
        canvas.drawPath(hills, paint)

        // 2. Ground Plane + Perspective Flush Pathway
        paint.color = mood.groundColor
        canvas.drawRect(0f, horizonPx, width, height, paint)
        drawPerspectiveGroundDetails(canvas, width, height, cam, project.worldPreset, mood, tSec)

        // 3. Depth-sorted SetPieces + Actor3D cards (<Cast3D>)
        val drawables = mutableListOf<Pair<Float, (Canvas) -> Unit>>()
        addPreset3DProps(drawables, project.worldPreset, cam, width, height, mood, tSec)

        val heroX = if (sample.currentBeat.heroAction == ActorActionPreset.WALK || sample.currentBeat.heroAction == ActorActionPreset.RUN) {
            sin(tSec * 0.85f) * 0.85f
        } else 0f
        CameraEngine.projectPoint(Vec3(heroX, 0f, 0f), cam, width, height)?.let { proj ->
            drawables += proj.depthMeters to { c ->
                CharacterActions.drawActor3DCard(
                    canvas = c,
                    feetProjected = proj,
                    heightMeters = project.hero.heightMeters,
                    pose = sample.pose,
                    outfit = project.hero.outfit,
                    skinToneIdx = project.hero.skinToneIndex,
                    hairIdx = project.hero.hairStyleIndex,
                    mood = mood,
                    isCrowdExtra = false
                )
            }
        }

        val crowdSlots = listOf(Vec3(-1.85f, 0f, -1.6f), Vec3(1.95f, 0f, -2.1f), Vec3(-2.6f, 0f, -3.4f), Vec3(2.8f, 0f, -3.8f))
        for (i in 0 until project.hero.crowdCount.coerceIn(0, crowdSlots.size)) {
            val slot = crowdSlots[i]
            CameraEngine.projectPoint(slot, cam, width, height)?.let { proj ->
                val extraPose = CharacterActions.poseFor(
                    ActorActionPreset.IDLE_ALIVE,
                    ExpressionPreset.CURIOUS,
                    tSec,
                    seed = 10 + i
                ).copy(gazeOffsetX = if (slot.x < 0f) 0.45f else -0.45f)
                val extraOutfit = OutfitPreset.entries[(i + 1) % OutfitPreset.entries.size]
                drawables += proj.depthMeters to { c ->
                    CharacterActions.drawActor3DCard(
                        canvas = c,
                        feetProjected = proj,
                        heightMeters = 1.62f,
                        pose = extraPose,
                        outfit = extraOutfit,
                        skinToneIdx = i + 1,
                        hairIdx = i + 2,
                        mood = mood,
                        isCrowdExtra = true
                    )
                }
            }
        }

        drawables.sortByDescending { it.first }
        drawables.forEach { it.second.invoke(canvas) }

        // 4. Volumetric God-Rays
        if (project.enableGodRays) {
            paint.shader = LinearGradient(
                orbX, 0f, width * 0.25f, height * 0.72f,
                intArrayOf(Color.argb(44, 255, 245, 200), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            val ray = Path().apply {
                moveTo(orbX - width * 0.08f, 0f)
                lineTo(orbX + width * 0.14f, 0f)
                lineTo(width * 0.52f, height * 0.75f)
                lineTo(width * 0.14f, height * 0.75f)
                close()
            }
            canvas.drawPath(ray, paint)
            paint.shader = null
        }

        // 5. Foreground fore() Leaves
        if (project.enableForegroundLeaves) {
            drawForegroundLeaves(canvas, width, height, tSec)
        }

        // Light vignette (<= 0.12)
        paint.shader = RadialGradient(
            width * 0.5f, height * 0.48f, height * 0.72f,
            intArrayOf(Color.TRANSPARENT, Color.argb(28, 12, 16, 24)),
            floatArrayOf(0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null

        // 6. SAFE-zone Motion Graphics + Word-by-Word Koulen Subtitles
        drawExplainerOverlays(canvas, width, height, project, sample, koulenTypeface, khmerTypeface)
    }

    private fun drawPerspectiveGroundDetails(
        canvas: Canvas,
        width: Float,
        height: Float,
        cam: CameraState,
        preset: World3DPreset,
        mood: MotionEngine.MoodState,
        tSec: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val roadColor = when (preset) {
            World3DPreset.SCIENCE_LAB -> Color.rgb(185, 198, 212)
            World3DPreset.CAMBODIAN_STREET -> Color.rgb(92, 98, 108)
            World3DPreset.ANGKOR_TEMPLE -> Color.rgb(168, 145, 114)
            else -> Color.rgb(186, 152, 108)
        }
        val fl = CameraEngine.projectPoint(Vec3(-1.35f, 0f, 4f), cam, width, height)
        val fr = CameraEngine.projectPoint(Vec3(1.35f, 0f, 4f), cam, width, height)
        val bl = CameraEngine.projectPoint(Vec3(-1.35f, 0f, -10f), cam, width, height)
        val br = CameraEngine.projectPoint(Vec3(1.35f, 0f, -10f), cam, width, height)
        if (fl != null && fr != null && bl != null && br != null) {
            val path = Path().apply {
                moveTo(fl.screenX, fl.screenY)
                lineTo(fr.screenX, fr.screenY)
                lineTo(br.screenX, br.screenY)
                lineTo(bl.screenX, bl.screenY)
                close()
            }
            paint.color = MotionEngine.lerpColor(roadColor, mood.keyLightColor, 0.14f)
            canvas.drawPath(path, paint)

            paint.color = Color.argb(58, 28, 32, 42)
            paint.strokeWidth = 2f
            paint.style = Paint.Style.STROKE
            for (zStep in -8..3 step 2) {
                val p1 = CameraEngine.projectPoint(Vec3(-1.35f, 0f, zStep.toFloat()), cam, width, height)
                val p2 = CameraEngine.projectPoint(Vec3(1.35f, 0f, zStep.toFloat()), cam, width, height)
                if (p1 != null && p2 != null) {
                    canvas.drawLine(p1.screenX, p1.screenY, p2.screenX, p2.screenY, paint)
                }
            }
            paint.style = Paint.Style.FILL
        }

        // Background particles kept behind subject plane (z <= -2.5m)
        paint.color = Color.argb(145, 255, 236, 178)
        for (p in 0..4) {
            val pz = -2.5f - p * 0.8f
            val px = -2.0f + ((p * 1.3f + tSec * 0.45f) % 4.0f)
            val py = 0.6f + abs(sin(tSec * 1.1f + p)) * 1.8f
            CameraEngine.projectPoint(Vec3(px, py, pz), cam, width, height)?.let { pt ->
                canvas.drawCircle(pt.screenX, pt.screenY, (0.04f * pt.pixelsPerMeter).coerceIn(2f, 9f), paint)
            }
        }
    }

    private fun addPreset3DProps(
        drawables: MutableList<Pair<Float, (Canvas) -> Unit>>,
        preset: World3DPreset,
        cam: CameraState,
        width: Float,
        height: Float,
        mood: MotionEngine.MoodState,
        tSec: Float
    ) {
        val ink = Color.rgb(24, 28, 38)
        when (preset) {
            World3DPreset.KHMER_STILT_VILLAGE -> {
                addKhmerStiltHouse3D(drawables, Vec3(-2.5f, 0f, -4.4f), cam, width, height, mood, ink)
                addSugarPalm3D(drawables, Vec3(2.8f, 0f, -5.2f), 6.4f, cam, width, height, tSec, ink)
                addClayWaterJar3D(drawables, Vec3(1.15f, 0f, -1.2f), cam, width, height, ink)
            }
            World3DPreset.RICE_PADDY_MORNING -> {
                addSugarPalm3D(drawables, Vec3(-2.5f, 0f, -4.8f), 6.8f, cam, width, height, tSec, ink)
                addSugarPalm3D(drawables, Vec3(2.6f, 0f, -5.6f), 6.0f, cam, width, height, tSec + 1.2f, ink)
                addKhmerStiltHouse3D(drawables, Vec3(2.4f, 0f, -6.5f), cam, width, height, mood, ink)
            }
            World3DPreset.SCIENCE_LAB -> {
                addLabBench3D(drawables, Vec3(-1.4f, 0f, -1.9f), cam, width, height, mood, ink, tSec)
                addLabBench3D(drawables, Vec3(1.8f, 0f, -2.9f), cam, width, height, mood, ink, tSec + 0.9f)
            }
            World3DPreset.CAMBODIAN_STREET -> {
                addShophouse3D(drawables, Vec3(-2.8f, 0f, -4.2f), cam, width, height, Color.rgb(242, 198, 126), ink)
                addShophouse3D(drawables, Vec3(2.9f, 0f, -4.6f), cam, width, height, Color.rgb(154, 206, 214), ink)
            }
            World3DPreset.ANGKOR_TEMPLE -> {
                addPrasatTower3D(drawables, Vec3(0f, 0f, -7.2f), cam, width, height, mood, ink)
                addSugarPalm3D(drawables, Vec3(-3.0f, 0f, -4.6f), 6.2f, cam, width, height, tSec, ink)
            }
        }
    }

    private fun addKhmerStiltHouse3D(
        drawables: MutableList<Pair<Float, (Canvas) -> Unit>>,
        pos: Vec3,
        cam: CameraState,
        w: Float,
        h: Float,
        mood: MotionEngine.MoodState,
        ink: Int
    ) {
        val base = CameraEngine.projectPoint(pos, cam, w, h) ?: return
        drawables += base.depthMeters to { c ->
            val s = base.pixelsPerMeter
            val houseW = 2.9f * s
            val stiltH = 1.15f * s
            val bodyH = 1.35f * s
            val roofH = 1.15f * s
            val x0 = base.screenX - houseW * 0.5f
            val yG = base.screenY
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val outline = (0.025f * s).coerceIn(1.5f, 4f)

            p.color = Color.rgb(92, 58, 36)
            p.strokeWidth = (0.11f * s).coerceAtLeast(3f)
            for (k in 0..3) {
                val sx = x0 + houseW * (0.12f + k * 0.25f)
                c.drawLine(sx, yG - stiltH, sx, yG, p)
            }
            val bodyTop = yG - stiltH - bodyH
            p.style = Paint.Style.FILL
            p.color = MotionEngine.lerpColor(Color.rgb(201, 141, 85), mood.keyLightColor, 0.16f)
            c.drawRect(x0 + houseW * 0.05f, bodyTop, x0 + houseW * 0.95f, yG - stiltH, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = outline
            p.color = ink
            c.drawRect(x0 + houseW * 0.05f, bodyTop, x0 + houseW * 0.95f, yG - stiltH, p)

            // Steep Khmer roof with crossed gable finials
            val roof = Path().apply {
                moveTo(x0 - houseW * 0.05f, bodyTop + bodyH * 0.1f)
                lineTo(x0 + houseW * 0.5f, bodyTop - roofH)
                lineTo(x0 + houseW * 1.05f, bodyTop + bodyH * 0.1f)
                close()
            }
            p.style = Paint.Style.FILL
            p.color = MotionEngine.lerpColor(Color.rgb(148, 66, 48), mood.keyLightColor, 0.15f)
            c.drawPath(roof, p)
            p.style = Paint.Style.STROKE
            p.color = ink
            c.drawPath(roof, p)

            // Warm window
            p.style = Paint.Style.FILL
            p.color = Color.rgb(248, 198, 108)
            c.drawRect(x0 + houseW * 0.36f, bodyTop + bodyH * 0.3f, x0 + houseW * 0.64f, bodyTop + bodyH * 0.72f, p)
        }
    }

    private fun addSugarPalm3D(
        drawables: MutableList<Pair<Float, (Canvas) -> Unit>>,
        pos: Vec3,
        heightM: Float,
        cam: CameraState,
        w: Float,
        h: Float,
        tSec: Float,
        ink: Int
    ) {
        val base = CameraEngine.projectPoint(pos, cam, w, h) ?: return
        drawables += base.depthMeters to { c ->
            val s = base.pixelsPerMeter
            val totalH = heightM * s
            val sway = MotionEngine.swave(tSec, 0.8f, pos.x) * 0.05f
            val bx = base.screenX
            val by = base.screenY
            val tx = bx + sin(sway) * totalH * 0.25f
            val ty = by - totalH

            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.color = ink
            p.strokeWidth = (0.20f * s).coerceIn(4f, 18f)
            val trunk = Path().apply {
                moveTo(bx, by)
                quadTo(bx + sin(sway) * totalH * 0.08f, by - totalH * 0.55f, tx, ty)
            }
            c.drawPath(trunk, p)
            p.color = Color.rgb(112, 82, 56)
            p.strokeWidth = (0.14f * s).coerceIn(3f, 14f)
            c.drawPath(trunk, p)

            p.color = Color.rgb(66, 134, 62)
            p.strokeWidth = (0.10f * s).coerceIn(2f, 10f)
            for (f in 0..8) {
                val a = (-155f + f * (190f / 8f)) * (PI.toFloat() / 180f) + sway
                val len = totalH * 0.24f
                val fx = tx + cos(a) * len
                val fy = ty + sin(a) * len + totalH * 0.04f
                c.drawLine(tx, ty, fx, fy, p)
            }
        }
    }

    private fun addClayWaterJar3D(
        drawables: MutableList<Pair<Float, (Canvas) -> Unit>>,
        pos: Vec3,
        cam: CameraState,
        w: Float,
        h: Float,
        ink: Int
    ) {
        val base = CameraEngine.projectPoint(pos, cam, w, h) ?: return
        drawables += base.depthMeters to { c ->
            val s = base.pixelsPerMeter
            val jr = 0.36f * s
            val jh = 0.72f * s
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = RectF(base.screenX - jr, base.screenY - jh, base.screenX + jr, base.screenY)
            p.style = Paint.Style.FILL
            p.color = Color.rgb(165, 96, 58)
            c.drawOval(rect, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = (0.025f * s).coerceIn(1.5f, 4f)
            p.color = ink
            c.drawOval(rect, p)
        }
    }

    private fun addLabBench3D(
        drawables: MutableList<Pair<Float, (Canvas) -> Unit>>,
        pos: Vec3,
        cam: CameraState,
        w: Float,
        h: Float,
        mood: MotionEngine.MoodState,
        ink: Int,
        tSec: Float
    ) {
        val base = CameraEngine.projectPoint(pos, cam, w, h) ?: return
        drawables += base.depthMeters to { c ->
            val s = base.pixelsPerMeter
            val bw = 1.6f * s
            val bh = 0.85f * s
            val x0 = base.screenX - bw * 0.5f
            val yG = base.screenY
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = Color.rgb(214, 224, 236)
            c.drawRect(x0, yG - bh, x0 + bw, yG, p)
            p.color = Color.rgb(52, 68, 86)
            c.drawRect(x0 - bw * 0.04f, yG - bh - bh * 0.08f, x0 + bw * 1.04f, yG - bh, p)

            // Glowing beaker on top
            val bx = base.screenX - bw * 0.12f
            val by = yG - bh - bh * 0.08f
            p.color = MotionEngine.lerpColor(Color.rgb(56, 189, 248), Color.rgb(94, 234, 212), abs(sin(tSec * 2f)))
            c.drawRoundRect(RectF(bx, by - 0.34f * s, bx + 0.24f * s, by), 4f, 4f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2.5f
            p.color = ink
            c.drawRect(x0, yG - bh, x0 + bw, yG, p)
        }
    }

    private fun addShophouse3D(
        drawables: MutableList<Pair<Float, (Canvas) -> Unit>>,
        pos: Vec3,
        cam: CameraState,
        w: Float,
        h: Float,
        wallColor: Int,
        ink: Int
    ) {
        val base = CameraEngine.projectPoint(pos, cam, w, h) ?: return
        drawables += base.depthMeters to { c ->
            val s = base.pixelsPerMeter
            val bw = 3.1f * s
            val bh = 3.8f * s
            val x0 = base.screenX - bw * 0.5f
            val yG = base.screenY
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = wallColor
            c.drawRect(x0, yG - bh, x0 + bw, yG, p)
            p.color = Color.rgb(212, 74, 62)
            c.drawRect(x0 - bw * 0.05f, yG - bh * 0.45f, x0 + bw * 1.05f, yG - bh * 0.36f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f
            p.color = ink
            c.drawRect(x0, yG - bh, x0 + bw, yG, p)
        }
    }

    private fun addPrasatTower3D(
        drawables: MutableList<Pair<Float, (Canvas) -> Unit>>,
        pos: Vec3,
        cam: CameraState,
        w: Float,
        h: Float,
        mood: MotionEngine.MoodState,
        ink: Int
    ) {
        val base = CameraEngine.projectPoint(pos, cam, w, h) ?: return
        drawables += base.depthMeters to { c ->
            val s = base.pixelsPerMeter
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val stone = MotionEngine.lerpColor(Color.rgb(154, 138, 118), mood.keyLightColor, 0.16f)
            for (tier in 0..4) {
                val tw = (3.4f - tier * 0.55f) * s
                val th = 1.1f * s
                val yBot = base.screenY - tier * th * 0.92f
                val r = RectF(base.screenX - tw * 0.5f, yBot - th, base.screenX + tw * 0.5f, yBot)
                p.style = Paint.Style.FILL
                p.color = stone
                c.drawRect(r, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2.5f
                p.color = ink
                c.drawRect(r, p)
            }
        }
    }

    private fun drawForegroundLeaves(canvas: Canvas, width: Float, height: Float, tSec: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val sway = MotionEngine.swave(tSec, 0.9f) * 14f
        paint.color = Color.argb(175, 28, 62, 34)
        val leftLeaf = Path().apply {
            moveTo(0f, height * 0.12f)
            quadTo(width * 0.16f + sway, height * 0.18f, width * 0.08f + sway, height * 0.34f)
            quadTo(0f, height * 0.28f, 0f, height * 0.12f)
            close()
        }
        canvas.drawPath(leftLeaf, paint)

        val rightLeaf = Path().apply {
            moveTo(width, height * 0.72f)
            quadTo(width * 0.84f - sway, height * 0.66f, width * 0.90f - sway, height * 0.88f)
            lineTo(width, height * 0.92f)
            close()
        }
        canvas.drawPath(rightLeaf, paint)
    }

    private fun drawExplainerOverlays(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: TimelineProject,
        sample: RenderSceneSample,
        koulenTypeface: Typeface,
        khmerTypeface: Typeface
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val beat = sample.currentBeat

        // Top badge / Counter in SAFE zone (y ~ 240 / 1920)
        val badge = beat.badgeText.trim()
        if (badge.isNotEmpty() || beat.counterTarget != null) {
            val pop = MotionEngine.easeOutBack((sample.beatProgress * 3.2f).coerceIn(0f, 1f))
            val labelText = if (beat.counterTarget != null) {
                val countNow = (beat.counterTarget * MotionEngine.pwSmooth((sample.beatProgress * 1.4f).coerceIn(0f, 1f))).toInt()
                if (badge.isNotEmpty()) "$badge • $countNow" else countNow.toString()
            } else badge

            val chipY = height * (240f / 1920f)
            paint.typeface = if (project.useKoulenFont) koulenTypeface else khmerTypeface
            paint.textSize = (width * 0.048f) * pop.coerceIn(0.6f, 1.05f)
            paint.textAlign = Paint.Align.CENTER

            val textW = paint.measureText(labelText)
            val padX = width * 0.04f
            val chipRect = RectF(
                width * 0.5f - textW * 0.5f - padX,
                chipY - paint.textSize,
                width * 0.5f + textW * 0.5f + padX,
                chipY + paint.textSize * 0.42f
            )
            paint.color = Color.argb(218, 22, 26, 36)
            canvas.drawRoundRect(chipRect, 999f, 999f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.rgb(245, 200, 76)
            canvas.drawRoundRect(chipRect, 999f, 999f, paint)

            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawText(labelText, width * 0.5f, chipY, paint)
        }

        // Word-by-word Koulen Khmer Subtitles at y = 1380 / 1920 with thick rounded ink outline (NEVER CSS spike)
        if (project.enableWordSubtitles && beat.khmerText.isNotBlank()) {
            val words = KhmerWordSegmenter.segmentWords(beat.khmerText)
            if (words.isNotEmpty()) {
                val wordIdx = (sample.beatProgress * words.size).toInt().coerceIn(0, words.lastIndex)
                val activeWord = words[wordIdx]
                val isKey = beat.keyWordHighlight.isNotBlank() &&
                    (activeWord.contains(beat.keyWordHighlight) || beat.keyWordHighlight.contains(activeWord))

                val subY = height * (1380f / 1920f)
                paint.typeface = if (project.useKoulenFont) koulenTypeface else khmerTypeface
                paint.textAlign = Paint.Align.CENTER
                val pop = MotionEngine.easeOutBack(((sample.beatProgress * words.size - wordIdx) * 3.5f).coerceIn(0f, 1f))
                paint.textSize = (width * 0.088f) * (0.85f + 0.15f * pop)

                // Round ink outline first
                paint.style = Paint.Style.STROKE
                paint.strokeJoin = Paint.Join.ROUND
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = width * 0.018f
                paint.color = Color.rgb(18, 22, 32)
                canvas.drawText(activeWord, width * 0.5f, subY, paint)

                // Bright Koulen fill on top
                paint.style = Paint.Style.FILL
                paint.color = if (isKey) Color.rgb(250, 212, 72) else Color.WHITE
                canvas.drawText(activeWord, width * 0.5f, subY, paint)
            }
        }
    }
}
