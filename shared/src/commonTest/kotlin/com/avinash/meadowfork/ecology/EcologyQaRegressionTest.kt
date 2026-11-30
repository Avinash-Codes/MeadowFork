package com.avinash.meadowfork.ecology

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EcologyQaRegressionTest {
    private val savanna = Presets.all.first { it.id == "savanna-classic" }.config

    @Test
    fun introductionsAndRemovalsBalanceAcrossDayBoundaries() {
        val world = EcoEngine.create(savanna)
        EcoEngine.run(world, 2 * Eco.HOURS_PER_DAY + 7)
        EcoEngine.apply(world, AddAnimals("zebra", 5))
        val removed = world.count(SpeciesCatalog.get("gazelle"))
        EcoEngine.apply(world, RemoveSpecies("gazelle"))
        EcoEngine.run(world, 2 * Eco.HOURS_PER_DAY)

        val totals = Insights.totals(world, 0)
        assertEquals(5, totals.of("zebra")!!.introduced)
        assertEquals(removed, totals.of("gazelle")!!.removed)
        for (entry in totals.species) assertBalanced(entry)

        val restored = SaveCodec.restore(SaveCodec.capture(world, "accounting"))
        val restoredTotals = Insights.totals(restored, 0)
        for (entry in totals.species) {
            val replayed = restoredTotals.of(entry.traits.id)!!
            assertEquals(entry.introduced, replayed.introduced)
            assertEquals(entry.removed, replayed.removed)
            assertBalanced(replayed)
        }
    }

    @Test
    fun introductionsCountTheAnimalsActuallyPlacedAtThePopulationCap() {
        val config = WorldConfig("cap", SpeciesCatalog.TEMPERATE, 42, listOf("rabbit" to 397))
        val world = EcoEngine.create(config)
        EcoEngine.apply(world, AddAnimals("rabbit", 20))
        val rabbits = Insights.totals(world, 0).of("rabbit")!!
        assertEquals(400, rabbits.end)
        assertEquals(3, rabbits.introduced)
        assertBalanced(rabbits)

        EcoEngine.apply(world, RemoveSpecies("rabbit"))
        val empty = Insights.totals(world, 0).of("rabbit")!!
        assertEquals(400, empty.removed)
        assertEquals(0, empty.end)
        assertEquals(0, empty.totalDeaths, "User removals are not ecological deaths")
        assertBalanced(empty)
    }

    @Test
    fun exactForkCheckpointExcludesEarlierEventsWithinTheSameDay() {
        val original = EcoEngine.create(savanna)
        EcoEngine.run(original, 13)
        val gazelle = original.animals.first { it.species.id == "gazelle" }
        original.kill(gazelle, Fate.Thirst)
        original.animals.removeAll { it.dead }
        val baseline = Insights.checkpoint(original)
        val changed = EcoEngine.fork(original, AddAnimals("zebra", 5))

        for (entry in Insights.totals(original, original.day, baseline).species) {
            assertEquals(entry.start, entry.end)
            assertEquals(0, entry.births)
            assertEquals(0, entry.totalDeaths, "Pre-fork deaths must not appear in the experiment")
            assertEquals(0, entry.introduced)
            assertEquals(0, entry.removed)
        }
        EcoEngine.run(original, 37)
        EcoEngine.run(changed, 37)
        val changedTotals = Insights.totals(changed, 0, baseline)
        assertEquals(5, changedTotals.of("zebra")!!.introduced)
        for (entry in changedTotals.species) assertBalanced(entry)
        for (entry in Insights.totals(original, 0, baseline).species) assertBalanced(entry)
    }

    @Test
    fun aCopiedWorldRetainsVisibleDeathsWithoutSharingItsMutableCollection() {
        val config = WorldConfig("death", SpeciesCatalog.TEMPERATE, 42, listOf("rabbit" to 1))
        val world = EcoEngine.create(config)
        world.tick = 1
        world.grass.fill(0)
        world.browse.fill(0)
        world.waterVolume.fill(0)
        val rabbit = world.animals.single()
        rabbit.energy = 1
        rabbit.hydration = 1
        EcoEngine.step(world)
        assertTrue(world.fallen.isNotEmpty())
        val copy = world.copy()
        fun deaths(source: World) = source.fallen.map {
            listOf(it.id, it.species.id, it.x, it.z, it.growthPermille, it.fate, it.tick, it.killerId)
        }
        assertEquals(deaths(world), deaths(copy))
        copy.fallen.clear()
        assertTrue(world.fallen.isNotEmpty())
        assertContentEquals(world.introduced, copy.introduced)
        assertContentEquals(world.removed, copy.removed)
    }

    private fun assertBalanced(entry: SpeciesTotals) {
        assertEquals(
            entry.end,
            entry.start + entry.births + entry.introduced - entry.removed - entry.totalDeaths,
            entry.traits.id,
        )
    }
}
