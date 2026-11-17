package com.avinash.meadowfork.scene

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin

class AnimalPose(
    val key: Any,
    val model: AnimalModel,
    val seed: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val headingX: Float,
    val headingZ: Float,
    val gait: Float,
    val stridePhase: Float,
    val headDown: Float,
    val rest: Float = 0f,
    val fallen: Float = 0f,
    val scale: Float = 1f,
    val alpha: Float = 1f,
)

class AnimalPainter {
    private class Smoothed(var yaw: Float, var headDown: Float, var rest: Float, var frame: Int)

    private val smoothed = HashMap<Any, Smoothed>()
    private val placement = Matrix34()
    private val local = Matrix34()
    private val combined = Matrix34()
    private val projected = FloatArray(3)
    private val pickKeys = ArrayList<Any>()
    private var pickX = FloatArray(256)
    private var pickY = FloatArray(256)
    private var frame = 0

    fun begin() {
        pickKeys.clear()
        frame++
        if (frame % 600 == 0) smoothed.entries.removeAll { frame - it.value.frame > 300 }
    }

    fun draw(renderer: SceneRenderer, pose: AnimalPose, time: Float, selected: Boolean, camera: OrbitCamera?) {
        val model = pose.model
        val state = smooth(pose)
        val roll = pose.fallen * PI.toFloat() / 2f * if (pose.seed % 2 == 0) 1f else -1f
        val moving = pose.gait > 0f
        val bob = when {
            moving && model.hop > 0f -> abs(sin(pose.stridePhase * 0.5f)) * 0.09f * model.hop
            moving -> abs(sin(pose.stridePhase)) * 0.025f * pose.gait
            else -> sin(time * 2.2f + pose.seed) * 0.004f
        }
        val lowered = model.legHeight * 0.55f * state.rest * pose.scale
        if (pose.alpha > 0.6f && pose.fallen < 0.5f) {
            placement.setPlacement(pose.x, pose.y, pose.z, 0f, 0f, model.shadowRadius * pose.scale)
            renderer.submitMesh(AnimalModels.shadow, placement, renderer.shadows, lit = false)
        }
        if (selected) {
            placement.setPlacement(pose.x, pose.y + 0.01f, pose.z, 0f, 0f, model.shadowRadius * 1.6f * pose.scale)
            renderer.submitMesh(AnimalModels.selectionRing, placement, renderer.shadows, lit = false)
            camera?.focusOn(Vec3(pose.x, pose.y, pose.z))
        }
        placement.setPlacement(pose.x, pose.y + bob - lowered, pose.z, state.yaw, roll, pose.scale)
        for (part in model.parts) {
            val angle = partAngle(part.kind, pose, state, time)
            if (angle == 0f) {
                renderer.submitMesh(part.mesh, placement, renderer.objects, alpha = pose.alpha)
            } else {
                local.setPitchAbout(part.pivotY, part.pivotZ, angle)
                combined.setProduct(placement, local)
                renderer.submitMesh(part.mesh, combined, renderer.objects, alpha = pose.alpha)
            }
        }
        val center = pose.y + model.centerHeight * pose.scale
        if (pose.alpha > 0.5f && renderer.project(pose.x, center, pose.z, projected)) {
            if (pickKeys.size == pickX.size) {
                pickX = pickX.copyOf(pickX.size * 2)
                pickY = pickY.copyOf(pickY.size * 2)
            }
            pickX[pickKeys.size] = projected[0]
            pickY[pickKeys.size] = projected[1]
            pickKeys += pose.key
        }
    }

    fun pick(tap: Offset, radius: Float): Any? {
        var best: Any? = null
        var bestDistance = radius * radius
        for (index in pickKeys.indices) {
            val dx = pickX[index] - tap.x
            val dy = pickY[index] - tap.y
            val distance = dx * dx + dy * dy
            if (distance < bestDistance) {
                bestDistance = distance
                best = pickKeys[index]
            }
        }
        return best
    }

    private fun smooth(pose: AnimalPose): Smoothed {
        val state = smoothed.getOrPut(pose.key) { Smoothed(pose.seed * 2.4f, pose.headDown, pose.rest, frame) }
        state.frame = frame
        if (pose.headingX != 0f || pose.headingZ != 0f) {
            var delta = atan2(pose.headingX, pose.headingZ) - state.yaw
            while (delta > PI) delta -= 2f * PI.toFloat()
            while (delta < -PI) delta += 2f * PI.toFloat()
            state.yaw += delta * 0.25f
        }
        state.headDown += (pose.headDown - state.headDown) * 0.2f
        state.rest += (pose.rest - state.rest) * 0.12f
        return state
    }

    private fun partAngle(kind: PartKind, pose: AnimalPose, state: Smoothed, time: Float): Float {
        val model = pose.model
        val swing = sin(pose.stridePhase) * 0.55f * minOf(pose.gait, 1.4f)
        val fold = state.rest * 1.25f
        return when (kind) {
            PartKind.Body -> 0f
            PartKind.Head -> {
                val idle = if (pose.gait == 0f) sin(time * 1.3f + pose.seed) * 0.04f else 0f
                state.headDown * model.headPitch + idle
            }
            PartKind.FrontLeftLeg -> swing - fold
            PartKind.BackRightLeg -> swing + fold
            PartKind.FrontRightLeg -> -swing - fold
            PartKind.BackLeftLeg -> -swing + fold
            PartKind.Tail -> model.tailRest + sin(time * 3f + pose.seed) * model.tailSwing
            PartKind.Trunk -> sin(time * 1.4f + pose.seed) * 0.1f - state.headDown * 0.45f
        }
    }
}
