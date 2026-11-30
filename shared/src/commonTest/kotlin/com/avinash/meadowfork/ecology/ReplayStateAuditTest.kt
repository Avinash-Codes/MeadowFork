package com.avinash.meadowfork.ecology

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ReplayStateAuditTest {
    @Test
    fun savesRestoreCompleteStateAtHourlyAndDailyBoundariesInBothHabitats() {
        for (preset in Presets.all.filter { it.id == "savanna-classic" || it.id == "forest-classic" }) {
            for (seed in listOf(11L, 42L)) {
                val world = EcoEngine.create(preset.config.copy(seed = seed))
                EcoEngine.run(world, 19)
                EcoEngine.apply(world, AddAnimals("sheep", 2))
                EcoEngine.apply(world, ScaleWater(50))
                EcoEngine.apply(world, ScaleVegetation(150))
                EcoEngine.apply(world, SetDrought(true))
                for (ticks in listOf(0, 5, 1, 47)) {
                    EcoEngine.run(world, ticks)
                    val encoded = SaveCodec.encode(listOf(SaveCodec.capture(world, "Exact state")))
                    val saved = SaveCodec.decode(encoded).single()
                    val replayed = SaveCodec.restore(saved)
                    assertSameState(world, replayed)
                    val copy = world.copy()
                    EcoEngine.run(copy, 25)
                    EcoEngine.run(replayed, 25)
                    assertSameState(copy, replayed)
                }
            }
        }
    }

    @Test
    fun noChangeCopiesStayIdenticalBeyondTheHashAndDoNotShareMutableState() {
        val world = EcoEngine.create(Presets.all.first { it.id == "savanna-classic" }.config)
        EcoEngine.run(world, 240)
        val copy = world.copy()
        assertSameState(world, copy)
        repeat(30) {
            EcoEngine.run(world, 24)
            EcoEngine.run(copy, 24)
            assertSameState(world, copy)
        }
        val originalEnergy = world.animals.first().energy
        val originalGrass = world.grass[0]
        copy.animals.first().energy = 1
        copy.grass[0] = 0
        assertEquals(originalEnergy, world.animals.first().energy)
        assertEquals(originalGrass, world.grass[0])
    }

    private fun assertSameState(expected: World, actual: World) {
        assertEquals(expected.stateHash(), actual.stateHash())
        assertEquals(expected.config.copy(name = ""), actual.config.copy(name = ""))
        assertEquals(
            listOf(expected.tick, expected.nextId, expected.groupCounter, expected.vegetationScale, expected.waterScale,
                expected.moisture, expected.temperature, expected.meanTemperature, expected.rainToday),
            listOf(actual.tick, actual.nextId, actual.groupCounter, actual.vegetationScale, actual.waterScale,
                actual.moisture, actual.temperature, actual.meanTemperature, actual.rainToday),
        )
        assertEquals(expected.drought, actual.drought)
        assertContentEquals(expected.grass, actual.grass)
        assertContentEquals(expected.browse, actual.browse)
        assertContentEquals(expected.waterVolume, actual.waterVolume)
        assertContentEquals(expected.waterDry, actual.waterDry)
        assertContentEquals(expected.founded, actual.founded)
        assertContentEquals(expected.births, actual.births)
        assertContentEquals(expected.introduced, actual.introduced)
        assertContentEquals(expected.removed, actual.removed)
        assertContentEquals(expected.everPresent, actual.everPresent)
        assertContentEquals(expected.hadBirth, actual.hadBirth)
        expected.deaths.indices.forEach {
            assertContentEquals(expected.deaths[it], actual.deaths[it])
            assertContentEquals(expected.kills[it], actual.kills[it])
        }
        assertEquals(expected.log, actual.log)
        assertEquals(expected.animals.map(::animalState), actual.animals.map(::animalState))
        assertEquals(expected.carcasses.map { listOf(it.x, it.z, it.grams, it.speciesIndex) },
            actual.carcasses.map { listOf(it.x, it.z, it.grams, it.speciesIndex) })
        assertEquals(expected.fallen.map { listOf(it.id, it.species.index, it.x, it.z, it.growthPermille,
            it.fate.ordinal, it.tick, it.killerId) }, actual.fallen.map { listOf(it.id, it.species.index,
            it.x, it.z, it.growthPermille, it.fate.ordinal, it.tick, it.killerId) })
        assertEquals(expected.events.map { Triple(it.day, it.kind, it.text) },
            actual.events.map { Triple(it.day, it.kind, it.text) })
        assertEquals(expected.history.map(::dayState), actual.history.map(::dayState))
    }

    private fun animalState(animal: Animal): List<Int> = with(animal) {
        listOf(id, species.index, motherId, bornDay, lifespanDays, x, z, energy, hydration, lastBirthDay,
            activity.ordinal, targetId, threatId, chaseTicks, cooldown, heading, revealedTick, prevX, prevZ,
            if (sprinted) 1 else 0, if (dead) 1 else 0)
    }

    private fun dayState(record: DayRecord): List<Any> = with(record) {
        listOf(day, grassPercent, browsePercent, waterPercent, grassKilograms, waterCubicMetres,
            temperatureC, rainMm, moisturePercent, season, drought,
            species.map { listOf(it.speciesId, it.count, it.births, it.deaths, it.introduced, it.removed) })
    }
}
