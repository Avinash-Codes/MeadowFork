package com.avinash.meadowfork.ecology

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ExperimentAndSaveTest {

    private val savanna = Presets.all.first { it.id == "savanna-classic" }.config

    private fun days(world: World, days: Int) = EcoEngine.run(world, days * Eco.HOURS_PER_DAY)

    @Test
    fun copyWithNoChangeStaysIdentical() {
        val original = EcoEngine.create(savanna)
        days(original, 12)
        val copy = original.copy()
        repeat(30) {
            days(original, 1)
            days(copy, 1)
            assertEquals(original.stateHash(), copy.stateHash(), "day ${original.day}")
        }
        assertEquals(original.history.size, copy.history.size)
    }

    @Test
    fun interventionChangesOnlyTheCopyAtTheFork() {
        val original = EcoEngine.create(savanna)
        days(original, 20)
        val before = original.stateHash()
        val lion = SpeciesCatalog.get("lion")
        val changed = EcoEngine.fork(original, RemoveSpecies("lion"))

        assertEquals(before, original.stateHash())
        assertTrue(original.count(lion) > 0)
        assertEquals(0, changed.count(lion))
        assertContentEquals(original.grass, changed.grass)
        assertContentEquals(original.browse, changed.browse)
        assertContentEquals(original.waterVolume, changed.waterVolume)
        val others = original.animals.filter { it.species !== lion }
        assertEquals(others.map { Triple(it.id, it.x, it.z) }, changed.animals.map { Triple(it.id, it.x, it.z) })
        assertEquals(others.map { it.energy to it.hydration }, changed.animals.map { it.energy to it.hydration })

        days(original, 40)
        days(changed, 40)
        assertNotEquals(original.stateHash(), changed.stateHash())
        val zebra = SpeciesCatalog.get("zebra")
        val killsAtFork = EcoEngine.replay(savanna, emptyList(), 480).kills[lion.index][zebra.index]
        assertEquals(killsAtFork, changed.kills[lion.index][zebra.index])
        assertEquals(0, Insights.totals(changed, 20).of("zebra")!!.deaths(Fate.Predation))
    }

    @Test
    fun branchingFromAnEarlierSnapshotMatchesAFullReplay() {
        val live = EcoEngine.create(savanna)
        days(live, 10)
        val dayTen = live.copy()
        days(live, 10)
        val branch = EcoEngine.fork(dayTen, AddAnimals("gazelle", 6))
        days(branch, 20)
        val replayed = EcoEngine.replay(savanna, listOf(TimedIntervention(240, AddAnimals("gazelle", 6))), 720)
        assertEquals(replayed.stateHash(), branch.stateHash())
        assertNotEquals(replayed.stateHash(), live.also { days(it, 10) }.stateHash())
    }

    @Test
    fun explanationsReportWhatActuallyDiffered() {
        val original = EcoEngine.create(savanna)
        days(original, 20)
        val changed = EcoEngine.fork(original, RemoveSpecies("lion"))
        days(original, 60)
        days(changed, 60)
        val lines = Insights.explain(Insights.totals(original, 20), Insights.totals(changed, 20))
        assertTrue(lines.isNotEmpty())
        assertTrue(lines.any { it.startsWith("Lions") })
        val same = Insights.explain(Insights.totals(original, 20), Insights.totals(original, 20))
        assertEquals(1, same.size)
    }

    @Test
    fun savedWorldRestoresExactly() {
        val world = EcoEngine.create(savanna.copy(vegetationPercent = 80, waterPercent = 120, startSeason = 2))
        days(world, 6)
        EcoEngine.apply(world, AddAnimals("wolf", 2))
        EcoEngine.run(world, 37)
        EcoEngine.apply(world, SetDrought(true))
        EcoEngine.apply(world, ScaleWater(50))
        days(world, 9)
        EcoEngine.apply(world, ScaleVegetation(150))
        EcoEngine.apply(world, RemoveSpecies("gazelle"))
        EcoEngine.run(world, 11)

        val text = SaveCodec.encode(listOf(SaveCodec.capture(world, "My = odd\nname"), SaveCodec.capture(world, "")))
        val saves = SaveCodec.decode(text)
        assertEquals(2, saves.size)
        assertEquals("My = odd name", saves[0].name)
        assertEquals(world.config.name, saves[1].name)
        val restored = SaveCodec.restore(saves[0])
        assertEquals(world.stateHash(), restored.stateHash())
        assertEquals(world.tick, restored.tick)
        assertEquals(world.log, restored.log)
        assertEquals(world.history.map { it.grassPercent }, restored.history.map { it.grassPercent })
        EcoEngine.run(world, 50)
        EcoEngine.run(restored, 50)
        assertEquals(world.stateHash(), restored.stateHash())
    }

    @Test
    fun brokenSavesAreRejected() {
        val good = SaveCodec.encode(listOf(SaveCodec.capture(EcoEngine.create(savanna), "ok")))
        assertEquals(1, SaveCodec.decode(good).size)
        assertEquals(0, SaveCodec.decode("").size)
        assertEquals(0, SaveCodec.decode("not a save").size)
        assertEquals(0, SaveCodec.decode(good.replace("meadowfork-ecosystem 1", "meadowfork-ecosystem 9")).size)
        assertEquals(0, SaveCodec.decode(good.replace("environment=savanna", "environment=moon")).size)
        assertEquals(0, SaveCodec.decode(good.replace("lion:3", "dragon:3")).size)
        assertEquals(0, SaveCodec.decode(good.replace("ticks=0", "ticks=-5")).size)
        assertEquals(1, SaveCodec.decode(good + "\n---\ngarbage").size)
    }
}
