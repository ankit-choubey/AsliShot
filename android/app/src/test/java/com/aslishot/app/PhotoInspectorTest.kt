package com.aslishot.app

import com.aslishot.app.upload.AiMarker
import com.aslishot.app.upload.CheckedPhoto
import com.aslishot.app.upload.ExifFacts
import com.aslishot.app.upload.PhotoInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class PhotoInspectorTest {
    private fun inspect(text: String, exif: ExifFacts = ExifFacts(), history: List<CheckedPhoto> = emptyList(), hash: Long = 0x1234L) =
        PhotoInspector.inspect(text.toByteArray(Charsets.ISO_8859_1), exif, hash, history)

    private val iptc = "http://cv.iptc.org/newscodes/digitalsourcetype/"

    private fun png(keyword: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        val data = "$keyword\u0000some value".toByteArray(Charsets.ISO_8859_1)
        out.write(byteArrayOf(0, 0, 0, data.size.toByte()))
        out.write("tEXt".toByteArray())
        out.write(data)
        out.write(byteArrayOf(0, 0, 0, 0))
        return out.toByteArray()
    }

    @Test fun generatedAndEditedMarkersAreDistinguished() {
        assertEquals(AiMarker.GENERATED, inspect("xx ${iptc}trainedAlgorithmicMedia yy").marker)
        assertEquals(AiMarker.GENERATED, inspect("Made with Google AI").marker)
        assertEquals(AiMarker.EDITED, inspect("${iptc}compositeWithTrainedAlgorithmicMedia").marker)
        assertEquals(AiMarker.EDITED, inspect("${iptc}compositeSynthetic").marker)
    }

    @Test fun cameraAndScreenMarkersAreNotAi() {
        for (kind in listOf("digitalCapture", "computationalCapture", "compositeCapture", "screenCapture")) {
            assertEquals(kind, AiMarker.NONE, inspect("c2pa $iptc$kind").marker)
        }
    }

    @Test fun pngGeneratorSettingsAreFound() {
        assertEquals(AiMarker.GENERATED, PhotoInspector.inspect(png("parameters"), ExifFacts(), 0, emptyList()).marker)
        assertEquals(AiMarker.GENERATED, PhotoInspector.inspect(png("workflow"), ExifFacts(), 0, emptyList()).marker)
        assertEquals(AiMarker.NONE, PhotoInspector.inspect(png("Comment"), ExifFacts(), 0, emptyList()).marker)
    }

    @Test fun exifNamingAnAiToolIsFound() {
        assertEquals(AiMarker.GENERATED, inspect("x", ExifFacts(software = "Midjourney v7")).marker)
        assertEquals(AiMarker.GENERATED, inspect("x", ExifFacts(userComment = "made in Stable Diffusion")).marker)
        assertEquals(AiMarker.NONE, inspect("x", ExifFacts(software = "CPH2629_16.0")).marker)
    }

    @Test fun sameOrNearlySameFileIsReportedAsSeenBefore() {
        val first = inspect("photo one", hash = 0x00FFL)
        val history = listOf(CheckedPhoto(first.sha256, 0x00FFL, "a.jpg", 1L))
        assertTrue(inspect("photo one", history = history, hash = 0x00FFL).identical)
        val similar = inspect("photo one resaved", history = history, hash = 0x00FEL)
        assertEquals("a.jpg", similar.earlier!!.name)
        assertTrue(!similar.identical)
        assertNull(inspect("other", history = history, hash = -1L).earlier)
    }

    @Test fun differenceHashComparesNeighbours() {
        val rising = IntArray(72) { it % 9 }
        val falling = IntArray(72) { 8 - it % 9 }
        assertEquals(0L, PhotoInspector.dHash(rising))
        assertEquals(-1L, PhotoInspector.dHash(falling))
    }

    @Test fun reportSaysWhatWasFoundAndWhatItCannotProve() {
        val flagged = PhotoInspector.report(inspect("${iptc}trainedAlgorithmicMedia"), "cup.png", "2026-12-20 13:00")
        assertTrue(flagged.contains("Flagged: this file is marked as AI-generated"))
        assertTrue(flagged.contains("The person uploaded"))
        assertTrue(flagged.contains("cup.png"))
        val clean = PhotoInspector.report(inspect("plain"), "IMG_1.jpg", "2026-12-20 13:00")
        assertTrue(clean.contains("No AI marker found"))
        assertTrue(clean.contains("does not prove"))
        assertTrue(clean.contains("No camera details"))
        val camera = PhotoInspector.report(inspect("plain", ExifFacts(make = "OPPO", model = "CPH2629", dateTime = "2026:12:20 10:00:00")), "IMG_2.jpg", "now")
        assertTrue(camera.contains("OPPO CPH2629, taken 2026:12:20 10:00:00"))
    }
}
