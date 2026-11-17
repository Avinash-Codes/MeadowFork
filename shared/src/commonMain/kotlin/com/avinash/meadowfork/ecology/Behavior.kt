package com.avinash.meadowfork.ecology

import com.avinash.meadowfork.ecology.Eco.CELL
import com.avinash.meadowfork.simulation.KeyedRandom

internal object Movement {
    private val directions = listOf(
        1000 to 0, 707 to 707, 0 to 1000, -707 to 707, -1000 to 0, -707 to -707, 0 to -1000, 707 to -707,
    )

    fun cruise(animal: Animal, day: Int): Int =
        if (animal.isAdult(day)) animal.species.cruise else animal.species.cruise * 8 / 10

    fun sprint(animal: Animal, day: Int): Int =
        if (animal.isAdult(day)) animal.species.sprint else animal.species.sprint * 8 / 10

    fun toward(world: World, animal: Animal, targetX: Int, targetZ: Int, speed: Int) {
        val dx = targetX - animal.x
        val dz = targetZ - animal.z
        val gap = distance(0, 0, dx, dz)
        if (gap == 0) return
        if (gap <= speed) {
            animal.x = targetX
            animal.z = targetZ
        } else {
            animal.x += (dx.toLong() * speed / gap).toInt()
            animal.z += (dz.toLong() * speed / gap).toInt()
        }
        settle(world, animal)
    }

    fun along(world: World, animal: Animal, heading: Int, speed: Int) {
        val (dx, dz) = directions[heading]
        toward(world, animal, animal.x + dx * 8, animal.z + dz * 8, speed)
    }

    fun settle(world: World, animal: Animal) {
        val limit = world.map.extent - 1
        animal.x = animal.x.coerceIn(0, limit)
        animal.z = animal.z.coerceIn(0, limit)
        for (index in world.map.waterBodies.indices) {
            val body = world.map.waterBodies[index]
            val radius = world.waterRadius(index)
            if (radius == 0) continue
            val gap = distance(animal.x, animal.z, body.x, body.z)
            if (gap >= radius) continue
            if (gap == 0) {
                animal.x = body.x + radius
            } else {
                animal.x = body.x + ((animal.x - body.x).toLong() * radius / gap).toInt()
                animal.z = body.z + ((animal.z - body.z).toLong() * radius / gap).toInt()
            }
        }
    }
}

internal object Behavior {
    private const val HERD_SENSE = 8 * CELL
    private const val REACH = 800
    private const val HUNGER_START = 65
    private const val FULL = 92
    private const val HUNTER_HUNGER_START = 55
    private const val THIRST_START = 60
    private const val URGENT = 30
    private const val URGENT_THIRST = 40
    private const val TOO_CLOSE = 600
    private const val TOP_UP = 88
    private const val FEED_HOURS = 6

    fun act(world: World, animal: Animal) {
        val traits = animal.species
        val day = world.day
        if (animal.cooldown > 0) animal.cooldown--
        val mass = animal.massGrams(day)
        var predator: Animal? = null
        var predatorGap = Int.MAX_VALUE
        var herdX = 0L
        var herdZ = 0L
        var herdCount = 0
        var mother: Animal? = null
        for (other in world.animals) {
            if (other === animal || other.dead) continue
            if (other.species === traits) {
                if (distance(animal.x, animal.z, other.x, other.z) <= HERD_SENSE) {
                    herdX += other.x
                    herdZ += other.z
                    herdCount++
                }
                if (other.id == animal.motherId) mother = other
            } else if (traits.alertRadius > 0 && Hunt.canHunt(other.species, traits, mass)) {
                val gap = distance(animal.x, animal.z, other.x, other.z)
                if (gap <= traits.alertRadius && gap < predatorGap) {
                    predator = other
                    predatorGap = gap
                }
            }
        }
        if (predator != null && menaces(world, predator, animal, predatorGap, herdCount)) {
            flee(world, animal, predator, day)
            return
        }
        animal.threatId = -1

        val energyPercent = animal.energy * 100 / traits.maxEnergy
        val waterPercent = animal.hydration * 100 / traits.maxHydration
        val eating = animal.activity == Activity.Grazing || animal.activity == Activity.Browsing ||
            animal.activity == Activity.Feeding
        val wantsWater = waterPercent < THIRST_START || (animal.activity == Activity.Drinking && waterPercent < 95)
        val hungerStart = if (traits.hunting != null) HUNTER_HUNGER_START else HUNGER_START
        val wantsFood = energyPercent < hungerStart || (eating && energyPercent < FULL)
        val urgent = energyPercent < URGENT || waterPercent < URGENT_THIRST
        if (!traits.isActive(world.hour) && !urgent) {
            animal.activity = Activity.Resting
            return
        }
        val waterFirst = wantsWater && (!wantsFood || animal.hydration <= animal.energy)
        if (waterFirst && seekWater(world, animal, day)) return
        if (wantsFood && findFood(world, animal, day)) return
        if (!wantsFood && energyPercent < TOP_UP && scavenge(world, animal, day)) return
        if (wantsWater && !waterFirst && seekWater(world, animal, day)) return
        val dependent = !animal.isAdult(day) && mother != null
        if (dependent && distance(animal.x, animal.z, mother.x, mother.z) > 1500) {
            Movement.toward(world, animal, mother.x, mother.z, Movement.cruise(animal, day))
            animal.activity = Activity.FollowingHerd
            return
        }
        if (wantsFood || (wantsWater && animal.activity == Activity.Thirsty)) {
            val searching = if (wantsFood) Activity.SearchingFood else Activity.Thirsty
            explore(world, animal, day, purposeful = true, label = searching)
            return
        }
        if (traits.sociality != Sociality.Solitary && herdCount > 0) {
            val centerX = (herdX / herdCount).toInt()
            val centerZ = (herdZ / herdCount).toInt()
            if (distance(animal.x, animal.z, centerX, centerZ) > traits.herdRadius) {
                Movement.toward(world, animal, centerX, centerZ, Movement.cruise(animal, day) * 3 / 4)
                animal.activity = Activity.FollowingHerd
                return
            }
        }
        explore(world, animal, day, purposeful = false, label = Activity.Exploring)
    }

    private fun menaces(world: World, predator: Animal, prey: Animal, gap: Int, herdCount: Int): Boolean {
        if (!Hunt.isHunter(predator, world.day)) return false
        if (predator.activity == Activity.Charging) return true
        val settled = predator.activity == Activity.Resting || predator.activity == Activity.Feeding ||
            predator.activity == Activity.Drinking
        val desperate = prey.hydration * 100 / prey.species.maxHydration < URGENT_THIRST ||
            prey.energy * 100 / prey.species.maxEnergy < URGENT
        val keepAway = if (settled || desperate) TOO_CLOSE else prey.species.alertRadius / 3
        if (gap <= keepAway) return true
        if (predator.activity != Activity.Stalking) return false
        if (world.tick - predator.revealedTick <= 3) return true
        val vigilance = minOf(90, prey.species.vigilancePercent + 6 * minOf(herdCount, 5))
        if (KeyedRandom.roll(world.seed, world.tick, Draw.NOTICE, prey.id, predator.id, 100) < vigilance) {
            predator.revealedTick = world.tick
            return true
        }
        return false
    }

    private fun flee(world: World, animal: Animal, predator: Animal, day: Int) {
        val dx = animal.x - predator.x
        val dz = animal.z - predator.z
        val gap = distance(0, 0, dx, dz).coerceAtLeast(1)
        val awayX = animal.x + (dx.toLong() * 4 * CELL / gap).toInt()
        val awayZ = animal.z + (dz.toLong() * 4 * CELL / gap).toInt()
        val speed = Movement.sprint(animal, day)
        val beforeX = animal.x
        val beforeZ = animal.z
        Movement.toward(world, animal, awayX, awayZ, speed)
        if (distance(beforeX, beforeZ, animal.x, animal.z) < speed / 2) {
            val middle = world.map.extent / 2
            Movement.toward(world, animal, middle, middle, speed)
        }
        animal.activity = Activity.Fleeing
        animal.threatId = predator.id
        animal.targetId = -1
    }

    private fun seekWater(world: World, animal: Animal, day: Int): Boolean {
        val traits = animal.species
        var best = -1
        var bestGap = Int.MAX_VALUE
        for (index in world.waterVolume.indices) {
            if (world.waterVolume[index] < Eco.MIN_DRINKABLE) continue
            val body = world.map.waterBodies[index]
            val gap = distance(animal.x, animal.z, body.x, body.z) - world.waterRadius(index)
            if (gap < bestGap) {
                bestGap = gap
                best = index
            }
        }
        if (best < 0) {
            animal.activity = Activity.Thirsty
            return false
        }
        val body = world.map.waterBodies[best]
        if (bestGap > REACH) {
            Movement.toward(world, animal, body.x, body.z, Movement.cruise(animal, day))
            animal.activity = Activity.SeekingWater
            return true
        }
        val room = traits.maxHydration - animal.hydration
        val gain = minOf(room, traits.maxHydration / 2)
        val wanted = (traits.dailyWaterMillilitres.toLong() * gain / 1000 * animal.rationGrams(day) /
            traits.dailyFoodGrams).toInt().coerceAtLeast(1)
        val drunk = minOf(wanted, world.waterVolume[best])
        world.waterVolume[best] -= drunk
        animal.hydration += (gain.toLong() * drunk / wanted).toInt()
        animal.activity = Activity.Drinking
        Climate.noteWaterState(world, best)
        return true
    }

    private fun findFood(world: World, animal: Animal, day: Int): Boolean {
        val traits = animal.species
        if (traits.hunting != null && huntOrScavenge(world, animal, day)) return true
        if (traits.plantSharePercent > 0) return feedOnPlants(world, animal, day)
        return false
    }

    private fun huntOrScavenge(world: World, animal: Animal, day: Int): Boolean {
        val traits = animal.species
        if (traits.hunting == null) return false
        if (scavenge(world, animal, day)) return true
        if (!Hunt.isHunter(animal, day)) return false
        if (animal.cooldown > 0) {
            animal.activity = Activity.Resting
            return true
        }
        var target = if (animal.targetId >= 0) world.find(animal.targetId) else null
        if (target != null) {
            val lost = target.dead || !Hunt.canHunt(traits, target.species, target.massGrams(day)) ||
                distance(animal.x, animal.z, target.x, target.z) > traits.vision * 3 / 2
            if (lost) target = null
        }
        if (target == null) target = Hunt.acquire(world, animal, day)
        if (target == null) {
            animal.targetId = -1
            animal.chaseTicks = 0
            return false
        }
        Hunt.pursue(world, animal, target, day)
        return true
    }

    private fun scavenge(world: World, animal: Animal, day: Int): Boolean {
        val traits = animal.species
        if (traits.hunting?.eatsCarrion != true) return false
        var carcass: Carcass? = null
        var carcassGap = traits.vision
        for (candidate in world.carcasses) {
            if (candidate.grams <= 0) continue
            val gap = distance(animal.x, animal.z, candidate.x, candidate.z)
            if (gap <= carcassGap) {
                carcass = candidate
                carcassGap = gap
            }
        }
        if (carcass == null) return false
        animal.targetId = -1
        if (carcassGap <= REACH) {
            eatMeat(animal, carcass, day)
        } else {
            Movement.toward(world, animal, carcass.x, carcass.z, Movement.cruise(animal, day))
            animal.activity = Activity.SearchingFood
        }
        return true
    }

    private fun eatMeat(animal: Animal, carcass: Carcass, day: Int) {
        val traits = animal.species
        val ration = animal.rationGrams(day)
        val room = traits.maxEnergy - animal.energy
        val wanted = (room.toLong() * ration / 1000).toInt()
        val grams = minOf(carcass.grams, ration / 2 + 1, wanted)
        if (grams <= 0) {
            animal.activity = Activity.Resting
            return
        }
        val gain = (grams.toLong() * 1000 / ration).toInt()
        carcass.grams -= grams
        animal.energy = minOf(traits.maxEnergy, animal.energy + gain)
        animal.hydration = minOf(traits.maxHydration, animal.hydration + gain * traits.waterFromFoodPercent / 100)
        animal.activity = Activity.Feeding
    }

    private fun feedOnPlants(world: World, animal: Animal, day: Int): Boolean {
        val traits = animal.species
        val ration = animal.rationGrams(day)
        val bite = ration / FEED_HOURS + 1
        val maxGrass = bite * minOf(100, traits.grazeSharePercent * 2) / 100
        val maxBrowse = bite * minOf(100, traits.browseSharePercent * 2) / 100
        val cell = world.map.cellIndex(animal.x, animal.z)
        val grassHere = minOf(edibleGrass(world, traits, cell), maxGrass)
        val browseHere = minOf(edibleBrowse(world, traits, cell), maxBrowse)
        if (grassHere + browseHere >= bite / 3 + 1) {
            eatPlants(world, animal, cell, bite, grassHere, browseHere, ration)
            return true
        }
        val reach = (traits.vision / CELL).coerceAtMost(7)
        val cellX = cell % world.map.size
        val cellZ = cell / world.map.size
        var best = -1
        var bestScore = 0L
        for (dz in -reach..reach) {
            val z = cellZ + dz
            if (z < 0 || z >= world.map.size) continue
            for (dx in -reach..reach) {
                val x = cellX + dx
                if (x < 0 || x >= world.map.size) continue
                val candidate = z * world.map.size + x
                val edible = minOf(edibleGrass(world, traits, candidate), maxGrass) +
                    minOf(edibleBrowse(world, traits, candidate), maxBrowse)
                if (edible < bite / 3 + 1) continue
                val weighted = edibleGrass(world, traits, candidate).toLong() * traits.grazeSharePercent +
                    edibleBrowse(world, traits, candidate).toLong() * traits.browseSharePercent
                val score = weighted / (1 + dx * dx + dz * dz)
                if (score > bestScore) {
                    bestScore = score
                    best = candidate
                }
            }
        }
        if (best >= 0) {
            Movement.toward(
                world,
                animal,
                world.map.centerX(best),
                world.map.centerZ(best),
                Movement.cruise(animal, day),
            )
            animal.activity = Activity.SearchingFood
            return true
        }
        if (grassHere + browseHere > 0) {
            eatPlants(world, animal, cell, bite, grassHere, browseHere, ration)
            return true
        }
        return false
    }

    private fun edibleGrass(world: World, traits: Traits, cell: Int): Int =
        (world.grass[cell] - world.grassCapacity(cell) * traits.cropFloorPercent / 100).coerceAtLeast(0)

    private fun edibleBrowse(world: World, traits: Traits, cell: Int): Int =
        (world.browse[cell] - world.browseCapacity(cell) * traits.cropFloorPercent / 100).coerceAtLeast(0)

    private fun eatPlants(world: World, animal: Animal, cell: Int, bite: Int, grass: Int, browse: Int, ration: Int) {
        val traits = animal.species
        var takeGrass = minOf(grass, bite * traits.grazeSharePercent / 100)
        val takeBrowse = minOf(browse, bite - takeGrass)
        takeGrass = minOf(grass, bite - takeBrowse)
        world.grass[cell] -= takeGrass
        world.browse[cell] -= takeBrowse
        val eaten = takeGrass + takeBrowse
        val gain = (eaten.toLong() * 1000 / ration * traits.plantSharePercent / 100).toInt()
        animal.energy = minOf(traits.maxEnergy, animal.energy + gain)
        animal.hydration = minOf(traits.maxHydration, animal.hydration + gain * traits.waterFromFoodPercent / 100)
        animal.activity = if (takeBrowse > takeGrass) Activity.Browsing else Activity.Grazing
    }

    private fun explore(world: World, animal: Animal, day: Int, purposeful: Boolean, label: Activity) {
        if ((world.tick + animal.id) % 6 == 0) {
            animal.heading = KeyedRandom.roll(world.seed, world.tick, Draw.WANDER, animal.id, 0, 8)
        }
        if (!purposeful) {
            val idle = if (animal.species.hunting != null) 75 else 40
            if (KeyedRandom.roll(world.seed, world.tick, Draw.IDLE, animal.id, 0, 100) < idle) {
                animal.activity = Activity.Resting
                return
            }
        }
        val beforeX = animal.x
        val beforeZ = animal.z
        val speed = if (purposeful) Movement.cruise(animal, day) else Movement.cruise(animal, day) / 2
        Movement.along(world, animal, animal.heading, speed)
        if (distance(beforeX, beforeZ, animal.x, animal.z) < speed / 3) animal.heading = (animal.heading + 3) % 8
        animal.activity = label
    }
}
