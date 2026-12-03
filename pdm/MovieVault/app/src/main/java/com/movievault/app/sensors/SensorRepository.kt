package com.movievault.app.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.math.sqrt

/** Converts accelerometer vector changes into rate-limited shake events, collected only while the screen is active. */
class SensorRepository(
    context: Context,
    private val shakeThreshold: Float = DEFAULT_SHAKE_THRESHOLD,
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
) {
    private val sensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    init {
        require(shakeThreshold > 0f) { "Shake threshold must be greater than zero." }
        require(cooldownMillis >= 0L) { "Shake cooldown cannot be negative." }
    }

    val hasAccelerometer: Boolean get() = accelerometer != null

    /** Emits once when the change in the three-axis acceleration vector crosses the configured threshold. */
    fun observeShakes(): Flow<Unit> {
        val sensor = accelerometer ?: return emptyFlow()
        return callbackFlow {
            var previousX: Float? = null
            var previousY: Float? = null
            var previousZ: Float? = null
            var lastShakeAt = Long.MIN_VALUE
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type != Sensor.TYPE_ACCELEROMETER || event.values.size < 3) return
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val oldX = previousX
                    val oldY = previousY
                    val oldZ = previousZ
                    previousX = x
                    previousY = y
                    previousZ = z
                    if (oldX == null || oldY == null || oldZ == null) return

                    // Comparing vectors catches directional jolts even when total acceleration stays similar.
                    val delta = sqrt((x - oldX) * (x - oldX) + (y - oldY) * (y - oldY) + (z - oldZ) * (z - oldZ))

                    val now = SystemClock.elapsedRealtime()
                    if (delta >= shakeThreshold &&
                        (lastShakeAt == Long.MIN_VALUE || now - lastShakeAt >= cooldownMillis)
                    ) {
                        lastShakeAt = now
                        trySend(Unit)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (!sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)) {
                close()
            }
            awaitClose { sensorManager.unregisterListener(listener, sensor) }
        }
    }

    companion object {
        const val DEFAULT_SHAKE_THRESHOLD = 8f
        const val DEFAULT_COOLDOWN_MILLIS = 1_200L
    }
}
