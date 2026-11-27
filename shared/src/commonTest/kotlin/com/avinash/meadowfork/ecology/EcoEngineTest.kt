package com.avinash.meadowfork.ecology

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class EcoEngineTest {

    private val savanna = Presets.all.first { it.id == "savanna-classic" }.config
    private val forest = Presets.all.first { it.id == "forest-classic" }.config
    private val seeds = listOf(1L, 2L, 3L, 4L)

    private fun world(environment: String, seed: Long, vararg founders: Pair<String, Int>, season: Int = 0) =
        EcoEngine.create(WorldConfig("test", environment, seed, founders.toList(), startSeason = season))

    private fun days(world: World, days: Int) = EcoEngine.run(world, days * Eco.HOURS_PER_DAY)

    @Test
    fun sameSeedReplaysTheSameHistory() {
        val first = EcoEngine.create(savanna)
        val second = EcoEngine.create(savanna)
        repeat(30) {
            days(first, 1)
            days(second, 1)
            assertEquals(first.stateHash(), second.stateHash(), "day ${first.day}")
        }
        val other = EcoEngine.create(savanna.copy(seed = savanna.seed + 1))
        days(other, 30)
        assertNotEquals(first.stateHash(), other.stateHash())
    }

    @Test
    fun checkpointIsIdenticalOnEveryPlatform() {
        val ruleOne = EcoEngine.create(savanna.copy(rules = 1))
        days(ruleOne, 45)
        assertEquals(CHECKPOINT_HASH, ruleOne.stateHash())
        val ruleTwo = EcoEngine.create(savanna.copy(rules = 2))
        days(ruleTwo, 45)
        assertEquals(RULE_TWO_CHECKPOINT_HASH, ruleTwo.stateHash())
    }

    @Test
    fun birthsAndDeathsAccountForEveryAnimal() {
        for (config in listOf(savanna, forest)) {
            for (seed in seeds) {
                val world = EcoEngine.create(config.copy(seed = seed))
                days(world, 120)
                for (species in Insights.totals(world, 0).species) {
                    assertEquals(
                        species.end,
                        species.start + species.births - species.totalDeaths,
                        "${species.traits.id} seed $seed",
                    )
                }
            }
        }
    }

    @Test
    fun stateStaysWithinPhysicalBounds() {
        val world = EcoEngine.create(forest)
        repeat(100) {
            days(world, 1)
            for (cell in 0 until world.map.cells) {
                assertTrue(world.grass[cell] in 0..world.grassCapacity(cell))
                assertTrue(world.browse[cell] in 0..world.browseCapacity(cell))
            }
            for (body in world.waterVolume.indices) {
                assertTrue(world.waterVolume[body] in 0..world.waterCapacity(body))
            }
            assertTrue(world.animals.size <= Eco.MAX_ANIMALS)
            for (animal in world.animals) {
                assertTrue(animal.energy in 1..animal.species.maxEnergy)
                assertTrue(animal.hydration in 1..animal.species.maxHydration)
                assertTrue(animal.x in 0 until world.map.extent && animal.z in 0 until world.map.extent)
            }
            assertEquals(world.animals.size, world.animals.map { it.id }.toSet().size)
            assertTrue(world.animals.all { it.id < world.nextId })
            assertEquals(world.animals.map { it.id }.sorted(), world.animals.map { it.id })
        }
    }

    @Test
    fun lionsOnlyKillEligiblePreyAndStarveWithoutIt() {
        val lion = SpeciesCatalog.get("lion")
        val rabbit = SpeciesCatalog.get("rabbit")
        val zebra = SpeciesCatalog.get("zebra")
        var zebraKills = 0
        for (seed in seeds) {
            val withoutPrey = world(SpeciesCatalog.SAVANNA, seed, "lion" to 3, "rabbit" to 20)
            days(withoutPrey, 30)
            assertEquals(0, withoutPrey.kills[lion.index][rabbit.index])
            assertEquals(0, withoutPrey.count(lion), "lions cannot live on prey too small to hunt")

            val withPrey = world(SpeciesCatalog.SAVANNA, seed, "lion" to 3, "zebra" to 20)
            days(withPrey, 30)
            val totals = Insights.totals(withPrey, 0)
            assertEquals(withPrey.kills[lion.index][zebra.index], totals.of("zebra")!!.deaths(Fate.Predation))
            zebraKills += withPrey.kills[lion.index][zebra.index]
        }
        assertTrue(zebraKills >= seeds.size, "lions should catch zebras in most runs, caught $zebraKills")
    }

    @Test
    fun elephantsUseFarMoreFoodAndWaterThanGazelles() {
        for (seed in seeds) {
            val elephants = world(SpeciesCatalog.SAVANNA, seed, "elephant" to 8, season = 3)
            val gazelles = world(SpeciesCatalog.SAVANNA, seed, "gazelle" to 8, season = 3)
            days(elephants, 15)
            days(gazelles, 15)
            assertTrue(elephants.waterVolume.sum() < gazelles.waterVolume.sum())
            assertTrue(elephants.grass.sum() + elephants.browse.sum() < gazelles.grass.sum() + gazelles.browse.sum())
        }
    }

    @Test
    fun droughtDriesWaterAndStuntsGrass() {
        var waterNormal = 0
        var waterDrought = 0
        var grassNormal = 0
        var grassDrought = 0
        for (seed in seeds) {
            val normal = world(SpeciesCatalog.SAVANNA, seed, "zebra" to 12, "gazelle" to 8)
            val drought = EcoEngine.fork(normal, SetDrought(true))
            days(normal, 40)
            days(drought, 40)
            waterNormal += normal.waterPercent()
            waterDrought += drought.waterPercent()
            grassNormal += normal.grassPercent()
            grassDrought += drought.grassPercent()
        }
        assertTrue(waterDrought < waterNormal * 3 / 4, "water $waterDrought vs $waterNormal")
        assertTrue(grassDrought < grassNormal, "grass $grassDrought vs $grassNormal")
    }

    @Test
    fun waterScarcityCausesThirstDeaths() {
        var scarce = 0
        var normal = 0
        for (seed in seeds) {
            val base = world(SpeciesCatalog.SAVANNA, seed, "zebra" to 16, "elephant" to 4, season = 3)
            val dry = EcoEngine.fork(base, ScaleWater(5)).also { EcoEngine.apply(it, SetDrought(true)) }
            days(base, 40)
            days(dry, 40)
            normal += Insights.totals(base, 0).species.sumOf { it.deaths(Fate.Thirst) }
            scarce += Insights.totals(dry, 0).species.sumOf { it.deaths(Fate.Thirst) }
        }
        assertTrue(scarce > normal + seeds.size, "thirst deaths $scarce vs $normal")
    }

    @Test
    fun vegetationRegrowsWithRainAndStopsInWinter() {
        val wet = world(SpeciesCatalog.SAVANNA, 5)
        for (cell in 0 until wet.map.cells) wet.grass[cell] = wet.grassCapacity(cell) / 10
        val dry = wet.copy().also { EcoEngine.apply(it, SetDrought(true)) }
        days(wet, 10)
        days(dry, 30)
        assertTrue(wet.grassPercent() > 30, "wet season regrowth ${wet.grassPercent()}")
        days(wet, 20)
        assertTrue(dry.grassPercent() < wet.grassPercent())

        val winter = world(SpeciesCatalog.TEMPERATE, 5, season = 3)
        days(winter, 5)
        assertEquals(0, Climate.growthPermille(winter))
        val before = winter.grassPercent()
        days(winter, 3)
        assertTrue(winter.grassPercent() < before)
    }

    @Test
    fun environmentChangesTheOutcome() {
        val founders = arrayOf("deer" to 10, "rabbit" to 12, "wolf" to 2)
        val warm = world(SpeciesCatalog.SAVANNA, 9, *founders)
        val cool = world(SpeciesCatalog.TEMPERATE, 9, *founders)
        days(warm, 60)
        days(cool, 60)
        assertNotEquals(warm.history.map { it.grassPercent }, cool.history.map { it.grassPercent })
        assertNotEquals(warm.history.map { it.temperatureC }, cool.history.map { it.temperatureC })
        assertTrue(warm.history.maxOf { it.temperatureC } > cool.history.maxOf { it.temperatureC })
    }

    @Test
    fun addingAndRemovingSpeciesChangesTheRealState() {
        val world = EcoEngine.create(savanna)
        days(world, 5)
        val zebra = SpeciesCatalog.get("zebra")
        val wolf = SpeciesCatalog.get("wolf")
        val before = world.count(zebra)
        val highestId = world.animals.maxOf { it.id }
        EcoEngine.apply(world, AddAnimals("zebra", 5))
        EcoEngine.apply(world, AddAnimals("wolf", 3))
        assertEquals(before + 5, world.count(zebra))
        assertEquals(3, world.count(wolf))
        val newcomers = world.animals.filter { it.id > highestId }
        assertEquals(8, newcomers.size)
        val start = newcomers.associate { it.id to (it.x to it.z) }
        days(world, 3)
        assertTrue(world.animals.any { it.id in start && start[it.id] != (it.x to it.z) })
        assertTrue(world.history.last().species.any { it.speciesId == "wolf" })
        EcoEngine.apply(world, RemoveSpecies("lion"))
        assertEquals(0, world.count(SpeciesCatalog.get("lion")))
        assertEquals(3, world.log.size)
    }
}

private const val CHECKPOINT_HASH = 8605275989948198610L
private const val RULE_TWO_CHECKPOINT_HASH = 4303229811071463080L
