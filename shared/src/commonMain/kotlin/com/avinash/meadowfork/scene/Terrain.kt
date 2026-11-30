package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Habitat
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class WorldTerrain(private val map: WorldMap) {
    private val half = map.size / 2f
    val extent = half + WorldScenery.BORDER
    private val columns = (extent * 2 / STEP).toInt() + 1
    private val vertexCount = columns * columns
    private val positions = FloatArray(vertexCount * 3)
    private val normals = FloatArray(vertexCount * 3)
    private val sampleU = FloatArray(vertexCount)
    private val sampleV = FloatArray(vertexCount)
    private val variation = FloatArray(vertexCount)
    private val speckle = FloatArray(vertexCount)
    private val outside = FloatArray(vertexCount)
    private val cellColors = IntArray(map.cells)
    private val colors = IntArray(vertexCount)
    val surface: Surface

    init {
        for (row in 0 until columns) {
            for (column in 0 until columns) {
                val vertex = row * columns + column
                val x = -extent + column * STEP
                val z = -extent + row * STEP
                positions[vertex * 3] = x
                positions[vertex * 3 + 1] = WorldScenery.height(map, x, z)
                positions[vertex * 3 + 2] = z
                val warpX = x + 0.45f * sin(0.9f * z + 1.3f) + 0.2f * sin(2.3f * z + 0.5f)
                val warpZ = z + 0.45f * cos(0.8f * x - 0.7f) + 0.2f * cos(2.1f * x - 1.4f)
                sampleU[vertex] = (warpX + half - 0.5f).coerceIn(0f, map.size - 1f)
                sampleV[vertex] = (warpZ + half - 0.5f).coerceIn(0f, map.size - 1f)
                variation[vertex] = valueNoise(x * 0.32f, z * 0.32f)
                speckle[vertex] = hash(column * 92821 + row * 68917) * 0.08f - 0.04f
                outside[vertex] = ((max(abs(x), abs(z)) - half + 0.3f) / 1.6f).coerceIn(0f, 1f)
            }
        }
        for (row in 0 until columns) {
            for (column in 0 until columns) {
                val vertex = row * columns + column
                fun heightAt(c: Int, r: Int) =
                    positions[(r.coerceIn(0, columns - 1) * columns + c.coerceIn(0, columns - 1)) * 3 + 1]
                val dx = heightAt(column + 1, row) - heightAt(column - 1, row)
                val dz = heightAt(column, row + 1) - heightAt(column, row - 1)
                val nx = -dx
                val ny = 2f * STEP
                val nz = -dz
                val length = sqrt(nx * nx + ny * ny + nz * nz)
                normals[vertex * 3] = nx / length
                normals[vertex * 3 + 1] = ny / length
                normals[vertex * 3 + 2] = nz / length
            }
        }
        val indices = ShortArray((columns - 1) * (columns - 1) * 6)
        var index = 0
        for (row in 0 until columns - 1) {
            for (column in 0 until columns - 1) {
                val a = (row * columns + column).toShort()
                val b = (row * columns + column + 1).toShort()
                val c = ((row + 1) * columns + column + 1).toShort()
                val d = ((row + 1) * columns + column).toShort()
                val order = if ((row + column) % 2 == 0) {
                    shortArrayOf(a, d, c, a, c, b)
                } else {
                    shortArrayOf(a, d, b, b, d, c)
                }
                order.copyInto(indices, index)
                index += 6
            }
        }
        surface = Surface(positions, colors, indices)
    }

    fun recolor(world: World) {
        val look = WorldScenery.look(world.environment.id)
        val snow = WorldScenery.snowAmount(world)
        for (cell in 0 until map.cells) cellColors[cell] = cellColor(world, cell, look)
        val size = map.size
        for (vertex in 0 until vertexCount) {
            val u = sampleU[vertex]
            val v = sampleV[vertex]
            val cx = u.toInt().coerceAtMost(size - 2)
            val cz = v.toInt().coerceAtMost(size - 2)
            val fx = u - cx
            val fz = v - cz
            val top = WorldScenery.mix(cellColors[cz * size + cx], cellColors[cz * size + cx + 1], fx)
            val bottom = WorldScenery.mix(cellColors[(cz + 1) * size + cx], cellColors[(cz + 1) * size + cx + 1], fx)
            var color = WorldScenery.mix(top, bottom, fz)
            val patch = (variation[vertex] - 0.45f).coerceAtLeast(0f) * 0.9f
            if (patch > 0f) color = WorldScenery.mix(color, look.patch, patch)
            if (outside[vertex] > 0f) color = WorldScenery.mix(color, look.border, outside[vertex])
            if (snow > 0f) color = WorldScenery.mix(color, look.snow, snow * (0.75f + variation[vertex] * 0.25f))
            color = brighten(color, speckle[vertex] + (variation[vertex] - 0.5f) * 0.06f)
            colors[vertex] = look.light.shade(
                color,
                normals[vertex * 3],
                normals[vertex * 3 + 1],
                normals[vertex * 3 + 2],
            )
        }
    }

    private fun cellColor(world: World, cell: Int, look: BiomeLook): Int = when (map.habitat[cell]) {
        Habitat.Water -> look.bed
        Habitat.Bare -> look.bare
        Habitat.Grassland -> {
            val ratio = WorldScenery.ratio(world.grass[cell], world.grassCapacity(cell))
            WorldScenery.mix(look.dry, look.lush, sqrt(ratio))
        }
        Habitat.Woodland -> WorldScenery.mix(
            look.woodBare,
            look.woodFloor,
            WorldScenery.ratio(world.browse[cell], world.browseCapacity(cell)),
        )
    }

    private fun brighten(color: Int, amount: Float): Int {
        fun channel(shift: Int) = (((color shr shift) and 255) * (1f + amount)).toInt().coerceIn(0, 255)
        return (color and -0x1000000) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    companion object {
        const val STEP = 0.5f

        fun hash(value: Int): Float {
            var h = value * -0x61c88647
            h = h xor (h ushr 15)
            h *= 0x2c1b3c6d
            h = h xor (h ushr 12)
            return (h and 0xFFFF) / 65535f
        }

        fun valueNoise(x: Float, z: Float): Float {
            val ix = floor(x).toInt()
            val iz = floor(z).toInt()
            val fx = x - ix
            val fz = z - iz
            val sx = fx * fx * (3f - 2f * fx)
            val sz = fz * fz * (3f - 2f * fz)
            fun corner(cx: Int, cz: Int) = hash(cx * 7919 + cz * 104729)
            val top = corner(ix, iz) + (corner(ix + 1, iz) - corner(ix, iz)) * sx
            val bottom = corner(ix, iz + 1) + (corner(ix + 1, iz + 1) - corner(ix, iz + 1)) * sx
            return top + (bottom - top) * sz
        }
    }
}
