package com.movievault.app.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/** A timestamped sensor reading. Values are copied so later hardware events cannot mutate them. */
data class SensorReading(val timestampNanos: Long, val values: List<Float>)

/** Cold Flow adapters for the sensors used by the Android3 experience. */
class SensorManagerDataSource(context: Context) {
    private val sensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun accelerometerReadings(): Flow<SensorReading> = observe(Sensor.TYPE_ACCELEROMETER)

    fun rotationVectorReadings(): Flow<SensorReading> = observe(Sensor.TYPE_ROTATION_VECTOR)

    private fun observe(sensorType: Int): Flow<SensorReading> {
        val sensor = sensorManager.getDefaultSensor(sensorType) ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type == sensorType) {
                        trySend(SensorReading(event.timestamp, event.values.toList()))
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (!sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)) {
                close(IllegalStateException("Unable to register sensor listener"))
            }
            awaitClose { sensorManager.unregisterListener(listener, sensor) }
        }
    }
}
