package com.aslishot.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aslishot.app.AppContainer
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.QuietButton
import com.aslishot.app.ui.SecondaryButton
import com.aslishot.app.ui.shareFile
import com.aslishot.app.upload.AiMarker
import com.aslishot.app.upload.PhotoInspector
import com.aslishot.app.upload.UploadViewModel
import java.io.File

/** Checks a photo someone already has: what the file says about itself and whether it was seen before. */
@Composable
fun UploadScreen(container: AppContainer, onBack: () -> Unit, vm: UploadViewModel = viewModel()) {
    val context = LocalContext.current
    val ui by vm.ui.collectAsState()
    // OpenDocument hands over the original file, so its metadata is still inside.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::check) }

    Page(title = "Check a photo", onBack = onBack, bottomBar = {
        PrimaryButton(if (ui.result == null) "Choose a photo" else "Choose another photo", { picker.launch(arrayOf("image/*")) },
            icon = Icons.Rounded.CameraAlt, enabled = !ui.busy)
        ui.result?.let { result ->
            SecondaryButton("Share report", {
                val target = File(container.shareDir, "aslishot-photo-check.txt").apply { writeText(result.report) }
                shareFile(context, target, "text/plain", "Share report")
            }, icon = Icons.Rounded.Share)
        }
        QuietButton("Forget earlier photos", vm::clearHistory)
    }) {
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (ui.busy) Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        val result = ui.result
        if (result == null) {
            InfoCard(container = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text("What this checks", style = MaterialTheme.typography.titleSmall)
                Text("Whether the file says AI made or changed it, which camera saved it, and whether this phone has checked it before. A small detector also gives an experimental AI score. " +
                    "It cannot prove a photo is real. Nothing is uploaded.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Page
        }

        val findings = result.findings
        val colours = MaterialTheme.colorScheme
        val (background, text) = when {
            findings.marker != AiMarker.NONE -> colours.errorContainer to colours.onErrorContainer
            findings.earlier != null || PhotoInspector.leansAi(findings) -> colours.tertiaryContainer to colours.onTertiaryContainer
            else -> colours.secondaryContainer to colours.onSecondaryContainer
        }
        InfoCard(container = background) {
            Text(PhotoInspector.headline(findings), style = MaterialTheme.typography.titleLarge, color = text)
            PhotoInspector.details(findings).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = text) }
        }
        Image(result.preview.asImageBitmap(), contentDescription = result.name, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().aspectRatio(result.preview.width.toFloat() / result.preview.height).clip(MaterialTheme.shapes.large))
        Text("${result.name} · SHA-256 ${findings.sha256.take(16)}…", style = MaterialTheme.typography.bodySmall, color = colours.onSurfaceVariant)
    }
}
