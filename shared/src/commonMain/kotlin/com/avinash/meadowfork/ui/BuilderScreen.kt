package com.avinash.meadowfork.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.Environment
import com.avinash.meadowfork.ecology.Environments
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.Traits
import com.avinash.meadowfork.ecology.WorldConfig
import kotlin.math.roundToInt

private val stepTitles = listOf("Environment", "Wildlife", "Conditions")

private val suggestedCounts = mapOf(
    "lion" to 3, "elephant" to 4, "zebra" to 18, "gazelle" to 14,
    "wolf" to 2, "deer" to 16, "rabbit" to 24, "fox" to 3, "sheep" to 12,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuilderScreen(onBack: () -> Unit, onStart: (WorldConfig) -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var environment by remember { mutableStateOf(Environments.savanna) }
    val counts = remember { mutableStateMapOf<String, Int>() }
    var showVisitors by remember { mutableStateOf(false) }
    var vegetation by remember { mutableIntStateOf(100) }
    var water by remember { mutableIntStateOf(100) }
    var season by remember { mutableIntStateOf(0) }
    var seedText by remember { mutableStateOf("7") }
    var name by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<Traits?>(null) }
    val total = counts.values.sum()
    val stackedHeading = LocalDensity.current.fontScale > 1.15f

    fun choose(next: Environment) {
        if (next.id != environment.id || counts.isEmpty()) {
            environment = next
            counts.clear()
            next.nativeSpecies.forEach { counts[it] = suggestedCounts[it] ?: 6 }
            season = 0
        }
    }
    if (counts.isEmpty() && step == 0) choose(environment)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(
                GlyphKind.Back,
                "Back",
                onClick = { if (step == 0) onBack() else step-- },
                background = MaterialTheme.colorScheme.surfaceContainerHigh,
                tint = Tone.Ink,
            )
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    "Step ${step + 1} of 3".uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Tone.Leaf,
                )
                if (!stackedHeading) {
                    Text(
                        stepTitles[step],
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { index ->
                    Box(
                        Modifier.size(if (index == step) 22.dp else 8.dp, 8.dp).clip(PillShape)
                            .background(if (index <= step) Tone.Leaf else MaterialTheme.colorScheme.outlineVariant),
                    )
                }
            }
        }
        if (stackedHeading) {
            Text(
                stepTitles[step],
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
            )
        }
        AnimatedContent(step, Modifier.weight(1f)) { current ->
            Column(
                Modifier.fillMaxSize().then(if (current == 0) Modifier.selectableGroup() else Modifier)
                    .verticalScroll(rememberScrollState()).padding(
                        horizontal = 16.dp,
                        vertical = 8.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (current) {
                    0 -> Environments.all.forEach { option ->
                        EnvironmentCard(option, selected = option.id == environment.id) { choose(option) }
                    }
                    1 -> {
                        Text(
                            "Choose who lives here and how many. Tap a species to learn about it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SectionLabel("Native to the ${environment.name}")
                        for (traits in SpeciesCatalog.all.filter { it.isNativeTo(environment.id) }) {
                            SpeciesRow(traits, native = true, onInfo = { info = traits }) {
                                Stepper(traits.plural, counts[traits.id] ?: 0, { changed -> counts[traits.id] = changed })
                            }
                        }
                        TextButton(onClick = { showVisitors = !showVisitors }) {
                            Text(if (showVisitors) "Hide species from elsewhere" else "Add species from elsewhere")
                        }
                        if (showVisitors) {
                            Text(
                                "These do not occur here in nature. Adding them " +
                                    "is an experiment, not a natural ecosystem.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Tone.Clay,
                            )
                            for (traits in SpeciesCatalog.all.filter { !it.isNativeTo(environment.id) }) {
                                SpeciesRow(traits, native = false, onInfo = { info = traits }) {
                                    Stepper(traits.plural, counts[traits.id] ?: 0, { changed -> counts[traits.id] = changed })
                                }
                            }
                        }
                    }
                    else -> Conditions(
                        environment = environment,
                        vegetation = vegetation,
                        onVegetation = { vegetation = it },
                        water = water,
                        onWater = { water = it },
                        season = season,
                        onSeason = { season = it },
                        seedText = seedText,
                        onSeed = { seedText = it.filter(Char::isDigit).take(9) },
                        name = name,
                        onName = { name = it.take(40) },
                        summary = "$total animals of ${counts.count { it.value > 0 }} species",
                    )
                }
            }
        }
        Surface(shadowElevation = 12.dp, color = MaterialTheme.colorScheme.surface) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when (step) {
                        0 -> environment.name
                        else -> "$total animals selected"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    enabled = step != 1 || total > 0,
                    onClick = {
                        if (step < 2) {
                            step++
                        } else {
                            onStart(
                                WorldConfig(
                                    name = name.ifBlank { "My ${environment.name}" },
                                    environmentId = environment.id,
                                    seed = seedText.toLongOrNull() ?: 7L,
                                    founders = SpeciesCatalog.all.mapNotNull { traits ->
                                        counts[traits.id]?.takeIf { it > 0 }?.let { traits.id to it }
                                    },
                                    vegetationPercent = vegetation,
                                    waterPercent = water,
                                    startSeason = season,
                                ),
                            )
                        }
                    },
                ) {
                    Text(if (step < 2) "Next" else "Create world")
                }
            }
        }
    }
    info?.let { traits ->
        ModalBottomSheet(
            onDismissRequest = { info = null },
            sheetState = rememberFullSheetState(),
        ) {
            SpeciesKnowledge(
                traits,
                environment.id,
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            )
        }
    }
}

@Composable
private fun EnvironmentCard(environment: Environment, selected: Boolean, onClick: () -> Unit) {
    val preview = remember(environment.id) {
        WorldConfig(
            name = environment.name,
            environmentId = environment.id,
            seed = 7L,
            founders = environment.nativeSpecies.map { it to (suggestedCounts[it] ?: 6) },
        )
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .border(3.dp, if (selected) Tone.Leaf else Color.Transparent, CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Box {
            HabitatPreview(preview, Modifier.fillMaxWidth().height(170.dp))
            if (selected) {
                Tag("Selected", Tone.Leaf, Modifier.padding(12.dp).clearAndSetSemantics {}, filled = true)
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(environment.name, style = MaterialTheme.typography.titleLarge)
            Text(environment.tagline, style = MaterialTheme.typography.bodyMedium)
            val temperatures = environment.seasons.map { it.meanTempC }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag("${temperatures.min()}–${temperatures.max()}°C", Tone.Sun)
                Tag("${environment.waterBodies.size} waters", Tone.Sky)
                Tag("${environment.woodlandPercent}% wooded", Tone.Leaf)
            }
            Text(
                "Native wildlife: " +
                    environment.nativeSpecies.mapNotNull { SpeciesCatalog.find(it)?.name }.joinToString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Conditions(
    environment: Environment,
    vegetation: Int,
    onVegetation: (Int) -> Unit,
    water: Int,
    onWater: (Int) -> Unit,
    season: Int,
    onSeason: (Int) -> Unit,
    seedText: String,
    onSeed: (String) -> Unit,
    name: String,
    onName: (String) -> Unit,
    summary: String,
) {
    Text(
        "$summary in the ${environment.name}. Adjust the starting conditions, or keep the defaults.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PercentSlider(
        "Vegetation",
        "How much grass and browse the land can carry",
        vegetation,
        50,
        150,
        Tone.Leaf,
        onVegetation,
    )
    PercentSlider("Water", "Size of the water sources and their inflow", water, 25, 150, Tone.Sky, onWater)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Starting season", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            environment.seasons.forEachIndexed { index, option ->
                FilterChip(
                    selected = season == index,
                    onClick = { onSeason(index) },
                    label = { Text(option.name, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = seedText,
            onValueChange = onSeed,
            label = { Text("World seed") },
            supportingText = { Text("The same seed replays the same history") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        RoundButton(
            GlyphKind.Dice,
            "Random seed",
            onClick = { onSeed("${(seedText.toLongOrNull() ?: 7L) * 7919 % 99991 + 1}") },
            background = MaterialTheme.colorScheme.surfaceContainerHigh,
            tint = Tone.Ink,
        )
    }
    OutlinedTextField(
        value = name,
        onValueChange = onName,
        label = { Text("Name (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PercentSlider(
    title: String,
    caption: String,
    value: Int,
    min: Int,
    max: Int,
    color: Color,
    onChange: (Int) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Tag("$value%", color, filled = true)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange((it / 5f).roundToInt() * 5) },
            valueRange = min.toFloat()..max.toFloat(),
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = "$value percent"
            },
        )
    }
}
