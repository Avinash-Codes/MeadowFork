package com.avinash.meadowfork.scene

import com.avinash.meadowfork.simulation.Animal
import com.avinash.meadowfork.simulation.AnimalId
import com.avinash.meadowfork.simulation.DeathCause
import com.avinash.meadowfork.simulation.Snapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object AnimalMotion {
    private const val STRIDES_PER_DAY = 6f

    fun poses(from: Snapshot, to: Snapshot?, fraction: Float): List<AnimalPose> {
        val t = if (to == null) 0f else fraction.coerceIn(0f, 1f)
        val next = to?.world?.let { (it.sheep + it.wolves).associateBy(Animal::id) }.orEmpty()
        val hunters = to?.activity?.deaths?.values?.mapNotNull { it.predator }?.toSet().orEmpty()
        val poses = ArrayList<AnimalPose>(from.world.sheep.size + from.world.wolves.size + 16)
        for (animal in from.world.sheep + from.world.wolves) {
            val death = to?.activity?.deaths?.get(animal.id)
            val target = next[animal.id]
            val endTile = target?.tile ?: death?.tile ?: animal.tile
            val hunting = animal.id in hunters
            val progress = if (hunting) smooth((t - 0.05f) / 0.5f) else smooth((t - 0.08f) / 0.62f)
            val moved = endTile != animal.tile
            val startX = worldX(animal.tile, animal.id)
            val startZ = worldZ(animal.tile, animal.id)
            val endX = worldX(endTile, animal.id)
            val endZ = worldZ(endTile, animal.id)
            val grazedBefore = animal.id in from.activity.grazed
            val grazesNext = to != null && animal.id in to.activity.grazed
            val walking = moved && t > 0.06f && t < 0.72f
            val fallen = when (death?.cause) {
                DeathCause.Eaten -> smooth((t - 0.62f) / 0.15f)
                DeathCause.Starved -> smooth((t - 0.45f) / 0.3f)
                null -> 0f
            }
            val alpha = when (death?.cause) {
                DeathCause.Eaten -> 1f - smooth((t - 0.8f) / 0.2f)
                DeathCause.Starved -> 1f - smooth((t - 0.75f) / 0.25f)
                null -> 1f
            }
            val x = lerp(startX, endX, progress)
            val z = lerp(startZ, endZ, progress)
            poses += AnimalPose(
                key = animal.id,
                model = AnimalModels.of(animal.species),
                seed = animal.id.path.last(),
                x = x,
                y = MeadowSpace.height(x, z),
                z = z,
                headingX = if (moved) endX - startX else 0f,
                headingZ = if (moved) endZ - startZ else 0f,
                gait = if (walking) (if (hunting) 2f else 1f) else 0f,
                stridePhase = progress * PI.toFloat() * STRIDES_PER_DAY,
                headDown = maxOf(
                    if (grazedBefore) 1f - smooth(t / 0.18f) else 0f,
                    if (grazesNext) smooth((t - 0.66f) / 0.2f) else 0f,
                    if (hunting) bump(t, 0.5f, 0.8f) * 0.7f else 0f,
                ),
                fallen = fallen,
                alpha = alpha,
            )
        }
        if (to != null) {
            for (id in to.activity.born) {
                val newborn = next[id] ?: continue
                val appear = smooth((t - 0.3f) / 0.25f)
                if (appear <= 0f) continue
                val x = worldX(newborn.tile, id)
                val z = worldZ(newborn.tile, id)
                poses += AnimalPose(
                    key = id,
                    model = AnimalModels.of(newborn.species),
                    seed = id.path.last(),
                    x = x,
                    y = MeadowSpace.height(x, z),
                    z = z,
                    headingX = 0f,
                    headingZ = 0f,
                    gait = 0f,
                    stridePhase = 0f,
                    headDown = 0f,
                    scale = 0.3f + 0.7f * smooth((t - 0.3f) / 0.7f),
                    alpha = appear,
                )
            }
        }
        return poses
    }

    fun worldX(tile: Int, id: AnimalId): Float = MeadowSpace.tileX(tile) + cos(angleOf(id)) * radiusOf(id)

    fun worldZ(tile: Int, id: AnimalId): Float = MeadowSpace.tileZ(tile) + sin(angleOf(id)) * radiusOf(id)

    private fun hashOf(id: AnimalId) = id.path.fold(17) { acc, part -> acc * 31 + part } and 0x7FFFFFFF

    private fun angleOf(id: AnimalId) = (hashOf(id) % 1024) / 1024f * 2f * PI.toFloat()

    private fun radiusOf(id: AnimalId) = 0.12f + ((hashOf(id) / 1024) % 256) / 255f * 0.2f

    private fun lerp(from: Float, to: Float, amount: Float) = from + (to - from) * amount

    private fun smooth(value: Float): Float {
        val clamped = value.coerceIn(0f, 1f)
        return clamped * clamped * (3f - 2f * clamped)
    }

    private fun bump(t: Float, start: Float, end: Float): Float {
        val middle = (start + end) / 2f
        return if (t < middle) smooth((t - start) / (middle - start)) else 1f - smooth((t - middle) / (end - middle))
    }
}
