package com.avinash.meadowfork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.avinash.meadowfork.ecology.AddAnimals
import com.avinash.meadowfork.ecology.Eco
import com.avinash.meadowfork.ecology.Intervention
import com.avinash.meadowfork.ecology.RemoveSpecies
import com.avinash.meadowfork.ecology.SaveCodec
import com.avinash.meadowfork.ecology.SavedWorld
import com.avinash.meadowfork.ecology.ScaleVegetation
import com.avinash.meadowfork.ecology.ScaleWater
import com.avinash.meadowfork.ecology.SetDrought
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.Traits
import com.avinash.meadowfork.ecology.World
import com.avinash.meadowfork.scene.OrbitCamera
import com.avinash.meadowfork.scene.Scene3D
import com.avinash.meadowfork.scene.Vec3
import com.avinash.meadowfork.scene.WorldSceneContent
import com.avinash.meadowfork.scene.WorldScenery
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Sheet { Add, Environment, WhatIf, Insights, Menu }

private enum class CameraView(val label: String) { Overview("Overview"), Explore("Explore") }

private const val WORLD_DISTANCE = 24f
private const val EXPLORE_DISTANCE = 12f
private const val FOLLOW_DISTANCE = 8.5f
private const val FOLLOW_PITCH = 0.66f
private val COUNTER_ROOM = 52.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SandboxScreen(
    session: SandboxSession,
    onExit: () -> Unit,
    onSave: (SavedWorld) -> Result<Unit>,
    onModel: () -> Unit,
) {
    val content = remember(session) { WorldSceneContent(session) }
    val camera = remember(session) {
        OrbitCamera(
            homeDistance = WORLD_DISTANCE,
            homeTarget = Vec3(0f, 0f, 0.5f),
            homePitch = 0.7f,
            homeYaw = 0.75f,
            bounds = 12f,
            minDistance = 5f,
            maxDistance = 40f,
        )
    }
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var info by remember { mutableStateOf<Traits?>(null) }
    var hintVisible by remember(session) { mutableStateOf(session.hint != null) }
    var populationOpen by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(CameraView.Overview) }
    var topHeight by remember { mutableIntStateOf(0) }
    var bottomHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val accessibilityManager = LocalAccessibilityManager.current
    val reducedMotion = prefersReducedMotion()
    val sheetState = rememberFullSheetState()
    val infoState = rememberFullSheetState()
    val pulse = session.pulse
    val world = session.world
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { session.playing = false }
    LaunchedEffect(session.selectedId, pulse) {
        val animal = session.selectedId?.let(world::find)
        if (animal == null) {
            if (session.selectedId != null) session.select(null)
        } else {
            camera.focusOn(scenePoint(world, animal.x, animal.z))
        }
    }
    LaunchedEffect(hintVisible) {
        if (hintVisible) {
            delay(15_000)
            hintVisible = false
        }
    }
    LaunchedEffect(session.selectedId == null) {
        if (session.selectedId != null) {
            hintVisible = false
            populationOpen = false
        }
        when {
            session.selectedId != null -> camera.flyTo(camera.target, FOLLOW_DISTANCE, FOLLOW_PITCH)
            view == CameraView.Overview -> camera.reset()
            else -> camera.flyTo(camera.target, EXPLORE_DISTANCE, 0.55f)
        }
    }
    LaunchedEffect(session.highlightSpecies) {
        if (session.highlightSpecies != null) {
            delay(6000)
            session.locate(null)
        }
    }
    LaunchedEffect(session.sighting?.serial, accessibilityManager) {
        if (session.sighting != null) {
            val timeout = accessibilityManager?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = 4500L,
                containsIcons = true,
                containsText = true,
                containsControls = true,
            ) ?: 4500L
            delay(timeout)
            session.dismissSighting()
        }
    }
    fun skip(days: Int) {
        scope.launch { session.skipDays(days) }
    }
    fun locate(traits: Traits) {
        val members = world.animals.filter { it.species === traits }
        if (members.isEmpty()) return
        populationOpen = false
        hintVisible = false
        session.select(null)
        session.locate(traits.id)
        view = CameraView.Explore
        val x = members.sumOf { it.x.toLong() } / members.size
        val z = members.sumOf { it.z.toLong() } / members.size
        camera.flyTo(scenePoint(world, x.toInt(), z.toInt()), EXPLORE_DISTANCE + 2f, 0.62f)
    }
    fun switchView() {
        if (session.selectedId != null) {
            session.select(null)
            return
        }
        view = if (view == CameraView.Overview) CameraView.Explore else CameraView.Overview
        if (view == CameraView.Overview) {
            camera.reset()
        } else {
            val (x, z) = busiestSpot(world)
            camera.flyTo(scenePoint(world, x, z), EXPLORE_DISTANCE, 0.55f)
        }
    }

    Box(Modifier.fillMaxSize().background(Tone.Ink)) {
        Scene3D(
            content = content,
            camera = camera,
            description = "${world.environment.name} on day ${world.day}: " +
                SpeciesCatalog.all.filter { world.count(it) > 0 }
                    .joinToString { "${world.count(it)} ${it.plural.lowercase()}" },
            modifier = Modifier.fillMaxSize(),
            insetTop = topHeight + with(density) { COUNTER_ROOM.toPx() },
            insetBottom = bottomHeight.toFloat(),
            reducedMotion = reducedMotion,
        )
        Column(
            Modifier.fillMaxWidth().onSizeChanged { topHeight = it.height }.statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TopBar(session, onExit, onMenu = { sheet = Sheet.Menu })
            if (session.comparing) CompareBar(session, ::skip)
        }
        Column(
            Modifier.padding(top = with(density) { topHeight.toDp() }).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PopulationPanel(
                session = session,
                open = populationOpen,
                onToggle = { populationOpen = !populationOpen },
                onLocate = ::locate,
                onInfo = { info = it },
            )
            if (session.alerts) {
                session.sighting?.let { found ->
                    SightingToast(found) {
                        session.dismissSighting()
                        val alive = found.focusId?.let(world::find)
                        if (alive != null) {
                            session.select(alive.id)
                        } else if (found.x != null && found.z != null) {
                            view = CameraView.Explore
                            camera.flyTo(scenePoint(world, found.x, found.z), EXPLORE_DISTANCE - 2f, 0.55f)
                        }
                    }
                }
            }
            if (hintVisible) {
                GlassPanel(
                    Modifier.widthIn(max = 340.dp).clickable(onClickLabel = "Dismiss") { hintVisible = false },
                    color = Tone.Moss.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            session.hint.orEmpty(),
                            Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Glyph(GlyphKind.Close, Color.White.copy(alpha = 0.8f), size = 12.dp)
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomHeight = it.height }
                .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CameraChip(
                label = if (session.selectedId != null) "Following" else view.label,
                modifier = Modifier.align(Alignment.End),
                onClick = ::switchView,
            )
            session.selectedId?.let(session::inspect)?.let { inspected ->
                AnimalCard(inspected, onInfo = { info = inspected.animal.species }, onClose = { session.select(null) })
            }
            if (session.busy) {
                GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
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
            ControlBar(session, onSheet = { sheet = it })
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
        ModalBottomSheet(onDismissRequest = { info = null }, sheetState = infoState) {
            SpeciesKnowledge(
                traits,
                world.environment.id,
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            )
        }
    }
}

private fun scenePoint(world: World, x: Int, z: Int): Vec3 {
    val sx = WorldScenery.toScene(x, world.map)
    val sz = WorldScenery.toScene(z, world.map)
    return Vec3(sx, WorldScenery.height(world.map, sx, sz), sz)
}

private fun busiestSpot(world: World): Pair<Int, Int> {
    val map = world.map
    val counts = IntArray(map.cells)
    for (animal in world.animals) counts[map.cellIndex(animal.x, animal.z)]++
    var best = map.cells / 2
    var bestScore = -1
    for (cell in 0 until map.cells) {
        val cx = cell % map.size
        val cz = cell / map.size
        var score = 0
        for (dz in -2..2) for (dx in -2..2) {
            val x = cx + dx
            val z = cz + dz
            if (x in 0 until map.size && z in 0 until map.size) score += counts[z * map.size + x]
        }
        if (score > bestScore) {
            bestScore = score
            best = cell
        }
    }
    return map.centerX(best) to map.centerZ(best)
}

@Composable
private fun TopBar(session: SandboxSession, onExit: () -> Unit, onMenu: () -> Unit) {
    val world = session.live
    val status = "Day ${world.day} · ${session.statusLine()}"
    val (glyph, tint) = when {
        world.drought -> GlyphKind.Sun to Tone.Clay
        world.rainToday > 0 -> GlyphKind.Drop to Tone.Sky
        else -> GlyphKind.Sun to Tone.Sun
    }
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(GlyphKind.Back, "Leave this world", onExit, background = Color.Transparent, size = 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    session.config.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Glyph(glyph, tint, size = 12.dp)
                    Text(
                        status,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            RoundButton(GlyphKind.More, "World menu", onMenu, background = Color.Transparent, size = 44.dp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PopulationPanel(
    session: SandboxSession,
    open: Boolean,
    onToggle: () -> Unit,
    onLocate: (Traits) -> Unit,
    onInfo: (Traits) -> Unit,
) {
    val world = session.live
    val present = SpeciesCatalog.all.filter { world.everPresent[it.index] }
    if (present.isEmpty()) return
    val summary = present.joinToString { "${world.count(it)} ${it.plural.lowercase()}" }
    GlassPanel(
        Modifier.widthIn(max = if (open) 320.dp else 360.dp),
        shape = RoundedCornerShape(18.dp),
        color = Tone.GlassSoft,
    ) {
        if (!open) {
            FlowRow(
                Modifier.clickable(role = Role.Button, onClickLabel = "Show wildlife", onClick = onToggle)
                    .semantics { contentDescription = "Wildlife: $summary" }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                for (traits in present) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        SpeciesDot(traits)
                        Text("${world.count(traits)}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Glyph(GlyphKind.Down, Color.White.copy(alpha = 0.7f), size = 14.dp)
            }
            return@GlassPanel
        }
        Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(
                    role = Role.Button,
                    onClickLabel = "Hide wildlife",
                    onClick = onToggle,
                )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Wildlife", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Glyph(GlyphKind.Up, Color.White.copy(alpha = 0.7f), size = 14.dp)
            }
            for (traits in present) {
                val count = world.count(traits)
                val earlier = world.history.getOrNull(world.history.size - 6)?.count(traits.id)
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "About ${traits.plural}") { onInfo(traits) }
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpeciesDot(traits)
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(traits.plural, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        val trend = when {
                            count == 0 -> "None left"
                            earlier == null || earlier == count -> "Steady"
                            count > earlier -> "Up ${count - earlier} in 5 days"
                            else -> "Down ${earlier - count} in 5 days"
                        }
                        Text(
                            trend,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            color = when {
                                count == 0 -> Tone.Clay
                                earlier != null && count < earlier -> Tone.Sun
                                else -> Color.White.copy(alpha = 0.6f)
                            },
                        )
                    }
                    Text("$count", style = MaterialTheme.typography.titleSmall)
                    RoundButton(
                        GlyphKind.Locate,
                        "Find ${traits.plural.lowercase()}",
                        onClick = { onLocate(traits) },
                        background = Color.Transparent,
                        size = 44.dp,
                        enabled = count > 0,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeciesDot(traits: Traits) {
    Box(
        Modifier.size(10.dp).clip(CircleShape).background(Tone.of(traits.id))
            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
    )
}

@Composable
private fun SightingToast(found: Sighting, onOpen: () -> Unit) {
    val color = when (found.kind) {
        SightingKind.Hunt, SightingKind.Death, SightingKind.Extinction -> Tone.Clay
        SightingKind.Birth, SightingKind.Herd -> Tone.Fern
        SightingKind.Water -> Tone.Sky
        SightingKind.Grass -> Tone.Sun
    }
    val canFocus = found.focusId != null || found.x != null
    GlassPanel(
        Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(16.dp))
            .clickable(enabled = canFocus, role = Role.Button, onClickLabel = "Show where", onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(
                found.text,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
            )
            Text(
                if (canFocus) "Day ${found.day} · View" else "Day ${found.day}",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                color = Tone.Sun,
            )
        }
    }
}

@Composable
private fun CameraChip(label: String, modifier: Modifier, onClick: () -> Unit) {
    GlassPanel(
        modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Change camera", onClick = onClick)
            .semantics { contentDescription = "Camera: $label" },
        shape = CircleShape,
        color = Tone.GlassSoft,
    ) {
        Row(
            Modifier.height(40.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Glyph(GlyphKind.Frame, Color.White, size = 16.dp)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ControlBar(session: SandboxSession, onSheet: (Sheet) -> Unit) {
    val world = session.live
    val drought = world.drought
    val compact = LocalDensity.current.fontScale > 1.15f
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoundButton(
            if (session.playing) GlyphKind.Pause else GlyphKind.Play,
            if (session.playing) "Pause" else "Play",
            onClick = { session.playing = !session.playing },
            background = Tone.Sun,
            tint = Tone.Ink,
            size = 52.dp,
        )
        GlassPanel(
            Modifier.clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Change speed", onClick = session::cycleSpeed)
                .semantics { contentDescription = "Speed ${SPEEDS[session.speedIndex].label}" },
            shape = CircleShape,
            color = Tone.GlassSoft,
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Text(SPEEDS[session.speedIndex].label, style = MaterialTheme.typography.labelLarge)
            }
        }
        GlassPanel(Modifier.weight(1f), shape = RoundedCornerShape(26.dp), color = Tone.Glass) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                ToolButton(GlyphKind.Paw, "Animals", compact, Modifier.weight(1f)) { onSheet(Sheet.Add) }
                ToolButton(GlyphKind.Sun, "Climate", compact, Modifier.weight(1f), active = drought) {
                    onSheet(Sheet.Environment)
                }
                ToolButton(GlyphKind.Fork, "What if", compact, Modifier.weight(1f), active = session.comparing) {
                    onSheet(Sheet.WhatIf)
                }
                ToolButton(GlyphKind.Chart, "Insights", compact, Modifier.weight(1f)) { onSheet(Sheet.Insights) }
            }
        }
    }
}

@Composable
private fun ToolButton(
    glyph: GlyphKind,
    label: String,
    compact: Boolean,
    modifier: Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (active) Tone.Sun else Color.White
    Column(
        modifier.height(54.dp).clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Glyph(glyph, tint, size = if (compact) 24.dp else 20.dp)
        if (!compact) {
            Spacer(Modifier.height(3.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp,
                ),
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompareBar(session: SandboxSession, onSkip: (Int) -> Unit) {
    val stacked = LocalDensity.current.fontScale > 1.15f
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    (if (stacked) Modifier.fillMaxWidth() else Modifier.weight(1f))
                        .clip(CircleShape).background(Tone.Line).selectableGroup(),
                ) {
                    for (changed in listOf(false, true)) {
                        val selected = session.viewingAlternate == changed
                        Text(
                            if (changed) "Changed" else "Original",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Tone.Ink else Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).clip(CircleShape)
                                .background(if (selected) Tone.Sun else Color.Transparent)
                                .selectable(
                                    selected = selected,
                                    role = Role.Tab,
                                    onClick = {
                                        session.viewingAlternate = changed
                                        session.select(null)
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                        )
                    }
                }
                Text(
                    "+30 days",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    modifier = Modifier.clip(CircleShape).background(Tone.Line)
                        .clickable(enabled = !session.busy, role = Role.Button, onClickLabel = "Run both 30 days") {
                            onSkip(30)
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
            Text(
                "From day ${session.forkDay}: ${session.whatIf?.label.orEmpty()}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun AnimalCard(inspected: InspectedAnimal, onInfo: () -> Unit, onClose: () -> Unit) {
    val traits = inspected.animal.species
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpeciesPortrait(traits, Modifier.size(64.dp), spin = true)
                Column(Modifier.weight(1f)) {
                    Text(traits.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(
                        traits.scientificName,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    Text(
                        "${inspected.lifeStage} · ${traits.diet.label.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    RoundButton(GlyphKind.Close, "Stop following", onClose, background = Tone.Line, size = 44.dp)
                    RoundButton(
                        GlyphKind.Book,
                        "Field guide: ${traits.plural}",
                        onInfo,
                        background = Tone.Line,
                        size = 44.dp,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Tone.Sun))
                Text(inspected.doing, style = MaterialTheme.typography.titleSmall, color = Tone.Sun)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Meter("Energy", inspected.energyPercent, Tone.Sun, Modifier.weight(1f))
                Meter("Water", inspected.waterPercent, Tone.Sky, Modifier.weight(1f))
            }
            inspected.challenges.firstOrNull()?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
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
                Text("$count here", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                for (amount in listOf(1, 5)) {
                    Text(
                        "+$amount",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(end = 6.dp).clip(PillShape)
                            .background(if (session.comparing) Tone.Muted.copy(alpha = 0.6f) else Tone.Leaf)
                            .clickable(enabled = !session.comparing, role = Role.Button) {
                                session.apply(AddAnimals(traits.id, amount))
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp)
                            .semantics { contentDescription = "Add $amount ${traits.plural}" },
                    )
                }
                RoundButton(
                    GlyphKind.Trash,
                    "Remove all ${traits.plural}",
                    onClick = { session.apply(RemoveSpecies(traits.id)) },
                    background = Tone.Clay.copy(alpha = 0.12f),
                    tint = Tone.Clay,
                    size = 44.dp,
                    enabled = count > 0 && !session.comparing,
                )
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
                modifier = Modifier.semantics { contentDescription = "Drought" },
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
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (percent in listOf(50, 100, 150)) {
                val choice = Modifier.semantics {
                    contentDescription = "$title, $percent percent"
                    selected = percent == current
                }
                if (percent == current) {
                    Button(onClick = {}, enabled = enabled, modifier = choice) { Text("$percent%") }
                } else {
                    OutlinedButton(onClick = { onChange(percent) }, enabled = enabled, modifier = choice) {
                        Text("$percent%")
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatIfSheet(session: SandboxSession, modifier: Modifier, onSkip: (Int) -> Unit, onClose: () -> Unit) {
    val world = if (session.comparing) session.primary else session.live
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuSheet(
    session: SandboxSession,
    modifier: Modifier,
    onSave: (SavedWorld) -> Result<Unit>,
    onSkip: (Int) -> Unit,
    onModel: () -> Unit,
    onExit: () -> Unit,
    onClose: () -> Unit,
) {
    var name by remember { mutableStateOf(session.config.name) }
    var saved by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val tooOld = !SaveCodec.canSave(session.primary)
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
                    problem = null
                },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                enabled = name.isNotBlank() && !saved && !tooOld,
                onClick = {
                    val result = runCatching { session.capture(name) }.mapCatching { onSave(it).getOrThrow() }
                    saved = result.isSuccess
                    problem = result.exceptionOrNull()?.message ?: if (result.isFailure) {
                        "The save could not be written to this device. Try again."
                    } else null
                },
            ) {
                Text(if (saved) "Saved" else "Save")
            }
        }
        if (tooOld) {
            Text(
                "This world exceeds the ${SaveCodec.MAX_DAYS}-day replay limit, so it cannot be saved. " +
                    "Saves store the settings and your changes, then replay them hour by hour when opened.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        problem?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (session.comparing) {
            Text(
                "Saving stores the original world. Finish the what-if first to keep the changed one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Wildlife alerts", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Short notes when the model records a hunt, birth, death or water change",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = session.alerts,
                onCheckedChange = { session.alerts = it },
                modifier = Modifier.semantics { contentDescription = "Wildlife alerts" },
            )
        }
        SectionLabel("Run ahead")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
