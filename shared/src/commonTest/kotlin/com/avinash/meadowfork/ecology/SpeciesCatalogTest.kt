package com.avinash.meadowfork.ecology

import com.avinash.meadowfork.simulation.KeyedRandom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpeciesCatalogTest {

    private fun traits(id: String) = SpeciesCatalog.get(id)

    @Test
    fun everySpeciesDefinitionIsValid() {
        for (species in SpeciesCatalog.all) {
            assertEquals(emptyList(), SpeciesCatalog.validate(species), species.id)
        }
        assertEquals(SpeciesCatalog.all.size, SpeciesCatalog.all.map { it.id }.toSet().size)
        SpeciesCatalog.all.forEachIndexed { index, species -> assertEquals(index, species.index) }
    }

    @Test
    fun validationCatchesBrokenDefinitions() {
        val lion = traits("lion")
        assertTrue(SpeciesCatalog.validate(lion.copy(hunting = null)).isNotEmpty())
        assertTrue(SpeciesCatalog.validate(lion.copy(notes = emptyList())).isNotEmpty())
        assertTrue(SpeciesCatalog.validate(traits("zebra").copy(plantSharePercent = 40)).isNotEmpty())
        assertTrue(SpeciesCatalog.validate(traits("deer").copy(comfortMinC = 30)).isNotEmpty())
    }

    @Test
    fun eachEnvironmentHasFourNativeSpecies() {
        for (environment in Environments.all) {
            assertEquals(4, environment.nativeSpecies.size)
            for (id in environment.nativeSpecies) assertTrue(traits(id).isNativeTo(environment.id), id)
            assertEquals(4, environment.seasons.size)
        }
        assertFalse(traits("sheep").isNativeTo(SpeciesCatalog.SAVANNA))
        assertFalse(traits("lion").isNativeTo(SpeciesCatalog.TEMPERATE))
    }

    @Test
    fun predatorPreyEligibilityFollowsBodySizeAndDiet() {
        fun adult(predator: String, prey: String) =
            Hunt.canHunt(traits(predator), traits(prey), traits(prey).adultMassGrams)
        fun newborn(predator: String, prey: String) =
            Hunt.canHunt(traits(predator), traits(prey), traits(prey).birthMassGrams)

        assertTrue(adult("lion", "zebra"))
        assertTrue(adult("lion", "gazelle"))
        assertTrue(adult("lion", "deer"))
        assertFalse(adult("lion", "elephant"))
        assertTrue(newborn("lion", "elephant"))
        assertFalse(adult("lion", "rabbit"))
        assertFalse(adult("lion", "wolf"))
        assertTrue(adult("wolf", "deer"))
        assertFalse(adult("wolf", "rabbit"))
        assertFalse(adult("wolf", "elephant"))
        assertTrue(adult("fox", "rabbit"))
        assertFalse(adult("fox", "deer"))
        assertFalse(adult("fox", "zebra"))
        for (species in SpeciesCatalog.all) {
            assertFalse(Hunt.canHunt(species, species, species.adultMassGrams), "${species.id} hunts itself")
            if (species.diet == DietKind.Herbivore) {
                for (prey in SpeciesCatalog.all) assertFalse(Hunt.everHunts(species, prey))
            }
        }
    }

    @Test
    fun huntsAreHarderAgainstDefendedOrOversizedPrey() {
        val lion = traits("lion")
        fun animal(id: String, ageDays: Int) = traits(id).let {
            Animal(1, it, -1, -ageDays, it.lifespanDays, 0, 0, it.maxEnergy, it.maxHydration, 0)
        }
        val zebra = animal("zebra", 300)
        val foal = animal("zebra", 5)
        val calf = animal("elephant", 5)
        val alone = Hunt.strikeChance(lion, zebra, 0, allies = 0, defenders = 0)
        assertTrue(Hunt.strikeChance(lion, zebra, 0, allies = 2, defenders = 0) > alone)
        assertTrue(Hunt.strikeChance(lion, foal, 0, allies = 0, defenders = 0) > alone)
        assertTrue(Hunt.strikeChance(lion, zebra, 0, allies = 0, defenders = 3) < alone)
        assertTrue(Hunt.strikeChance(lion, calf, 0, allies = 0, defenders = 3) <= 3)
        assertTrue(Hunt.preference(lion.hunting!!, zebra.massGrams(0)) > Hunt.preference(lion.hunting, 22_000))
    }

    @Test
    fun speciesDifferInFeedingAndWaterNeeds() {
        assertTrue(traits("zebra").grazeSharePercent > traits("deer").grazeSharePercent)
        assertTrue(traits("elephant").dailyFoodGrams > traits("zebra").dailyFoodGrams * 5)
        assertTrue(traits("elephant").dailyWaterMillilitres > traits("zebra").dailyWaterMillilitres * 5)
        assertTrue(traits("gazelle").waterFromFoodPercent > traits("zebra").waterFromFoodPercent)
        assertTrue(traits("gazelle").cropFloorPercent < traits("zebra").cropFloorPercent)
        assertEquals(0, traits("lion").plantSharePercent)
        assertTrue(traits("fox").plantSharePercent in 1..99)
        assertEquals(SpeciesCatalog.all.size, SpeciesCatalog.all.map { it.dailyFoodGrams }.toSet().size)
    }

    @Test
    fun allocationFreeRollMatchesKeyedDraw() {
        for (id in 0..20) {
            assertEquals(
                KeyedRandom.draw(42, 7, 19, listOf(id, 3), 1000),
                KeyedRandom.roll(42, 7, 19, id, 3, 1000),
            )
        }
    }
}
