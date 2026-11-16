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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.simulation.AnimalId
import com.avinash.meadowfork.simulation.Snapshot
import com.avinash.meadowfork.simulation.Species
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin

interface SceneSource {
    val playhead: Float
    val selectedAnimal: AnimalId?

    fun visibleDays(): Pair<Snapshot, Snapshot?>?

    fun advance(seconds: Float)

    fun selectAnimal(id: AnimalId?)
}

@Composable
fun MeadowScene(
    source: SceneSource,
    camera: OrbitCamera,
    description: String,
    modifier: Modifier = Modifier,
    insetTop: Float = 0f,
    insetBottom: Float = 0f,
) {
    val renderer = remember { SceneRenderer() }
    val scenery = remember { SceneryFactory.build() }
    val view = remember { SceneView() }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(source, camera) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val seconds = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
                clock += seconds
                source.advance(seconds)
                camera.update(seconds)
            }
        }
    }
    val pickRadius = with(LocalDensity.current) { 32.dp.toPx() }
    val sky = remember { Brush.verticalGradient(listOf(Color(Lighting.skyTop), Color(Lighting.skyHorizon))) }
    Canvas(
        modifier
            .pointerInput(camera) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    camera.orbit(-pan.x * 0.006f - rotation * PI.toFloat() / 180f, pan.y * 0.005f)
                    camera.zoom(zoom)
                }
            }
            .pointerInput(source) {
                detectTapGestures { tap -> source.selectAnimal(view.pick(tap, pickRadius)) }
            }
            .semantics { contentDescription = description },
    ) {
        drawRect(sky)
        val time = clock
        val (from, to) = source.visibleDays() ?: return@Canvas
        val fraction = source.playhead - from.world.day
        renderer.begin(camera.frame(size.width, size.height, insetTop, insetBottom))
        val grass = if (to != null && fraction > 0.6f) to.world.grassTimers else from.world.grassTimers
        val meadow = view.meadow(grass)
        renderer.submitStatic(scenery.ground, renderer.ground)
        renderer.submitStatic(meadow.first, renderer.ground)
        renderer.submitStatic(scenery.props, renderer.objects)
        renderer.submitStatic(meadow.second, renderer.objects)
        view.drawClouds(renderer, scenery, time)
        view.drawAnimals(renderer, AnimalMotion.poses(from, to, fraction), time, source.selectedAnimal, camera)
        renderer.ground.draw(this)
        renderer.shadows.draw(this)
        renderer.objects.draw(this)
    }
}

private class SceneView {
    private var meadowKey: List<Int>? = null
    private var meadowGeometry: Pair<StaticGeometry, StaticGeometry>? = null
    private val headings = HashMap<AnimalId, Float>()
    private val placement = Matrix34()
    private val local = Matrix34()
    private val combined = Matrix34()
    private val projected = FloatArray(3)
    private val pickIds = ArrayList<AnimalId>()
    private var pickX = FloatArray(256)
    private var pickY = FloatArray(256)

    fun meadow(grassTimers: List<Int>): Pair<StaticGeometry, StaticGeometry> {
        val cached = meadowGeometry
        if (cached != null && meadowKey === grassTimers) return cached
        return SceneryFactory.buildMeadow(grassTimers).also {
            meadowKey = grassTimers
            meadowGeometry = it
        }
    }

    fun drawClouds(renderer: SceneRenderer, scenery: Scenery, time: Float) {
        scenery.clouds.forEachIndexed { index, cloud ->
            val drift = (time * 0.3f + index * 14f) % 44f - 22f
            placement.setPlacement(drift, 9.5f + index * 1.2f, -19f + index * 2.5f, 0.3f * index, 0f, 1.2f)
            renderer.submitMesh(cloud, placement, renderer.objects)
        }
    }

    fun drawAnimals(
        renderer: SceneRenderer,
        poses: List<AnimalPose>,
        time: Float,
        selected: AnimalId?,
        camera: OrbitCamera,
    ) {
        pickIds.clear()
        if (pickX.size < poses.size) {
            pickX = FloatArray(poses.size * 2)
            pickY = FloatArray(poses.size * 2)
        }
        for (pose in poses) {
            val model = AnimalModels.of(pose.species)
            val ground = MeadowSpace.height(pose.x, pose.z)
            val yaw = headingFor(pose)
            val roll = pose.fallen * PI.toFloat() / 2f * if (pose.id.path.last() % 2 == 0) 1f else -1f
            val bob = if (pose.gait > 0f) {
                abs(sin(pose.stride * PI.toFloat() * 6f)) * 0.025f * pose.gait
            } else {
                sin(time * 2.2f + pose.id.path.last()) * 0.004f
            }
            if (pose.alpha > 0.6f && pose.fallen < 0.5f) {
                placement.setPlacement(pose.x, ground, pose.z, 0f, 0f, model.shadowRadius * pose.scale)
                renderer.submitMesh(AnimalModels.shadow, placement, renderer.shadows, lit = false)
            }
            if (pose.id == selected) {
                placement.setPlacement(pose.x, ground + 0.01f, pose.z, 0f, 0f, model.shadowRadius * 1.6f)
                renderer.submitMesh(AnimalModels.selectionRing, placement, renderer.shadows, lit = false)
                camera.focusOn(Vec3(pose.x, ground, pose.z))
            }
            placement.setPlacement(pose.x, ground + bob, pose.z, yaw, roll, pose.scale)
            for (part in model.parts) {
                val angle = partAngle(part.kind, pose, time)
                if (angle == 0f) {
                    renderer.submitMesh(part.mesh, placement, renderer.objects, alpha = pose.alpha)
                } else {
                    local.setPitchAbout(part.pivotY, part.pivotZ, angle)
                    combined.setProduct(placement, local)
                    renderer.submitMesh(part.mesh, combined, renderer.objects, alpha = pose.alpha)
                }
            }
            if (pose.alpha > 0.5f && renderer.project(pose.x, ground + model.centerHeight, pose.z, projected)) {
                pickX[pickIds.size] = projected[0]
                pickY[pickIds.size] = projected[1]
                pickIds += pose.id
            }
        }
    }

    fun pick(tap: Offset, radius: Float): AnimalId? {
        var best: AnimalId? = null
        var bestDistance = radius * radius
        for (index in pickIds.indices) {
            val dx = pickX[index] - tap.x
            val dy = pickY[index] - tap.y
            val distance = dx * dx + dy * dy
            if (distance < bestDistance) {
                bestDistance = distance
                best = pickIds[index]
            }
        }
        return best
    }

    private fun headingFor(pose: AnimalPose): Float {
        val current = headings[pose.id] ?: AnimalMotion.restingYaw(pose.id)
        if (pose.headingX == 0f && pose.headingZ == 0f) {
            headings[pose.id] = current
            return current
        }
        val target = atan2(pose.headingX, pose.headingZ)
        var delta = target - current
        while (delta > PI) delta -= 2f * PI.toFloat()
        while (delta < -PI) delta += 2f * PI.toFloat()
        val turned = current + delta * 0.25f
        headings[pose.id] = turned
        return turned
    }

    private fun partAngle(kind: PartKind, pose: AnimalPose, time: Float): Float {
        val swing = sin(pose.stride * PI.toFloat() * 6f) * 0.55f * minOf(pose.gait, 1.4f)
        return when (kind) {
            PartKind.Body -> 0f
            PartKind.Head -> {
                val idle = if (pose.gait == 0f) sin(time * 1.3f + pose.id.path.last()) * 0.04f else 0f
                pose.headDown * 0.85f + idle
            }
            PartKind.FrontLeftLeg, PartKind.BackRightLeg -> swing
            PartKind.FrontRightLeg, PartKind.BackLeftLeg -> -swing
            PartKind.Tail -> {
                if (pose.species == Species.Wolf) -0.35f + sin(time * 3f + pose.id.path.last()) * 0.12f else 0f
            }
        }
    }
}

