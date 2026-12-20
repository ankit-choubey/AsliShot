package com.aslishot.app.capture

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Build
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.concurrent.futures.await
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Keeps recent Camera2 capture results keyed by exact sensor timestamp (V4 §6.2). */
class MetadataStore {
    private val byTimestamp = ConcurrentHashMap<Long, FrameMeta>()
    private val order = ConcurrentLinkedQueue<Long>()

    /** Lens focus distance of the newest capture result, used to freeze focus for one capture. */
    @Volatile var latestFocus: Float? = null
        private set

    val callback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            val timestamp = result.get(CaptureResult.SENSOR_TIMESTAMP) ?: return
            result.get(CaptureResult.LENS_FOCUS_DISTANCE)?.let { latestFocus = it }
            byTimestamp[timestamp] = FrameMeta(
                exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME),
                iso = result.get(CaptureResult.SENSOR_SENSITIVITY),
                aeState = result.get(CaptureResult.CONTROL_AE_STATE),
                awbState = result.get(CaptureResult.CONTROL_AWB_STATE),
                focusDiopters = result.get(CaptureResult.LENS_FOCUS_DISTANCE),
                flashState = result.get(CaptureResult.FLASH_STATE),
            )
            order.add(timestamp)
            while (order.size > 600) order.poll()?.let(byTimestamp::remove)
        }
    }

    fun snapshot(): Map<Long, FrameMeta> = HashMap(byTimestamp)
}

/**
 * CameraX binding: 4:3 preview, ~640×480 YUV analysis (keep only latest) and Camera2 metadata.
 * Frames go to [frameListener] on a background executor; the image is always closed afterwards.
 */
@OptIn(ExperimentalCamera2Interop::class)
class CameraController(private val context: Context) {
    val metadata = MetadataStore()
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null

    @Volatile var camera: Camera? = null
        private set
    @Volatile var frameListener: ((ImageProxy) -> Unit)? = null

    suspend fun bind(owner: LifecycleOwner, previewView: PreviewView) {
        val cameraProvider = ProcessCameraProvider.getInstance(context).await()
        provider = cameraProvider
        val fourByThree = AspectRatioStrategy(androidx.camera.core.AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)
        val preview = Preview.Builder()
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(fourByThree).build())
            .build()
            .also { it.surfaceProvider = previewView.surfaceProvider }
        val analysisBuilder = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(fourByThree)
                    .setResolutionStrategy(ResolutionStrategy(android.util.Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
        Camera2Interop.Extender(analysisBuilder).setSessionCaptureCallback(metadata.callback)
        val analysis = analysisBuilder.build().also { useCase ->
            useCase.setAnalyzer(executor) { image ->
                try {
                    frameListener?.invoke(image)
                } catch (_: Exception) {
                    // A bad frame must never crash the camera thread; the recorder treats it as dropped.
                } finally {
                    image.close()
                }
            }
        }
        cameraProvider.unbindAll()
        camera = cameraProvider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
    }

    fun unbind() {
        frameListener = null
        runCatching { camera?.cameraControl?.enableTorch(false) }
        provider?.unbindAll()
        camera = null
    }

    suspend fun setTorch(on: Boolean) { requireNotNull(camera).cameraControl.enableTorch(on).await() }

    /** Fire-and-forget torch off, safe from any thread and lifecycle state. */
    fun torchOffNow() { runCatching { camera?.cameraControl?.enableTorch(false) } }

    fun torchReportedOn(): Boolean? = camera?.cameraInfo?.torchState?.value?.let { it == TorchState.ON }

    suspend fun lockExposure(lock: Boolean) {
        val control = Camera2CameraControl.from(requireNotNull(camera).cameraControl)
        if (lock) {
            control.setCaptureRequestOptions(
                CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
                    .build(),
            ).await()
        } else {
            control.clearCaptureRequestOptions().await()
        }
    }

    /**
     * Freezes the lens where autofocus left it, so brightness changes between torch steps are not mixed
     * with focus changes. Cleared together with the exposure lock. False when no distance is known.
     */
    suspend fun lockFocus(): Boolean {
        val distance = metadata.latestFocus ?: return false
        Camera2CameraControl.from(requireNotNull(camera).cameraControl).addCaptureRequestOptions(
            CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, distance)
                .build(),
        ).await()
        return true
    }

    /** Real camera and sensor facts; unknown values stay null (V4 §6.1). */
    @SuppressLint("RestrictedApi")
    fun deviceInfo(): DeviceInfo {
        val cam = camera
        val info = cam?.let { Camera2CameraInfo.from(it.cameraInfo) }
        val level = info?.getCameraCharacteristic(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        val timestamp = info?.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE)
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        return DeviceInfo(
            model = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            os = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            cameraId = info?.cameraId ?: "unknown",
            hardwareLevel = level?.let(::levelName),
            timestampSource = if (timestamp == CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME) "REALTIME" else "UNKNOWN",
            flashAvailable = cam?.cameraInfo?.hasFlashUnit() == true,
            aeLockAvailable = info?.getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE),
            awbLockAvailable = info?.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE),
            hasGyroscope = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null,
            hasLinearAcceleration = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null,
        )
    }

    private fun levelName(level: Int) = when (level) {
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
        else -> "LEVEL_$level"
    }
}
