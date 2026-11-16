package com.avinash.meadowfork.experiment

import com.avinash.meadowfork.simulation.MeadowEngine
import com.avinash.meadowfork.simulation.MeadowRules
import com.avinash.meadowfork.simulation.Snapshot

enum class Intervention { None, RemoveWolves }

enum class Branch { Baseline, Comparison }

data class BranchTotals(
    val startSheep: Int,
    val sheepBorn: Int,
    val sheepEaten: Int,
    val sheepStarved: Int,
    val endSheep: Int,
    val endReadyGrass: Int,
)

class ForkRun(val seed: Long, val baseline: List<Snapshot>, val comparison: List<Snapshot>) {
    val forkDay: Int get() = baseline.first().world.day
    val endDay: Int get() = baseline.last().world.day

    fun history(branch: Branch) = when (branch) {
        Branch.Baseline -> baseline
        Branch.Comparison -> comparison
    }

    fun snapshot(branch: Branch, day: Int): Snapshot = history(branch)[day - forkDay]

    fun firstDayGrassBelow(branch: Branch, percent: Int): Int? =
        history(branch).drop(1)
            .firstOrNull { it.world.readyGrass * 100 < percent * MeadowRules.TILES }
            ?.world?.day

    fun totals(branch: Branch): BranchTotals {
        val history = history(branch)
        val afterFork = history.drop(1).map { it.events }
        return BranchTotals(
            startSheep = history.first().world.sheep.size,
            sheepBorn = afterFork.sumOf { it.sheepBorn },
            sheepEaten = afterFork.sumOf { it.sheepEaten },
            sheepStarved = afterFork.sumOf { it.sheepStarved },
            endSheep = history.last().world.sheep.size,
            endReadyGrass = history.last().world.readyGrass,
        )
    }
}

const val COMPARISON_DAYS = 70

fun meadowHistory(seed: Long, toDay: Int): List<Snapshot> {
    val engine = MeadowEngine(seed)
    return engine.run(Snapshot(engine.initialWorld()), toDay)
}

fun meadowAt(seed: Long, day: Int): Snapshot = meadowHistory(seed, day).last()

fun forkFrom(
    seed: Long,
    atFork: Snapshot,
    days: Int = COMPARISON_DAYS,
    intervention: Intervention = Intervention.RemoveWolves,
): ForkRun {
    val engine = MeadowEngine(seed)
    val endDay = atFork.world.day + days
    val copy = when (intervention) {
        Intervention.None -> atFork
        Intervention.RemoveWolves -> atFork.copy(
            world = atFork.world.copy(wolves = emptyList()),
            events = atFork.events.copy(wolvesRemoved = atFork.world.wolves.size),
        )
    }
    return ForkRun(seed, engine.run(atFork, endDay), engine.run(copy, endDay))
}

fun forkMeadow(
    seed: Long = 42,
    forkDay: Int = 28,
    endDay: Int = forkDay + COMPARISON_DAYS,
    intervention: Intervention = Intervention.RemoveWolves,
): ForkRun = forkFrom(seed, meadowAt(seed, forkDay), endDay - forkDay, intervention)
