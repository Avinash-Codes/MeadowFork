package com.avinash.meadowfork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.experiment.COMPARISON_DAYS
import com.avinash.meadowfork.simulation.MeadowRules
import com.avinash.meadowfork.simulation.Species

private val meadowRules: List<String> = listOf(
    "The meadow is ${MeadowRules.SIZE} × ${MeadowRules.SIZE} tiles with closed edges. One step is one day, " +
        "and the comparison runs $COMPARISON_DAYS days after the fork.",
    "It starts with ${Species.Sheep.founders} sheep (energy ${Species.Sheep.startEnergy}) and " +
        "${Species.Wolf.founders} wolves (energy ${Species.Wolf.startEnergy}) on random tiles. " +
        "About ${MeadowRules.READY_GRASS_PERCENT}% of tiles start with ready grass.",
    "Each day every animal stays or moves one tile north, east, south or west, and uses " +
        "${MeadowRules.DAILY_ENERGY_COST} energy. A move off the edge becomes a stay.",
    "On a shared tile each wolf catches at most one sheep and gains ${Species.Wolf.feedingGain} energy. " +
        "Caught sheep are removed before any grazing.",
    "Each ready grass tile feeds one sheep per day, which gains ${Species.Sheep.feedingGain} energy. " +
        "The tile then regrows for ${MeadowRules.REGROWTH_DAYS} days.",
    "Energy is capped at ${MeadowRules.MAX_ENERGY}. An animal at 0 energy starves.",
    "Sheep with at least ${Species.Sheep.breedingEnergy} energy have a ${Species.Sheep.breedingPercent}% " +
        "daily chance of one lamb. Wolves with at least ${Species.Wolf.breedingEnergy} energy have a " +
        "${Species.Wolf.breedingPercent}% chance. Parent and young share the parent's energy.",
    "When animals compete on a tile, the model settles it in a fixed order by animal ID.",
    "Random choices are keyed by seed, day and animal, so the same animal makes the same choice in both copies. " +
        "A copy with no change stays identical day after day.",
    "This is a small teaching model. It leaves out seasons, ageing, disease and many real behaviours, " +
        "so its results describe this model, not a real meadow.",
)

@Composable
fun MeadowRulesList() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        meadowRules.forEach { rule ->
            Text("• $rule", style = MaterialTheme.typography.bodySmall)
        }
    }
}
