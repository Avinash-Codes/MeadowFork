package com.avinash.meadowfork.ecology

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QaFollowUpTest {

    private val savanna = Presets.all.first { it.id == "savanna-classic" }.config

    private data class ChargeCost(val sprinted: Boolean, val energy: Int, val hydration: Int, val activity: Activity)

    private fun chargeCost(
        rules: Int,
        seed: Long,
        predatorId: String = "lion",
        preyId: String = "zebra",
    ): ChargeCost {
        val founders = listOf(predatorId to 1, preyId to 1)
        val config = WorldConfig("charge", SpeciesCatalog.SAVANNA, seed, founders, rules = rules)
        val world = EcoEngine.create(config)
        world.tick = 22
        world.meanTemperature = 250
        val hunter = world.animals.first { it.species.id == predatorId }
        val prey = world.animals.first { it.species.id == preyId }
        val reach = hunter.species.hunting!!.chargeDistance
        val (x, z) = (4000..17000 step 1000).flatMap { x -> (4000..20000 step 1000).map { x to it } }.first { (x, z) ->
            world.map.waterBodies.all {
                val dx = (it.x - x).toDouble()
                val dz = (it.z - z).toDouble()
                sqrt(dx * dx + dz * dz) > it.radius + 3500
            }
        }
        hunter.x = x
        hunter.z = z
        prey.x = x + reach
        prey.z = z
        hunter.targetId = prey.id
        hunter.activity = Activity.Stalking
        hunter.energy = hunter.species.maxEnergy / 4
        hunter.hydration = hunter.species.maxHydration
        val energy = hunter.energy
        val hydration = hunter.hydration
        EcoEngine.step(world)
        return ChargeCost(hunter.sprinted, energy - hunter.energy, hydration - hunter.hydration, hunter.activity)
    }

    @Test
    fun aChargeThatEndsInAStrikeStillCostsSprintEffortUnderRuleTwo() {
        var charges = 0
        for (seed in 1L..20L) {
            val (sprinted, cost) = chargeCost(rules = 2, seed = seed)
            val (_, oldCost) = chargeCost(rules = 1, seed = seed)
            assertTrue(sprinted, "seed $seed")
            assertTrue(cost >= 42 * 280 / 100, "seed $seed cost $cost")
            assertTrue(oldCost < 42 * 280 / 100, "rule 1 keeps its recorded cost, seed $seed")
            charges++
        }
        assertEquals(20, charges)
    }

    @Test
    fun everyPredatorPaysTheVersionedEnergyAndWaterCostForSuccessfulAndFailedCharges() {
        for ((predatorId, preyId) in listOf("lion" to "zebra", "wolf" to "deer", "fox" to "rabbit")) {
            val outcomes = mutableSetOf<Activity>()
            for (seed in 1L..20L) {
                val current = chargeCost(2, seed, predatorId, preyId)
                val legacy = chargeCost(1, seed, predatorId, preyId)
                val context = "$predatorId seed $seed ${current.activity}"
                assertTrue(current.sprinted && legacy.sprinted, context)
                assertEquals(legacy.activity, current.activity, context)
                assertEquals(117, current.energy, context)
                assertEquals(63, current.hydration, context)
                assertEquals(if (legacy.activity == Activity.Feeding) 37 else 29, legacy.energy, context)
                assertEquals(42, legacy.hydration, context)
                outcomes += current.activity
            }
            assertEquals(setOf(Activity.Feeding, Activity.Resting), outcomes, predatorId)
        }
    }

    @Test
    fun rulesAreSavedAndOldSavesReplayWithRuleOne() {
        val world = EcoEngine.create(savanna)
        EcoEngine.run(world, 40)
        val saved = SaveCodec.capture(world, "rules")
        assertEquals(Eco.RULES, SaveCodec.decode(SaveCodec.encode(listOf(saved))).single().config.rules)

        val legacyWorld = EcoEngine.create(savanna.copy(rules = 1))
        EcoEngine.run(legacyWorld, 30 * Eco.HOURS_PER_DAY)
        val legacyText = SaveCodec.encode(listOf(SaveCodec.capture(legacyWorld, "old")))
            .lines().filterNot { it.startsWith("rules=") }.joinToString("\n")
        val legacy = SaveCodec.decode(legacyText).single()
        assertEquals(1, legacy.config.rules)
        assertEquals(legacyWorld.stateHash(), SaveCodec.restore(legacy).stateHash())
    }

    @Test
    fun unreadableSavesAreKeptWhenTheLibraryIsWritten() {
        val world = EcoEngine.create(savanna)
        val good = SaveCodec.capture(world, "good")
        val future = SaveCodec.encode(listOf(good)).replace("rules=${Eco.RULES}", "rules=99")
        val newer = "meadowfork-ecosystem 7\nname=from the future"
        val library = SaveCodec.read(SaveCodec.encode(listOf(good)) + "\n---\n" + future + "\n---\n" + newer)
        assertEquals(1, library.saves.size)
        assertEquals(2, library.unreadable.size)
        val rewritten = SaveCodec.read(SaveCodec.encode(library.saves, library.unreadable))
        assertEquals(1, rewritten.saves.size)
        assertEquals(library.unreadable, rewritten.unreadable)
    }

    @Test
    fun worldsPastTheReplayLimitAreRefusedBeforeSaving() {
        val world = EcoEngine.create(savanna)
        world.tick = SaveCodec.MAX_DAYS * Eco.HOURS_PER_DAY
        assertTrue(SaveCodec.canSave(world))
        assertEquals(1, SaveCodec.decode(SaveCodec.encode(listOf(SaveCodec.capture(world, "edge")))).size)
        world.tick++
        assertFalse(SaveCodec.canSave(world))
    }

    @Test
    fun totalsSinceCreationStartFromTheFoundersAndCountDayZeroBirths() {
        val world = EcoEngine.create(savanna)
        EcoEngine.run(world, 80 * Eco.HOURS_PER_DAY)
        val totals = Insights.totals(world, 0)
        val founders = savanna.founders.toMap()
        for (entry in totals.species) {
            assertEquals(founders[entry.traits.id] ?: 0, entry.start, entry.traits.id)
            assertEquals(
                entry.end,
                entry.start + entry.births + entry.introduced - entry.removed - entry.totalDeaths,
                entry.traits.id,
            )
        }
        val dayZeroBirths = world.history.first().species.sumOf { it.births }
        val recorded = world.history.sumOf { day -> day.species.sumOf { it.births } }
        assertEquals(recorded, totals.species.sumOf { it.births })
        assertTrue(dayZeroBirths > 0, "This fixture must exercise the day-zero birth reporting boundary")
    }

    @Test
    fun halvingVegetationShowsUpInAbsoluteGrass() {
        val world = EcoEngine.create(savanna)
        EcoEngine.run(world, 5 * Eco.HOURS_PER_DAY)
        val changed = EcoEngine.fork(world, ScaleVegetation(50))
        val before = Insights.totals(world, world.day)
        val after = Insights.totals(changed, world.day)
        assertTrue(after.grassKilograms * 10 < before.grassKilograms * 6)
        assertTrue(Insights.explain(before, after).any { it.startsWith("Grass ended at") && it.contains(" t ") })
    }

    @Test
    fun removingASpeciesIsNotReportedAsDyingOut() {
        val world = EcoEngine.create(savanna)
        EcoEngine.run(world, 3 * Eco.HOURS_PER_DAY + 5)
        EcoEngine.apply(world, RemoveSpecies("lion"))
        EcoEngine.run(world, 3 * Eco.HOURS_PER_DAY)
        assertTrue(world.events.none { it.kind == EventKind.Extinction && it.text.startsWith("Lions") })
        assertTrue(world.events.any { it.kind == EventKind.Change && it.text == "Remove all lions" })
    }
}
