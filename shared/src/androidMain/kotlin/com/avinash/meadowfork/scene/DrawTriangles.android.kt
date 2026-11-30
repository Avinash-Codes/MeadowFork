package com.avinash.meadowfork.scene

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas

private val trianglePaint = Paint()

actual fun DrawScope.drawTriangles(positions: FloatArray, colors: IntArray, indices: ShortArray?) {
    drawContext.canvas.nativeCanvas.drawVertices(
        Canvas.VertexMode.TRIANGLES,
        positions.size,
        positions,
        0,
        null,
        0,
        colors,
        0,
        indices,
        0,
        indices?.size ?: 0,
        trianglePaint,
    )
}
