package com.avinash.meadowfork.scene

import com.avinash.meadowfork.simulation.Species
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class PartKind { Body, Head, FrontLeftLeg, FrontRightLeg, BackLeftLeg, BackRightLeg, Tail }

class AnimalPart(val kind: PartKind, val mesh: Mesh, val pivotY: Float, val pivotZ: Float)

class AnimalModel(val parts: List<AnimalPart>, val centerHeight: Float, val shadowRadius: Float)

object AnimalModels {
    val sheep: AnimalModel = buildSheep()
    val wolf: AnimalModel = buildWolf()
    val shadow: Mesh = disc(opaque(0x000000) and 0x38FFFFFF, inner = 0f)
    val selectionRing: Mesh = disc(opaque(0xFFD54A) and 0xE6FFFFFF.toInt(), inner = 0.78f)

    fun of(species: Species) = when (species) {
        Species.Sheep -> sheep
        Species.Wolf -> wolf
    }

    private fun buildSheep(): AnimalModel {
        val wool = opaque(0xF4F1E8)
        val face = opaque(0x3A3330)
        val random = Random(11)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.27f, 0f), Vec3(0.17f, 0.14f, 0.24f), wool, random, rings = 3, sides = 7)
            blob(Vec3(0f, 0.39f, 0.02f), Vec3(0.1f, 0.06f, 0.13f), wool, random, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            box(Vec3(-0.065f, 0.25f, 0.19f), Vec3(0.065f, 0.37f, 0.34f), face)
            box(Vec3(-0.08f, 0.33f, 0.2f), Vec3(0.08f, 0.39f, 0.27f), wool)
            box(Vec3(-0.12f, 0.32f, 0.24f), Vec3(-0.06f, 0.35f, 0.28f), face)
            box(Vec3(0.06f, 0.32f, 0.24f), Vec3(0.12f, 0.35f, 0.28f), face)
        }.build()
        return AnimalModel(
            parts = listOf(AnimalPart(PartKind.Body, body, 0f, 0f), AnimalPart(PartKind.Head, head, 0.3f, 0.19f)) +
                legs(face, halfWidth = 0.08f, halfLength = 0.13f, height = 0.17f, thickness = 0.03f),
            centerHeight = 0.27f,
            shadowRadius = 0.26f,
        )
    }

    private fun buildWolf(): AnimalModel {
        val fur = opaque(0x7B828A)
        val chest = opaque(0xC3C8CD)
        val dark = opaque(0x4C5157)
        val random = Random(23)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.37f, -0.02f), Vec3(0.12f, 0.12f, 0.29f), fur, random, rings = 3, sides = 6)
            blob(Vec3(0f, 0.35f, 0.18f), Vec3(0.1f, 0.11f, 0.11f), chest, random, rings = 2, sides = 6)
        }.build()
        val head = MeshBuilder().apply {
            box(Vec3(-0.08f, 0.38f, 0.23f), Vec3(0.08f, 0.52f, 0.39f), fur)
            box(Vec3(-0.045f, 0.38f, 0.37f), Vec3(0.045f, 0.45f, 0.52f), chest)
            box(Vec3(-0.02f, 0.43f, 0.51f), Vec3(0.02f, 0.46f, 0.535f), opaque(0x1F1F1F))
            box(Vec3(-0.065f, 0.47f, 0.385f), Vec3(-0.035f, 0.49f, 0.395f), opaque(0xF2B33D))
            box(Vec3(0.035f, 0.47f, 0.385f), Vec3(0.065f, 0.49f, 0.395f), opaque(0xF2B33D))
            frustum(Vec3(-0.05f, 0.51f, 0.29f), 0.04f, 0f, 0.1f, 4, dark)
            frustum(Vec3(0.05f, 0.51f, 0.29f), 0.04f, 0f, 0.1f, 4, dark)
        }.build()
        val tail = MeshBuilder().apply {
            box(Vec3(-0.03f, 0.27f, -0.5f), Vec3(0.03f, 0.37f, -0.27f), fur)
            box(Vec3(-0.032f, 0.25f, -0.56f), Vec3(0.032f, 0.31f, -0.48f), chest)
        }.build()
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.43f, 0.24f),
                AnimalPart(PartKind.Tail, tail, 0.37f, -0.27f),
            ) + legs(dark, halfWidth = 0.07f, halfLength = 0.18f, height = 0.27f, thickness = 0.035f),
            centerHeight = 0.36f,
            shadowRadius = 0.32f,
        )
    }

    private fun legs(color: Int, halfWidth: Float, halfLength: Float, height: Float, thickness: Float) =
        listOf(
            Triple(PartKind.FrontLeftLeg, -halfWidth, halfLength),
            Triple(PartKind.FrontRightLeg, halfWidth, halfLength),
            Triple(PartKind.BackLeftLeg, -halfWidth, -halfLength),
            Triple(PartKind.BackRightLeg, halfWidth, -halfLength),
        ).map { (kind, x, z) ->
            val mesh = MeshBuilder().apply {
                box(Vec3(x - thickness, 0f, z - thickness), Vec3(x + thickness, height + 0.04f, z + thickness), color)
            }.build()
            AnimalPart(kind, mesh, height, z)
        }

    private fun disc(color: Int, inner: Float, sides: Int = 14): Mesh = MeshBuilder().apply {
        val center = Vec3(0f, 0.02f, 0f)
        for (index in 0 until sides) {
            val a = 2f * PI.toFloat() * index / sides
            val b = 2f * PI.toFloat() * (index + 1) / sides
            val outerA = center + Vec3(cos(a), 0f, sin(a))
            val outerB = center + Vec3(cos(b), 0f, sin(b))
            if (inner == 0f) {
                triangle(center, outerB, outerA, color)
            } else {
                quad(
                    center + Vec3(cos(a) * inner, 0f, sin(a) * inner),
                    outerA,
                    outerB,
                    center + Vec3(cos(b) * inner, 0f, sin(b) * inner),
                    color,
                )
            }
        }
    }.build()
}
