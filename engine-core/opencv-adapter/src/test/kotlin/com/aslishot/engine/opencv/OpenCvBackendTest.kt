package com.aslishot.engine.opencv

import com.aslishot.engine.*
import nu.pattern.OpenCV
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenCvBackendTest {
    @Test fun knownTranslationAndWarp() {
        OpenCV.loadLocally()
        val backend=OpenCvBackend(); val size=Size(128,128); val random=Random(42)
        val bytes=ByteArray(size.pixels){random.nextInt(40,180).toByte()}
        val first=GrayImage(size,bytes); val moved=GrayImage(size,ByteArray(size.pixels){if(it%128>=15)bytes[it-15]else 0})
        val mask=GrayImage(size,ByteArray(size.pixels){255.toByte()})
        val tracks=backend.track(first,moved,backend.corners(first,mask,400),1.5).filter { it.valid }
        assertTrue(tracks.size>20)
        val dx=tracks.map { it.end.x-it.start.x }.sorted(); assertEquals(15.0,dx[dx.size/2],.2)
        val h=backend.homography(tracks.map { it.start },tracks.map { it.end },2.0)!!
        assertTrue(h.inliers.count { it }.toDouble()/h.inliers.size>.8)
        val exact=backend.warpToAnchor(moved,doubleArrayOf(1.0,0.0,15.0,0.0,1.0,0.0,0.0,0.0,1.0),size)!!
        assertEquals(first[32*128+32],exact.image[32*128+32])
        assertEquals(0,exact.validMask[32*128+127])
    }
}
