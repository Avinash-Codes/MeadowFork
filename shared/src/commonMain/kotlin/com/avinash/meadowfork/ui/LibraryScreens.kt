package com.avinash.meadowfork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.Environments
import com.avinash.meadowfork.ecology.Preset
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.SavedWorld
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.WorldConfig

@Composable
fun ScreenScaffold(title: String, subtitle: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(
                GlyphKind.Back,
                "Back",
                onBack,
                background = MaterialTheme.colorScheme.surfaceContainerHigh,
                tint = Tone.Ink,
            )
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        content()
    }
}

@Composable
fun EnvironmentBanner(environmentId: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val savanna = environmentId == SpeciesCatalog.SAVANNA
    val colors = if (savanna) {
        listOf(Color(0xFFF7D98B), Color(0xFFE2A552))
    } else {
        listOf(Color(0xFFBFE3B0), Color(0xFF6FAE74))
    }
    Box(modifier.clip(CardShape).background(Brush.linearGradient(colors))) { content() }
}

@Composable
fun SpeciesStrip(config: WorldConfig, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((id, count) in config.founders) {
            val traits = SpeciesCatalog.find(id) ?: continue
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SpeciesPortrait(traits, Modifier.size(54.dp))
                Text("$count", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun PresetsScreen(onBack: () -> Unit, onOpen: (Preset) -> Unit) {
    ScreenScaffold("Explore presets", "Balanced worlds and deliberate challenges", onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            for (preset in Presets.all) PresetCard(preset) { onOpen(preset) }
        }
    }
}

@Composable
private fun PresetCard(preset: Preset, onOpen: () -> Unit) {
    val environment = Environments.get(preset.config.environmentId)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onOpen),
    ) {
        EnvironmentBanner(environment.id, Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Tag(environment.name, Tone.Ink)
                Text(preset.title, style = MaterialTheme.typography.titleLarge, color = Tone.Ink)
                SpeciesStrip(preset.config)
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(preset.blurb, style = MaterialTheme.typography.bodyMedium)
            Text(
                preset.question,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = Tone.Leaf,
            )
        }
    }
}

class GuidedSandbox(val title: String, val blurb: String, val presetId: String, val hint: String)

val guidedSandboxes = listOf(
    GuidedSandbox(
        title = "What do lions do for a savanna?",
        blurb = "Let the Serengeti preset run for a few weeks, then use What if to remove the lions in a copy.",
        presetId = "savanna-classic",
        hint = "Run to about day 30, tap What if, choose Remove all lions, then skip ahead 60 days and open Insights.",
    ),
    GuidedSandbox(
        title = "A year without rain",
        blurb = "Start a drought in a copy of the savanna and see who runs out of water or grass first.",
        presetId = "savanna-classic",
        hint = "Tap What if and choose Start a drought. Watch the " +
            "waterholes shrink, then compare thirst deaths in Insights.",
    ),
    GuidedSandbox(
        title = "Do foxes need wolves?",
        blurb = "In the forest, foxes scavenge what wolves leave. Remove the wolves in a copy and compare.",
        presetId = "forest-classic",
        hint = "Tap What if, choose Remove all wolves and skip ahead 60 days. Compare deer, rabbits and foxes.",
    ),
)

@Composable
fun GuidedScreen(onBack: () -> Unit, onLesson: () -> Unit, onSandbox: (GuidedSandbox) -> Unit) {
    ScreenScaffold("Guided experiments", "Step-by-step investigations", onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(Brush.linearGradient(listOf(Tone.Moss, Tone.Leaf)))
                    .clickable(role = Role.Button, onClick = onLesson)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Tag("Original lesson", Tone.Sun, filled = true)
                Text("One meadow, two futures", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text(
                    "Predict what happens to sheep and grass when the wolves are removed, fork the meadow at day 28 " +
                        "and check your prediction against a fixed, repeatable experiment.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                )
                Text("Start the lesson  →", style = MaterialTheme.typography.labelLarge, color = Tone.Sun)
            }
            SectionLabel("Investigations in the sandbox")
            for (guide in guidedSandboxes) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable(role = Role.Button) { onSandbox(guide) }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(guide.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        guide.blurb,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun SavedScreen(
    saves: List<SavedWorld>,
    onBack: () -> Unit,
    onLoad: (SavedWorld) -> Unit,
    onDelete: (SavedWorld) -> Unit,
) {
    ScreenScaffold("My ecosystems", "Saved on this device", onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (saves.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(CardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Glyph(GlyphKind.Save, Tone.Leaf, size = 30.dp)
                    Text("Nothing saved yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Open a world, tap More and choose Save. It will appear here with its day and history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            for (save in saves) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable(role = Role.Button) { onLoad(save) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(save.name, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tag("Day ${save.day}", Tone.Sun)
                            Tag(Environments.get(save.config.environmentId).name, Tone.Leaf)
                        }
                        Text(
                            foundersText(save.config),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (save.needsCatalogWarning) {
                            Text(
                                "Saved with an older species catalog, so it may replay differently.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Tone.Clay,
                            )
                        }
                    }
                    RoundButton(
                        GlyphKind.Trash,
                        "Delete ${save.name}",
                        onClick = { onDelete(save) },
                        background = Color.Transparent,
                        tint = Tone.Clay,
                    )
                }
            }
        }
    }
}
