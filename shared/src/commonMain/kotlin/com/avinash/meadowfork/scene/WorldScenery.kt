package com.avinash.meadowfork.scene

import com.avinash.meadowfork.ecology.Climate
import com.avinash.meadowfork.ecology.Habitat
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.ecology.WorldMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

class BiomeLook(
    val lush: Int,
    val dry: Int,
    val woodFloor: Int,
    val woodBare: Int,
    val bare: Int,
    val rock: Int,
    val bed: Int,
    val border: Int,
    val patch: Int,
    val tuft: Int,
    val tuftTip: Int,
    val foliage: Int,
    val foliageDry: Int,
    val skyTop: Int,
    val skyHorizon: Int,
    val light: Light,
    val snow: Int = opaque(0xEEF2F4),
)

class Props(val solid: StaticGeometry, val decals: StaticGeometry, val obstacles: FloatArray)

object WorldScenery {
    const val BORDER = 2
    private const val BASE = -1.9f
    private const val RELIEF = 1.7f
    private val trunk = opaque(0x6E4A30)
    private val bark = opaque(0x5A3D2A)
    private val soil = opaque(0x8A6243)
    private val deepSoil = opaque(0x5E422E)
    private const val SHADOW = 0x3A1E1408

    private val savanna = BiomeLook(
        lush = opaque(0xA9BD52),
        dry = opaque(0xDCC07E),
        woodFloor = opaque(0x93A651),
        woodBare = opaque(0xC4A46C),
        bare = opaque(0xD9BC8C),
        rock = opaque(0xA88C70),
        bed = opaque(0x8A6B4A),
        border = opaque(0xCFB27A),
        patch = opaque(0xD3AE72),
        tuft = opaque(0x8A9E3E),
        tuftTip = opaque(0xE0CB78),
        foliage = opaque(0x6F933A),
        foliageDry = opaque(0x99984C),
        skyTop = opaque(0x79B3DF),
        skyHorizon = opaque(0xF4DFB4),
        light = Light.Savanna,
    )

    private val temperate = BiomeLook(
        lush = opaque(0x6FB54B),
        dry = opaque(0xB3A26E),
        woodFloor = opaque(0x4E8A3F),
        woodBare = opaque(0x80784F),
        bare = opaque(0x9C9886),
        rock = opaque(0x98A0A6),
        bed = opaque(0x6E6650),
        border = opaque(0x6FA84E),
        patch = opaque(0x5C9C45),
        tuft = opaque(0x3F8A30),
        tuftTip = opaque(0xA6D26A),
        foliage = opaque(0x4F9A43),
        foliageDry = opaque(0xC98A36),
        skyTop = opaque(0x88C2E4),
        skyHorizon = opaque(0xE4ECE2),
        light = Light.Forest,
    )

    private val flowers = listOf(opaque(0xF27CA0), opaque(0xF6D04D), opaque(0xFFFFFF), opaque(0xB78AF0))

    fun look(environmentId: String): BiomeLook = if (environmentId == SpeciesCatalog.SAVANNA) savanna else temperate

    fun snowAmount(world: World): Float {
        if (world.environment.growthMinTempC == null) return 0f
        val mean = if (world.tick == 0) Climate.meanTemperature(world, 0) else world.meanTemperature
        return ((30 - mean) / 50f).coerceIn(0f, 0.75f)
    }

    fun toScene(milli: Int, map: WorldMap): Float = milli / 1000f - map.size / 2f

    fun height(map: WorldMap, x: Float, z: Float): Float {
        val half = map.size / 2f
        val mx = ((x + half) * 1000f).toInt().coerceIn(0, map.extent)
        val mz = ((z + half) * 1000f).toInt().coerceIn(0, map.extent)
        val detail = 0.045f * sin(1.7f * x + 0.6f) * cos(1.3f * z - 0.3f) + 0.025f * sin(2.9f * x - 2.1f * z + 1.1f)
        val beyond = max(abs(x), abs(z)) - half
        val rim = if (beyond > 0f) smooth(beyond / BORDER) * 0.5f else 0f
        return map.heightAt(mx, mz) / 1000f * RELIEF + detail + rim
    }

    fun buildSkirt(map: WorldMap, light: Light): StaticGeometry {
        val outer = (map.size / 2 + BORDER).toFloat()
        val builder = MeshBuilder()
        val inside = Vec3(0f, BASE, 0f)
        val corners = listOf(
            Vec3(-outer, 0f, outer),
            Vec3(outer, 0f, outer),
            Vec3(outer, 0f, -outer),
            Vec3(-outer, 0f, -outer),
        )
        for (side in 0 until 4) {
            val start = corners[side]
            val end = corners[(side + 1) % 4]
            val steps = (outer * 4).toInt()
            for (step in 0 until steps) {
                val a = start + (end - start) * (step.toFloat() / steps)
                val b = start + (end - start) * ((step + 1).toFloat() / steps)
                val topA = Vec3(a.x, height(map, a.x, a.z), a.z)
                val topB = Vec3(b.x, height(map, b.x, b.z), b.z)
                val midA = Vec3(a.x, topA.y - 0.55f, a.z)
                val midB = Vec3(b.x, topB.y - 0.55f, b.z)
                builder.quad(topA, topB, midB, midA, soil, inside)
                builder.quad(midA, midB, Vec3(b.x, BASE, b.z), Vec3(a.x, BASE, a.z), deepSoil, inside)
            }
        }
        return bakeStatic(builder.build(), light)
    }

    fun buildDetails(world: World): StaticGeometry {
        val map = world.map
        val look = look(world.environment.id)
        val half = map.size / 2f
        val builder = MeshBuilder()
        if (snowAmount(world) > 0.45f) return bakeStatic(builder.build(), look.light)
        val spring = world.environment.id != SpeciesCatalog.SAVANNA && Climate.season(world, world.day) == 0
        for (cell in 0 until map.cells) {
            val habitat = map.habitat[cell]
            val ratio = when (habitat) {
                Habitat.Grassland -> ratio(world.grass[cell], world.grassCapacity(cell))
                Habitat.Woodland -> ratio(world.grass[cell], world.grassCapacity(cell)) * 0.6f
                else -> 0f
            }
            val tufts = (ratio * 2.4f).toInt().coerceAtMost(2)
            if (tufts == 0) continue
            val random = Random(cell * 7 + 3)
            val cx = cell % map.size - half
            val cz = cell / map.size - half
            repeat(tufts) {
                val x = cx + random.nextFloat()
                val z = cz + random.nextFloat()
                val tall = 0.16f + ratio * 0.16f + random.nextFloat() * 0.08f
                tuft(builder, Vec3(x, height(map, x, z), z), tall, random, look)
            }
            if (spring && habitat == Habitat.Grassland && ratio > 0.6f && random.nextFloat() < 0.25f) {
                val x = cx + random.nextFloat()
                val z = cz + random.nextFloat()
                val bloom = flowers[random.nextInt(flowers.size)]
                builder.blob(
                    Vec3(x, height(map, x, z) + 0.1f, z),
                    Vec3(0.06f, 0.05f, 0.06f),
                    bloom,
                    rings = 1,
                    sides = 4,
                )
            }
        }
        return bakeStatic(builder.build(), look.light)
    }

    private fun tuft(builder: MeshBuilder, base: Vec3, tall: Float, random: Random, look: BiomeLook) {
        val turn = random.nextFloat() * 6.28f
        for (blade in 0 until 3) {
            val angle = turn + blade * 2.1f
            val lean = Vec3(cos(angle) * tall * 0.35f, tall, sin(angle) * tall * 0.35f)
            val side = Vec3(-sin(angle) * 0.035f, 0f, cos(angle) * 0.035f)
            builder.triangle(base - side, base + side, base + lean, look.tuft, look.tuft, look.tuftTip)
        }
    }

    fun buildProps(world: World): Props {
        val map = world.map
        val look = look(world.environment.id)
        val savannaBiome = world.environment.id == SpeciesCatalog.SAVANNA
        val season = Climate.season(world, world.day)
        val canopy = if (season % 2 == 0) look.foliage else look.foliageDry
        val half = map.size / 2f
        val solid = MeshBuilder()
        val decals = MeshBuilder()
        val sun = look.light.direction
        val obstacles = ArrayList<Float>()
        fun blocker(at: Vec3, radius: Float) {
            obstacles += at.x
            obstacles += at.z
            obstacles += radius
        }
        fun shadow(at: Vec3, radius: Float, lift: Float) {
            val dx = -sun.x / sun.y * lift * 0.55f
            val dz = -sun.z / sun.y * lift * 0.55f
            val center = Vec3(at.x + dx, height(map, at.x + dx, at.z + dz) + 0.03f, at.z + dz)
            decal(decals, center, radius, radius * 0.8f)
        }
        val seed = world.seed.toInt() * 31 + 7
        for (cell in 0 until map.cells) {
            val random = Random(cell * 131 + seed)
            val x = cell % map.size - half + 0.15f + random.nextFloat() * 0.7f
            val z = cell / map.size - half + 0.15f + random.nextFloat() * 0.7f
            val base = Vec3(x, height(map, x, z), z)
            val chance = random.nextFloat()
            val size = 0.85f + random.nextFloat() * 0.5f
            val conifers = WorldTerrain.valueNoise(x * 0.22f + 3f, z * 0.22f) > 0.5f
            when (map.habitat[cell]) {
                Habitat.Woodland -> when {
                    savannaBiome && chance < 0.3f -> {
                        acacia(solid, base, size * 1.15f, random, canopy)
                        shadow(base, size * 1.15f, size * 1.4f)
                        blocker(base, size * 0.14f)
                    }
                    savannaBiome && chance < 0.52f -> {
                        shrub(solid, base, size * 0.45f, random, opaque(0x7D8F3E))
                        shadow(base, size * 0.45f, 0.4f)
                        blocker(base, size * 0.45f)
                    }
                    savannaBiome -> Unit
                    chance < 0.38f -> {
                        if (conifers) {
                            conifer(solid, base, size, random)
                        } else {
                            broadleaf(solid, base, size, random, season)
                        }
                        shadow(base, size * 0.75f, size * 1.6f)
                        blocker(base, size * 0.13f)
                    }
                    chance < 0.56f -> {
                        shrub(solid, base, size * 0.38f, random, opaque(0x3F8A3A))
                        shadow(base, size * 0.38f, 0.35f)
                        blocker(base, size * 0.38f)
                    }
                    chance < 0.62f -> log(solid, base, size, random)
                    chance < 0.66f -> {
                        rock(solid, base, size * 0.32f, random, look.rock)
                        blocker(base, size * 0.32f)
                    }
                }
                Habitat.Grassland -> when {
                    savannaBiome && chance < 0.012f -> {
                        acacia(solid, base, size * 1.2f, random, canopy)
                        shadow(base, size * 1.2f, size * 1.4f)
                        blocker(base, size * 0.15f)
                    }
                    chance < 0.03f -> {
                        shrub(solid, base, size * 0.35f, random, opaque(if (savannaBiome) 0x8A9440 else 0x4F9B3F))
                        shadow(base, size * 0.35f, 0.3f)
                        blocker(base, size * 0.35f)
                    }
                    chance < 0.04f -> {
                        rock(solid, base, size * 0.28f, random, look.rock)
                        blocker(base, size * 0.28f)
                    }
                    savannaBiome && chance < 0.05f -> {
                        termiteMound(solid, base, size)
                        blocker(base, size * 0.22f)
                    }
                }
                Habitat.Bare -> if (chance < 0.6f) {
                    repeat(1 + random.nextInt(3)) {
                        val spot = base + Vec3(random.nextFloat() * 0.6f - 0.3f, 0f, random.nextFloat() * 0.6f - 0.3f)
                        val boulder = size * (0.25f + random.nextFloat() * 0.3f)
                        rock(solid, spot, boulder, random, look.rock)
                        blocker(spot, boulder)
                    }
                }
                Habitat.Water -> Unit
            }
        }
        val ring = Random(seed + 99)
        val outer = half + BORDER
        repeat(if (savannaBiome) 18 else 30) {
            val along = (ring.nextFloat() * 2f - 1f) * (outer - 0.6f)
            val out = half + 0.7f + ring.nextFloat() * (BORDER - 1.1f)
            val (x, z) = when (ring.nextInt(4)) {
                0 -> along to -out
                1 -> along to out
                2 -> -out to along
                else -> out to along
            }
            val base = Vec3(x, height(map, x, z), z)
            val size = 0.9f + ring.nextFloat() * 0.5f
            when {
                ring.nextFloat() < 0.25f -> rock(solid, base, size * 0.4f, ring, look.rock)
                savannaBiome -> acacia(solid, base, size * 1.1f, ring, canopy)
                ring.nextFloat() < 0.55f -> conifer(solid, base, size * 1.1f, ring)
                else -> broadleaf(solid, base, size, ring, season)
            }
        }
        for ((index, body) in map.waterBodies.withIndex()) {
            val random = Random(seed + index * 17)
            val reach = body.radius / 1000f
            repeat(if (savannaBiome) 4 else 9) {
                val angle = random.nextFloat() * 6.28f
                val distance = reach * (0.95f + random.nextFloat() * 0.3f)
                val x = toScene(body.x, map) + cos(angle) * distance
                val z = toScene(body.z, map) + sin(angle) * distance
                reeds(solid, Vec3(x, height(map, x, z), z), random, savannaBiome)
            }
        }
        return Props(bakeStatic(solid.build(), look.light), bakeFlat(decals.build()), obstacles.toFloatArray())
    }

    fun waterMesh(seed: Int): Mesh = MeshBuilder().apply {
        val sides = 24
        val p1 = WorldTerrain.hash(seed) * 6.28f
        val p2 = WorldTerrain.hash(seed + 7) * 6.28f
        fun edge(index: Int, scale: Float): Vec3 {
            val angle = 2f * PI.toFloat() * index / sides
            val radius = (1f + 0.12f * sin(3f * angle + p1) + 0.07f * sin(5f * angle + p2)) * scale
            return Vec3(cos(angle) * radius, 0f, sin(angle) * radius)
        }
        val center = Vec3(0f, 0f, 0f)
        val deep = opaque(0x2B78AA)
        val middle = opaque(0x3D93C2)
        val shallow = (0xD8 shl 24) or 0x6CB8C8
        val rim = (0x70 shl 24) or 0x9ACFC4
        val wet = (0x80 shl 24) or 0x4A3A2A
        val dryEdge = 0x004A3A2A
        for (index in 0 until sides) {
            val next = index + 1
            triangle(center, edge(next, 0.55f), edge(index, 0.55f), deep, middle, middle)
            band(edge(index, 0.55f), edge(next, 0.55f), edge(next, 0.86f), edge(index, 0.86f), middle, shallow)
            band(edge(index, 0.86f), edge(next, 0.86f), edge(next, 1f), edge(index, 1f), shallow, rim)
            band(edge(index, 1f), edge(next, 1f), edge(next, 1.2f), edge(index, 1.2f), wet, dryEdge)
        }
    }.build()

    val waterGlint: Mesh = MeshBuilder().apply {
        val glint = (0x60 shl 24) or 0xFFFFFF
        val clear = 0x00FFFFFF
        val streaks = listOf(Triple(-0.25f, -0.2f, 0.32f), Triple(0.15f, 0.12f, 0.22f), Triple(-0.05f, 0.35f, 0.16f))
        for ((x, z, length) in streaks) {
            val a = Vec3(x - length, 0.01f, z)
            val b = Vec3(x, 0.01f, z - 0.025f)
            val c = Vec3(x + length, 0.01f, z)
            val d = Vec3(x, 0.01f, z + 0.025f)
            triangle(a, b, d, clear, glint, glint)
            triangle(b, c, d, glint, clear, glint)
        }
    }.build()

    private fun MeshBuilder.band(a: Vec3, b: Vec3, c: Vec3, d: Vec3, inner: Int, outer: Int) {
        triangle(a, c, b, inner, outer, inner)
        triangle(a, d, c, inner, outer, outer)
    }

    private fun decal(builder: MeshBuilder, center: Vec3, radiusX: Float, radiusZ: Float) {
        val sides = 10
        val clear = SHADOW and 0xFFFFFF
        for (index in 0 until sides) {
            val a = 2f * PI.toFloat() * index / sides
            val b = 2f * PI.toFloat() * (index + 1) / sides
            builder.triangle(
                center,
                center + Vec3(cos(b) * radiusX, 0f, sin(b) * radiusZ),
                center + Vec3(cos(a) * radiusX, 0f, sin(a) * radiusZ),
                SHADOW,
                clear,
                clear,
            )
        }
    }

    private fun acacia(builder: MeshBuilder, base: Vec3, size: Float, random: Random, foliage: Int) {
        val leanX = random.nextFloat() * 0.3f - 0.15f
        val leanZ = random.nextFloat() * 0.3f - 0.15f
        val fork = base + Vec3(leanX, 0.72f, leanZ) * size
        builder.limb(base, fork, 0.08f * size, 0.06f * size, trunk)
        val crown = 1.25f * size
        val tips = listOf(Vec3(-0.5f, 0f, 0.15f), Vec3(0.45f, -0.06f, -0.2f), Vec3(0.05f, 0.04f, 0.42f))
        for (tip in tips) {
            val end = base + Vec3(tip.x * size, crown + tip.y * size, tip.z * size)
            builder.limb(fork, end, 0.04f * size, 0.022f * size, trunk, sides = 3)
        }
        val darker = mix(foliage, opaque(0x2E3B1A), 0.25f)
        builder.blob(
            base + Vec3(leanX * size, crown + 0.12f * size, leanZ * size),
            Vec3(1.15f, 0.15f, 1f) * size,
            foliage,
            random,
            rings = 2,
            sides = 8,
        )
        builder.blob(
            base + Vec3(0.42f * size, crown + 0.02f * size, -0.18f * size),
            Vec3(0.55f, 0.11f, 0.5f) * size,
            darker,
            random,
            rings = 2,
            sides = 6,
        )
    }

    private fun conifer(builder: MeshBuilder, base: Vec3, size: Float, random: Random) {
        val needles = if (random.nextBoolean()) opaque(0x2C6E46) else opaque(0x34784A)
        val tint = mix(needles, opaque(0x7FB36A), 0.18f)
        builder.frustum(base, 0.09f * size, 0.06f * size, 0.45f * size, 5, bark)
        listOf(0.35f, 0.8f, 1.22f, 1.6f).forEachIndexed { tier, lift ->
            builder.frustum(
                base + Vec3(0f, lift * size, 0f),
                (0.62f - tier * 0.12f) * size,
                0f,
                (0.85f - tier * 0.08f) * size,
                7,
                if (tier % 2 == 0) needles else tint,
                turn = tier * 0.45f,
            )
        }
    }

    private fun broadleaf(builder: MeshBuilder, base: Vec3, size: Float, random: Random, season: Int) {
        val foliage = when (season) {
            0 -> opaque(0x86C65A)
            1 -> opaque(0x569E3E)
            2 -> if (random.nextBoolean()) opaque(0xD9842E) else opaque(0xC9A13A)
            else -> null
        }
        val top = base + Vec3(0f, 0.9f * size, 0f)
        builder.limb(base, top, 0.12f * size, 0.08f * size, trunk)
        if (foliage == null) {
            builder.limb(top, top + Vec3(-0.4f, 0.5f, 0.1f) * size, 0.05f * size, 0.02f * size, trunk, sides = 4)
            builder.limb(top, top + Vec3(0.35f, 0.55f, -0.2f) * size, 0.05f * size, 0.02f * size, trunk, sides = 4)
            builder.limb(top, top + Vec3(0.05f, 0.65f, 0.3f) * size, 0.045f * size, 0.02f * size, trunk, sides = 4)
            return
        }
        val shade = mix(foliage, opaque(0x203018), 0.2f)
        builder.blob(top + Vec3(0f, 0.45f, 0f) * size, Vec3(0.62f, 0.55f, 0.6f) * size, foliage, random)
        builder.blob(top + Vec3(0.38f, 0.22f, 0.18f) * size, Vec3(0.4f, 0.36f, 0.4f) * size, shade, random, rings = 2)
        builder.blob(
            top + Vec3(-0.34f, 0.28f, -0.2f) * size,
            Vec3(0.38f, 0.34f, 0.38f) * size,
            foliage,
            random,
            rings = 2,
        )
    }

    private fun shrub(builder: MeshBuilder, base: Vec3, size: Float, random: Random, color: Int) {
        builder.blob(
            base + Vec3(0f, size * 0.55f, 0f),
            Vec3(size, size * 0.7f, size),
            color,
            random,
            rings = 2,
            sides = 6,
        )
        builder.blob(
            base + Vec3(size * 0.6f, size * 0.35f, size * 0.3f),
            Vec3(size * 0.6f, size * 0.45f, size * 0.6f),
            mix(color, opaque(0x1E2A12), 0.15f),
            random,
            rings = 2,
            sides = 5,
        )
    }

    private fun rock(builder: MeshBuilder, base: Vec3, size: Float, random: Random, color: Int) {
        builder.blob(
            base + Vec3(0f, size * 0.3f, 0f),
            Vec3(size, size * 0.65f, size * 0.85f),
            color,
            random,
            rings = 2,
            sides = 5,
        )
    }

    private fun log(builder: MeshBuilder, base: Vec3, size: Float, random: Random) {
        val angle = random.nextFloat() * 3.14f
        val reach = Vec3(cos(angle), 0f, sin(angle)) * (0.45f * size)
        val lift = Vec3(0f, 0.07f, 0f)
        builder.limb(base - reach + lift, base + reach + lift, 0.08f * size, 0.065f * size, bark, sides = 6)
    }

    private fun termiteMound(builder: MeshBuilder, base: Vec3, size: Float) {
        val clay = opaque(0xB0714A)
        builder.frustum(base, 0.22f * size, 0.08f * size, 0.5f * size, 6, clay)
        builder.frustum(
            base + Vec3(0.08f, 0f, 0.05f) * size,
            0.1f * size,
            0f,
            0.7f * size,
            5,
            mix(clay, opaque(0x000000), 0.1f),
        )
    }

    private fun reeds(builder: MeshBuilder, base: Vec3, random: Random, savannaBiome: Boolean) {
        val color = if (savannaBiome) opaque(0x9C9A4E) else opaque(0x5E8C3A)
        repeat(3) {
            val x = random.nextFloat() * 0.16f - 0.08f
            val z = random.nextFloat() * 0.16f - 0.08f
            builder.frustum(base + Vec3(x, 0f, z), 0.025f, 0f, 0.35f + random.nextFloat() * 0.25f, 3, color)
        }
    }

    fun ratio(value: Int, capacity: Int): Float =
        if (capacity <= 0) 0f else (value.toFloat() / capacity).coerceIn(0f, 1f)

    private fun smooth(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun mix(from: Int, to: Int, amount: Float): Int {
        fun channel(shift: Int) =
            (((from shr shift) and 255) * (1f - amount) + ((to shr shift) and 255) * amount).toInt()
        return opaque((channel(16) shl 16) or (channel(8) shl 8) or channel(0))
    }
}
