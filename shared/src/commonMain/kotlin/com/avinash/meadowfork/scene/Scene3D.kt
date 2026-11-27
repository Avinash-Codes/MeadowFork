package com.avinash.meadowfork.scene

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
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

class ScenePass(
    val renderer: SceneRenderer,
    val painter: AnimalPainter,
    val camera: OrbitCamera,
    val time: Float,
    val reducedMotion: Boolean = false,
) {
    val decorativeTime: Float get() = if (reducedMotion) 0f else time
}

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
    still: Boolean = false,
    reducedMotion: Boolean = false,
) {
    val renderer = remember { SceneRenderer() }
    val painter = remember { AnimalPainter() }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(content, camera, still, autoOrbit, reducedMotion) {
        if (still) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val seconds = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
                clock += seconds
                content.advance(seconds)
                if (autoOrbit != 0f && !reducedMotion) camera.orbit(autoOrbit * seconds, 0f)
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
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var dragging = false
                    var travelled = 0f
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        val pan = event.calculatePan()
                        if (fingers >= 2) {
                            dragging = true
                            camera.zoom(event.calculateZoom())
                            camera.orbit(-event.calculateRotation() * PI.toFloat() / 180f, 0f)
                            camera.pan(pan.x, pan.y)
                        } else if (fingers == 1) {
                            travelled += pan.getDistance()
                            if (travelled > viewConfiguration.touchSlop) dragging = true
                            if (dragging) camera.orbit(-pan.x * 0.006f, pan.y * 0.005f)
                        }
                        if (dragging) event.changes.forEach { if (it.positionChanged()) it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(content) {
                detectTapGestures { tap -> content.select(painter.pick(tap, pickRadius)) }
            }
    }
    Canvas(modifier.clipToBounds().then(gestures).semantics { contentDescription = description }) {
        val time = clock
        drawRect(Brush.verticalGradient(listOf(Color(content.skyTop), Color(content.skyHorizon))))
        renderer.begin(
            cameraFrame = camera.frame(size.width, size.height, insetTop, insetBottom),
            fog = content.skyHorizon,
            fogStart = camera.distance * 0.95f,
            fogEnd = camera.distance * 2.6f,
        )
        painter.begin()
        content.draw(ScenePass(renderer, painter, camera, time, reducedMotion))
        renderer.drawAll(this)
    }
}
