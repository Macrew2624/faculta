package com.movievault.app.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/** Tilt angles in degrees, bounded for use in small visual effects. */
data class DeviceOrientation(val pitchDegrees: Float = 0f, val rollDegrees: Float = 0f)

/** Lifecycle-controlled Rotation Vector sensor adapter with light filtering for UI use. */
class OrientationRepository(context: Context) {
    private val sensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val _orientation = MutableStateFlow(DeviceOrientation())
    val orientation: StateFlow<DeviceOrientation> = _orientation.asStateFlow()

    val hasRotationVectorSensor: Boolean get() = rotationVector != null
    private var isMonitoring = false
    private var filteredPitch = 0f
    private var filteredRoll = 0f

    private val listener = object : SensorEventListener {
        private val rotationMatrix = FloatArray(9)
        private val angles = FloatArray(3)

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR || event.values.size < 3) return
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, angles)

            // A small low-pass filter and half-degree quantization keep the parallax calm and reduce UI updates.
            filteredPitch += (angles[1].toDegrees().coerceIn(-MAX_TILT_DEGREES, MAX_TILT_DEGREES) - filteredPitch) * FILTER_ALPHA
            filteredRoll += (angles[2].toDegrees().coerceIn(-MAX_TILT_DEGREES, MAX_TILT_DEGREES) - filteredRoll) * FILTER_ALPHA
            val next = DeviceOrientation(filteredPitch.quantizedHalfDegree(), filteredRoll.quantizedHalfDegree())
            if (next != _orientation.value) _orientation.value = next
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /** Starts sensor updates once; returns false when the device has no rotation-vector sensor. */
    fun startMonitoring(): Boolean {
        val sensor = rotationVector ?: return false
        if (isMonitoring) return true
        filteredPitch = 0f
        filteredRoll = 0f
        isMonitoring = sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        return isMonitoring
    }

    fun stopMonitoring() {
        if (isMonitoring) rotationVector?.let { sensorManager.unregisterListener(listener, it) }
        isMonitoring = false
        filteredPitch = 0f
        filteredRoll = 0f
        _orientation.value = DeviceOrientation()
    }

    private fun Float.toDegrees(): Float = Math.toDegrees(toDouble()).toFloat()
    private fun Float.quantizedHalfDegree(): Float = (this * 2f).roundToInt() / 2f

    private companion object {
        const val FILTER_ALPHA = 0.22f
        const val MAX_TILT_DEGREES = 35f
    }
}
