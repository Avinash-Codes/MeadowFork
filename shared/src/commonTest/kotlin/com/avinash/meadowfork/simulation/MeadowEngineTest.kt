package com.avinash.meadowfork.simulation

import kotlin.test.Test
import kotlin.test.assertEquals

private const val SEED = 42L
private const val TILE = 210

private val engine = MeadowEngine(SEED)

private fun moveOnDayOne(id: AnimalId) = KeyedRandom.draw(SEED, 1, DrawPurpose.Movement, id.path, 5)

private fun breedRollOnDayOne(id: AnimalId) = KeyedRandom.draw(SEED, 1, DrawPurpose.Reproduction, id.path, 100)

private fun founders(species: Species, count: Int, predicate: (AnimalId) -> Boolean): List<AnimalId> =
    generateSequence(0) { it + 1 }
        .map { AnimalId.founder(species, it) }
        .filter(predicate)
        .take(count)
        .toList()

private fun stays(id: AnimalId) = moveOnDayOne(id) == 0

private fun world(
    sheep: List<Animal> = emptyList(),
    wolves: List<Animal> = emptyList(),
    readyTiles: Set<Int> = emptySet(),
) =
    WorldState(
        day = 0,
        grassTimers = List(MeadowRules.TILES) { if (it in readyTiles) 0 else MeadowRules.REGROWTH_DAYS },
        sheep = sheep.sortedBy { it.id },
        wolves = wolves.sortedBy { it.id },
    )

class MeadowEngineTest {

    @Test
    fun movesOffTheBoardBecomeStay() {
        val north = founders(Species.Sheep, 1) { moveOnDayOne(it) == 1 }.single()
        val west = founders(Species.Sheep, 1) { moveOnDayOne(it) == 4 }.single()
        val east = founders(Species.Sheep, 1) { moveOnDayOne(it) == 2 }.single()
        val start = world(
            sheep = listOf(Animal(north, 0, 10), Animal(west, 0, 10), Animal(east, MeadowRules.SIZE - 1, 10)),
        )
        val tiles = engine.advance(start).world.sheep.associate { it.id to it.tile }
        assertEquals(mapOf(north to 0, west to 0, east to MeadowRules.SIZE - 1), tiles)
    }

    @Test
    fun grazedTileIsReadyAgainAfterSixteenDays() {
        val sheep = founders(Species.Sheep, 1, ::stays).single()
        val grazed = engine.advance(world(listOf(Animal(sheep, TILE, 4)), readyTiles = setOf(TILE))).world
        assertEquals(MeadowRules.REGROWTH_DAYS, grazed.grassTimers[TILE])
        assertEquals(4 - 1 + Species.Sheep.feedingGain, grazed.sheep.single().energy)

        var empty = grazed.copy(sheep = emptyList())
        repeat(MeadowRules.REGROWTH_DAYS - 1) { empty = engine.advance(empty).world }
        assertEquals(1, empty.grassTimers[TILE])
        assertEquals(0, engine.advance(empty).world.grassTimers[TILE])
    }

    @Test
    fun oneReadyTileFeedsOnlyTheFirstSheep() {
        val (first, second) = founders(Species.Sheep, 2, ::stays)
        val start = world(listOf(Animal(first, TILE, 4), Animal(second, TILE, 4)), readyTiles = setOf(TILE))
        val energies = engine.advance(start).world.sheep.associate { it.id to it.energy }
        assertEquals(mapOf(first to 10, second to 3), energies)
    }

    @Test
    fun wolfCatchesOneSheepBeforeGrazing() {
        val (first, second) = founders(Species.Sheep, 2, ::stays)
        val wolf = founders(Species.Wolf, 1) {
            stays(it) && breedRollOnDayOne(it) >= Species.Wolf.breedingPercent
        }.single()
        val start = world(
            sheep = listOf(Animal(first, TILE, 4), Animal(second, TILE, 4)),
            wolves = listOf(Animal(wolf, TILE, 10)),
            readyTiles = setOf(TILE),
        )
        val next = engine.advance(start)
        assertEquals(1, next.events.sheepEaten)
        assertEquals(listOf(Animal(second, TILE, 10)), next.world.sheep)
        assertEquals(listOf(Animal(wolf, TILE, 29)), next.world.wolves)
        assertEquals(mapOf(first to Death(TILE, DeathCause.Eaten, wolf)), next.activity.deaths)
        assertEquals(setOf(second), next.activity.grazed)
    }

    @Test
    fun birthSplitsEnergyAndNamesTheOffspring() {
        val parent = founders(Species.Sheep, 1) {
            stays(it) && breedRollOnDayOne(it) < Species.Sheep.breedingPercent
        }.single()
        val next = engine.advance(world(listOf(Animal(parent, TILE, 22))))
        assertEquals(1, next.events.sheepBorn)
        assertEquals(listOf(Animal(parent, TILE, 11), Animal(parent.offspring(1), TILE, 10)), next.world.sheep)
        assertEquals(setOf(parent.offspring(1)), next.activity.born)
    }

    @Test
    fun animalAtZeroEnergyStarves() {
        val sheep = founders(Species.Sheep, 1, ::stays).single()
        val next = engine.advance(world(listOf(Animal(sheep, TILE, 1))))
        assertEquals(1, next.events.sheepStarved)
        assertEquals(mapOf(sheep to Death(TILE, DeathCause.Starved)), next.activity.deaths)
        assertEquals(emptyList(), next.world.sheep)
    }
}
