package com.avinash.meadowfork.ecology

class Season(
    val name: String,
    val meanTempC: Int,
    val rainChancePercent: Int,
    val rainMinMm: Int,
    val rainMaxMm: Int,
)

class WaterSpec(
    val radius: Int,
    val capacityLitres: Int,
    val inflowLitresPerDay: Int,
    val catchmentLitresPerMm: Int,
)

class Environment(
    val id: String,
    val name: String,
    val tagline: String,
    val description: String,
    val seasons: List<Season>,
    val dailySwingC: Int,
    val woodlandPercent: Int,
    val barePercent: Int,
    val grassCapacityKg: Int,
    val browseCapacityKg: Int,
    val grassRatePermille: Int,
    val browseRatePermille: Int,
    val waterBodies: List<WaterSpec>,
    val evaporationPermille: Int,
    val growthMinTempC: Int?,
    val nativeSpecies: List<String>,
    val facts: List<String>,
)

object Environments {
    val savanna = Environment(
        id = SpeciesCatalog.SAVANNA,
        name = "African savanna",
        tagline = "Wide grassland, scattered acacias and two waterholes that shrink in the dry season",
        description = "Warm all year. Rain comes in two wet seasons, and grass stops growing when the soil dries. " +
            "Water is the scarce resource: animals gather at the waterholes, and so do their predators.",
        seasons = listOf(
            Season("Long rains", 25, 55, 5, 20),
            Season("Cool dry season", 23, 8, 1, 6),
            Season("Short rains", 26, 40, 3, 14),
            Season("Hot dry season", 30, 4, 1, 4),
        ),
        dailySwingC = 6,
        woodlandPercent = 14,
        barePercent = 4,
        grassCapacityKg = 40,
        browseCapacityKg = 28,
        grassRatePermille = 300,
        browseRatePermille = 120,
        waterBodies = listOf(
            WaterSpec(radius = 1700, capacityLitres = 110_000, inflowLitresPerDay = 0, catchmentLitresPerMm = 2600),
            WaterSpec(radius = 1100, capacityLitres = 35_000, inflowLitresPerDay = 0, catchmentLitresPerMm = 900),
        ),
        evaporationPermille = 30,
        growthMinTempC = null,
        nativeSpecies = listOf("lion", "elephant", "zebra", "gazelle"),
        facts = listOf(
            "Grass grows only while the soil holds moisture from recent rain.",
            "Waterholes fill from rain and lose water to evaporation and thirsty animals.",
            "Acacia woodland offers browse and shade but less grass.",
        ),
    )

    val temperate = Environment(
        id = SpeciesCatalog.TEMPERATE,
        name = "Temperate forest and grassland",
        tagline = "A mosaic of woodland and glades with a stream-fed pond and four distinct seasons",
        description = "Rain falls in every season and a stream keeps the ponds filled, so water is rarely the limit. " +
            "Winter is: plants stop growing in the cold, and animals must live on what autumn left.",
        seasons = listOf(
            Season("Spring", 11, 35, 2, 10),
            Season("Summer", 20, 30, 2, 12),
            Season("Autumn", 10, 40, 2, 10),
            Season("Winter", 0, 35, 1, 6),
        ),
        dailySwingC = 5,
        woodlandPercent = 38,
        barePercent = 2,
        grassCapacityKg = 34,
        browseCapacityKg = 32,
        grassRatePermille = 300,
        browseRatePermille = 140,
        waterBodies = listOf(
            WaterSpec(radius = 1400, capacityLitres = 60_000, inflowLitresPerDay = 1200, catchmentLitresPerMm = 1500),
            WaterSpec(radius = 900, capacityLitres = 25_000, inflowLitresPerDay = 600, catchmentLitresPerMm = 600),
        ),
        evaporationPermille = 12,
        growthMinTempC = 5,
        nativeSpecies = listOf("wolf", "deer", "rabbit", "fox"),
        facts = listOf(
            "Plants grow from spring to autumn and die back in winter.",
            "A stream feeds the ponds, so they rarely run dry.",
            "Woodland hides prey from predators and provides browse.",
        ),
    )

    val all = listOf(savanna, temperate)

    fun get(id: String): Environment = requireNotNull(all.firstOrNull { it.id == id }) { "Unknown environment $id" }
}
