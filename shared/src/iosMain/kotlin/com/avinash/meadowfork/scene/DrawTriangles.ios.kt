package com.avinash.meadowfork.scene

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.VertexMode

private val trianglePaint = Paint().apply { color = 0xFFFFFFFF.toInt() }

actual fun DrawScope.drawTriangles(positions: FloatArray, colors: IntArray, indices: ShortArray?) {
    drawContext.canvas.skiaCanvas.drawVertices(
        vertexMode = VertexMode.TRIANGLES,
        positions = positions,
        colors = colors,
        texCoords = null,
        indices = indices,
        blendMode = BlendMode.MODULATE,
        paint = trianglePaint,
    )
}
