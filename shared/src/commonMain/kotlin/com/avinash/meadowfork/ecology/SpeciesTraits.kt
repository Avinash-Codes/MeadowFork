package com.avinash.meadowfork.ecology

enum class DietKind(val label: String) {
    Herbivore("Herbivore"),
    Carnivore("Carnivore"),
    Omnivore("Omnivore"),
}

enum class Sociality(val label: String) {
    Solitary("Solitary"),
    Herd("Lives in herds"),
    Pack("Hunts in a group"),
}

enum class Basis(val label: String) {
    Literature("From the literature"),
    Simplified("Simplified for this model"),
}

data class TraitNote(val text: String, val basis: Basis, val source: String = "")

data class Hunting(
    val minPreyGrams: Int,
    val maxPreyGrams: Int,
    val preferredPreyGrams: Int,
    val successPercent: Int,
    val packBonusPercent: Int,
    val chargeDistance: Int,
    val stamina: Int,
    val failCooldown: Int,
    val eatsCarrion: Boolean,
    val huntFromAgePercent: Int,
)

data class Traits(
    val id: String,
    val name: String,
    val plural: String,
    val scientificName: String,
    val diet: DietKind,
    val role: String,
    val habitat: String,
    val nativeTo: Set<String>,
    val adultMassGrams: Int,
    val birthMassGrams: Int,
    val cruise: Int,
    val sprint: Int,
    val vision: Int,
    val alertRadius: Int,
    val vigilancePercent: Int,
    val dailyFoodGrams: Int,
    val reserveDays: Int,
    val plantSharePercent: Int,
    val grazeSharePercent: Int,
    val cropFloorPercent: Int,
    val dailyWaterMillilitres: Int,
    val waterReserveDays: Int,
    val waterFromFoodPercent: Int,
    val comfortMinC: Int,
    val comfortMaxC: Int,
    val activeFromHour: Int,
    val activeToHour: Int,
    val sociality: Sociality,
    val herdRadius: Int,
    val herdDefensePercent: Int,
    val hunting: Hunting?,
    val maturityDays: Int,
    val lifespanDays: Int,
    val birthIntervalDays: Int,
    val litterMin: Int,
    val litterMax: Int,
    val breedingSeasons: Set<Int>,
    val breedChancePercent: Int,
    val crowdingLimit: Int,
    val notes: List<TraitNote>,
    val index: Int = -1,
) {
    val maxEnergy: Int get() = reserveDays * 1000
    val maxHydration: Int get() = waterReserveDays * 1000
    val browseSharePercent: Int get() = 100 - grazeSharePercent

    fun isActive(hour: Int): Boolean =
        if (activeFromHour <= activeToHour) {
            hour in activeFromHour until activeToHour
        } else {
            hour >= activeFromHour || hour < activeToHour
        }

    fun isNativeTo(environmentId: String): Boolean = environmentId in nativeTo
}
