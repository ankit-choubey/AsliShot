package com.aslishot.engine.v5

import java.security.MessageDigest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private val visionId = Regex("[A-Za-z0-9][A-Za-z0-9._:-]{0,127}")
private val visionDigest = Regex("[a-f0-9]{64}")

enum class VisionStatus {
    AVAILABLE, UNAVAILABLE, AUTH_FAILED, RATE_LIMITED, TIMEOUT, UNSUPPORTED_MODALITY, INVALID_OUTPUT, RESULT,
}

@Serializable
enum class Visibility { ADEQUATE, PARTIAL, NOT_VISIBLE, UNKNOWN }
@Serializable
enum class Damage { INDICATED, NO_VISIBLE_DAMAGE, UNCERTAIN, NOT_MEASURED }
@Serializable
enum class Association { CONSISTENT, POSSIBLE_MISMATCH, UNKNOWN }
@Serializable
enum class Component { PRESENT, POSSIBLY_MISSING, OCCLUDED, NOT_EXPECTED, UNKNOWN }

@Serializable
data class ViewIdentity(val id: String, val sha256: String)

class VisionView(val id: String, image: ByteArray, val mediaType: String) {
    private val bytes = image.copyOf()
    val size get() = bytes.size
    val identity: ViewIdentity = ViewIdentity(
        id, MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) },
    )

    fun imageBytes(): ByteArray = bytes.copyOf()
}

data class VisionRequest(
    val claimId: String,
    val promptVersion: String,
    val category: ClaimCategory,
    val complaint: String,
    val views: List<VisionView>,
    val remoteConsent: Boolean = false,
    val referenceSha256: String? = null,
)

@Serializable
data class VisionInspection(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("claim_id") val claimId: String,
    @SerialName("prompt_version") val promptVersion: String,
    @SerialName("model_revision") val modelRevision: String,
    val views: List<ViewIdentity>,
    @SerialName("reference_sha256") val referenceSha256: String?,
    val visibility: Visibility,
    val damage: Damage,
    val association: Association,
    val component: Component,
    val description: String,
)

data class VisionCapabilities(
    val mediaTypes: Set<String>, val maxViews: Int, val maxTotalBytes: Long,
    val strictSchema: Boolean, val available: Boolean,
) {
    init {
        require(maxViews in 1..8 && maxTotalBytes > 0)
    }
}

data class VisionResult(val status: VisionStatus, val inspection: VisionInspection? = null)

/** Portable validation over an adapter that decodes a bounded, schema-validated response. */
class VisionProvider(
    private val capabilities: VisionCapabilities,
    private val modelRevision: String,
    private val remote: Boolean = false,
    private val exchange: (VisionRequest) -> VisionResult,
) {
    init {
        require(visionId.matches(modelRevision))
    }

    fun probe(): Pair<VisionStatus, VisionCapabilities> =
        (if (capabilities.available) VisionStatus.AVAILABLE else VisionStatus.UNAVAILABLE) to capabilities

    fun inspect(request: VisionRequest): VisionResult {
        if (!capabilities.available || (remote && !request.remoteConsent)) return VisionResult(VisionStatus.UNAVAILABLE)
        val views = request.views.toList()
        if (!visionId.matches(request.claimId) || !visionId.matches(request.promptVersion) ||
            request.complaint.isBlank() || request.complaint.length > 1000 || views.size !in 1..8 ||
            views.any { !visionId.matches(it.id) } || views.map { it.id }.toSet().size != views.size ||
            request.referenceSha256?.let { !visionDigest.matches(it) } == true
        ) return VisionResult(VisionStatus.INVALID_OUTPUT)
        if (views.size > capabilities.maxViews || views.any { it.size == 0 || it.mediaType !in capabilities.mediaTypes } ||
            views.sumOf { it.size.toLong() } > capabilities.maxTotalBytes
        ) return VisionResult(VisionStatus.UNSUPPORTED_MODALITY)

        val response = exchange(request.copy(views = views))
        if (response.status != VisionStatus.RESULT) return VisionResult(response.status)
        val result = response.inspection ?: return VisionResult(VisionStatus.INVALID_OUTPUT)
        if (result.schemaVersion != 5 || result.claimId != request.claimId ||
            result.promptVersion != request.promptVersion || result.modelRevision != modelRevision ||
            result.referenceSha256 != request.referenceSha256 || result.views != views.map { it.identity } ||
            result.description.isBlank() || result.description.length > 500
        ) return VisionResult(VisionStatus.INVALID_OUTPUT)

        val adequate = result.visibility == Visibility.ADEQUATE
        return VisionResult(VisionStatus.RESULT, result.copy(
            damage = if (!adequate && result.damage == Damage.NO_VISIBLE_DAMAGE) Damage.UNCERTAIN else result.damage,
            component = if (!adequate && result.component == Component.POSSIBLY_MISSING) Component.UNKNOWN else result.component,
            association = if (request.category == ClaimCategory.WRONG_ITEM) result.association else Association.UNKNOWN,
        ))
    }
}
