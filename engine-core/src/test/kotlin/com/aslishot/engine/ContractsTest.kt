package com.aslishot.engine

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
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
}
