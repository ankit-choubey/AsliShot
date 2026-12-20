package com.aslishot.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.aslishot.app.AppContainer
import com.aslishot.app.evidence.ClaimSummary
import com.aslishot.app.ui.Appear
import com.aslishot.app.ui.IconBadge
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.QuietButton
import com.aslishot.app.ui.pressScale
import com.aslishot.app.ui.rememberTick
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun HomeScreen(container: AppContainer, claims: List<ClaimSummary>?, onStart: () -> Unit, onOpen: (String) -> Unit, onDevice: () -> Unit, onLab: () -> Unit, onUpload: () -> Unit) {
    var name by remember { mutableStateOf(container.userName) }
    var editing by remember { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    Page {
        Appear(0) { Greeting(name) { editing = true } }
        Appear(1) { Hero(onStart) }
        Appear(2) { ActionRow(Icons.Rounded.Image, "Check a photo", "Already have one? Check it here.", onUpload) }

        Appear(3) {
            Text("Your reports", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp, bottom = 12.dp))
            if (claims == null) Unit
            else if (claims.isEmpty()) {
                Text("Nothing here yet. Your saved reports will show up in this spot.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else InfoCard(modifier = Modifier.animateContentSize()) {
                // Only the latest few, so the rest of the page stays within reach.
                val shown = if (showAll) claims else claims.take(3)
                shown.forEachIndexed { index, claim ->
                    ClaimRow(container, claim) { onOpen(claim.claimId) }
                    if (index != shown.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                if (claims.size > 3) QuietButton(if (showAll) "Show less" else "See all ${claims.size}", { showAll = !showAll })
            }
        }

        Appear(4) {
            Text("How it works", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp, bottom = 12.dp))
            InfoCard {
                Step(Icons.Rounded.FlashOn, "Hold still", "The torch blinks for a moment.")
                Step(Icons.Rounded.SwapHoriz, "Slide", "Move your phone a hand's width.")
                Step(Icons.Rounded.TouchApp, "Mark", "Tap the item and box the problem.")
            }
        }

        Appear(5) {
            Text("Details", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp, bottom = 12.dp))
            InfoCard(container = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text("Everything runs on your phone. No internet needed.", style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Model("Gemma 4 E2B", "Reads the photo and your complaint")
                Model("MediaPipe MagicTouch", "Outlines the item you tap")
                Model("imdet PE-Core Small", "Looks for AI-made uploads")
                Model("OpenCV 4.12", "Measures movement and torch light")
            }
            Row(Modifier.padding(top = 8.dp)) {
                Box(Modifier.weight(1f)) { QuietButton("Device check", onDevice) }
                Box(Modifier.weight(1f)) { QuietButton("Lab tools", onLab) }
            }
        }
    }

    if (editing) NameDialog(name, onDismiss = { editing = false }) { name = it; container.userName = it; editing = false }
}

@Composable
private fun Greeting(name: String, onEdit: () -> Unit) {
    val hello = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(hello, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name.ifBlank { "AsliShot" }, style = MaterialTheme.typography.headlineMedium)
        }
        Surface(onClick = onEdit, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(52.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (name.isBlank()) Icon(Icons.Rounded.Person, contentDescription = "Add your name")
                else Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun NameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What should we call you?") },
        text = {
            OutlinedTextField(text, { text = it.take(24) }, singleLine = true, label = { Text("Your name") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        },
        confirmButton = { TextButton(onClick = { onSave(text.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Hero(onStart: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    val float by rememberInfiniteTransition(label = "float").animateFloat(-4f, 4f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "y")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(colours.primaryContainer, colours.secondaryContainer)))
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(color = colours.primary, contentColor = colours.onPrimary, shape = CircleShape,
            modifier = Modifier.size(56.dp).graphicsLayer { translationY = float * density }) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Verified, null, Modifier.size(30.dp)) }
        }
        Text("Something wrong with your order?", style = MaterialTheme.typography.headlineMedium, color = colours.onPrimaryContainer)
        Text("Show it to your camera. It takes a few seconds.", style = MaterialTheme.typography.bodyLarge, color = colours.onPrimaryContainer)
        Spacer(Modifier.height(4.dp))
        PrimaryButton("Report a problem", onStart, icon = Icons.Rounded.CameraAlt)
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val tick = rememberTick()
    Surface(onClick = { tick(); onClick() }, interactionSource = source, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().pressScale(source)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Step(icon: ImageVector, title: String, detail: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, size = 40.dp)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Model(name: String, job: String) {
    Column {
        Text(name, style = MaterialTheme.typography.titleSmall)
        Text(job, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ClaimRow(container: AppContainer, claim: ClaimSummary, onClick: () -> Unit) {
    val thumb = remember(claim.claimId) {
        runCatching { BitmapFactory.decodeFile(container.claims.thumbnail(claim.claimId).path)?.asImageBitmap() }.getOrNull()
    }
    val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(claim.createdAtMs))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            if (thumb != null) Image(thumb, contentDescription = "Report photo", contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(claim.item.ifBlank { "Report" }, style = MaterialTheme.typography.titleSmall)
            if (claim.headline.isNotBlank()) Text(claim.headline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
