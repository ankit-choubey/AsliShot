package com.aslishot.app.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aslishot.app.ai.CaseReport
import com.aslishot.app.ai.ComplaintMatch
import com.aslishot.app.ui.InfoCard
import com.aslishot.app.ui.InspectionUi
import com.aslishot.app.ui.InspectionViewModel
import com.aslishot.app.ui.PrimaryButton
import com.aslishot.app.ui.SecondaryButton
import com.aslishot.app.verdict.Verdict

/** What the customer says is wrong, and what the on-device model sees in the photo. */
@Composable
fun ReturnRequestCard(ui: InspectionUi, verdict: Verdict, vm: InspectionViewModel) {
    val context = LocalContext.current
    val pickModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::installModel) }
    InfoCard {
        Text("Return request", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(ui.item, vm::setItem, Modifier.fillMaxWidth(), label = { Text("Item ordered") }, singleLine = true)
        OutlinedTextField(ui.complaint, vm::setComplaint, Modifier.fillMaxWidth(), label = { Text("Customer's complaint") }, minLines = 2)
        when {
            ui.aiBusy -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                Spacer(Modifier.width(12.dp))
                Text(ui.aiMessage ?: "The AI is looking at the photo on this phone. This can take a minute.", style = MaterialTheme.typography.bodyMedium)
            }
            !ui.modelInstalled -> {
                Text("To check the complaint against the photo, load the AI model file (gemma-4-E2B-it.litertlm) from this phone.", style = MaterialTheme.typography.bodySmall)
                SecondaryButton("Load AI model", { pickModel.launch(arrayOf("*/*")) })
            }
            ui.complaint.isBlank() -> Text("Type the complaint to check it against the photo.", style = MaterialTheme.typography.bodySmall)
            else -> PrimaryButton("Check complaint with AI", vm::checkWithAi)
        }
        if (!ui.aiBusy) ui.aiMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
    ui.review?.let { review ->
        val colours = MaterialTheme.colorScheme
        val doubtful = review.match != ComplaintMatch.YES
        val background = if (doubtful) colours.tertiaryContainer else colours.secondaryContainer
        val text = if (doubtful) colours.onTertiaryContainer else colours.onSecondaryContainer
        InfoCard(container = background) {
            Text(review.headline(), style = MaterialTheme.typography.titleMedium, color = text)
            Text("What the AI saw: ${review.seen}", style = MaterialTheme.typography.bodyMedium, color = text)
            if (doubtful) Text("Ask a person to look.", style = MaterialTheme.typography.bodyMedium, color = text)
            Text("Experimental AI on this phone. It can be wrong and does not change the measured result.", style = MaterialTheme.typography.bodySmall, color = text)
        }
    }
    if (!ui.aiBusy) SecondaryButton("Share case summary", { shareText(context, CaseReport.text(ui.item, ui.complaint, verdict, ui.review)) })
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share case summary"))
}
