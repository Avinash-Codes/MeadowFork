package com.avinash.meadowfork.ecology

internal object Metrics {
    fun record(world: World) {
        val previous = world.history.lastOrNull()
        val counts = IntArray(SpeciesCatalog.all.size)
        for (animal in world.animals) counts[animal.species.index]++
        val species = SpeciesCatalog.all.filter { world.everPresent[it.index] }.map { traits ->
            SpeciesDay(
                speciesId = traits.id,
                count = counts[traits.index],
                births = world.births[traits.index],
                deaths = world.deaths[traits.index].toList(),
                introduced = world.introduced[traits.index],
                removed = world.removed[traits.index],
            )
        }
        for (entry in species) {
            if (entry.count == 0 && entry.removed == 0 && (previous?.count(entry.speciesId) ?: 0) > 0) {
                val name = SpeciesCatalog.get(entry.speciesId).plural
                world.events += EcoEvent(world.day, EventKind.Extinction, "$name died out")
            }
        }
        world.history += DayRecord(
            day = world.day,
            species = species,
            grassPercent = world.grassPercent(),
            browsePercent = world.browsePercent(),
            waterPercent = world.waterPercent(),
            grassKilograms = world.grassKilograms(),
            waterCubicMetres = world.waterCubicMetres(),
            temperatureC = world.meanTemperature / 10,
            rainMm = world.rainToday,
            moisturePercent = world.moisture / 10,
            season = Climate.season(world, world.day),
            drought = world.drought,
        )
        world.births.fill(0)
        world.introduced.fill(0)
        world.removed.fill(0)
        world.deaths.forEach { it.fill(0) }
    }
}

class SpeciesTotals(
    val traits: Traits,
    val start: Int,
    val end: Int,
    val births: Int,
    val deaths: List<Int>,
    val introduced: Int = 0,
    val removed: Int = 0,
) {
    val totalDeaths: Int get() = deaths.sum()

    fun deaths(fate: Fate): Int = deaths[fate.ordinal]
}

class WorldTotals(
    val fromDay: Int,
    val toDay: Int,
    val species: List<SpeciesTotals>,
    val grassPercent: Int,
    val browsePercent: Int,
    val waterPercent: Int,
    val grassKilograms: Int,
    val waterCubicMetres: Int,
) {
    fun of(speciesId: String): SpeciesTotals? = species.firstOrNull { it.traits.id == speciesId }
}

class PopulationCheckpoint internal constructor(
    internal val counts: List<Int>,
    internal val births: List<Int>,
    internal val deaths: List<List<Int>>,
    internal val introduced: List<Int>,
    internal val removed: List<Int>,
)

object Insights {

    fun checkpoint(world: World): PopulationCheckpoint {
        val births = world.births.copyOf()
        val deaths = Array(SpeciesCatalog.all.size) { world.deaths[it].copyOf() }
        val introduced = world.introduced.copyOf()
        val removed = world.removed.copyOf()
        for (record in world.history) {
            for (entry in record.species) {
                val index = SpeciesCatalog.get(entry.speciesId).index
                births[index] += entry.births
                introduced[index] += entry.introduced
                removed[index] += entry.removed
                for (fate in Fate.entries) deaths[index][fate.ordinal] += entry.deaths[fate.ordinal]
            }
        }
        return PopulationCheckpoint(
            SpeciesCatalog.all.map(world::count), births.toList(), deaths.map { it.toList() },
            introduced.toList(), removed.toList(),
        )
    }

    fun totals(world: World, fromDay: Int, baseline: PopulationCheckpoint? = null): WorldTotals {
        val fromCreation = fromDay == 0 && baseline == null
        val records = world.history.filter { fromCreation || it.day > fromDay }
        val startRecord = world.history.firstOrNull { it.day == fromDay } ?: world.history.firstOrNull()
        val counts = IntArray(SpeciesCatalog.all.size)
        for (animal in world.animals) counts[animal.species.index]++
        val current = if (baseline != null) checkpoint(world) else null
        val species = SpeciesCatalog.all.filter { world.everPresent[it.index] }.map { traits ->
            val deaths = IntArray(Fate.entries.size)
            var births = world.births[traits.index]
            var introduced = world.introduced[traits.index]
            var removed = world.removed[traits.index]
            for (fate in Fate.entries) deaths[fate.ordinal] = world.deaths[traits.index][fate.ordinal]
            for (record in records) {
                val entry = record.species.firstOrNull { it.speciesId == traits.id } ?: continue
                births += entry.births
                introduced += entry.introduced
                removed += entry.removed
                for (fate in Fate.entries) deaths[fate.ordinal] += entry.deaths[fate.ordinal]
            }
            val index = traits.index
            if (baseline != null && current != null) {
                births = current.births[index] - baseline.births[index]
                introduced = current.introduced[index] - baseline.introduced[index]
                removed = current.removed[index] - baseline.removed[index]
                for (fate in Fate.entries) {
                    deaths[fate.ordinal] = current.deaths[index][fate.ordinal] - baseline.deaths[index][fate.ordinal]
                }
            }
            SpeciesTotals(
                traits = traits,
                start = when {
                    baseline != null -> baseline.counts[index]
                    fromCreation -> world.founded[index]
                    else -> startRecord?.count(traits.id)
                        ?: (counts[index] - births - introduced + removed + deaths.sum())
                },
                end = counts[traits.index],
                births = births,
                deaths = deaths.toList(),
                introduced = introduced,
                removed = removed,
            )
        }
        return WorldTotals(
            fromDay = fromDay,
            toDay = world.day,
            species = species,
            grassPercent = world.grassPercent(),
            browsePercent = world.browsePercent(),
            waterPercent = world.waterPercent(),
            grassKilograms = world.grassKilograms(),
            waterCubicMetres = world.waterCubicMetres(),
        )
    }

    private fun differs(changed: Int, original: Int): Boolean =
        kotlin.math.abs(changed - original) * 20L >= maxOf(changed, original, 1)

    fun mainCause(totals: SpeciesTotals): Fate? =
        Fate.entries.maxByOrNull { totals.deaths(it) }?.takeIf { totals.deaths(it) > 0 }

    fun explain(original: WorldTotals, changed: WorldTotals): List<String> = buildList {
        val ids = (original.species + changed.species).map { it.traits.id }.distinct()
        for (id in ids) {
            val before = original.of(id)
            val after = changed.of(id)
            val traits = (before ?: after)?.traits ?: continue
            val name = traits.plural
            val endBefore = before?.end ?: 0
            val endAfter = after?.end ?: 0
            if (endBefore == endAfter) continue
            val direction = if (endAfter > endBefore) "more" else "fewer"
            var sentence = "$name: $endAfter in the changed world against $endBefore, so $direction."
            for (fate in Fate.entries) {
                val was = before?.deaths(fate) ?: 0
                val now = after?.deaths(fate) ?: 0
                if (kotlin.math.abs(now - was) >= 2 && kotlin.math.abs(now - was) * 4 >= maxOf(was, now)) {
                    sentence += " ${fate.label}: $now against $was."
                }
            }
            val bornBefore = before?.births ?: 0
            val bornAfter = after?.births ?: 0
            if (kotlin.math.abs(bornAfter - bornBefore) >= 2) sentence += " Births: $bornAfter against $bornBefore."
            if ((before?.introduced ?: 0) != (after?.introduced ?: 0)) {
                sentence += " Introduced: ${after?.introduced ?: 0} against ${before?.introduced ?: 0}."
            }
            if ((before?.removed ?: 0) != (after?.removed ?: 0)) {
                sentence += " Removed: ${after?.removed ?: 0} against ${before?.removed ?: 0}."
            }
            add(sentence)
        }
        if (differs(changed.grassKilograms, original.grassKilograms)) {
            add("Grass ended at ${changed.grassKilograms / 1000} t against ${original.grassKilograms / 1000} t.")
        }
        if (kotlin.math.abs(changed.browsePercent - original.browsePercent) >= 5) {
            add(
                "Browse ended at ${changed.browsePercent}% of what the land could grow against " +
                    "${original.browsePercent}%.",
            )
        }
        if (differs(changed.waterCubicMetres, original.waterCubicMetres)) {
            add("Water ended at ${changed.waterCubicMetres} m³ against ${original.waterCubicMetres} m³.")
        }
        if (isEmpty()) add("Both worlds ended alike. This change made little difference over this period.")
    }
}
