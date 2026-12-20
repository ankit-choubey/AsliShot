package com.aslishot.app.verdict

import com.aslishot.app.ui.Texts
import com.aslishot.engine.Observation
import com.aslishot.engine.State
import com.aslishot.engine.Wire
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

enum class VerdictLevel { FLAGGED, SUSPICIOUS, NO_ISSUES, RETAKE }

/** The app's own experimental conclusion. The engine's signed receipt outcome is left unchanged. */
@Serializable
data class Verdict(val level: VerdictLevel, val title: String, val reasons: List<String>) {
    fun toBytes(): ByteArray = Wire.json.encodeToString(this).toByteArray(Charsets.UTF_8)

    companion object {
        const val NOTE = "Experimental: the limits are not calibrated, so this can be wrong. A person makes the final decision. " +
            "\"No issues found\" does not prove the item or the damage is real."

        fun parse(bytes: ByteArray): Verdict = Wire.json.decodeFromString(bytes.toString(Charsets.UTF_8))
    }
}

/**
 * Fixed rules over the engine's measurements of the item: torch response, shape from the slide, and the
 * slide direction. Shape decides when it shows depth; only two agreeing screen-like signals flag.
 */
object VerdictRules {
    private val needed = listOf("quality-object", "quality-claim", "anchor", "light-object", "motion", "geometry-object")

    /** A live result uses the bare check name; a saved receipt prefixes it with the session id. */
    private fun List<Observation>.named(name: String) = firstOrNull { it.id == name || it.id.endsWith(".$name") }

    fun decide(observations: List<Observation>): Verdict {
        fun find(name: String) = observations.named(name)
        fun band(name: String, key: String) = find(name)?.takeIf { it.state == State.SUPPORTED }?.metrics?.get(key)?.content
        val light = band("light-object", "response_band")
        val shape = band("geometry-object", "plane_band")
        val responds = light == "RESPONDS_DEV"
        val weak = light != null && !responds
        val flat = shape == "PLANAR_COMPATIBLE_DEV"
        val depth = shape == "NONPLANAR_COMPATIBLE_DEV"
        val wrongWay = find("motion")?.reasonCodes?.contains("MOTION_MISMATCH") == true

        fun suspicious(vararg reasons: String) =
            Verdict(VerdictLevel.SUSPICIOUS, "Suspicious: a person should check this", reasons.toList())

        return when {
            flat && weak -> Verdict(
                VerdictLevel.FLAGGED, "Flagged: may be a photo of a screen or print",
                listOf("The item looks flat.", "It reacted weakly to the torch, as a screen does."),
            )
            wrongWay -> suspicious("The picture moved the opposite way to the slide that was asked for.")
            flat && responds -> suspicious("The item looks flat. It may be a printed photo, or an item that really is flat.")
            flat -> suspicious("The item looks flat and the torch test could not be measured.")
            depth && light != null -> Verdict(
                VerdictLevel.NO_ISSUES, "No issues found",
                listOf(
                    "The item showed depth during the slide, which a flat screen or print cannot.",
                    if (responds) "It reacted to the torch like a real surface." else "The torch had little effect, which is common in bright light.",
                ),
            )
            weak -> suspicious("The item reacted weakly to the torch.")
            else -> retake(observations, shape)
        }
    }

    private fun retake(observations: List<Observation>, shape: String?): Verdict {
        val reasons = needed.mapNotNull { observations.named(it) }
            .filter { it.state != State.SUPPORTED }
            .flatMap { it.reasonCodes }
            .filter { it != "DEPENDENCY_UNSUPPORTED" }
            .distinct().take(4).map(Texts::reason).toMutableList()
        if (shape == "AMBIGUOUS_DEV") reasons += "The shape could not be decided from this slide."
        if (reasons.isEmpty()) reasons += "Not enough was measured."
        return Verdict(VerdictLevel.RETAKE, "Retake: not enough was measured", reasons)
    }
}
