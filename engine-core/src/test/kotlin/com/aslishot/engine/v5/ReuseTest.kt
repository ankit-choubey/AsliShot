package com.aslishot.engine.v5

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReuseTest {
    @Test
    fun scopesAndRanksCandidates() {
        val exact = "a".repeat(64)
        val history = listOf(
            HistoricalImage("other", "private", exact, 0),
            HistoricalImage("our", "near", "b".repeat(64), 1),
            HistoricalImage("our", "exact", exact, -1),
            HistoricalImage("our", "exact", "c".repeat(64), 0),
            HistoricalImage("our", "far", "c".repeat(64), 3),
        )
        assertEquals(listOf(ReuseCandidate("exact", true, 64), ReuseCandidate("near", false, 1)),
            Reuse.candidates("our", exact, 0, history, 1))
        assertEquals(1, Reuse.candidates("our", exact, 0, history, 1, limit = 1).size)
        assertFailsWith<IllegalArgumentException> { Reuse.candidates("our", exact, 0, history, 65) }
    }
}
