package com.stenosi.thirsttracker.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.stenosi.thirsttracker.water.SensorInput

/**
 * Legge gravità, accelerazione lineare e giroscopio. Se i sensori "virtuali" mancano,
 * li ricava dall'accelerometro con un filtro passa basso.
 */
class TiltProvider(context: Context) : SensorEventListener {
    val input = SensorInput()

    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravity = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val linear = manager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val gyroscope = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val filtered = floatArrayOf(0f, 9.81f, 0f)

    /** A false i sensori non si accendono (e quelli accesi si spengono con [stop]). */
    var enabled = true

    fun start() {
        if (!enabled) return
        val needsRaw = gravity == null || linear == null
        listOfNotNull(gravity, linear, gyroscope, accelerometer.takeIf { needsRaw }).forEach {
            manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() = manager.unregisterListener(this)

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY -> input.gravity = floatArrayOf(v[0], v[1], v[2])
            Sensor.TYPE_LINEAR_ACCELERATION -> input.linear = floatArrayOf(v[0], v[1], v[2])
            Sensor.TYPE_GYROSCOPE -> input.spin = v[2]
            Sensor.TYPE_ACCELEROMETER -> {
                for (i in 0..2) filtered[i] += (v[i] - filtered[i]) * 0.15f
                if (gravity == null) input.gravity = filtered.copyOf()
                if (linear == null) {
                    input.linear = floatArrayOf(v[0] - filtered[0], v[1] - filtered[1], v[2] - filtered[2])
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
