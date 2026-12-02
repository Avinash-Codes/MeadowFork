package com.avinash.meadowfork.scene

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.PI

interface SceneContent {
    val skyTop: Int
    val skyHorizon: Int
    val selectedKey: Any?
    val canInspectAnimals: Boolean get() = false
    val inspectedAnimalDescription: String get() = ""

    fun advance(seconds: Float)

    fun draw(pass: ScenePass)

    fun select(key: Any?)

    fun inspectNextAnimal(): Boolean = false

    fun inspectPreviousAnimal(): Boolean = false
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
    allowOneFingerOrbit: Boolean = true,
) {
    val renderer = remember { SceneRenderer() }
    val painter = remember { AnimalPainter() }
    var clock by remember { mutableFloatStateOf(0f) }
    var keyboardFocused by remember { mutableStateOf(false) }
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
                camera.update(if (reducedMotion) 1f else seconds)
            }
        }
    }
    val pickRadius = with(LocalDensity.current) { 36.dp.toPx() }
    val gestures = if (!interactive) {
        Modifier
    } else {
        Modifier
            .pointerInput(camera, allowOneFingerOrbit) {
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
                        } else if (fingers == 1 && allowOneFingerOrbit) {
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
    val accessibleControls = if (!interactive) Modifier else Modifier
        .onKeyEvent {
            if (it.key == Key.Enter || it.key == Key.Spacebar) {
                if (it.type == KeyEventType.KeyUp) content.inspectNextAnimal()
                true
            } else false
        }
        .onFocusChanged { keyboardFocused = it.hasFocus }
        .focusable()
        .semantics {
            role = if (content.canInspectAnimals) Role.Button else Role.Image
            stateDescription = content.inspectedAnimalDescription.ifEmpty {
                if (content.canInspectAnimals) "No animal selected" else "No animals to inspect"
            }
            if (content.canInspectAnimals) onClick("Inspect next animal") { content.inspectNextAnimal() }
            customActions = buildList {
                if (content.canInspectAnimals) {
                    add(CustomAccessibilityAction("Inspect next animal", content::inspectNextAnimal))
                    add(CustomAccessibilityAction("Inspect previous animal", content::inspectPreviousAnimal))
                }
                if (content.selectedKey != null) {
                    add(CustomAccessibilityAction("Stop inspecting animal") {
                        content.select(null)
                        camera.reset()
                        true
                    })
                }
                add(CustomAccessibilityAction("Rotate view left") { camera.orbit(-0.3f, 0f); true })
                add(CustomAccessibilityAction("Rotate view right") { camera.orbit(0.3f, 0f); true })
                add(CustomAccessibilityAction("Look higher") { camera.orbit(0f, 0.15f); true })
                add(CustomAccessibilityAction("Look lower") { camera.orbit(0f, -0.15f); true })
                add(CustomAccessibilityAction("Zoom in") { camera.zoom(1.25f); true })
                add(CustomAccessibilityAction("Zoom out") { camera.zoom(0.8f); true })
                add(CustomAccessibilityAction("Reset view") { camera.reset(); true })
            }
        }
    Canvas(
        modifier.clipToBounds().then(gestures).then(accessibleControls)
            .semantics { contentDescription = description },
    ) {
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
        if (keyboardFocused) {
            drawRect(Color.Black, style = Stroke(6.dp.toPx()))
            drawRect(Color.White, style = Stroke(2.dp.toPx()))
        }
    }
}
