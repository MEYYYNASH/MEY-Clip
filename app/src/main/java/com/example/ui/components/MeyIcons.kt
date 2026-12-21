package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TextPrimary

/**
 * Custom geometric 4-point sparkle SVG brand logo ("MEY Studio")
 */
@Composable
fun MeySparkleLogo(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = TextPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val outerR = w * 0.44f
        val innerR = w * 0.13f

        // Outer subtle aperture ring
        drawCircle(
            color = tint.copy(alpha = 0.28f),
            radius = w * 0.46f,
            style = Stroke(width = 1.4.dp.toPx())
        )

        // Crisp 4-point geometric sparkle star
        val starPath = Path().apply {
            moveTo(cx, cy - outerR)
            quadraticTo(cx + innerR * 0.25f, cy - innerR * 0.25f, cx + outerR, cy)
            quadraticTo(cx + innerR * 0.25f, cy + innerR * 0.25f, cx, cy + outerR)
            quadraticTo(cx - innerR * 0.25f, cy + innerR * 0.25f, cx - outerR, cy)
            quadraticTo(cx - innerR * 0.25f, cy - innerR * 0.25f, cx, cy - outerR)
            close()
        }
        drawPath(
            path = starPath,
            color = tint,
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
        drawCircle(
            color = tint,
            radius = w * 0.055f
        )
    }
}

/**
 * Pure monochrome 1.8dp stroke ImageVector icons — zero emojis anywhere.
 */
object MeyIcons {
    private fun strokeIcon(
        name: String,
        block: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun androidx.compose.ui.graphics.vector.ImageVector.Builder.strokePath(
        pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder
        )
    }

    val CoverStage: ImageVector by lazy {
        strokeIcon("CoverStage") {
            strokePath {
                moveTo(4f, 5f)
                lineTo(20f, 5f)
                curveTo(21.1f, 5f, 22f, 5.9f, 22f, 7f)
                lineTo(22f, 17f)
                curveTo(22f, 18.1f, 21.1f, 19f, 20f, 19f)
                lineTo(4f, 19f)
                curveTo(2.9f, 19f, 2f, 18.1f, 2f, 17f)
                lineTo(2f, 7f)
                curveTo(2f, 5.9f, 2.9f, 5f, 4f, 5f)
                close()
                moveTo(10f, 9f)
                lineTo(15.5f, 12f)
                lineTo(10f, 15f)
                close()
            }
        }
    }

    val VoiceMic: ImageVector by lazy {
        strokeIcon("VoiceMic") {
            strokePath {
                moveTo(12f, 3f)
                curveTo(10.34f, 3f, 9f, 4.34f, 9f, 6f)
                lineTo(9f, 11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
                curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
                lineTo(15f, 6f)
                curveTo(15f, 4.34f, 13.66f, 3f, 12f, 3f)
                close()
                moveTo(5f, 11f)
                curveTo(5f, 14.87f, 8.13f, 18f, 12f, 18f)
                curveTo(15.87f, 18f, 19f, 14.87f, 19f, 11f)
                moveTo(12f, 18f)
                lineTo(12f, 21f)
                moveTo(8f, 21f)
                lineTo(16f, 21f)
            }
        }
    }

    val AudioMaster: ImageVector by lazy {
        strokeIcon("AudioMaster") {
            strokePath {
                moveTo(4f, 14f)
                lineTo(4f, 10f)
                moveTo(8f, 17f)
                lineTo(8f, 7f)
                moveTo(12f, 20f)
                lineTo(12f, 4f)
                moveTo(16f, 16f)
                lineTo(16f, 8f)
                moveTo(20f, 13f)
                lineTo(20f, 11f)
            }
        }
    }

    val Inspector: ImageVector by lazy {
        strokeIcon("Inspector") {
            strokePath {
                moveTo(11f, 4f)
                curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
                curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
                curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
                curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f)
                close()
                moveTo(16.2f, 16.2f)
                lineTo(21f, 21f)
                moveTo(8f, 11f)
                lineTo(14f, 11f)
                moveTo(11f, 8f)
                lineTo(11f, 14f)
            }
        }
    }

    val StorySparkle: ImageVector by lazy {
        strokeIcon("StorySparkle") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(14.2f, 9.8f)
                lineTo(21f, 12f)
                lineTo(14.2f, 14.2f)
                lineTo(12f, 21f)
                lineTo(9.8f, 14.2f)
                lineTo(3f, 12f)
                lineTo(9.8f, 9.8f)
                close()
            }
        }
    }

    val SettingsGear: ImageVector by lazy {
        strokeIcon("SettingsGear") {
            strokePath {
                moveTo(12f, 8.5f)
                curveTo(13.93f, 8.5f, 15.5f, 10.07f, 15.5f, 12f)
                curveTo(15.5f, 13.93f, 13.93f, 15.5f, 12f, 15.5f)
                curveTo(10.07f, 15.5f, 8.5f, 13.93f, 8.5f, 12f)
                curveTo(8.5f, 10.07f, 10.07f, 8.5f, 12f, 8.5f)
                close()
                moveTo(12f, 3f)
                lineTo(12f, 5f)
                moveTo(12f, 19f)
                lineTo(12f, 21f)
                moveTo(3f, 12f)
                lineTo(5f, 12f)
                moveTo(19f, 12f)
                lineTo(21f, 12f)
                moveTo(5.64f, 5.64f)
                lineTo(7.05f, 7.05f)
                moveTo(16.95f, 16.95f)
                lineTo(18.36f, 18.36f)
                moveTo(18.36f, 5.64f)
                lineTo(16.95f, 7.05f)
                moveTo(7.05f, 16.95f)
                lineTo(5.64f, 18.36f)
            }
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("Play") {
            strokePath {
                moveTo(7f, 5f)
                lineTo(19f, 12f)
                lineTo(7f, 19f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("Pause") {
            strokePath {
                moveTo(8f, 5f)
                lineTo(8f, 19f)
                moveTo(16f, 5f)
                lineTo(16f, 19f)
            }
        }
    }

    val ExportDownload: ImageVector by lazy {
        strokeIcon("ExportDownload") {
            strokePath {
                moveTo(12f, 4f)
                lineTo(12f, 15f)
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                moveTo(4f, 19f)
                lineTo(20f, 19f)
            }
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            strokePath {
                moveTo(16f, 6f)
                circlePath(16f, 6f, 2.5f)
                moveTo(6f, 12f)
                circlePath(6f, 12f, 2.5f)
                moveTo(16f, 18f)
                circlePath(16f, 18f, 2.5f)
                moveTo(8.2f, 10.9f)
                lineTo(13.8f, 7.1f)
                moveTo(8.2f, 13.1f)
                lineTo(13.8f, 16.9f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        strokeIcon("Folder") {
            strokePath {
                moveTo(3f, 7f)
                curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f)
                lineTo(9.5f, 5f)
                lineTo(11.5f, 7f)
                lineTo(19f, 7f)
                curveTo(20.1f, 7f, 21f, 7.9f, 21f, 9f)
                lineTo(21f, 17f)
                curveTo(21f, 18.1f, 20.1f, 19f, 19f, 19f)
                lineTo(5f, 19f)
                curveTo(3.9f, 19f, 3f, 18.1f, 3f, 17f)
                close()
            }
        }
    }

    val ImagePicker: ImageVector by lazy {
        strokeIcon("ImagePicker") {
            strokePath {
                moveTo(4f, 4f)
                lineTo(20f, 4f)
                curveTo(20.55f, 4f, 21f, 4.45f, 21f, 5f)
                lineTo(21f, 19f)
                curveTo(21f, 19.55f, 20.55f, 20f, 20f, 20f)
                lineTo(4f, 20f)
                curveTo(3.45f, 20f, 3f, 19.55f, 3f, 19f)
                lineTo(3f, 5f)
                curveTo(3f, 4.45f, 3.45f, 4f, 4f, 4f)
                close()
                moveTo(3f, 16f)
                lineTo(8.5f, 10.5f)
                lineTo(13.5f, 15.5f)
                lineTo(16.5f, 12.5f)
                lineTo(21f, 17f)
            }
        }
    }

    val Terminal: ImageVector by lazy {
        strokeIcon("Terminal") {
            strokePath {
                moveTo(4f, 6f)
                lineTo(20f, 6f)
                curveTo(21.1f, 6f, 22f, 6.9f, 22f, 8f)
                lineTo(22f, 17f)
                curveTo(22f, 18.1f, 21.1f, 19f, 20f, 19f)
                lineTo(4f, 19f)
                curveTo(2.9f, 19f, 2f, 18.1f, 2f, 17f)
                lineTo(2f, 8f)
                curveTo(2f, 6.9f, 2.9f, 6f, 4f, 6f)
                close()
                moveTo(6f, 10f)
                lineTo(9.5f, 12.5f)
                lineTo(6f, 15f)
                moveTo(12f, 15f)
                lineTo(17f, 15f)
            }
        }
    }

    val KeyLock: ImageVector by lazy {
        strokeIcon("KeyLock") {
            strokePath {
                moveTo(7.5f, 15f)
                curveTo(5.01f, 15f, 3f, 12.99f, 3f, 10.5f)
                curveTo(3f, 8.01f, 5.01f, 6f, 7.5f, 6f)
                curveTo(9.99f, 6f, 12f, 8.01f, 12f, 10.5f)
                curveTo(12f, 12.99f, 9.99f, 15f, 7.5f, 15f)
                close()
                moveTo(12f, 10.5f)
                lineTo(21f, 10.5f)
                lineTo(21f, 14f)
                moveTo(17.5f, 10.5f)
                lineTo(17.5f, 13.5f)
            }
        }
    }

    val EyeOpen: ImageVector by lazy {
        strokeIcon("EyeOpen") {
            strokePath {
                moveTo(2f, 12f)
                curveTo(4.5f, 7.5f, 8f, 6f, 12f, 6f)
                curveTo(16f, 6f, 19.5f, 7.5f, 22f, 12f)
                curveTo(19.5f, 16.5f, 16f, 18f, 12f, 18f)
                curveTo(8f, 18f, 4.5f, 16.5f, 2f, 12f)
                close()
                moveTo(12f, 9.5f)
                curveTo(13.38f, 9.5f, 14.5f, 10.62f, 14.5f, 12f)
                curveTo(14.5f, 13.38f, 13.38f, 14.5f, 12f, 14.5f)
                curveTo(10.62f, 14.5f, 9.5f, 13.38f, 9.5f, 12f)
                curveTo(9.5f, 10.62f, 10.62f, 9.5f, 12f, 9.5f)
                close()
            }
        }
    }

    val EyeClosed: ImageVector by lazy {
        strokeIcon("EyeClosed") {
            strokePath {
                moveTo(3f, 3f)
                lineTo(21f, 21f)
                moveTo(9.5f, 6.4f)
                curveTo(10.3f, 6.1f, 11.1f, 6f, 12f, 6f)
                curveTo(16f, 6f, 19.5f, 7.5f, 22f, 12f)
                curveTo(21.1f, 13.6f, 20f, 14.9f, 18.8f, 15.8f)
                moveTo(6.2f, 8.2f)
                curveTo(4.6f, 9.2f, 3.2f, 10.5f, 2f, 12f)
                curveTo(4.5f, 16.5f, 8f, 18f, 12f, 18f)
                curveTo(13.3f, 18f, 14.6f, 17.8f, 15.8f, 17.3f)
            }
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            strokePath {
                moveTo(4f, 12.5f)
                lineTo(9.5f, 18f)
                lineTo(20f, 6f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        strokeIcon("ChevronUp") {
            strokePath {
                moveTo(6f, 15f)
                lineTo(12f, 9f)
                lineTo(18f, 15f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown") {
            strokePath {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val MergeVideo: ImageVector by lazy {
        strokeIcon("MergeVideo") {
            strokePath {
                moveTo(4f, 7f)
                lineTo(9f, 12f)
                lineTo(4f, 17f)
                moveTo(10f, 12f)
                lineTo(20f, 12f)
                moveTo(16f, 8f)
                lineTo(20f, 12f)
                lineTo(16f, 16f)
            }
        }
    }

    val SendForward: ImageVector by lazy {
        strokeIcon("SendForward") {
            strokePath {
                moveTo(5f, 12f)
                lineTo(19f, 12f)
                moveTo(13f, 6f)
                lineTo(19f, 12f)
                lineTo(13f, 18f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            strokePath {
                moveTo(4f, 7f)
                lineTo(20f, 7f)
                moveTo(9f, 7f)
                lineTo(9f, 4f)
                lineTo(15f, 4f)
                lineTo(15f, 7f)
                moveTo(6f, 7f)
                lineTo(7f, 20f)
                lineTo(17f, 20f)
                lineTo(18f, 7f)
            }
        }
    }

    val Subtitles: ImageVector by lazy {
        strokeIcon("Subtitles") {
            strokePath {
                moveTo(4f, 5f)
                lineTo(20f, 5f)
                curveTo(21.1f, 5f, 22f, 5.9f, 22f, 7f)
                lineTo(22f, 17f)
                curveTo(22f, 18.1f, 21.1f, 19f, 20f, 19f)
                lineTo(4f, 19f)
                curveTo(2.9f, 19f, 2f, 18.1f, 2f, 17f)
                lineTo(2f, 7f)
                curveTo(2f, 5.9f, 2.9f, 5f, 4f, 5f)
                close()
                moveTo(6f, 12f)
                lineTo(12f, 12f)
                moveTo(15f, 12f)
                lineTo(18f, 12f)
                moveTo(6f, 16f)
                lineTo(9f, 16f)
                moveTo(12f, 16f)
                lineTo(18f, 16f)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.circlePath(
    cx: Float,
    cy: Float,
    r: Float
) {
    moveTo(cx + r, cy)
    curveTo(cx + r, cy + r * 0.55f, cx + r * 0.55f, cy + r, cx, cy + r)
    curveTo(cx - r * 0.55f, cy + r, cx - r, cy + r * 0.55f, cx - r, cy)
    curveTo(cx - r, cy - r * 0.55f, cx - r * 0.55f, cy - r, cx, cy - r)
    curveTo(cx + r * 0.55f, cy - r, cx + r, cy - r * 0.55f, cx + r, cy)
    close()
}
