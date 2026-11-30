package com.avinash.meadowfork.ecology

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SaveAdmissionTest {
    private val config = Presets.all.first { it.id == "savanna-classic" }.config
    private val lastTick = SaveCodec.MAX_DAYS * Eco.HOURS_PER_DAY

    @Test
    fun captureRechecksTheLimitAfterAnEarlierSaveEligibilityCheck() {
        val world = EcoEngine.create(config)
        world.tick = lastTick
        assertTrue(SaveCodec.canSave(world))
        world.tick++
        val problem = assertFailsWith<IllegalArgumentException> { SaveCodec.capture(world, "Too late") }
        assertTrue(problem.message.orEmpty().contains(SaveCodec.MAX_DAYS.toString()))
    }

    @Test
    fun negativeAgeCannotBeAdvertisedOrCapturedAsSaveable() {
        val world = EcoEngine.create(config)
        world.tick = -1
        val capture = runCatching { SaveCodec.capture(world, "Invalid") }
        assertFalse(SaveCodec.canSave(world))
        assertTrue(capture.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun encodingRejectsUnsupportedDirectlyConstructedSaveRecords() {
        val accepted = listOf(-1, lastTick + 1, Int.MAX_VALUE).filter { tick ->
            val invalid = SavedWorld("Invalid", config, emptyList(), tick)
            runCatching { SaveCodec.encode(listOf(invalid)) }.isSuccess
        }
        assertTrue(accepted.isEmpty(), "Unsupported save ages were encoded: $accepted")
    }

    @Test
    fun restoringANegativeAgeFailsInsteadOfReturningANewWorld() {
        val invalid = SavedWorld("Invalid", config, emptyList(), -1)
        assertFailsWith<IllegalArgumentException> { SaveCodec.restore(invalid) }
    }

    @Test
    fun restoringAnOverLimitAgeIsRejectedBeforeReplay() {
        for (tick in listOf(lastTick + 1, Int.MAX_VALUE)) {
            val invalid = SavedWorld("Invalid", config, emptyList(), tick)
            assertFailsWith<IllegalArgumentException> { SaveCodec.restore(invalid) }
        }
    }

    @Test
    fun exactlyTheReplayLimitStillRoundTripsItsMetadataForLegacyRules() {
        val world = EcoEngine.create(config.copy(rules = 1))
        world.tick = lastTick
        val encoded = SaveCodec.encode(listOf(SaveCodec.capture(world, "Boundary")))
            .lines().filterNot { it.startsWith("rules=") }.joinToString("\n")
        val restoredMetadata = SaveCodec.decode(encoded).single()
        assertEquals(lastTick, restoredMetadata.ticks)
        assertEquals(1, restoredMetadata.config.rules)
        assertEquals(config.seed, restoredMetadata.config.seed)
    }

    @Test
    fun preexistingOverLimitBlocksArePreservedWhenOtherSavesAreUpdated() {
        val world = EcoEngine.create(config)
        val good = SaveCodec.capture(world, "Supported")
        val encoded = SaveCodec.encode(listOf(good))
        val oldUnsupportedBlock = encoded.replace("ticks=0", "ticks=${lastTick + 1}")
        val library = SaveCodec.read(encoded + "\n---\n" + oldUnsupportedBlock)
        assertEquals(1, library.saves.size)
        assertEquals(listOf(oldUnsupportedBlock), library.unreadable)
        val updated = SaveCodec.capture(world, "Another world")
        val rewritten = SaveCodec.read(SaveCodec.encode(library.saves + updated, library.unreadable))
        assertEquals(listOf("Supported", "Another world"), rewritten.saves.map { it.name })
        assertEquals(listOf(oldUnsupportedBlock), rewritten.unreadable)
    }

    @Test
    fun unreadableRecordsRetainTheirExactContentsWhenRewritten() {
        val unreadable = " \nmeadowfork-ecosystem 7\nname=Future world   \n "
        val library = SaveCodec.read(unreadable)
        assertEquals(listOf(unreadable), library.unreadable)
        assertEquals(unreadable, SaveCodec.encode(library.saves, library.unreadable))
    }
}
