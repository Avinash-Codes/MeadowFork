package com.avinash.meadowfork.scene

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.sqrt

internal fun modelPreviewCamera(model: AnimalModel): OrbitCamera {
    val target = Vec3(0f, model.centerHeight * 1.1f, 0f)
    var radiusSquared = 0f
    for (part in model.parts) {
        val positions = part.mesh.positions
        for (offset in positions.indices step 3) {
            val x = positions[offset]
            val y = positions[offset + 1] - target.y
            val z = positions[offset + 2]
            radiusSquared = maxOf(radiusSquared, x * x + y * y + z * z)
        }
    }
    val minimumDistance = sqrt(radiusSquared) + SceneRenderer.NEAR + 0.05f
    return OrbitCamera(
        homeDistance = maxOf(model.shadowRadius * 2.2f + model.centerHeight * 2.1f, minimumDistance),
        homeTarget = target,
        homePitch = 0.3f,
    )
}

@Composable
fun ModelPreview(model: AnimalModel, modifier: Modifier = Modifier, spin: Boolean = true, turn: Float = 0.7f) {
    val renderer = remember { SceneRenderer() }
    val painter = remember { AnimalPainter() }
    val camera = remember(model) { modelPreviewCamera(model) }
    var clock by remember { mutableFloatStateOf(0f) }
    if (spin) {
        LaunchedEffect(model) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) clock += ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    last = now
                }
            }
        }
    }
    Canvas(modifier.clipToBounds()) {
        camera.yaw = turn + clock * 0.45f
        renderer.begin(camera.frame(size.width, size.height), fogStart = 1000f, fogEnd = 2000f)
        painter.begin()
        val pose = AnimalPose(
            key = model,
            model = model,
            seed = 0,
            x = 0f,
            y = 0f,
            z = 0f,
            headingX = 0f,
            headingZ = 1f,
            gait = 0f,
            headDown = 0f,
        )
        painter.draw(renderer, pose, clock, false, null)
        renderer.drawAll(this)
    }
}
