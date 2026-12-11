package com.edro08.vistra.ui.viewer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom thin-stroke (1.7dp) geometric vector icons for the Viewer floating control bar.
 */
internal object ViewerIcons {

    private const val STROKE = 1.7f
    private val StrokeBrush = SolidColor(Color.White)

    private fun buildStrokeIcon(
        name: String,
        strokeWidth: Float = STROKE,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 22.dp,
        defaultHeight = 22.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = STROKE,
        pathBuilder: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = StrokeBrush,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = pathBuilder,
        )
    }

    val BackArrow: ImageVector by lazy {
        buildStrokeIcon("ViewerBackArrow") {
            strokePath(strokeWidth = 1.8f) {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(11f, 18f)
                lineTo(5f, 12f)
                lineTo(11f, 6f)
            }
        }
    }

    val PrevChevron: ImageVector by lazy {
        buildStrokeIcon("ViewerPrevChevron") {
            strokePath(strokeWidth = 1.9f) {
                moveTo(14.5f, 17f)
                lineTo(9.5f, 12f)
                lineTo(14.5f, 7f)
            }
        }
    }

    val NextChevron: ImageVector by lazy {
        buildStrokeIcon("ViewerNextChevron") {
            strokePath(strokeWidth = 1.9f) {
                moveTo(9.5f, 17f)
                lineTo(14.5f, 12f)
                lineTo(9.5f, 7f)
            }
        }
    }

    val ModePager: ImageVector by lazy {
        buildStrokeIcon("ViewerModePager") {
            // Single outlined page frame with subtle side carousel hints
            strokePath {
                roundedRect(6.5f, 4f, 17.5f, 20f, 1.8f)
            }
            strokePath {
                moveTo(3f, 7f)
                lineTo(3f, 17f)
                moveTo(21f, 7f)
                lineTo(21f, 17f)
            }
        }
    }

    val ModeCascade: ImageVector by lazy {
        buildStrokeIcon("ViewerModeCascade") {
            // Two stacked horizontal outlined frames
            strokePath {
                roundedRect(4.5f, 3.5f, 19.5f, 10.2f, 1.5f)
            }
            strokePath {
                roundedRect(4.5f, 13.8f, 19.5f, 20.5f, 1.5f)
            }
        }
    }

    val ModeDoublePage: ImageVector by lazy {
        buildStrokeIcon("ViewerModeDoublePage") {
            // Clean outlined open book
            strokePath {
                moveTo(2f, 5.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 4.5f, 3f)
                horizontalLineTo(9f)
                arcTo(3f, 3f, 0f, false, true, 12f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 10f, 18f)
                horizontalLineTo(4.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 2f, 15.5f)
                close()
            }
            strokePath {
                moveTo(22f, 5.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 19.5f, 3f)
                horizontalLineTo(15f)
                arcTo(3f, 3f, 0f, false, false, 12f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 14f, 18f)
                horizontalLineTo(19.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 22f, 15.5f)
                close()
            }
        }
    }

    val RtlSwap: ImageVector by lazy {
        buildStrokeIcon("ViewerRtlSwap") {
            // Minimalist opposing half-headed arrows
            strokePath {
                moveTo(4f, 9f)
                horizontalLineTo(18.5f)
                lineTo(15f, 5.5f)
            }
            strokePath {
                moveTo(20f, 15f)
                horizontalLineTo(5.5f)
                lineTo(9f, 18.5f)
            }
        }
    }

    val InfoBox: ImageVector by lazy {
        buildStrokeIcon("ViewerInfoBox") {
            // Rounded square frame with 'i'
            strokePath {
                roundedRect(4f, 4f, 20f, 20f, 3f)
            }
            strokePath {
                moveTo(12f, 16f)
                verticalLineTo(11.5f)
            }
            strokePath(strokeWidth = 2.0f) {
                moveTo(12f, 8.2f)
                lineTo(12.01f, 8.2f)
            }
        }
    }

    val ShareNodes: ImageVector by lazy {
        buildStrokeIcon("ViewerShareNodes") {
            // 3 hollow circles + connecting strokes
            strokePath {
                circle(18f, 5.5f, 2.2f)
                circle(6f, 12f, 2.2f)
                circle(18f, 18.5f, 2.2f)
            }
            strokePath {
                moveTo(8f, 10.9f)
                lineTo(16f, 6.6f)
                moveTo(8f, 13.1f)
                lineTo(16f, 17.4f)
            }
        }
    }

    private fun PathBuilder.roundedRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        r: Float,
    ) {
        moveTo(left + r, top)
        horizontalLineTo(right - r)
        arcTo(r, r, 0f, false, true, right, top + r)
        verticalLineTo(bottom - r)
        arcTo(r, r, 0f, false, true, right - r, bottom)
        horizontalLineTo(left + r)
        arcTo(r, r, 0f, false, true, left, bottom - r)
        verticalLineTo(top + r)
        arcTo(r, r, 0f, false, true, left + r, top)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, true, false, cx - r, cy)
        arcTo(r, r, 0f, true, false, cx + r, cy)
        close()
    }
}
