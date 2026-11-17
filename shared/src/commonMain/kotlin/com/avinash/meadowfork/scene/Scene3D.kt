package com.avinash.meadowfork.scene

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI

interface SceneContent {
    val skyTop: Int
    val skyHorizon: Int
    val selectedKey: Any?

    fun advance(seconds: Float)

    fun draw(pass: ScenePass)

    fun select(key: Any?)
}

class ScenePass(val renderer: SceneRenderer, val painter: AnimalPainter, val camera: OrbitCamera, val time: Float)

@Composable
fun Scene3D(
    content: SceneContent,
    camera: OrbitCamera,
    description: String,
    modifier: Modifier = Modifier,
    insetTop: Float = 0f,
    insetBottom: Float = 0f,
    interactive: Boolean = true,
    autoOrbit: Float = 0f,
) {
    val renderer = remember { SceneRenderer() }
    val painter = remember { AnimalPainter() }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(content, camera) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val seconds = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
                clock += seconds
                content.advance(seconds)
                if (autoOrbit != 0f) camera.orbit(autoOrbit * seconds, 0f)
                camera.update(seconds)
            }
        }
    }
    val pickRadius = with(LocalDensity.current) { 36.dp.toPx() }
    val gestures = if (!interactive) {
        Modifier
    } else {
        Modifier
            .pointerInput(camera) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    camera.orbit(-pan.x * 0.006f - rotation * PI.toFloat() / 180f, pan.y * 0.005f)
                    camera.zoom(zoom)
                }
            }
            .pointerInput(content) {
                detectTapGestures { tap -> content.select(painter.pick(tap, pickRadius)) }
            }
    }
    Canvas(modifier.then(gestures).semantics { contentDescription = description }) {
        val time = clock
        drawRect(Brush.verticalGradient(listOf(Color(content.skyTop), Color(content.skyHorizon))))
        renderer.begin(
            cameraFrame = camera.frame(size.width, size.height, insetTop, insetBottom),
            fog = content.skyHorizon,
            fogStart = camera.distance * 0.8f,
            fogEnd = camera.distance * 2.2f,
        )
        painter.begin()
        content.draw(ScenePass(renderer, painter, camera, time))
        renderer.ground.draw(this)
        renderer.shadows.draw(this)
        renderer.objects.draw(this)
    }
}
