package com.avinash.meadowfork.ui

import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.Hunt
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.Traits

fun massText(grams: Int): String = when {
    grams >= 1_000_000 -> tenths(grams / 100_000) + " t"
    grams >= 10_000 -> "${grams / 1000} kg"
    grams >= 1000 -> tenths(grams / 100) + " kg"
    else -> "$grams g"
}

fun volumeText(millilitres: Int): String =
    if (millilitres >= 10_000) "${millilitres / 1000} L" else tenths(millilitres / 100) + " L"

fun lifespanText(traits: Traits): String {
    val years = traits.lifespanDays * 10 / Eco.YEAR_DAYS
    return "about ${tenths(years)} model years"
}

fun preyOf(traits: Traits): List<String> = SpeciesCatalog.all.filter { Hunt.everHunts(traits, it) }.map { prey ->
    if (Hunt.canHunt(traits, prey, prey.adultMassGrams)) prey.plural else "young ${prey.plural.lowercase()}"
}

fun predatorsOf(traits: Traits): List<String> =
    SpeciesCatalog.all.filter { Hunt.everHunts(it, traits) }.map { predator ->
        val adults = Hunt.canHunt(predator, traits, traits.adultMassGrams)
        if (adults) predator.plural else "${predator.plural} (young only)"
    }

private fun tenths(value: Int): String = if (value % 10 == 0) "${value / 10}" else "${value / 10}.${value % 10}"
