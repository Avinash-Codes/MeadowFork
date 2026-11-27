package com.avinash.meadowfork.ecology

import com.avinash.meadowfork.ecology.Eco.CELL
import com.avinash.meadowfork.simulation.KeyedRandom
import kotlin.math.abs

object Hunt {
    private const val STRIKE_RANGE = 700
    private const val ALLY_RANGE = 3 * CELL
    private const val DEFENDER_RANGE = 2500
    private const val EDIBLE_PERCENT = 60

    fun canHunt(predator: Traits, prey: Traits, preyMassGrams: Int): Boolean {
        val hunting = predator.hunting ?: return false
        if (prey.id == predator.id) return false
        if (prey.hunting != null && prey.adultMassGrams.toLong() * 4 >= predator.adultMassGrams) return false
        return preyMassGrams in hunting.minPreyGrams..hunting.maxPreyGrams
    }

    fun everHunts(predator: Traits, prey: Traits): Boolean =
        canHunt(predator, prey, prey.adultMassGrams) || canHunt(predator, prey, prey.birthMassGrams) ||
            canHunt(predator, prey, (prey.adultMassGrams + prey.birthMassGrams) / 2)

    fun isHunter(animal: Animal, day: Int): Boolean {
        val hunting = animal.species.hunting ?: return false
        return animal.growthPermille(day) >= hunting.huntFromAgePercent * 10
    }

    fun preference(hunting: Hunting, preyMassGrams: Int): Int {
        val gap = abs(preyMassGrams - hunting.preferredPreyGrams).toLong() * 100 / hunting.preferredPreyGrams
        return (100 - gap.coerceAtMost(80)).toInt()
    }

    fun strikeChance(predator: Traits, prey: Animal, day: Int, allies: Int, defenders: Int): Int {
        val hunting = predator.hunting ?: return 0
        var chance = hunting.successPercent + minOf(allies, 3) * hunting.packBonusPercent
        if (!prey.isAdult(day)) chance += 15
        if (prey.energy * 100 / prey.species.maxEnergy < 30) chance += 10
        if (prey.massGrams(day) > hunting.preferredPreyGrams * 2) chance /= 2
        if (defenders >= 2) chance = chance * (100 - prey.species.herdDefensePercent) / 100
        return chance.coerceIn(1, 90)
    }

    internal fun acquire(world: World, hunter: Animal, day: Int): Animal? {
        val traits = hunter.species
        val hunting = traits.hunting ?: return null
        var best: Animal? = null
        var bestScore = 0L
        for (other in world.animals) {
            if (other.dead || other.species === traits) continue
            val mass = other.massGrams(day)
            if (!canHunt(traits, other.species, mass)) continue
            val hidden = world.map.habitat[world.map.cellIndex(other.x, other.z)] == Habitat.Woodland
            val range = if (hidden) traits.vision * 6 / 10 else traits.vision
            val d = distance(hunter.x, hunter.z, other.x, other.z)
            if (d > range) continue
            var score = preference(hunting, mass).toLong() * 10_000 / (1000 + d)
            if (!other.isAdult(day)) score = score * 13 / 10
            if (other.energy * 100 / other.species.maxEnergy < 30) score = score * 12 / 10
            if (score > bestScore) {
                bestScore = score
                best = other
            }
        }
        return best
    }

    internal fun pursue(world: World, hunter: Animal, target: Animal, day: Int) {
        val traits = hunter.species
        val hunting = traits.hunting ?: return
        hunter.targetId = target.id
        val gap = distance(hunter.x, hunter.z, target.x, target.z)
        if (hunter.activity == Activity.Charging || gap <= hunting.chargeDistance) {
            hunter.activity = Activity.Charging
            hunter.sprinted = true
            hunter.chaseTicks++
            Movement.toward(world, hunter, target.x, target.z, Movement.sprint(hunter, day))
            if (distance(hunter.x, hunter.z, target.x, target.z) <= STRIKE_RANGE) {
                strike(world, hunter, target, day)
            } else if (hunter.chaseTicks > hunting.stamina) {
                giveUp(world, hunter)
            }
        } else {
            hunter.activity = Activity.Stalking
            hunter.chaseTicks = 0
            Movement.toward(world, hunter, target.x, target.z, traits.cruise * 3 / 4)
        }
    }

    private fun strike(world: World, hunter: Animal, target: Animal, day: Int) {
        var allies = 0
        var defenders = 0
        for (other in world.animals) {
            if (other.dead || !other.isAdult(day)) continue
            if (other.species === hunter.species && other !== hunter) {
                if (distance(hunter.x, hunter.z, other.x, other.z) <= ALLY_RANGE) allies++
            } else if (other.species === target.species && other !== target) {
                if (distance(target.x, target.z, other.x, other.z) <= DEFENDER_RANGE) defenders++
            }
        }
        val chance = strikeChance(hunter.species, target, day, allies, defenders)
        if (KeyedRandom.roll(world.seed, world.tick, Draw.STRIKE, hunter.id, target.id, 100) < chance) {
            world.kill(target, Fate.Predation, hunter.id)
            world.kills[hunter.species.index][target.species.index]++
            val meat = (target.massGrams(day).toLong() * EDIBLE_PERCENT / 100).toInt()
            world.carcasses += Carcass(target.x, target.z, meat, target.species.index)
            hunter.activity = Activity.Feeding
            hunter.targetId = -1
            hunter.chaseTicks = 0
        } else {
            giveUp(world, hunter)
        }
    }

    private fun giveUp(world: World, hunter: Animal) {
        hunter.cooldown = hunter.species.hunting?.failCooldown ?: 0
        hunter.targetId = -1
        hunter.chaseTicks = 0
        hunter.activity = Activity.Resting
        hunter.revealedTick = world.tick
    }
}
