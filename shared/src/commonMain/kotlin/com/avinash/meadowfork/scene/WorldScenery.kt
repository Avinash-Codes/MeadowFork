package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Climate
import com.avinash.meadowfork.ecology.Habitat
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class BiomeLook(
    val lush: Int,
    val dry: Int,
    val woodFloor: Int,
    val woodBare: Int,
    val rock: Int,
    val bed: Int,
    val border: Int,
    val tuft: Int,
    val skyTop: Int,
    val skyHorizon: Int,
)

object WorldScenery {
    const val BORDER = 2
    private const val BASE = -1.6f
    private val snow = opaque(0xEEF2F4)
    private val trunk = opaque(0x7A5235)
    private val soil = opaque(0x8A6243)
    private val deepSoil = opaque(0x6A4A33)

    private val savanna = BiomeLook(
        lush = opaque(0x9DBE4C),
        dry = opaque(0xD8BE78),
        woodFloor = opaque(0x86A64A),
        woodBare = opaque(0xC2A56C),
        rock = opaque(0xB59A7A),
        bed = opaque(0x9C7F5A),
        border = opaque(0xCDB276),
        tuft = opaque(0x7FA23A),
        skyTop = opaque(0x86BFE6),
        skyHorizon = opaque(0xF7E3B5),
    )

    private val temperate = BiomeLook(
        lush = opaque(0x67BC45),
        dry = opaque(0xB89A6B),
        woodFloor = opaque(0x4E9440),
        woodBare = opaque(0x8F8358),
        rock = opaque(0x9AA1A7),
        bed = opaque(0x7C7460),
        border = opaque(0x7DB24F),
        tuft = opaque(0x4FA236),
        skyTop = opaque(0x8FCBE8),
        skyHorizon = opaque(0xF3ECD6),
    )

    val water: Mesh = MeshBuilder().apply {
        val center = Vec3(0f, 0.03f, 0f)
        val sides = 12
        for (index in 0 until sides) {
            val a = 2f * PI.toFloat() * index / sides
            val b = 2f * PI.toFloat() * (index + 1) / sides
            fun ring(angle: Float, radius: Float) = center + Vec3(cos(angle) * radius, 0f, sin(angle) * radius)
            triangle(center, ring(b, 0.82f), ring(a, 0.82f), opaque(0x4FA8D8))
            quad(ring(a, 0.82f), ring(b, 0.82f), ring(b, 1f), ring(a, 1f), opaque(0x9FD6EC))
        }
    }.build()

    fun look(environmentId: String): BiomeLook = if (environmentId == SpeciesCatalog.SAVANNA) savanna else temperate

    fun snowAmount(world: World): Float {
        if (world.environment.growthMinTempC == null) return 0f
        return ((30 - world.meanTemperature) / 50f).coerceIn(0f, 0.75f)
    }

    fun toScene(milli: Int, map: WorldMap): Float = milli / 1000f - map.size / 2f

    fun height(map: WorldMap, x: Float, z: Float): Float {
        val half = map.size / 2f
        val mx = ((x + half) * 1000f).toInt().coerceIn(0, map.extent)
        val mz = ((z + half) * 1000f).toInt().coerceIn(0, map.extent)
        return map.heightAt(mx, mz) / 1000f
    }

    fun buildGround(world: World): Pair<StaticGeometry, StaticGeometry> {
        val map = world.map
        val look = look(world.environment.id)
        val snowAmount = snowAmount(world)
        val half = map.size / 2f
        val tiles = MeshBuilder()
        val tufts = MeshBuilder()
        val row = map.size + 1
        for (cell in 0 until map.cells) {
            val cx = cell % map.size
            val cz = cell / map.size
            fun corner(dx: Int, dz: Int) =
                Vec3(cx + dx - half, map.heights[(cz + dz) * row + cx + dx] / 1000f, cz + dz - half)
            val grassRatio = ratio(world.grass[cell], world.grassCapacity(cell))
            var color = when (map.habitat[cell]) {
                Habitat.Water -> look.bed
                Habitat.Bare -> look.rock
                Habitat.Grassland -> mix(look.dry, look.lush, grassRatio)
                Habitat.Woodland -> mix(
                    look.woodBare,
                    look.woodFloor,
                    ratio(world.browse[cell], world.browseCapacity(cell)),
                )
            }
            if ((cx + cz) % 2 == 0) color = mix(color, opaque(0x000000), 0.035f)
            if (snowAmount > 0f && map.habitat[cell] != Habitat.Water) color = mix(color, snow, snowAmount)
            tiles.quad(corner(0, 0), corner(0, 1), corner(1, 1), corner(1, 0), color)
            if (map.habitat[cell] == Habitat.Grassland && grassRatio > 0.5f && snowAmount < 0.4f) {
                val random = Random(cell * 7 + 3)
                repeat(if (grassRatio > 0.8f) 2 else 1) {
                    val x = cx - half + 0.15f + random.nextFloat() * 0.7f
                    val z = cz - half + 0.15f + random.nextFloat() * 0.7f
                    val base = Vec3(x, height(map, x, z), z)
                    tufts.frustum(
                        base,
                        0.07f,
                        0f,
                        0.15f + random.nextFloat() * 0.1f,
                        3,
                        look.tuft,
                        turn = random.nextFloat() * 3f,
                    )
                }
            }
        }
        return bakeStatic(tiles.build()) to bakeStatic(tufts.build())
    }

    fun buildFrame(world: World): StaticGeometry {
        val map = world.map
        val look = look(world.environment.id)
        val half = map.size / 2
        val outer = half + BORDER
        val builder = MeshBuilder()
        fun corner(x: Int, z: Int) = Vec3(x.toFloat(), height(map, x.toFloat(), z.toFloat()), z.toFloat())
        for (z in -outer until outer) {
            for (x in -outer until outer) {
                if (x >= -half && x < half && z >= -half && z < half) continue
                val color = if ((x + z) % 2 == 0) look.border else mix(look.border, opaque(0x000000), 0.05f)
                builder.quad(corner(x, z), corner(x, z + 1), corner(x + 1, z + 1), corner(x + 1, z), color)
            }
        }
        val inside = Vec3(0f, BASE, 0f)
        val edges = listOf(
            (-outer to outer) to (outer to outer),
            (outer to outer) to (outer to -outer),
            (outer to -outer) to (-outer to -outer),
            (-outer to -outer) to (-outer to outer),
        )
        for ((start, end) in edges) {
            val steps = outer * 2
            for (step in 0 until steps) {
                fun at(index: Int): Vec3 {
                    val x = start.first + (end.first - start.first) * index / steps
                    val z = start.second + (end.second - start.second) * index / steps
                    return corner(x, z)
                }
                val topA = at(step)
                val topB = at(step + 1)
                val lipA = Vec3(topA.x, topA.y - 0.2f, topA.z)
                val lipB = Vec3(topB.x, topB.y - 0.2f, topB.z)
                val midA = Vec3(topA.x, -0.9f, topA.z)
                val midB = Vec3(topB.x, -0.9f, topB.z)
                builder.quad(topA, topB, lipB, lipA, mix(look.border, opaque(0x000000), 0.25f), inside)
                builder.quad(lipA, lipB, midB, midA, soil, inside)
                builder.quad(midA, midB, Vec3(topB.x, BASE, topB.z), Vec3(topA.x, BASE, topA.z), deepSoil, inside)
            }
        }
        return bakeStatic(builder.build())
    }

    fun buildProps(world: World): StaticGeometry {
        val map = world.map
        val savannaBiome = world.environment.id == SpeciesCatalog.SAVANNA
        val season = Climate.season(world, world.day)
        val half = map.size / 2f
        val builder = MeshBuilder()
        val seed = world.seed.toInt() * 31 + 7
        for (cell in 0 until map.cells) {
            val random = Random(cell * 131 + seed)
            val x = cell % map.size - half + 0.2f + random.nextFloat() * 0.6f
            val z = cell / map.size - half + 0.2f + random.nextFloat() * 0.6f
            val base = Vec3(x, height(map, x, z), z)
            val chance = random.nextFloat()
            val size = 0.75f + random.nextFloat() * 0.45f
            when (map.habitat[cell]) {
                Habitat.Woodland -> when {
                    savannaBiome && chance < 0.7f -> acacia(builder, base, size, random, season)
                    savannaBiome -> shrub(builder, base, size * 0.5f, random, opaque(0x7C8F3C))
                    chance < 0.3f -> SceneryFactory.pine(builder, base, size * 0.9f)
                    chance < 0.58f -> broadleaf(builder, base, size * 0.9f, random, season)
                    chance < 0.7f -> shrub(builder, base, size * 0.45f, random, opaque(0x4F9B3F))
                }
                Habitat.Grassland -> when {
                    chance < 0.03f -> shrub(
                        builder,
                        base,
                        size * 0.4f,
                        random,
                        opaque(if (savannaBiome) 0x8A9440 else 0x4F9B3F),
                    )
                    chance < 0.045f -> rock(builder, base, size * 0.35f, random, look(world.environment.id).rock)
                    savannaBiome && chance < 0.055f -> builder.frustum(base, 0.2f, 0.06f, 0.55f, 5, opaque(0xB07A4E))
                }
                Habitat.Bare -> rock(builder, base, size * 0.5f, random, look(world.environment.id).rock)
                Habitat.Water -> Unit
            }
        }
        val ring = Random(seed + 99)
        val outer = half + BORDER
        repeat(22) {
            val along = (ring.nextFloat() * 2f - 1f) * (outer - 0.5f)
            val out = half + 0.5f + ring.nextFloat() * (BORDER - 0.9f)
            val (x, z) = when (ring.nextInt(4)) {
                0 -> along to -out
                1 -> along to out
                2 -> -out to along
                else -> out to along
            }
            val base = Vec3(x, height(map, x, z), z)
            val size = 0.8f + ring.nextFloat() * 0.5f
            when {
                ring.nextFloat() < 0.3f -> rock(builder, base, size * 0.4f, ring, look(world.environment.id).rock)
                savannaBiome -> acacia(builder, base, size, ring, season)
                ring.nextBoolean() -> SceneryFactory.pine(builder, base, size)
                else -> broadleaf(builder, base, size, ring, season)
            }
        }
        for (body in map.waterBodies) {
            repeat(5) { index ->
                val angle = index * 1.26f + body.radius * 0.001f
                val reach = body.radius / 1000f + 0.25f
                val x = toScene(body.x, map) + cos(angle) * reach
                val z = toScene(body.z, map) + sin(angle) * reach
                builder.frustum(Vec3(x, height(map, x, z), z), 0.04f, 0f, 0.5f, 3, opaque(0x6E8F3A))
            }
        }
        return bakeStatic(builder.build())
    }

    private fun acacia(builder: MeshBuilder, base: Vec3, size: Float, random: Random, season: Int) {
        val foliage = opaque(if (season % 2 == 0) 0x6F9D3A else 0x8E9A47)
        val top = base + Vec3(0.12f, 0.95f, 0.05f) * size
        builder.limb(base, top, 0.09f * size, 0.06f * size, trunk)
        builder.limb(top, top + Vec3(-0.4f, 0.3f, 0.12f) * size, 0.045f * size, 0.03f * size, trunk, sides = 4)
        builder.limb(top, top + Vec3(0.35f, 0.28f, -0.18f) * size, 0.045f * size, 0.03f * size, trunk, sides = 4)
        builder.blob(
            top + Vec3(0f, 0.42f, 0f) * size,
            Vec3(0.95f, 0.2f, 0.85f) * size,
            foliage,
            random,
            rings = 2,
            sides = 7,
        )
        builder.blob(
            top + Vec3(0.4f, 0.3f, 0.25f) * size,
            Vec3(0.5f, 0.15f, 0.5f) * size,
            foliage,
            random,
            rings = 2,
            sides = 6,
        )
    }

    private fun broadleaf(builder: MeshBuilder, base: Vec3, size: Float, random: Random, season: Int) {
        val foliage = when (season) {
            0 -> opaque(0x8CCB5E)
            1 -> opaque(0x5DA540)
            2 -> opaque(0xD98A32)
            else -> null
        }
        if (foliage != null) {
            SceneryFactory.oak(builder, base, size, random, foliage)
            return
        }
        val top = base + Vec3(0f, 1.1f * size, 0f)
        builder.limb(base, top, 0.14f * size, 0.07f * size, trunk)
        builder.limb(top, top + Vec3(-0.4f, 0.45f, 0.1f) * size, 0.05f * size, 0.02f * size, trunk, sides = 4)
        builder.limb(top, top + Vec3(0.35f, 0.5f, -0.2f) * size, 0.05f * size, 0.02f * size, trunk, sides = 4)
        builder.limb(top, top + Vec3(0.05f, 0.6f, 0.3f) * size, 0.045f * size, 0.02f * size, trunk, sides = 4)
    }

    private fun shrub(builder: MeshBuilder, base: Vec3, size: Float, random: Random, color: Int) {
        builder.blob(
            base + Vec3(0f, size * 0.6f, 0f),
            Vec3(size, size * 0.75f, size),
            color,
            random,
            rings = 2,
            sides = 6,
        )
    }

    private fun rock(builder: MeshBuilder, base: Vec3, size: Float, random: Random, color: Int) {
        builder.blob(
            base + Vec3(0f, size * 0.35f, 0f),
            Vec3(size, size * 0.7f, size * 0.85f),
            color,
            random,
            rings = 2,
            sides = 5,
        )
    }

    private fun ratio(value: Int, capacity: Int): Float =
        if (capacity <= 0) 0f else (value.toFloat() / capacity).coerceIn(0f, 1f)

    fun mix(from: Int, to: Int, amount: Float): Int {
        fun channel(shift: Int) =
            (((from shr shift) and 255) * (1f - amount) + ((to shr shift) and 255) * amount).toInt()
        return opaque((channel(16) shl 16) or (channel(8) shl 8) or channel(0))
    }
}
