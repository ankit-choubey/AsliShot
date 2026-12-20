package com.aslishot.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aslishot.app.AppContainer
import com.aslishot.app.capture.CaptureLog
import com.aslishot.app.ui.IconBadge
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.InspectionViewModel
import com.aslishot.app.ui.KeyValue
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.QuietButton
import com.aslishot.app.ui.SecondaryButton
import com.aslishot.app.ui.Stage
import com.aslishot.app.ui.StatusChip
import com.aslishot.app.ui.Texts
import com.aslishot.app.ui.Tone
import com.aslishot.app.verdict.Verdict
import com.aslishot.app.verdict.VerdictLevel
import com.aslishot.app.verdict.VerdictRules
import com.aslishot.engine.Observation

/** Hosts one inspection: consent → capture → mark → analyse → result → saved. */
@Composable
fun InspectScreen(container: AppContainer, vm: InspectionViewModel, onExit: () -> Unit, onOpenReceipt: (String) -> Unit) {
    val ui by vm.ui.collectAsState()
    val exit = { vm.reset(); onExit() }
    BackHandler(enabled = ui.stage == Stage.RESULT) { exit() }
    when (ui.stage) {
        Stage.CONSENT -> ConsentContent(ui.useTorch, vm::setTorch, vm::acceptConsent, exit)
        Stage.CAPTURE -> CaptureContent(container, vm, exit)
        Stage.MARK -> MarkContent(vm, exit)
        Stage.ANALYZING -> BusyContent("Analysing", "Measuring light response, movement and image quality on this phone. Nothing is uploaded.")
        Stage.RESULT -> ResultContent(vm, container.config.maxRotationDeg.toDouble(), exit)
        Stage.SAVING -> BusyContent("Signing evidence", "Creating the evidence package and signing it with this phone's secure key.")
        Stage.SAVED -> SavedContent(ui.savedClaimId, onView = { id -> vm.reset(); onOpenReceipt(id) }, onNew = { vm.reset(); vm.acceptConsent() }, onHome = exit)
    }
}

@Composable
private fun ConsentContent(useTorch: Boolean, setTorch: (Boolean) -> Unit, onContinue: () -> Unit, onExit: () -> Unit) {
    Page(title = "Before you start", onBack = onExit, bottomBar = {
        PrimaryButton("Continue", onContinue, icon = Icons.Rounded.CameraAlt)
        QuietButton("Not now", onExit)
    }) {
        Text("A guided capture takes about 6 seconds.", style = MaterialTheme.typography.headlineSmall)
        InfoCard {
            ConsentRow(Icons.Rounded.CameraAlt, "Camera", "Records short frames of the item while you hold the phone.")
            ConsentRow(Icons.Rounded.FlashOn, "Torch", "Blinks a random pattern at normal brightness. Don't point it at anyone's eyes.")
            ConsentRow(Icons.Rounded.Sensors, "Motion sensors", "Check that the phone slid sideways as asked.")
            ConsentRow(Icons.Rounded.Lock, "Stays on this phone", "Evidence is signed and saved privately. It leaves only if you share it.")
        }
        InfoCard(container = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Use the light test", style = MaterialTheme.typography.titleSmall)
                    Text("Turn off if the torch is uncomfortable. Fewer checks will be measured.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = useTorch, onCheckedChange = setTorch)
            }
        }
        Text("Safety: never touch broken glass, sharp edges, hot items or spoiled food for a photo.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ConsentRow(icon: ImageVector, title: String, detail: String) {
    Row(verticalAlignment = Alignment.Top) {
        IconBadge(icon, size = 36.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BusyContent(title: String, detail: String) {
    Page {
        Box(Modifier.fillMaxWidth().padding(top = 120.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(Modifier.size(56.dp), strokeWidth = 5.dp)
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ResultContent(vm: InspectionViewModel, turnLimitDeg: Double, onExit: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val attempt = ui.attempts.lastOrNull() ?: return
    val observations = attempt.result.observations
    val measured = observations.count(Texts::measured)
    Page(title = "Capture result", onBack = onExit, bottomBar = {
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (!ui.aiBusy) PrimaryButton("Sign & save evidence", vm::save, icon = Icons.Rounded.Verified)
        QuietButton("Discard", onExit)
    }) {
        val verdict = remember(attempt) { VerdictRules.decide(observations) }
        VerdictCard(verdict)

        ui.recovery?.takeIf { !ui.aiBusy }?.let { action ->
            InfoCard(container = MaterialTheme.colorScheme.tertiaryContainer) {
                Text("One more try could help", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(Texts.action(action), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                SecondaryButton("Capture once more", vm::retry, icon = Icons.Rounded.Refresh)
            }
        }

        ReturnRequestCard(ui, verdict, vm)

        var showDetails by rememberSaveable { mutableStateOf(false) }
        SecondaryButton(if (showDetails) "Hide measurements" else "Show how this was measured", { showDetails = !showDetails })
        if (!showDetails) return@Page

        InfoCard(container = MaterialTheme.colorScheme.secondaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Shield, container = MaterialTheme.colorScheme.secondary, content = MaterialTheme.colorScheme.onSecondary)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Evidence captured", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("$measured of ${observations.size} checks measured", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.15f))
            if (ui.attempts.size > 1) Text("Includes ${ui.attempts.size} captures.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }

        Text("How this capture was taken", style = MaterialTheme.typography.titleMedium)
        CaptureLogCard(remember(attempt) { CaptureLog.of(attempt.recording, turnLimitDeg) })

        Text("What was measured", style = MaterialTheme.typography.titleMedium)
        ObservationList(observations)
    }
}

@Composable
fun VerdictCard(verdict: Verdict) {
    val colours = MaterialTheme.colorScheme
    val (background, text) = when (verdict.level) {
        VerdictLevel.FLAGGED -> colours.errorContainer to colours.onErrorContainer
        VerdictLevel.SUSPICIOUS, VerdictLevel.RETAKE -> colours.tertiaryContainer to colours.onTertiaryContainer
        VerdictLevel.NO_ISSUES -> colours.primaryContainer to colours.onPrimaryContainer
    }
    InfoCard(container = background) {
        Text(verdict.title, style = MaterialTheme.typography.titleLarge, color = text)
        verdict.reasons.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = text) }
        Text(Verdict.NOTE, style = MaterialTheme.typography.bodySmall, color = text)
    }
}

@Composable
fun CaptureLogCard(log: CaptureLog) {
    InfoCard { log.rows().forEach { (label, value) -> KeyValue(label, value) } }
}

@Composable
fun ObservationList(observations: List<Observation>) {
    InfoCard {
        observations.forEachIndexed { index, o ->
            ObservationRow(o)
            if (index != observations.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun ObservationRow(o: Observation) {
    val ok = Texts.measured(o)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Texts.title(o), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            StatusChip(if (ok) "Measured" else "Not measured", if (ok) Tone.MEASURED else Tone.ATTENTION)
        }
        if (!ok) Text(o.reasonCodes.joinToString(" · ") { Texts.reason(it) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val metrics = Texts.keyMetrics(o)
        if (metrics.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                metrics.forEach { (k, v) ->
                    Column {
                        Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedContent(claimId: String?, onView: (String) -> Unit, onNew: () -> Unit, onHome: () -> Unit) {
    Page(bottomBar = {
        if (claimId != null) PrimaryButton("View & share evidence", { onView(claimId) }, icon = Icons.Rounded.Verified)
        SecondaryButton("New inspection", onNew, icon = Icons.Rounded.CameraAlt)
        QuietButton("Home", onHome)
    }) {
        Column(Modifier.fillMaxSize().padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
            Text("Evidence signed and saved", style = MaterialTheme.typography.headlineSmall)
            Text("The package is stored privately on this phone. Any change to its files will be detected.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
    }
}

