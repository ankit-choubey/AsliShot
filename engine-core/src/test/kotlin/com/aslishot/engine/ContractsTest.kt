package com.aslishot.engine

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlinx.serialization.decodeFromString

class ContractsTest {
    @Test fun sharedFixture() {
        val session = Wire.json.decodeFromString<CaptureSession>(File("../fixtures/partial-session.json").readText())
        val config = Wire.json.decodeFromString<Thresholds>(File("../config/thresholds.v4.dev.json").readText())
        val observation = Wire.json.decodeFromString<Observation>(File("../fixtures/observation.json").readText())
        val receipt = Wire.json.decodeFromString<Receipt>(File("../fixtures/receipt.json").readText())
        assertEquals(Outcome.INCONCLUSIVE,receipt.outcome)
        assertEquals(Source.REPLAY_LAB, session.source)
        assertEquals(session.sessionId, observation.sessionId)
        assertNull(config.calibrationRunId)
        assertEquals(1, config.maxExtraCaptures)
        val frames = object : FrameSource {
            override fun readGray(relativePath: String): GrayImage = error("no frames")
            override fun readMask(relativePath: String): GrayImage = error("no masks")
        }
        assertEquals(Outcome.INCONCLUSIVE, Engine().analyze(session, frames, config).outcome)
    }
    @Test fun exactTimeAndPath() {
        assertEquals(Long.MAX_VALUE, Wire.timestamp("9223372036854775807"))
        assertFails { Wire.timestamp("9223372036854775808") }
        assertFails { Wire.safePath("../secret") }
    }
    @Test fun inputFingerprintAndSafeRetryReceipt() {
        val raw=File("../fixtures/partial-session.json").readBytes()
        val session=Wire.json.decodeFromString<CaptureSession>(raw.toString(Charsets.UTF_8))
        val config=Wire.json.decodeFromString<Thresholds>(File("../config/thresholds.v4.dev.json").readText())
        assertEquals("cb9b633390e1f785fe3b673794124370a7e3da2abf86bf5d59028ef4c845e52a",EvidenceDigests.sessionSha256(session){raw.inputStream()})
        assertTrue(EvidenceDigests.verifyAsset(raw.inputStream(),raw.size.toLong(),EvidenceDigests.sha256(raw)))
        assertFalse(EvidenceDigests.verifyAsset(raw.inputStream(),raw.size.toLong(),"0".repeat(64)))
        val retry=session.copy(sessionId="7f881aef-5178-4b85-b959-aa65dcc824a2",attempt=1)
        val source=object:FrameSource {
            override fun readGray(relativePath:String):GrayImage=error("no frames")
            override fun readMask(relativePath:String):GrayImage=error("no masks")
        }
        val first=Engine().analyze(session,source,config)
        val second=Engine().analyze(retry,source,config)
        val receipt=ReceiptBuilder.build("receipt-test",listOf(session,retry),listOf(first,second),"0".repeat(64),null)
        assertEquals(2,receipt.sessionIds.size)
        assertEquals(2,receipt.observations.map { it.id }.distinct().size)
        assertEquals(Outcome.INCONCLUSIVE,receipt.outcome)
        assertFails { Wire.validateSession(session.copy(gyroPath="session.json")) }
        assertFails { config.copy(trackRetentionMin=2.0) }
    }
}
