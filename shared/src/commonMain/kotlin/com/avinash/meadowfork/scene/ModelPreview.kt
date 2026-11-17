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

@Composable
fun ModelPreview(model: AnimalModel, modifier: Modifier = Modifier, spin: Boolean = true, turn: Float = 0.7f) {
    val renderer = remember { SceneRenderer() }
    val painter = remember { AnimalPainter() }
    val camera = remember(model) {
        OrbitCamera(
            homeDistance = model.shadowRadius * 2.7f + model.centerHeight * 2.4f,
            homeTarget = Vec3(0f, model.centerHeight * 1.1f, 0f),
            homePitch = 0.3f,
        )
    }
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
    Canvas(modifier) {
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
            stridePhase = 0f,
            headDown = 0f,
        )
        painter.draw(renderer, pose, clock, false, null)
        renderer.shadows.draw(this)
        renderer.objects.draw(this)
    }
}
