package com.avinash.meadowfork.ecology

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PairedRepeatTest {

    private val savanna = Presets.all.first { it.id == "savanna-classic" }.config

    @Test
    fun ownSeedReproducesTheInteractiveComparison() {
        val live = EcoEngine.create(savanna)
        EcoEngine.run(live, 6 * Eco.HOURS_PER_DAY)
        EcoEngine.apply(live, AddAnimals("zebra", 5))
        EcoEngine.run(live, 4 * Eco.HOURS_PER_DAY + 7)
        val forkTick = live.tick
        val changed = EcoEngine.fork(live, RemoveSpecies("lion"))
        EcoEngine.run(live, 30 * Eco.HOURS_PER_DAY)
        EcoEngine.run(changed, 30 * Eco.HOURS_PER_DAY)

        val repeat = PairedRepeat.one(savanna, live.log, forkTick, live.tick, RemoveSpecies("lion"), savanna.seed)

        for (traits in SpeciesCatalog.all) {
            assertEquals(live.count(traits), repeat.original[traits.index], traits.id)
            assertEquals(changed.count(traits), repeat.changed[traits.index], traits.id)
        }
    }

    @Test
    fun otherSeedsGiveIndependentRunsAndRepeatExactly() {
        val first = PairedRepeat.one(savanna, emptyList(), 240, 720, SetDrought(true), 11L)
        val again = PairedRepeat.one(savanna, emptyList(), 240, 720, SetDrought(true), 11L)
        val other = PairedRepeat.one(savanna, emptyList(), 240, 720, SetDrought(true), 12L)
        assertContentEquals(first.original, again.original)
        assertContentEquals(first.changed, again.changed)
        assertTrue(!first.original.contentEquals(other.original) || !first.changed.contentEquals(other.changed))
    }

    @Test
    fun predationRecordsTheHunter() {
        val world = EcoEngine.create(savanna)
        var hunted = 0
        repeat(40 * Eco.HOURS_PER_DAY) {
            EcoEngine.step(world)
            for (fallen in world.fallen) {
                if (fallen.tick != world.tick - 1 || fallen.fate != Fate.Predation) continue
                assertTrue(fallen.killerId >= 0)
                hunted++
            }
        }
        val lion = SpeciesCatalog.get("lion")
        assertEquals(SpeciesCatalog.all.sumOf { world.kills[lion.index][it.index] }, hunted)
    }

    @Test
    fun savesKeepCountsAndTimeAndStillReadOldSaves() {
        val world = EcoEngine.create(savanna)
        EcoEngine.run(world, 50)
        val saved = SaveCodec.capture(world, "Plains", savedAtMillis = 1_700_000_000_000L)
        val decoded = SaveCodec.decode(SaveCodec.encode(listOf(saved))).single()
        assertEquals(saved.counts, decoded.counts)
        assertEquals(1_700_000_000_000L, decoded.savedAtMillis)
        assertEquals(SpeciesCatalog.all.filter { world.count(it) > 0 }.map { it.id to world.count(it) }, decoded.counts)

        val old = SaveCodec.encode(listOf(saved)).lines()
            .filterNot { it.startsWith("counts=") || it.startsWith("saved=") }
        val legacy = SaveCodec.decode(old.joinToString("\n")).single()
        assertTrue(legacy.counts.isEmpty())
        assertEquals(0L, legacy.savedAtMillis)
        assertEquals(world.stateHash(), SaveCodec.restore(legacy).stateHash())
    }
}
