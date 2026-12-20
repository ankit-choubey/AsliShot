package com.aslishot.engine.v5

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class VisionTest {
    private val capabilities = VisionCapabilities(setOf("image/jpeg"), 1, 100, true, true)
    private val request = VisionRequest(
        "claim-1", "prompt-1", ClaimCategory.DAMAGE, "Broken cup",
        listOf(VisionView("front", byteArrayOf(1, 2, 3), "image/jpeg")),
    )
    private val inspection = VisionInspection(
        5, "claim-1", "prompt-1", "model-1", request.views.map { it.identity }, null,
        Visibility.PARTIAL, Damage.NO_VISIBLE_DAMAGE, Association.POSSIBLE_MISMATCH,
        Component.POSSIBLY_MISSING, "Partial view",
    )

    @Test
    fun validatesObservedIdentityAndScopesClaims() {
        val provider = VisionProvider(capabilities, "model-1") { VisionResult(VisionStatus.RESULT, inspection) }
        val result = assertNotNull(provider.inspect(request).inspection)
        assertEquals(Damage.UNCERTAIN, result.damage)
        assertEquals(Component.UNKNOWN, result.component)
        assertEquals(Association.UNKNOWN, result.association)
        val wrong = assertNotNull(provider.inspect(request.copy(category = ClaimCategory.WRONG_ITEM)).inspection)
        assertEquals(Association.POSSIBLE_MISMATCH, wrong.association)
        assertEquals(VisionStatus.INVALID_OUTPUT, provider.inspect(request.copy(claimId = "stale")).status)
        val changed = request.copy(views = listOf(VisionView("front", byteArrayOf(2), "image/jpeg")))
        assertEquals(VisionStatus.INVALID_OUTPUT, provider.inspect(changed).status)
    }

    @Test
    fun neverCallsRemoteBeforeConsentAndRejectsExcessViews() {
        var calls = 0
        val provider = VisionProvider(capabilities, "model-1", remote = true) {
            calls++
            VisionResult(VisionStatus.RATE_LIMITED)
        }
        assertEquals(VisionStatus.UNAVAILABLE, provider.inspect(request).status)
        val tooMany = request.views + VisionView("side", byteArrayOf(4), "image/jpeg")
        assertEquals(VisionStatus.UNSUPPORTED_MODALITY, provider.inspect(request.copy(remoteConsent = true, views = tooMany)).status)
        assertEquals(0, calls)
        assertEquals(VisionStatus.RATE_LIMITED, provider.inspect(request.copy(remoteConsent = true)).status)
        assertEquals(1, calls)
    }

    @Test
    fun hashesImmutableViewBytes() {
        val pixels = byteArrayOf(1, 2, 3)
        val view = VisionView("front", pixels, "image/jpeg")
        pixels[0] = 4
        view.imageBytes()[0] = 5
        assertEquals(request.views.first().identity, view.identity)
        assertNotEquals(view.identity, VisionView("front", pixels, "image/jpeg").identity)
    }
}
