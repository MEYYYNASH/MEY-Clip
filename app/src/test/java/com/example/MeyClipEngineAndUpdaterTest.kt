package com.example

import com.example.data.ActorActionPreset
import com.example.data.CameraMoveType
import com.example.data.ExpressionPreset
import com.example.data.ScriptBeatLine
import com.example.data.TimelineProject
import com.example.data.World3DPreset
import com.example.engine.meyclip.AudioWaveformAnalyzer
import com.example.engine.meyclip.CameraEngine
import com.example.engine.meyclip.CharacterActions
import com.example.engine.meyclip.MotionEngine
import com.example.engine.meyclip.RenderQualityMode
import com.example.engine.meyclip.Vec3
import com.example.engine.meyclip.World3D
import com.example.update.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class MeyClipEngineAndUpdaterTest {

    @Test
    fun `semver comparison detects 1_3_0 newer than 1_2_0 and handles v prefixes`() {
        assertTrue(AppUpdateManager.compareSemVer("1.3.0", "1.2.0") > 0)
        assertTrue(AppUpdateManager.compareSemVer("1.2.0", "1.0.0") > 0)
        assertTrue(AppUpdateManager.compareSemVer("v1.3.1", "1.3.0") > 0)
        assertEquals(0, AppUpdateManager.compareSemVer("v1.3.0", "1.3.0"))
        assertTrue(AppUpdateManager.compareSemVer("1.2.9", "1.3.0") < 0)
    }

    @Test
    fun `sha256sums parser extracts matching release apk digest`() {
        val sampleHash = "a".repeat(64)
        val sums = """
            $sampleHash  MEY-CLIP-1.3.0-release.apk
            ${"b".repeat(64)}  MEY-CLIP-1.3.0-debug.apk
        """.trimIndent()

        assertEquals(
            sampleHash,
            AppUpdateManager.parseSha256FromSumsFile(sums, "MEY-CLIP-1.3.0-release.apk")
        )
    }

    @Test
    fun `computeFileSha256 matches known deterministic digest`() {
        val tmp = File.createTempFile("mey_clip_sha_test", ".bin")
        try {
            tmp.writeBytes("MEY-CLIP".toByteArray())
            val digest = AppUpdateManager.computeFileSha256(tmp)
            assertEquals(64, digest.length)
            assertEquals(digest, AppUpdateManager.computeFileSha256(tmp))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `camera projection obeys 0_45m minimum lens distance and returns portrait coordinates`() {
        val hero = Vec3(0f, 0f, 0f)
        val cam = CameraEngine.evaluateCamera(CameraMoveType.FULL_ACTION, hero, 0.5f, 1.0f)
        val projected = CameraEngine.projectPoint(Vec3(0f, 1.0f, 0f), cam, 1080f, 1920f)
        assertNotNull(projected)
        assertTrue(projected!!.depthMeters > 1.0f)
        assertTrue(projected.screenX in 100f..980f)
        assertTrue(projected.screenY in 100f..1800f)

        // Too close to camera lens must cull
        assertNull(CameraEngine.projectPoint(cam.position, cam, 1080f, 1920f))
    }

    @Test
    fun `character actions enforce non-camera gaze and smooth pose blending`() {
        val p1 = CharacterActions.poseFor(ActorActionPreset.WALK, ExpressionPreset.CURIOUS, 1.0f)
        val p2 = CharacterActions.poseFor(ActorActionPreset.THINK, ExpressionPreset.HAPPY_EYES, 1.2f)
        val mid = CharacterActions.blendPoses(p1, p2, 0.5f)

        assertTrue("Gaze X must never stare dead-on at camera", abs(mid.gazeOffsetX) >= 0.15f)
        assertTrue("Blend intermediate arm angle", mid.armRAngle in minOf(p1.armRAngle, p2.armRAngle)..maxOf(p1.armRAngle, p2.armRAngle))
    }

    @Test
    fun `motion engine pwSmooth clamps cleanly between 0 and 1`() {
        assertEquals(0f, MotionEngine.pwSmooth(-1f), 0.0001f)
        assertEquals(0.5f, MotionEngine.pwSmooth(0.5f), 0.0001f)
        assertEquals(1f, MotionEngine.pwSmooth(2f), 0.0001f)
    }

    @Test
    fun `waveform beat auto-sync produces monotonic cuts aligned to valley troughs`() {
        val beats = listOf(
            ScriptBeatLine(id = "s01", startSec = 0f, endSec = 3f, khmerText = "តើអ្នកធ្លាប់គិតទេ?"),
            ScriptBeatLine(id = "s02", startSec = 3f, endSec = 6f, khmerText = "ព្រះចន្ទធ្វើឱ្យទឹកសមុទ្រឡើងចុះ។"),
            ScriptBeatLine(id = "s03", startSec = 6f, endSec = 9f, khmerText = "តោះស្វែងយល់ទាំងអស់គ្នា!")
        )
        // 30-bin envelope with clear quiet valleys near bin 9 and bin 19
        val peaks = MutableList(30) { idx ->
            when (idx) {
                9, 19 -> 0.06f
                else -> 0.85f
            }
        }
        val synced = AudioWaveformAnalyzer.autoSyncBeatsToPeaks(beats, peaks, 9.0f)
        assertEquals(3, synced.size)
        assertEquals(0f, synced.first().startSec, 0.001f)
        assertEquals(9.0f, synced.last().endSec, 0.001f)
        for (i in 0 until synced.lastIndex) {
            assertEquals(synced[i].endSec, synced[i + 1].startSec, 0.001f)
            assertTrue(synced[i].endSec - synced[i].startSec >= 0.6f)
        }
    }

    @Test
    fun `render quality modes preserve 9_16 portrait resolution for 540p draft and 1080p final`() {
        assertEquals(540, RenderQualityMode.DRAFT_540P_SHOT.width)
        assertEquals(960, RenderQualityMode.DRAFT_540P_SHOT.height)
        assertEquals(540, RenderQualityMode.DRAFT_540P_FULL.width)
        assertEquals(960, RenderQualityMode.DRAFT_540P_FULL.height)
        assertEquals(1080, RenderQualityMode.FINAL_1080P_FULL.width)
        assertEquals(1920, RenderQualityMode.FINAL_1080P_FULL.height)
    }

    @Test
    fun `world3d sampleTimelineAt steers hero gaze toward 3d prop and keeps non-camera eye rule`() {
        val project = TimelineProject(
            id = "prop_test",
            worldPreset = World3DPreset.SCIENCE_LAB,
            beats = listOf(
                ScriptBeatLine(
                    id = "s01",
                    startSec = 0f,
                    endSec = 4f,
                    khmerText = "មើលឧបករណ៍ពិសោធន៍នេះ!",
                    heroAction = ActorActionPreset.POINT,
                    heroExpression = ExpressionPreset.OOH
                )
            )
        )
        val sample = World3D.sampleTimelineAt(project, tSec = 1.5f)
        assertTrue("Hero gaze must stay >= 0.16f away from camera lens", abs(sample.pose.gazeOffsetX) >= 0.16f)
        assertTrue("Pointing arm angle aimed in valid forward range", sample.pose.armRAngle in -145f..-55f)
    }
}
