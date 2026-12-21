package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.meyclip.AnimationRenderStage
import com.example.engine.meyclip.RenderProgressSnapshot
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.GlassBorderStrong
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SmokedBase
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable 4-state MEY-CLIP Render Progress Overlay driven by StateFlow progress:
 * 1. Loading (circular loader + rotating particles)
 * 2. Sketching (stroke-by-stroke pencil outline via Compose Canvas + Path)
 * 3. Processing (animated timeline + moving light particles + actual frame X / Y)
 * 4. Completed (animated checkmark reveal + 100%)
 */
@Composable
fun MEYClipProgressOverlay(
    snapshot: RenderProgressSnapshot,
    onDismissCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = snapshot.stage != AnimationRenderStage.IDLE
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val animatedProgress by animateFloatAsState(
            targetValue = snapshot.progress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 160),
            label = "meyRenderProgress"
        )
        val pct = (animatedProgress * 100).toInt().coerceIn(0, 100)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SmokedBase.copy(alpha = 0.84f))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 390.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(GlassSurfaceElevated)
                    .border(1.dp, GlassBorderStrong, RoundedCornerShape(24.dp))
                    .padding(22.dp)
                    .testTag("mey_clip_progress_overlay"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "MEY-CLIP RENDER ENGINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextDimmed
                )
                Spacer(Modifier.height(14.dp))

                when (snapshot.stage) {
                    AnimationRenderStage.LOADING -> LoadingStageVisual()
                    AnimationRenderStage.SKETCHING -> SketchingStageVisual(progress = animatedProgress)
                    AnimationRenderStage.PROCESSING -> ProcessingStageVisual(progress = animatedProgress)
                    AnimationRenderStage.COMPLETED -> CompletedStageVisual()
                    AnimationRenderStage.ERROR -> CompletedStageVisual(isError = true)
                    AnimationRenderStage.IDLE -> Unit
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (snapshot.stage == AnimationRenderStage.COMPLETED) SignalReady else TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = snapshot.label.ifBlank {
                        when (snapshot.stage) {
                            AnimationRenderStage.LOADING -> "Initializing Animation Engine..."
                            AnimationRenderStage.SKETCHING -> "Sketching... $pct%"
                            AnimationRenderStage.PROCESSING -> "Rendering Frames... $pct%"
                            AnimationRenderStage.COMPLETED -> "Animation Completed!"
                            else -> ""
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                if (snapshot.totalFrames > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Rendering frame ${snapshot.currentFrame} / ${snapshot.totalFrames}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextDimmed
                    )
                }

                if (snapshot.stage == AnimationRenderStage.COMPLETED || snapshot.stage == AnimationRenderStage.ERROR) {
                    Spacer(Modifier.height(18.dp))
                    MonochromePillButton(
                        text = if (snapshot.stage == AnimationRenderStage.COMPLETED) "Done — View MP4" else "Close",
                        icon = MeyIcons.Check,
                        onClick = onDismissCompleted,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "dismiss_render_overlay_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingStageVisual() {
    val infinite = rememberInfiniteTransition(label = "loadingOrbit")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "orbitAngle"
    )

    Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(64.dp),
            color = ActivePillBg,
            trackColor = Color.White.copy(alpha = 0.14f),
            strokeWidth = 3.dp
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.width * 0.42f
            for (i in 0 until 6) {
                val rad = (angle + i * 60f) * (PI.toFloat() / 180f)
                val px = cx + cos(rad) * r
                val py = cy + sin(rad) * r
                drawCircle(
                    color = ActivePillBg.copy(alpha = 0.35f + (i / 6f) * 0.65f),
                    radius = (2.5f + i * 0.4f).dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
private fun SketchingStageVisual(progress: Float) {
    val infinite = rememberInfiniteTransition(label = "sketchSweep")
    val sweep by infinite.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "sketchPath"
    )
    val strokeRatio = (progress * 3f).coerceIn(sweep * 0.5f, 1f)

    Canvas(modifier = Modifier.size(110.dp)) {
        val w = size.width
        val h = size.height
        val sketchPath = Path().apply {
            // Bean-head + stilt roof pencil contour
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect = Rect(w * 0.25f, h * 0.16f, w * 0.75f, h * 0.54f),
                    radiusX = w * 0.20f,
                    radiusY = w * 0.20f
                )
            )
            moveTo(w * 0.34f, h * 0.54f)
            lineTo(w * 0.34f, h * 0.84f)
            moveTo(w * 0.66f, h * 0.54f)
            lineTo(w * 0.66f, h * 0.84f)
            moveTo(w * 0.24f, h * 0.66f)
            lineTo(w * 0.76f, h * 0.60f)
        }
        val pm = PathMeasure()
        pm.setPath(sketchPath, false)
        val out = Path()
        pm.getSegment(0f, pm.length * strokeRatio, out, true)

        drawPath(
            path = out,
            color = ActivePillBg,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Pencil tip dot following the current stroke point
        val pos = pm.getPosition(pm.length * strokeRatio)
        drawCircle(color = SignalReady, radius = 4.dp.toPx(), center = pos)
    }
}

@Composable
private fun ProcessingStageVisual(progress: Float) {
    val infinite = rememberInfiniteTransition(label = "timelineParticles")
    val shimmer by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "lightParticle"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SmokedBase)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
        ) {
            val fillW = size.width * progress.coerceIn(0.04f, 1f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF9FB8FF), ActivePillBg, SignalReady)
                ),
                size = size.copy(width = fillW)
            )
            // Timeline tick marks
            val ticks = 12
            for (t in 1 until ticks) {
                val tx = size.width * (t / ticks.toFloat())
                drawLine(
                    color = Color.White.copy(alpha = 0.18f),
                    start = Offset(tx, size.height * 0.65f),
                    end = Offset(tx, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            // Moving light particle along active timeline head
            val px = (shimmer * fillW).coerceIn(6f, size.width - 6f)
            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = Offset(px, size.height * 0.5f)
            )
        }
    }
}

@Composable
private fun CompletedStageVisual(isError: Boolean = false) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(isError) {
        anim.snapTo(0f)
        anim.animateTo(1f, animationSpec = spring(stiffness = 260f))
    }

    Canvas(modifier = Modifier.size(92.dp)) {
        val w = size.width
        val h = size.height
        val ringColor = if (isError) Color(0xFFFF6B6B) else SignalReady

        drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = 360f * anim.value.coerceIn(0f, 1f),
            useCenter = false,
            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
        )

        if (!isError) {
            val checkPath = Path().apply {
                moveTo(w * 0.28f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.68f)
                lineTo(w * 0.74f, h * 0.36f)
            }
            val pm = PathMeasure()
            pm.setPath(checkPath, false)
            val drawn = Path()
            pm.getSegment(0f, pm.length * anim.value.coerceIn(0f, 1f), drawn, true)
            drawPath(
                path = drawn,
                color = SignalReady,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
