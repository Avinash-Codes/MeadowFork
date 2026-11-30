package com.avinash.meadowfork.simulation

enum class DrawPurpose(val code: Int) {
    InitialGrassReady(1),
    InitialGrassTimer(2),
    FounderPlacement(3),
    Movement(4),
    Reproduction(5),
}

object KeyedRandom {
    private const val GAMMA = 0x9E3779B97F4A7C15uL

    private fun mix(input: ULong): ULong {
        var x = (input xor (input shr 30)) * 0xBF58476D1CE4E5B9uL
        x = (x xor (x shr 27)) * 0x94D049BB133111EBuL
        return x xor (x shr 31)
    }

    fun draw(seed: Long, day: Int, purpose: DrawPurpose, entity: List<Int>, bound: Int): Int =
        draw(seed, day, purpose.code, entity, bound)

    fun draw(seed: Long, day: Int, purposeCode: Int, entity: List<Int>, bound: Int): Int {
        require(seed >= 0 && day >= 0 && bound > 0 && entity.all { it >= 0 })
        var state = mix(seed.toULong() + GAMMA)
        for (part in listOf(day, purposeCode, entity.size) + entity) {
            state = mix((state xor part.toULong()) + GAMMA)
        }
        return (state % bound.toULong()).toInt()
    }

    fun roll(seed: Long, tick: Int, purposeCode: Int, id: Int, salt: Int, bound: Int): Int {
        var state = mix(seed.toULong() + GAMMA)
        state = mix((state xor tick.toULong()) + GAMMA)
        state = mix((state xor purposeCode.toULong()) + GAMMA)
        state = mix((state xor 2uL) + GAMMA)
        state = mix((state xor id.toULong()) + GAMMA)
        state = mix((state xor salt.toULong()) + GAMMA)
        return (state % bound.toULong()).toInt()
    }
}
