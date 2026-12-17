package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LedgerVerifyResult
import com.example.domain.crypto.HashChain
import com.example.domain.model.AppNotification
import com.example.domain.model.GovernanceBallotReceipt
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisAssistantSheet(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var prompt by remember { mutableStateOf("") }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.askJarvis(spoken)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GaigsPanel,
        contentColor = GaigsText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = GaigsCyan)
                    Column {
                        Text("JARVIS Assistant", style = MaterialTheme.typography.titleMedium, color = GaigsText)
                        Text(uiState.jarvisModeLabel, style = MaterialTheme.typography.bodySmall, color = GaigsCyanSoft)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(id = R.string.cd_close), tint = GaigsMuted)
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "Open Governance",
                    "Check device status",
                    "What do you remember?",
                    "Draft a post about clean water",
                    "Open Mission Brief"
                ).forEach { chip ->
                    AssistChip(
                        onClick = { viewModel.askJarvis(chip) },
                        label = { Text(chip, color = GaigsText) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.jarvisChat, key = { it.id }) { msg ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (msg.isUser) GaigsCyanContainer else GaigsPanel2,
                        border = BorderStroke(1.dp, if (msg.isUser) GaigsCyan.copy(alpha = 0.4f) else GaigsLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (msg.isUser) "You · ${msg.timestamp}" else "JARVIS · ${msg.timestamp}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isUser) GaigsCyanSoft else GaigsGreen
                            )
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = GaigsText)
                            msg.auditId?.let { id ->
                                Text("Audit ref: $id", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask GAIGS JARVIS")
                        }
                        if (intent.resolveActivity(context.packageManager) != null) {
                            speechLauncher.launch(intent)
                        } else {
                            viewModel.showToast("System voice recognizer is unavailable on this device.")
                        }
                    },
                    modifier = Modifier.testTag("jarvis_voice_btn")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = stringResource(id = R.string.cd_voice_input), tint = GaigsCyan)
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Ask JARVIS...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("jarvis_prompt_input")
                )

                IconButton(
                    onClick = {
                        if (prompt.isNotBlank()) {
                            viewModel.askJarvis(prompt)
                            prompt = ""
                        }
                    },
                    modifier = Modifier.testTag("jarvis_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(id = R.string.cd_send_message), tint = GaigsCyan)
                }
            }
        }
    }
}

@Composable
fun NotificationsDialog(
    notifications: List<AppNotification>,
    onDismiss: () -> Unit,
    onMarkRead: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GaigsPanel,
        title = { Text("Notifications", color = GaigsText) },
        text = {
            if (notifications.isEmpty()) {
                Text("All caught up — no notifications yet.", color = GaigsMuted)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notifications.take(8).forEach { n ->
                        Surface(shape = MaterialTheme.shapes.small, color = GaigsPanel2, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = if (n.unread) GaigsCyanSoft else GaigsText)
                                    Text(n.time, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                                }
                                Text(n.body, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (notifications.any { it.unread }) {
                TextButton(onClick = onMarkRead, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Mark read", color = GaigsGreen)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close", color = GaigsCyan)
            }
        }
    )
}

@Composable
fun BallotReceiptDialog(
    receipt: GovernanceBallotReceipt,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GaigsPanel,
        title = { Text("Ballot Receipt Recorded", color = GaigsGreen) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GaigsTagPill("Choice: ${receipt.choice.uppercase()}", PillTone.GREEN)
                Text("Proposal: ${receipt.proposalId}", style = MaterialTheme.typography.bodySmall, color = GaigsText)
                Text("Rules version: ${receipt.rulesVersion} (${receipt.mode})", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                ProofBannerBox(
                    title = "SHA-256 Receipt Hash",
                    detail = receipt.hash,
                    tone = PillTone.CYAN
                )
                receipt.previousHash?.let { prev ->
                    Text("Previous receipt: ${HashChain.shortHash(prev, 18)}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Done", fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
fun LedgerVerifyDialog(
    result: LedgerVerifyResult,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GaigsPanel,
        title = {
            Text(
                if (result.valid) "Hash Chain Verified" else "Hash Chain Notice",
                color = if (result.valid) GaigsGreen else GaigsGold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Entries inspected: ${result.checked}", style = MaterialTheme.typography.bodyMedium, color = GaigsText)
                ProofBannerBox("Head Hash", result.headHash, PillTone.CYAN)
                Text(result.notice, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close", color = GaigsCyan) }
        }
    )
}
