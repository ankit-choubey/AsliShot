package com.aslishot.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aslishot.app.capture.PixelRect
import com.aslishot.app.ui.InspectionViewModel
import com.aslishot.app.ui.MarkStep
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.SecondaryButton
import com.aslishot.app.ui.StatusChip
import com.aslishot.app.ui.Tone
import com.aslishot.engine.GrayImage

private val DamageColor = Color(0xFFFFB020)
private val CleanColor = Color(0xFF4FC3F7)

@Composable
fun MarkContent(vm: InspectionViewModel, onExit: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val anchor = ui.anchor ?: return
    val frame = ui.frameSize ?: return
    val mark = ui.mark
    val primary = MaterialTheme.colorScheme.primary
    val itemOverlay = remember(mark.objectMask, primary) { mark.objectMask?.let { maskOverlay(it, primary) } }
    val photo = remember(anchor) { anchor.asImageBitmap() }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    val tapMode = mark.step == MarkStep.ITEM && !mark.manualObject

    val (title, hint) = when (mark.step) {
        MarkStep.ITEM -> "Step 1 · The item" to if (tapMode) "Tap the damaged item. It will be outlined automatically." else "Draw a box around the whole item."
        MarkStep.DAMAGE -> "Step 2 · The damage" to "Draw a box tightly over the damaged part."
        MarkStep.CLEAN -> "Step 3 · A clean area (optional)" to "Draw a box on an undamaged part of the same surface, close to the damage."
    }

    Page(title = "Mark the photo", onBack = { if (mark.step == MarkStep.ITEM) onExit() else vm.backMarkStep() }, bottomBar = {
        mark.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        when (mark.step) {
            MarkStep.ITEM, MarkStep.DAMAGE -> PrimaryButton(if (mark.detailWarned) "Continue anyway" else "Next", vm::nextMarkStep, icon = Icons.AutoMirrored.Rounded.ArrowForward, enabled = !mark.busy)
            MarkStep.CLEAN -> PrimaryButton(if (mark.clean == null) "Analyse without clean area" else "Analyse", vm::analyze, icon = Icons.Rounded.Analytics)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                if (mark.step == MarkStep.ITEM && !mark.manualObject) SecondaryButton("Draw box", vm::switchToManualItem, icon = Icons.Rounded.CropFree)
                else SecondaryButton("Clear", vm::clearCurrent)
            }
            Box(Modifier.weight(1f)) { SecondaryButton("Capture again", vm::recapture, icon = Icons.Rounded.Refresh) }
        }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepPill("Item", mark.step == MarkStep.ITEM, mark.objectMask != null)
            StepPill("Damage", mark.step == MarkStep.DAMAGE, mark.damage != null)
            StepPill("Clean area", mark.step == MarkStep.CLEAN, mark.clean != null)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Keep the whole photo visible on short screens and in landscape.
            val ratio = frame.width.toFloat() / frame.height
            val boxWidth = minOf(maxWidth, 560.dp * ratio)
            Box(
                Modifier.width(boxWidth).height(boxWidth / ratio)
                    .clip(MaterialTheme.shapes.large)
                    .pointerInput(mark.step, tapMode) {
                        val scale = this.size.width / frame.width.toFloat()
                        fun toPixel(o: Offset) = Pair((o.x / scale).toInt().coerceIn(0, frame.width - 1), (o.y / scale).toInt().coerceIn(0, frame.height - 1))
                        if (tapMode) {
                            detectTapGestures { o -> val (x, y) = toPixel(o); vm.tapItem(x, y) }
                        } else {
                            detectDragGestures(
                                onDragStart = { dragStart = it; dragEnd = it },
                                onDrag = { change, _ -> dragEnd = change.position },
                                onDragEnd = {
                                    val s = dragStart; val e = dragEnd
                                    if (s != null && e != null) {
                                        val (x1, y1) = toPixel(s); val (x2, y2) = toPixel(e)
                                        vm.setRect(PixelRect.fromCorners(x1, y1, x2 + 1, y2 + 1))
                                    }
                                    dragStart = null; dragEnd = null
                                },
                                onDragCancel = { dragStart = null; dragEnd = null },
                            )
                        }
                    },
            ) {
                Image(photo, contentDescription = "Captured photo", contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                itemOverlay?.let { Image(it, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
                Canvas(Modifier.fillMaxSize()) {
                    val scale = this.size.width / frame.width
                    mark.objectRect?.let { drawPixelRect(it, scale, primary, filled = false) }
                    mark.damage?.let { drawPixelRect(it, scale, DamageColor, filled = true) }
                    mark.clean?.let { drawPixelRect(it, scale, CleanColor, filled = true) }
                    val s = dragStart; val e = dragEnd
                    if (s != null && e != null) {
                        val color = when (mark.step) { MarkStep.ITEM -> primary; MarkStep.DAMAGE -> DamageColor; MarkStep.CLEAN -> CleanColor }
                        drawRect(color, Offset(minOf(s.x, e.x), minOf(s.y, e.y)), Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)), style = Stroke(3.dp.toPx()))
                    }
                }
                if (mark.busy) {
                    Surface(color = Color.Black.copy(alpha = 0.35f), modifier = Modifier.fillMaxSize()) {
                        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White, modifier = Modifier.size(40.dp)) }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip("Item", if (mark.objectMask != null) Tone.MEASURED else Tone.NEUTRAL)
            StatusChip("Damage", if (mark.damage != null) Tone.ATTENTION else Tone.NEUTRAL)
            StatusChip("Clean area", if (mark.clean != null) Tone.MEASURED else Tone.NEUTRAL)
        }
    }
}

@Composable
private fun StepPill(label: String, current: Boolean, done: Boolean) {
    StatusChip(label, when { current -> Tone.ATTENTION; done -> Tone.MEASURED; else -> Tone.NEUTRAL })
}

private fun DrawScope.drawPixelRect(rect: PixelRect, scale: Float, color: Color, filled: Boolean) {
    val topLeft = Offset(rect.left * scale, rect.top * scale)
    val box = Size(rect.width * scale, rect.height * scale)
    if (filled) drawRect(color.copy(alpha = 0.22f), topLeft, box)
    drawRect(color, topLeft, box, style = Stroke(3.dp.toPx()))
}

/** Semi-transparent tint over the outlined item. */
private fun maskOverlay(mask: GrayImage, color: Color): ImageBitmap {
    val tint = color.copy(alpha = 0.38f).toArgb()
    val pixels = IntArray(mask.size.pixels) { i -> if (mask[i] != 0) tint else 0 }
    return Bitmap.createBitmap(pixels, mask.size.width, mask.size.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}
