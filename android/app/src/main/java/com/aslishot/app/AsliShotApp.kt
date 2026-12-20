package com.aslishot.app

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import com.aslishot.app.capture.CameraController
import com.aslishot.app.capture.CaptureRunner
import com.aslishot.app.capture.SensorRecorder
import com.aslishot.app.evidence.ClaimStore
import com.aslishot.app.evidence.EvidenceSigner
import com.aslishot.app.evidence.KeystoreSigner
import com.aslishot.app.segmentation.MediaPipeSegmenter
import com.aslishot.app.segmentation.ModelAssets
import com.aslishot.app.segmentation.ModelStatus
import com.aslishot.engine.Engine
import com.aslishot.engine.EvidenceDigests
import com.aslishot.engine.SegmentationRuntime
import com.aslishot.engine.Thresholds
import com.aslishot.engine.Wire
import com.aslishot.app.capture.SteadyLight
import com.aslishot.engine.opencv.OpenCvBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import org.opencv.android.OpenCVLoader
import java.io.File

class AsliShotApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Single place that owns the engine, assets, camera, signer and storage. */
class AppContainer(val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Exact bytes of config/thresholds.v4.dev.json (their SHA-256 goes into every receipt). */
    val configBytes: ByteArray = context.assets.open("aslishot/thresholds.v4.dev.json").use { it.readBytes() }
    val config: Thresholds = Wire.json.decodeFromString(configBytes.toString(Charsets.UTF_8))
    val configSha256: String = EvidenceDigests.sha256(configBytes)

    /** Exact bytes of models/manifest.json. */
    val modelManifestBytes: ByteArray = context.assets.open("aslishot/model_manifest.json").use { it.readBytes() }
    val modelManifestSha256: String = EvidenceDigests.sha256(modelManifestBytes)

    /** OpenCV native library; if it fails, the engine reports CV_BACKEND_UNAVAILABLE honestly. */
    val openCvReady: Boolean = runCatching { OpenCVLoader.initLocal() }.getOrDefault(false)
    val engine: Engine = Engine(if (openCvReady) SteadyLight(OpenCvBackend()) else null)

    private val _model = MutableStateFlow<ModelStatus>(ModelStatus.Checking)
    val model: StateFlow<ModelStatus> = _model
    @Volatile private var segmenter: MediaPipeSegmenter? = null
    @Volatile private var segmenterError: String? = null

    val camera = CameraController(context)
    val sensors = SensorRecorder(context)
    val runner = CaptureRunner(camera, sensors, config.analysisWidth * config.analysisHeight)

    val claims = ClaimStore(File(context.filesDir, "claims").apply { mkdirs() })
    val labExportDir: File get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "exports").apply { mkdirs() }
    val shareDir: File get() = File(context.cacheDir, "share").apply { mkdirs() }

    private val prefs = context.getSharedPreferences("aslishot", Context.MODE_PRIVATE)
    /** Only used to greet the person on the home screen; never leaves the phone or goes into a report. */
    var userName: String
        get() = prefs.getString("user_name", "").orEmpty()
        set(value) { prefs.edit { putString("user_name", value) } }

    var labExportEnabled: Boolean
        get() = prefs.getBoolean("lab_export", false)
        set(value) { prefs.edit { putBoolean("lab_export", value) } }

    /** Signing key in Android Keystore; failure is reported, never hidden. */
    val signer: Result<EvidenceSigner> by lazy { runCatching { KeystoreSigner.loadOrCreate() } }

    init {
        scope.launch { _model.value = ModelAssets.verify(context, modelManifestBytes) }
    }

    /** The verified MediaPipe runtime, or null with [segmenterReason] explaining why. */
    fun segmentationRuntime(): SegmentationRuntime? {
        segmenter?.let { return it }
        val status = _model.value as? ModelStatus.Verified ?: return null
        if (segmenterError != null) return null
        return synchronized(this) {
            segmenter ?: runCatching { MediaPipeSegmenter(context, status.filename) }
                .onFailure { segmenterError = "SEGMENTER_UNAVAILABLE" }
                .getOrNull()
                .also { segmenter = it }
        }
    }

    /** Hash of the model manifest only when the pinned model was actually verified and used. */
    fun usedModelManifestSha256(): String? = if (_model.value is ModelStatus.Verified) modelManifestSha256 else null
}
