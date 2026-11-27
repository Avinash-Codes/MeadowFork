package com.avinash.meadowfork.ecology

import kotlin.test.Test
import kotlin.test.assertEquals

class SaveValidationAuditTest {
    private val config = Presets.all.first { it.id == "savanna-classic" }.config

    private fun validSave(): String {
        val world = EcoEngine.create(config)
        EcoEngine.apply(world, SetDrought(true))
        EcoEngine.run(world, 1)
        EcoEngine.apply(world, SetDrought(false))
        return SaveCodec.encode(listOf(SaveCodec.capture(world, "Validation")))
    }

    @Test
    fun malformedDroughtValueIsRejectedRatherThanSilentlyTurningDroughtOff() {
        assertEquals(0, SaveCodec.decode(validSave().replace("drought:1", "drought:garbage")).size)
    }

    @Test
    fun outOfOrderInterventionsAreRejectedRatherThanMovedToTheWrongHour() {
        val malformed = validSave().replace("log=0:drought:1;1:drought:0", "log=1:drought:0;0:drought:1")
        assertEquals(0, SaveCodec.decode(malformed).size)
    }

    @Test
    fun extraInterventionFieldsAreRejected() {
        assertEquals(0, SaveCodec.decode(validSave().replace("drought:1", "drought:1:unexpected")).size)
    }

    @Test
    fun corruptBlockDoesNotDiscardAnIndependentValidWorld() {
        val broken = validSave().replace("seed=", "seed=not-a-number")
        assertEquals(1, SaveCodec.decode(validSave() + "\n---\n" + broken).size)
    }
}
