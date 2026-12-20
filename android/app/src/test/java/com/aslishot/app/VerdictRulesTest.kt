package com.aslishot.app

import com.aslishot.app.verdict.Verdict
import com.aslishot.app.verdict.VerdictLevel
import com.aslishot.app.verdict.VerdictRules
import com.aslishot.engine.Observation
import com.aslishot.engine.Scope
import com.aslishot.engine.State
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerdictRulesTest {
    private fun obs(name: String, reason: String? = null, vararg metrics: Pair<String, String>) = Observation(
        id = "session.$name", kind = "K", proposition = "p", scopeRegionId = Scope.OBJECT, sessionId = "session",
        captureIds = emptyList(), state = if (reason == null) State.SUPPORTED else State.INCONCLUSIVE,
        metrics = metrics.associate { it.first to JsonPrimitive(it.second) }, units = emptyMap(),
        reasonCodes = listOf(reason ?: "MEASUREMENT_COLLECTED"), dependsOn = emptyList(),
        configVersion = "v", methodVersion = "m", limitations = emptyList(),
    )

    private val responds = obs("light-object", null, "response_band" to "RESPONDS_DEV")
    private val weak = obs("light-object", null, "response_band" to "WEAK_OR_AMBIGUOUS_DEV")
    private val flat = obs("geometry-object", null, "plane_band" to "PLANAR_COMPATIBLE_DEV")
    private val depth = obs("geometry-object", null, "plane_band" to "NONPLANAR_COMPATIBLE_DEV")
    private val unclear = obs("geometry-object", null, "plane_band" to "AMBIGUOUS_DEV")
    private val moved = obs("motion")

    private fun level(vararg o: Observation) = VerdictRules.decide(o.toList()).level

    /** The engine's live result uses bare names; only the saved receipt prefixes the session id. */
    @Test fun readsTheBareNamesOfALiveResult() {
        val live = listOf(weak, flat, moved).map { it.copy(id = it.id.substringAfter('.')) }
        assertEquals(VerdictLevel.FLAGGED, VerdictRules.decide(live).level)
    }

    @Test fun flatAndWeakLightIsFlagged() = assertEquals(VerdictLevel.FLAGGED, level(weak, flat, moved))

    @Test fun oneOddSignalGoesToAPerson() {
        assertEquals(VerdictLevel.SUSPICIOUS, level(responds, flat, moved))
        assertEquals(VerdictLevel.SUSPICIOUS, level(responds, depth, obs("motion", "MOTION_MISMATCH")))
        assertEquals(VerdictLevel.SUSPICIOUS, level(obs("light-object", "INSUFFICIENT_STABLE_SLOTS"), flat, moved))
    }

    @Test fun depthAndLightTogetherShowNoIssues() = assertEquals(VerdictLevel.NO_ISSUES, level(responds, depth, moved))

    /** A screen is flat, so depth rules it out; in a bright room the torch barely changes a real item. */
    @Test fun depthPassesEvenWhenTheTorchDoesLittle() {
        val verdict = VerdictRules.decide(listOf(weak, depth, moved))
        assertEquals(VerdictLevel.NO_ISSUES, verdict.level)
        assertTrue(verdict.reasons.any { "torch had little effect" in it })
    }

    @Test fun missingMeasurementsAskForARetakeWithReasons() {
        val verdict = VerdictRules.decide(listOf(
            obs("light-object", "INSUFFICIENT_REGISTRATION_POINTS"),
            obs("geometry-object", "INADEQUATE_GEOMETRY"),
            obs("motion", "INSUFFICIENT_TRACKS"),
        ))
        assertEquals(VerdictLevel.RETAKE, verdict.level)
        assertTrue(verdict.reasons.any { it.startsWith("Not enough detail to line up") })
        assertEquals(VerdictLevel.RETAKE, level(responds, unclear, moved))
        assertEquals(VerdictLevel.RETAKE, level(obs("light-object", "INSUFFICIENT_STABLE_SLOTS"), depth, moved))
        assertEquals(VerdictLevel.RETAKE, level())
    }

    @Test fun verdictSurvivesSavingAndNeverAccuses() {
        val verdict = VerdictRules.decide(listOf(weak, flat, moved))
        val back = Verdict.parse(verdict.toBytes())
        assertEquals(verdict, back)
        val words = (verdict.title + verdict.reasons.joinToString(" ") + Verdict.NOTE).lowercase()
        assertTrue("fake" !in words && "fraud" !in words && "%" !in words)
        assertTrue(Verdict.NOTE.contains("Experimental"))
    }

    @Test fun aPassDescribesWhatWasMeasuredNotAClearance() =
        assertEquals("Depth seen, torch test measured", VerdictRules.decide(listOf(responds, depth, moved)).title)
}
