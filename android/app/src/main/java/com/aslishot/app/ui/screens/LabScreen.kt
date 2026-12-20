package com.aslishot.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aslishot.app.AppContainer
import com.aslishot.app.lab.LabExporter
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.shareFile
import java.io.File

/** Team-only tools: raw session export for Ankit's Python lab (calibration, parity, diagnosis). */
@Composable
fun LabScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(container.labExportEnabled) }
    val exports = remember { listExports(container.labExportDir) }
    Page(title = "Lab tools", onBack = onBack) {
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Save raw sessions", style = MaterialTheme.typography.titleSmall)
                    Text("Each saved inspection also writes its frames, masks and sensor logs (about 30 MB) for the Python lab.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it; container.labExportEnabled = it })
            }
        }
        InfoCard(container = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text("Copy to a laptop", style = MaterialTheme.typography.titleSmall)
            Text("adb pull /sdcard/Android/data/${context.packageName}/files/exports", style = MaterialTheme.typography.bodySmall)
            Text("Then, from lab/: python -m aslishot_lab.cli probe-session <folder>", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Exported sessions (${exports.size})", style = MaterialTheme.typography.titleMedium)
        if (exports.isEmpty()) {
            Text("None yet. Turn on \"Save raw sessions\" and save an inspection.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else InfoCard {
            exports.forEachIndexed { index, folder ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(folder.name.take(18) + "…", style = MaterialTheme.typography.titleSmall)
                        Text("%.1f MB".format(folder.walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1e6), style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = {
                        val zip = LabExporter.zip(folder, File(container.shareDir, folder.name + ".zip"))
                        shareFile(context, zip, "application/zip", "Share raw session")
                    }) { Icon(Icons.Rounded.Share, contentDescription = "Share session") }
                }
                if (index != exports.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        Text("Raw sessions contain camera frames. Share them only with the team.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun listExports(root: File): List<File> =
    (root.listFiles() ?: emptyArray()).filter { it.isDirectory && !it.name.endsWith(".partial") }.sortedByDescending { it.lastModified() }
