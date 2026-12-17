package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.crypto.HashChain
import com.example.domain.logic.AccessLogic
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel
import kotlin.math.roundToInt

@Composable
fun EmergencyScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var showReportDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Emergency Response",
                subtitle = "Report civic hazards with PickVisualMedia evidence. Two independent witnesses are required before verification.",
                primaryActionLabel = "Report emergency",
                primaryActionTag = "emergency_report_btn",
                onPrimaryAction = { showReportDialog = true }
            )
        }
        item {
            ProofBannerBox(
                title = "Zero-balance relief boundary",
                detail = "Reporting an emergency logs witness coordination only. It never unlocks or disburses treasury funds automatically.",
                tone = PillTone.RED
            )
        }
        if (persisted.emergencies.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.WarningAmber,
                    title = "No emergency incidents reported",
                    message = "File a local hazard report with location details and photo evidence.",
                    actionLabel = "Report incident",
                    onAction = { showReportDialog = true }
                )
            }
        } else {
            items(persisted.emergencies, key = { it.id }) { item ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = GaigsText, modifier = Modifier.weight(1f))
                        GaigsTagPill(item.severity.uppercase(), PillTone.RED)
                    }
                    Text("${item.scope} · ${item.locationLabel} · Witnesses: ${item.verifiers.size}/2 (${item.status})", style = MaterialTheme.typography.bodySmall, color = GaigsGold)
                    Text(item.description, style = MaterialTheme.typography.bodyMedium, color = GaigsMuted)
                    if (item.status != "verified") {
                        OutlinedButton(
                            onClick = { viewModel.verifyEmergencyIncident(item.id) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Verify witness (${item.verifiers.size}/2)", color = GaigsGreen) }
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        var title by remember { mutableStateOf("") }
        var severity by remember { mutableStateOf("High") }
        var scope by remember { mutableStateOf("city") }
        var loc by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var mediaUri by remember { mutableStateOf("") }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) mediaUri = uri.toString()
        }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = GaigsPanel,
            title = { Text("Report Emergency Incident", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Incident title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Medium", "High", "Critical").forEach { sev ->
                            FilterChip(selected = severity == sev, onClick = { severity = sev }, label = { Text(sev) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Area / landmark") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Situation & urgent need") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(if (mediaUri.isBlank()) "Attach evidence photo/video" else "Evidence attached", color = GaigsCyan)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitEmergencyIncident(title, severity, scope, loc, desc, "Field photo", mediaUri)
                        showReportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsRed, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Log incident") }
            }
        )
    }
}

@Composable
fun NewsScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Civic & Enterprise News",
                subtitle = "Every dispatch carries provenance status (reported / corroborated / verified) and named primary source.",
                primaryActionLabel = "Publish report",
                onPrimaryAction = { showCreate = true }
            )
        }
        if (persisted.news.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Newspaper,
                    title = "No news dispatches published yet",
                    message = "Publish a source-cited civic dispatch or municipal notice.",
                    actionLabel = "Publish report",
                    onAction = { showCreate = true }
                )
            }
        } else {
            items(persisted.news, key = { it.id }) { item ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = GaigsText, modifier = Modifier.weight(1f))
                        GaigsTagPill(item.evidenceLevel.uppercase(), PillTone.CYAN)
                    }
                    Text("${item.publisher} · Source: ${item.sourceName} · ${item.scope}", style = MaterialTheme.typography.bodySmall, color = GaigsCyanSoft)
                    Text(item.summary, style = MaterialTheme.typography.bodyMedium, color = GaigsMuted)
                }
            }
        }
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var summary by remember { mutableStateOf("") }
        var sourceName by remember { mutableStateOf("") }
        var level by remember { mutableStateOf("reported") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = GaigsPanel,
            title = { Text("Publish Source-Labelled Dispatch", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Verified facts summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sourceName, onValueChange = { sourceName = it }, label = { Text("Primary source name / agency") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("reported", "corroborated", "verified").forEach { lv ->
                            FilterChip(selected = level == lv, onClick = { level = lv }, label = { Text(lv) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.publishNewsReport(title, summary, persisted.scope, sourceName, "", level)
                        showCreate = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Publish") }
            }
        )
    }
}

@Composable
fun CompaniesScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Organizations & Companies",
                subtitle = "Civic-accountable organizations and cooperatives with explicit verification badges.",
                primaryActionLabel = "Create page",
                onPrimaryAction = { showCreate = true }
            )
        }
        if (persisted.companies.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Business,
                    title = "No organization pages yet",
                    message = "Create an organization directory entry for your cooperative, lab, or civic vendor."
                )
            }
        } else {
            items(persisted.companies, key = { it.id }) { comp ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(comp.name, style = MaterialTheme.typography.titleMedium, color = GaigsText)
                        GaigsTagPill(comp.verificationStatus.uppercase(), PillTone.GOLD)
                    }
                    Text("${comp.category} · ${comp.city}", style = MaterialTheme.typography.bodySmall, color = GaigsCyanSoft)
                    Text(comp.description, style = MaterialTheme.typography.bodyMedium, color = GaigsMuted)
                    if (comp.services.isNotEmpty()) {
                        Text("Services: ${comp.services.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = GaigsGreen)
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Clean Infrastructure") }
        var city by remember { mutableStateOf(persisted.user?.city.orEmpty()) }
        var desc by remember { mutableStateOf("") }
        var services by remember { mutableStateOf("Solar microgrid, Water filtration") }
        var ev by remember { mutableStateOf("Registration record #") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = GaigsPanel,
            title = { Text("Create Organization Page", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Organization name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Sector / category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Public mandate") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = services, onValueChange = { services = it }, label = { Text("Services (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createCompanyPage(name, cat, desc, city, services, ev)
                        showCreate = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Create page") }
            }
        )
    }
}

@Composable
fun HumanityLabScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    // Interactive 5x5 Resilience Grid Simulation (Water & Solar Routing Challenge)
    // Cell values: 0 = dry land, 1 = water/solar conduit node, 2 = protected hub (fixed edges), 3 = hazard obstacle
    val initialBoard = remember {
        listOf(
            2, 0, 3, 0, 0,
            0, 0, 3, 0, 0,
            0, 3, 0, 0, 0,
            0, 0, 0, 3, 0,
            0, 0, 0, 0, 2
        )
    }
    var board by remember { mutableStateOf(initialBoard) }
    var budgetLeft by remember { mutableIntStateOf(8) }
    var startMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastScore by remember { mutableStateOf<Int?>(null) }

    fun computeResilienceScore(grid: List<Int>): Int {
        // BFS from top-left source (0) to bottom-right community hub (24) through placed conduits (1)
        val visited = BooleanArray(25)
        val queue = ArrayDeque<Int>()
        queue.add(0)
        visited[0] = true
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val r = cur / 5
            val c = cur % 5
            val neighbors = listOf(r - 1 to c, r + 1 to c, r to c - 1, r to c + 1)
            for ((nr, nc) in neighbors) {
                if (nr in 0..4 && nc in 0..4) {
                    val idx = nr * 5 + nc
                    if (!visited[idx] && (grid[idx] == 1 || grid[idx] == 2)) {
                        visited[idx] = true
                        queue.add(idx)
                    }
                }
            }
        }
        val connected = visited[24]
        val nodesPlaced = grid.count { it == 1 }
        return if (connected) {
            (100 - nodesPlaced * 6 + budgetLeft * 4).coerceIn(40, 100)
        } else {
            (visited.count { it } * 5).coerceAtMost(35)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Humanity Lab · Resilience Grid",
                subtitle = "Connect the top-left Water/Solar Source to the bottom-right Community Hub around hazard blocks, then emit a SHA-256 simulation receipt."
            )
        }

        item {
            GaigsCard(highlighted = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Remaining conduit tiles: $budgetLeft", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                    lastScore?.let { GaigsTagPill("Score: $it / 100", if (it >= 40) PillTone.GREEN else PillTone.GOLD) }
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in 0..4) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (c in 0..4) {
                                    val idx = r * 5 + c
                                    val cell = board[idx]
                                    val bg = when (cell) {
                                        2 -> GaigsGreenContainer
                                        1 -> GaigsCyanContainer
                                        3 -> GaigsRedContainer
                                        else -> GaigsPanel2
                                    }
                                    val borderCol = when (cell) {
                                        2 -> GaigsGreen
                                        1 -> GaigsCyan
                                        3 -> GaigsRed.copy(alpha = 0.6f)
                                        else -> GaigsLine
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bg)
                                            .border(1.dp, borderCol, RoundedCornerShape(10.dp))
                                            .clickable(enabled = cell == 0 || cell == 1) {
                                                val mutable = board.toMutableList()
                                                if (cell == 0 && budgetLeft > 0) {
                                                    mutable[idx] = 1
                                                    budgetLeft -= 1
                                                    board = mutable
                                                } else if (cell == 1) {
                                                    mutable[idx] = 0
                                                    budgetLeft += 1
                                                    board = mutable
                                                }
                                            }
                                            .testTag("lab_cell_$idx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = when (cell) {
                                                2 -> if (idx == 0) "SRC" else "HUB"
                                                1 -> "NODE"
                                                3 -> "HAZ"
                                                else -> ""
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GaigsText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val sc = computeResilienceScore(board)
                            lastScore = sc
                            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(100L)
                            viewModel.recordHumanityLabRun(
                                challengeId = "water-resilience-5x5",
                                score = sc,
                                durationMs = elapsed,
                                engine = "GaigsNativeResilienceSim",
                                rulesVersion = "HUMANITY-LAB-1.0",
                                boardStateSummary = board.joinToString("")
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lab_run_btn")
                    ) { Text("Run & Certify", fontWeight = FontWeight.Bold) }

                    OutlinedButton(
                        onClick = {
                            board = initialBoard
                            budgetLeft = 8
                            lastScore = null
                            startMs = System.currentTimeMillis()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Reset grid", color = GaigsText) }
                }
            }
        }

        item { Text("Local Simulation Receipts (${uiState.persisted.labSubmissions.size})", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
        items(uiState.persisted.labSubmissions, key = { it.id }) { sub ->
            GaigsCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${sub.challengeId} · Score ${sub.score}", style = MaterialTheme.typography.titleSmall, color = GaigsGreen)
                    GaigsTagPill(sub.status, PillTone.CYAN)
                }
                Text("SHA-256: ${HashChain.shortHash(sub.solutionHash, 20)} · ${sub.durationMs}ms", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        }
    }
}

@Composable
fun CrewScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    var track by remember { mutableStateOf("Civic Engineering & Water Systems") }
    var expertise by remember { mutableStateOf("") }
    var availability by remember { mutableStateOf("Part-time volunteer (5-10 hrs/wk)") }
    var motivation by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Founding Crew",
                subtitle = "Volunteer stewards, domain auditors, and builders co-designing the NewDawn Civic OS."
            )
        }
        item {
            GaigsCard {
                Text("Submit Founding Crew Interest", style = MaterialTheme.typography.titleMedium, color = GaigsCyanSoft)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Civic Engineering & Water Systems", "Rules & Constitution Audit", "Android / Mesh Engineering", "Field Moderation").forEach { tr ->
                        FilterChip(selected = track == tr, onClick = { track = tr }, label = { Text(tr) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                OutlinedTextField(value = expertise, onValueChange = { expertise = it }, label = { Text("Primary skills & background") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = availability, onValueChange = { availability = it }, label = { Text("Availability") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = motivation, onValueChange = { motivation = it }, label = { Text("What problem do you want to solve first?") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { viewModel.submitCrewApplication(track, expertise, availability, motivation); expertise = ""; motivation = "" },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Queue crew application", fontWeight = FontWeight.Bold) }
            }
        }
        items(uiState.persisted.crewApplications, key = { it.id }) { app ->
            GaigsCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(app.track, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                    GaigsTagPill(app.status, PillTone.GREEN)
                }
                Text("${app.expertise} · ${app.availability}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        }
    }
}

@Composable
fun OperationsScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val assignments = viewModel.activeAccessAssignments()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Operations & Scoped Authority",
                subtitle = "Role-based capabilities enforced by AccessLogic. No role grants permission to alter ballots or move member funds."
            )
        }
        item {
            ProofBannerBox(
                title = "Hard Forbidden Actions (All Roles)",
                detail = AccessLogic.forbidden.joinToString(", ") { it.replace('_', ' ') },
                tone = PillTone.RED
            )
        }
        items(assignments, key = { it.id }) { a ->
            val perms = AccessLogic.rolePermissions[a.role].orEmpty()
            GaigsCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(AccessLogic.roleLabel(a.role), style = MaterialTheme.typography.titleMedium, color = GaigsText)
                    GaigsTagPill("${a.scope} scope", PillTone.CYAN)
                }
                Text("Source: ${a.source} · Status: ${a.status}", style = MaterialTheme.typography.bodySmall, color = GaigsGold)
                Text("Permitted actions: ${perms.joinToString(", ") { it.replace('_', ' ') }}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        }
    }
}

@Composable
fun DaoScreen(uiState: GaigsUiState) {
    val dao = uiState.persisted.dao
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Civic DAO & Public Anchors",
                subtitle = "Ethereum ${dao.chainName} (Chain ID ${dao.chainId}) transparency anchor design — user-owned signing only."
            )
        }
        item {
            ProofBannerBox(
                title = "Security & Custody Guarantee",
                detail = "GAIGS never generates, holds, or custodies private blockchain keys. Public contract audits verify proposal hashes on external Sepolia RPC when connected via a user wallet.",
                tone = PillTone.GOLD
            )
        }
        item {
            GaigsCard {
                Text("DAO Network Summary", style = MaterialTheme.typography.titleMedium, color = GaigsCyanSoft)
                Text("Target chain: ${dao.chainName} (${dao.chainId})", style = MaterialTheme.typography.bodySmall, color = GaigsText)
                Text("Connected wallet: ${dao.walletAddress.ifBlank { "None — read-only inspection" }}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                Text("Anchored receipts: ${dao.receipts.size}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        }
    }
}

@Composable
fun GlobalPulseScreen(uiState: GaigsUiState, viewModel: GaigsViewModel) {
    val globalPosts = uiState.persisted.posts.filter { it.scope.equals("global", true) }
    val globalProps = uiState.persisted.proposals.filter { it.scope.equals("global", true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Global Pulse",
                subtitle = "Cross-country civic signals, global governance proposals, and public mission coordination."
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChipBox("Global posts", globalPosts.size.toString(), Modifier.weight(1f))
                MetricChipBox("Global proposals", globalProps.size.toString(), Modifier.weight(1f))
                MetricChipBox("Mission signals", uiState.missionBrief.signals.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            Button(
                onClick = { viewModel.navigate(com.example.domain.model.GaigsRoute.MissionDesk) },
                colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Inspect Live Mission Desk", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun ProfileScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val user = uiState.persisted.user
    var name by remember(user?.name) { mutableStateOf(user?.name.orEmpty()) }
    var city by remember(user?.city) { mutableStateOf(user?.city.orEmpty()) }
    var country by remember(user?.country) { mutableStateOf(user?.country.orEmpty()) }
    var skills by remember(user?.skills) { mutableStateOf(user?.skills.orEmpty()) }
    var bio by remember(user?.bio) { mutableStateOf(user?.bio.orEmpty()) }
    var locationPublic by remember(user?.locationPublic) { mutableStateOf(user?.locationPublic ?: false) }

    val requestLocation = rememberCoarseLocationRequester(
        onLocationFound = { lat, lng -> viewModel.setDeviceLocation(lat, lng) },
        onDeniedOrUnavailable = { viewModel.showToast(it) }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Member Profile",
                subtitle = "Account mode: ${user?.accountMode ?: "preview"} · KYC/CNIC: ${user?.kycStatus ?: "not-collected"}"
            )
        }
        item {
            GaigsCard {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Declared skills (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Civic mission bio") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Checkbox(checked = locationPublic, onCheckedChange = { locationPublic = it })
                    Text("Allow approximate city/coords on opted-in pins", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.updateProfile(name, city, country, skills, bio, locationPublic) },
                        colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Save profile", fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = requestLocation, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Save approx GPS", color = GaigsCyan)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var confirmErase by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Settings & Data Control",
                subtitle = "Manage connection mode, optional sample records, and encrypted on-device storage."
            )
        }
        item {
            GaigsCard {
                Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show sample civic proposals", style = MaterialTheme.typography.titleSmall, color = GaigsText)
                        Text("Adds clearly labelled SAMPLE records to Governance for testing.", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    }
                    Switch(checked = persisted.showSampleData, onCheckedChange = { viewModel.toggleSampleData(it) })
                }
            }
        }
        item {
            GaigsCard {
                Text("Account & Device Session", style = MaterialTheme.typography.titleMedium, color = GaigsText)
                Text(
                    if (viewModel.isCloudConnected()) "Connected to gaigs-api as ${persisted.user?.email}"
                    else "Offline Private Preview Mode (${persisted.user?.name ?: "Member"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = GaigsCyanSoft
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.logout() },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Switch account / Log out", color = GaigsText) }
                    Button(
                        onClick = { confirmErase = true },
                        colors = ButtonDefaults.buttonColors(containerColor = GaigsRed, contentColor = GaigsBg),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Erase local data") }
                }
            }
        }
    }

    if (confirmErase) {
        AlertDialog(
            onDismissRequest = { confirmErase = false },
            containerColor = GaigsPanel,
            title = { Text("Erase Local Device Data?", color = GaigsText) },
            text = { Text("This deletes all local drafts, ballot receipts, and Keystore-encrypted JARVIS memories on this device.", color = GaigsMuted) },
            dismissButton = { TextButton(onClick = { confirmErase = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = { viewModel.eraseLocalWorkspace(); confirmErase = false },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsRed, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Erase everything") }
            }
        )
    }
}
