package com.aslishot.app.ui.screens

import com.aslishot.app.ai.AiReview
import com.aslishot.app.ui.Appear
import com.aslishot.app.verdict.CaptureChecks
import com.aslishot.app.verdict.Headlines
import com.aslishot.app.verdict.VerdictLevel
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
import com.aslishot.app.ui.shareFile
import com.aslishot.engine.Receipt
import com.aslishot.engine.Wire
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import java.io.File
import java.text.DateFormat
import java.util.Date

private class Loaded(val receipt: Receipt, val images: List<Pair<String, ImageBitmap>>, val integrity: IntegrityCheck, val keyId: String?, val log: CaptureLog?, val verdict: Verdict?, val summary: String?, val review: AiReview?)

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
                val review = entries["ai_review.json"]?.let { runCatching { AiReview.parse(it) }.getOrNull() }
                Loaded(receipt, images, integrity, signer?.keyId, log, verdict, summary, review)
            }.getOrNull()
        }
    }

    Page(title = summary?.item?.ifBlank { null } ?: "Your report", onBack = onBack, bottomBar = {
        PrimaryButton("Share report", {
            val target = File(container.shareDir, "$claimId.zip")
            container.claims.zipFile(claimId).copyTo(target, overwrite = true)
            shareFile(context, target, "application/zip", "Share report")
        }, icon = Icons.Rounded.Share)
        QuietButton("Delete", { confirmDelete = true })
    }) {
        val data = loaded
        if (data == null) {
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Page
        }
        val last = data.receipt.sessionIds.lastOrNull().orEmpty()
        val checks = CaptureChecks.of(data.receipt.observations.filter { it.id.startsWith(last) })
        val partly = data.verdict?.level == VerdictLevel.RETAKE
        data.verdict?.let { Appear(0) { if (partly) ChecklistCard(checks) else HeadlineCard(Headlines.of(it.level, data.review)) } }
        if (data.images.isNotEmpty()) Appear(1) {
            val pager = rememberPagerState { data.images.size }
            HorizontalPager(pager, Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(MaterialTheme.shapes.large), pageSpacing = 12.dp) { page ->
                Image(data.images[page].second, contentDescription = "Photo ${page + 1}", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(MaterialTheme.shapes.large))
            }
            Text("${pager.currentPage + 1} of ${data.images.size} · swipe for more", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
        data.review?.let { review ->
            Appear(2) {
                Text("What the AI sees", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(review.seen, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (!partly) Appear(3) { ChecklistCard(checks) }
        val valid = data.integrity.valid
        Appear(3) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(if (valid) Icons.Rounded.VerifiedUser else Icons.Rounded.GppBad, null,
                    tint = if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Text(if (valid) "Unchanged since you saved it" else "This report has been changed (${data.integrity.reason})",
                    style = MaterialTheme.typography.titleSmall)
            }
        }

        Expander("Details") {
            data.summary?.let { text ->
                InfoCard {
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                    SecondaryButton("Share summary", { shareText(context, text) })
                }
            }
            InfoCard {
                summary?.let { KeyValue("Saved", DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it.createdAtMs))) }
                KeyValue("Report ID", data.receipt.claimId)
                KeyValue("Captures", data.receipt.sessionIds.size.toString())
                KeyValue("Signer key", data.keyId?.take(16)?.plus("…") ?: "Unavailable")
                summary?.let { KeyValue("Key storage", it.signerLevel) }
                KeyValue("Config", data.receipt.configVersion)
                SecondaryButton("Share verification key", {
                    container.signer.getOrNull()?.let { signer ->
                        val target = File(container.shareDir, "aslishot-public-key.pem").apply { writeText(signer.publicKeyPem) }
                        shareFile(context, target, "application/x-pem-file", "Share public key")
                    }
                }, icon = Icons.Rounded.Key)
            }
            data.log?.let { CaptureLogCard(it) }
            ObservationList(data.receipt.observations)
            Text(data.receipt.limitations.joinToString(" "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.Delete, null) },
            title = { Text("Delete this report?") },
            text = { Text("It will be removed from this phone. Copies you already shared stay where they are.") },
            confirmButton = { TextButton(onClick = { container.claims.delete(claimId); confirmDelete = false; onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
