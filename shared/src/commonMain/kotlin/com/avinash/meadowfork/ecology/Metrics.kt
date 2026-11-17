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
            )
        }
        for (entry in species) {
            if (entry.count == 0 && (previous?.count(entry.speciesId) ?: 0) > 0) {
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
            temperatureC = world.meanTemperature / 10,
            rainMm = world.rainToday,
            moisturePercent = world.moisture / 10,
            season = Climate.season(world, world.day),
            drought = world.drought,
        )
        world.births.fill(0)
        world.deaths.forEach { it.fill(0) }
    }
}

class SpeciesTotals(
    val traits: Traits,
    val start: Int,
    val end: Int,
    val births: Int,
    val deaths: List<Int>,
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
) {
    fun of(speciesId: String): SpeciesTotals? = species.firstOrNull { it.traits.id == speciesId }
}

object Insights {

    fun totals(world: World, fromDay: Int): WorldTotals {
        val records = world.history.filter { it.day > fromDay }
        val startRecord = world.history.firstOrNull { it.day == fromDay } ?: world.history.firstOrNull()
        val counts = IntArray(SpeciesCatalog.all.size)
        for (animal in world.animals) counts[animal.species.index]++
        val species = SpeciesCatalog.all.filter { world.everPresent[it.index] }.map { traits ->
            val deaths = IntArray(Fate.entries.size)
            var births = world.births[traits.index]
            for (fate in Fate.entries) deaths[fate.ordinal] = world.deaths[traits.index][fate.ordinal]
            for (record in records) {
                val entry = record.species.firstOrNull { it.speciesId == traits.id } ?: continue
                births += entry.births
                for (fate in Fate.entries) deaths[fate.ordinal] += entry.deaths[fate.ordinal]
            }
            SpeciesTotals(
                traits = traits,
                start = startRecord?.count(traits.id) ?: 0,
                end = counts[traits.index],
                births = births,
                deaths = deaths.toList(),
            )
        }
        return WorldTotals(
            fromDay = fromDay,
            toDay = world.day,
            species = species,
            grassPercent = world.grassPercent(),
            browsePercent = world.browsePercent(),
            waterPercent = world.waterPercent(),
        )
    }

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
            add(sentence)
        }
        if (kotlin.math.abs(changed.grassPercent - original.grassPercent) >= 5) {
            add("Grass ended at ${changed.grassPercent}% of capacity against ${original.grassPercent}%.")
        }
        if (kotlin.math.abs(changed.browsePercent - original.browsePercent) >= 5) {
            add("Browse ended at ${changed.browsePercent}% against ${original.browsePercent}%.")
        }
        if (kotlin.math.abs(changed.waterPercent - original.waterPercent) >= 5) {
            add("Water ended at ${changed.waterPercent}% against ${original.waterPercent}%.")
        }
        if (isEmpty()) add("Both worlds ended alike. This change made little difference over this period.")
    }
}
