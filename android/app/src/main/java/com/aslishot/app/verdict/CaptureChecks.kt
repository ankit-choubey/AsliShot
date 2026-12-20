package com.aslishot.app.verdict

import com.aslishot.engine.Observation
import com.aslishot.engine.State

/** One thing the capture needed; [tip] says how to get it next time and is null when it was captured. */
data class CaptureCheck(val label: String, val ok: Boolean, val tip: String?)

/** The engine's measurements as a short list a person can act on. It reports only what was measured. */
object CaptureChecks {
    fun of(observations: List<Observation>): List<CaptureCheck> {
        /** A live result uses the bare check name; a saved receipt prefixes it with the session id. */
        fun find(name: String) = observations.firstOrNull { it.id == name || it.id.endsWith(".$name") }
        fun missing(vararg names: String) = names.any { find(it)?.state != State.SUPPORTED }
        fun codes(vararg names: String) = names.flatMap { find(it)?.reasonCodes.orEmpty() }
        fun check(label: String, ok: Boolean, tip: () -> String) = CaptureCheck(label, ok, if (ok) null else tip())

        val photo = codes("quality-object", "quality-claim")
        val slide = codes("motion", "geometry-object")
        val view = codes("anchor")
        val shapeUnclear = find("geometry-object")?.metrics?.get("plane_band")?.content == "AMBIGUOUS_DEV"
        val wrongWay = "MOTION_MISMATCH" in slide

        return listOf(
            check("Clear photo", !missing("quality-object", "quality-claim")) {
                when {
                    "GLARE" in photo -> "Tilt the item away from the shine."
                    "DARK" in photo -> "Add more light."
                    "ROI_TOO_SMALL" in photo -> "Move closer to the item."
                    else -> "Use good light and hold the phone steady."
                }
            },
            check("Torch test", !missing("light-object")) { "Hold still while the torch blinks." },
            check("Side slide", !missing("motion", "geometry-object") && !shapeUnclear && !wrongWay) {
                when {
                    wrongWay -> "Slide the way the arrow points."
                    "ROTATION_EXCESSIVE" in slide -> "Slide without turning the phone."
                    "INSUFFICIENT_LATERAL_MOTION" in slide -> "Slide further, about a hand's width."
                    else -> "Slide a little further, without turning the phone."
                }
            },
            check("Item stayed in view", !missing("anchor")) {
                if ("ANCHOR_INSUFFICIENT_POINTS" in view) "Move closer so it shows more detail."
                else "Keep the whole item in the frame as you slide."
            },
        )
    }
}
