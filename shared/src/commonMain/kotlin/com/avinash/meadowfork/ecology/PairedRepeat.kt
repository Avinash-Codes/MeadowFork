package com.avinash.meadowfork.ecology

class PairedOutcome(val seed: Long, val original: IntArray, val changed: IntArray) {
    fun difference(traits: Traits): Int = changed[traits.index] - original[traits.index]
}

object PairedRepeat {
    fun one(
        config: WorldConfig,
        log: List<TimedIntervention>,
        forkTick: Int,
        endTick: Int,
        change: Intervention,
        seed: Long,
    ): PairedOutcome {
        val original = EcoEngine.replay(config.copy(seed = seed), log.filter { it.tick <= forkTick }, forkTick)
        val changed = EcoEngine.fork(original, change)
        EcoEngine.run(original, endTick - forkTick)
        EcoEngine.run(changed, endTick - forkTick)
        return PairedOutcome(seed, counts(original), counts(changed))
    }

    private fun counts(world: World): IntArray =
        IntArray(SpeciesCatalog.all.size).also { counts -> world.animals.forEach { counts[it.species.index]++ } }
}
