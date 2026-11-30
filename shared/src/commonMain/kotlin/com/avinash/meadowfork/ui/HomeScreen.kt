package com.avinash.meadowfork.ui

import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.scene.OrbitCamera
import com.avinash.meadowfork.scene.Scene3D
import com.avinash.meadowfork.scene.Vec3
import com.avinash.meadowfork.scene.WorldSceneContent

internal val homeCopyBacking = Tone.Ink.copy(alpha = 0.70f)

@Composable
fun HomeScreen(
    savedCount: Int,
    onCreate: () -> Unit,
    onPresets: () -> Unit,
    onGuided: () -> Unit,
    onSaved: () -> Unit,
    onModel: () -> Unit,
) {
    val demo = remember { SandboxSession(Presets.all.first().config) }
    val content = remember { WorldSceneContent(demo) }
    val camera = remember { OrbitCamera(homeDistance = 21f, homeTarget = Vec3(0f, -2.2f, 0f), homePitch = 0.52f) }
    val reducedMotion = prefersReducedMotion()
    Box(Modifier.fillMaxSize().background(Tone.Ink)) {
        Scene3D(
            content = content,
            camera = camera,
            description = "A living savanna: lions, elephants, zebras and gazelles around a waterhole",
            modifier = Modifier.fillMaxSize(),
            interactive = false,
            autoOrbit = 0.05f,
            reducedMotion = reducedMotion,
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.5f).background(
                Brush.verticalGradient(listOf(Color.Transparent, Tone.Ink.copy(alpha = 0.9f))),
            ),
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val stacked = LocalDensity.current.fontScale > 1.15f || maxWidth < 340.dp
            Column(
                Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).fillMaxWidth(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().background(
                            Brush.verticalGradient(listOf(Tone.Ink.copy(alpha = 0.86f), homeCopyBacking)),
                        ).statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 20.dp),
                    ) {
                        Text("MEADOWFORK", style = MaterialTheme.typography.labelSmall, color = Tone.Sun)
                        Text(
                            "Build a living world.",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            modifier = Modifier.padding(top = 6.dp).semantics { heading() },
                        )
                        Text(
                            "Choose a habitat, release its wildlife and watch what unfolds. " +
                                "Then change one thing and compare.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Box(
                        Modifier.fillMaxWidth().height(40.dp).background(
                            Brush.verticalGradient(listOf(homeCopyBacking, Color.Transparent)),
                        ),
                    )
                }
                Column(
                    Modifier.navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val live = demo.live
                    GlassPanel(shape = PillShape, color = Tone.Glass) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Tone.Fern))
                            Text(
                                "Live · ${demo.config.name} · day ${live.day}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .clip(PillShape)
                            .background(Brush.horizontalGradient(listOf(Tone.Sun, lerp(Tone.Sun, Tone.Clay, 0.4f))))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Pick a habitat, its animals and the conditions",
                                onClick = onCreate,
                            )
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Create an ecosystem",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            color = Tone.Ink,
                        )
                        Glyph(GlyphKind.Next, Tone.Ink, size = 22.dp)
                    }
                    val saved = when (savedCount) {
                        0 -> "None yet"
                        1 -> "1 world"
                        else -> "$savedCount worlds"
                    }
                    if (stacked) {
                        HomeTile(GlyphKind.Paw, "Presets", "Ready-made", onPresets, Modifier.fillMaxWidth())
                        HomeTile(GlyphKind.Fork, "Guided", "Experiments", onGuided, Modifier.fillMaxWidth())
                        HomeTile(GlyphKind.Save, "Saved", saved, onSaved, Modifier.fillMaxWidth())
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HomeTile(GlyphKind.Paw, "Presets", "Ready-made", onPresets, Modifier.weight(1f))
                            HomeTile(GlyphKind.Fork, "Guided", "Experiments", onGuided, Modifier.weight(1f))
                            HomeTile(GlyphKind.Save, "Saved", saved, onSaved, Modifier.weight(1f))
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(PillShape)
                            .clickable(role = Role.Button, onClick = onModel).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(GlyphKind.Book, Color.White, size = 16.dp)
                        Text("How the model works", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars).background(Tone.Ink),
        )
    }
}

@Composable
private fun HomeTile(glyph: GlyphKind, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier) {
    GlassPanel(
        modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Glyph(glyph, Tone.Sun, size = 16.dp)
                Text(title, style = MaterialTheme.typography.labelLarge)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
        }
    }
}
