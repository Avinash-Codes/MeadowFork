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
    val rest: RestStyle = RestStyle.Lie,
)

enum class RestStyle { Lie, Sphinx, Stand }

private class LegStyle(
    val color: Int,
    val halfWidth: Float,
    val frontZ: Float,
    val backZ: Float,
    val height: Float,
    val thickness: Float,
    val foot: Int? = null,
    val band: Int? = null,
    val hock: Float = 0.5f,
)

object AnimalModels {
    private val white = opaque(0xF4F0E6)
    private val black = opaque(0x26231F)
    private val eye = opaque(0x1A1612)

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

    val shadow: Mesh = softDisc(0x5A1A120A)
    val selectionRing: Mesh = disc(opaque(0xFFD54A) and 0xE6FFFFFF.toInt(), inner = 0.78f)
    val selectionPin: Mesh = pin(opaque(0xFFE07A), opaque(0xE9A23B))
    val locatePin: Mesh = pin(opaque(0xFFFFFF), opaque(0x9FC7D9))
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
        val wool = opaque(0xF2EEE4)
        val face = opaque(0x3A3330)
        val random = Random(11)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.28f, 0f), Vec3(0.17f, 0.145f, 0.24f), wool, random, rings = 3, sides = 7)
            blob(Vec3(0f, 0.4f, 0.03f), Vec3(0.11f, 0.06f, 0.14f), wool, random, rings = 2, sides = 6)
            blob(Vec3(0f, 0.31f, 0.18f), Vec3(0.1f, 0.1f, 0.08f), wool, random, rings = 2, sides = 6)
        }.build()
        val head = MeshBuilder().apply {
            blob(Vec3(0f, 0.33f, 0.27f), Vec3(0.058f, 0.065f, 0.085f), face, null, rings = 2, sides = 6)
            blob(Vec3(0f, 0.385f, 0.24f), Vec3(0.07f, 0.04f, 0.06f), wool, null, rings = 2, sides = 6)
            box(Vec3(-0.13f, 0.34f, 0.23f), Vec3(-0.05f, 0.365f, 0.26f), face)
            box(Vec3(0.05f, 0.34f, 0.23f), Vec3(0.13f, 0.365f, 0.26f), face)
            eyes(Vec3(0f, 0.35f, 0.31f), 0.05f)
        }.build()
        val legs = legs(
            LegStyle(face, halfWidth = 0.08f, frontZ = 0.13f, backZ = -0.13f, height = 0.17f, thickness = 0.026f),
        )
        return AnimalModel(
            parts = listOf(AnimalPart(PartKind.Body, body, 0f, 0f), AnimalPart(PartKind.Head, head, 0.3f, 0.2f)) + legs,
            centerHeight = 0.27f,
            shadowRadius = 0.26f,
            legHeight = 0.17f,
            headPitch = 1.4f,
        )
    }

    private fun buildWolf(): AnimalModel {
        val fur = opaque(0x7D848C)
        val pale = opaque(0xC9CDD1)
        val dark = opaque(0x4A4F55)
        val random = Random(23)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.38f, -0.03f), Vec3(0.11f, 0.115f, 0.28f), fur, random, rings = 3, sides = 7)
            blob(Vec3(0f, 0.41f, 0.12f), Vec3(0.12f, 0.13f, 0.14f), fur, random, rings = 2, sides = 6)
            blob(Vec3(0f, 0.34f, 0.18f), Vec3(0.085f, 0.1f, 0.09f), pale, random, rings = 2, sides = 6)
            blob(Vec3(0f, 0.45f, -0.04f), Vec3(0.06f, 0.035f, 0.2f), dark, random, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            blob(Vec3(0f, 0.48f, 0.3f), Vec3(0.08f, 0.075f, 0.085f), fur, null, rings = 2, sides = 7)
            limb(Vec3(0f, 0.46f, 0.34f), Vec3(0f, 0.435f, 0.49f), 0.045f, 0.022f, pale, sides = 5)
            blob(Vec3(0f, 0.445f, 0.49f), Vec3(0.017f, 0.014f, 0.014f), black, null, rings = 1, sides = 4)
            frustum(Vec3(-0.045f, 0.53f, 0.28f), 0.032f, 0f, 0.09f, 4, dark)
            frustum(Vec3(0.045f, 0.53f, 0.28f), 0.032f, 0f, 0.09f, 4, dark)
            eyes(Vec3(0f, 0.5f, 0.375f), 0.042f, opaque(0xE9B23C))
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.41f, -0.27f), Vec3(0f, 0.3f, -0.45f), 0.03f, 0.055f, fur, sides = 6, caps = false)
            limb(Vec3(0f, 0.3f, -0.45f), Vec3(0f, 0.22f, -0.55f), 0.055f, 0.02f, dark, sides = 6, caps = false)
        }.build()
        val legs = legs(
            LegStyle(
                fur,
                halfWidth = 0.065f,
                frontZ = 0.18f,
                backZ = -0.18f,
                height = 0.28f,
                thickness = 0.03f,
                foot = dark,
            ),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.43f, 0.24f),
                AnimalPart(PartKind.Tail, tail, 0.41f, -0.27f),
            ) + legs,
            centerHeight = 0.36f,
            shadowRadius = 0.32f,
            legHeight = 0.28f,
            headPitch = 1.3f,
            tailRest = -0.3f,
            tailSwing = 0.12f,
            rest = RestStyle.Sphinx,
        )
    }

    private fun buildLion(mane: Boolean): AnimalModel {
        val tan = opaque(0xC99A52)
        val pale = opaque(0xE2C287)
        val maneColor = opaque(0x7A4520)
        val dark = opaque(0x4E331C)
        val random = Random(31)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.43f, -0.04f), Vec3(0.135f, 0.14f, 0.34f), tan, random, rings = 3, sides = 7)
            blob(Vec3(0f, 0.46f, 0.15f), Vec3(0.15f, 0.16f, 0.15f), tan, random, rings = 2, sides = 7)
            blob(Vec3(0f, 0.36f, 0.04f), Vec3(0.1f, 0.07f, 0.24f), pale, random, rings = 2, sides = 6)
            if (mane) blob(Vec3(0f, 0.43f, 0.2f), Vec3(0.13f, 0.15f, 0.11f), maneColor, random, rings = 2, sides = 6)
        }.build()
        val head = MeshBuilder().apply {
            if (mane) {
                blob(Vec3(0f, 0.57f, 0.3f), Vec3(0.21f, 0.22f, 0.15f), maneColor, random, rings = 3, sides = 8)
                blob(Vec3(0f, 0.49f, 0.33f), Vec3(0.15f, 0.12f, 0.1f), dark, random, rings = 2, sides = 6)
            }
            blob(Vec3(0f, 0.57f, 0.4f), Vec3(0.1f, 0.095f, 0.1f), tan, null, rings = 3, sides = 7)
            blob(Vec3(0f, 0.53f, 0.49f), Vec3(0.062f, 0.05f, 0.06f), pale, null, rings = 2, sides = 6)
            blob(Vec3(0f, 0.555f, 0.545f), Vec3(0.022f, 0.015f, 0.012f), dark, null, rings = 1, sides = 4)
            val ear = if (mane) maneColor else tan
            blob(Vec3(-0.075f, 0.655f, 0.37f), Vec3(0.03f, 0.03f, 0.015f), ear, null, rings = 1, sides = 5)
            blob(Vec3(0.075f, 0.655f, 0.37f), Vec3(0.03f, 0.03f, 0.015f), ear, null, rings = 1, sides = 5)
            eyes(Vec3(0f, 0.6f, 0.48f), 0.045f, opaque(0x6B4A1A))
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.45f, -0.35f), Vec3(0f, 0.32f, -0.58f), 0.024f, 0.016f, tan, sides = 4, caps = false)
            blob(Vec3(0f, 0.3f, -0.61f), Vec3(0.035f, 0.045f, 0.045f), dark, null, rings = 1, sides = 5)
        }.build()
        val legs = legs(
            LegStyle(
                tan,
                halfWidth = 0.085f,
                frontZ = 0.2f,
                backZ = -0.24f,
                height = 0.3f,
                thickness = 0.042f,
                foot = pale,
            ),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.5f, 0.28f),
                AnimalPart(PartKind.Tail, tail, 0.45f, -0.35f),
            ) + legs,
            centerHeight = 0.43f,
            shadowRadius = 0.42f,
            legHeight = 0.3f,
            headPitch = 1.4f,
            tailSwing = 0.15f,
            rest = RestStyle.Sphinx,
        )
    }

    private fun buildElephant(): AnimalModel {
        val grey = opaque(0x8E9097)
        val dark = opaque(0x787A82)
        val ear = opaque(0x83868E)
        val tusk = opaque(0xF1EBD6)
        val random = Random(41)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.8f, -0.06f), Vec3(0.36f, 0.36f, 0.55f), grey, random, rings = 3, sides = 8)
            blob(Vec3(0f, 0.95f, 0.22f), Vec3(0.3f, 0.26f, 0.24f), grey, random, rings = 2, sides = 7)
        }.build()
        val head = MeshBuilder().apply {
            blob(Vec3(0f, 0.95f, 0.55f), Vec3(0.23f, 0.25f, 0.2f), grey, random, rings = 3, sides = 7)
            blob(Vec3(0f, 1.1f, 0.5f), Vec3(0.17f, 0.12f, 0.15f), grey, null, rings = 2, sides = 6)
            blob(Vec3(-0.3f, 0.9f, 0.42f), Vec3(0.045f, 0.27f, 0.21f), ear, random, rings = 2, sides = 6)
            blob(Vec3(0.3f, 0.9f, 0.42f), Vec3(0.045f, 0.27f, 0.21f), ear, random, rings = 2, sides = 6)
            for (side in listOf(-1f, 1f)) {
                limb(Vec3(side * 0.11f, 0.76f, 0.68f), Vec3(side * 0.14f, 0.6f, 0.84f), 0.032f, 0.022f, tusk, sides = 4)
                limb(Vec3(side * 0.14f, 0.6f, 0.84f), Vec3(side * 0.12f, 0.64f, 0.96f), 0.022f, 0.006f, tusk, sides = 4)
            }
            eyes(Vec3(0f, 0.99f, 0.7f), 0.15f)
        }.build()
        val trunk = MeshBuilder().apply {
            limb(Vec3(0f, 0.86f, 0.72f), Vec3(0f, 0.62f, 0.86f), 0.1f, 0.078f, grey, sides = 6, caps = false)
            limb(Vec3(0f, 0.62f, 0.86f), Vec3(0f, 0.38f, 0.88f), 0.078f, 0.06f, grey, sides = 6, caps = false)
            limb(Vec3(0f, 0.38f, 0.88f), Vec3(0f, 0.16f, 0.83f), 0.06f, 0.045f, dark, sides = 6)
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.88f, -0.58f), Vec3(0f, 0.52f, -0.66f), 0.022f, 0.014f, dark, sides = 4, caps = false)
            blob(Vec3(0f, 0.5f, -0.665f), Vec3(0.02f, 0.04f, 0.02f), black, null, rings = 1, sides = 4)
        }.build()
        val legs = legs(
            LegStyle(
                grey,
                halfWidth = 0.2f,
                frontZ = 0.3f,
                backZ = -0.36f,
                height = 0.54f,
                thickness = 0.095f,
                foot = opaque(0xB9B4A8),
                hock = 0f,
            ),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.88f, 0.4f),
                AnimalPart(PartKind.Trunk, trunk, 0.86f, 0.72f),
                AnimalPart(PartKind.Tail, tail, 0.88f, -0.58f),
            ) + legs,
            centerHeight = 0.82f,
            shadowRadius = 0.8f,
            legHeight = 0.54f,
            headPitch = 0.12f,
            tailSwing = 0.2f,
            rest = RestStyle.Stand,
        )
    }

    private fun buildZebra(): AnimalModel {
        val body = MeshBuilder().apply {
            barrel(Vec3(0f, 0.53f, 0f), 0.14f, 0.155f, 0.34f, bands = 11, sides = 7) {
                if (it % 2 == 0) white else black
            }
            blob(Vec3(0f, 0.5f, -0.3f), Vec3(0.12f, 0.12f, 0.08f), white, null, rings = 2, sides = 6)
        }.build()
        val head = MeshBuilder().apply {
            limb(Vec3(0f, 0.6f, 0.27f), Vec3(0f, 0.68f, 0.33f), 0.09f, 0.085f, white, sides = 6, caps = false)
            limb(Vec3(0f, 0.68f, 0.33f), Vec3(0f, 0.72f, 0.36f), 0.085f, 0.08f, black, sides = 6, caps = false)
            limb(Vec3(0f, 0.72f, 0.36f), Vec3(0f, 0.8f, 0.42f), 0.08f, 0.068f, white, sides = 6, caps = false)
            limb(Vec3(0f, 0.66f, 0.23f), Vec3(0f, 0.9f, 0.39f), 0.022f, 0.016f, black, sides = 4)
            box(Vec3(-0.058f, 0.77f, 0.38f), Vec3(0.058f, 0.88f, 0.6f), white)
            box(Vec3(-0.06f, 0.8f, 0.45f), Vec3(0.06f, 0.83f, 0.49f), black)
            blob(Vec3(0f, 0.795f, 0.62f), Vec3(0.052f, 0.045f, 0.05f), black, null, rings = 2, sides = 5)
            frustum(Vec3(-0.04f, 0.88f, 0.41f), 0.028f, 0f, 0.1f, 4, white)
            frustum(Vec3(0.04f, 0.88f, 0.41f), 0.028f, 0f, 0.1f, 4, white)
            eyes(Vec3(0f, 0.86f, 0.47f), 0.06f)
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.62f, -0.34f), Vec3(0f, 0.4f, -0.43f), 0.02f, 0.014f, white, sides = 4, caps = false)
            blob(Vec3(0f, 0.36f, -0.44f), Vec3(0.03f, 0.055f, 0.03f), black, null, rings = 1, sides = 4)
        }.build()
        val legs = legs(
            LegStyle(
                white,
                halfWidth = 0.085f,
                frontZ = 0.22f,
                backZ = -0.24f,
                height = 0.37f,
                thickness = 0.032f,
                foot = black,
                band = black,
            ),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.6f, 0.27f),
                AnimalPart(PartKind.Tail, tail, 0.62f, -0.34f),
            ) + legs,
            centerHeight = 0.53f,
            shadowRadius = 0.42f,
            legHeight = 0.37f,
            headPitch = 1.6f,
            tailSwing = 0.3f,
            rest = RestStyle.Stand,
        )
    }

    private fun buildGazelle(): AnimalModel {
        val tan = opaque(0xD8A060)
        val horn = opaque(0x3A2F25)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.37f, 0f), Vec3(0.075f, 0.085f, 0.2f), tan, null, rings = 3, sides = 7)
            blob(Vec3(0f, 0.32f, 0f), Vec3(0.066f, 0.05f, 0.17f), white, null, rings = 2, sides = 6)
            box(Vec3(-0.08f, 0.325f, -0.12f), Vec3(-0.067f, 0.355f, 0.13f), black)
            box(Vec3(0.067f, 0.325f, -0.12f), Vec3(0.08f, 0.355f, 0.13f), black)
            blob(Vec3(0f, 0.38f, -0.18f), Vec3(0.06f, 0.06f, 0.04f), white, null, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            limb(Vec3(0f, 0.41f, 0.15f), Vec3(0f, 0.6f, 0.24f), 0.038f, 0.028f, tan, sides = 5, caps = false)
            blob(Vec3(0f, 0.61f, 0.26f), Vec3(0.036f, 0.04f, 0.05f), tan, null, rings = 2, sides = 6)
            limb(Vec3(0f, 0.6f, 0.29f), Vec3(0f, 0.575f, 0.37f), 0.028f, 0.016f, white, sides = 5)
            box(Vec3(-0.031f, 0.6f, 0.27f), Vec3(-0.026f, 0.625f, 0.35f), black)
            box(Vec3(0.026f, 0.6f, 0.27f), Vec3(0.031f, 0.625f, 0.35f), black)
            for (side in listOf(-1f, 1f)) {
                limb(
                    Vec3(side * 0.018f, 0.645f, 0.25f),
                    Vec3(side * 0.04f, 0.75f, 0.2f),
                    0.011f,
                    0.008f,
                    horn,
                    sides = 4,
                    caps = false,
                )
                tine(Vec3(side * 0.04f, 0.75f, 0.2f), Vec3(side * 0.03f, 0.83f, 0.23f), 0.008f, 0.003f, horn)
                box(Vec3(side * 0.035f - 0.022f, 0.63f, 0.21f), Vec3(side * 0.035f + 0.022f, 0.66f, 0.24f), tan)
            }
            eyes(Vec3(0f, 0.625f, 0.285f), 0.035f)
        }.build()
        val tail = MeshBuilder().apply {
            box(Vec3(-0.012f, 0.3f, -0.24f), Vec3(0.012f, 0.39f, -0.2f), black)
        }.build()
        val legs = legs(
            LegStyle(
                tan,
                halfWidth = 0.048f,
                frontZ = 0.13f,
                backZ = -0.14f,
                height = 0.28f,
                thickness = 0.016f,
                foot = horn,
            ),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.41f, 0.15f),
                AnimalPart(PartKind.Tail, tail, 0.39f, -0.2f),
            ) + legs,
            centerHeight = 0.37f,
            shadowRadius = 0.26f,
            legHeight = 0.28f,
            headPitch = 1.55f,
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
            blob(Vec3(0f, 0.53f, 0f), Vec3(0.12f, 0.13f, 0.3f), brown, random, rings = 3, sides = 7)
            blob(Vec3(0f, 0.46f, 0.02f), Vec3(0.1f, 0.07f, 0.24f), light, null, rings = 2, sides = 6)
            blob(Vec3(0f, 0.55f, -0.27f), Vec3(0.085f, 0.09f, 0.05f), opaque(0xE9DCC2), null, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            limb(Vec3(0f, 0.58f, 0.22f), Vec3(0f, 0.85f, 0.34f), 0.07f, 0.048f, brown, sides = 6, caps = false)
            blob(Vec3(0f, 0.87f, 0.38f), Vec3(0.055f, 0.058f, 0.075f), brown, null, rings = 2, sides = 6)
            limb(Vec3(0f, 0.86f, 0.42f), Vec3(0f, 0.83f, 0.53f), 0.042f, 0.026f, brown, sides = 5)
            blob(Vec3(0f, 0.835f, 0.53f), Vec3(0.022f, 0.018f, 0.014f), dark, null, rings = 1, sides = 4)
            blob(Vec3(-0.085f, 0.93f, 0.34f), Vec3(0.045f, 0.022f, 0.02f), light, null, rings = 1, sides = 5)
            blob(Vec3(0.085f, 0.93f, 0.34f), Vec3(0.045f, 0.022f, 0.02f), light, null, rings = 1, sides = 5)
            eyes(Vec3(0f, 0.9f, 0.42f), 0.05f)
            if (antlers) {
                for (side in listOf(-1f, 1f)) {
                    tine(Vec3(side * 0.03f, 0.93f, 0.36f), Vec3(side * 0.14f, 1.2f, 0.28f), 0.014f, 0.008f, antler)
                    tine(Vec3(side * 0.08f, 1.05f, 0.32f), Vec3(side * 0.1f, 1.14f, 0.44f), 0.01f, 0.004f, antler)
                    tine(Vec3(side * 0.12f, 1.15f, 0.29f), Vec3(side * 0.22f, 1.24f, 0.32f), 0.009f, 0.004f, antler)
                    tine(Vec3(side * 0.13f, 1.17f, 0.28f), Vec3(side * 0.12f, 1.29f, 0.22f), 0.008f, 0.003f, antler)
                }
            }
        }.build()
        val tail = MeshBuilder().apply {
            box(Vec3(-0.02f, 0.5f, -0.33f), Vec3(0.02f, 0.58f, -0.29f), white)
        }.build()
        val legs = legs(
            LegStyle(
                brown,
                halfWidth = 0.072f,
                frontZ = 0.2f,
                backZ = -0.22f,
                height = 0.41f,
                thickness = 0.026f,
                foot = dark,
            ),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.58f, 0.22f),
                AnimalPart(PartKind.Tail, tail, 0.58f, -0.29f),
            ) + legs,
            centerHeight = 0.53f,
            shadowRadius = 0.4f,
            legHeight = 0.41f,
            headPitch = 1.9f,
            tailSwing = 0.3f,
        )
    }

    private fun buildRabbit(): AnimalModel {
        val fur = opaque(0xA88C72)
        val light = opaque(0xDCCBB6)
        val inner = opaque(0xE3B7A8)
        val random = Random(61)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.13f, -0.02f), Vec3(0.08f, 0.09f, 0.13f), fur, random, rings = 3, sides = 7)
            blob(Vec3(-0.06f, 0.1f, -0.07f), Vec3(0.035f, 0.06f, 0.07f), fur, null, rings = 2, sides = 5)
            blob(Vec3(0.06f, 0.1f, -0.07f), Vec3(0.035f, 0.06f, 0.07f), fur, null, rings = 2, sides = 5)
            blob(Vec3(0f, 0.1f, 0.04f), Vec3(0.055f, 0.05f, 0.07f), light, null, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            blob(Vec3(0f, 0.2f, 0.13f), Vec3(0.058f, 0.058f, 0.068f), fur, null, rings = 2, sides = 6)
            for (side in listOf(-1f, 1f)) {
                limb(Vec3(side * 0.025f, 0.24f, 0.11f), Vec3(side * 0.04f, 0.42f, 0.08f), 0.02f, 0.014f, fur, sides = 4)
                limb(
                    Vec3(side * 0.026f, 0.26f, 0.124f),
                    Vec3(side * 0.04f, 0.39f, 0.1f),
                    0.01f,
                    0.007f,
                    inner,
                    sides = 3,
                )
            }
            blob(Vec3(0f, 0.19f, 0.195f), Vec3(0.012f, 0.01f, 0.008f), opaque(0xD48B8B), null, rings = 1, sides = 4)
            eyes(Vec3(0f, 0.215f, 0.17f), 0.04f)
        }.build()
        val tail = MeshBuilder().apply {
            blob(Vec3(0f, 0.14f, -0.16f), Vec3(0.035f, 0.035f, 0.035f), white, null, rings = 1, sides = 5)
        }.build()
        val legs = legs(
            LegStyle(
                opaque(0x8C745F),
                halfWidth = 0.045f,
                frontZ = 0.08f,
                backZ = -0.08f,
                height = 0.06f,
                thickness = 0.02f,
            ),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.16f, 0.08f),
                AnimalPart(PartKind.Tail, tail, 0.14f, -0.14f),
            ) + legs,
            centerHeight = 0.13f,
            shadowRadius = 0.16f,
            legHeight = 0.06f,
            headPitch = 0.7f,
            hop = 1f,
        )
    }

    private fun buildFox(): AnimalModel {
        val orange = opaque(0xD8672A)
        val dark = opaque(0x2E211B)
        val random = Random(71)
        val body = MeshBuilder().apply {
            blob(Vec3(0f, 0.25f, 0f), Vec3(0.07f, 0.075f, 0.2f), orange, random, rings = 3, sides = 7)
            blob(Vec3(0f, 0.22f, 0.13f), Vec3(0.055f, 0.06f, 0.07f), white, null, rings = 2, sides = 5)
        }.build()
        val head = MeshBuilder().apply {
            blob(Vec3(0f, 0.3f, 0.22f), Vec3(0.062f, 0.055f, 0.06f), orange, null, rings = 2, sides = 6)
            limb(Vec3(0f, 0.29f, 0.25f), Vec3(0f, 0.275f, 0.38f), 0.034f, 0.015f, orange, sides = 5)
            blob(Vec3(0f, 0.262f, 0.3f), Vec3(0.03f, 0.018f, 0.06f), white, null, rings = 1, sides = 5)
            blob(Vec3(0f, 0.275f, 0.38f), Vec3(0.012f, 0.01f, 0.01f), dark, null, rings = 1, sides = 4)
            frustum(Vec3(-0.038f, 0.34f, 0.2f), 0.03f, 0f, 0.09f, 4, dark)
            frustum(Vec3(0.038f, 0.34f, 0.2f), 0.03f, 0f, 0.09f, 4, dark)
            eyes(Vec3(0f, 0.315f, 0.265f), 0.035f, opaque(0xD9A21E))
        }.build()
        val tail = MeshBuilder().apply {
            limb(Vec3(0f, 0.27f, -0.18f), Vec3(0f, 0.27f, -0.36f), 0.035f, 0.07f, orange, sides = 6, caps = false)
            limb(Vec3(0f, 0.27f, -0.36f), Vec3(0f, 0.28f, -0.46f), 0.07f, 0.055f, orange, sides = 6, caps = false)
            blob(Vec3(0f, 0.285f, -0.49f), Vec3(0.055f, 0.055f, 0.06f), white, null, rings = 2, sides = 5)
        }.build()
        val legs = legs(
            LegStyle(dark, halfWidth = 0.048f, frontZ = 0.12f, backZ = -0.13f, height = 0.16f, thickness = 0.02f),
        )
        return AnimalModel(
            parts = listOf(
                AnimalPart(PartKind.Body, body, 0f, 0f),
                AnimalPart(PartKind.Head, head, 0.28f, 0.17f),
                AnimalPart(PartKind.Tail, tail, 0.27f, -0.18f),
            ) + legs,
            centerHeight = 0.25f,
            shadowRadius = 0.24f,
            legHeight = 0.16f,
            headPitch = 1.4f,
            tailRest = -0.2f,
            tailSwing = 0.1f,
            rest = RestStyle.Sphinx,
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

    private fun MeshBuilder.tine(from: Vec3, to: Vec3, fromRadius: Float, toRadius: Float, color: Int) =
        limb(from, to, fromRadius, toRadius, color, sides = 4, caps = false)

    private fun MeshBuilder.eyes(center: Vec3, spread: Float, color: Int = eye) {
        for (side in listOf(-1f, 1f)) {
            blob(
                Vec3(center.x + side * spread, center.y, center.z),
                Vec3(0.012f, 0.012f, 0.008f),
                color,
                null,
                rings = 1,
                sides = 4,
            )
        }
    }

    private fun legs(style: LegStyle): List<AnimalPart> =
        listOf(
            Triple(PartKind.FrontLeftLeg, -style.halfWidth, style.frontZ),
            Triple(PartKind.FrontRightLeg, style.halfWidth, style.frontZ),
            Triple(PartKind.BackLeftLeg, -style.halfWidth, style.backZ),
            Triple(PartKind.BackRightLeg, style.halfWidth, style.backZ),
        ).map { (kind, x, z) ->
            val back = kind == PartKind.BackLeftLeg || kind == PartKind.BackRightLeg
            val height = style.height
            val thick = style.thickness
            val bend = if (back) thick * style.hock * 1.6f else 0f
            val top = Vec3(x, height + 0.04f, z)
            val knee = Vec3(x, height * 0.48f, z - bend)
            val ankle = Vec3(x, height * 0.1f, z)
            val mesh = MeshBuilder().apply {
                limb(top, knee, thick * 1.35f, thick * 0.85f, style.color, sides = 4, caps = false)
                limb(knee, ankle, thick * 0.85f, thick * 0.72f, style.color, sides = 4, caps = false)
                style.band?.let {
                    limb(
                        Vec3(x, height * 0.62f, z - bend * 0.7f),
                        knee,
                        thick,
                        thick * 0.9f,
                        it,
                        sides = 4,
                        caps = false,
                    )
                }
                limb(
                    ankle,
                    Vec3(x, 0f, z + thick * 0.2f),
                    thick * 0.78f,
                    thick * 0.95f,
                    style.foot ?: style.color,
                    sides = 4,
                    caps = false,
                )
            }.build()
            AnimalPart(kind, mesh, height, z)
        }

    private fun softDisc(color: Int, sides: Int = 14): Mesh = MeshBuilder().apply {
        val center = Vec3(0f, 0.02f, 0f)
        val clear = color and 0xFFFFFF
        for (index in 0 until sides) {
            val a = 2f * PI.toFloat() * index / sides
            val b = 2f * PI.toFloat() * (index + 1) / sides
            triangle(
                center,
                center + Vec3(cos(b), 0f, sin(b) * 0.8f),
                center + Vec3(cos(a), 0f, sin(a) * 0.8f),
                color,
                clear,
                clear,
            )
        }
    }.build()

    private fun pin(top: Int, bottom: Int): Mesh = MeshBuilder().apply {
        val tip = Vec3(0f, 0f, 0f)
        val crown = Vec3(0f, 0.32f, 0f)
        val sides = 4
        for (index in 0 until sides) {
            val a = 2f * PI.toFloat() * index / sides
            val b = 2f * PI.toFloat() * (index + 1) / sides
            val ra = Vec3(cos(a) * 0.13f, 0.2f, sin(a) * 0.13f)
            val rb = Vec3(cos(b) * 0.13f, 0.2f, sin(b) * 0.13f)
            val shade = if (index % 2 == 0) 1f else 0.82f
            triangle(tip, rb, ra, scaled(bottom, shade))
            triangle(crown, ra, rb, scaled(top, shade))
        }
    }.build()

    private fun scaled(color: Int, amount: Float): Int {
        fun channel(shift: Int) = (((color shr shift) and 255) * amount).toInt()
        return opaque((channel(16) shl 16) or (channel(8) shl 8) or channel(0))
    }

    private fun disc(color: Int, inner: Float, sides: Int = 14): Mesh = MeshBuilder().apply {
        val center = Vec3(0f, 0.02f, 0f)
        for (index in 0 until sides) {
            val a = 2f * PI.toFloat() * index / sides
            val b = 2f * PI.toFloat() * (index + 1) / sides
            val outerA = center + Vec3(cos(a), 0f, sin(a))
            val outerB = center + Vec3(cos(b), 0f, sin(b))
            val innerA = center + Vec3(cos(a) * inner, 0f, sin(a) * inner)
            val innerB = center + Vec3(cos(b) * inner, 0f, sin(b) * inner)
            quad(innerA, outerA, outerB, innerB, color)
        }
    }.build()
}
