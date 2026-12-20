package com.aslishot.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aslishot.app.AppContainer
import com.aslishot.app.evidence.ClaimSummary
import com.aslishot.app.ui.IconBadge
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.QuietButton
import com.aslishot.app.ui.SecondaryButton
import com.aslishot.app.ui.StatusChip
import com.aslishot.app.ui.Tone
import com.aslishot.app.ui.WideLayout
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(container: AppContainer, claims: List<ClaimSummary>, onStart: () -> Unit, onOpen: (String) -> Unit, onDevice: () -> Unit, onLab: () -> Unit, onUpload: () -> Unit) {
    Page {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
            IconBadge(Icons.Rounded.Verified, container = MaterialTheme.colorScheme.primary, content = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("AsliShot", style = MaterialTheme.typography.headlineSmall)
                Text("Evidence camera", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        InfoCard(container = MaterialTheme.colorScheme.primaryContainer) {
            Text("Show the damage as it really is.", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "Take a short guided capture of a damaged item. The phone measures how it reacts to light and movement, then signs the evidence so any later edit can be detected.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            PrimaryButton("Start inspection", onStart, icon = Icons.Rounded.CameraAlt)
            SecondaryButton("Check an uploaded photo", onUpload)
        }

        Text("How it works", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
        WideLayout { wide ->
            val steps = listOf(
                Triple(Icons.Rounded.FlashOn, "Hold still", "The torch blinks a random pattern for about 3 seconds."),
                Triple(Icons.Rounded.SwapHoriz, "Slide sideways", "Follow the arrow and slide the phone a hand's width."),
                Triple(Icons.Rounded.TouchApp, "Mark the damage", "Tap the item, then draw boxes on the damage and a clean area."),
            )
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { steps.forEach { (i, t, d) -> Box(Modifier.weight(1f)) { StepRow(i, t, d) } } }
            else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { steps.forEach { (i, t, d) -> StepRow(i, t, d) } }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip("Works offline", Tone.NEUTRAL, Icons.Rounded.WifiOff)
            StatusChip("Signed on device", Tone.NEUTRAL, Icons.Rounded.Lock)
        }

        Text("Saved evidence", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        if (claims.isEmpty()) {
            InfoCard(container = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text("Nothing saved yet", style = MaterialTheme.typography.titleSmall)
                Text("Your signed evidence appears here. It stays on this phone until you choose to share it.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            InfoCard(container = MaterialTheme.colorScheme.surface) {
                claims.forEachIndexed { index, claim ->
                    ClaimRow(container, claim) { onOpen(claim.claimId) }
                    if (index != claims.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { QuietButton("Device check", onDevice) }
            Box(Modifier.weight(1f)) { QuietButton("Lab tools", onLab) }
        }
    }
}

@Composable
private fun StepRow(icon: ImageVector, title: String, detail: String) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, size = 40.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ClaimRow(container: AppContainer, claim: ClaimSummary, onClick: () -> Unit) {
    val thumb = remember(claim.claimId) {
        runCatching { BitmapFactory.decodeFile(container.claims.thumbnail(claim.claimId).path)?.asImageBitmap() }.getOrNull()
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))) {
            if (thumb != null) Image(thumb, contentDescription = "Evidence photo", contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp))
            else Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(56.dp)) {}
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(claim.createdAtMs)), style = MaterialTheme.typography.titleSmall)
            Text("${claim.supportedChecks} of ${claim.totalChecks} checks measured · ${claim.attempts} capture${if (claim.attempts > 1) "s" else ""}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

