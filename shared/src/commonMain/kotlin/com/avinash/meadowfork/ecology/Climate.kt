package com.avinash.meadowfork.ecology

import com.avinash.meadowfork.simulation.KeyedRandom

object Climate {
    private const val MOISTURE_PER_MM = 45
    private const val MAX_MOISTURE = 1000
    private const val DRY_GROWTH = 150

    fun dayOfYear(world: World, day: Int): Int =
        (day + world.config.startSeason * Eco.SEASON_DAYS) % Eco.YEAR_DAYS

    fun season(world: World, day: Int): Int = dayOfYear(world, day) / Eco.SEASON_DAYS

    fun seasonName(world: World): String = world.environment.seasons[season(world, world.day)].name

    fun meanTemperature(world: World, day: Int): Int {
        val seasons = world.environment.seasons
        val position = dayOfYear(world, day) - Eco.SEASON_DAYS / 2
        val index = position.floorDiv(Eco.SEASON_DAYS).mod(seasons.size)
        val within = position.mod(Eco.SEASON_DAYS)
        val from = seasons[index].meanTempC * 10
        val to = seasons[(index + 1) % seasons.size].meanTempC * 10
        return from + (to - from) * within / Eco.SEASON_DAYS
    }

    fun temperatureAt(world: World, hour: Int): Int {
        val fromPeak = kotlin.math.abs(hour - 14).let { minOf(it, Eco.HOURS_PER_DAY - it) }
        return world.meanTemperature + world.environment.dailySwingC * 10 * (6 - fromPeak) / 6
    }

    fun growthPermille(world: World): Int {
        val minimum = world.environment.growthMinTempC ?: return world.moisture
        val warmth = ((world.meanTemperature - minimum * 10) * 10).coerceIn(0, 1000)
        return world.moisture * warmth / 1000
    }

    internal fun startDay(world: World) {
        val day = world.day
        val season = world.environment.seasons[season(world, day)]
        world.meanTemperature = meanTemperature(world, day)
        var chance = season.rainChancePercent
        if (world.drought) chance /= 4
        var rain = 0
        if (KeyedRandom.roll(world.seed, day, Draw.RAIN, 0, 0, 100) < chance) {
            val spread = season.rainMaxMm - season.rainMinMm + 1
            rain = season.rainMinMm + KeyedRandom.roll(world.seed, day, Draw.RAIN_AMOUNT, 0, 0, spread)
            if (world.drought) rain /= 2
        }
        world.rainToday = rain
        val drying = 6 + ((world.meanTemperature - 150) / 20).coerceAtLeast(0)
        world.moisture = (world.moisture * (100 - drying) / 100 + rain * MOISTURE_PER_MM).coerceAtMost(MAX_MOISTURE)
        growVegetation(world)
        updateWater(world, rain)
    }

    private fun growVegetation(world: World) {
        val growth = growthPermille(world)
        val frozen = world.environment.growthMinTempC?.let { world.meanTemperature < it * 10 } ?: false
        val lossPermille = if (frozen) 30 else if (growth < DRY_GROWTH) 15 else 0
        for (cell in 0 until world.map.cells) {
            world.grass[cell] = grown(
                world.grass[cell],
                world.grassCapacity(cell),
                world.environment.grassRatePermille,
                growth,
                lossPermille,
            )
            world.browse[cell] = grown(
                world.browse[cell],
                world.browseCapacity(cell),
                world.environment.browseRatePermille,
                500 + growth / 2,
                lossPermille / 3,
            )
        }
    }

    private fun grown(biomass: Int, capacity: Int, ratePermille: Int, growthPermille: Int, lossPermille: Int): Int {
        if (capacity <= 0) return 0
        val current = biomass.toLong()
        val logistic = current * ratePermille / 1000 * (capacity - current) / capacity * growthPermille / 1000
        val recolonising = capacity.toLong() * growthPermille / 1000 * 4 / 1000
        val loss = current * lossPermille / 1000
        return (current + logistic + recolonising - loss).coerceIn(0L, capacity.toLong()).toInt()
    }

    private fun updateWater(world: World, rain: Int) {
        val heat = (world.meanTemperature * 100 / 250).coerceIn(40, 160)
        for (index in world.waterVolume.indices) {
            val body = world.map.waterBodies[index]
            val inflow = body.inflowMillilitres.toLong() / (if (world.drought) 4 else 1)
            val gained = (rain.toLong() * body.catchmentMillilitresPerMm + inflow) * world.waterScale / 100
            val volume = world.waterVolume[index].toLong()
            val evaporated = volume * world.environment.evaporationPermille / 1000 * heat / 100
            world.waterVolume[index] = (volume + gained - evaporated)
                .coerceIn(0L, world.waterCapacity(index).toLong()).toInt()
            noteWaterState(world, index)
        }
    }

    internal fun noteWaterState(world: World, index: Int) {
        val dry = world.waterVolume[index] < Eco.MIN_DRINKABLE
        if (dry == world.waterDry[index]) return
        world.waterDry[index] = dry
        val large = world.map.waterBodies[index].radius >= 1300
        val name = if (large) "The large water source" else "The small water source"
        world.events += EcoEvent(world.day, EventKind.Water, if (dry) "$name dried up" else "$name has water again")
    }
}
