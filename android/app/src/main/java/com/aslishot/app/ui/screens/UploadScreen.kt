package com.aslishot.app.ui.screens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.LinearProgressIndicator
import com.aslishot.app.ui.Appear
import com.aslishot.app.ui.KeyValue
import com.aslishot.app.ui.popIn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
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
        PrimaryButton(if (ui.result == null) "Choose a photo" else "Choose another", { picker.launch(arrayOf("image/*")) },
            icon = Icons.Rounded.Image, enabled = !ui.busy)
        ui.result?.let { result ->
            SecondaryButton("Share report", {
                val target = File(container.shareDir, "aslishot-photo-check.txt").apply { writeText(result.report) }
                shareFile(context, target, "text/plain", "Share report")
            }, icon = Icons.Rounded.Share)
        }
    }) {
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
        val result = ui.result
        if (result == null) {
            Appear(0) {
                Text("Was it made by AI?", style = MaterialTheme.typography.headlineMedium)
                Text("Pick a photo and we'll look for signs that AI made or changed it, and whether it was checked here before.",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            }
            Appear(1) {
                Text("No sign found doesn't mean a photo is real. Nothing leaves your phone.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        InfoCard(container = background, modifier = Modifier.popIn(findings.sha256)) {
            Text(PhotoInspector.headline(findings), style = MaterialTheme.typography.headlineSmall, color = text)
            PhotoInspector.details(findings).firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = text) }
        }
        Image(result.preview.asImageBitmap(), contentDescription = result.name, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().aspectRatio(result.preview.width.toFloat() / result.preview.height).clip(MaterialTheme.shapes.large))
        Expander("Details") {
            InfoCard {
                PhotoInspector.details(findings).drop(1).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                KeyValue("File", result.name)
                KeyValue("SHA-256", findings.sha256.take(16) + "…")
            }
            QuietButton("Forget earlier photos", vm::clearHistory)
        }
    }
}
