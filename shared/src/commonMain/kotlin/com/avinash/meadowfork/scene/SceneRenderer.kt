package com.avinash.meadowfork.scene

import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.max
import kotlin.math.sqrt

expect fun DrawScope.drawTriangles(positions: FloatArray, colors: IntArray)

class Matrix34 {
    val m = FloatArray(12)

    init {
        setIdentity()
    }

    fun setIdentity() {
        m.fill(0f)
        m[0] = 1f
        m[5] = 1f
        m[10] = 1f
    }

    fun setPlacement(x: Float, y: Float, z: Float, yaw: Float, roll: Float, scale: Float) {
        val cy = kotlin.math.cos(yaw)
        val sy = kotlin.math.sin(yaw)
        val cr = kotlin.math.cos(roll)
        val sr = kotlin.math.sin(roll)
        m[0] = cy * cr * scale
        m[1] = -cy * sr * scale
        m[2] = sy * scale
        m[3] = x
        m[4] = sr * scale
        m[5] = cr * scale
        m[6] = 0f
        m[7] = y
        m[8] = -sy * cr * scale
        m[9] = sy * sr * scale
        m[10] = cy * scale
        m[11] = z
    }

    fun setPitchAbout(pivotY: Float, pivotZ: Float, angle: Float) {
        val c = kotlin.math.cos(angle)
        val s = kotlin.math.sin(angle)
        setIdentity()
        m[5] = c
        m[6] = -s
        m[7] = pivotY - c * pivotY + s * pivotZ
        m[9] = s
        m[10] = c
        m[11] = pivotZ - s * pivotY - c * pivotZ
    }

    fun setProduct(left: Matrix34, right: Matrix34) {
        val a = left.m
        val b = right.m
        for (row in 0 until 3) {
            val r = row * 4
            for (column in 0 until 4) {
                m[r + column] = a[r] * b[column] + a[r + 1] * b[4 + column] + a[r + 2] * b[8 + column] +
                    if (column == 3) a[r + 3] else 0f
            }
        }
    }
}

class StaticGeometry(val positions: FloatArray, val litColors: IntArray)

object Lighting {
    private val sun = normalize(Vec3(-0.45f, 0.85f, 0.32f))
    private const val AMBIENT = 0.5f
    private const val DIFFUSE = 0.48f
    private const val SKY = 0.12f
    val skyTop = opaque(0x8FCBE8)
    val skyHorizon = opaque(0xF3ECD6)

    fun shade(base: Int, nx: Float, ny: Float, nz: Float): Int {
        val light = AMBIENT + DIFFUSE * max(0f, nx * sun.x + ny * sun.y + nz * sun.z) + SKY * (ny * 0.5f + 0.5f)
        val alpha = base ushr 24
        val red = channel(base shr 16, light * 1.03f)
        val green = channel(base shr 8, light)
        val blue = channel(base, light * 0.95f)
        return (alpha shl 24) or (red shl 16) or (green shl 8) or blue
    }

    fun shadeTriangle(base: Int, positions: FloatArray, offset: Int): Int {
        val ux = positions[offset + 3] - positions[offset]
        val uy = positions[offset + 4] - positions[offset + 1]
        val uz = positions[offset + 5] - positions[offset + 2]
        val vx = positions[offset + 6] - positions[offset]
        val vy = positions[offset + 7] - positions[offset + 1]
        val vz = positions[offset + 8] - positions[offset + 2]
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val length = sqrt(nx * nx + ny * ny + nz * nz)
        return if (length == 0f) base else shade(base, nx / length, ny / length, nz / length)
    }

    fun fog(color: Int, depth: Float, fogColor: Int, start: Float, end: Float): Int {
        val amount = ((depth - start) / (end - start)).coerceIn(0f, MAX_FOG)
        if (amount <= 0f) return color
        fun mix(shift: Int) =
            (((color shr shift) and 255) * (1f - amount) + ((fogColor shr shift) and 255) * amount).toInt()
        return (color and (0xFF shl 24)) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private fun channel(value: Int, light: Float) = ((value and 255) * light).toInt().coerceIn(0, 255)

    private const val MAX_FOG = 0.55f
}

class TriangleLayer {
    private var capacity = 0
    private var screen = FloatArray(0)
    private var depths = FloatArray(0)
    private var colors = IntArray(0)
    private var keys = LongArray(0)
    private var outPositions = FloatArray(0)
    private var outColors = IntArray(0)
    private var lastEmitted = 0
    var count = 0
        private set

    fun clear() {
        count = 0
    }

    fun add(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, depth: Float, color: Int) {
        if (count == capacity) grow()
        val offset = count * 6
        screen[offset] = x0
        screen[offset + 1] = y0
        screen[offset + 2] = x1
        screen[offset + 3] = y1
        screen[offset + 4] = x2
        screen[offset + 5] = y2
        depths[count] = depth
        colors[count] = color
        count++
    }

    fun draw(scope: DrawScope) {
        if (count == 0 && lastEmitted == 0) return
        for (index in 0 until count) {
            keys[index] = (depths[index].toRawBits().toLong() shl 32) or index.toLong()
        }
        keys.sort(0, count)
        var triangle = 0
        for (rank in count - 1 downTo 0) {
            val index = (keys[rank] and 0xFFFFFFFFL).toInt()
            screen.copyInto(outPositions, triangle * 6, index * 6, index * 6 + 6)
            val color = colors[index]
            outColors[triangle * 3] = color
            outColors[triangle * 3 + 1] = color
            outColors[triangle * 3 + 2] = color
            triangle++
        }
        if (lastEmitted > count) {
            outPositions.fill(0f, count * 6, lastEmitted * 6)
            outColors.fill(0, count * 3, lastEmitted * 3)
        }
        lastEmitted = count
        scope.drawTriangles(outPositions, outColors)
    }

    private fun grow() {
        val next = maxOf(1024, capacity * 2)
        screen = screen.copyOf(next * 6)
        depths = depths.copyOf(next)
        colors = colors.copyOf(next)
        keys = LongArray(next)
        outPositions = FloatArray(next * 6)
        outColors = IntArray(next * 3)
        lastEmitted = 0
        capacity = next
    }
}

class SceneRenderer {
    val ground = TriangleLayer()
    val shadows = TriangleLayer()
    val objects = TriangleLayer()
    private lateinit var frame: CameraFrame
    private val world = FloatArray(9)
    private var fogColor = Lighting.skyHorizon
    private var fogNear = 22f
    private var fogFar = 60f

    fun begin(cameraFrame: CameraFrame, fog: Int = Lighting.skyHorizon, fogStart: Float = 22f, fogEnd: Float = 60f) {
        frame = cameraFrame
        fogColor = fog
        fogNear = fogStart
        fogFar = fogEnd
        ground.clear()
        shadows.clear()
        objects.clear()
    }

    fun submitStatic(geometry: StaticGeometry, layer: TriangleLayer) {
        val positions = geometry.positions
        for (triangle in 0 until geometry.litColors.size) {
            emit(layer, positions, triangle * 9, geometry.litColors[triangle], cull = true, fog = true)
        }
    }

    fun submitMesh(mesh: Mesh, transform: Matrix34, layer: TriangleLayer, alpha: Float = 1f, lit: Boolean = true) {
        val m = transform.m
        val source = mesh.positions
        val alphaBits = (alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24
        for (triangle in 0 until mesh.triangleCount) {
            val offset = triangle * 9
            for (vertex in 0 until 3) {
                val x = source[offset + vertex * 3]
                val y = source[offset + vertex * 3 + 1]
                val z = source[offset + vertex * 3 + 2]
                world[vertex * 3] = m[0] * x + m[1] * y + m[2] * z + m[3]
                world[vertex * 3 + 1] = m[4] * x + m[5] * y + m[6] * z + m[7]
                world[vertex * 3 + 2] = m[8] * x + m[9] * y + m[10] * z + m[11]
            }
            val base = mesh.colors[triangle]
            val shaded = if (lit) Lighting.shadeTriangle(base, world, 0) else base
            val color = if (alpha >= 1f) shaded else (shaded and 0xFFFFFF) or alphaBits
            emit(layer, world, 0, color, cull = lit, fog = lit)
        }
    }

    fun project(x: Float, y: Float, z: Float, out: FloatArray): Boolean {
        val depth = frame.depth(x, y, z)
        if (depth < NEAR) return false
        out[0] = frame.screenX(x, y, z, depth)
        out[1] = frame.screenY(x, y, z, depth)
        out[2] = depth
        return true
    }

    private fun emit(layer: TriangleLayer, p: FloatArray, o: Int, color: Int, cull: Boolean, fog: Boolean) {
        val d0 = frame.depth(p[o], p[o + 1], p[o + 2])
        val d1 = frame.depth(p[o + 3], p[o + 4], p[o + 5])
        val d2 = frame.depth(p[o + 6], p[o + 7], p[o + 8])
        if (d0 < NEAR || d1 < NEAR || d2 < NEAR) return
        val x0 = frame.screenX(p[o], p[o + 1], p[o + 2], d0)
        val y0 = frame.screenY(p[o], p[o + 1], p[o + 2], d0)
        val x1 = frame.screenX(p[o + 3], p[o + 4], p[o + 5], d1)
        val y1 = frame.screenY(p[o + 3], p[o + 4], p[o + 5], d1)
        val x2 = frame.screenX(p[o + 6], p[o + 7], p[o + 8], d2)
        val y2 = frame.screenY(p[o + 6], p[o + 7], p[o + 8], d2)
        if (cull && (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0) >= 0f) return
        val depth = (d0 + d1 + d2) / 3f
        layer.add(
            x0,
            y0,
            x1,
            y1,
            x2,
            y2,
            depth,
            if (fog) Lighting.fog(color, depth, fogColor, fogNear, fogFar) else color,
        )
    }

    private companion object {
        const val NEAR = 0.5f
    }
}

fun bakeStatic(mesh: Mesh): StaticGeometry =
    StaticGeometry(
        mesh.positions,
        IntArray(mesh.triangleCount) { Lighting.shadeTriangle(mesh.colors[it], mesh.positions, it * 9) },
    )
