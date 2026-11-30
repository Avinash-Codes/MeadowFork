package com.avinash.meadowfork.scene

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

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
    val headDown: Float,
    val rest: Float = 0f,
    val crouch: Float = 0f,
    val alert: Float = 0f,
    val fallen: Float = 0f,
    val scale: Float = 1f,
    val alpha: Float = 1f,
    val alive: Boolean = true,
) {
    fun at(x: Float, y: Float, z: Float): AnimalPose = AnimalPose(
        key, model, seed, x, y, z, headingX, headingZ, gait, headDown, rest, crouch, alert, fallen, scale, alpha, alive,
    )
}

class AnimalPainter {
    internal class Motion(
        var yaw: Float,
        var headDown: Float,
        var rest: Float,
        var restGoal: Float,
        var restAt: Float,
        var crouch: Float,
        var alert: Float,
        var gait: Float,
        var x: Float,
        var z: Float,
        var phase: Float,
        var time: Float,
        var frame: Int,
    )

    private val motions = HashMap<Any, Motion>()
    private val placement = Matrix34()
    private val body = Matrix34()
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
        if (frame % 600 == 0) motions.entries.removeAll { frame - it.value.frame > 300 }
    }

    fun draw(
        renderer: SceneRenderer,
        pose: AnimalPose,
        time: Float,
        selected: Boolean,
        camera: OrbitCamera?,
        animateIdle: Boolean = true,
    ) {
        val model = pose.model
        val state = motionOf(pose, time)
        val roll = pose.fallen * PI.toFloat() / 2f * if (pose.seed % 2 == 0) 1f else -1f
        val gait = state.gait
        val phase = state.phase
        val idleMotion = animateIdle && pose.alive
        val heavy = model.legHeight > 0.45f
        val bob = when {
            gait > 0.05f && model.hop > 0f -> abs(sin(phase * 0.5f)) * 0.1f * model.hop * minOf(gait, 1.5f)
            gait > 1.2f -> abs(sin(phase)) * 0.06f * model.legHeight * gait
            else -> abs(sin(phase)) * 0.05f * model.legHeight * gait
        }
        val standing = model.rest == RestStyle.Stand || (model.rest == RestStyle.Lie && pose.seed % 4 == 0)
        val lie = if (standing) 0f else state.rest
        val doze = if (standing) state.rest else 0f
        val lowered = model.legHeight * (0.9f * lie + 0.28f * state.crouch) * pose.scale
        if (pose.alpha > 0.6f && pose.fallen < 0.5f) {
            placement.setPlacement(pose.x, pose.y, pose.z, state.yaw, 0f, model.shadowRadius * pose.scale)
            renderer.submitMesh(AnimalModels.shadow, placement, renderer.shadows, lit = false)
        }
        if (selected) {
            placement.setPlacement(pose.x, pose.y + 0.01f, pose.z, 0f, 0f, model.shadowRadius * 1.6f * pose.scale)
            renderer.submitMesh(AnimalModels.selectionRing, placement, renderer.shadows, lit = false)
            camera?.focusOn(Vec3(pose.x, pose.y, pose.z))
        }
        val sway = if (heavy && gait > 0.05f) sin(phase) * 0.05f else 0f
        placement.setPlacement(pose.x, pose.y + bob * pose.scale - lowered, pose.z, state.yaw, roll + sway, pose.scale)
        val rock = if (gait > 1.2f && model.hop == 0f) sin(phase + 0.8f) * 0.07f * (gait - 1f) else 0f
        val graze = state.headDown.coerceAtLeast(0f) * (1f - lie) * (1f - minOf(gait, 1f))
        val pitch = rock - state.crouch * 0.06f + graze * 0.08f
        if (pitch != 0f) {
            local.setPitchAbout(model.centerHeight, 0f, pitch)
            body.setProduct(placement, local)
        } else {
            placement.m.copyInto(body.m)
        }
        for (part in model.parts) {
            if (part.kind == PartKind.Body) {
                val breath = if (idleMotion && gait < 0.05f) 1f + sin(time * 2.1f + pose.seed) * 0.014f else 1f
                local.setStretchAbout(model.legHeight, breath)
                combined.setProduct(body, local)
                renderer.submitMesh(part.mesh, combined, renderer.objects, alpha = pose.alpha)
                continue
            }
            val angle = partAngle(part.kind, model, state, time, pose.seed, idleMotion, lie, doze)
            if (angle == 0f) {
                renderer.submitMesh(part.mesh, body, renderer.objects, alpha = pose.alpha)
            } else {
                local.setPitchAbout(part.pivotY, part.pivotZ, angle)
                combined.setProduct(body, local)
                renderer.submitMesh(part.mesh, combined, renderer.objects, alpha = pose.alpha)
            }
        }
        val center = pose.y + model.centerHeight * pose.scale
        if (pose.alive && pose.alpha > 0.5f && renderer.project(pose.x, center, pose.z, projected)) {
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

    internal fun motionOf(pose: AnimalPose, time: Float): Motion {
        val state = motions.getOrPut(pose.key) {
            Motion(
                yaw = if (pose.headingX == 0f && pose.headingZ == 0f) {
                    pose.seed * 2.4f
                } else {
                    atan2(pose.headingX, pose.headingZ)
                },
                headDown = pose.headDown,
                rest = pose.rest,
                restGoal = pose.rest,
                restAt = time,
                crouch = pose.crouch,
                alert = pose.alert,
                gait = 0f,
                x = pose.x,
                z = pose.z,
                phase = pose.seed * 1.7f,
                time = time,
                frame = frame,
            )
        }
        val dt = (time - state.time).coerceIn(0f, 0.1f)
        state.time = time
        state.frame = frame
        val dx = pose.x - state.x
        val dz = pose.z - state.z
        state.x = pose.x
        state.z = pose.z
        if (!pose.alive) {
            state.gait = 0f
            return state
        }
        val moved = sqrt(dx * dx + dz * dz) / pose.scale
        val walking = moved > 0.00001f && pose.gait > 0f
        if (walking) {
            val stride = pose.model.legHeight * 3.4f
            val cadence = if (pose.model.hop > 0f) 4.5f else 3.2f
            state.phase += minOf(moved / stride, dt * cadence) * 2f * PI.toFloat()
        }
        if (pose.headingX != 0f || pose.headingZ != 0f) {
            var delta = atan2(pose.headingX, pose.headingZ) - state.yaw
            while (delta > PI) delta -= 2f * PI.toFloat()
            while (delta < -PI) delta += 2f * PI.toFloat()
            val step = delta * minOf(1f, dt * 7f)
            state.yaw += step.coerceIn(-dt * TURN_RATE, dt * TURN_RATE)
        }
        val blend = minOf(1f, dt * 6f)
        state.headDown += (pose.headDown - state.headDown) * blend
        if (pose.rest != state.restGoal) {
            state.restAt = if (pose.rest > state.rest) time + (pose.seed and 0x7FFFFFFF) % 7 * 0.35f else time
            state.restGoal = pose.rest
        }
        if (time >= state.restAt) state.rest += (state.restGoal - state.rest) * minOf(1f, dt * 2.5f)
        state.crouch += (pose.crouch - state.crouch) * blend
        state.alert += (pose.alert - state.alert) * blend
        val targetGait = if (walking) pose.gait else 0f
        state.gait += (targetGait - state.gait) * minOf(1f, dt * 8f)
        if (abs(state.gait - targetGait) < 0.001f) state.gait = targetGait
        return state
    }

    private fun partAngle(
        kind: PartKind,
        model: AnimalModel,
        state: Motion,
        time: Float,
        seed: Int,
        idleMotion: Boolean,
        lie: Float,
        doze: Float,
    ): Float {
        val gait = state.gait
        val phase = state.phase
        val reach = when {
            model.legHeight > 0.45f -> 0.32f
            state.crouch > 0.5f -> 0.3f
            else -> 0.55f
        }
        val walk = sin(phase) * reach * minOf(gait, 1f)
        val run = (gait - 1f).coerceIn(0f, 1f)
        val ahead = sin(phase) * 0.85f
        val behind = sin(phase + 2.2f) * 0.85f
        fun leg(diagonal: Float, paired: Float) = diagonal * (1f - run) + paired * run
        val tuck = lie * 1.45f
        val front = if (model.rest == RestStyle.Sphinx) -tuck else tuck
        val bounding = model.hop > 0f
        return when (kind) {
            PartKind.Body -> 0f
            PartKind.Head -> {
                val idle = when {
                    !idleMotion -> 0f
                    gait < 0.05f -> sin(time * 1.3f + seed) * 0.05f
                    else -> sin(phase * 2f) * 0.03f * gait
                }
                state.headDown * model.headPitch + idle - state.alert * 0.15f + doze * 0.5f + lie * 0.12f
            }
            PartKind.FrontLeftLeg -> (if (bounding) ahead * minOf(gait, 1f) else leg(walk, ahead)) + front
            PartKind.FrontRightLeg -> (if (bounding) ahead * minOf(gait, 1f) else leg(-walk, ahead * 0.9f)) + front
            PartKind.BackLeftLeg -> (if (bounding) behind * minOf(gait, 1f) else leg(-walk, behind)) - tuck
            PartKind.BackRightLeg -> (if (bounding) behind * minOf(gait, 1f) else leg(walk, behind * 0.9f)) - tuck +
                doze * 0.22f
            PartKind.Tail -> {
                val speed = 3f + gait * 3f
                val swish = model.tailSwing * (1f + gait * 0.5f - doze * 0.6f)
                val sway = if (idleMotion) sin(time * speed + seed) * swish else 0f
                model.tailRest - state.alert * 0.9f + lie * 0.35f + sway
            }
            PartKind.Trunk -> -state.headDown * 0.45f + doze * 0.15f +
                if (idleMotion) sin(time * 1.4f + seed) * 0.1f + sin(phase) * 0.08f * gait else 0f
        }
    }

    private companion object {
        const val TURN_RATE = 5f
    }
}
