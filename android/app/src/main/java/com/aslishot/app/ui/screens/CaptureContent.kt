package com.aslishot.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.West
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aslishot.app.AppContainer
import com.aslishot.app.capture.CaptureStep
import com.aslishot.app.capture.MotionDirection
import com.aslishot.app.ui.ContentMaxWidth
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.InspectionViewModel
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.QuietButton

@Composable
fun CaptureContent(container: AppContainer, vm: InspectionViewModel, onExit: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    if (!granted) {
        Page(title = "Camera access", onBack = onExit) {
            InfoCard {
                Icon(Icons.Rounded.NoPhotography, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                Text("AsliShot needs the camera", style = MaterialTheme.typography.titleLarge)
                Text("The camera and torch are used only during the capture. Photos stay on this phone unless you share them.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PrimaryButton("Allow camera", { launcher.launch(Manifest.permission.CAMERA) }, icon = Icons.Rounded.CameraAlt)
            }
        }
        return
    }

    val ui by vm.ui.collectAsState()
    val step by vm.runner.step.collectAsState()
    val lifecycle = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    LaunchedEffect(previewView) { runCatching { container.camera.bind(lifecycle, previewView) } }
    DisposableEffect(Unit) { onDispose { vm.cancelCapture(); container.camera.unbind() } }

    val running = step != CaptureStep.Ready
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        FramingGuide(active = running)

        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (running) vm.cancelCapture() else onExit() },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.45f), contentColor = Color.White),
                ) { Icon(if (running) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (running) "Cancel capture" else "Back") }
                Spacer(Modifier.weight(1f))
                if (!running) {
                    FilterChip(
                        selected = ui.useTorch, onClick = { vm.setTorch(!ui.useTorch) },
                        label = { Text(if (ui.useTorch) "Light test on" else "Light test off") },
                        leadingIcon = { Icon(if (ui.useTorch) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, null, Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Black.copy(alpha = 0.45f), labelColor = Color.White, iconColor = Color.White,
                            selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (step is CaptureStep.Move) MoveArrow((step as CaptureStep.Move).direction)
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(12.dp),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StepPanel(step, container.config.maxRotationDeg.toDouble())
                        ui.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!running) {
                            PrimaryButton("Start capture", { vm.dismissError(); vm.startCapture() }, icon = Icons.Rounded.CameraAlt)
                            QuietButton("Cancel", onExit)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepPanel(step: CaptureStep, turnLimitDeg: Double) {
    val title: String
    val detail: String
    var progress: Float? = null
    when (step) {
        CaptureStep.Ready -> { title = "Frame the damaged item"; detail = "Move close until the item fills the box, damage in the middle. Use good light and rest your elbows." }
        CaptureStep.Steady -> { title = "Hold still"; detail = "Waiting for the phone to be still…" }
        is CaptureStep.Light -> { title = "Hold still — light test"; detail = "The torch is blinking a random pattern (${step.slot} of ${step.total})."; progress = step.slot / step.total.toFloat() }
        is CaptureStep.Move -> {
            title = if (step.direction == MotionDirection.LEFT) "Slide the phone LEFT" else "Slide the phone RIGHT"
            detail = "Move the whole phone about 15 cm and stay there. Don't follow the item: let it drift across the screen."
            progress = step.progress
        }
        CaptureStep.Finishing -> { title = "Done"; detail = "Saving the frames…" }
    }
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth().height(6.dp)) }
    (step as? CaptureStep.Light)?.movedDeg?.let { moved ->
        Text("Moved %.1f° — stay still".format(moved), style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary)
    }
    (step as? CaptureStep.Move)?.turnDeg?.let { turned ->
        val over = turned > turnLimitDeg
        Text(
            if (over) "Turned %.0f° — too much. Slide straight, don't turn the phone.".format(turned)
            else "Turned %.0f° of %.0f° allowed".format(turned, turnLimitDeg),
            style = MaterialTheme.typography.titleSmall,
            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun FramingGuide(active: Boolean) {
    val color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f)
    Canvas(Modifier.fillMaxSize()) {
        val w = size.minDimension * 0.62f
        val h = w * 0.8f
        val topLeft = Offset((size.width - w) / 2, (size.height - h) / 2 - size.height * 0.05f)
        val corner = w * 0.12f
        val stroke = Stroke(width = 4.dp.toPx())
        drawRoundRect(color.copy(alpha = 0.25f), topLeft, Size(w, h), CornerRadius(24.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        // Corner brackets
        listOf(
            topLeft to Offset(1f, 1f), Offset(topLeft.x + w, topLeft.y) to Offset(-1f, 1f),
            Offset(topLeft.x, topLeft.y + h) to Offset(1f, -1f), Offset(topLeft.x + w, topLeft.y + h) to Offset(-1f, -1f),
        ).forEach { (p, d) ->
            drawLine(color, p, Offset(p.x + corner * d.x, p.y), stroke.width)
            drawLine(color, p, Offset(p.x, p.y + corner * d.y), stroke.width)
        }
    }
}

@Composable
private fun MoveArrow(direction: MotionDirection) {
    val transition = rememberInfiniteTransition(label = "arrow")
    val shift by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Restart), label = "shift")
    val sign = if (direction == MotionDirection.LEFT) -1 else 1
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = CircleShape,
            modifier = Modifier.size(96.dp).absoluteOffset { IntOffset((sign * 40 * shift).dp.roundToPx(), 0) }) {
            Box(contentAlignment = Alignment.Center) {
                // West/East are never mirrored, so the arrow always points to the physical side asked for.
                Icon(if (direction == MotionDirection.LEFT) Icons.Rounded.West else Icons.Rounded.East,
                    contentDescription = if (direction == MotionDirection.LEFT) "Slide left" else "Slide right", modifier = Modifier.size(56.dp))
            }
        }
    }
}
