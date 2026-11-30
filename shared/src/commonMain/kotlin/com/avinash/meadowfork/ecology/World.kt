package com.avinash.meadowfork.ecology

import kotlin.math.sqrt

object Eco {
    const val CELL = 1000
    const val HOURS_PER_DAY = 24
    const val SEASON_DAYS = 10
    const val YEAR_DAYS = 40
    const val MAX_ANIMALS = 400
    const val FALLEN_TICKS = 4
    const val MIN_DRINKABLE = 50_000
    const val RULES = 2
}

enum class Activity(val label: String) {
    Resting("Resting"),
    Exploring("Exploring"),
    FollowingHerd("Staying with its group"),
    SeekingWater("Walking to water"),
    Drinking("Drinking"),
    Thirsty("Searching for water"),
    SearchingFood("Searching for food"),
    Grazing("Grazing"),
    Browsing("Browsing leaves"),
    Stalking("Stalking prey"),
    Charging("Charging at prey"),
    Feeding("Feeding at a kill"),
    Fleeing("Fleeing a predator"),
}

enum class Fate(val label: String) {
    Predation("Killed by predators"),
    Starvation("Starved"),
    Thirst("Died of thirst"),
    Exposure("Heat or cold stress"),
    OldAge("Old age"),
}

data class WorldConfig(
    val name: String,
    val environmentId: String,
    val seed: Long,
    val founders: List<Pair<String, Int>>,
    val vegetationPercent: Int = 100,
    val waterPercent: Int = 100,
    val startSeason: Int = 0,
    val rules: Int = Eco.RULES,
)

class Animal(
    val id: Int,
    val species: Traits,
    val motherId: Int,
    val bornDay: Int,
    val lifespanDays: Int,
    var x: Int,
    var z: Int,
    var energy: Int,
    var hydration: Int,
    var lastBirthDay: Int,
) {
    var activity = Activity.Resting
    var targetId = -1
    var threatId = -1
    var chaseTicks = 0
    var cooldown = 0
    var heading = 0
    var revealedTick = -100
    var prevX = x
    var prevZ = z
    var sprinted = false
    var dead = false

    val female: Boolean get() = id % 2 == 0

    fun ageDays(day: Int): Int = day - bornDay

    fun isAdult(day: Int): Boolean = ageDays(day) >= species.maturityDays

    fun growthPermille(day: Int): Int = (ageDays(day) * 1000 / species.maturityDays).coerceIn(0, 1000)

    fun massGrams(day: Int): Int {
        val growth = (species.adultMassGrams - species.birthMassGrams).toLong() * growthPermille(day) / 1000
        return species.birthMassGrams + growth.toInt()
    }

    fun rationGrams(day: Int): Int =
        (species.dailyFoodGrams.toLong() * (300 + 700 * growthPermille(day) / 1000) / 1000).toInt().coerceAtLeast(1)

    fun copy(): Animal = Animal(id, species, motherId, bornDay, lifespanDays, x, z, energy, hydration, lastBirthDay)
        .also {
            it.activity = activity
            it.targetId = targetId
            it.threatId = threatId
            it.chaseTicks = chaseTicks
            it.cooldown = cooldown
            it.heading = heading
            it.revealedTick = revealedTick
            it.prevX = prevX
            it.prevZ = prevZ
            it.sprinted = sprinted
        }
}

class Carcass(val x: Int, val z: Int, var grams: Int, val speciesIndex: Int)

class Fallen(
    val id: Int,
    val species: Traits,
    val x: Int,
    val z: Int,
    val growthPermille: Int,
    val fate: Fate,
    val tick: Int,
    val killerId: Int = -1,
)

class SpeciesDay(
    val speciesId: String,
    val count: Int,
    val births: Int,
    val deaths: List<Int>,
    val introduced: Int = 0,
    val removed: Int = 0,
)

class DayRecord(
    val day: Int,
    val species: List<SpeciesDay>,
    val grassPercent: Int,
    val browsePercent: Int,
    val waterPercent: Int,
    val grassKilograms: Int,
    val waterCubicMetres: Int,
    val temperatureC: Int,
    val rainMm: Int,
    val moisturePercent: Int,
    val season: Int,
    val drought: Boolean,
) {
    fun count(speciesId: String): Int = species.firstOrNull { it.speciesId == speciesId }?.count ?: 0
}

enum class EventKind { Extinction, Birth, Water, Climate, Change }

class EcoEvent(val day: Int, val kind: EventKind, val text: String)

class World(val config: WorldConfig, val environment: Environment, val map: WorldMap) {
    var tick = 0
    var nextId = 0
    var groupCounter = 0
    var vegetationScale = 100
    var waterScale = 100
    var moisture = 0
    var drought = false
    var temperature = 0
    var meanTemperature = 0
    var rainToday = 0
    val animals = ArrayList<Animal>()
    val grass = IntArray(map.cells)
    val browse = IntArray(map.cells)
    val waterVolume = IntArray(map.waterBodies.size)
    val waterDry = BooleanArray(map.waterBodies.size)
    val carcasses = ArrayList<Carcass>()
    val fallen = ArrayList<Fallen>()
    val history = ArrayList<DayRecord>()
    val events = ArrayList<EcoEvent>()
    val log = ArrayList<TimedIntervention>()
    val founded = IntArray(SpeciesCatalog.all.size)
    val births = IntArray(SpeciesCatalog.all.size)
    val introduced = IntArray(SpeciesCatalog.all.size)
    val removed = IntArray(SpeciesCatalog.all.size)
    val deaths = Array(SpeciesCatalog.all.size) { IntArray(Fate.entries.size) }
    val kills = Array(SpeciesCatalog.all.size) { IntArray(SpeciesCatalog.all.size) }
    val everPresent = BooleanArray(SpeciesCatalog.all.size)
    val hadBirth = BooleanArray(SpeciesCatalog.all.size)

    val day: Int get() = tick / Eco.HOURS_PER_DAY
    val hour: Int get() = tick % Eco.HOURS_PER_DAY
    val seed: Long get() = config.seed

    fun count(traits: Traits): Int = animals.count { it.species === traits && !it.dead }

    fun find(id: Int): Animal? = animals.firstOrNull { it.id == id }

    fun grassCapacity(cell: Int): Int = (map.grassCapacity[cell].toLong() * vegetationScale / 100).toInt()

    fun browseCapacity(cell: Int): Int = (map.browseCapacity[cell].toLong() * vegetationScale / 100).toInt()

    fun waterCapacity(body: Int): Int = (map.waterBodies[body].capacityMillilitres.toLong() * waterScale / 100).toInt()

    fun waterRadius(body: Int): Int {
        val capacity = map.waterBodies[body].capacityMillilitres
        if (waterVolume[body] < Eco.MIN_DRINKABLE) return 0
        val fill = (waterVolume[body].toLong() * 10_000 / capacity).coerceAtMost(15_000)
        return (map.waterBodies[body].radius * sqrt(fill.toDouble()).toInt() / 100).coerceAtLeast(300)
    }

    fun grassPercent(): Int = percentOf(grass) { grassCapacity(it) }

    fun grassKilograms(): Int = (grass.sumOf { it.toLong() } / 1000).toInt()

    fun waterCubicMetres(): Int = (waterVolume.sumOf { it.toLong() } / 1_000_000).toInt()

    fun browsePercent(): Int = percentOf(browse) { browseCapacity(it) }

    fun waterPercent(): Int {
        var volume = 0L
        var capacity = 0L
        for (body in waterVolume.indices) {
            volume += waterVolume[body]
            capacity += map.waterBodies[body].capacityMillilitres
        }
        return if (capacity == 0L) 0 else (volume * 100 / capacity).toInt()
    }

    fun kill(animal: Animal, fate: Fate, killerId: Int = -1) {
        if (animal.dead) return
        animal.dead = true
        deaths[animal.species.index][fate.ordinal]++
        val growth = animal.growthPermille(day)
        fallen += Fallen(animal.id, animal.species, animal.x, animal.z, growth, fate, tick, killerId)
    }

    fun copy(): World = World(config, environment, map).also { other ->
        other.tick = tick
        other.nextId = nextId
        other.groupCounter = groupCounter
        other.vegetationScale = vegetationScale
        other.waterScale = waterScale
        other.moisture = moisture
        other.drought = drought
        other.temperature = temperature
        other.meanTemperature = meanTemperature
        other.rainToday = rainToday
        animals.forEach { if (!it.dead) other.animals += it.copy() }
        grass.copyInto(other.grass)
        browse.copyInto(other.browse)
        waterVolume.copyInto(other.waterVolume)
        waterDry.copyInto(other.waterDry)
        carcasses.forEach { other.carcasses += Carcass(it.x, it.z, it.grams, it.speciesIndex) }
        other.fallen += fallen
        other.history += history
        other.events += events
        other.log += log
        founded.copyInto(other.founded)
        births.copyInto(other.births)
        introduced.copyInto(other.introduced)
        removed.copyInto(other.removed)
        for (index in deaths.indices) {
            deaths[index].copyInto(other.deaths[index])
            kills[index].copyInto(other.kills[index])
        }
        everPresent.copyInto(other.everPresent)
        hadBirth.copyInto(other.hadBirth)
    }

    fun stateHash(): Long {
        var hash = -0x340d631b7bdddcdbL
        fun mix(value: Int) {
            hash = (hash xor value.toLong()) * 0x100000001b3L
        }
        mix(tick)
        mix(nextId)
        mix(moisture)
        mix(if (drought) 1 else 0)
        mix(vegetationScale)
        mix(waterScale)
        for (animal in animals) {
            mix(animal.id)
            mix(animal.species.index)
            mix(animal.x)
            mix(animal.z)
            mix(animal.energy)
            mix(animal.hydration)
            mix(animal.activity.ordinal)
            mix(animal.bornDay)
            mix(animal.lastBirthDay)
        }
        grass.forEach(::mix)
        browse.forEach(::mix)
        waterVolume.forEach(::mix)
        carcasses.forEach { mix(it.grams) }
        return hash
    }

    private inline fun percentOf(values: IntArray, capacity: (Int) -> Int): Int {
        var total = 0L
        var limit = 0L
        for (cell in values.indices) {
            total += values[cell]
            limit += capacity(cell)
        }
        return if (limit == 0L) 0 else (total * 100 / limit).toInt()
    }
}
