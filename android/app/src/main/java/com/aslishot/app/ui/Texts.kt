package com.aslishot.app.ui

import com.aslishot.engine.Observation
import com.aslishot.engine.State

/** Plain-language text for engine codes. Neutral wording only: never "fraud", "fake" or a percentage of truth. */
object Texts {
    private val reasons = mapOf(
        "MEASUREMENT_COLLECTED" to "Measured",
        "DEPENDENCY_UNSUPPORTED" to "Skipped because an earlier check was not measured",
        "SESSION_OR_CV_UNAVAILABLE" to "The analysis could not run on this capture",
        "CV_BACKEND_UNAVAILABLE" to "The image engine is not available on this phone",
        "CONFIG_MISMATCH" to "App settings do not match this capture",
        "REGIONS_UNCONFIRMED" to "The marked areas were not confirmed",
        "FRAME_BUDGET_EXCEEDED" to "The capture was too large to analyse",
        "EMPTY_REGION" to "The marked area is empty",
        "NO_VALID_PIXELS" to "The marked area has no usable pixels",
        "ROI_TOO_SMALL" to "The marked area is too small; move closer",
        "GLARE" to "Too much shine on the surface",
        "DARK" to "The area is too dark",
        "LOW_VALID_COVERAGE" to "Too little of the area could be measured",
        "BLUR" to "The image is not sharp enough",
        "QUALITY_INVALID" to "Image quality was not good enough",
        "ANCHOR_INSUFFICIENT_POINTS" to "Not enough detail in the damaged area to follow it",
        "ANCHOR_SEQUENCE_INCOMPLETE" to "The capture sequence was incomplete",
        "ANCHOR_UNPROVEN" to "The damaged area could not be followed through the capture",
        "ORIGINAL_LINK_UNPROVEN" to "The photo could not be linked to the capture",
        "FRAME_GAP" to "The camera paused during capture",
        "CAPTURE_INTERRUPTED" to "The capture was interrupted",
        "TRACK_LOST" to "The item moved out of view",
        "UNKNOWN_TIMEBASE" to "This phone's camera clock cannot be matched to its sensors",
        "TORCH_EVENT_ORDER_INVALID" to "The light test timing was invalid",
        "NO_OBSERVED_STABLE_SLOTS" to "The light test steps could not be confirmed",
        "INSUFFICIENT_REGISTRATION_POINTS" to "Not enough detail to line up the light-test frames",
        "INSUFFICIENT_STABLE_SLOTS" to "Not enough steady light-test frames",
        "INSUFFICIENT_PIXELS" to "Not enough usable pixels for the light test",
        "INSUFFICIENT_TRANSITIONS" to "Not enough light changes were captured",
        "NO_VALID_COMPARABLE_REFERENCE" to "No clean area to compare with",
        "MOTION_MISMATCH" to "The phone moved in a different direction than asked",
        "MOTION_UNPROVEN" to "The sideways move could not be confirmed",
        "NO_DIRECTION_REQUEST" to "No movement direction was requested",
        "INSUFFICIENT_LATERAL_MOTION" to "The phone did not move sideways enough",
        "ROTATION_EXCESSIVE" to "The phone turned instead of sliding sideways",
        "ROTATION_UNKNOWN" to "Phone rotation could not be measured",
        "INSUFFICIENT_TRACKS" to "Not enough detail to follow the movement",
        "INVALID_FLOW" to "The movement could not be measured",
        "INSUFFICIENT_TIMING_SAMPLES" to "Not enough samples to compare movement timing",
        "INSUFFICIENT_SENSOR_COVERAGE" to "Motion sensor data did not cover the move",
        "INVALID_SENSOR_DATA" to "Motion sensor data was not usable",
        "LINEAR_ACCELERATION_UNAVAILABLE" to "This phone has no linear motion sensor",
        "LOW_TIMING_VARIANCE" to "The move was too small to time",
        "INADEQUATE_GEOMETRY" to "Not enough movement to measure shape",
        "REFERENCE_PROJECTION_UNSTABLE" to "The clean area could not be measured reliably",
        "UNRELIABLE_REFERENCE_PLANE" to "The clean area surface could not be fitted",
        "HELDOUT_REFERENCE_ERROR" to "The clean area check did not agree with itself",
        "INSUFFICIENT_SPREAD" to "Detail points are too close together",
        "TOO_FEW_HELDOUT_POINTS" to "Not enough detail in the clean area",
        "LIVE_EVIDENCE_REQUIRED" to "A live capture is required",
        "DEVELOPMENT_OR_UNVALIDATED_CALIBRATION" to "Calibration is not finished yet, so no final result is given",
        "INTEGRITY_UNVERIFIED" to "File integrity not yet verified",
        "REQUIRED_OBSERVATION_UNAVAILABLE" to "A required measurement is missing",
        "PRESENTATION_POLICY_NOT_VALIDATED" to "The final decision rules are not validated yet",
        "SEGMENTER_UNAVAILABLE" to "Automatic outline is not available; draw a box instead",
        "TAP_NOT_IN_FOREGROUND" to "Could not find an item where you tapped; try again or draw a box",
        "TAP_OUTSIDE_IMAGE" to "Tap inside the photo",
        "INVALID_MODEL_MASK" to "The automatic outline was not usable; draw a box instead",
        "METADATA_MISSING" to "Camera details were missing for some frames",
    )

    fun reason(code: String): String = reasons[code] ?: code.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    private val actions = mapOf(
        "RETAKE_CLAIM_REGION" to "Capture again and keep the damaged part in view",
        "HOLD_STEADY" to "Hold the phone steadier during the light test",
        "MOVE_CLOSER" to "Move a little closer to the damaged part",
        "CHANGE_ANGLE" to "Tilt the phone slightly so the shine moves off the item",
        "SELECT_REFERENCE" to "Mark a clean area on the same surface, close to the damage",
        "MOVE_SIDEWAYS" to "Slide the phone sideways in the arrow's direction without turning it",
    )

    fun action(code: String): String = actions[code] ?: reason(code)

    private val kinds = mapOf(
        "QUALITY" to "Image quality",
        "DAMAGE_ANCHOR" to "Damage tracked through capture",
        "LIGHT_RESPONSE" to "Light test",
        "LIGHT_COMPARISON" to "Light: damage vs clean area",
        "MOTION" to "Sideways move",
        "MOTION_TIMING" to "Move timing vs motion sensors",
        "GEOMETRY" to "Shape of the item",
        "GEOMETRY_COMPARISON" to "Shape: damage vs clean area",
        "SESSION" to "Capture",
    )

    private val scopes = mapOf("OBJECT" to "item", "CLAIM" to "damaged area", "REFERENCE" to "clean area", "BACKGROUND" to "background", "SESSION" to "capture")

    fun title(o: Observation): String {
        val kind = kinds[o.kind] ?: o.kind
        return when (o.kind) {
            "QUALITY", "LIGHT_RESPONSE" -> "$kind · ${scopes[o.scopeRegionId.name] ?: o.scopeRegionId.name.lowercase()}"
            else -> kind
        }
    }

    fun measured(o: Observation) = o.state == State.SUPPORTED

    /** Up to three human-readable numbers for an observation, with units. */
    fun keyMetrics(o: Observation): List<Pair<String, String>> {
        fun num(key: String) = o.metrics[key]?.content?.toDoubleOrNull()
        fun cat(key: String) = o.metrics[key]?.content
        val out = mutableListOf<Pair<String, String>>()
        when (o.kind) {
            "QUALITY" -> {
                num("laplacian_variance")?.let { out += "Sharpness" to "%.0f".format(it) }
                num("glare_fraction")?.let { out += "Shine" to "%.0f%%".format(it * 100) }
                num("valid_fraction")?.let { out += "Usable area" to "%.0f%%".format(it * 100) }
            }
            "LIGHT_RESPONSE" -> {
                num("relative_change")?.let { out += "Brightness change" to "%+.0f%%".format(it * 100) }
                num("correlation")?.let { out += "Follows pattern" to "%.2f".format(it) }
                cat("response_band")?.let { out += "Band (dev)" to it.removeSuffix("_DEV").lowercase().replace('_', ' ') }
            }
            "LIGHT_COMPARISON" -> num("relative_response_delta")?.let { out += "Difference" to "%+.0f%%".format(it * 100) }
            "DAMAGE_ANCHOR" -> num("track_retention")?.let { out += "Points kept" to "%.0f%%".format(it * 100) }
            "MOTION" -> {
                num("median_dx_px")?.let { out += "Image shift" to "%.0f px".format(it) }
                num("rotation_deg")?.let { out += "Turn" to "%.1f°".format(it) }
            }
            "MOTION_TIMING" -> {
                num("energy_correlation")?.let { out += "Timing match" to "%.2f".format(it) }
                num("onset_difference_ms")?.let { out += "Start gap" to "%.0f ms".format(it) }
            }
            "GEOMETRY" -> {
                num("median_residual_px")?.let { out += "Off-plane" to "%.2f px".format(it) }
                cat("plane_band")?.let { out += "Band (dev)" to it.removeSuffix("_DEV").lowercase().replace('_', ' ') }
            }
            "GEOMETRY_COMPARISON" -> num("median_residual_delta_px")?.let { out += "Difference" to "%+.2f px".format(it) }
        }
        return out.take(3)
    }
}
