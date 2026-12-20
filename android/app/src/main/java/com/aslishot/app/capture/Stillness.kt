package com.aslishot.app.capture

import com.aslishot.engine.SensorSample
import kotlin.math.sqrt

/** How far the phone has turned, from the gyroscope. Back-and-forth shake cancels; drift adds up. */
object Stillness {
    const val STILL_WINDOW_NS = 500_000_000L
    const val STILL_LIMIT_DEG = 1.0

    fun netTurnDegrees(gyro: List<SensorSample>, fromNs: Long, toNs: Long? = null): Double? {
        val end = toNs ?: gyro.lastOrNull()?.timestampNs ?: return null
        var x = 0.0
        var y = 0.0
        var z = 0.0
        var covered = false
        for (i in 0 until gyro.size - 1) {
            val a = gyro[i]
            val b = gyro[i + 1]
            val dt = (minOf(end, b.timestampNs) - maxOf(fromNs, a.timestampNs)) / 1e9
            if (dt <= 0) continue
            covered = true
            x += (a.x + b.x) / 2 * dt
            y += (a.y + b.y) / 2 * dt
            z += (a.z + b.z) / 2 * dt
        }
        return if (covered) Math.toDegrees(sqrt(x * x + y * y + z * z)) else null
    }

    fun isStill(gyro: List<SensorSample>, nowNs: Long): Boolean {
        val from = nowNs - STILL_WINDOW_NS
        if (gyro.isEmpty() || gyro.first().timestampNs > from) return false
        val turned = netTurnDegrees(gyro, from, nowNs) ?: return false
        return turned < STILL_LIMIT_DEG
    }
}

/** The engine needs enough trackable points; say so while the user can still retake. */
object DetailCheck {
    fun warning(what: String, found: Int, spread: Boolean, needed: Int): String? {
        if (found >= needed && spread) return null
        val problem = if (found < needed) "Only $found of $needed trackable points on the $what."
        else "The trackable points on the $what are bunched together."
        return "$problem Tap Capture again and move closer, or use something with print on it."
    }
}
