package com.avinash.meadowfork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.Sources

private class ModelSection(val title: String, val points: List<String>)

private val modelSections = listOf(
    ModelSection(
        "What this is",
        listOf(
            "MeadowFork is an individual-based teaching model. Every animal is simulated on its own, with its own " +
                "energy, water, age and position. Nothing about the outcome is scripted.",
            "It is built to show how ecological mechanisms interact. It is not validated against field data and " +
                "does not predict real wildlife populations.",
        ),
    ),
    ModelSection(
        "Time and space",
        listOf(
            "The world advances one hour at a time. Hunger, thirst and movement run on real hours and days.",
            "Seasons and life histories are compressed: one model year lasts ${Eco.YEAR_DAYS} days, and the time " +
                "between births, growing up and lifespan are scaled by the same factor. Pregnancy is not a separate " +
                "stage. This lets several generations fit in a lesson.",
            "Because animals still eat a daily ration, prey renew about nine times faster relative to what predators " +
                "eat than in nature. That is what lets a few dozen animals stand in for herds of hundreds, and it " +
                "also makes populations swing faster and harder than real ones. Read results as directions, " +
                "such as more zebras without lions, never as rates or dates.",
            "Space is compressed too. The world is a 24 by 24 grid, and each cell holds roughly the plant matter " +
                "of a ten-metre square of grassland.",
        ),
    ),
    ModelSection(
        "Needs and behaviour",
        listOf(
            "Each hour an animal first flees a hunting predator, then deals with whichever of thirst or hunger would " +
                "kill it sooner, then rests, stays with its group or explores.",
            "Energy and water are measured in days of reserve. Activity, heat and cold change how fast they drain.",
            "Species differ through their traits: body size, speed, eyesight, diet, water needs, comfort range, " +
                "active hours and social behaviour. No species has special-case rules.",
        ),
    ),
    ModelSection(
        "Feeding and predation",
        listOf(
            "Plant eaters take grass or browse from the cell they stand in. Large grazers cannot crop grass as short " +
                "as small ones, so they compete unevenly.",
            "A predator can only hunt prey whose current body mass is within its range, so calves and fawns can be " +
                "prey when adults are not. Predators do not attack every plant eater.",
            "A hunt is a stalk, a charge and one chance to strike. Vigilant herds notice stalkers, packs do better, " +
                "and defended young are rarely taken. Failed hunts cost energy.",
            "A kill leaves a carcass that the hunter, its group and scavengers feed on until it rots.",
        ),
    ),
    ModelSection(
        "Births and deaths",
        listOf(
            "A female breeds only if she is adult, well fed, not too thirsty, in season, near a male, and not " +
                "crowded by too many of her own kind.",
            "Animals die of predation, starvation, thirst, heat or cold stress, or old age. Every death is logged " +
                "by cause.",
        ),
    ),
    ModelSection(
        "Climate, plants and water",
        listOf(
            "Each environment has four seasons with their own temperature and chance of rain. Rain wets the soil, " +
                "and plants grow only while the soil is moist and warm enough.",
            "Grass and browse regrow logistically toward the capacity of each cell, and die back in drought or frost.",
            "Water bodies fill from rain and streams and lose water to evaporation and drinking. A drought cuts rain.",
        ),
    ),
    ModelSection(
        "Left out on purpose",
        listOf(
            "Disease, fire, migration, learning, genetics, nursing, territories and detailed social structure.",
            "Sexes are modelled only as male or female for breeding. Litter sizes for predators count young that " +
                "survive infancy.",
            "In a world this small, predators often eat their way out of prey and then starve. That boom and bust " +
                "is a classic result for closed systems, not a bug.",
        ),
    ),
    ModelSection(
        "Reproducible by design",
        listOf(
            "Every random choice is keyed by the world seed, the hour and the animal, using integer arithmetic. The " +
                "same seed and settings replay the same history on Android and iOS.",
            "A what-if copy starts from the same stored state. It differs only by the change you chose and what " +
                "follows from it.",
        ),
    ),
)

private val generalSources = listOf(
    "Lotka 1925, Elements of Physical Biology; Volterra 1926, Nature 118",
    "Huffaker 1958, Experimental studies on predation, Hilgardia 27",
    "Holling 1959, The components of predation, Can. Entomol. 91",
    "Kleiber 1947, Body size and metabolic rate, Physiol. Rev. 27",
    "Grimm et al. 2006 and 2020, the ODD protocol for describing individual-based models",
    "Wilensky 1997, NetLogo Wolf Sheep Predation model",
)

@Composable
fun ModelInfoScreen(onBack: () -> Unit) {
    ScreenScaffold("How the model works", "Assumptions, limits and sources", onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(
                horizontal = 20.dp,
                vertical = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (section in modelSections) {
                Text(
                    section.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                for (point in section.points) Text(point, style = MaterialTheme.typography.bodyMedium)
            }
            Text("Sources", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            for (source in Sources.all + generalSources) {
                Text(
                    "• $source",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "Each species lists which of its values come from these sources and which are simplified. Open any " +
                    "species card to see them.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
            )
        }
    }
}
