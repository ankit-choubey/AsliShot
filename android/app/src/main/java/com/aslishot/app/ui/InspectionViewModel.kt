package com.aslishot.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aslishot.app.AsliShotApp
import com.aslishot.app.ai.AiPhoto
import com.aslishot.app.ai.AiPrompts
import com.aslishot.app.ai.ClaimKind
import com.aslishot.app.ai.AiReview
import com.aslishot.app.ai.CaseReport
import com.aslishot.app.ai.GemmaModel
import com.aslishot.app.capture.AssembledSession
import com.aslishot.app.capture.CaptureFailed
import com.aslishot.app.capture.CaptureLog
import com.aslishot.app.capture.CaptureRecording
import com.aslishot.app.capture.DetailCheck
import com.aslishot.app.capture.PixelRect
import com.aslishot.app.capture.Regions
import com.aslishot.app.capture.SessionAssembler
import com.aslishot.app.capture.YuvTools
import com.aslishot.app.evidence.ClaimSummary
import com.aslishot.app.evidence.EvidencePackager
import com.aslishot.app.lab.LabExporter
import com.aslishot.app.verdict.VerdictRules
import com.aslishot.engine.AnalysisResult
import com.aslishot.engine.GrayImage
import com.aslishot.engine.Policy
import com.aslishot.engine.RgbImage
import com.aslishot.engine.Segmentation
import com.aslishot.engine.Size
import com.aslishot.engine.State
import com.aslishot.engine.Tracking
import com.aslishot.engine.opencv.OpenCvBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.aslishot.app.verdict.Headlines
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class Stage { CONSENT, CAPTURE, MARK, ANALYZING, RESULT, SAVING, SAVED }
enum class MarkStep { ITEM, DAMAGE, CLEAN }

/** One analysed attempt (at most two per claim: V4 one retry). */
class CompletedAttempt(val recording: CaptureRecording, val assembled: AssembledSession, val result: AnalysisResult, val anchor: Bitmap)

data class MarkState(
    val step: MarkStep = MarkStep.ITEM,
    val objectMask: GrayImage? = null,
    val objectMethod: String = "MANUAL_ROI",
    val objectRect: PixelRect? = null,
    val damage: PixelRect? = null,
    val clean: PixelRect? = null,
    val manualObject: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    /** The low-detail warning was shown for the current step; the next press goes on anyway. */
    val detailWarned: Boolean = false,
)

data class InspectionUi(
    val stage: Stage = Stage.CONSENT,
    val useTorch: Boolean = true,
    val anchor: Bitmap? = null,
    val frameSize: Size? = null,
    val mark: MarkState = MarkState(),
    val attempts: List<CompletedAttempt> = emptyList(),
    val recovery: String? = null,
    val error: String? = null,
    val savedClaimId: String? = null,
    val item: String = "",
    val complaint: String = "",
    val claimKind: ClaimKind = ClaimKind.DAMAGE,
    val review: AiReview? = null,
    val aiBusy: Boolean = false,
    val aiMessage: String? = null,
    val modelInstalled: Boolean = false,
)

class InspectionViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as AsliShotApp).container
    val runner = container.runner

    private val _ui = MutableStateFlow(InspectionUi(modelInstalled = GemmaModel.installed(app)))
    val ui: StateFlow<InspectionUi> = _ui

    private var claimId = newClaimId()
    private var recording: CaptureRecording? = null
    private var captureJob: Job? = null
    private var startedAt = 0L

    fun reset() {
        captureJob?.cancel()
        claimId = newClaimId()
        recording = null
        runner.reset()
        _ui.value = InspectionUi(useTorch = _ui.value.useTorch, modelInstalled = GemmaModel.installed(getApplication()))
    }

    fun setTorch(enabled: Boolean) = _ui.update { it.copy(useTorch = enabled) }
    fun acceptConsent() = _ui.update { it.copy(stage = Stage.CAPTURE, error = null) }
    fun backToDetails() = _ui.update { it.copy(stage = Stage.CONSENT, error = null) }
    fun dismissError() = _ui.update { it.copy(error = null) }

    fun startCapture() {
        if (captureJob?.isActive == true) return
        if (startedAt == 0L) startedAt = SystemClock.elapsedRealtime()
        captureJob = viewModelScope.launch {
            try {
                val rec = container.runner.run(_ui.value.useTorch)
                recording = rec
                // Decode the anchor and load the 30 MB segmentation model off the main thread.
                val (anchor, canTap) = withContext(Dispatchers.Default) {
                    toBitmap(rec.anchor.argb!!, rec.width, rec.height) to (container.segmentationRuntime() != null)
                }
                _ui.update {
                    it.copy(stage = Stage.MARK, anchor = anchor, frameSize = Size(rec.width, rec.height),
                        mark = MarkState(manualObject = !canTap), error = null)
                }
            } catch (e: CaptureFailed) {
                runner.reset()
                _ui.update { it.copy(error = "The capture did not complete (${Texts.reason(e.reason)}). Please try again.") }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                runner.reset()
                _ui.update { it.copy(error = "The camera stopped unexpectedly. Please try again.") }
            }
        }
    }

    fun cancelCapture() {
        captureJob?.cancel()
        container.camera.torchOffNow()
        runner.reset()
    }

    /* ---------------- Marking ---------------- */

    fun tapItem(x: Int, y: Int) {
        val rec = recording ?: return
        val runtime = container.segmentationRuntime() ?: run { switchToManualItem(); return }
        _ui.update { it.copy(mark = it.mark.copy(busy = true, message = null)) }
        viewModelScope.launch {
            val selection = withContext(Dispatchers.Default) {
                val rgb = RgbImage(Size(rec.width, rec.height), YuvTools.argbToRgb(rec.anchor.argb!!))
                Segmentation.fromTap(runtime, rgb, x, y)
            }
            _ui.update { state ->
                val mask = selection.mask
                if (mask == null || Regions.count(mask) < Regions.MIN_PIXELS) {
                    state.copy(mark = state.mark.copy(busy = false, message = Texts.reason(selection.reason ?: "TAP_NOT_IN_FOREGROUND")))
                } else {
                    state.copy(mark = state.mark.copy(busy = false, objectMask = mask, objectMethod = "SEGMENTER", objectRect = null, message = null, detailWarned = false))
                }
            }
        }
    }

    fun switchToManualItem() = _ui.update { it.copy(mark = it.mark.copy(manualObject = true, objectMask = null, message = null, detailWarned = false)) }

    fun setRect(rect: PixelRect) {
        val size = _ui.value.frameSize ?: return
        val r = rect.clamped(size)
        if (r.width < 8 || r.height < 8) return
        _ui.update { state ->
            val m = state.mark
            when (m.step) {
                MarkStep.ITEM -> state.copy(mark = m.copy(objectRect = r, objectMask = Regions.rectMask(size, r), objectMethod = "MANUAL_ROI", message = null, detailWarned = false))
                MarkStep.DAMAGE -> state.copy(mark = m.copy(damage = r, message = null, detailWarned = false))
                MarkStep.CLEAN -> state.copy(mark = m.copy(clean = r, message = null))
            }
        }
    }

    fun clearCurrent() = _ui.update { state ->
        val m = state.mark
        state.copy(mark = when (m.step) {
            MarkStep.ITEM -> m.copy(objectMask = null, objectRect = null, message = null)
            MarkStep.DAMAGE -> m.copy(damage = null, message = null)
            MarkStep.CLEAN -> m.copy(clean = null, message = null)
        })
    }

    fun nextMarkStep() {
        val m = _ui.value.mark
        when (m.step) {
            MarkStep.ITEM -> {
                val mask = m.objectMask
                if (mask == null) return showMessage("Tap the item, or draw a box around it.")
                advanceUnlessLowDetail(MarkStep.DAMAGE) { detailWarning("item", mask, container.config.minObjectCorners) }
            }
            MarkStep.DAMAGE -> {
                if (m.damage == null) return showMessage("Draw a box over the damaged part.")
                val built = Regions.build(m.objectMask ?: return, m.objectMethod, m.damage, null)
                if (built is Regions.Built.Problem) return showMessage(built.message)
                val claim = (built as Regions.Built.Ok).masks.claimMask
                advanceUnlessLowDetail(MarkStep.CLEAN) { detailWarning("damaged area", claim, container.config.minClaimCorners) }
            }
            MarkStep.CLEAN -> Unit
        }
    }

    private fun showMessage(text: String) = _ui.update { it.copy(mark = it.mark.copy(message = text)) }

    private fun advanceUnlessLowDetail(next: MarkStep, check: () -> String?) {
        val warning = if (_ui.value.mark.detailWarned) null else check()
        _ui.update {
            it.copy(mark = if (warning != null) it.mark.copy(message = warning, detailWarned = true)
            else it.mark.copy(step = next, message = null, detailWarned = false))
        }
    }

    /** Counts points exactly as the engine will; null when there is enough or it cannot be counted. */
    private fun detailWarning(what: String, mask: GrayImage, needed: Int): String? {
        val rec = recording ?: return null
        if (!container.openCvReady) return null
        return runCatching {
            val points = OpenCvBackend().corners(rec.anchorGray, mask, 400)
            DetailCheck.warning(what, points.size, Tracking.spread(points), needed)
        }.getOrNull()
    }

    fun backMarkStep() = _ui.update { state ->
        val m = state.mark
        state.copy(mark = m.copy(step = when (m.step) { MarkStep.ITEM -> MarkStep.ITEM; MarkStep.DAMAGE -> MarkStep.ITEM; MarkStep.CLEAN -> MarkStep.DAMAGE }, message = null, detailWarned = false))
    }

    fun recapture() {
        recording = null
        _ui.update { it.copy(stage = Stage.CAPTURE, anchor = null, mark = MarkState()) }
    }

    /* ---------------- Analysis ---------------- */

    fun analyze() {
        val rec = recording ?: return
        val state = _ui.value
        val m = state.mark
        val built = Regions.build(m.objectMask ?: return, m.objectMethod, m.damage, m.clean)
        if (built is Regions.Built.Problem) { _ui.update { it.copy(mark = it.mark.copy(message = built.message)) }; return }
        val regions = (built as Regions.Built.Ok).masks
        val anchor = state.anchor ?: return
        _ui.update { it.copy(stage = Stage.ANALYZING) }
        viewModelScope.launch {
            try {
                val attemptIndex = _ui.value.attempts.size
                val completed = withContext(Dispatchers.Default) {
                    val mainJpeg = jpeg(anchor)
                    val assembled = SessionAssembler.assemble(rec, regions, claimId, attemptIndex, container.config.configVersion, container.usedModelManifestSha256(), mainJpeg)
                    val result = container.engine.analyze(assembled.session, assembled.frameSource, container.config)
                    CompletedAttempt(rec, assembled, result, anchor)
                }
                val attempts = _ui.value.attempts + completed
                val elapsed = (SystemClock.elapsedRealtime() - startedAt) / 1000.0
                val recovery = Policy.recovery(completed.result.observations, attemptIndex, container.config, userAllows = true,
                    elapsedSeconds = elapsed.coerceAtLeast(0.0), budgetSeconds = RECOVERY_BUDGET_S, allowedActions = ALLOWED_ACTIONS)
                recording = null
                _ui.update { it.copy(stage = Stage.RESULT, attempts = attempts, recovery = recovery, review = null, aiMessage = null) }
            } catch (e: Exception) {
                _ui.update { it.copy(stage = Stage.MARK, error = "Analysis could not run on this capture. Please capture again.") }
            }
        }
    }

    /** One extra attempt, as suggested by the engine's recovery policy. */
    fun retry() {
        recording = null
        _ui.update { it.copy(stage = Stage.CAPTURE, anchor = null, mark = MarkState(), recovery = null) }
    }

    /* ---------------- On-device AI ---------------- */

    fun setClaimKind(kind: ClaimKind) = _ui.update { it.copy(claimKind = kind, review = null) }
    fun setItem(text: String) = _ui.update { it.copy(item = text.take(120), review = null) }
    fun setComplaint(text: String) = _ui.update { it.copy(complaint = text.take(300), review = null) }

    fun checkWithAi() {
        val state = _ui.value
        val attempt = state.attempts.lastOrNull() ?: return
        if (state.aiBusy) return
        // The description is optional on the report screen.
        val complaint = if (state.claimKind == ClaimKind.WRONG_ITEM) "Wrong item or colour was delivered"
        else state.complaint.ifBlank { "The item is broken or damaged" }
        _ui.update { it.copy(aiBusy = true, aiMessage = null, review = null) }
        viewModelScope.launch {
            val answer = runCatching {
                withContext(Dispatchers.Default) {
                    GemmaModel.ask(getApplication(), AiPhoto.jpeg(attempt.anchor, state.claimKind), AiPrompts.review(state.item, complaint, state.claimKind))
                }
            }
            _ui.update { now ->
                // A new capture or an edited request makes this answer stale.
                if (now.attempts.lastOrNull() !== attempt || now.complaint != state.complaint || now.item != state.item || now.claimKind != state.claimKind) now.copy(aiBusy = false)
                else answer.fold(
                    { now.copy(aiBusy = false, review = AiPrompts.parse(complaint, it, state.claimKind)) },
                    { now.copy(aiBusy = false, aiMessage = "We couldn't read the photo on this phone. You can still save it.") },
                )
            }
        }
    }

    fun installModel(uri: Uri) {
        if (_ui.value.aiBusy) return
        _ui.update { it.copy(aiBusy = true, aiMessage = "Copying the model into the app. This takes a minute or two.") }
        viewModelScope.launch {
            val copied = runCatching {
                withContext(Dispatchers.IO) {
                    val app = getApplication<Application>()
                    app.contentResolver.openInputStream(uri).use { GemmaModel.install(app, requireNotNull(it)) }
                }
            }
            _ui.update { it.copy(aiBusy = false, modelInstalled = GemmaModel.installed(getApplication()), aiMessage = copied.exceptionOrNull()?.message) }
        }
    }

    /* ---------------- Save, sign, export ---------------- */

    fun save() {
        val attempts = _ui.value.attempts
        if (attempts.isEmpty()) return
        _ui.update { it.copy(stage = Stage.SAVING) }
        viewModelScope.launch {
            try {
                val id = withContext(Dispatchers.IO) { saveBlocking(attempts) }
                _ui.update { it.copy(stage = Stage.SAVED, savedClaimId = id) }
            } catch (e: Exception) {
                _ui.update { it.copy(stage = Stage.RESULT, error = "Could not save the evidence: ${e.message ?: "unknown error"}") }
            }
        }
    }

    private fun saveBlocking(attempts: List<CompletedAttempt>): String {
        val signer = container.signer.getOrElse { throw IllegalStateException("signing key unavailable on this phone") }
        val last = attempts.last()
        val extra = linkedMapOf<String, ByteArray>()
        val regionSet = last.assembled.session.regionSet!!
        extra["regions/object.png"] = last.assembled.maskPng(regionSet.objectMask)
        extra["regions/claim.png"] = last.assembled.maskPng(regionSet.claimMask)
        regionSet.referenceMask?.let { extra["regions/reference.png"] = last.assembled.maskPng(it) }
        last.recording.viewFrames.forEachIndexed { i, frame ->
            extra["views/view_%02d.jpg".format(i + 1)] = jpeg(toBitmap(frame.argb!!, last.recording.width, last.recording.height))
        }
        attempts.forEach { extra["sessions/${it.assembled.session.sessionId}.json"] = it.assembled.sessionJson }
        val verdict = VerdictRules.decide(last.result.observations)
        extra["verdict.json"] = verdict.toBytes()
        val state = _ui.value
        state.review?.let { extra["ai_review.json"] = it.toBytes() }
        extra["case_summary.txt"] = CaseReport.text(state.item, state.complaint, verdict, state.review).toByteArray(Charsets.UTF_8)
        extra.putAll(CaptureLog.packageFiles(attempts.map { it.recording }, container.config.maxRotationDeg.toDouble()))
        val receiptId = "receipt-" + claimId.removePrefix("claim-")
        val pkg = EvidencePackager.build(
            claimId = claimId, receiptId = receiptId,
            attempts = attempts.map { it.assembled.session to it.result },
            mainJpeg = last.assembled.mainJpeg, extraFiles = extra,
            configBytes = container.configBytes, modelManifestBytes = container.modelManifestBytes,
            signer = signer, localTimestamp = isoNow(),
        )
        val all = pkg.receipt.observations
        container.claims.save(
            ClaimSummary(claimId, receiptId, System.currentTimeMillis(), pkg.receipt.outcome, pkg.receipt.reasonCodes,
                attempts.size, all.count { it.state == State.SUPPORTED }, all.size, signer.securityLevel,
                item = state.item, headline = Headlines.of(verdict.level, state.review).title),
            pkg.zipBytes, jpeg(last.anchor, 80),
        )
        if (container.labExportEnabled) {
            attempts.forEach { runCatching { LabExporter.export(container.labExportDir, it.assembled, it.result, container.configSha256) } }
        }
        return claimId
    }

    override fun onCleared() {
        container.camera.torchOffNow()
        super.onCleared()
    }

    companion object {
        const val RECOVERY_BUDGET_S = 600.0
        val ALLOWED_ACTIONS = setOf("RETAKE_CLAIM_REGION", "HOLD_STEADY", "MOVE_CLOSER", "CHANGE_ANGLE", "SELECT_REFERENCE", "MOVE_SIDEWAYS")

        private fun newClaimId() = "claim-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + "-" + UUID.randomUUID().toString().take(6)
        private fun isoNow() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(Date())

        fun toBitmap(argb: IntArray, w: Int, h: Int): Bitmap = Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888)
        fun jpeg(bitmap: Bitmap, quality: Int = 92): ByteArray = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    }
}
