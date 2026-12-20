package com.aslishot.app.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.aslishot.app.AppContainer
import com.aslishot.app.BuildConfigInfo
import com.aslishot.app.segmentation.ModelStatus
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.KeyValue
import com.aslishot.app.ui.Page

private data class CameraFacts(val id: String, val level: String, val timestamp: String, val flash: String, val aeLock: String, val awbLock: String, val focal: String)

/** Read-only probe of the real hardware (V4 §6.1). Unknown values are shown as unknown, never guessed. */
private fun probeBackCamera(context: Context): CameraFacts? = runCatching {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val id = manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK } ?: return null
    val c = manager.getCameraCharacteristics(id)
    fun yes(b: Boolean?) = when (b) { true -> "Yes"; false -> "No"; null -> "Unknown" }
    CameraFacts(
        id = id,
        level = when (c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
            else -> "Unknown"
        },
        timestamp = when (c.get(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE)) {
            CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME -> "REALTIME (timing checks possible)"
            CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_UNKNOWN -> "UNKNOWN (timing checks disabled)"
            else -> "Unknown"
        },
        flash = yes(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)),
        aeLock = yes(c.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)),
        awbLock = yes(c.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE)),
        focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.joinToString { "%.2f mm".format(it) } ?: "Unknown",
    )
}.getOrNull()

@Composable
fun DeviceScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val camera = remember { probeBackCamera(context) }
    val sensors = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val model by container.model.collectAsState()
    Page(title = "Device check", onBack = onBack) {
        Text("These are the real values reported by this phone.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        InfoCard {
            Text("Phone", style = MaterialTheme.typography.titleSmall)
            KeyValue("Model", "${Build.MANUFACTURER} ${Build.MODEL}")
            KeyValue("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            KeyValue("Page size", "${runCatching { android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE) / 1024 }.getOrDefault(0)} KB")
        }
        InfoCard {
            Text("Rear camera", style = MaterialTheme.typography.titleSmall)
            if (camera == null) Text("Not available", style = MaterialTheme.typography.bodyMedium) else {
                KeyValue("Camera ID", camera.id)
                KeyValue("Hardware level", camera.level)
                KeyValue("Clock", camera.timestamp)
                KeyValue("Torch", camera.flash)
                KeyValue("Exposure lock", camera.aeLock)
                KeyValue("White-balance lock", camera.awbLock)
                KeyValue("Focal length", camera.focal)
            }
        }
        InfoCard {
            Text("Motion sensors", style = MaterialTheme.typography.titleSmall)
            KeyValue("Gyroscope", if (sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null) "Yes" else "No")
            KeyValue("Linear acceleration", if (sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null) "Yes" else "No")
        }
        InfoCard {
            Text("Engine and assets", style = MaterialTheme.typography.titleSmall)
            KeyValue("OpenCV", if (container.openCvReady) "Loaded" else "Not loaded (analysis limited)")
            KeyValue("Segmentation model", when (val m = model) {
                ModelStatus.Checking -> "Checking…"
                is ModelStatus.Verified -> "Verified (${m.bytes / 1_000_000} MB)"
                is ModelStatus.Unavailable -> "Unavailable: ${m.reason} (manual boxes used)"
            })
            KeyValue("Signing key", container.signer.fold({ it.securityLevel }, { "Unavailable" }))
            KeyValue("Config", container.config.configVersion)
            KeyValue("Config SHA-256", container.configSha256.take(16) + "…")
            KeyValue("Calibration", container.config.calibrationRunId ?: "None (development thresholds)")
            KeyValue("App", BuildConfigInfo.versionName(context))
        }
    }
}
