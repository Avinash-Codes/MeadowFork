package com.avinash.meadowfork.scene

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)

    operator fun times(scale: Float) = Vec3(x * scale, y * scale, z * scale)

    infix fun dot(other: Vec3) = x * other.x + y * other.y + z * other.z

    infix fun cross(other: Vec3) = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x,
    )
}

class Mesh(val positions: FloatArray, val colors: IntArray) {
    val triangleCount: Int get() = positions.size / 9
    internal val shared by lazy { SharedVertices(positions) }
}

internal class SharedVertices(positions: FloatArray) {
    private data class Corner(val x: Int, val y: Int, val z: Int)

    val vertices: FloatArray
    val corners: IntArray
    val count: Int get() = vertices.size / 3

    init {
        val lookup = HashMap<Corner, Int>()
        val unique = ArrayList<Float>()
        corners = IntArray(positions.size / 3) { corner ->
            val x = positions[corner * 3]
            val y = positions[corner * 3 + 1]
            val z = positions[corner * 3 + 2]
            lookup.getOrPut(Corner(x.toRawBits(), y.toRawBits(), z.toRawBits())) {
                unique += x
                unique += y
                unique += z
                unique.size / 3 - 1
            }
        }
        vertices = unique.toFloatArray()
    }
}

class MeshBuilder {
    private val positions = ArrayList<Float>()
    private val colors = ArrayList<Int>()

    fun triangle(a: Vec3, b: Vec3, c: Vec3, color: Int, inside: Vec3? = null) =
        triangle(a, b, c, color, color, color, inside)

    fun triangle(a: Vec3, b: Vec3, c: Vec3, colorA: Int, colorB: Int, colorC: Int, inside: Vec3? = null) {
        val outward = inside == null || ((b - a) cross (c - a)) dot (a - inside) >= 0f
        if (outward) {
            vertex(a, colorA)
            vertex(b, colorB)
            vertex(c, colorC)
        } else {
            vertex(a, colorA)
            vertex(c, colorC)
            vertex(b, colorB)
        }
    }

    private fun vertex(point: Vec3, color: Int) {
        positions += point.x
        positions += point.y
        positions += point.z
        colors += color
    }

    fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, color: Int, inside: Vec3? = null) {
        triangle(a, b, c, color, inside)
        triangle(a, c, d, color, inside)
    }

    fun box(min: Vec3, max: Vec3, color: Int, topColor: Int = color) {
        val inside = (min + max) * 0.5f
        fun corner(x: Boolean, y: Boolean, z: Boolean) =
            Vec3(if (x) max.x else min.x, if (y) max.y else min.y, if (z) max.z else min.z)
        quad(
            corner(false, true, false),
            corner(false, true, true),
            corner(true, true, true),
            corner(true, true, false),
            topColor,
            inside,
        )
        quad(
            corner(false, false, false),
            corner(true, false, false),
            corner(true, false, true),
            corner(false, false, true),
            color,
            inside,
        )
        quad(
            corner(false, false, true),
            corner(true, false, true),
            corner(true, true, true),
            corner(false, true, true),
            color,
            inside,
        )
        quad(
            corner(true, false, false),
            corner(false, false, false),
            corner(false, true, false),
            corner(true, true, false),
            color,
            inside,
        )
        quad(
            corner(true, false, true),
            corner(true, false, false),
            corner(true, true, false),
            corner(true, true, true),
            color,
            inside,
        )
        quad(
            corner(false, false, false),
            corner(false, false, true),
            corner(false, true, true),
            corner(false, true, false),
            color,
            inside,
        )
    }

    fun frustum(
        base: Vec3,
        bottomRadius: Float,
        topRadius: Float,
        height: Float,
        sides: Int,
        color: Int,
        topColor: Int = color,
        turn: Float = 0f,
    ) {
        val inside = base + Vec3(0f, height * 0.5f, 0f)
        val top = base + Vec3(0f, height, 0f)
        fun ring(center: Vec3, radius: Float, index: Int): Vec3 {
            val angle = turn + 2f * PI.toFloat() * index / sides
            return center + Vec3(cos(angle) * radius, 0f, sin(angle) * radius)
        }
        for (index in 0 until sides) {
            val b0 = ring(base, bottomRadius, index)
            val b1 = ring(base, bottomRadius, index + 1)
            if (topRadius <= 0f) {
                triangle(b0, b1, top, color, inside)
            } else {
                val t0 = ring(top, topRadius, index)
                val t1 = ring(top, topRadius, index + 1)
                quad(b0, b1, t1, t0, color, inside)
                triangle(top, t0, t1, topColor, inside)
            }
        }
    }

    fun blob(center: Vec3, radii: Vec3, color: Int, random: Random? = null, rings: Int = 3, sides: Int = 6) {
        fun jitter() = if (random == null) 1f else 0.86f + random.nextFloat() * 0.28f
        val grid = (1..rings).map { ring ->
            val polar = PI.toFloat() * ring / (rings + 1)
            (0 until sides).map { side ->
                val azimuth = 2f * PI.toFloat() * (side + if (ring % 2 == 0) 0.5f else 0f) / sides
                val scale = jitter()
                center + Vec3(
                    sin(polar) * cos(azimuth) * radii.x * scale,
                    cos(polar) * radii.y * scale,
                    sin(polar) * sin(azimuth) * radii.z * scale,
                )
            }
        }
        val north = center + Vec3(0f, radii.y, 0f)
        val south = center - Vec3(0f, radii.y * 0.9f, 0f)
        for (side in 0 until sides) {
            val next = (side + 1) % sides
            triangle(north, grid.first()[side], grid.first()[next], color, center)
            triangle(south, grid.last()[next], grid.last()[side], color, center)
            for (ring in 0 until rings - 1) {
                quad(grid[ring][side], grid[ring + 1][side], grid[ring + 1][next], grid[ring][next], color, center)
            }
        }
    }

    fun limb(
        from: Vec3,
        to: Vec3,
        fromRadius: Float,
        toRadius: Float,
        color: Int,
        sides: Int = 5,
        caps: Boolean = true,
    ) {
        val axis = normalize(to - from)
        val helper = if (abs(axis.y) < 0.9f) Vec3(0f, 1f, 0f) else Vec3(1f, 0f, 0f)
        val u = normalize(axis cross helper)
        val v = axis cross u
        val inside = (from + to) * 0.5f
        fun ring(center: Vec3, radius: Float, index: Int): Vec3 {
            val angle = 2f * PI.toFloat() * index / sides
            return center + u * (cos(angle) * radius) + v * (sin(angle) * radius)
        }
        for (index in 0 until sides) {
            val a0 = ring(from, fromRadius, index)
            val a1 = ring(from, fromRadius, index + 1)
            val b0 = ring(to, toRadius, index)
            val b1 = ring(to, toRadius, index + 1)
            quad(a0, a1, b1, b0, color, inside)
            if (caps) {
                triangle(to, b0, b1, color, inside)
                triangle(from, a1, a0, color, inside)
            }
        }
    }

    fun barrel(
        center: Vec3,
        radiusX: Float,
        radiusY: Float,
        halfLength: Float,
        bands: Int,
        sides: Int = 6,
        colorOf: (Int) -> Int,
    ) {
        fun point(band: Int, side: Int): Vec3 {
            val along = 2f * band / bands - 1f
            val swell = sqrt(max(0.08f, 1f - along * along * 0.7f))
            val angle = 2f * PI.toFloat() * side / sides
            return center + Vec3(cos(angle) * radiusX * swell, sin(angle) * radiusY * swell, along * halfLength)
        }
        val front = center + Vec3(0f, 0f, halfLength)
        val back = center - Vec3(0f, 0f, halfLength)
        for (side in 0 until sides) {
            for (band in 0 until bands) {
                quad(
                    point(band, side),
                    point(band, side + 1),
                    point(band + 1, side + 1),
                    point(band + 1, side),
                    colorOf(band),
                    center,
                )
            }
            triangle(back, point(0, side + 1), point(0, side), colorOf(0), center)
            triangle(front, point(bands, side), point(bands, side + 1), colorOf(bands - 1), center)
        }
    }

    fun build() = Mesh(positions.toFloatArray(), colors.toIntArray())
}

fun opaque(rgb: Int): Int = (0xFF shl 24) or (rgb and 0xFFFFFF)
