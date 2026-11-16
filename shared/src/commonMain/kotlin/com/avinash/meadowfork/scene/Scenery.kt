package com.avinash.meadowfork.scene

import com.avinash.meadowfork.simulation.MeadowRules
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object MeadowSpace {
    const val HALF = MeadowRules.SIZE / 2f
    const val BORDER = 3f
    const val BASE = -1.5f

    fun tileX(tile: Int) = tile % MeadowRules.SIZE - HALF + 0.5f

    fun tileZ(tile: Int) = tile / MeadowRules.SIZE - HALF + 0.5f

    fun height(x: Float, z: Float): Float =
        0.1f * sin(0.55f * x + 0.3f) * cos(0.45f * z - 0.2f) + 0.05f * sin(1.3f * x + 0.9f * z)
}

private object Palette {
    val lush = opaque(0x67BC45)
    val lushAlt = opaque(0x5FB341)
    val dirt = opaque(0xB89A6B)
    val sprout = opaque(0x9BC45A)
    val border = opaque(0x7DB24F)
    val borderAlt = opaque(0x76AB49)
    val lip = opaque(0x5C9A3B)
    val soil = opaque(0x8A6243)
    val deepSoil = opaque(0x6A4A33)
    val trunk = opaque(0x7A5235)
    val pine = opaque(0x2F7D4F)
    val pineLight = opaque(0x3B9160)
    val oak = opaque(0x76BE4C)
    val oakDark = opaque(0x5DA540)
    val autumn = opaque(0xE2A33E)
    val rock = opaque(0x9AA1A7)
    val rockDark = opaque(0x7E858C)
    val bush = opaque(0x4F9B3F)
    val water = opaque(0x5DB4D8)
    val waterRim = opaque(0xA9DBEC)
    val reed = opaque(0x6E8F3A)
    val wood = opaque(0x9C7350)
    val cloud = opaque(0xFFFFFF)
    val blade = opaque(0x4FA236)
    val flowers = listOf(opaque(0xF27CA0), opaque(0xF6D04D), opaque(0xFFFFFF), opaque(0xB78AF0))
}

class Scenery(val ground: StaticGeometry, val props: StaticGeometry, val clouds: List<Mesh>)

object SceneryFactory {
    private val pond = Vec3(MeadowSpace.HALF + 1.6f, 0f, -MeadowSpace.HALF + 2.2f)

    fun build(): Scenery {
        val random = Random(2026)
        val ground = MeshBuilder()
        buildBorder(ground)
        buildSlabSides(ground)
        buildPond(ground)
        val props = MeshBuilder()
        placeTrees(props, random)
        placeDetails(props, random)
        buildFence(props)
        val clouds = (0 until 3).map { index ->
            MeshBuilder().apply {
                val cloudRandom = Random(index + 40)
                repeat(4) { puff ->
                    blob(
                        Vec3(puff * 0.9f - 1.3f, cloudRandom.nextFloat() * 0.3f, cloudRandom.nextFloat() * 0.6f - 0.3f),
                        Vec3(0.8f, 0.45f, 0.6f) * (0.8f + cloudRandom.nextFloat() * 0.5f),
                        Palette.cloud,
                        cloudRandom,
                        rings = 2,
                        sides = 6,
                    )
                }
            }.build()
        }
        return Scenery(bakeStatic(ground.build()), bakeStatic(props.build()), clouds)
    }

    fun buildMeadow(grassTimers: List<Int>): Pair<StaticGeometry, StaticGeometry> {
        val tiles = MeshBuilder()
        val tufts = MeshBuilder()
        for (tile in grassTimers.indices) {
            val x0 = MeadowSpace.tileX(tile) - 0.5f
            val z0 = MeadowSpace.tileZ(tile) - 0.5f
            val timer = grassTimers[tile]
            val color = if (timer == 0) {
                if ((tile + tile / MeadowRules.SIZE) % 2 == 0) Palette.lush else Palette.lushAlt
            } else {
                mix(Palette.dirt, Palette.sprout, 1f - timer.toFloat() / MeadowRules.REGROWTH_DAYS)
            }
            tiles.quad(corner(x0, z0), corner(x0, z0 + 1f), corner(x0 + 1f, z0 + 1f), corner(x0 + 1f, z0), color)
            if (timer == 0) addTuft(tufts, tile, x0, z0)
        }
        return bakeStatic(tiles.build()) to bakeStatic(tufts.build())
    }

    private fun addTuft(builder: MeshBuilder, tile: Int, x0: Float, z0: Float) {
        val random = Random(tile * 7 + 3)
        repeat(2) {
            val x = x0 + 0.15f + random.nextFloat() * 0.7f
            val z = z0 + 0.15f + random.nextFloat() * 0.7f
            val base = Vec3(x, MeadowSpace.height(x, z), z)
            builder.frustum(
                base,
                0.07f,
                0f,
                0.16f + random.nextFloat() * 0.08f,
                3,
                Palette.blade,
                turn = random.nextFloat() * 3f,
            )
        }
    }

    private fun corner(x: Float, z: Float) = Vec3(x, MeadowSpace.height(x, z), z)

    private fun buildBorder(builder: MeshBuilder) {
        val outer = MeadowSpace.HALF + MeadowSpace.BORDER
        var row = 0
        var z = -outer
        while (z < outer) {
            var column = 0
            var x = -outer
            while (x < outer) {
                val inside = x >= -MeadowSpace.HALF && x < MeadowSpace.HALF &&
                    z >= -MeadowSpace.HALF && z < MeadowSpace.HALF
                if (!inside) {
                    val color = if ((row + column) % 2 == 0) Palette.border else Palette.borderAlt
                    builder.quad(corner(x, z), corner(x, z + 1f), corner(x + 1f, z + 1f), corner(x + 1f, z), color)
                }
                x += 1f
                column++
            }
            z += 1f
            row++
        }
    }

    private fun buildSlabSides(builder: MeshBuilder) {
        val outer = MeadowSpace.HALF + MeadowSpace.BORDER
        val inside = Vec3(0f, MeadowSpace.BASE, 0f)
        val edges = listOf(
            Vec3(-outer, 0f, outer) to Vec3(outer, 0f, outer),
            Vec3(outer, 0f, outer) to Vec3(outer, 0f, -outer),
            Vec3(outer, 0f, -outer) to Vec3(-outer, 0f, -outer),
            Vec3(-outer, 0f, -outer) to Vec3(-outer, 0f, outer),
        )
        for ((start, end) in edges) {
            val steps = (outer * 2).toInt()
            for (step in 0 until steps) {
                val a = start + (end - start) * (step.toFloat() / steps)
                val b = start + (end - start) * ((step + 1).toFloat() / steps)
                val topA = corner(a.x, a.z)
                val topB = corner(b.x, b.z)
                val lipA = Vec3(a.x, topA.y - 0.18f, a.z)
                val lipB = Vec3(b.x, topB.y - 0.18f, b.z)
                val midA = Vec3(a.x, -0.8f, a.z)
                val midB = Vec3(b.x, -0.8f, b.z)
                val bottomA = Vec3(a.x, MeadowSpace.BASE, a.z)
                val bottomB = Vec3(b.x, MeadowSpace.BASE, b.z)
                builder.quad(topA, topB, lipB, lipA, Palette.lip, inside)
                builder.quad(lipA, lipB, midB, midA, Palette.soil, inside)
                builder.quad(midA, midB, bottomB, bottomA, Palette.deepSoil, inside)
            }
        }
    }

    private fun buildPond(builder: MeshBuilder) {
        val sides = 10
        val center = Vec3(pond.x, MeadowSpace.height(pond.x, pond.z) + 0.03f, pond.z)
        for (index in 0 until sides) {
            val a = 2f * PI.toFloat() * index / sides
            val b = 2f * PI.toFloat() * (index + 1) / sides
            fun ring(angle: Float, radius: Float, lift: Float) =
                center + Vec3(cos(angle) * radius * 1.3f, lift, sin(angle) * radius)
            builder.triangle(center, ring(b, 0.95f, 0f), ring(a, 0.95f, 0f), Palette.water)
            builder.quad(
                ring(a, 0.95f, 0f),
                ring(b, 0.95f, 0f),
                ring(b, 1.15f, 0.01f),
                ring(a, 1.15f, 0.01f),
                Palette.waterRim,
            )
        }
    }

    private fun placeTrees(builder: MeshBuilder, random: Random) {
        val spots = borderSpots(random, count = 26, margin = 0.9f)
        spots.forEachIndexed { index, spot ->
            val base = corner(spot.x, spot.z)
            val size = 0.8f + random.nextFloat() * 0.5f
            when (index % 4) {
                0, 2 -> pine(builder, base, size)
                1 -> oak(builder, base, size, random, if (random.nextFloat() < 0.35f) Palette.autumn else Palette.oak)
                else -> oak(builder, base, size * 0.85f, random, Palette.oakDark)
            }
        }
    }

    private fun pine(builder: MeshBuilder, base: Vec3, size: Float) {
        builder.frustum(base, 0.12f * size, 0.09f * size, 0.5f * size, 5, Palette.trunk)
        listOf(0.4f, 0.95f, 1.45f).forEachIndexed { layer, lift ->
            val radius = (0.75f - layer * 0.18f) * size
            val color = if (layer % 2 == 0) Palette.pine else Palette.pineLight
            builder.frustum(base + Vec3(0f, lift * size, 0f), radius, 0f, 0.95f * size, 7, color, turn = layer * 0.4f)
        }
    }

    private fun oak(builder: MeshBuilder, base: Vec3, size: Float, random: Random, foliage: Int) {
        builder.frustum(base, 0.14f * size, 0.1f * size, 0.9f * size, 5, Palette.trunk)
        builder.blob(base + Vec3(0f, 1.35f * size, 0f), Vec3(0.75f, 0.65f, 0.75f) * size, foliage, random)
        builder.blob(
            base + Vec3(0.35f * size, 1.05f * size, 0.2f * size),
            Vec3(0.42f, 0.38f, 0.42f) * size,
            foliage,
            random,
        )
    }

    private fun placeDetails(builder: MeshBuilder, random: Random) {
        borderSpots(random, count = 12, margin = 0.4f).forEach { spot ->
            val base = corner(spot.x, spot.z)
            val size = 0.25f + random.nextFloat() * 0.3f
            builder.blob(
                base + Vec3(0f, size * 0.35f, 0f),
                Vec3(size, size * 0.7f, size * 0.85f),
                Palette.rock,
                random,
                rings = 2,
                sides = 5,
            )
        }
        borderSpots(random, count = 14, margin = 0.5f).forEach { spot ->
            val base = corner(spot.x, spot.z)
            val size = 0.3f + random.nextFloat() * 0.2f
            builder.blob(
                base + Vec3(0f, size * 0.6f, 0f),
                Vec3(size, size * 0.75f, size),
                Palette.bush,
                random,
                rings = 2,
                sides = 6,
            )
        }
        borderSpots(random, count = 40, margin = 0.2f).forEachIndexed { index, spot ->
            val base = corner(spot.x, spot.z) + Vec3(0f, 0.12f, 0f)
            builder.blob(
                base,
                Vec3(0.07f, 0.06f, 0.07f),
                Palette.flowers[index % Palette.flowers.size],
                rings = 1,
                sides = 4,
            )
        }
        repeat(6) { index ->
            val angle = index * 0.9f
            val base = corner(pond.x + cos(angle) * 1.45f, pond.z + sin(angle) * 1.1f)
            builder.frustum(base, 0.04f, 0f, 0.45f + random.nextFloat() * 0.2f, 3, Palette.reed)
        }
        val rockColor = Palette.rockDark
        builder.blob(
            corner(-MeadowSpace.HALF - 1.6f, MeadowSpace.HALF + 1.2f) + Vec3(0f, 0.3f, 0f),
            Vec3(0.7f, 0.5f, 0.6f),
            rockColor,
            random,
        )
    }

    private fun buildFence(builder: MeshBuilder) {
        val z = MeadowSpace.HALF + 0.55f
        val start = -MeadowSpace.HALF + 1f
        for (post in 0 until 7) {
            val x = start + post * 1.4f
            val base = corner(x, z)
            builder.box(base + Vec3(-0.05f, 0f, -0.05f), base + Vec3(0.05f, 0.5f, 0.05f), Palette.wood)
        }
        for (rail in listOf(0.18f, 0.38f)) {
            val left = corner(start, z)
            val right = corner(start + 6 * 1.4f, z)
            builder.box(
                Vec3(left.x, left.y + rail, z - 0.025f),
                Vec3(right.x, right.y + rail + 0.06f, z + 0.025f),
                Palette.wood,
            )
        }
    }

    private fun borderSpots(random: Random, count: Int, margin: Float): List<Vec3> {
        val spots = mutableListOf<Vec3>()
        var attempts = 0
        while (spots.size < count && attempts < count * 40) {
            attempts++
            val edge = MeadowSpace.HALF + margin
            val span = MeadowSpace.BORDER - margin - 0.35f
            val along = (random.nextFloat() * 2f - 1f) * (MeadowSpace.HALF + MeadowSpace.BORDER - 0.4f)
            val out = edge + random.nextFloat() * span
            val spot = when (random.nextInt(4)) {
                0 -> Vec3(along, 0f, -out)
                1 -> Vec3(along, 0f, out)
                2 -> Vec3(-out, 0f, along)
                else -> Vec3(out, 0f, along)
            }
            val nearPond = abs(spot.x - pond.x) < 1.8f && abs(spot.z - pond.z) < 1.5f
            val nearFence = spot.z > MeadowSpace.HALF + 0.2f && spot.z < MeadowSpace.HALF + 0.9f && spot.x < 0f
            val crowded = spots.any { abs(it.x - spot.x) + abs(it.z - spot.z) < 0.9f }
            if (!nearPond && !nearFence && !crowded) spots += spot
        }
        return spots
    }

    private fun mix(from: Int, to: Int, amount: Float): Int {
        fun channel(shift: Int) =
            (((from shr shift) and 255) * (1f - amount) + ((to shr shift) and 255) * amount).toInt()
        return opaque((channel(16) shl 16) or (channel(8) shl 8) or channel(0))
    }
}
