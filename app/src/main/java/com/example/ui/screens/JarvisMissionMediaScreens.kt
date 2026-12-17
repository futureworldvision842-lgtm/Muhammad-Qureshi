package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.CreatorLibraryItem
import com.example.domain.model.GaigsRoute
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel

private fun openExternalUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun openAndroidSettingsScreen(context: Context, action: String) {
    runCatching {
        context.startActivity(Intent(action))
    }
}

@Composable
fun JarvisHubScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val context = LocalContext.current
    val persisted = uiState.persisted
    val prefs = persisted.jarvisPreferences
    val telemetry = uiState.deviceTelemetry
    var showBridgeDialog by remember { mutableStateOf(false) }
    var newMemoryText by remember { mutableStateOf("") }
    var decryptedMemoryIds by remember { mutableStateOf(setOf<String>()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = GaigsPanel,
                border = BorderStroke(1.dp, GaigsCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_jarvis_core),
                        contentDescription = stringResource(id = R.string.cd_jarvis_orb),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GaigsTagPill("PERSONAL JARVIS V2", PillTone.CYAN)
                        Text("Private Intelligence Hub", style = MaterialTheme.typography.titleLarge, color = GaigsText)
                        Text(uiState.jarvisAgentMessage, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.refreshJarvisHub() },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("jarvis_refresh_btn")
                ) {
                    if (uiState.jarvisChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = GaigsBg)
                    } else {
                        Text("Check status", fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { showBridgeDialog = true },
                    border = BorderStroke(1.dp, GaigsLine),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Pair PC bridge", color = GaigsText)
                }
            }
        }

        item { Text("Agent Directory", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
        items(uiState.jarvisAgents, key = { it.id }) { agent ->
            val tone = when (agent.status.lowercase()) {
                "ready", "online" -> PillTone.GREEN
                "offline" -> PillTone.RED
                else -> PillTone.GOLD
            }
            GaigsCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(agent.name, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                    GaigsTagPill(agent.status.uppercase(), tone)
                }
                Text(agent.detail, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        }

        item {
            GaigsCard {
                Text("Android Keystore Encrypted Memory Vault", style = MaterialTheme.typography.titleMedium, color = GaigsCyanSoft)
                Text(
                    "Memories are AES-256-GCM encrypted using AndroidKeyStore and never synced off-device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GaigsMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMemoryText,
                        onValueChange = { newMemoryText = it },
                        label = { Text("Add encrypted device note") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.saveEncryptedMemory(newMemoryText); newMemoryText = "" },
                        colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
                persisted.jarvisMemories.take(6).forEach { mem ->
                    val unlocked = mem.id in decryptedMemoryIds
                    Surface(shape = MaterialTheme.shapes.small, color = GaigsPanel2, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (unlocked) viewModel.decryptMemory(mem) else "Encrypted (${mem.kind}) · ${mem.tags.joinToString()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (unlocked) GaigsText else GaigsMuted
                                )
                            }
                            TextButton(
                                onClick = {
                                    decryptedMemoryIds = if (unlocked) decryptedMemoryIds - mem.id else decryptedMemoryIds + mem.id
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (unlocked) "Lock" else "Decrypt", color = GaigsCyan)
                            }
                        }
                    }
                }
                if (persisted.jarvisMemories.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearJarvisMemories() }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Erase all local memories", color = GaigsRed)
                    }
                }
            }
        }

        item {
            GaigsCard {
                Text("Device Command Center", style = MaterialTheme.typography.titleMedium, color = GaigsText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChipBox("Device", telemetry.deviceModel.take(18), Modifier.weight(1f))
                    MetricChipBox(
                        "Battery",
                        if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "—",
                        Modifier.weight(1f)
                    )
                    MetricChipBox("Network", if (telemetry.networkAvailable) "Online" else "Offline", Modifier.weight(1f))
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openAndroidSettingsScreen(context, Settings.ACTION_WIFI_SETTINGS) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Wi-Fi Settings", color = GaigsText)
                    }
                    OutlinedButton(onClick = { openAndroidSettingsScreen(context, Settings.ACTION_BATTERY_SAVER_SETTINGS) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Battery", color = GaigsText)
                    }
                    OutlinedButton(onClick = { openAndroidSettingsScreen(context, Settings.ACTION_LOCATION_SOURCE_SETTINGS) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Location", color = GaigsText)
                    }
                    OutlinedButton(onClick = { openAndroidSettingsScreen(context, Settings.ACTION_APP_NOTIFICATION_SETTINGS) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Notifications", color = GaigsText)
                    }
                }
            }
        }

        item {
            GaigsCard {
                Text("Context & Authority Boundaries", style = MaterialTheme.typography.titleMedium, color = GaigsText)
                PreferenceSwitchRow("Proactive briefing on launch", prefs.proactiveBrief) {
                    viewModel.updateJarvisPreferences { p -> p.copy(proactiveBrief = it) }
                }
                PreferenceSwitchRow("Remember prompts encrypted locally", prefs.rememberPrompts) {
                    viewModel.updateJarvisPreferences { p -> p.copy(rememberPrompts = it) }
                }
                PreferenceSwitchRow("Share society & city context", prefs.useCommunityContext) {
                    viewModel.updateJarvisPreferences { p -> p.copy(useCommunityContext = it) }
                }
                PreferenceSwitchRow("Share skills context", prefs.useSkillsContext) {
                    viewModel.updateJarvisPreferences { p -> p.copy(useSkillsContext = it) }
                }
                ProofBannerBox(
                    title = "Vote, approve, publish or move funds: Always disabled",
                    detail = "JARVIS never gains autonomous authority to cast votes, approve members, publish externally, or transfer treasury credits.",
                    tone = PillTone.RED
                )
            }
        }
    }

    if (showBridgeDialog) {
        var url by remember { mutableStateOf(prefs.bridgeUrl) }
        AlertDialog(
            onDismissRequest = { showBridgeDialog = false },
            containerColor = GaigsPanel,
            title = { Text("JARVIS Hub / PC Bridge URL", color = GaigsText) },
            text = {
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("HTTPS Hub or bridge endpoint") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            dismissButton = { TextButton(onClick = { showBridgeDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateJarvisPreferences { it.copy(bridgeUrl = url.trim().ifBlank { prefs.bridgeUrl }) }
                        showBridgeDialog = false
                        viewModel.refreshJarvisHub()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save & Check") }
            }
        )
    }
}

@Composable
private fun PreferenceSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GaigsText, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun MissionDeskScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val context = LocalContext.current
    val brief = uiState.missionBrief

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "JARVIS Mission Desk",
                subtitle = "Live global disaster & civic signal digest sourced from NASA EONET and GDACS.",
                primaryActionLabel = if (uiState.missionLoading) "Refreshing..." else "Refresh feed",
                primaryActionTag = "mission_refresh_btn",
                onPrimaryAction = { viewModel.refreshMissionBrief(force = true) }
            )
        }

        if (brief.sourceStatus.isNotEmpty()) {
            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    brief.sourceStatus.forEach { st ->
                        GaigsTagPill("${st.name}: ${if (st.ok) "${st.count} signals" else "offline"}", if (st.ok) PillTone.GREEN else PillTone.RED)
                    }
                }
            }
        }

        brief.error?.let { err ->
            item {
                ProofBannerBox("Public mission feed notice", err, PillTone.GOLD)
            }
        }

        if (uiState.missionLoading && brief.signals.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GaigsCyan)
                }
            }
        } else if (brief.signals.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Public,
                    title = "No live signals loaded",
                    message = "Tap 'Refresh feed' to fetch live NASA EONET & GDACS public monitoring signals.",
                    actionLabel = "Fetch public brief",
                    onAction = { viewModel.refreshMissionBrief(force = true) }
                )
            }
        } else {
            items(brief.signals, key = { it.id }) { sig ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(sig.title, style = MaterialTheme.typography.titleMedium, color = GaigsText, modifier = Modifier.weight(1f))
                        GaigsTagPill(sig.priority.uppercase(), if (sig.priority.equals("urgent", true)) PillTone.RED else PillTone.GOLD)
                    }
                    if (sig.location.isNotBlank() || sig.sourceName.isNotBlank()) {
                        Text("${sig.sourceName} · ${sig.location} · ${sig.publishedAt}", style = MaterialTheme.typography.bodySmall, color = GaigsCyanSoft)
                    }
                    Text(sig.problem.ifBlank { sig.summary }, style = MaterialTheme.typography.bodyMedium, color = GaigsText.copy(alpha = 0.9f))
                    if (sig.suggestedAction.isNotBlank()) {
                        Text("Suggested human action: ${sig.suggestedAction}", style = MaterialTheme.typography.bodySmall, color = GaigsGreen)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sig.url.isNotBlank()) {
                            OutlinedButton(
                                onClick = { openExternalUrl(context, sig.url) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Read source", color = GaigsCyan) }
                        }
                        Button(
                            onClick = {
                                viewModel.openPostDraft(
                                    title = sig.title,
                                    text = "${sig.problem.ifBlank { sig.summary }}\nSource: ${sig.sourceName} ${sig.url}",
                                    location = sig.location,
                                    scope = "Global"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Draft discussion") }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    CreatorMediaCatalog(uiState = uiState, viewModel = viewModel, videoMode = false)
}

@Composable
fun VideoFeedScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    CreatorMediaCatalog(uiState = uiState, viewModel = viewModel, videoMode = true)
}

@Composable
private fun CreatorMediaCatalog(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel,
    videoMode: Boolean
) {
    val context = LocalContext.current
    val lib = uiState.creatorLibrary
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "GAIGS & Mission", "Ideas & Learning", "Creator Network")

    val allItems = remember(lib, videoMode) {
        val list = lib.rootFiles + lib.folders.flatMap { it.items }
        if (videoMode) {
            val vids = list.filter { it.type.contains("video", true) || it.name.contains(".mp4", true) || it.name.contains(".mov", true) }
            vids.ifEmpty { list }
        } else list
    }

    val filtered = remember(allItems, query, selectedCategory) {
        allItems.filter { item ->
            val qMatch = query.isBlank() || item.name.contains(query, ignoreCase = true) || item.folder.contains(query, ignoreCase = true)
            val cMatch = when (selectedCategory) {
                "GAIGS & Mission" -> item.folder.contains("gaigs", true) || item.name.contains("gaigs", true) || item.folder.contains("mission", true)
                "Ideas & Learning" -> item.folder.contains("learn", true) || item.folder.contains("idea", true) || item.folder.contains("research", true)
                "Creator Network" -> item.folder.contains("creator", true) || item.folder.contains("media", true) || item.folder == "Drive root"
                else -> true
            }
            qMatch && cMatch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = if (videoMode) "Humanity Video Feed" else "MQ Creator & Mission Library",
                subtitle = if (videoMode) {
                    "Human-purpose video explainers and Drive reels — discuss and propose civic action directly."
                } else {
                    "${allItems.size} indexed project documents, videos, and public mission resources."
                },
                secondaryActionLabel = if (lib.rootUrl.isNotBlank()) "Open Drive root" else null,
                onSecondaryAction = { openExternalUrl(context, lib.rootUrl) }
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search ${allItems.size} library resources") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("library_search_input")
            )
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (lib.sites.isNotEmpty() && !videoMode) {
            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    lib.sites.forEach { site ->
                        OutlinedButton(onClick = { openExternalUrl(context, site.url) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(site.name, color = GaigsCyan)
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LibraryBooks,
                    title = "No matching resources",
                    message = "Clear your search filter to browse the complete GAIGS library."
                )
            }
        } else {
            items(filtered.take(80), key = { "${it.folderId}_${it.id}_${it.name}" }) { item ->
                LibraryItemCard(
                    item = item,
                    showThumb = videoMode || item.type.contains("image", true) || item.type.contains("video", true),
                    onOpenSource = { openExternalUrl(context, item.url) },
                    onPreparePost = {
                        viewModel.openPostDraft(
                            title = item.name,
                            text = "Shared from ${item.folder}: ${item.url}",
                            scope = "Global"
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun LibraryItemCard(
    item: CreatorLibraryItem,
    showThumb: Boolean,
    onOpenSource: () -> Unit,
    onPreparePost: () -> Unit
) {
    GaigsCard {
        if (showThumb && item.id.isNotBlank()) {
            AsyncImage(
                model = "https://drive.google.com/thumbnail?id=${item.id}&sz=w640",
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GaigsPanel2)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(item.name, style = MaterialTheme.typography.titleSmall, color = GaigsText, modifier = Modifier.weight(1f))
            GaigsTagPill(item.type, PillTone.CYAN)
        }
        Text("${item.folder}${if (!item.size.isNullOrBlank()) " · ${item.size}" else ""}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.url.isNotBlank()) {
                OutlinedButton(onClick = onOpenSource, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Open source", color = GaigsCyan)
                }
            }
            Button(
                onClick = onPreparePost,
                colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Prepare post")
            }
        }
    }
}
