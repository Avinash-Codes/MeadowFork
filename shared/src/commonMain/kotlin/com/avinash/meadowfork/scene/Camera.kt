package com.avinash.meadowfork.scene

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class OrbitCamera(
    private val homeDistance: Float = DEFAULT_DISTANCE,
    private val homeTarget: Vec3 = DEFAULT_TARGET,
    private val homePitch: Float = DEFAULT_PITCH,
    private val homeYaw: Float = DEFAULT_YAW,
    private val bounds: Float = Float.MAX_VALUE,
    val minDistance: Float = MIN_DISTANCE,
    val maxDistance: Float = MAX_DISTANCE,
) {
    var yaw = homeYaw
    var pitch = homePitch
    var distance = homeDistance
    var target = homeTarget
    private var goal: Vec3? = null
    private var goalDistance: Float? = null
    private var goalPitch: Float? = null
    private var goalYaw: Float? = null
    private var focal = 1000f

    fun orbit(deltaYaw: Float, deltaPitch: Float) {
        goalYaw = null
        goalPitch = null
        yaw += deltaYaw
        pitch = (pitch + deltaPitch).coerceIn(MIN_PITCH, MAX_PITCH)
    }

    fun zoom(factor: Float) {
        if (factor > 0f && factor != 1f) {
            goalDistance = null
            distance = (distance / factor).coerceIn(minDistance, maxDistance)
        }
    }

    fun pan(dx: Float, dy: Float) {
        goal = null
        val scale = distance / focal
        val forward = scale / sin(pitch).coerceAtLeast(0.4f)
        val rightX = cos(yaw)
        val rightZ = -sin(yaw)
        target = clamp(
            Vec3(
                target.x - rightX * dx * scale - sin(yaw) * dy * forward,
                target.y,
                target.z - rightZ * dx * scale - cos(yaw) * dy * forward,
            ),
        )
    }

    fun focusOn(point: Vec3) {
        goal = clamp(point)
    }

    fun zoomTowards(targetDistance: Float) {
        goalDistance = targetDistance.coerceIn(minDistance, maxDistance)
    }

    fun flyTo(point: Vec3, toDistance: Float, toPitch: Float) {
        goal = clamp(point)
        goalDistance = toDistance.coerceIn(minDistance, maxDistance)
        goalPitch = toPitch.coerceIn(MIN_PITCH, MAX_PITCH)
    }

    fun reset() {
        goalYaw = homeYaw
        goalPitch = homePitch
        goalDistance = homeDistance
        goal = homeTarget
    }

    fun update(seconds: Float) {
        val blend = (seconds * FOCUS_SPEED).coerceAtMost(1f)
        goal?.let { target = target + (it - target) * blend }
        goalDistance?.let { wanted ->
            distance += (wanted - distance) * blend
            if (abs(wanted - distance) < 0.05f) goalDistance = null
        }
        goalPitch?.let { wanted ->
            pitch += (wanted - pitch) * blend
            if (abs(wanted - pitch) < 0.002f) goalPitch = null
        }
        goalYaw?.let { wanted ->
            var delta = (wanted - yaw) % (2f * PI.toFloat())
            if (delta > PI) delta -= 2f * PI.toFloat()
            if (delta < -PI) delta += 2f * PI.toFloat()
            yaw += delta * blend
            if (abs(delta) < 0.002f) goalYaw = null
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
        focal = minOf(width * 0.8f, visibleHeight) * 0.5f / tan(FIELD_OF_VIEW * 0.5f)
        return CameraFrame(eye, right, up, forward, focal, width * 0.5f, insetTop + visibleHeight * 0.5f)
    }

    private fun clamp(point: Vec3): Vec3 =
        if (bounds == Float.MAX_VALUE) {
            point
        } else {
            Vec3(point.x.coerceIn(-bounds, bounds), point.y, point.z.coerceIn(-bounds, bounds))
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
