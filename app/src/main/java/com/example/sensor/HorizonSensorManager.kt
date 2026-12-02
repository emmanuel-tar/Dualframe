package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2

@Singleton
class HorizonSensorManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val displayManager: DisplayManager? by lazy {
        context.getSystemService(DisplayManager::class.java)
    }

    fun rollAnglesDegrees(): Flow<Float> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || gravitySensor == null) {
            trySend(0f)
            awaitClose { }
            return@callbackFlow
        }

        var smoothedRoll = 0f
        val alpha = 0.16f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ax = event.values[0]
                val ay = event.values[1]
                val rotation = getDisplayRotation()

                val rawAngleRad = when (rotation) {
                    Surface.ROTATION_90 -> atan2(-ay.toDouble(), ax.toDouble())
                    Surface.ROTATION_270 -> atan2(ay.toDouble(), -ax.toDouble())
                    Surface.ROTATION_180 -> atan2(ax.toDouble(), -ay.toDouble())
                    else -> atan2(-ax.toDouble(), ay.toDouble())
                }
                var deg = Math.toDegrees(rawAngleRad).toFloat()
                if (deg > 90f) deg -= 180f
                if (deg < -90f) deg += 180f

                smoothedRoll = smoothedRoll + alpha * (deg - smoothedRoll)
                trySend(smoothedRoll)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }.distinctUntilChanged { old, new -> kotlin.math.abs(old - new) < 0.25f }

    private fun getDisplayRotation(): Int {
        return runCatching {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        }.getOrDefault(Surface.ROTATION_0)
    }
}
