package com.aslishot.app

import com.aslishot.app.upload.DetectorMath
import com.aslishot.app.upload.ExifFacts
import com.aslishot.app.upload.PhotoInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectorTest {
    @Test fun shorterSideBecomesTheModelSize() {
        assertEquals(341 to 256, DetectorMath.scaledSize(1024, 768))
        assertEquals(256 to 341, DetectorMath.scaledSize(768, 1024))
        assertEquals(256 to 256, DetectorMath.scaledSize(100, 100))
    }

    @Test fun pixelsBecomeChannelPlanesBetweenZeroAndOne() {
        val pixels = intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFFFFFF.toInt())
        assertEquals(listOf(1f, 0f, 0f, 1f, 0f, 1f, 0f, 1f, 0f, 0f, 1f, 1f), DetectorMath.planes(pixels).toList())
    }

    @Test fun firstLogitIsTheAiClass() {
        assertEquals(0.8808f, DetectorMath.aiScore(floatArrayOf(2f, 0f)), 0.001f)
        assertEquals(0.1192f, DetectorMath.aiScore(floatArrayOf(0f, 2f)), 0.001f)
    }

    private val plain = PhotoInspector.inspect("plain".toByteArray(), ExifFacts(), 1L, emptyList())

    @Test fun highScoreAsksForAPersonAndLowScoreClaimsNothing() {
        val high = plain.copy(aiScore = 0.93f)
        assertEquals("Suspicious: the AI detector leans towards AI-made", PhotoInspector.headline(high))
        assertTrue(PhotoInspector.details(high).any { "0.93" in it && "person should check" in it })
        val low = plain.copy(aiScore = 0.2f)
        assertEquals("No AI marker found", PhotoInspector.headline(low))
        assertTrue(PhotoInspector.details(low).any { "misses many" in it })
    }

    @Test fun markerInTheFileOutranksTheDetector() {
        val marked = PhotoInspector.inspect("Made with Google AI".toByteArray(), ExifFacts(), 1L, emptyList()).copy(aiScore = 0.01f)
        assertEquals("Flagged: this file is marked as AI-generated", PhotoInspector.headline(marked))
    }
}
