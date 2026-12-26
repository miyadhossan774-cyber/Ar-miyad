package com.example.manager

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import com.example.model.TrackingQuality
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class ProjectedPoint(
    val screenX: Float,
    val screenY: Float,
    val depth: Float,
    val scale: Float,
    val isVisible: Boolean,
)

/**
 * Handles smooth virtual camera aiming (optional gyroscope sensor fusion using
 * DisplayManager landscape remapping + responsive touch-drag aiming) and
 * 3D-to-2D perspective projection for the anime multiplayer arena.
 */
class ARManager(context: Context) : SensorEventListener {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)

    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var isTrackingActive = false
    private var rawYawDeg = 0f
    private var rawPitchDeg = 0f
    private var rawRollDeg = 0f
    private var smoothedYawDeg = 0f
    private var smoothedPitchDeg = 0f
    private var sensorSamples = 0

    var useGyro: Boolean = true
    var anchorOffsetYawDeg: Float = 0f
        private set
    var anchorOffsetPitchDeg: Float = 0f
        private set
    var manualYawOffsetDeg: Float = 0f
        private set
    var manualPitchOffsetDeg: Float = 0f
        private set

    fun hasGyroscopeSensor(): Boolean = rotationSensor != null

    fun startTracking() {
        if (isTrackingActive) return
        val sensor = rotationSensor ?: return
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        isTrackingActive = true
    }

    fun stopTracking() {
        if (!isTrackingActive) return
        sensorManager?.unregisterListener(this)
        isTrackingActive = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!useGyro) return
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR &&
            event.sensor.type != Sensor.TYPE_GAME_ROTATION_VECTOR
        ) return

        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_90

        val (axisX, axisY) = when (rotation) {
            Surface.ROTATION_0 -> SensorManager.AXIS_X to SensorManager.AXIS_Z
            Surface.ROTATION_90 -> SensorManager.AXIS_Z to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Z
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Z to SensorManager.AXIS_X
            else -> SensorManager.AXIS_Z to SensorManager.AXIS_MINUS_X
        }
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
        SensorManager.getOrientation(remappedMatrix, orientationAngles)

        rawYawDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        rawPitchDeg = (-Math.toDegrees(orientationAngles[1].toDouble()).toFloat()).coerceIn(-45f, 45f)
        rawRollDeg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()

        val alpha = if (sensorSamples < 5) 1f else 0.16f
        smoothedYawDeg = lerpAngleDeg(smoothedYawDeg, rawYawDeg, alpha)
        smoothedPitchDeg = smoothedPitchDeg + (rawPitchDeg - smoothedPitchDeg) * alpha
        sensorSamples++
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun applyTouchLook(deltaYawDeg: Float, deltaPitchDeg: Float) {
        manualYawOffsetDeg = normalizeAngleDeg(manualYawOffsetDeg + deltaYawDeg)
        manualPitchOffsetDeg = (manualPitchOffsetDeg + deltaPitchDeg).coerceIn(-30f, 30f)
    }

    fun recenterView() {
        anchorOffsetYawDeg = smoothedYawDeg
        anchorOffsetPitchDeg = smoothedPitchDeg
        manualYawOffsetDeg = 0f
        manualPitchOffsetDeg = 0f
    }

    fun getRelativeYawDeg(): Float {
        val gyroPart = if (useGyro && hasGyroscopeSensor()) {
            normalizeAngleDeg(smoothedYawDeg - anchorOffsetYawDeg)
        } else 0f
        return normalizeAngleDeg(gyroPart + manualYawOffsetDeg)
    }

    fun getRelativePitchDeg(): Float {
        val gyroPart = if (useGyro && hasGyroscopeSensor()) {
            (smoothedPitchDeg - anchorOffsetPitchDeg).coerceIn(-35f, 35f)
        } else 0f
        return (gyroPart + manualPitchOffsetDeg).coerceIn(-35f, 35f)
    }

    fun getRollDeg(): Float = if (useGyro && hasGyroscopeSensor()) {
        rawRollDeg.coerceIn(-20f, 20f)
    } else 0f

    fun getTrackingQuality(): TrackingQuality = when {
        useGyro && hasGyroscopeSensor() -> TrackingQuality.LOCKED
        else -> TrackingQuality.TOUCH
    }

    companion object {
        const val CAMERA_EYE_HEIGHT = 1.55f
        const val DEFAULT_FOV_DEG = 64f

        fun normalizeAngleDeg(angle: Float): Float {
            var a = angle % 360f
            if (a > 180f) a -= 360f
            if (a < -180f) a += 360f
            return a
        }

        fun lerpAngleDeg(from: Float, to: Float, alpha: Float): Float {
            val diff = normalizeAngleDeg(to - from)
            return normalizeAngleDeg(from + diff * alpha)
        }

        fun projectWorldToScreen(
            worldX: Float,
            worldY: Float,
            worldZ: Float,
            camX: Float,
            camY: Float,
            camZ: Float,
            camYawDeg: Float,
            camPitchDeg: Float,
            viewportWidth: Float,
            viewportHeight: Float,
            fovDeg: Float = DEFAULT_FOV_DEG,
        ): ProjectedPoint {
            val dx = worldX - camX
            val dy = worldY - camY
            val dz = worldZ - camZ

            val yawRad = Math.toRadians(camYawDeg.toDouble())
            val cosY = cos(yawRad).toFloat()
            val sinY = sin(yawRad).toFloat()

            val rx = dx * cosY - dz * sinY
            val rz = dx * sinY + dz * cosY

            val pitchRad = Math.toRadians(camPitchDeg.toDouble())
            val cosP = cos(pitchRad).toFloat()
            val sinP = sin(pitchRad).toFloat()

            val ry = dy * cosP - rz * sinP
            val depth = dy * sinP + rz * cosP

            if (depth <= 0.35f) {
                return ProjectedPoint(0f, 0f, depth, 0f, false)
            }

            val focalLength = (viewportHeight * 0.5f) / tan(Math.toRadians((fovDeg * 0.5).toDouble())).toFloat()
            val sx = viewportWidth * 0.5f + (rx / depth) * focalLength
            val sy = viewportHeight * 0.5f - (ry / depth) * focalLength
            val scale = (focalLength / depth).coerceIn(1f, 400f)

            val visible = sx > -viewportWidth * 0.5f && sx < viewportWidth * 1.5f &&
                sy > -viewportHeight * 0.5f && sy < viewportHeight * 1.5f
            return ProjectedPoint(sx, sy, depth, scale, visible)
        }
    }
}
