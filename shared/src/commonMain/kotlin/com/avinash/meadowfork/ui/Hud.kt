package com.avinash.meadowfork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.experiment.Branch
import com.avinash.meadowfork.simulation.Species
import com.avinash.meadowfork.simulation.WorldState

private val PanelShape = RoundedCornerShape(18.dp)
private val CompactPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)

@Composable
fun HeaderBar(lesson: LessonState, onBack: () -> Unit, onResetView: () -> Unit, onRules: () -> Unit) {
    val largeText = LocalDensity.current.fontScale > 1.15f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(GlyphKind.Back, "Back", onBack, Modifier.padding(end = 8.dp), size = 44.dp)
        Surface(
            modifier = if (largeText) Modifier.weight(1f) else Modifier,
            shape = PanelShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text("Day ${lesson.day}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    if (lesson.run == null) "One meadow" else lesson.branch.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (largeText) {
            RoundButton(GlyphKind.Book, "Rules", onRules,
                background = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.onSecondaryContainer)
            RoundButton(GlyphKind.Frame, "Recenter", onResetView,
                background = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.onSecondaryContainer)
        } else Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
            FilledTonalButton(onClick = onRules, contentPadding = CompactPadding) { Text("Rules") }
            FilledTonalButton(
                onClick = onResetView,
                contentPadding = CompactPadding,
                modifier = Modifier.padding(start = 6.dp),
            ) {
                Text("Recenter")
            }
        }
    }
}

@Composable
fun PopulationCards(lesson: LessonState) {
    val run = lesson.run
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (run == null) {
            PopulationCard("Meadow", lesson.snapshot(Branch.Baseline).world, highlighted = true, Modifier.weight(1f))
        } else {
            Branch.entries.forEach { branch ->
                PopulationCard(
                    branch.label,
                    lesson.snapshot(branch).world,
                    highlighted = branch == lesson.branch,
                    Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PopulationCard(title: String, world: WorldState, highlighted: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = PanelShape,
        color = if (highlighted) colors.primaryContainer.copy(alpha = 0.92f) else colors.surface.copy(alpha = 0.82f),
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "${world.sheep.size} sheep · ${world.wolves.size} wolves · ${percentText(world.readyGrass)} grass",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun InspectorCard(info: AnimalInfo, onClose: () -> Unit) {
    Surface(shape = PanelShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f), shadowElevation = 4.dp) {
        Column(Modifier.widthIn(max = 280.dp).padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    animalName(info),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) { Text("Close") }
            }
            Text(
                info.energy?.let { "Energy $it of 40 · ${info.activity}" } ?: info.activity,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                when (info.species) {
                    Species.Sheep -> "Herbivore: eats ready grass (+7 energy) and is prey for wolves."
                    Species.Wolf -> "Predator: catches sheep (+20 energy), which limits grazing pressure."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, end = 10.dp, bottom = 4.dp),
            )
        }
    }
}

private fun animalName(info: AnimalInfo): String {
    val path = info.id.path
    return if (path.size == 2) {
        "${info.species.name} ${path[1]}"
    } else {
        "${info.species.name} · family ${path[1]} · born day ${path.last()}"
    }
}
