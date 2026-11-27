package com.avinash.meadowfork.scene

import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.max
import kotlin.math.sqrt

expect fun DrawScope.drawTriangles(positions: FloatArray, colors: IntArray, indices: ShortArray? = null)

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

    fun setStretchAbout(pivotY: Float, stretch: Float) {
        setIdentity()
        m[5] = stretch
        m[7] = pivotY - stretch * pivotY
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

class StaticGeometry(val positions: FloatArray, val colors: IntArray) {
    internal val shared by lazy { SharedVertices(positions) }
}

class Surface(val positions: FloatArray, val colors: IntArray, val indices: ShortArray) {
    val vertexCount: Int get() = positions.size / 3
}

class Light(sun: Vec3, private val sunColor: Vec3, private val skyColor: Vec3, private val groundColor: Vec3) {
    val direction = normalize(sun)

    fun shade(base: Int, nx: Float, ny: Float, nz: Float): Int {
        val diffuse = max(0f, nx * direction.x + ny * direction.y + nz * direction.z)
        val up = ny * 0.5f + 0.5f
        val red = groundColor.x + (skyColor.x - groundColor.x) * up + sunColor.x * diffuse
        val green = groundColor.y + (skyColor.y - groundColor.y) * up + sunColor.y * diffuse
        val blue = groundColor.z + (skyColor.z - groundColor.z) * up + sunColor.z * diffuse
        return (base and ALPHA) or (channel(base shr 16, red) shl 16) or (channel(base shr 8, green) shl 8) or
            channel(base, blue)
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

    private fun channel(value: Int, light: Float) = ((value and 255) * light).toInt().coerceIn(0, 255)

    companion object {
        private const val ALPHA = -0x1000000
        val Meadow = Light(
            Vec3(-0.45f, 0.85f, 0.32f),
            sunColor = Vec3(0.49f, 0.48f, 0.46f),
            skyColor = Vec3(0.64f, 0.62f, 0.59f),
            groundColor = Vec3(0.52f, 0.5f, 0.48f),
        )
        val Savanna = Light(
            Vec3(-0.6f, 0.68f, 0.42f),
            sunColor = Vec3(0.62f, 0.54f, 0.4f),
            skyColor = Vec3(0.53f, 0.55f, 0.6f),
            groundColor = Vec3(0.42f, 0.35f, 0.28f),
        )
        val Forest = Light(
            Vec3(-0.5f, 0.76f, 0.4f),
            sunColor = Vec3(0.5f, 0.5f, 0.46f),
            skyColor = Vec3(0.56f, 0.61f, 0.67f),
            groundColor = Vec3(0.36f, 0.39f, 0.35f),
        )
    }
}

object Lighting {
    val skyTop = opaque(0x8FCBE8)
    val skyHorizon = opaque(0xF3ECD6)

    fun fog(color: Int, depth: Float, fogColor: Int, start: Float, end: Float): Int {
        val amount = ((depth - start) / (end - start)).coerceIn(0f, MAX_FOG)
        if (amount <= 0f) return color
        fun mix(shift: Int) =
            (((color shr shift) and 255) * (1f - amount) + ((fogColor shr shift) and 255) * amount).toInt()
        return (color and (0xFF shl 24)) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private const val MAX_FOG = 0.5f
}

class TriangleLayer(private val sorted: Boolean = true) {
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

    fun add(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, depth: Float, c0: Int, c1: Int, c2: Int) {
        if (count == capacity) grow()
        val offset = count * 6
        screen[offset] = x0
        screen[offset + 1] = y0
        screen[offset + 2] = x1
        screen[offset + 3] = y1
        screen[offset + 4] = x2
        screen[offset + 5] = y2
        depths[count] = depth
        colors[count * 3] = c0
        colors[count * 3 + 1] = c1
        colors[count * 3 + 2] = c2
        count++
    }

    fun draw(scope: DrawScope) {
        if (count == 0 && lastEmitted == 0) return
        for (index in 0 until count) {
            keys[index] = if (sorted) (depths[index].toRawBits().toLong() shl 32) or index.toLong() else index.toLong()
        }
        if (sorted) keys.sort(0, count)
        var triangle = 0
        for (rank in if (sorted) count - 1 downTo 0 else 0 until count) {
            val index = (keys[rank] and 0xFFFFFFFFL).toInt()
            screen.copyInto(outPositions, triangle * 6, index * 6, index * 6 + 6)
            colors.copyInto(outColors, triangle * 3, index * 3, index * 3 + 3)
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
        colors = colors.copyOf(next * 3)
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
    val details = TriangleLayer(sorted = false)
    val objects = TriangleLayer()
    val overlay = TriangleLayer()
    var light = Light.Meadow
    var surface: Surface? = null
    private lateinit var frame: CameraFrame
    private var worldX = FloatArray(0)
    private var worldY = FloatArray(0)
    private var worldZ = FloatArray(0)
    private var depths = FloatArray(0)
    private var screenX = FloatArray(0)
    private var screenY = FloatArray(0)
    private var fogColor = Lighting.skyHorizon
    private var fogNear = 22f
    private var fogFar = 60f
    private var surfaceScreen = FloatArray(0)
    private var surfaceColors = IntArray(0)
    private var surfaceDepths = FloatArray(0)
    private var surfaceKeys = LongArray(0)
    private var surfaceIndices = ShortArray(0)

    fun begin(cameraFrame: CameraFrame, fog: Int = Lighting.skyHorizon, fogStart: Float = 22f, fogEnd: Float = 60f) {
        frame = cameraFrame
        fogColor = fog
        fogNear = fogStart
        fogFar = fogEnd
        surface = null
        ground.clear()
        shadows.clear()
        details.clear()
        objects.clear()
        overlay.clear()
    }

    fun drawAll(scope: DrawScope) {
        drawSurface(scope)
        ground.draw(scope)
        shadows.draw(scope)
        details.draw(scope)
        objects.draw(scope)
        overlay.draw(scope)
    }

    fun submitStatic(geometry: StaticGeometry, layer: TriangleLayer, cull: Boolean = true) {
        val shared = geometry.shared
        val source = shared.vertices
        reserve(shared.count)
        for (vertex in 0 until shared.count) {
            place(vertex, source[vertex * 3], source[vertex * 3 + 1], source[vertex * 3 + 2])
        }
        val corners = shared.corners
        val colors = geometry.colors
        for (triangle in 0 until corners.size / 3) {
            val c = triangle * 3
            val a = corners[c]
            val b = corners[c + 1]
            val d = corners[c + 2]
            if (!visible(a, b, d, cull)) continue
            addFogged(layer, a, b, d, colors[c], colors[c + 1], colors[c + 2])
        }
    }

    fun submitMesh(mesh: Mesh, transform: Matrix34, layer: TriangleLayer, alpha: Float = 1f, lit: Boolean = true) {
        val m = transform.m
        val shared = mesh.shared
        val source = shared.vertices
        reserve(shared.count)
        for (vertex in 0 until shared.count) {
            val x = source[vertex * 3]
            val y = source[vertex * 3 + 1]
            val z = source[vertex * 3 + 2]
            place(
                vertex,
                m[0] * x + m[1] * y + m[2] * z + m[3],
                m[4] * x + m[5] * y + m[6] * z + m[7],
                m[8] * x + m[9] * y + m[10] * z + m[11],
            )
        }
        val corners = shared.corners
        val colors = mesh.colors
        val fade = alpha.coerceIn(0f, 1f)
        for (triangle in 0 until corners.size / 3) {
            val c = triangle * 3
            val a = corners[c]
            val b = corners[c + 1]
            val d = corners[c + 2]
            if (!visible(a, b, d, lit)) continue
            if (lit) {
                val shaded = faded(shadeFace(colors[c], a, b, d), fade)
                addFogged(layer, a, b, d, shaded, shaded, shaded)
            } else {
                layer.add(
                    screenX[a], screenY[a], screenX[b], screenY[b], screenX[d], screenY[d],
                    (depths[a] + depths[b] + depths[d]) / 3f,
                    faded(colors[c], fade),
                    faded(colors[c + 1], fade),
                    faded(colors[c + 2], fade),
                )
            }
        }
    }

    private fun reserve(count: Int) {
        if (worldX.size >= count) return
        val size = maxOf(count, worldX.size * 2, 256)
        worldX = FloatArray(size)
        worldY = FloatArray(size)
        worldZ = FloatArray(size)
        depths = FloatArray(size)
        screenX = FloatArray(size)
        screenY = FloatArray(size)
    }

    private fun place(vertex: Int, x: Float, y: Float, z: Float) {
        worldX[vertex] = x
        worldY[vertex] = y
        worldZ[vertex] = z
        val depth = frame.depth(x, y, z)
        depths[vertex] = depth
        if (depth >= NEAR) {
            screenX[vertex] = frame.screenX(x, y, z, depth)
            screenY[vertex] = frame.screenY(x, y, z, depth)
        }
    }

    private fun visible(a: Int, b: Int, c: Int, cull: Boolean): Boolean {
        if (depths[a] < NEAR || depths[b] < NEAR || depths[c] < NEAR) return false
        if (!cull) return true
        val cross = (screenX[b] - screenX[a]) * (screenY[c] - screenY[a]) -
            (screenX[c] - screenX[a]) * (screenY[b] - screenY[a])
        return cross < 0f
    }

    private fun shadeFace(base: Int, a: Int, b: Int, c: Int): Int {
        val ux = worldX[b] - worldX[a]
        val uy = worldY[b] - worldY[a]
        val uz = worldZ[b] - worldZ[a]
        val vx = worldX[c] - worldX[a]
        val vy = worldY[c] - worldY[a]
        val vz = worldZ[c] - worldZ[a]
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val length = sqrt(nx * nx + ny * ny + nz * nz)
        return if (length == 0f) base else light.shade(base, nx / length, ny / length, nz / length)
    }

    private fun addFogged(layer: TriangleLayer, a: Int, b: Int, c: Int, colorA: Int, colorB: Int, colorC: Int) {
        layer.add(
            screenX[a], screenY[a], screenX[b], screenY[b], screenX[c], screenY[c],
            (depths[a] + depths[b] + depths[c]) / 3f,
            Lighting.fog(colorA, depths[a], fogColor, fogNear, fogFar),
            Lighting.fog(colorB, depths[b], fogColor, fogNear, fogFar),
            Lighting.fog(colorC, depths[c], fogColor, fogNear, fogFar),
        )
    }

    fun project(x: Float, y: Float, z: Float, out: FloatArray): Boolean {
        val depth = frame.depth(x, y, z)
        if (depth < NEAR) return false
        out[0] = frame.screenX(x, y, z, depth)
        out[1] = frame.screenY(x, y, z, depth)
        out[2] = depth
        return true
    }

    private fun drawSurface(scope: DrawScope) {
        val mesh = surface ?: return
        val vertices = mesh.vertexCount
        val triangles = mesh.indices.size / 3
        if (surfaceColors.size != vertices) {
            surfaceScreen = FloatArray(vertices * 2)
            surfaceColors = IntArray(vertices)
            surfaceDepths = FloatArray(vertices)
        }
        if (surfaceIndices.size != mesh.indices.size) {
            surfaceIndices = ShortArray(mesh.indices.size)
            surfaceKeys = LongArray(triangles)
        }
        val p = mesh.positions
        for (vertex in 0 until vertices) {
            val x = p[vertex * 3]
            val y = p[vertex * 3 + 1]
            val z = p[vertex * 3 + 2]
            val depth = frame.depth(x, y, z)
            surfaceDepths[vertex] = depth
            if (depth >= NEAR) {
                surfaceScreen[vertex * 2] = frame.screenX(x, y, z, depth)
                surfaceScreen[vertex * 2 + 1] = frame.screenY(x, y, z, depth)
            }
            surfaceColors[vertex] = Lighting.fog(mesh.colors[vertex], depth, fogColor, fogNear, fogFar)
        }
        val indices = mesh.indices
        var visible = 0
        for (triangle in 0 until triangles) {
            val d0 = surfaceDepths[indices[triangle * 3].toInt()]
            val d1 = surfaceDepths[indices[triangle * 3 + 1].toInt()]
            val d2 = surfaceDepths[indices[triangle * 3 + 2].toInt()]
            if (d0 < NEAR || d1 < NEAR || d2 < NEAR) continue
            surfaceKeys[visible++] = ((d0 + d1 + d2).toRawBits().toLong() shl 32) or triangle.toLong()
        }
        surfaceKeys.sort(0, visible)
        var out = 0
        for (rank in visible - 1 downTo 0) {
            val triangle = (surfaceKeys[rank] and 0xFFFFFFFFL).toInt()
            indices.copyInto(surfaceIndices, out, triangle * 3, triangle * 3 + 3)
            out += 3
        }
        surfaceIndices.fill(0, out)
        scope.drawTriangles(surfaceScreen, surfaceColors, surfaceIndices)
    }

    private fun faded(color: Int, fade: Float): Int =
        if (fade >= 1f) color else (color and 0xFFFFFF) or (((color ushr 24) * fade).toInt() shl 24)

    companion object {
        internal const val NEAR = 0.5f
    }
}

fun bakeStatic(mesh: Mesh, light: Light = Light.Meadow): StaticGeometry =
    StaticGeometry(
        mesh.positions,
        IntArray(mesh.colors.size) { light.shadeTriangle(mesh.colors[it], mesh.positions, it / 3 * 9) },
    )

fun bakeFlat(mesh: Mesh): StaticGeometry = StaticGeometry(mesh.positions, mesh.colors)
