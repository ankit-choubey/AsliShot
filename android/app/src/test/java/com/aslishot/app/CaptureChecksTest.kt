package com.aslishot.app

import com.aslishot.app.verdict.CaptureChecks
import com.aslishot.engine.Observation
import com.aslishot.engine.Scope
import com.aslishot.engine.State
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureChecksTest {
    private fun obs(name: String, reason: String? = null, vararg metrics: Pair<String, String>) = Observation(
        id = "session.$name", kind = "K", proposition = "p", scopeRegionId = Scope.OBJECT, sessionId = "session",
        captureIds = emptyList(), state = if (reason == null) State.SUPPORTED else State.INCONCLUSIVE,
        metrics = metrics.associate { it.first to JsonPrimitive(it.second) }, units = emptyMap(),
        reasonCodes = listOf(reason ?: "MEASUREMENT_COLLECTED"), dependsOn = emptyList(),
        configVersion = "v", methodVersion = "m", limitations = emptyList(),
    )

    private val all = listOf(
        obs("quality-object"), obs("quality-claim"), obs("light-object"), obs("motion"),
        obs("geometry-object", null, "plane_band" to "NONPLANAR_COMPATIBLE_DEV"), obs("anchor"),
    )

    private fun with(vararg changed: Observation) = all.map { old -> changed.firstOrNull { it.id == old.id } ?: old }
    private fun check(label: String, observations: List<Observation>) = CaptureChecks.of(observations).first { it.label == label }

    @Test fun aGoodCaptureTicksEveryRowWithNoTips() {
        val checks = CaptureChecks.of(all)
        assertEquals(listOf("Clear photo", "Torch test", "Side slide", "Item stayed in view"), checks.map { it.label })
        assertTrue(checks.all { it.ok && it.tip == null })
    }

    @Test fun aShortSlideSaysWhatToDoAndLeavesTheOthersTicked() {
        val seen = with(obs("motion", "INSUFFICIENT_LATERAL_MOTION"), obs("geometry-object", "INADEQUATE_GEOMETRY"))
        val slide = check("Side slide", seen)
        assertEquals("Slide further, about a hand's width.", slide.tip)
        assertEquals(listOf("Side slide"), CaptureChecks.of(seen).filterNot { it.ok }.map { it.label })
        assertNull(check("Torch test", seen).tip)
    }

    @Test fun aSlideThatCouldNotShowShapeIsNotTicked() {
        val seen = with(obs("geometry-object", null, "plane_band" to "AMBIGUOUS_DEV"))
        assertEquals("Slide a little further, without turning the phone.", check("Side slide", seen).tip)
    }

    @Test fun eachProblemGetsItsOwnTip() {
        assertEquals("Tilt the item away from the shine.", check("Clear photo", with(obs("quality-claim", "GLARE"))).tip)
        assertEquals("Hold still while the torch blinks.", check("Torch test", with(obs("light-object", "INSUFFICIENT_STABLE_SLOTS"))).tip)
        assertEquals("Keep the whole item in the frame as you slide.", check("Item stayed in view", with(obs("anchor", "TRACK_LOST"))).tip)
    }

    @Test fun somethingNeverMeasuredIsNotTicked() {
        assertTrue(CaptureChecks.of(emptyList()).none { it.ok })
    }
}
