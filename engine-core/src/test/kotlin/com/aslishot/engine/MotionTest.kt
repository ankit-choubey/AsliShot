package com.aslishot.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class MotionTest {
    @Test fun rotationAndDirection() {
        val sensors=List(11) { SensorSample(it*100_000_000L,0.0,0.0,.1,3,"GYROSCOPE") }
        val rotation=Motion.rotationDegrees(sensors,0,1_000_000_000)!!
        assertEquals(5.72957795,rotation,1e-6)
        val src=List(12) { Point(it.toDouble(),0.0) }
        val moved=Correspondences(src,src.map { Point(it.x+15,it.y) })
        assertEquals("ROTATION_EXCESSIVE",Motion.direction(moved,"LEFT",rotation,12.0,5.0).reason)
        assertEquals("MATCHES",Motion.direction(moved,"LEFT",0.0,12.0,5.0).state)
        assertEquals("MISMATCH",Motion.direction(moved,"RIGHT",0.0,12.0,5.0).state)
        assertEquals("UNKNOWN_TIMEBASE",Motion.timing(listOf(0,1,2,3),doubleArrayOf(1.0,2.0,3.0),emptyList(),"UNKNOWN").reason)
    }
}
