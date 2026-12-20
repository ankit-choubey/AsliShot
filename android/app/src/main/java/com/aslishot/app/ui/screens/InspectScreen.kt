package com.aslishot.app.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.aslishot.app.AppContainer
import com.aslishot.app.ai.CaseReport
import com.aslishot.app.ai.ClaimKind
import com.aslishot.app.capture.CaptureLog
import com.aslishot.app.ui.Appear
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.InspectionViewModel
import com.aslishot.app.ui.KeyValue
import com.aslishot.app.ui.MarkStep
import com.aslishot.app.ui.Page
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.QuietButton
import com.aslishot.app.ui.SecondaryButton
import com.aslishot.app.ui.Stage
import com.aslishot.app.ui.StatusChip
import com.aslishot.app.ui.Texts
import com.aslishot.app.ui.Tone
import com.aslishot.app.ui.popIn
import com.aslishot.app.ui.pressScale
import com.aslishot.app.ui.rememberTick
import com.aslishot.app.verdict.CaptureCheck
import com.aslishot.app.verdict.CaptureChecks
import com.aslishot.app.verdict.Headline
import com.aslishot.app.verdict.HeadlineTone
import com.aslishot.app.verdict.Headlines
import com.aslishot.app.verdict.Verdict
import com.aslishot.app.verdict.VerdictLevel
import com.aslishot.app.verdict.VerdictRules
import com.aslishot.engine.Observation

/** One report: say what is wrong → capture → mark → check → result → saved. */
@Composable
fun InspectScreen(container: AppContainer, vm: InspectionViewModel, onExit: () -> Unit, onOpenReceipt: (String) -> Unit) {
    val ui by vm.ui.collectAsState()
    val exit = { vm.reset(); onExit() }
    // Leaving while the photo is being read would let the next capture run at the same time.
    BackHandler(enabled = ui.stage == Stage.RESULT) { if (!ui.aiBusy) exit() }
    // Back steps back through the report instead of throwing it away.
    BackHandler(enabled = ui.stage == Stage.CAPTURE) { vm.backToDetails() }
    BackHandler(enabled = ui.stage == Stage.MARK) { if (ui.mark.step == MarkStep.ITEM) vm.recapture() else vm.backMarkStep() }
    // The camera screen is left out of the animation so it is never bound twice.
    if (ui.stage == Stage.CAPTURE) {
        CaptureContent(container, vm, vm::backToDetails)
        return
    }
    AnimatedContent(
        targetState = ui.stage,
        transitionSpec = { (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 10 }) togetherWith fadeOut(tween(120)) },
        label = "stage",
    ) { stage ->
        when (stage) {
            Stage.CONSENT -> DetailsContent(vm, exit)
            Stage.CAPTURE -> Unit
            Stage.MARK -> MarkContent(vm, vm::recapture)
            Stage.ANALYZING -> BusyContent("Checking your item", "This takes a few seconds.")
            Stage.RESULT -> ResultContent(vm, container.config.maxRotationDeg.toDouble(), exit)
            Stage.SAVING -> BusyContent("Saving your report", "Locking it so later changes show up.")
            Stage.SAVED -> SavedContent(ui.savedClaimId, onView = { id -> vm.reset(); onOpenReceipt(id) }, onNew = vm::reset, onHome = exit)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsContent(vm: InspectionViewModel, onExit: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val wrongItem = ui.claimKind == ClaimKind.WRONG_ITEM
    val ready = !wrongItem || ui.item.isNotBlank()
    Page(title = "Report a problem", onBack = onExit, bottomBar = {
        if (!ready) Text("Tell us what you ordered to continue.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        PrimaryButton("Open camera", {
            vm.acceptConsent()
        }, icon = Icons.Rounded.CameraAlt, enabled = ready)
    }) {
        Appear(0) { Text("What's wrong with it?", style = MaterialTheme.typography.headlineMedium) }
        Appear(1) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ChoiceCard(Icons.Rounded.BrokenImage, "Broken or damaged", !wrongItem, Modifier.weight(1f)) { vm.setClaimKind(ClaimKind.DAMAGE) }
                ChoiceCard(Icons.Rounded.SwapHoriz, "Wrong item or colour", wrongItem, Modifier.weight(1f)) { vm.setClaimKind(ClaimKind.WRONG_ITEM) }
            }
        }
        Appear(2) {
            OutlinedTextField(
                ui.item, vm::setItem, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
                label = { Text(if (wrongItem) "What did you order? Add the colour" else "What did you order?") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        if (!wrongItem) Appear(3) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Broken", "Cracked", "Torn", "A part is missing").forEach { word ->
                    FilterChip(ui.complaint == word, { vm.setComplaint(if (ui.complaint == word) "" else word) }, { Text(word) }, shape = CircleShape)
                }
            }
            OutlinedTextField(
                ui.complaint, vm::setComplaint, Modifier.fillMaxWidth().padding(top = 8.dp), shape = MaterialTheme.shapes.medium,
                label = { Text("Describe it (optional)") }, minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
        Appear(4) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Use the torch", style = MaterialTheme.typography.titleSmall)
                    Text("It blinks for 3 seconds. Keep it away from eyes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = ui.useTorch, onCheckedChange = vm::setTorch)
            }
        }
        Appear(5) {
            Text("Your photos stay on this phone until you share them. Don't handle sharp or broken glass to take one.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ChoiceCard(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val tick = rememberTick()
    val colours = MaterialTheme.colorScheme
    val background by animateColorAsState(if (selected) colours.primaryContainer else colours.surface, label = "choice")
    val edge by animateColorAsState(if (selected) colours.primary else colours.outlineVariant, label = "edge")
    Surface(
        onClick = { tick(); onClick() }, interactionSource = source, color = background, shape = MaterialTheme.shapes.large,
        border = BorderStroke(if (selected) 2.dp else 1.dp, edge), modifier = modifier.pressScale(source).heightIn(min = 132.dp),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, Modifier.size(32.dp), tint = if (selected) colours.primary else colours.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun BusyContent(title: String, detail: String) {
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(0.9f, 1.12f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "scale")
    Page {
        Column(Modifier.fillMaxWidth().padding(top = 160.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape,
                    modifier = Modifier.size(120.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }) {}
                CircularProgressIndicator(Modifier.size(56.dp), strokeWidth = 5.dp)
            }
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The one answer, large, with an icon that pops in. */
@Composable
fun HeadlineCard(headline: Headline) {
    val colours = MaterialTheme.colorScheme
    val (background, content) = when (headline.tone) {
        HeadlineTone.GOOD -> colours.primaryContainer to colours.onPrimaryContainer
        HeadlineTone.WARN -> colours.tertiaryContainer to colours.onTertiaryContainer
        HeadlineTone.BAD -> colours.errorContainer to colours.onErrorContainer
    }
    val icon = when (headline.tone) {
        HeadlineTone.GOOD -> Icons.Rounded.Check
        HeadlineTone.WARN -> Icons.Rounded.PriorityHigh
        HeadlineTone.BAD -> Icons.Rounded.Warning
    }
    InfoCard(container = background) {
        Surface(color = content, contentColor = background, shape = CircleShape, modifier = Modifier.size(56.dp).popIn(headline.title)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(32.dp)) }
        }
        Text(headline.title, style = MaterialTheme.typography.headlineMedium, color = content)
        Text(headline.line, style = MaterialTheme.typography.bodyLarge, color = content)
    }
}

/** What the capture got and, for anything it missed, how to get it. */
@Composable
fun ChecklistCard(checks: List<CaptureCheck>) {
    InfoCard {
        Text("Your capture · ${checks.count { it.ok }} of ${checks.size}", style = MaterialTheme.typography.titleMedium)
        checks.forEachIndexed { index, check ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                Icon(
                    if (check.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Refresh, contentDescription = if (check.ok) "Captured" else "Missed",
                    tint = if (check.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(24.dp).popIn(index to check.ok),
                )
                Column {
                    Text(check.label, style = MaterialTheme.typography.titleSmall)
                    check.tip?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

/** A closed "Details" row that opens with a soft slide. */
@Composable
fun Expander(label: String, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val tick = rememberTick()
    Column(Modifier.animateContentSize()) {
        TextButton(onClick = { tick(); open = !open }, modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
        }
        AnimatedVisibility(open) { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { content() } }
    }
}

@Composable
private fun ResultContent(vm: InspectionViewModel, turnLimitDeg: Double, onExit: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val pickModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::installModel) }
    val attempt = ui.attempts.lastOrNull() ?: return
    val observations = attempt.result.observations
    val verdict = remember(attempt) { VerdictRules.decide(observations) }
    val checks = remember(attempt) { CaptureChecks.of(observations) }
    val waiting = ui.aiBusy
    val canRetake = ui.attempts.size < 2
    // When something was missed and a retake is still allowed, that is the main thing to do.
    val retakeFirst = verdict.level == VerdictLevel.RETAKE && canRetake
    val tick = rememberTick()
    LaunchedEffect(waiting) { if (!waiting) tick() }

    Page(title = "Result", onBack = if (waiting) null else onExit, bottomBar = {
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (retakeFirst && !waiting) PrimaryButton("Take it again", vm::retry, icon = Icons.Rounded.Refresh)
        else PrimaryButton(if (waiting) "Checking the photo…" else "Save report", vm::save, enabled = !waiting,
            icon = if (waiting) null else Icons.Rounded.CheckCircle)
        if (!waiting) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (retakeFirst) Box(Modifier.weight(1f)) { SecondaryButton("Save anyway", vm::save) }
            else if (canRetake) Box(Modifier.weight(1f)) { SecondaryButton("Take again", vm::retry, icon = Icons.Rounded.Refresh) }
            Box(Modifier.weight(1f)) { QuietButton("Discard", onExit) }
        }
    }) {
        Appear(0) {
            if (waiting) InfoCard(container = MaterialTheme.colorScheme.secondaryContainer) {
                Text("Looking at the damage…", style = MaterialTheme.typography.headlineSmall)
                LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape))
                Text("About 20 seconds. Keep the app open.", style = MaterialTheme.typography.bodyMedium)
            } else if (verdict.level == VerdictLevel.RETAKE) ChecklistCard(checks)
            else HeadlineCard(Headlines.of(verdict.level, ui.review))
        }
        Appear(1) {
            Image(
                attempt.anchor.asImageBitmap(), contentDescription = "Your photo", contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.large),
            )
        }
        ui.review?.let { review ->
            Appear(2) {
                Text("What the AI sees", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(review.seen, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (verdict.level != VerdictLevel.RETAKE) Appear(3) { ChecklistCard(checks) }
        // Read only when asked, so nothing heavy is running while the next photo is captured.
        if (ui.modelInstalled && ui.review == null && !waiting) Appear(3) {
            SecondaryButton(if (ui.claimKind == ClaimKind.WRONG_ITEM) "Check it's the right item" else "Check the damage",
                vm::checkWithAi, icon = Icons.Rounded.Search)
        }
        if (!ui.modelInstalled) Appear(3) {
            InfoCard(container = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text("One-time setup", style = MaterialTheme.typography.titleSmall)
                Text("Add the model file (gemma-4-E2B-it.litertlm) so the app can read damage in photos.", style = MaterialTheme.typography.bodyMedium)
                SecondaryButton(if (ui.aiBusy) "Adding…" else "Add model file", { pickModel.launch(arrayOf("*/*")) }, enabled = !ui.aiBusy)
            }
        }
        ui.aiMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

        Expander("Details") {
            InfoCard {
                Text(verdict.title, style = MaterialTheme.typography.titleSmall)
                verdict.reasons.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                KeyValue("Photo read by", if (ui.review != null) "Gemma 4 E2B, on this phone" else "Not read")
                KeyValue("Checks measured", "${observations.count(Texts::measured)} of ${observations.size}")
                KeyValue("Captures", ui.attempts.size.toString())
            }
            CaptureLogCard(remember(attempt) { CaptureLog.of(attempt.recording, turnLimitDeg) })
            ObservationList(observations)
            SecondaryButton("Share summary", { shareText(context, CaseReport.text(ui.item, ui.complaint, verdict, ui.review)) })
        }
        Text(Verdict.NOTE.removePrefix("Experimental: ").replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share summary"))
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
    val tick = rememberTick()
    LaunchedEffect(Unit) { tick() }
    Page(bottomBar = {
        if (claimId != null) PrimaryButton("View & share report", { onView(claimId) })
        SecondaryButton("Report another", onNew)
        QuietButton("Done", onHome)
    }) {
        Column(Modifier.fillMaxSize().padding(top = 140.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = CircleShape,
                modifier = Modifier.size(112.dp).popIn()) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, Modifier.size(64.dp)) }
            }
            Spacer(Modifier.height(8.dp))
            Appear(1) { Text("Report saved", style = MaterialTheme.typography.headlineMedium) }
            Appear(2) {
                Text("Share it with the seller when you're ready.", style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(1.dp))
        }
    }
}
