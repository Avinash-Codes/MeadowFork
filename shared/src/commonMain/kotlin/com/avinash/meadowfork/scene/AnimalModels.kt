package com.avinash.meadowfork.scene

import com.avinash.meadowfork.simulation.Species
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class PartKind { Body, Head, FrontLeftLeg, FrontRightLeg, BackLeftLeg, BackRightLeg, Tail, Trunk }

class AnimalPart(val kind: PartKind, val mesh: Mesh, val pivotY: Float, val pivotZ: Float)

class AnimalModel(
    val parts: List<AnimalPart>,
    val centerHeight: Float,
    val shadowRadius: Float,
    val legHeight: Float,
    val headPitch: Float = 0.85f,
    val tailRest: Float = 0f,
    val tailSwing: Float = 0f,
    val hop: Float = 0f,
)

object AnimalModels {
    private val white = opaque(0xF4F0E6)
    private val black = opaque(0x26231F)

    val sheep: AnimalModel = buildSheep()
    val wolf: AnimalModel = buildWolf()
    val lion: AnimalModel = buildLion(mane = true)
    val lioness: AnimalModel = buildLion(mane = false)
    val elephant: AnimalModel = buildElephant()
    val zebra: AnimalModel = buildZebra()
    val gazelle: AnimalModel = buildGazelle()
    val stag: AnimalModel = buildDeer(antlers = true)
    val hind: AnimalModel = buildDeer(antlers = false)
    val rabbit: AnimalModel = buildRabbit()
    val fox: AnimalModel = buildFox()

    val shadow: Mesh = disc(opaque(0x000000) and 0x38FFFFFF, inner = 0f)
    val selectionRing: Mesh = disc(opaque(0xFFD54A) and 0xE6FFFFFF.toInt(), inner = 0.78f)
    val carcass: Mesh = buildCarcass()

    fun of(species: Species) = when (species) {
        Species.Sheep -> sheep
        Species.Wolf -> wolf
    }

    fun forSpecies(id: String, male: Boolean = true): AnimalModel = when (id) {
        "lion" -> if (male) lion else lioness
        "elephant" -> elephant
        "zebra" -> zebra
        "gazelle" -> gazelle
        "wolf" -> wolf
        "deer" -> if (male) stag else hind
        "rabbit" -> rabbit
        "fox" -> fox
        else -> sheep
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
                legs(face, halfWidth = 0.08f, frontZ = 0.13f, backZ = -0.13f, height = 0.17f, thickness = 0.03f),
            centerHeight = 0.27f,
            shadowRadius = 0.26f,
            legHeight = 0.17f,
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
            box(Vec3(-0.02f, 0.43f, 0.51f), Vec3(0.02f, 0.46f, 0.535f), black)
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
            ) + legs(dark, halfWidth = 0.07f, frontZ = 0.18f, backZ = -0.18f, height = 0.27f, thickness = 0.035f),
            centerHeight = 0.36f,
            shadowRadius = 0.32f,
            legHeight = 0.27f,
            tailRest = -0.35f,
            tailSwing = 0.12f,
        )
    }

    private fun buildLion(mane: Boolean): AnimalModel {
        val tan = opaque(0xC79A52)
        val pale = opaque(0xDDBB7C)
        val maneColor = opaque(0x7A4A22)
        val dark = opaque(0x5A3A1E)
        val random = Random(31)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.42f, -0.02f), Vec3(0.14f, 0.14f, 0.34f), tan, random, rings = 3, sides = 6)
            blob(Vec3(0f, 0.38f, 0.16f), Vec3(0.11f, 0.11f, 0.12f), pale, random, rings = 2, sides = 6)
        }.build()
        val head = MeshBuilder().apply {
            if (mane) {
                blob(Vec3(0f, 0.53f, 0.27f), Vec3(0.2f, 0.21f, 0.13f), maneColor, random, rings = 3, sides = 7)
                blob(Vec3(0f, 0.4f, 0.31f), Vec3(0.14f, 0.12f, 0.09f), dark, random, rings = 2, sides = 6)
            }
            blob(Vec3(0f, 0.55f, 0.39f), Vec3(0.105f, 0.1f, 0.11f), tan, null, rings = 3, sides = 6)
            box(Vec3(-0.055f, 0.47f, 0.45f), Vec3(0.055f, 0.545f, 0.55f), pale)
            box(Vec3(-0.022f, 0.525f, 0.545f), Vec3(0.022f, 0.55f, 0.56f), dark)
            box(Vec3(-0.11f, 0.62f, 0.35f), Vec3(-0.06f, 0.67f, 0.39f), if (mane) maneColor else tan)
            box(Vec3(0.06f, 0.62f, 0.35f), Vec3(0.11f, 0.67f, 0.39f), if (mane) maneColor else tan)
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.44f, -0.33f), Vec3(0f, 0.3f, -0.6f), 0.025f, 0.018f, tan, sides = 4)
            blob(Vec3(0f, 0.29f, -0.63f), Vec3(0.04f, 0.04f, 0.05f), dark, null, rings = 1, sides = 4)
        }.build()
        val legColor = opaque(0xB98B46)
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.48f, 0.28f),
                AnimalPart(PartKind.Tail, tail, 0.44f, -0.33f),
            ) + legs(legColor, halfWidth = 0.09f, frontZ = 0.2f, backZ = -0.24f, height = 0.29f, thickness = 0.045f),
            centerHeight = 0.42f,
            shadowRadius = 0.42f,
            legHeight = 0.29f,
            headPitch = 0.7f,
            tailSwing = 0.15f,
        )
    }

    private fun buildElephant(): AnimalModel {
        val grey = opaque(0x8F9198)
        val dark = opaque(0x7B7D85)
        val ear = opaque(0x9C9499)
        val tusk = opaque(0xF3EEDC)
        val random = Random(41)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.78f, -0.05f), Vec3(0.37f, 0.36f, 0.56f), grey, random, rings = 3, sides = 7)
        }.build()
        val head = MeshBuilder().apply {
            blob(Vec3(0f, 0.9f, 0.56f), Vec3(0.25f, 0.27f, 0.23f), grey, random, rings = 3, sides = 6)
            box(Vec3(-0.58f, 0.66f, 0.38f), Vec3(-0.22f, 1.1f, 0.44f), ear)
            box(Vec3(0.22f, 0.66f, 0.38f), Vec3(0.58f, 1.1f, 0.44f), ear)
            limb(Vec3(-0.12f, 0.72f, 0.7f), Vec3(-0.15f, 0.5f, 0.95f), 0.03f, 0.01f, tusk, sides = 4)
            limb(Vec3(0.12f, 0.72f, 0.7f), Vec3(0.15f, 0.5f, 0.95f), 0.03f, 0.01f, tusk, sides = 4)
        }.build()
        val trunk = MeshBuilder().apply {
            limb(Vec3(0f, 0.82f, 0.74f), Vec3(0f, 0.5f, 0.86f), 0.09f, 0.07f, grey)
            limb(Vec3(0f, 0.5f, 0.86f), Vec3(0f, 0.2f, 0.82f), 0.07f, 0.045f, dark)
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.85f, -0.58f), Vec3(0f, 0.5f, -0.66f), 0.025f, 0.015f, dark, sides = 4)
        }.build()
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.85f, 0.4f),
                AnimalPart(PartKind.Trunk, trunk, 0.82f, 0.74f),
                AnimalPart(PartKind.Tail, tail, 0.85f, -0.58f),
            ) + legs(dark, halfWidth = 0.2f, frontZ = 0.3f, backZ = -0.36f, height = 0.52f, thickness = 0.105f),
            centerHeight = 0.8f,
            shadowRadius = 0.78f,
            legHeight = 0.52f,
            headPitch = 0.12f,
            tailSwing = 0.2f,
        )
    }

    private fun buildZebra(): AnimalModel {
        val body = MeshBuilder().apply {
            barrel(Vec3(0f, 0.52f, 0f), 0.14f, 0.15f, 0.34f, bands = 11) { if (it % 2 == 0) white else black }
        }.build()
        val head = MeshBuilder().apply {
            limb(Vec3(0f, 0.58f, 0.27f), Vec3(0f, 0.8f, 0.42f), 0.085f, 0.065f, white)
            limb(Vec3(0f, 0.63f, 0.305f), Vec3(0f, 0.67f, 0.33f), 0.089f, 0.085f, black)
            limb(Vec3(0f, 0.72f, 0.365f), Vec3(0f, 0.76f, 0.39f), 0.078f, 0.074f, black)
            box(Vec3(-0.012f, 0.7f, 0.25f), Vec3(0.012f, 0.93f, 0.36f), black)
            box(Vec3(-0.06f, 0.76f, 0.38f), Vec3(0.06f, 0.88f, 0.6f), white)
            box(Vec3(-0.062f, 0.8f, 0.46f), Vec3(0.062f, 0.83f, 0.5f), black)
            box(Vec3(-0.05f, 0.76f, 0.58f), Vec3(0.05f, 0.84f, 0.66f), black)
            box(Vec3(-0.065f, 0.88f, 0.4f), Vec3(-0.03f, 0.96f, 0.43f), white)
            box(Vec3(0.03f, 0.88f, 0.4f), Vec3(0.065f, 0.96f, 0.43f), white)
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.6f, -0.33f), Vec3(0f, 0.38f, -0.42f), 0.02f, 0.015f, white, sides = 4)
            blob(Vec3(0f, 0.34f, -0.43f), Vec3(0.03f, 0.05f, 0.03f), black, null, rings = 1, sides = 4)
        }.build()
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.58f, 0.27f),
                AnimalPart(PartKind.Tail, tail, 0.6f, -0.33f),
            ) + legs(white, 0.085f, frontZ = 0.22f, backZ = -0.24f, height = 0.36f, thickness = 0.035f, hoof = black),
            centerHeight = 0.52f,
            shadowRadius = 0.42f,
            legHeight = 0.36f,
            headPitch = 1f,
            tailSwing = 0.3f,
        )
    }

    private fun buildGazelle(): AnimalModel {
        val tan = opaque(0xD7A262)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.36f, 0f), Vec3(0.075f, 0.085f, 0.2f), tan, null, rings = 3, sides = 6)
            blob(Vec3(0f, 0.31f, 0f), Vec3(0.068f, 0.05f, 0.18f), white, null, rings = 2, sides = 6)
            box(Vec3(-0.084f, 0.315f, -0.12f), Vec3(-0.07f, 0.345f, 0.13f), black)
            box(Vec3(0.07f, 0.315f, -0.12f), Vec3(0.084f, 0.345f, 0.13f), black)
            blob(Vec3(0f, 0.37f, -0.18f), Vec3(0.06f, 0.06f, 0.04f), white, null, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            limb(Vec3(0f, 0.4f, 0.15f), Vec3(0f, 0.6f, 0.24f), 0.04f, 0.03f, tan)
            box(Vec3(-0.035f, 0.57f, 0.2f), Vec3(0.035f, 0.64f, 0.33f), tan)
            box(Vec3(-0.025f, 0.57f, 0.32f), Vec3(0.025f, 0.61f, 0.37f), white)
            limb(Vec3(-0.02f, 0.64f, 0.23f), Vec3(-0.035f, 0.84f, 0.17f), 0.012f, 0.004f, black, sides = 4)
            limb(Vec3(0.02f, 0.64f, 0.23f), Vec3(0.035f, 0.84f, 0.17f), 0.012f, 0.004f, black, sides = 4)
            box(Vec3(-0.07f, 0.62f, 0.21f), Vec3(-0.035f, 0.65f, 0.24f), tan)
            box(Vec3(0.035f, 0.62f, 0.21f), Vec3(0.07f, 0.65f, 0.24f), tan)
        }.build()
        val tail = MeshBuilder().apply {
            box(Vec3(-0.012f, 0.3f, -0.24f), Vec3(0.012f, 0.38f, -0.2f), black)
        }.build()
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.4f, 0.15f),
                AnimalPart(PartKind.Tail, tail, 0.38f, -0.2f),
            ) + legs(tan, halfWidth = 0.05f, frontZ = 0.13f, backZ = -0.14f, height = 0.27f, thickness = 0.018f),
            centerHeight = 0.36f,
            shadowRadius = 0.26f,
            legHeight = 0.27f,
            headPitch = 1f,
            tailSwing = 0.5f,
        )
    }

    private fun buildDeer(antlers: Boolean): AnimalModel {
        val brown = opaque(0x9A6A42)
        val light = opaque(0xC9A57A)
        val dark = opaque(0x4A3526)
        val antler = opaque(0xD9C7A3)
        val random = Random(53)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.52f, 0f), Vec3(0.12f, 0.13f, 0.3f), brown, random, rings = 3, sides = 6)
            blob(Vec3(0f, 0.45f, 0.02f), Vec3(0.1f, 0.07f, 0.24f), light, null, rings = 2, sides = 6)
            blob(Vec3(0f, 0.54f, -0.27f), Vec3(0.085f, 0.09f, 0.05f), white, null, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            limb(Vec3(0f, 0.58f, 0.22f), Vec3(0f, 0.86f, 0.34f), 0.07f, 0.05f, brown)
            box(Vec3(-0.05f, 0.82f, 0.3f), Vec3(0.05f, 0.93f, 0.5f), brown)
            box(Vec3(-0.035f, 0.82f, 0.48f), Vec3(0.035f, 0.88f, 0.56f), dark)
            box(Vec3(-0.11f, 0.9f, 0.31f), Vec3(-0.05f, 0.94f, 0.35f), light)
            box(Vec3(0.05f, 0.9f, 0.31f), Vec3(0.11f, 0.94f, 0.35f), light)
            if (antlers) {
                for (side in listOf(-1f, 1f)) {
                    limb(Vec3(side * 0.03f, 0.93f, 0.33f), Vec3(side * 0.14f, 1.2f, 0.26f), 0.014f, 0.008f, antler, 4)
                    limb(Vec3(side * 0.08f, 1.05f, 0.3f), Vec3(side * 0.1f, 1.14f, 0.42f), 0.01f, 0.004f, antler, 4)
                    limb(Vec3(side * 0.12f, 1.15f, 0.27f), Vec3(side * 0.22f, 1.24f, 0.3f), 0.009f, 0.004f, antler, 4)
                }
            }
        }.build()
        val tail = MeshBuilder().apply {
            box(Vec3(-0.02f, 0.5f, -0.33f), Vec3(0.02f, 0.58f, -0.29f), white)
        }.build()
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.58f, 0.22f),
                AnimalPart(PartKind.Tail, tail, 0.58f, -0.29f),
            ) + legs(dark, halfWidth = 0.075f, frontZ = 0.2f, backZ = -0.22f, height = 0.4f, thickness = 0.028f),
            centerHeight = 0.52f,
            shadowRadius = 0.4f,
            legHeight = 0.4f,
            headPitch = 0.95f,
            tailSwing = 0.3f,
        )
    }

    private fun buildRabbit(): AnimalModel {
        val fur = opaque(0xA58B73)
        val light = opaque(0xD9C8B4)
        val random = Random(61)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.12f, -0.02f), Vec3(0.08f, 0.09f, 0.13f), fur, random, rings = 3, sides = 6)
        }.build()
        val head = MeshBuilder().apply {
            blob(Vec3(0f, 0.2f, 0.13f), Vec3(0.06f, 0.06f, 0.07f), fur, null, rings = 2, sides = 6)
            box(Vec3(-0.045f, 0.24f, 0.09f), Vec3(-0.015f, 0.42f, 0.12f), fur)
            box(Vec3(0.015f, 0.24f, 0.09f), Vec3(0.045f, 0.42f, 0.12f), fur)
            box(Vec3(-0.038f, 0.27f, 0.118f), Vec3(-0.022f, 0.4f, 0.124f), light)
            box(Vec3(0.022f, 0.27f, 0.118f), Vec3(0.038f, 0.4f, 0.124f), light)
            box(Vec3(-0.012f, 0.19f, 0.195f), Vec3(0.012f, 0.21f, 0.205f), black)
        }.build()
        val tail = MeshBuilder().apply {
            blob(Vec3(0f, 0.13f, -0.16f), Vec3(0.035f, 0.035f, 0.035f), white, null, rings = 1, sides = 5)
        }.build()
        val legColor = opaque(0x8C745F)
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.16f, 0.08f),
                AnimalPart(PartKind.Tail, tail, 0.13f, -0.14f),
            ) + legs(legColor, halfWidth = 0.05f, frontZ = 0.08f, backZ = -0.08f, height = 0.06f, thickness = 0.022f),
            centerHeight = 0.13f,
            shadowRadius = 0.16f,
            legHeight = 0.06f,
            headPitch = 0.6f,
            hop = 1f,
        )
    }

    private fun buildFox(): AnimalModel {
        val orange = opaque(0xD8672A)
        val dark = opaque(0x3A2A22)
        val random = Random(71)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.24f, 0f), Vec3(0.07f, 0.075f, 0.2f), orange, random, rings = 3, sides = 6)
            blob(Vec3(0f, 0.21f, 0.13f), Vec3(0.055f, 0.06f, 0.07f), white, null, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            box(Vec3(-0.06f, 0.25f, 0.17f), Vec3(0.06f, 0.36f, 0.3f), orange)
            box(Vec3(-0.03f, 0.25f, 0.3f), Vec3(0.03f, 0.31f, 0.41f), white)
            box(Vec3(-0.012f, 0.29f, 0.405f), Vec3(0.012f, 0.315f, 0.42f), dark)
            frustum(Vec3(-0.04f, 0.35f, 0.21f), 0.03f, 0f, 0.09f, 4, dark)
            frustum(Vec3(0.04f, 0.35f, 0.21f), 0.03f, 0f, 0.09f, 4, dark)
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.26f, -0.18f), Vec3(0f, 0.3f, -0.42f), 0.04f, 0.07f, orange, sides = 6)
            blob(Vec3(0f, 0.31f, -0.47f), Vec3(0.055f, 0.055f, 0.06f), white, null, rings = 2, sides = 5)
        }.build()
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.28f, 0.17f),
                AnimalPart(PartKind.Tail, tail, 0.26f, -0.18f),
            ) + legs(dark, halfWidth = 0.05f, frontZ = 0.12f, backZ = -0.13f, height = 0.15f, thickness = 0.022f),
            centerHeight = 0.24f,
            shadowRadius = 0.24f,
            legHeight = 0.15f,
            headPitch = 0.8f,
            tailRest = -0.25f,
            tailSwing = 0.1f,
        )
    }

    private fun buildCarcass(): Mesh = MeshBuilder().apply {
        val bone = opaque(0xEDE6D6)
        blob(Vec3(0f, 0.03f, 0f), Vec3(0.13f, 0.035f, 0.18f), opaque(0x8C3B32), null, rings = 1, sides = 6)
        box(Vec3(-0.015f, 0.03f, -0.16f), Vec3(0.015f, 0.07f, 0.16f), bone)
        for (z in listOf(-0.1f, 0f, 0.1f)) {
            box(Vec3(-0.1f, 0.05f, z - 0.012f), Vec3(0.1f, 0.075f, z + 0.012f), bone)
        }
    }.build()

    private fun legs(
        color: Int,
        halfWidth: Float,
        frontZ: Float,
        backZ: Float,
        height: Float,
        thickness: Float,
        hoof: Int? = null,
    ): List<AnimalPart> =
        listOf(
            Triple(PartKind.FrontLeftLeg, -halfWidth, frontZ),
            Triple(PartKind.FrontRightLeg, halfWidth, frontZ),
            Triple(PartKind.BackLeftLeg, -halfWidth, backZ),
            Triple(PartKind.BackRightLeg, halfWidth, backZ),
        ).map { (kind, x, z) ->
            val mesh = MeshBuilder().apply {
                box(Vec3(x - thickness, 0f, z - thickness), Vec3(x + thickness, height + 0.04f, z + thickness), color)
                if (hoof != null) {
                    val wide = thickness * 1.15f
                    box(Vec3(x - wide, 0f, z - wide), Vec3(x + wide, height * 0.16f, z + wide), hoof)
                    box(Vec3(x - wide, height * 0.45f, z - wide), Vec3(x + wide, height * 0.55f, z + wide), hoof)
                }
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
                val innerA = center + Vec3(cos(a) * inner, 0f, sin(a) * inner)
                val innerB = center + Vec3(cos(b) * inner, 0f, sin(b) * inner)
                quad(innerA, outerA, outerB, innerB, color)
            }
        }
    }.build()
}
