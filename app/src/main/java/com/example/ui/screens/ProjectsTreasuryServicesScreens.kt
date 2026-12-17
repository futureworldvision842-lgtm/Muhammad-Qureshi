package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.logic.GovernanceLogic
import com.example.domain.logic.MarketplaceLogic
import com.example.domain.logic.ProjectLogic
import com.example.domain.model.CivicProject
import com.example.domain.model.ServiceOrder
import com.example.domain.model.ServiceRequest
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel

@Composable
fun ProjectsScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    val approvedProposals = remember(persisted.proposals) {
        persisted.proposals.filter { GovernanceLogic.normalizeStatus(it.status) == "approved" }
    }
    var showCreateProject by remember { mutableStateOf(false) }
    var showPublicLedger by remember { mutableStateOf(false) }
    var proofTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var contributeProject by remember { mutableStateOf<CivicProject?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Civic Projects & Proof",
                subtitle = "Milestone funding drafts require an approved proposal, hashed evidence, and an independent verifier.",
                primaryActionLabel = "New project",
                primaryActionTag = "projects_new_btn",
                onPrimaryAction = { showCreateProject = true },
                secondaryActionLabel = "Public ledger",
                onSecondaryAction = { showPublicLedger = true }
            )
        }

        if (approvedProposals.isEmpty()) {
            item {
                ProofBannerBox(
                    title = "Rule gate: Approved proposal required",
                    detail = "A civic project cannot be opened without an approved governance decision. Vote and approve a proposal in Governance first.",
                    tone = PillTone.GOLD
                )
            }
        }

        if (persisted.projects.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Construction,
                    title = "No active projects yet",
                    message = "Once a proposal is approved in Governance, link its budget and verification milestones here."
                )
            }
        } else {
            items(persisted.projects, key = { it.id }) { proj ->
                val projContribs = persisted.projectContributions.filter { it.projectId == proj.id }
                val summary = ProjectLogic.fundingSummary(projContribs, proj.budget)

                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(proj.name, style = MaterialTheme.typography.titleMedium, color = GaigsText, modifier = Modifier.weight(1f))
                        GaigsTagPill(proj.status.uppercase(), PillTone.GREEN)
                    }
                    Text("Settlement: ${proj.settlementMode} · Confirmed: ${summary.confirmed} / Target: ${summary.target}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)

                    proj.milestones.forEach { m ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = GaigsPanel2,
                            border = BorderStroke(1.dp, GaigsLine),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${m.title} (${m.amount})", style = MaterialTheme.typography.titleSmall, color = GaigsText)
                                    GaigsTagPill(m.status, PillTone.CYAN)
                                }
                                m.evidenceHash?.let {
                                    Text("Evidence: $it", style = MaterialTheme.typography.bodySmall, color = GaigsCyanSoft)
                                }
                                m.verifierId?.let {
                                    Text("Verified by $it", style = MaterialTheme.typography.bodySmall, color = GaigsGreen)
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { proofTarget = proj.id to m.id },
                                        border = BorderStroke(1.dp, GaigsLine),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Submit proof", color = GaigsText) }
                                    OutlinedButton(
                                        onClick = { viewModel.verifyMilestone(proj.id, m.id, "Independent field check") },
                                        border = BorderStroke(1.dp, GaigsGreen.copy(alpha = 0.4f)),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Verify evidence", color = GaigsGreen) }
                                    Button(
                                        onClick = { viewModel.requestMilestoneReleaseVote(proj.id, m.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Release vote") }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { contributeProject = proj },
                            border = BorderStroke(1.dp, GaigsGold.copy(alpha = 0.5f)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Contribution intent (${projContribs.size})", color = GaigsGold) }
                    }
                }
            }
        }
    }

    if (showCreateProject) {
        var selectedPropId by remember { mutableStateOf(approvedProposals.firstOrNull()?.id.orEmpty()) }
        var name by remember { mutableStateOf(approvedProposals.firstOrNull()?.title.orEmpty()) }
        var budgetText by remember { mutableStateOf((approvedProposals.firstOrNull()?.budget ?: 100000L).toString()) }
        var milestonesText by remember { mutableStateOf("Site preparation | 40000\nFinal installation | 60000") }
        var team by remember { mutableStateOf("Community engineering stewards") }

        AlertDialog(
            onDismissRequest = { showCreateProject = false },
            containerColor = GaigsPanel,
            title = { Text("Open Civic Project", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (approvedProposals.isEmpty()) {
                        Text("No approved proposal is available yet.", color = GaigsGold)
                    } else {
                        Text("Linked approved proposal:", style = MaterialTheme.typography.labelLarge, color = GaigsMuted)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            approvedProposals.forEach { p ->
                                FilterChip(
                                    selected = selectedPropId == p.id,
                                    onClick = { selectedPropId = p.id; name = p.title; budgetText = p.budget.toString() },
                                    label = { Text(p.title.take(24)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Project name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = budgetText, onValueChange = { budgetText = it.filter(Char::isDigit) }, label = { Text("Funding target") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = milestonesText, onValueChange = { milestonesText = it }, label = { Text("Milestones (Title | Amount per line)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = team, onValueChange = { team = it }, label = { Text("Coordination team") }, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateProject = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createProjectFromProposal(selectedPropId, name, budgetText.toLongOrNull() ?: 0L, milestonesText, team)
                        showCreateProject = false
                    },
                    enabled = approvedProposals.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Create project", fontWeight = FontWeight.Bold) }
            }
        )
    }

    proofTarget?.let { (projId, milestoneId) ->
        var summary by remember { mutableStateOf("") }
        var providerId by remember { mutableStateOf("provider-steward-01") }
        var refName by remember { mutableStateOf("Field delivery photo & receipt") }
        AlertDialog(
            onDismissRequest = { proofTarget = null },
            containerColor = GaigsPanel,
            title = { Text("Submit Milestone Evidence", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Work completed summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = providerId, onValueChange = { providerId = it }, label = { Text("Provider account ID") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = refName, onValueChange = { refName = it }, label = { Text("Attachment label") }, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = {
                TextButton(onClick = { proofTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitMilestoneProof(projId, milestoneId, summary, providerId, refName)
                        proofTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Hash & Submit") }
            }
        )
    }

    contributeProject?.let { proj ->
        var amountText by remember { mutableStateOf("1000") }
        var vis by remember { mutableStateOf("named") }
        AlertDialog(
            onDismissRequest = { contributeProject = null },
            containerColor = GaigsPanel,
            title = { Text("Contribution Intent · ${proj.name}", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProofBannerBox("No regulated payment gateway connected", "This records a transparent pledge intent ('awaiting_settlement') without moving real funds.", PillTone.GOLD)
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it.filter(Char::isDigit) }, label = { Text("Amount (PKR)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = vis == "named", onClick = { vis = "named" }, label = { Text("Named") }, modifier = Modifier.heightIn(min = 48.dp))
                        FilterChip(selected = vis == "anonymous", onClick = { vis = "anonymous" }, label = { Text("Anonymous") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { contributeProject = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createContributionIntent(proj.id, amountText.toLongOrNull() ?: 0L, vis)
                        contributeProject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsGold, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Record intent") }
            }
        )
    }

    if (showPublicLedger) {
        AlertDialog(
            onDismissRequest = { showPublicLedger = false },
            containerColor = GaigsPanel,
            title = { Text("Public Contributions & Milestones", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${persisted.projectContributions.size} contribution intent(s) recorded.", color = GaigsText)
                    persisted.projectContributions.take(6).forEach { c ->
                        Text("${c.amount} ${c.currency} · ${c.status} (${c.visibility})", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPublicLedger = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close", color = GaigsCyan) }
            }
        )
    }
}

@Composable
fun TreasuryScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    val wallet = persisted.wallet
    var showTransferDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Wallet & Tamper-Evident Ledger",
                subtitle = "GAIGS Credits (GCR) track internal test allocations & transparent SHA-256 ledger chains.",
                primaryActionLabel = "Send GCR",
                primaryActionTag = "treasury_send_btn",
                onPrimaryAction = { showTransferDialog = true },
                secondaryActionLabel = "Verify chain",
                onSecondaryAction = { viewModel.verifyLedger() }
            )
        }

        item {
            ProofBannerBox(
                title = "SIMULATION — NOT REAL MONEY",
                detail = if (viewModel.isCloudConnected()) {
                    "Connected test GCR ledger on gaigs-api. GCR are non-monetary platform credits, not legal tender or crypto assets."
                } else {
                    "Private preview wallet: transfers are stored locally as 'draft' SHA-256 entries and do not move money."
                },
                tone = PillTone.GOLD
            )
        }

        item {
            GaigsCard(highlighted = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Wallet ID", style = MaterialTheme.typography.labelMedium, color = GaigsMuted)
                        Text(wallet.id, style = MaterialTheme.typography.titleMedium, color = GaigsCyanSoft)
                    }
                    GaigsTagPill(wallet.status.uppercase(), if (wallet.status == "mvp") PillTone.GREEN else PillTone.GOLD)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChipBox("Available", "${wallet.available} ${wallet.currency}", Modifier.weight(1f))
                    MetricChipBox("Reserved", "${wallet.reserved} ${wallet.currency}", Modifier.weight(1f))
                }
            }
        }

        item {
            Text("Hash-Chained Transactions (${persisted.transactions.size})", style = MaterialTheme.typography.titleMedium, color = GaigsText)
        }

        if (persisted.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "No ledger entries yet",
                    message = "Record a GCR transfer draft or connect a shared account to view hash-chained ledger entries."
                )
            }
        } else {
            items(persisted.transactions, key = { it.id }) { tx ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tx.type, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                        Text(
                            text = "${if (tx.amount >= 0) "+" else ""}${tx.amount} ${tx.currency}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (tx.amount >= 0) GaigsGreen else GaigsGold
                        )
                    }
                    Text(tx.desc, style = MaterialTheme.typography.bodyMedium, color = GaigsText.copy(alpha = 0.9f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${tx.date} · ${tx.proof}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                        GaigsTagPill(tx.status, if (tx.status == "recorded") PillTone.GREEN else PillTone.NEUTRAL)
                    }
                }
            }
        }
    }

    if (showTransferDialog) {
        var recipient by remember { mutableStateOf("GAIGS-DEMO01") }
        var amountText by remember { mutableStateOf("10") }
        var purpose by remember { mutableStateOf("Community verification reward") }

        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            containerColor = GaigsPanel,
            title = { Text("Send GCR (Simulation Credits)", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = recipient, onValueChange = { recipient = it }, label = { Text("Recipient wallet ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit) },
                        label = { Text("Amount (GCR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("Purpose (3+ chars)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = {
                TextButton(onClick = { showTransferDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.transferCredits(recipient, amountText.toLongOrNull() ?: 0L, purpose)
                        showTransferDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Record transfer", fontWeight = FontWeight.Bold) }
            }
        )
    }
}

@Composable
fun ServicesScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    val user = persisted.user
    val ranked = remember(persisted.serviceRequests, user?.skills, user?.city) {
        MarketplaceLogic.rankRequests(
            persisted.serviceRequests,
            user?.skills.orEmpty(),
            user?.city.orEmpty()
        )
    }
    var showRequestDialog by remember { mutableStateOf(false) }
    var showSkillDialog by remember { mutableStateOf(false) }
    var offerTarget by remember { mutableStateOf<ServiceRequest?>(null) }
    var reviewOffersFor by remember { mutableStateOf<ServiceRequest?>(null) }
    var proofOrder by remember { mutableStateOf<ServiceOrder?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Work & Community Services",
                subtitle = "Skill-ranked matching and verified order milestones. No escrow payment gateway is live yet.",
                primaryActionLabel = "Request help",
                primaryActionTag = "services_request_btn",
                onPrimaryAction = { showRequestDialog = true },
                secondaryActionLabel = "Skill profile",
                onSecondaryAction = { showSkillDialog = true }
            )
        }

        persisted.serviceProfile?.let { sp ->
            item {
                GaigsCard(highlighted = true) {
                    Text("Your Skill Profile: ${sp.title}", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                    Text("${sp.coverage} · Rate: ${sp.rate.ifBlank { "Negotiable" }}", style = MaterialTheme.typography.bodySmall, color = GaigsText)
                    if (sp.description.isNotBlank()) Text(sp.description, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                }
            }
        }

        item {
            Text("Ranked Requests (${ranked.size})", style = MaterialTheme.typography.titleMedium, color = GaigsText)
        }

        if (ranked.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.WorkOutline,
                    title = "No open service requests",
                    message = "Post a neighborhood repair, engineering, tutoring, or logistics request to test matching and offers.",
                    actionLabel = "Request help",
                    onAction = { showRequestDialog = true }
                )
            }
        } else {
            items(ranked, key = { it.request.id }) { item ->
                val req = item.request
                val offersCount = persisted.serviceOffers.count { it.requestId == req.id }
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(req.title, style = MaterialTheme.typography.titleMedium, color = GaigsText, modifier = Modifier.weight(1f))
                        GaigsTagPill("Match ${item.matchScore}", PillTone.CYAN)
                    }
                    Text(req.description, style = MaterialTheme.typography.bodyMedium, color = GaigsMuted)
                    Text("Budget: ${req.budgetMinor / 100} ${req.currency} · ${req.city} · Offers: $offersCount · Status: ${req.status}", style = MaterialTheme.typography.bodySmall, color = GaigsCyanSoft)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (req.status == "open") {
                            OutlinedButton(onClick = { offerTarget = req }, border = BorderStroke(1.dp, GaigsLine), modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Send offer", color = GaigsText)
                            }
                            if (offersCount > 0) {
                                Button(
                                    onClick = { reviewOffersFor = req },
                                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Review offers ($offersCount)") }
                            }
                        }
                    }
                }
            }
        }

        if (persisted.serviceOrders.isNotEmpty()) {
            item { Text("Active Service Orders", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
            items(persisted.serviceOrders, key = { it.id }) { order ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(order.title, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                        GaigsTagPill(order.status.uppercase(), PillTone.GOLD)
                    }
                    Text("Provider: ${order.providerName} · Settlement: ${order.settlementStatus}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    if (order.proofNote.isNotBlank()) Text("Proof note: ${order.proofNote}", style = MaterialTheme.typography.bodySmall, color = GaigsGreen)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (MarketplaceLogic.canTransition(order.status, "in_progress")) {
                            OutlinedButton(onClick = { viewModel.advanceOrder(order.id, "start") }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Start work", color = GaigsText)
                            }
                        }
                        if (MarketplaceLogic.canTransition(order.status, "submitted")) {
                            Button(onClick = { proofOrder = order }, colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg), modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Submit proof")
                            }
                        }
                        if (MarketplaceLogic.canTransition(order.status, "completed")) {
                            Button(onClick = { viewModel.advanceOrder(order.id, "complete") }, colors = ButtonDefaults.buttonColors(containerColor = GaigsGreen, contentColor = GaigsBg), modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Accept completion")
                            }
                        }
                        if (MarketplaceLogic.canTransition(order.status, "disputed")) {
                            TextButton(onClick = { viewModel.advanceOrder(order.id, "dispute", "Scope review requested") }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Dispute", color = GaigsRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRequestDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var budget by remember { mutableStateOf("5000") }
        var scope by remember { mutableStateOf("city") }
        AlertDialog(
            onDismissRequest = { showRequestDialog = false },
            containerColor = GaigsPanel,
            title = { Text("Request Help or Skill", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Service needed (3+ chars)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Details & location expectations (10+ chars)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = budget, onValueChange = { budget = it.filter(Char::isDigit) }, label = { Text("Budget estimate (PKR)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = scope == "city", onClick = { scope = "city" }, label = { Text("City") }, modifier = Modifier.heightIn(min = 48.dp))
                        FilterChip(selected = scope == "global", onClick = { scope = "global" }, label = { Text("Global") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showRequestDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.publishServiceRequest(title, desc, budget.toLongOrNull() ?: 0L, scope)
                        showRequestDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Publish", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showSkillDialog) {
        val current = persisted.serviceProfile
        var title by remember { mutableStateOf(current?.title.orEmpty()) }
        var coverage by remember { mutableStateOf(current?.coverage ?: "Within my city") }
        var rate by remember { mutableStateOf(current?.rate.orEmpty()) }
        var desc by remember { mutableStateOf(current?.description.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showSkillDialog = false },
            containerColor = GaigsPanel,
            title = { Text("Your Skill Profile", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Primary skill / trade") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = coverage, onValueChange = { coverage = it }, label = { Text("Coverage area") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Typical rate") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Experience summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showSkillDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveSkillProfile(title, coverage, rate, desc)
                        showSkillDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save profile") }
            }
        )
    }

    offerTarget?.let { req ->
        var amt by remember { mutableStateOf((req.budgetMinor / 100).coerceAtLeast(1000).toString()) }
        var days by remember { mutableStateOf("3") }
        var msg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { offerTarget = null },
            containerColor = GaigsPanel,
            title = { Text("Send Offer · ${req.title}", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it.filter(Char::isDigit) }, label = { Text("Offer amount (PKR)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = days, onValueChange = { days = it.filter(Char::isDigit) }, label = { Text("Estimated days (1-365)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("Deliverables plan (5+ chars)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { offerTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitServiceOffer(req.id, amt.toLongOrNull() ?: 0L, days.toIntOrNull() ?: 3, msg)
                        offerTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Send offer") }
            }
        )
    }

    reviewOffersFor?.let { req ->
        val offers = persisted.serviceOffers.filter { it.requestId == req.id }
        AlertDialog(
            onDismissRequest = { reviewOffersFor = null },
            containerColor = GaigsPanel,
            title = { Text("Offers for ${req.title}", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    offers.forEach { o ->
                        Surface(shape = MaterialTheme.shapes.small, color = GaigsPanel2, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${o.providerName} · ${o.amountMinor / 100} ${o.currency} · ${o.estimatedDays}d", color = GaigsText, fontWeight = FontWeight.Bold)
                                Text(o.message, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                                Button(
                                    onClick = {
                                        viewModel.selectServiceOffer(req.id, o.id)
                                        reviewOffersFor = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GaigsGreen, contentColor = GaigsBg),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Select offer") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { reviewOffersFor = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close", color = GaigsCyan) }
            }
        )
    }

    proofOrder?.let { order ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { proofOrder = null },
            containerColor = GaigsPanel,
            title = { Text("Submit Work Proof", color = GaigsText) },
            text = {
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Completion note / reference") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            },
            dismissButton = { TextButton(onClick = { proofOrder = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.advanceOrder(order.id, "submit", note)
                        proofOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Submit") }
            }
        )
    }
}
