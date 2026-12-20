package com.aslishot.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

@Serializable
enum class Source { LIVE_CAMERA, IMPORT, REPLAY_LAB }

@Serializable
enum class State { SUPPORTED, CONTRADICTED, INCONCLUSIVE, NOT_APPLICABLE }

@Serializable
enum class Outcome { CHECKS_PASSED, POSSIBLE_RECAPTURE, INCONCLUSIVE }

@Serializable
enum class Scope { OBJECT, CLAIM, REFERENCE, BACKGROUND, SESSION }

@Serializable
data class Size(val width: Int, val height: Int) {
    init { require(width in 1..4096 && height in 1..4096 && width.toLong() * height <= 4_194_304) }
    val pixels: Int get() = width * height
}

@Serializable
data class Device(
    val model: String, val os: String,
    @SerialName("camera_id") val cameraId: String,
    @SerialName("hardware_level") val hardwareLevel: String?,
    @SerialName("timestamp_source") val timestampSource: String,
    @SerialName("capability_profile_id") val capabilityProfileId: String? = null,
)

@Serializable
data class Frame(
    @SerialName("frame_id") val id: String,
    val path: String,
    @SerialName("timestamp_ns") val timestampNs: String,
    @SerialName("arrival_elapsed_ns") val arrivalElapsedNs: String?,
    val phase: String, val pose: Int, val slot: Int?,
    @SerialName("actual_torch") val actualTorch: Boolean?,
    val settled: Boolean,
    @SerialName("exposure_ns") val exposureNs: String?,
    val iso: Int?,
    @SerialName("ae_locked") val aeLocked: Boolean?,
    @SerialName("awb_locked") val awbLocked: Boolean?,
    @SerialName("focus_diopters") val focusDiopters: Double?,
    @SerialName("flash_state") val flashState: String?,
    @SerialName("metadata_match") val metadataMatch: String,
    @SerialName("rotation_deg") val rotationDeg: Int,
    val reasons: List<String>,
)

@Serializable
data class RegionSet(
    @SerialName("anchor_frame_id") val anchorFrameId: String,
    @SerialName("object_mask") val objectMask: String,
    @SerialName("claim_mask") val claimMask: String,
    @SerialName("reference_mask") val referenceMask: String?,
    @SerialName("background_mask") val backgroundMask: String?,
    @SerialName("user_confirmed") val userConfirmed: Boolean,
    @SerialName("reference_comparability") val referenceComparability: String,
    @SerialName("coordinate_space") val coordinateSpace: String,
)

@Serializable
data class MainPhoto(
    val path: String, val source: Source,
    @SerialName("frame_timestamp_ns") val timestampNs: String?,
    @SerialName("analysis_frame_id") val analysisFrameId: String?,
    @SerialName("continuity_status") val continuityStatus: String,
)

@Serializable
data class TorchEvent(
    val pose: Int, val slot: Int, val requested: Boolean,
    @SerialName("command_elapsed_ns") val commandElapsedNs: String,
    @SerialName("future_completed_elapsed_ns") val futureCompletedElapsedNs: String?,
    @SerialName("reported_state") val reportedState: Boolean?,
    @SerialName("first_stable_frame_id") val firstStableFrameId: String?,
    @SerialName("clock_basis") val clockBasis: String,
    val status: String,
)

@Serializable
data class MotionRequest(
    val direction: String,
    @SerialName("prompt_elapsed_ns") val promptElapsedNs: String,
)

@Serializable
data class CaptureSession(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("session_id") val sessionId: String,
    @SerialName("claim_id") val claimId: String,
    val attempt: Int, val source: Source, val device: Device,
    @SerialName("frame_size") val frameSize: Size,
    @SerialName("main_photo") val mainPhoto: MainPhoto?,
    @SerialName("region_set") val regionSet: RegionSet?,
    @SerialName("pose_count") val poseCount: Int,
    val frames: List<Frame>,
    @SerialName("torch_events") val torchEvents: List<TorchEvent>,
    @SerialName("motion_request") val motionRequest: MotionRequest?,
    @SerialName("gyro_path") val gyroPath: String?,
    @SerialName("accel_path") val accelPath: String?,
    @SerialName("config_version") val configVersion: String,
    @SerialName("model_manifest_sha256") val modelManifestSha256: String?,
    @SerialName("capability_profile_id") val capabilityProfileId: String?,
    @SerialName("session_errors") val sessionErrors: List<String>,
    val transforms: Map<String, List<Double>> = emptyMap(),
    val intrinsics: List<Double>? = null,
) {
    init { require(schemaVersion == 4 && attempt >= 0 && frames.size <= 240 && torchEvents.size <= 24) }
}

@Serializable
data class Observation(
    val id: String, val kind: String, val proposition: String,
    @SerialName("scope_region_id") val scopeRegionId: Scope,
    @SerialName("source_session_id") val sessionId: String,
    @SerialName("capture_ids") val captureIds: List<String>,
    val state: State, val metrics: Map<String, JsonPrimitive?>,
    val units: Map<String, String>,
    @SerialName("reason_codes") val reasonCodes: List<String>,
    @SerialName("depends_on") val dependsOn: List<String>,
    @SerialName("config_version") val configVersion: String,
    @SerialName("method_version") val methodVersion: String,
    val limitations: List<String>,
)

@Serializable
data class Thresholds(
    @SerialName("config_version") val configVersion: String,
    @SerialName("calibration_run_id") val calibrationRunId: String?,
    @SerialName("analysis_width") val analysisWidth: Int,
    @SerialName("analysis_height") val analysisHeight: Int,
    @SerialName("min_roi_pixels") val minRoiPixels: Int,
    @SerialName("blur_laplacian_min") val blurLaplacianMin: Double,
    @SerialName("max_glare_fraction") val maxGlareFraction: Double,
    @SerialName("max_dark_fraction") val maxDarkFraction: Double,
    @SerialName("min_valid_fraction") val minValidFraction: Double,
    @SerialName("min_object_corners") val minObjectCorners: Int,
    @SerialName("min_ref_corners") val minRefCorners: Int,
    @SerialName("min_claim_corners") val minClaimCorners: Int,
    @SerialName("lk_fb_max_px") val lkFbMaxPx: Double,
    @SerialName("ransac_threshold_px") val ransacThresholdPx: Double,
    @SerialName("track_retention_min") val trackRetentionMin: Double,
    @SerialName("min_flow_px") val minFlowPx: Double,
    @SerialName("max_rotation_deg_start") val maxRotationDeg: Double,
    @SerialName("torch_corr_min") val torchCorrMin: Double,
    @SerialName("torch_rel_change_min") val torchRelChangeMin: Double,
    @SerialName("torch_no_effect_max_start") val torchNoEffectMax: Double,
    @SerialName("torch_min_snr_start") val torchMinSnr: Double,
    @SerialName("min_stable_frames_per_slot") val minStableFramesPerSlot: Int,
    @SerialName("min_on_slots") val minOnSlots: Int,
    @SerialName("min_off_slots") val minOffSlots: Int,
    @SerialName("geometry_nonplanar_residual_px") val geometryNonplanarResidualPx: Double,
    @SerialName("geometry_nonplanar_inlier_max") val geometryNonplanarInlierMax: Double,
    @SerialName("geometry_planar_residual_px") val geometryPlanarResidualPx: Double,
    @SerialName("geometry_planar_inlier_min") val geometryPlanarInlierMin: Double,
    @SerialName("motion_energy_corr_min") val motionEnergyCorrMin: Double,
    @SerialName("motion_onset_tolerance_ms") val motionOnsetToleranceMs: Int,
    @SerialName("max_extra_captures") val maxExtraCaptures: Int,
    @SerialName("max_exposure_relative_drift") val maxExposureRelativeDrift: Double,
    @SerialName("max_iso_relative_drift") val maxIsoRelativeDrift: Double,
) {
    init {
        require(configVersion.isNotBlank() && (calibrationRunId==null || Wire.isId(calibrationRunId)))
        require(analysisWidth in 1..4096 && analysisHeight in 1..4096 && analysisWidth.toLong()*analysisHeight<=4_194_304)
        require(listOf(minRoiPixels,minObjectCorners,minRefCorners,minClaimCorners,motionOnsetToleranceMs).all { it>0 })
        require(maxExtraCaptures in 0..1 && minOnSlots>=2 && minOffSlots>=2 && minStableFramesPerSlot>=2)
        require(listOf(maxGlareFraction,maxDarkFraction,minValidFraction,trackRetentionMin,torchCorrMin,geometryNonplanarInlierMax,geometryPlanarInlierMin,motionEnergyCorrMin,maxExposureRelativeDrift,maxIsoRelativeDrift).all { it.isFinite() && it in 0.0..1.0 })
        require(listOf(blurLaplacianMin,lkFbMaxPx,ransacThresholdPx,minFlowPx,maxRotationDeg,torchRelChangeMin,torchNoEffectMax,torchMinSnr,geometryNonplanarResidualPx,geometryPlanarResidualPx).all { it.isFinite() && it>=0 })
    }
}

object Wire {
    val json = Json { encodeDefaults = true; explicitNulls = true; ignoreUnknownKeys = false }
    fun timestamp(value: String): Long {
        require(value.matches(Regex("0|[1-9][0-9]{0,18}")))
        return requireNotNull(value.toLongOrNull()).also { require(it >= 0) }
    }
    fun isId(value: String): Boolean = value.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}"))
    fun safePath(value: String): String {
        require(value.isNotEmpty() && value.none { it == '\\' || it == ':' || it.code<32 || it.code==127 })
        require(value.split('/').none { it.isEmpty() || it == "." || it == ".." })
        return value
    }

    fun isSessionId(value: String): Boolean = value.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))
    fun isSha256(value: String): Boolean = value.matches(Regex("[0-9a-f]{64}"))
    private fun validReasons(reasons: List<String>) = reasons.all(::isId) && reasons.distinct().size==reasons.size

    /** Exact exported inputs included in the Python session fingerprint. */
    fun sessionPaths(session: CaptureSession): List<String> = buildList {
        add("session.json")
        addAll(session.frames.map { it.path })
        session.mainPhoto?.let { add(it.path) }
        session.regionSet?.let { add(it.objectMask); add(it.claimMask); it.referenceMask?.let(::add); it.backgroundMask?.let(::add) }
        session.gyroPath?.let(::add); session.accelPath?.let(::add)
    }.also { paths -> require(paths.distinct().size==paths.size); paths.forEach(::safePath) }

    /** Validate typed, device-originated session metadata before analysis or packaging. */
    fun validateSession(session: CaptureSession) {
        require(session.schemaVersion==4 && isSessionId(session.sessionId) && isId(session.claimId) && session.attempt>=0 && session.poseCount>=0)
        require(session.configVersion.isNotBlank() && validReasons(session.sessionErrors))
        require(session.modelManifestSha256==null || isSha256(session.modelManifestSha256))
        require(session.capabilityProfileId==null || isId(session.capabilityProfileId))
        require(session.device.model.isNotBlank() && session.device.os.isNotBlank() && session.device.cameraId.isNotBlank() && session.device.timestampSource in setOf("REALTIME","UNKNOWN"))
        require(session.device.hardwareLevel==null || session.device.hardwareLevel.isNotBlank())
        require(session.device.capabilityProfileId==null || isId(session.device.capabilityProfileId))
        sessionPaths(session)
        require(session.frames.size<=240 && session.frames.map { it.id }.distinct().size==session.frames.size)
        require(session.frames.zipWithNext().all { (a,b)->timestamp(a.timestampNs)<timestamp(b.timestampNs) })
        val frames=session.frames.associateBy { it.id }
        for(frame in session.frames) {
            require(isId(frame.id) && frame.phase in setOf("MAIN","POSE1_OFF","POSE1_ON","MOTION","POSE2_OFF","POSE2_ON","OTHER"))
            require(frame.pose>=0 && (frame.slot==null || frame.slot>=0) && frame.rotationDeg==0)
            require(frame.iso==null || frame.iso>0)
            require(frame.focusDiopters==null || (frame.focusDiopters.isFinite() && frame.focusDiopters>=0))
            require(frame.flashState==null || frame.flashState.isNotBlank())
            require(frame.metadataMatch in setOf("EXACT","APPROXIMATE","MISSING") && validReasons(frame.reasons))
            timestamp(frame.timestampNs); frame.exposureNs?.let(::timestamp); frame.arrivalElapsedNs?.let(::timestamp)
        }
        require(session.torchEvents.size<=24 && session.torchEvents.map { it.pose to it.slot }.distinct().size==session.torchEvents.size)
        for(event in session.torchEvents) {
            require(event.pose>=0 && event.slot>=0 && event.clockBasis in setOf("REALTIME","UNKNOWN") && event.status in setOf("OBSERVED","TIMEOUT","UNAVAILABLE","UNKNOWN"))
            val command=timestamp(event.commandElapsedNs)
            event.futureCompletedElapsedNs?.let { require(timestamp(it)>=command) }
            event.firstStableFrameId?.let { id -> val frame=requireNotNull(frames[id]); require(frame.pose==event.pose && frame.slot==event.slot) }
        }
        session.motionRequest?.let { require(it.direction in setOf("LEFT","RIGHT"));timestamp(it.promptElapsedNs) }
        session.regionSet?.let { require(it.anchorFrameId in frames && it.coordinateSpace=="ANALYSIS_UPRIGHT" && it.referenceComparability in setOf("REVIEWED","UNKNOWN","UNSUITABLE")) }
        session.mainPhoto?.let { require(it.source==session.source && it.continuityStatus in setOf("LINKED","UNKNOWN","LOST")); require(it.analysisFrameId==null || it.analysisFrameId in frames);it.timestampNs?.let(::timestamp) }
        require(session.transforms.values.all { values->values.size==9 && values.all(Double::isFinite) })
        require(session.intrinsics==null || (session.intrinsics.size==9 && session.intrinsics.all(Double::isFinite)))
    }

}

/** Wire records for Devraj's package writer. Sign exact persisted manifest bytes, not a reserialized object. */
@Serializable
data class Receipt(
    @SerialName("schema_version") val schemaVersion: Int = 4,
    @SerialName("receipt_id") val receiptId: String,
    @SerialName("session_ids") val sessionIds: List<String>,
    @SerialName("claim_id") val claimId: String,
    val outcome: Outcome, val observations: List<Observation>, val limitations: List<String>,
    @SerialName("config_version") val configVersion: String,
    @SerialName("config_sha256") val configSha256: String,
    @SerialName("policy_version") val policyVersion: String,
    @SerialName("model_manifest_sha256") val modelManifestSha256: String?,
    @SerialName("signer_key_id") val signerKeyId: String?,
    @SerialName("source_mix") val sourceMix: List<Source>,
    @SerialName("reason_codes") val reasonCodes: List<String>,
)

@Serializable
data class ManifestFile(val path: String, val size: Long, val sha256: String)

@Serializable
data class EvidenceManifest(
    val format: String = "asli-shot-evidence/4",
    @SerialName("claim_id") val claimId: String,
    @SerialName("receipt_id") val receiptId: String,
    @SerialName("signer_key_id") val signerKeyId: String,
    val files: List<ManifestFile>,
    @SerialName("request_sha256") val requestSha256: String?,
    @SerialName("config_version") val configVersion: String,
    @SerialName("policy_version") val policyVersion: String,
    @SerialName("capture_source") val captureSource: Source,
    @SerialName("local_timestamp") val localTimestamp: String? = null,
)
