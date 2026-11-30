package com.avinash.meadowfork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import com.avinash.meadowfork.ecology.Environments
import com.avinash.meadowfork.ecology.Preset
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.SavedWorld
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.WorldConfig
import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.scene.OrbitCamera
import com.avinash.meadowfork.scene.Scene3D
import com.avinash.meadowfork.scene.Vec3
import com.avinash.meadowfork.scene.WorldSceneContent
import com.avinash.meadowfork.scene.WorldScenery
import com.avinash.meadowfork.scene.WorldView
import androidx.compose.runtime.remember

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

private class StillWorld(override val world: World) : WorldView {
    override val tickFraction: Float = 0f
    override val selectedId: Int? = null

    override fun advance(seconds: Float) = Unit

    override fun select(id: Int?) = Unit
}

@Composable
fun HabitatPreview(config: WorldConfig, modifier: Modifier = Modifier, distance: Float = 20f) {
    val environment = Environments.get(config.environmentId)
    val content = remember(config) { WorldSceneContent(StillWorld(EcoEngine.create(config))) }
    val camera = remember(config, distance) {
        OrbitCamera(homeDistance = distance, homeTarget = Vec3(0f, -1f, 0f), homePitch = 0.62f, homeYaw = 0.75f)
    }
    val look = WorldScenery.look(environment.id)
    Box(modifier.background(Brush.verticalGradient(listOf(Color(look.skyTop), Color(look.skyHorizon))))) {
        Scene3D(
            content = content,
            camera = camera,
            description = "Preview of the ${environment.name}",
            modifier = Modifier.matchParentSize(),
            interactive = false,
            still = true,
        )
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
            .clickable(role = Role.Button, onClickLabel = "Open ${preset.title}", onClick = onOpen),
    ) {
        Box {
            HabitatPreview(preset.config, Modifier.fillMaxWidth().height(170.dp))
            Tag(environment.name, Tone.Ink, Modifier.padding(12.dp), filled = true)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(preset.title, style = MaterialTheme.typography.titleLarge)
            FounderLine(preset.config.founders)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FounderLine(counts: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for ((id, count) in counts) {
            val traits = SpeciesCatalog.find(id) ?: continue
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(Tone.of(id)))
                Text(
                    "$count ${if (count == 1) traits.name.lowercase() else traits.plural.lowercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
    unreadable: Int,
    problem: String?,
    onBack: () -> Unit,
    onLoad: (SavedWorld) -> Unit,
    onDelete: (SavedWorld) -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    ScreenScaffold("My ecosystems", "Saved on this device", onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            problem?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (onRetry != null) {
                OutlinedButton(onClick = onRetry) { Text("Try reading saved worlds again") }
            }
            if (unreadable > 0) {
                Text(
                    if (unreadable == 1) {
                        "One saved world has unreadable data or uses another version and cannot be opened here. " +
                            "It is kept unchanged."
                    } else {
                        "$unreadable saved worlds have unreadable data or use another version and cannot be opened " +
                            "here. They are kept unchanged."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (saves.isEmpty() && onRetry == null) {
                Column(
                    Modifier.fillMaxWidth().clip(CardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Glyph(GlyphKind.Save, Tone.Leaf, size = 30.dp)
                    Text(
                        if (unreadable > 0) "No readable saved worlds" else "Nothing saved yet",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Open a world, tap More and choose Save. It will appear here with its day and history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onRetry == null) {
                for (save in saves) SavedCard(save, onLoad = { onLoad(save) }, onDelete = { onDelete(save) })
            }
        }
    }
}

@OptIn(ExperimentalTime::class)
@Composable
private fun SavedCard(save: SavedWorld, onLoad: () -> Unit, onDelete: () -> Unit) {
    val environment = Environments.get(save.config.environmentId)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClickLabel = "Open ${save.name}", onClick = onLoad),
    ) {
        Box {
            HabitatPreview(save.config, Modifier.fillMaxWidth().height(120.dp), distance = 22f)
            Tag("Day ${save.day}", Tone.Ink, Modifier.padding(12.dp), filled = true)
        }
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(save.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${environment.name} · seed ${save.config.seed}" +
                        savedAgo(save.savedAtMillis, Clock.System.now().toEpochMilliseconds()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (save.counts.isEmpty()) {
                    Text("Started with", style = MaterialTheme.typography.labelSmall, color = Tone.Muted)
                    FounderLine(save.config.founders)
                } else {
                    FounderLine(save.counts)
                }
                if (save.needsCatalogWarning) {
                    Text(
                        "Saved with an older species catalog, so it may replay differently.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            RoundButton(
                GlyphKind.Trash,
                "Delete ${save.name}",
                onClick = onDelete,
                background = Color.Transparent,
                tint = Tone.Clay,
            )
        }
    }
}

private fun savedAgo(savedAt: Long, now: Long): String {
    if (savedAt <= 0L || now < savedAt) return ""
    val minutes = (now - savedAt) / 60_000
    return when {
        minutes < 1 -> " · saved just now"
        minutes < 60 -> " · saved $minutes min ago"
        minutes < 60 * 24 -> " · saved ${minutes / 60} h ago"
        else -> " · saved ${minutes / (60 * 24)} days ago"
    }
}
