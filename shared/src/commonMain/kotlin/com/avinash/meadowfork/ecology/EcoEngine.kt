package com.avinash.meadowfork.ecology

import com.avinash.meadowfork.ecology.Eco.CELL
import com.avinash.meadowfork.simulation.KeyedRandom

sealed interface Intervention {
    val label: String
}

data class AddAnimals(val speciesId: String, val count: Int) : Intervention {
    override val label: String get() = "Add $count ${SpeciesCatalog.get(speciesId).plural.lowercase()}"
}

data class RemoveSpecies(val speciesId: String) : Intervention {
    override val label: String get() = "Remove all ${SpeciesCatalog.get(speciesId).plural.lowercase()}"
}

data class SetDrought(val active: Boolean) : Intervention {
    override val label: String get() = if (active) "Start a drought" else "End the drought"
}

data class ScaleWater(val percent: Int) : Intervention {
    override val label: String get() = if (percent < 100) "Cut water to $percent%" else "Raise water to $percent%"
}

data class ScaleVegetation(val percent: Int) : Intervention {
    override val label: String
        get() = if (percent < 100) "Cut vegetation to $percent%" else "Raise vegetation to $percent%"
}

data class TimedIntervention(val tick: Int, val intervention: Intervention)

object EcoEngine {
    private const val BASE_BURN = 42
    private const val SPRINT_EFFORT = 280
    private const val CARCASS_KEEP_PERCENT = 80
    private const val CROWDING_RANGE = 8 * CELL
    private const val MATE_RADIUS = 8 * CELL

    fun create(config: WorldConfig): World {
        val environment = Environments.get(config.environmentId)
        val world = World(config, environment, WorldGenerator.generate(environment, config.seed))
        world.vegetationScale = config.vegetationPercent.coerceIn(20, 200)
        world.waterScale = config.waterPercent.coerceIn(5, 200)
        for (cell in 0 until world.map.cells) {
            world.grass[cell] = world.grassCapacity(cell) * 7 / 10
            world.browse[cell] = world.browseCapacity(cell) * 8 / 10
        }
        for (body in world.waterVolume.indices) {
            world.waterVolume[body] = (world.waterCapacity(body).toLong() * 85 / 100).toInt()
        }
        val firstSeason = environment.seasons[config.startSeason.mod(environment.seasons.size)]
        world.moisture = (firstSeason.rainChancePercent * 14).coerceAtMost(1000)
        for ((speciesId, count) in config.founders) {
            SpeciesCatalog.find(speciesId)?.let { place(world, it, count) }
        }
        for (animal in world.animals) world.founded[animal.species.index]++
        return world
    }

    fun step(world: World) {
        if (world.hour == 0) startDay(world)
        world.temperature = Climate.temperatureAt(world, world.hour)
        world.fallen.removeAll { world.tick - it.tick > Eco.FALLEN_TICKS }
        for (index in 0 until world.animals.size) {
            val animal = world.animals[index]
            if (animal.dead) continue
            animal.prevX = animal.x
            animal.prevZ = animal.z
            animal.sprinted = false
            Behavior.act(world, animal)
            burn(world, animal)
        }
        world.animals.removeAll { it.dead }
        world.carcasses.removeAll { it.grams <= 0 }
        world.tick++
    }

    fun run(world: World, ticks: Int) {
        repeat(ticks) { step(world) }
    }

    fun apply(world: World, intervention: Intervention) {
        world.log += TimedIntervention(world.tick, intervention)
        when (intervention) {
            is AddAnimals -> SpeciesCatalog.find(intervention.speciesId)?.let {
                val before = world.animals.size
                place(world, it, intervention.count)
                world.introduced[it.index] += world.animals.size - before
            }
            is RemoveSpecies -> SpeciesCatalog.find(intervention.speciesId)?.let {
                val before = world.animals.size
                world.animals.removeAll { animal -> animal.species === it }
                world.removed[it.index] += before - world.animals.size
            }
            is SetDrought -> world.drought = intervention.active
            is ScaleWater -> {
                world.waterScale = (world.waterScale * intervention.percent / 100).coerceIn(5, 200)
                for (body in world.waterVolume.indices) {
                    val scaled = world.waterVolume[body].toLong() * intervention.percent / 100
                    world.waterVolume[body] = scaled.coerceAtMost(world.waterCapacity(body).toLong()).toInt()
                }
            }
            is ScaleVegetation -> {
                world.vegetationScale = (world.vegetationScale * intervention.percent / 100).coerceIn(20, 200)
                for (cell in 0 until world.map.cells) {
                    val grass = world.grass[cell].toLong() * intervention.percent / 100
                    val browse = world.browse[cell].toLong() * intervention.percent / 100
                    world.grass[cell] = grass.coerceAtMost(world.grassCapacity(cell).toLong()).toInt()
                    world.browse[cell] = browse.coerceAtMost(world.browseCapacity(cell).toLong()).toInt()
                }
            }
        }
        world.events += EcoEvent(world.day, EventKind.Change, intervention.label)
    }

    fun fork(world: World, intervention: Intervention): World = world.copy().also { apply(it, intervention) }

    fun replay(config: WorldConfig, log: List<TimedIntervention>, untilTick: Int): World {
        val world = create(config)
        var next = 0
        while (world.tick < untilTick) {
            while (next < log.size && log[next].tick <= world.tick) apply(world, log[next++].intervention)
            step(world)
        }
        while (next < log.size && log[next].tick <= world.tick) apply(world, log[next++].intervention)
        return world
    }

    private fun startDay(world: World) {
        Climate.startDay(world)
        for (carcass in world.carcasses) carcass.grams = carcass.grams * CARCASS_KEEP_PERCENT / 100 - 200
        lifeHistory(world)
        Metrics.record(world)
    }

    private fun lifeHistory(world: World) {
        val day = world.day
        val season = Climate.season(world, day)
        for (index in 0 until world.animals.size) {
            val animal = world.animals[index]
            if (animal.dead) continue
            if (animal.ageDays(day) >= animal.lifespanDays) {
                world.kill(animal, Fate.OldAge)
            } else if (canBreed(world, animal, day, season)) {
                breed(world, animal, day)
            }
        }
        world.animals.removeAll { it.dead }
    }

    fun canBreed(world: World, animal: Animal, day: Int, season: Int): Boolean {
        val traits = animal.species
        if (!animal.female || !animal.isAdult(day)) return false
        if (day - animal.lastBirthDay < traits.birthIntervalDays) return false
        if (traits.breedingSeasons.isNotEmpty() && season !in traits.breedingSeasons) return false
        if (animal.energy * 100 / traits.maxEnergy < 55) return false
        if (animal.hydration * 100 / traits.maxHydration < 35) return false
        if (world.animals.size >= Eco.MAX_ANIMALS) return false
        var mate = false
        var neighbours = 0
        for (other in world.animals) {
            if (other.species !== traits || other.dead || other === animal) continue
            val gap = distance(animal.x, animal.z, other.x, other.z)
            if (gap <= CROWDING_RANGE) neighbours++
            if (!other.female && other.isAdult(day) && gap <= MATE_RADIUS) mate = true
        }
        if (neighbours >= traits.crowdingLimit) return false
        return mate && KeyedRandom.roll(world.seed, day, Draw.BREED, animal.id, 0, 100) < traits.breedChancePercent
    }

    private fun breed(world: World, mother: Animal, day: Int) {
        val traits = mother.species
        val spread = traits.litterMax - traits.litterMin + 1
        val litter = traits.litterMin + KeyedRandom.roll(world.seed, day, Draw.LITTER, mother.id, 0, spread)
        mother.lastBirthDay = day
        for (number in 0 until litter) {
            if (world.animals.size >= Eco.MAX_ANIMALS) break
            val id = world.nextId++
            val young = Animal(
                id = id,
                species = traits,
                motherId = mother.id,
                bornDay = day,
                lifespanDays = lifespan(world, traits, id),
                x = mother.x + KeyedRandom.roll(world.seed, id, Draw.BIRTH_POSITION, 0, 0, 1201) - 600,
                z = mother.z + KeyedRandom.roll(world.seed, id, Draw.BIRTH_POSITION, 1, 0, 1201) - 600,
                energy = traits.maxEnergy * 6 / 10,
                hydration = traits.maxHydration * 7 / 10,
                lastBirthDay = day,
            )
            Movement.settle(world, young)
            young.prevX = young.x
            young.prevZ = young.z
            world.animals += young
            world.births[traits.index]++
            mother.energy -= traits.maxEnergy * 6 / 100
        }
        if (!world.hadBirth[traits.index]) {
            world.hadBirth[traits.index] = true
            world.events += EcoEvent(day, EventKind.Birth, "First young born: ${traits.name}")
        }
    }

    private fun lifespan(world: World, traits: Traits, id: Int): Int =
        traits.lifespanDays * (85 + KeyedRandom.roll(world.seed, id, Draw.LIFESPAN, 0, 0, 31)) / 100

    private fun place(world: World, traits: Traits, count: Int) {
        val day = world.day
        val batch = world.groupCounter++
        val span = world.map.extent - 6 * CELL
        var anchorX = world.map.extent / 2
        var anchorZ = world.map.extent / 2
        for (attempt in 0 until 20) {
            anchorX = 3 * CELL + KeyedRandom.roll(world.seed, batch, Draw.GROUP_ANCHOR, traits.index, attempt * 2, span)
            anchorZ = 3 * CELL + KeyedRandom.roll(
                world.seed,
                batch,
                Draw.GROUP_ANCHOR,
                traits.index,
                attempt * 2 + 1,
                span,
            )
            val clear = world.map.waterBodies.all { distance(anchorX, anchorZ, it.x, it.z) > it.radius + 2 * CELL }
            if (clear) break
        }
        for (number in 0 until count) {
            if (world.animals.size >= Eco.MAX_ANIMALS) break
            val id = world.nextId++
            val adultSpan = ((traits.lifespanDays - traits.maturityDays) * 6 / 10).coerceAtLeast(1)
            val age = traits.maturityDays + KeyedRandom.roll(world.seed, id, Draw.FOUNDER_AGE, 0, 0, adultSpan)
            val sinceBirth = KeyedRandom.roll(world.seed, id, Draw.FOUNDER_BIRTH, 0, 0, traits.birthIntervalDays + 1)
            val animal = Animal(
                id = id,
                species = traits,
                motherId = -1,
                bornDay = day - age,
                lifespanDays = lifespan(world, traits, id),
                x = anchorX + KeyedRandom.roll(world.seed, id, Draw.FOUNDER_POSITION, 0, 0, 5001) - 2500,
                z = anchorZ + KeyedRandom.roll(world.seed, id, Draw.FOUNDER_POSITION, 1, 0, 5001) - 2500,
                energy = traits.maxEnergy * 75 / 100,
                hydration = traits.maxHydration * 8 / 10,
                lastBirthDay = day - sinceBirth,
            )
            Movement.settle(world, animal)
            animal.prevX = animal.x
            animal.prevZ = animal.z
            world.animals += animal
        }
        world.everPresent[traits.index] = true
    }

    private fun burn(world: World, animal: Animal) {
        val traits = animal.species
        val effort = if (animal.sprinted && world.config.rules >= 2) SPRINT_EFFORT else when (animal.activity) {
            Activity.Resting, Activity.Drinking -> 70
            Activity.Grazing, Activity.Browsing, Activity.Feeding -> 90
            Activity.Charging, Activity.Fleeing -> SPRINT_EFFORT
            Activity.Stalking -> 120
            else -> 110
        }
        var felt = world.temperature
        val shaded = world.map.habitat[world.map.cellIndex(animal.x, animal.z)] == Habitat.Woodland
        if (shaded && felt > 250) felt -= 30
        val excess = maxOf(0, felt - traits.comfortMaxC * 10, traits.comfortMinC * 10 - felt)
        animal.energy -= BASE_BURN * effort / 100 + BASE_BURN * excess / 100
        val heat = ((felt - 250).coerceAtLeast(0)) / 2
        val exertion = if (effort > 200) 50 else 0
        animal.hydration -= BASE_BURN * (100 + heat + exertion) / 100
        if (animal.energy <= 0) {
            world.kill(animal, if (excess > 50) Fate.Exposure else Fate.Starvation)
        } else if (animal.hydration <= 0) {
            world.kill(animal, Fate.Thirst)
        }
    }
}
