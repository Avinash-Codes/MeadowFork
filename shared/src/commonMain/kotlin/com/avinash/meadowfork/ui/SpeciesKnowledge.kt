package com.avinash.meadowfork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.Basis
import com.avinash.meadowfork.ecology.Environments
import com.avinash.meadowfork.ecology.Traits

@Composable
fun SpeciesKnowledge(traits: Traits, environmentId: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SpeciesPortrait(traits, Modifier.fillMaxWidth().height(170.dp), spin = true)
        Column {
            Text(traits.name, style = MaterialTheme.typography.headlineSmall)
            Text(
                traits.scientificName,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(traits.diet.label, Tone.of(traits.diet))
            Tag(traits.sociality.label, Tone.Leaf)
        }
        Text(traits.role, style = MaterialTheme.typography.bodyLarge)
        if (environmentId != null && !traits.isNativeTo(environmentId)) {
            Text(
                "This species does not live in the ${Environments.get(environmentId).name} in nature. " +
                    "You can still add it as an experiment: heat, cold, water and predators affect it by the same " +
                    "rules, but the result does not describe a real ecosystem.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tone.Clay,
            )
        }
        SectionLabel("At a glance")
        Fact("Lives in", traits.habitat)
        Fact("Adult body mass", massText(traits.adultMassGrams))
        Fact(
            "Food each day",
            massText(traits.dailyFoodGrams) + if (traits.plantSharePercent == 0) " of meat" else " of dry plants",
        )
        Fact("Water each day", volumeText(traits.dailyWaterMillilitres))
        Fact("Comfortable between", "${traits.comfortMinC}°C and ${traits.comfortMaxC}°C")
        Fact("Young per birth", (traits.litterMin..traits.litterMax).toSet().joinToString("–") { "$it" })
        Fact("Lifespan", lifespanText(traits))

        SectionLabel("Eats")
        val plants = when {
            traits.plantSharePercent == 0 -> null
            traits.grazeSharePercent >= 70 -> "Mostly grass"
            traits.grazeSharePercent <= 30 -> "Mostly leaves, shrubs and fruit"
            else -> "Both grass and leaves"
        }
        val carrion = "carrion".takeIf { traits.hunting?.eatsCarrion == true }
        Text(
            (listOfNotNull(plants) + preyOf(traits) + listOfNotNull(carrion)).joinToString(", ").sentence(),
            style = MaterialTheme.typography.bodyMedium,
        )
        SectionLabel("Hunted by")
        Text(
            predatorsOf(traits).ifEmpty { listOf("Nothing in this catalog") }.joinToString(", ").sentence(),
            style = MaterialTheme.typography.bodyMedium,
        )

        SectionLabel("What the model assumes")
        for (note in traits.notes) {
            Column(Modifier.padding(bottom = 2.dp)) {
                Text(note.text, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (note.basis == Basis.Literature) "${note.basis.label}: ${note.source}" else note.basis.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (note.basis == Basis.Literature) {
                        Tone.Leaf
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.3f),
        )
    }
}

private fun String.sentence(): String = lowercase().replaceFirstChar(Char::uppercase)
