package com.avinash.meadowfork.ui

import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Fate
import com.avinash.meadowfork.ecology.Insights
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.SpeciesCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SandboxSessionTest {

    @Test
    fun sightingsComeFromRecordedEvents() {
        val session = SandboxSession(Presets.all.first { it.id == "savanna-classic" }.config)
        session.speedIndex = SPEEDS.lastIndex
        repeat(2400) { session.advance(1f / 30f) }
        val world = session.primary
        val hunts = session.sightings.count { it.kind == SightingKind.Hunt }
        val kills = SpeciesCatalog.all.sumOf { predator ->
            SpeciesCatalog.all.sumOf { world.kills[predator.index][it.index] }
        }
        val deaths = Insights.totals(world, 0).species.sumOf { it.deaths(Fate.Predation) }
        assertTrue(session.sightings.isNotEmpty())
        assertTrue(hunts <= kills)
        assertEquals(kills, deaths)
        for (found in session.sightings) {
            assertTrue(found.day <= world.day)
            if (found.kind == SightingKind.Hunt || found.kind == SightingKind.Birth) {
                assertTrue(found.x != null && found.z != null && found.focusId != null)
            }
        }
    }

    @Test
    fun sightingsDoNotChangeTheSimulation() {
        val config = Presets.all.first { it.id == "forest-classic" }.config
        val watched = SandboxSession(config)
        val plain = EcoEngine.create(config)
        repeat(300) { watched.advance(1f / 9f) }
        EcoEngine.run(plain, watched.primary.tick)
        assertEquals(plain.stateHash(), watched.primary.stateHash())
    }
}
