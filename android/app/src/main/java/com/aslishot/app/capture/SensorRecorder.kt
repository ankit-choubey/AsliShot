package com.aslishot.app.capture

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import com.aslishot.engine.SensorSample

/** Records gyroscope (rad/s), linear acceleration and gravity (m/s²) at ~100 Hz with their own timestamps. */
class SensorRecorder(context: Context) {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var thread: HandlerThread? = null
    private val gyro = ArrayList<SensorSample>()
    private val accel = ArrayList<SensorSample>()
    private val gravity = ArrayList<SensorSample>()
    private val lock = Any()

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val (list, name) = when (event.sensor.type) {
                Sensor.TYPE_GYROSCOPE -> gyro to "GYROSCOPE"
                Sensor.TYPE_LINEAR_ACCELERATION -> accel to "LINEAR_ACCELERATION"
                Sensor.TYPE_GRAVITY -> gravity to "GRAVITY"
                else -> return
            }
            val x = event.values[0].toDouble(); val y = event.values[1].toDouble(); val z = event.values[2].toDouble()
            if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
            synchronized(lock) {
                // The Python loader requires strictly increasing timestamps and a row limit of 20,000.
                if (list.size >= 20_000 || (list.isNotEmpty() && event.timestamp <= list.last().timestampNs)) return
                list.add(SensorSample(event.timestamp, x, y, z, event.accuracy.coerceIn(-1, 3), name))
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    fun start() {
        stop()
        synchronized(lock) { gyro.clear(); accel.clear(); gravity.clear() }
        val handlerThread = HandlerThread("aslishot-sensors").apply { start() }
        thread = handlerThread
        val handler = Handler(handlerThread.looper)
        manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let { manager.registerListener(listener, it, 10_000, handler) }
        manager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)?.let { manager.registerListener(listener, it, 10_000, handler) }
        manager.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { manager.registerListener(listener, it, 10_000, handler) }
    }

    fun stop() {
        manager.unregisterListener(listener)
        thread?.quitSafely()
        thread = null
    }

    fun snapshot(): Pair<List<SensorSample>, List<SensorSample>> = synchronized(lock) { gyro.toList() to accel.toList() }

    fun gravitySnapshot(): List<SensorSample> = synchronized(lock) { gravity.toList() }
}
