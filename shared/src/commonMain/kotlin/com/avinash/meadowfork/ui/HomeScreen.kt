package com.avinash.meadowfork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
    val camera = remember { OrbitCamera(homeDistance = 27f, homeTarget = Vec3(0f, -3f, 0f), homePitch = 0.5f) }
    Box(Modifier.fillMaxSize().background(Tone.Ink)) {
        Scene3D(
            content = content,
            camera = camera,
            description = "A living savanna: lions, elephants, zebras and gazelles around a waterhole",
            modifier = Modifier.fillMaxSize(),
            interactive = false,
            autoOrbit = 0.05f,
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Tone.Ink.copy(alpha = 0.78f),
                    0.32f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to Tone.Ink.copy(alpha = 0.92f),
                ),
            ),
        )
        Column(Modifier.statusBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
            Text("MEADOWFORK", style = MaterialTheme.typography.labelSmall, color = Tone.Sun)
            Text(
                "Build a living world.",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                modifier = Modifier.padding(top = 6.dp).semantics { heading() },
            )
            Text(
                "Choose a habitat, release its wildlife and watch what unfolds. Then change one thing and compare.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(
                horizontal = 16.dp,
                vertical = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(Brush.horizontalGradient(listOf(Tone.Sun, lerp(Tone.Sun, Tone.Clay, 0.45f))))
                    .clickable(role = Role.Button, onClick = onCreate)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Create ecosystem", style = MaterialTheme.typography.titleLarge, color = Tone.Ink)
                    Text(
                        "Pick a habitat, its animals and the conditions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tone.Ink.copy(alpha = 0.8f),
                    )
                }
                Glyph(GlyphKind.Next, Tone.Ink, size = 26.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeTile(GlyphKind.Paw, "Presets", "Ready-made worlds", onPresets, Modifier.weight(1f))
                HomeTile(GlyphKind.Fork, "Guided", "Experiments", onGuided, Modifier.weight(1f))
                HomeTile(
                    GlyphKind.Save,
                    "My worlds",
                    if (savedCount == 0) "None saved yet" else "$savedCount saved",
                    onSaved,
                    Modifier.weight(1f),
                )
            }
            Row(
                Modifier.fillMaxWidth().clip(PillShape).clickable(role = Role.Button, onClick = onModel).padding(8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(GlyphKind.Book, Color.White.copy(alpha = 0.85f), size = 16.dp)
                Spacer(Modifier.height(1.dp).padding(horizontal = 4.dp))
                Text(
                    "  How the model works",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun HomeTile(glyph: GlyphKind, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier) {
    GlassPanel(modifier.clip(CardShape).clickable(role = Role.Button, onClick = onClick), shape = CardShape) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Glyph(glyph, Tone.Sun, size = 22.dp)
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
            )
        }
    }
}
