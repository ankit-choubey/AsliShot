package com.aslishot.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class GeometryTest {
    @Test fun projectedPointResidual() {
        val source = List(18) { Point(20.0+(it%6)*15, 20.0+(it/6)*15) }
        val h = doubleArrayOf(1.0,0.0,15.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val planar = Geometry.summary(Correspondences(source, source.map { Point(it.x+15,it.y) }),h,2.0)!!
        val claim = Geometry.summary(Correspondences(source, source.map { Point(it.x+15,it.y+3) }),h,2.0)!!
        assertEquals(0.0,planar.medianResidualPx,1e-8)
        assertEquals(3.0,claim.medianResidualPx,1e-8)
        assertFalse(Tracking.spread(List(12) { Point(it.toDouble(),0.0) }))
    }
}
