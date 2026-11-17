package com.avinash.meadowfork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.avinash.meadowfork.ecology.AddAnimals
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.Intervention
import com.avinash.meadowfork.ecology.RemoveSpecies
import com.avinash.meadowfork.ecology.SavedWorld
import com.avinash.meadowfork.ecology.ScaleVegetation
import com.avinash.meadowfork.ecology.ScaleWater
import com.avinash.meadowfork.ecology.SetDrought
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.Traits
import com.avinash.meadowfork.scene.OrbitCamera
import com.avinash.meadowfork.scene.Scene3D
import com.avinash.meadowfork.scene.Vec3
import com.avinash.meadowfork.scene.WorldSceneContent
import com.avinash.meadowfork.scene.WorldScenery
import kotlinx.coroutines.launch

private enum class Sheet { Add, Environment, WhatIf, Insights, Menu }

private const val WORLD_DISTANCE = 31f
private const val FOLLOW_DISTANCE = 13f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SandboxScreen(session: SandboxSession, onExit: () -> Unit, onSave: (SavedWorld) -> Unit, onModel: () -> Unit) {
    val content = remember(session) { WorldSceneContent(session) }
    val camera = remember(session) { OrbitCamera(homeDistance = WORLD_DISTANCE, homeTarget = Vec3(0f, 0f, 0f)) }
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var info by remember { mutableStateOf<Traits?>(null) }
    var hintVisible by remember(session) { mutableStateOf(session.hint != null) }
    var topHeight by remember { mutableIntStateOf(0) }
    var bottomHeight by remember { mutableIntStateOf(0) }
    val sheetState = rememberFullSheetState()
    val pulse = session.pulse
    val world = session.world
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { session.playing = false }
    LaunchedEffect(session.selectedId, pulse) {
        val animal = session.selectedId?.let(world::find)
        if (animal == null) {
            if (session.selectedId != null) session.select(null)
        } else {
            val x = WorldScenery.toScene(animal.x, world.map)
            val z = WorldScenery.toScene(animal.z, world.map)
            camera.focusOn(Vec3(x, WorldScenery.height(world.map, x, z), z))
        }
    }
    LaunchedEffect(session.selectedId == null) {
        if (session.selectedId == null) camera.reset() else camera.zoomTowards(FOLLOW_DISTANCE)
    }
    fun skip(days: Int) {
        scope.launch { session.skipDays(days) }
    }

    Box(Modifier.fillMaxSize().background(Tone.Ink)) {
        Scene3D(
            content = content,
            camera = camera,
            description = "${world.environment.name} on day ${world.day}: " +
                SpeciesCatalog.all.filter { world.count(it) > 0 }
                    .joinToString { "${world.count(it)} ${it.plural.lowercase()}" },
            modifier = Modifier.fillMaxSize(),
            insetTop = topHeight.toFloat(),
            insetBottom = bottomHeight.toFloat(),
        )
        Column(
            Modifier.fillMaxWidth().onSizeChanged { topHeight = it.height }.statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundButton(GlyphKind.Back, "Leave this world", onExit)
                GlassPanel(Modifier.weight(1f), shape = PillShape) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 7.dp)) {
                        Text(
                            "Day ${world.day} · ${session.config.name}",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            session.statusLine(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                RoundButton(GlyphKind.More, "World menu", onClick = { sheet = Sheet.Menu })
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (traits in SpeciesCatalog.all.filter { world.everPresent[it.index] }) {
                    GlassPanel(
                        Modifier.clip(PillShape).clickable(role = Role.Button) { info = traits },
                        shape = PillShape,
                        color = Tone.GlassSoft,
                    ) {
                        Box(Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                            LegendDot(traits.plural, Tone.of(traits.id), "${world.count(traits)}")
                        }
                    }
                }
            }
            if (session.comparing) CompareBar(session, ::skip)
            if (hintVisible) {
                GlassPanel(Modifier.fillMaxWidth().clickable { hintVisible = false }, color = Tone.Moss) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(session.hint.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Glyph(GlyphKind.Close, Color.White, size = 14.dp)
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomHeight = it.height }
                .navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            session.selectedId?.let(session::inspect)?.let { inspected ->
                AnimalCard(inspected, onInfo = { info = inspected.animal.species }, onClose = { session.select(null) })
            }
            if (session.busy) {
                GlassPanel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Running ahead… ${session.busyProgress}%", style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(
                            progress = { session.busyProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = Tone.Sun,
                        )
                    }
                }
            }
            GlassPanel(Modifier.fillMaxWidth(), shape = CardShape) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundButton(
                        if (session.playing) GlyphKind.Pause else GlyphKind.Play,
                        if (session.playing) "Pause" else "Play",
                        onClick = { session.playing = !session.playing },
                        background = Tone.Sun,
                        tint = Tone.Ink,
                        size = 46.dp,
                    )
                    Text(
                        SPEEDS[session.speedIndex].label,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.clip(PillShape).background(Tone.Line)
                            .clickable(role = Role.Button, onClickLabel = "Change speed", onClick = session::cycleSpeed)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                    DockButton(GlyphKind.Paw, "Animals", { sheet = Sheet.Add })
                    DockButton(GlyphKind.Sun, "Climate", { sheet = Sheet.Environment }, active = world.drought)
                    DockButton(GlyphKind.Fork, "What if", { sheet = Sheet.WhatIf }, active = session.comparing)
                    DockButton(GlyphKind.Chart, "Insights", { sheet = Sheet.Insights })
                }
            }
        }
    }

    sheet?.let { current ->
        ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = sheetState) {
            val body = Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp)
            when (current) {
                Sheet.Add -> AnimalsSheet(session, body, onInfo = { info = it })
                Sheet.Environment -> ClimateSheet(session, body)
                Sheet.WhatIf -> WhatIfSheet(session, body, ::skip) { sheet = null }
                Sheet.Insights -> InsightsContent(session, body)
                Sheet.Menu -> MenuSheet(
                    session = session,
                    modifier = body,
                    onSave = onSave,
                    onSkip = {
                        sheet = null
                        skip(it)
                    },
                    onModel = onModel,
                    onExit = onExit,
                    onClose = { sheet = null },
                )
            }
        }
    }
    info?.let { traits ->
        ModalBottomSheet(onDismissRequest = { info = null }, sheetState = sheetState) {
            SpeciesKnowledge(
                traits,
                world.environment.id,
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            )
        }
    }
}

@Composable
private fun CompareBar(session: SandboxSession, onSkip: (Int) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "What if: ${session.whatIf?.label.orEmpty()} · from day ${session.forkDay}",
                style = MaterialTheme.typography.labelMedium,
                color = Tone.Sun,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.clip(PillShape).background(Tone.Line)) {
                    for (changed in listOf(false, true)) {
                        val selected = session.viewingAlternate == changed
                        Text(
                            if (changed) "Changed" else "Original",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Tone.Ink else Color.White,
                            modifier = Modifier.clip(PillShape)
                                .background(if (selected) Tone.Sun else Color.Transparent)
                                .clickable(role = Role.Tab) {
                                    session.viewingAlternate = changed
                                    session.select(null)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
                Text(
                    "+30 days",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(PillShape).background(Tone.Line)
                        .clickable(enabled = !session.busy, role = Role.Button) { onSkip(30) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun AnimalCard(inspected: InspectedAnimal, onInfo: () -> Unit, onClose: () -> Unit) {
    val traits = inspected.animal.species
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SpeciesPortrait(traits, Modifier.size(52.dp))
                Column(Modifier.weight(1f)) {
                    Text("${traits.name} #${inspected.animal.id}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${inspected.lifeStage} · ${traits.diet.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
                RoundButton(GlyphKind.Book, "About ${traits.plural}", onInfo, background = Tone.Line, size = 38.dp)
                RoundButton(GlyphKind.Close, "Close", onClose, background = Tone.Line, size = 38.dp)
            }
            Text(inspected.doing, style = MaterialTheme.typography.titleSmall, color = Tone.Sun)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Meter("Energy", inspected.energyPercent, Tone.Sun, Modifier.weight(1f))
                Meter("Water", inspected.waterPercent, Tone.Sky, Modifier.weight(1f))
            }
            for (challenge in inspected.challenges.take(3)) {
                Text(
                    "• $challenge",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun AnimalsSheet(session: SandboxSession, modifier: Modifier, onInfo: (Traits) -> Unit) {
    val world = session.live
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Animals", style = MaterialTheme.typography.headlineSmall)
        Text(
            if (session.comparing) {
                "A what-if comparison is running. End it from What if before changing this world directly."
            } else {
                "New animals arrive as healthy adults and live by the same rules as everyone else. " +
                    "${world.animals.size} of ${Eco.MAX_ANIMALS} places are in use."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (session.comparing) Tone.Clay else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val ordered = SpeciesCatalog.all.sortedByDescending { it.isNativeTo(world.environment.id) }
        for (traits in ordered) {
            val count = world.count(traits)
            SpeciesRow(traits, native = traits.isNativeTo(world.environment.id), onInfo = { onInfo(traits) }) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("$count here", style = MaterialTheme.typography.labelMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (amount in listOf(1, 5)) {
                            Text(
                                "+$amount",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (session.comparing) Tone.Muted else Tone.Leaf,
                                modifier = Modifier.clip(PillShape).background(Tone.Leaf.copy(alpha = 0.14f))
                                    .clickable(enabled = !session.comparing, role = Role.Button) {
                                        session.apply(AddAnimals(traits.id, amount))
                                    }
                                    .padding(horizontal = 9.dp, vertical = 9.dp)
                                    .semantics { contentDescription = "Add $amount ${traits.plural}" },
                            )
                        }
                        RoundButton(
                            GlyphKind.Trash,
                            "Remove all ${traits.plural}",
                            onClick = { session.apply(RemoveSpecies(traits.id)) },
                            background = Tone.Clay.copy(alpha = 0.12f),
                            tint = Tone.Clay,
                            size = 34.dp,
                            enabled = count > 0 && !session.comparing,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClimateSheet(session: SandboxSession, modifier: Modifier) {
    val world = session.live
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Climate and land", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Day ${world.day} · ${session.statusLine()}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Meter("Grass", world.grassPercent(), Tone.Fern)
        Meter("Leaves and shrubs", world.browsePercent(), Tone.Moss)
        Meter("Water in the water sources", world.waterPercent(), Tone.Sky)
        Meter("Soil moisture", world.moisture / 10, Tone.Leaf)
        Text(
            "Plants grow only while the soil is moist" +
                (world.environment.growthMinTempC?.let { " and the day is warmer than $it°C" } ?: "") +
                ". Water sources fill from rain and lose water to evaporation and drinking.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (session.comparing) {
            Text(
                "End the what-if comparison before changing this world directly.",
                style = MaterialTheme.typography.bodyMedium,
                color = Tone.Clay,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Drought", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Rain falls a quarter as often and streams shrink",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = world.drought,
                enabled = !session.comparing,
                onCheckedChange = { session.apply(SetDrought(it)) },
            )
        }
        ScaleRow("Water supply", world.waterScale, !session.comparing) { session.apply(ScaleWater(it)) }
        ScaleRow("Land fertility", world.vegetationScale, !session.comparing) { session.apply(ScaleVegetation(it)) }
    }
}

@Composable
private fun ScaleRow(title: String, current: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$title · $current%", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (percent in listOf(50, 100, 150)) {
                if (percent == current) {
                    Button(onClick = {}, enabled = enabled) { Text("$percent%") }
                } else {
                    OutlinedButton(onClick = { onChange(percent) }, enabled = enabled) { Text("$percent%") }
                }
            }
        }
    }
}

@Composable
private fun WhatIfSheet(session: SandboxSession, modifier: Modifier, onSkip: (Int) -> Unit, onClose: () -> Unit) {
    val world = session.primary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("What if?", style = MaterialTheme.typography.headlineSmall)
        if (session.comparing) {
            Text(
                "Two worlds are running side by side from day ${session.forkDay}: the original, and a copy where " +
                    "you chose to ${session.whatIf?.label.orEmpty().replaceFirstChar(Char::lowercase)}.",
                style = MaterialTheme.typography.bodyMedium,
            )
            SectionLabel("Run both worlds ahead")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (days in listOf(10, 30, 60)) {
                    FilledTonalButton(
                        enabled = !session.busy,
                        onClick = {
                            onClose()
                            onSkip(days)
                        },
                    ) {
                        Text("$days days")
                    }
                }
            }
            SectionLabel("Finish the experiment")
            Button(
                onClick = {
                    session.endWhatIf(keepChanged = false)
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Keep the original world")
            }
            OutlinedButton(
                onClick = {
                    session.endWhatIf(keepChanged = true)
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Continue in the changed world")
            }
            return@Column
        }
        Text(
            "Pick one change. MeadowFork copies this exact world on day ${world.day}, applies the change to the copy " +
                "only, and runs both so you can compare them.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val living = SpeciesCatalog.all.filter { world.count(it) > 0 }
        val missing = SpeciesCatalog.all.filter { world.count(it) == 0 && it.isNativeTo(world.environment.id) }
        val options: List<Pair<String, List<Intervention>>> = listOf(
            "Remove a species" to living.map { RemoveSpecies(it.id) },
            "Introduce or boost a species" to
                missing.map { AddAnimals(it.id, 4) } + living.map { AddAnimals(it.id, 6) },
            "Change the environment" to listOf(
                SetDrought(!world.drought),
                ScaleWater(50),
                ScaleVegetation(50),
                ScaleVegetation(150),
            ),
        )
        for ((title, choices) in options) {
            if (choices.isEmpty()) continue
            SectionLabel(title)
            for (choice in choices) {
                Row(
                    Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable(role = Role.Button) {
                            session.startWhatIf(choice)
                            onClose()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(choice.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Glyph(GlyphKind.Fork, Tone.Leaf, size = 18.dp)
                }
            }
        }
    }
}

@Composable
private fun MenuSheet(
    session: SandboxSession,
    modifier: Modifier,
    onSave: (SavedWorld) -> Unit,
    onSkip: (Int) -> Unit,
    onModel: () -> Unit,
    onExit: () -> Unit,
    onClose: () -> Unit,
) {
    var name by remember { mutableStateOf(session.config.name) }
    var saved by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(session.config.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            "${session.live.environment.name} · seed ${session.config.seed} · day ${session.live.day}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionLabel("Save")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(40)
                    saved = false
                },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                enabled = name.isNotBlank() && !saved,
                onClick = {
                    onSave(session.capture(name))
                    saved = true
                },
            ) {
                Text(if (saved) "Saved" else "Save")
            }
        }
        if (session.comparing) {
            Text(
                "Saving stores the original world. Finish the what-if first to keep the changed one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionLabel("Run ahead")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (days in listOf(10, 30, 60)) {
                FilledTonalButton(enabled = !session.busy, onClick = { onSkip(days) }) { Text("$days days") }
            }
        }
        SectionLabel("World")
        OutlinedButton(
            onClick = {
                session.restart()
                onClose()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Restart from day 0")
        }
        OutlinedButton(onClick = onModel, modifier = Modifier.fillMaxWidth()) { Text("How the model works") }
        TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Leave this world") }
    }
}
