package com.avinash.meadowfork.ecology

import com.avinash.meadowfork.ecology.Eco.CELL
import com.avinash.meadowfork.simulation.KeyedRandom
import kotlin.math.sqrt

enum class Habitat { Grassland, Woodland, Water, Bare }

class WaterBody(
    val x: Int,
    val z: Int,
    val radius: Int,
    val capacityMillilitres: Int,
    val inflowMillilitres: Int,
    val catchmentMillilitresPerMm: Int,
)

class WorldMap(
    val size: Int,
    val habitat: List<Habitat>,
    val grassCapacity: IntArray,
    val browseCapacity: IntArray,
    val heights: IntArray,
    val waterBodies: List<WaterBody>,
) {
    val cells: Int get() = size * size
    val extent: Int get() = size * CELL

    fun cellIndex(x: Int, z: Int): Int =
        (z / CELL).coerceIn(0, size - 1) * size + (x / CELL).coerceIn(0, size - 1)

    fun centerX(cell: Int): Int = cell % size * CELL + CELL / 2

    fun centerZ(cell: Int): Int = cell / size * CELL + CELL / 2

    fun heightAt(x: Int, z: Int): Int {
        val cx = (x / CELL).coerceIn(0, size - 1)
        val cz = (z / CELL).coerceIn(0, size - 1)
        val fx = (x - cx * CELL).coerceIn(0, CELL)
        val fz = (z - cz * CELL).coerceIn(0, CELL)
        val row = size + 1
        val top = heights[cz * row + cx] + (heights[cz * row + cx + 1] - heights[cz * row + cx]) * fx / CELL
        val bottom = heights[(cz + 1) * row + cx] +
            (heights[(cz + 1) * row + cx + 1] - heights[(cz + 1) * row + cx]) * fx / CELL
        return top + (bottom - top) * fz / CELL
    }
}

internal object Draw {
    const val MAP_WOOD = 10
    const val MAP_FERTILITY = 11
    const val MAP_HEIGHT = 12
    const val WATER_POSITION = 13
    const val FOUNDER_POSITION = 14
    const val FOUNDER_AGE = 15
    const val FOUNDER_BIRTH = 16
    const val RAIN = 17
    const val RAIN_AMOUNT = 18
    const val WANDER = 19
    const val NOTICE = 20
    const val STRIKE = 21
    const val BREED = 22
    const val LITTER = 23
    const val LIFESPAN = 24
    const val BIRTH_POSITION = 25
    const val IDLE = 26
    const val GROUP_ANCHOR = 27
}

internal fun distance(ax: Int, az: Int, bx: Int, bz: Int): Int {
    val dx = (ax - bx).toLong()
    val dz = (az - bz).toLong()
    return sqrt((dx * dx + dz * dz).toDouble()).toInt()
}

object WorldGenerator {
    const val SIZE = 24
    private const val LATTICE = 4 * CELL

    fun generate(environment: Environment, seed: Long): WorldMap {
        val cells = SIZE * SIZE
        fun centerX(cell: Int) = cell % SIZE * CELL + CELL / 2
        fun centerZ(cell: Int) = cell / SIZE * CELL + CELL / 2
        val wood = IntArray(cells) { noise(seed, Draw.MAP_WOOD, centerX(it), centerZ(it)) }
        val fertility = IntArray(cells) { noise(seed, Draw.MAP_FERTILITY, centerX(it), centerZ(it)) }
        val woodThreshold = percentile(wood, 100 - environment.woodlandPercent)
        val bareThreshold = percentile(fertility, environment.barePercent)
        val bodies = placeWater(environment, seed)
        val habitat = List(cells) { cell ->
            when {
                bodies.any { distance(centerX(cell), centerZ(cell), it.x, it.z) < it.radius } -> Habitat.Water
                fertility[cell] < bareThreshold -> Habitat.Bare
                wood[cell] >= woodThreshold -> Habitat.Woodland
                else -> Habitat.Grassland
            }
        }
        fun capacity(cell: Int, baseKg: Int, grassland: Int, woodland: Int, bare: Int): Int {
            val share = when (habitat[cell]) {
                Habitat.Grassland -> grassland
                Habitat.Woodland -> woodland
                Habitat.Bare -> bare
                Habitat.Water -> 0
            }
            return (baseKg * 1000L * (700 + fertility[cell] * 600 / 1000) / 1000 * share / 100).toInt()
        }
        val row = SIZE + 1
        val heights = IntArray(row * row) { vertex ->
            val x = vertex % row * CELL
            val z = vertex / row * CELL
            var height = (noise(seed, Draw.MAP_HEIGHT, x, z) - 500) * 360 / 1000
            for (body in bodies) {
                val reach = body.radius + 2 * CELL
                val d = distance(x, z, body.x, body.z)
                if (d < reach) height -= (reach - d) * 160 / reach
            }
            height
        }
        return WorldMap(
            size = SIZE,
            habitat = habitat,
            grassCapacity = IntArray(cells) { capacity(it, environment.grassCapacityKg, 100, 35, 8) },
            browseCapacity = IntArray(cells) { capacity(it, environment.browseCapacityKg, 12, 100, 5) },
            heights = heights,
            waterBodies = bodies,
        )
    }

    private fun noise(seed: Long, purpose: Int, x: Int, z: Int): Int {
        val lx = x / LATTICE
        val lz = z / LATTICE
        val fx = x % LATTICE
        val fz = z % LATTICE
        fun corner(cx: Int, cz: Int) = KeyedRandom.roll(seed, 0, purpose, cx, cz, 1001)
        val top = corner(lx, lz) + (corner(lx + 1, lz) - corner(lx, lz)) * fx / LATTICE
        val bottom = corner(lx, lz + 1) + (corner(lx + 1, lz + 1) - corner(lx, lz + 1)) * fx / LATTICE
        return top + (bottom - top) * fz / LATTICE
    }

    private fun percentile(values: IntArray, percent: Int): Int {
        val sorted = values.sortedArray()
        return sorted[(sorted.size * percent / 100).coerceIn(0, sorted.size - 1)]
    }

    private fun placeWater(environment: Environment, seed: Long): List<WaterBody> {
        val bodies = ArrayList<WaterBody>()
        environment.waterBodies.forEachIndexed { index, spec ->
            val margin = spec.radius + 2 * CELL
            val span = SIZE * CELL - 2 * margin
            var x = 0
            var z = 0
            for (attempt in 0 until 40) {
                x = margin + KeyedRandom.roll(seed, index, Draw.WATER_POSITION, attempt, 0, span)
                z = margin + KeyedRandom.roll(seed, index, Draw.WATER_POSITION, attempt, 1, span)
                if (bodies.all { distance(x, z, it.x, it.z) >= it.radius + spec.radius + 6 * CELL }) break
            }
            bodies += WaterBody(
                x = x,
                z = z,
                radius = spec.radius,
                capacityMillilitres = spec.capacityLitres * 1000,
                inflowMillilitres = spec.inflowLitresPerDay * 1000,
                catchmentMillilitresPerMm = spec.catchmentLitresPerMm * 1000,
            )
        }
        return bodies
    }
}
