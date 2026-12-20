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
    @Test fun displacementBeforeMeasurementWindowIsExcluded() {
        val size=Size(64,64)
        val original=GrayImage(size,ByteArray(size.pixels))
        val shifted=GrayImage(size,ByteArray(size.pixels){1})
        val points=List(16) { Point(10.0+(it%4)*5,10.0+(it/4)*5) }
        val cv=object:CvPrimitives {
            override fun corners(image:GrayImage,mask:GrayImage,maximum:Int)=points
            override fun track(from:GrayImage,to:GrayImage,points:List<Point>,maxBackwardError:Double)=points.map { p->Track(p,Point(p.x+if(from[0]==0 && to[0]==1)15 else 0,p.y),true,0.0) }
            override fun homography(from:List<Point>,to:List<Point>,thresholdPx:Double):Homography?=null
            override fun warpToAnchor(image:GrayImage,anchorToImage:DoubleArray,target:Size):RegisteredFrame?=null
        }
        val chain=Tracking.chain(cv,listOf(original,shifted,shifted),points,1.5,measurementStart=1)
        assertEquals("INSUFFICIENT_LATERAL_MOTION",Motion.direction(chain.matches,"LEFT",0.0,12.0,5.0).reason)
        assertEquals(1.0,chain.retention.min())
    }
}
