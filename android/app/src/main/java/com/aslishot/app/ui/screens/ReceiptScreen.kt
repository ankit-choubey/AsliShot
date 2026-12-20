package com.aslishot.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aslishot.app.AppContainer
import com.aslishot.app.capture.CaptureLog
import com.aslishot.app.verdict.Verdict
import com.aslishot.app.evidence.EvidenceVerifier
import com.aslishot.app.evidence.IntegrityCheck
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.KeyValue
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.QuietButton
import com.aslishot.app.ui.SecondaryButton
import com.aslishot.app.ui.StatusChip
import com.aslishot.app.ui.Tone
import com.aslishot.app.ui.shareFile
import com.aslishot.engine.Receipt
import com.aslishot.engine.Wire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import java.io.File
import java.text.DateFormat
import java.util.Date

private class Loaded(val receipt: Receipt, val images: List<Pair<String, ImageBitmap>>, val integrity: IntegrityCheck, val keyId: String?, val log: CaptureLog?, val verdict: Verdict?, val summary: String?)

/** Reviewer view of one saved package: real images, integrity under this phone's key, and every observation. */
@Composable
fun ReceiptScreen(container: AppContainer, claimId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val summary = remember(claimId) { container.claims.summary(claimId) }
    var confirmDelete by remember { mutableStateOf(false) }
    val loaded by produceState<Loaded?>(null, claimId) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val zip = container.claims.zipFile(claimId).readBytes()
                val entries = EvidenceVerifier.readEntries(zip)
                val receipt = Wire.json.decodeFromString<Receipt>(entries.getValue("receipt.json").toString(Charsets.UTF_8))
                val signer = container.signer.getOrNull()
                val integrity = if (signer != null) EvidenceVerifier.verify(zip, signer.publicKeyDer) else IntegrityCheck(false, "NO_TRUSTED_KEY")
                val names = listOf("main.jpg") + entries.keys.filter { it.startsWith("views/") }.sorted()
                val images = names.mapNotNull { n -> entries[n]?.let { b -> BitmapFactory.decodeByteArray(b, 0, b.size)?.let { n to it.asImageBitmap() } } }
                // Packages saved before the capture log existed simply have none.
                val log = entries["capture_log.json"]?.let { runCatching { CaptureLog.parse(it).lastOrNull() }.getOrNull() }
                val verdict = entries["verdict.json"]?.let { runCatching { Verdict.parse(it) }.getOrNull() }
                val summary = entries["case_summary.txt"]?.toString(Charsets.UTF_8)
                Loaded(receipt, images, integrity, signer?.keyId, log, verdict, summary)
            }.getOrNull()
        }
    }

    Page(title = "Evidence", onBack = onBack, bottomBar = {
        PrimaryButton("Share evidence package", {
            val target = File(container.shareDir, "$claimId.zip")
            container.claims.zipFile(claimId).copyTo(target, overwrite = true)
            shareFile(context, target, "application/zip", "Share evidence")
        }, icon = Icons.Rounded.Share)
        SecondaryButton("Share verification key", {
            container.signer.getOrNull()?.let { signer ->
                val target = File(container.shareDir, "aslishot-public-key.pem").apply { writeText(signer.publicKeyPem) }
                shareFile(context, target, "application/x-pem-file", "Share public key")
            }
        }, icon = Icons.Rounded.Key)
        QuietButton("Delete from this phone", { confirmDelete = true })
    }) {
        val data = loaded
        if (data == null) {
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Page
        }
        if (data.images.isNotEmpty()) {
            val pager = rememberPagerState { data.images.size }
            HorizontalPager(pager, Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(MaterialTheme.shapes.large)) { page ->
                Box {
                    Image(data.images[page].second, contentDescription = data.images[page].first, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f))
                    Surface(color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f), contentColor = MaterialTheme.colorScheme.inverseOnSurface, shape = CircleShape,
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        Text(if (page == 0) "Original photo" else "Extra view $page of ${data.images.size - 1}",
                            style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
            Text("Swipe to see the real extra views recorded during the move.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        data.verdict?.let { VerdictCard(it) }
        data.summary?.let { summary ->
            InfoCard {
                Text(summary, style = MaterialTheme.typography.bodyMedium)
                val context = LocalContext.current
                SecondaryButton("Share summary", { shareText(context, summary) })
            }
        }

        val valid = data.integrity.valid
        InfoCard(container = if (valid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(if (valid) Icons.Rounded.VerifiedUser else Icons.Rounded.GppBad, null, modifier = Modifier.size(32.dp),
                    tint = if (valid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                Column {
                    Text(if (valid) "Signature valid" else "Files changed or signature invalid", style = MaterialTheme.typography.titleMedium,
                        color = if (valid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                    Text(if (valid) "No file in this package changed since this phone signed it." else "Check: ${data.integrity.reason}",
                        style = MaterialTheme.typography.bodySmall, color = if (valid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        InfoCard {
            summary?.let { KeyValue("Captured", DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it.createdAtMs))) }
            KeyValue("Claim", data.receipt.claimId)
            KeyValue("Captures", data.receipt.sessionIds.size.toString())
            KeyValue("Outcome", data.verdict?.title ?: "Additional review recommended")
            KeyValue("Signer key", data.keyId?.take(16)?.plus("…") ?: "Unavailable")
            summary?.let { KeyValue("Key storage", it.signerLevel) }
            KeyValue("Config", data.receipt.configVersion)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip("Offline capture", Tone.NEUTRAL)
                StatusChip("Demo signer", Tone.NEUTRAL)
            }
        }

        data.log?.let {
            Text("How this capture was taken", style = MaterialTheme.typography.titleMedium)
            CaptureLogCard(it)
        }

        Text("Measurements", style = MaterialTheme.typography.titleMedium)
        ObservationList(data.receipt.observations)
        Text(data.receipt.limitations.joinToString(" "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.Delete, null) },
            title = { Text("Delete this evidence?") },
            text = { Text("The signed package will be removed from this phone. Copies you already shared are not affected.") },
            confirmButton = { TextButton(onClick = { container.claims.delete(claimId); confirmDelete = false; onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
