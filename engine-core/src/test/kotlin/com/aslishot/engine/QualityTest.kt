package com.aslishot.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QualityTest {
    @Test fun knownCheckerboard() {
        val size = Size(8, 8)
        val image = GrayImage(size, ByteArray(64) { (100 + ((it / 8 + it % 8) % 2) * 40).toByte() })
        val mask = GrayImage(size, ByteArray(64) { 255.toByte() })
        val metrics = Quality.measure(image, mask)
        assertEquals(25600.0, metrics.laplacianVariance)
        assertEquals(1.0, metrics.validFraction)
        assertNull(Quality.measure(mask, mask).laplacianVariance)
        assertNull(Quality.measure(image, GrayImage(size, ByteArray(64))).laplacianVariance)
    }
}
