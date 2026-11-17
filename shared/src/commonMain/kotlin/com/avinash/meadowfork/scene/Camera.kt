package com.avinash.meadowfork.scene

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class OrbitCamera(
    private val homeDistance: Float = DEFAULT_DISTANCE,
    private val homeTarget: Vec3 = DEFAULT_TARGET,
    private val homePitch: Float = DEFAULT_PITCH,
) {
    var yaw = DEFAULT_YAW
    var pitch = homePitch
    var distance = homeDistance
    var target = homeTarget
    private var goal: Vec3? = null
    private var goalDistance: Float? = null

    fun orbit(deltaYaw: Float, deltaPitch: Float) {
        yaw += deltaYaw
        pitch = (pitch + deltaPitch).coerceIn(MIN_PITCH, MAX_PITCH)
    }

    fun zoom(factor: Float) {
        if (factor > 0f && factor != 1f) {
            goalDistance = null
            distance = (distance / factor).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        }
    }

    fun focusOn(point: Vec3) {
        goal = point
    }

    fun zoomTowards(targetDistance: Float) {
        goalDistance = targetDistance.coerceIn(MIN_DISTANCE, MAX_DISTANCE)
    }

    fun reset() {
        yaw = DEFAULT_YAW
        pitch = homePitch
        goalDistance = homeDistance
        goal = homeTarget
    }

    fun update(seconds: Float) {
        val blend = (seconds * FOCUS_SPEED).coerceAtMost(1f)
        goal?.let { target = target + (it - target) * blend }
        goalDistance?.let { wanted ->
            distance += (wanted - distance) * blend
            if (kotlin.math.abs(wanted - distance) < 0.05f) goalDistance = null
        }
    }

    fun frame(width: Float, height: Float, insetTop: Float = 0f, insetBottom: Float = 0f): CameraFrame {
        val eye = target + Vec3(
            cos(pitch) * sin(yaw) * distance,
            sin(pitch) * distance,
            cos(pitch) * cos(yaw) * distance,
        )
        val forward = normalize(target - eye)
        val right = normalize(forward cross UP)
        val up = right cross forward
        val visibleHeight = (height - insetTop - insetBottom).coerceAtLeast(height * 0.3f)
        val focal = minOf(width * 0.8f, visibleHeight) * 0.5f / tan(FIELD_OF_VIEW * 0.5f)
        return CameraFrame(eye, right, up, forward, focal, width * 0.5f, insetTop + visibleHeight * 0.5f)
    }

    companion object {
        val UP = Vec3(0f, 1f, 0f)
        val DEFAULT_TARGET = Vec3(0f, -0.4f, 0.3f)
        const val DEFAULT_YAW = 0.6f
        const val DEFAULT_PITCH = 0.86f
        const val DEFAULT_DISTANCE = 30f
        const val MIN_PITCH = 0.32f
        const val MAX_PITCH = 1.35f
        const val MIN_DISTANCE = 9f
        const val MAX_DISTANCE = 60f
        const val FIELD_OF_VIEW = (40.0 * PI / 180.0).toFloat()
        private const val FOCUS_SPEED = 4f
    }
}

class CameraFrame(
    val eye: Vec3,
    val right: Vec3,
    val up: Vec3,
    val forward: Vec3,
    val focal: Float,
    val centerX: Float,
    val centerY: Float,
) {
    fun depth(x: Float, y: Float, z: Float) =
        (x - eye.x) * forward.x + (y - eye.y) * forward.y + (z - eye.z) * forward.z

    fun screenX(x: Float, y: Float, z: Float, depth: Float) =
        centerX + ((x - eye.x) * right.x + (y - eye.y) * right.y + (z - eye.z) * right.z) / depth * focal

    fun screenY(x: Float, y: Float, z: Float, depth: Float) =
        centerY - ((x - eye.x) * up.x + (y - eye.y) * up.y + (z - eye.z) * up.z) / depth * focal
}

fun normalize(vector: Vec3): Vec3 {
    val length = sqrt(vector dot vector)
    return if (length == 0f) vector else vector * (1f / length)
}
