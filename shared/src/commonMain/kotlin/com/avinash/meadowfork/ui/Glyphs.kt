package com.avinash.meadowfork.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class GlyphKind {
    Back, Play, Pause, Plus, Minus, Chart, Drop, Fork, More, Close, Leaf, Paw, Book, Save, Dice, Trash, Sun, Next,
    Down, Up, Locate, Frame,
}

@Composable
fun Glyph(kind: GlyphKind, tint: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = Stroke(width = s * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x0: Float, y0: Float, x1: Float, y1: Float) =
            drawLine(tint, Offset(x0 * s, y0 * s), Offset(x1 * s, y1 * s), stroke.width, StrokeCap.Round)
        fun dot(x: Float, y: Float, radius: Float) = drawCircle(tint, radius * s, Offset(x * s, y * s))
        when (kind) {
            GlyphKind.Back -> polyline(tint, stroke, s, 0.62f to 0.2f, 0.32f to 0.5f, 0.62f to 0.8f)
            GlyphKind.Next -> polyline(tint, stroke, s, 0.38f to 0.2f, 0.68f to 0.5f, 0.38f to 0.8f)
            GlyphKind.Down -> polyline(tint, stroke, s, 0.22f to 0.38f, 0.5f to 0.66f, 0.78f to 0.38f)
            GlyphKind.Up -> polyline(tint, stroke, s, 0.22f to 0.62f, 0.5f to 0.34f, 0.78f to 0.62f)
            GlyphKind.Locate -> {
                drawCircle(tint, 0.27f * s, Offset(0.5f * s, 0.5f * s), style = stroke)
                dot(0.5f, 0.5f, 0.08f)
                line(0.5f, 0.06f, 0.5f, 0.2f)
                line(0.5f, 0.8f, 0.5f, 0.94f)
                line(0.06f, 0.5f, 0.2f, 0.5f)
                line(0.8f, 0.5f, 0.94f, 0.5f)
            }
            GlyphKind.Frame -> {
                polyline(tint, stroke, s, 0.14f to 0.36f, 0.14f to 0.14f, 0.36f to 0.14f)
                polyline(tint, stroke, s, 0.64f to 0.14f, 0.86f to 0.14f, 0.86f to 0.36f)
                polyline(tint, stroke, s, 0.86f to 0.64f, 0.86f to 0.86f, 0.64f to 0.86f)
                polyline(tint, stroke, s, 0.36f to 0.86f, 0.14f to 0.86f, 0.14f to 0.64f)
                dot(0.5f, 0.5f, 0.1f)
            }
            GlyphKind.Play -> drawPath(
                Path().apply {
                    moveTo(0.28f * s, 0.16f * s)
                    lineTo(0.84f * s, 0.5f * s)
                    lineTo(0.28f * s, 0.84f * s)
                    close()
                },
                tint,
            )
            GlyphKind.Pause -> {
                drawRoundRect(tint, Offset(0.24f * s, 0.18f * s), Size(0.18f * s, 0.64f * s))
                drawRoundRect(tint, Offset(0.58f * s, 0.18f * s), Size(0.18f * s, 0.64f * s))
            }
            GlyphKind.Plus -> {
                line(0.5f, 0.18f, 0.5f, 0.82f)
                line(0.18f, 0.5f, 0.82f, 0.5f)
            }
            GlyphKind.Minus -> line(0.18f, 0.5f, 0.82f, 0.5f)
            GlyphKind.Close -> {
                line(0.22f, 0.22f, 0.78f, 0.78f)
                line(0.78f, 0.22f, 0.22f, 0.78f)
            }
            GlyphKind.Chart -> {
                line(0.22f, 0.82f, 0.22f, 0.55f)
                line(0.5f, 0.82f, 0.5f, 0.2f)
                line(0.78f, 0.82f, 0.78f, 0.4f)
            }
            GlyphKind.Drop -> drawPath(
                Path().apply {
                    moveTo(0.5f * s, 0.1f * s)
                    cubicTo(0.95f * s, 0.55f * s, 0.8f * s, 0.92f * s, 0.5f * s, 0.92f * s)
                    cubicTo(0.2f * s, 0.92f * s, 0.05f * s, 0.55f * s, 0.5f * s, 0.1f * s)
                    close()
                },
                tint,
            )
            GlyphKind.Fork -> {
                line(0.5f, 0.88f, 0.5f, 0.55f)
                line(0.5f, 0.55f, 0.24f, 0.3f)
                line(0.5f, 0.55f, 0.76f, 0.3f)
                dot(0.24f, 0.22f, 0.1f)
                dot(0.76f, 0.22f, 0.1f)
            }
            GlyphKind.More -> {
                dot(0.2f, 0.5f, 0.09f)
                dot(0.5f, 0.5f, 0.09f)
                dot(0.8f, 0.5f, 0.09f)
            }
            GlyphKind.Leaf -> {
                drawPath(
                    Path().apply {
                        moveTo(0.18f * s, 0.82f * s)
                        cubicTo(0.1f * s, 0.3f * s, 0.5f * s, 0.12f * s, 0.86f * s, 0.14f * s)
                        cubicTo(0.88f * s, 0.55f * s, 0.65f * s, 0.9f * s, 0.18f * s, 0.82f * s)
                        close()
                    },
                    tint,
                )
            }
            GlyphKind.Paw -> {
                dot(0.5f, 0.66f, 0.2f)
                dot(0.2f, 0.42f, 0.09f)
                dot(0.4f, 0.24f, 0.09f)
                dot(0.62f, 0.24f, 0.09f)
                dot(0.82f, 0.42f, 0.09f)
            }
            GlyphKind.Book -> {
                polyline(
                    tint,
                    stroke,
                    s,
                    0.5f to 0.26f,
                    0.16f to 0.18f,
                    0.16f to 0.74f,
                    0.5f to 0.82f,
                    0.84f to 0.74f,
                    0.84f to 0.18f,
                    0.5f to 0.26f,
                )
                line(0.5f, 0.26f, 0.5f, 0.82f)
            }
            GlyphKind.Save -> polyline(
                tint,
                stroke,
                s,
                0.26f to 0.14f,
                0.74f to 0.14f,
                0.74f to 0.86f,
                0.5f to 0.66f,
                0.26f to 0.86f,
                0.26f to 0.14f,
            )
            GlyphKind.Dice -> {
                polyline(
                    tint,
                    stroke,
                    s,
                    0.16f to 0.16f,
                    0.84f to 0.16f,
                    0.84f to 0.84f,
                    0.16f to 0.84f,
                    0.16f to 0.16f,
                )
                dot(0.34f, 0.34f, 0.07f)
                dot(0.66f, 0.66f, 0.07f)
                dot(0.5f, 0.5f, 0.07f)
            }
            GlyphKind.Trash -> {
                line(0.2f, 0.26f, 0.8f, 0.26f)
                polyline(tint, stroke, s, 0.28f to 0.26f, 0.34f to 0.86f, 0.66f to 0.86f, 0.72f to 0.26f)
                line(0.42f, 0.14f, 0.58f, 0.14f)
            }
            GlyphKind.Sun -> {
                dot(0.5f, 0.5f, 0.2f)
                for ((x, y) in listOf(0.5f to 0.1f, 0.5f to 0.9f, 0.1f to 0.5f, 0.9f to 0.5f)) dot(x, y, 0.05f)
                for ((x, y) in listOf(0.22f to 0.22f, 0.78f to 0.22f, 0.22f to 0.78f, 0.78f to 0.78f)) dot(x, y, 0.05f)
            }
        }
    }
}

private fun DrawScope.polyline(tint: Color, stroke: Stroke, s: Float, vararg points: Pair<Float, Float>) {
    val path = Path()
    points.forEachIndexed { index, (x, y) ->
        if (index == 0) path.moveTo(x * s, y * s) else path.lineTo(x * s, y * s)
    }
    drawPath(path, tint, style = stroke)
}
