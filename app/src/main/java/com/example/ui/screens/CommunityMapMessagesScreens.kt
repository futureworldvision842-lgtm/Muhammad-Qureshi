package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.crypto.HashChain
import com.example.domain.logic.CommunityLogic
import com.example.domain.logic.ConstitutionLogic
import com.example.domain.model.Community
import com.example.domain.model.MembershipRequest
import com.example.domain.model.SocietyPetition
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel
import kotlin.math.roundToInt

@Composable
fun rememberCoarseLocationRequester(
    onLocationFound: (Double, Double) -> Unit,
    onDeniedOrUnavailable: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current

    @SuppressLint("MissingPermission")
    fun readLocationNow() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        if (loc != null) {
            onLocationFound(loc.latitude, loc.longitude)
        } else {
            onDeniedOrUnavailable("Coarse location is enabled, but no cached fix is available yet.")
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) readLocationNow()
        else onDeniedOrUnavailable("Location permission denied; coordinates remain uncollected.")
    }

    return {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) readLocationNow() else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}

@Composable
fun CommunitiesScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    val user = persisted.user
    val requestLocation = rememberCoarseLocationRequester(
        onLocationFound = { lat, lng -> viewModel.setDeviceLocation(lat, lng) },
        onDeniedOrUnavailable = { viewModel.showToast(it) }
    )
    val sorted = remember(persisted.communities, user?.lat, user?.lng) {
        persisted.communities.sortedBy { c ->
            CommunityLogic.distanceKm(user?.lat, user?.lng, c.lat, c.lng) ?: Double.MAX_VALUE
        }
    }
    var showRegister by remember { mutableStateOf(false) }
    var joinTarget by remember { mutableStateOf<Community?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Nearby Communities & Societies",
                subtitle = "Register a society, sort nearby societies privately, or send an encrypted residence join request.",
                primaryActionLabel = "Register society",
                primaryActionTag = "communities_register_btn",
                onPrimaryAction = { showRegister = true },
                secondaryActionLabel = "Use my location",
                onSecondaryAction = requestLocation
            )
        }

        if (user?.lat != null && user.lng != null) {
            item {
                ProofBannerBox(
                    title = "Approximate sorting active (~100 m)",
                    detail = "Coordinates ${user.lat}, ${user.lng} stay on this device unless you opt in.",
                    tone = PillTone.CYAN
                )
            }
        }

        if (sorted.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Groups,
                    title = "No communities registered yet",
                    message = "Register your residential society, university circle, or neighborhood committee to manage membership honestly.",
                    actionLabel = "Register society",
                    onAction = { showRegister = true }
                )
            }
        } else {
            items(sorted, key = { it.id }) { com ->
                val dist = CommunityLogic.distanceKm(user?.lat, user?.lng, com.lat, com.lng)
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(com.name, style = MaterialTheme.typography.titleMedium, color = GaigsText, modifier = Modifier.weight(1f))
                        GaigsTagPill(com.level, PillTone.CYAN)
                    }
                    Text(
                        "${com.location} · members: ${com.members ?: "—"}${if (dist != null) " · ${dist.roundToInt()} km away" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GaigsMuted
                    )
                    if (com.purpose.isNotBlank()) Text(com.purpose, style = MaterialTheme.typography.bodyMedium, color = GaigsText.copy(alpha = 0.9f))
                    OutlinedButton(
                        onClick = { joinTarget = com },
                        border = BorderStroke(1.dp, GaigsLine),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Request to join", color = GaigsCyan)
                    }
                }
            }
        }
    }

    if (showRegister) {
        var name by remember { mutableStateOf("") }
        var loc by remember { mutableStateOf("${user?.city.orEmpty()} ${user?.country.orEmpty()}".trim()) }
        var purpose by remember { mutableStateOf("") }
        var level by remember { mutableStateOf("Society") }
        var shareCenter by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showRegister = false },
            containerColor = GaigsPanel,
            title = { Text("Register Community / Society", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Society name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Location / city") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Society", "City", "Interest", "Company").forEach { lvl ->
                            FilterChip(selected = level == lvl, onClick = { level = lvl }, label = { Text(lvl) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("Civic purpose") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    if (user?.lat != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = shareCenter, onCheckedChange = { shareCenter = it })
                            Text("Include rounded community center pin", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showRegister = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.registerCommunity(name, loc, purpose, level, shareCenter)
                        showRegister = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Register", fontWeight = FontWeight.Bold) }
            }
        )
    }

    joinTarget?.let { com ->
        var residenceStatus by remember { mutableStateOf("Resident") }
        var area by remember { mutableStateOf("") }
        var evidenceRef by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { joinTarget = null },
            containerColor = GaigsPanel,
            title = { Text("Request Membership · ${com.name}", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No CNIC or phone number required. Provide an area/block and private review note.", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    OutlinedTextField(value = residenceStatus, onValueChange = { residenceStatus = it }, label = { Text("Residence status") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Block / street (private)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = evidenceRef, onValueChange = { evidenceRef = it }, label = { Text("Utility bill / neighbor ref") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { joinTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.requestJoinCommunity(com.id, residenceStatus, area, evidenceRef)
                        joinTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Submit request") }
            }
        )
    }
}

@Composable
fun CommunityAdminScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var reviewTarget by remember { mutableStateOf<Pair<MembershipRequest, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Society Administration",
                subtitle = "Pending membership reviews, role assignments, moderation reports, and append-only audit logs."
            )
        }

        item { Text("Membership Requests (${persisted.membershipRequests.size})", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
        if (persisted.membershipRequests.isEmpty()) {
            item {
                ProofBannerBox("No pending join requests", "Requests submitted from Communities appear here with mandatory review reasons.", PillTone.NEUTRAL)
            }
        } else {
            items(persisted.membershipRequests, key = { it.id }) { req ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${req.userName} · ${req.communityName}", style = MaterialTheme.typography.titleSmall, color = GaigsText)
                        GaigsTagPill(req.status.uppercase(), if (req.status == "active") PillTone.GREEN else PillTone.GOLD)
                    }
                    Text("${req.residenceStatus} · Area: ${req.area} · Ref: ${req.evidenceRef}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    if (req.status == "pending" || req.status == "needs_more_evidence") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.reviewMembership(req.id, "approved", "Residence verified") },
                                colors = ButtonDefaults.buttonColors(containerColor = GaigsGreen, contentColor = GaigsBg),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Approve") }
                            OutlinedButton(
                                onClick = { reviewTarget = req to "needs_more_evidence" },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Ask evidence", color = GaigsGold) }
                            TextButton(
                                onClick = { reviewTarget = req to "rejected" },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Reject", color = GaigsRed) }
                        }
                    }
                }
            }
        }

        item { Text("Active Members (${persisted.communityMembers.size})", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
        items(persisted.communityMembers, key = { "${it.communityId}_${it.userId}" }) { m ->
            GaigsCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(m.userName, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                        Text("Joined: ${m.joinedAt}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    }
                    GaigsTagPill(m.role, PillTone.CYAN)
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CommunityLogic.roles.forEach { role ->
                        FilterChip(
                            selected = m.role == role,
                            onClick = { viewModel.changeMemberRole(m.communityId, m.userId, role) },
                            label = { Text(role) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        if (persisted.contentReports.isNotEmpty()) {
            item { Text("Content Moderation Queue", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
            items(persisted.contentReports, key = { it.id }) { rep ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Post ${rep.postId}", style = MaterialTheme.typography.titleSmall, color = GaigsText)
                        GaigsTagPill(rep.status, PillTone.GOLD)
                    }
                    Text(rep.reason, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    if (rep.status == "open") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.resolveContentReport(rep.id, "no_violation") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("No violation", color = GaigsGreen) }
                            OutlinedButton(onClick = { viewModel.resolveContentReport(rep.id, "restricted") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Restrict", color = GaigsRed) }
                        }
                    }
                }
            }
        }

        item { Text("Append-Only Audit Trail (${persisted.communityAudits.size})", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
        items(persisted.communityAudits.take(15), key = { it.id }) { log ->
            GaigsCard {
                Text("${log.action} · ${log.actorName}", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                Text(log.details, style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
        }
    }

    reviewTarget?.let { (req, decision) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            containerColor = GaigsPanel,
            title = { Text("Provide Mandatory Reason", color = GaigsText) },
            text = {
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason for $decision") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            },
            dismissButton = { TextButton(onClick = { reviewTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reviewMembership(req.id, decision, reason)
                        reviewTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Confirm") }
            }
        )
    }
}

@Composable
fun ConstitutionScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var showPetitionDialog by remember { mutableStateOf(false) }
    var evaluateTarget by remember { mutableStateOf<SocietyPetition?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "GAIGS Constitution",
                subtitle = "Version ${ConstitutionLogic.VERSION} — hard separation between public clerks and reserved member sovereignty.",
                primaryActionLabel = "Start petition",
                primaryActionTag = "constitution_petition_btn",
                onPrimaryAction = { showPetitionDialog = true }
            )
        }

        item {
            GaigsCard {
                Text("Constitutional Parameters", style = MaterialTheme.typography.titleMedium, color = GaigsCyanSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChipBox("Min founders", ConstitutionLogic.FORMATION_MIN_FOUNDERS.toString(), Modifier.weight(1f))
                    MetricChipBox("Formation quorum", "${ConstitutionLogic.FORMATION_QUORUM_PERCENT.toInt()}%", Modifier.weight(1f))
                    MetricChipBox("Recall trigger", "${ConstitutionLogic.RECALL_PETITION_PERCENT.toInt()}%", Modifier.weight(1f))
                }
            }
        }

        item {
            GaigsCard {
                Text("Clerk Permitted vs Reserved Member Powers", style = MaterialTheme.typography.titleMedium, color = GaigsText)
                Text("Clerk duties: ${ConstitutionLogic.CLERK_ACTIONS.joinToString(", ") { it.replace('_', ' ') }}", style = MaterialTheme.typography.bodySmall, color = GaigsGreen)
                Text("Strictly forbidden to admins/AI: ${ConstitutionLogic.RESERVED_ACTIONS.joinToString(", ") { it.replace('_', ' ') }}", style = MaterialTheme.typography.bodySmall, color = GaigsRed)
            }
        }

        item { Text("Society Formation Petitions (${persisted.societyPetitions.size})", style = MaterialTheme.typography.titleMedium, color = GaigsText) }
        if (persisted.societyPetitions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Gavel,
                    title = "No active formation petitions",
                    message = "Start a constitution-backed petition requiring 10 verified founders and independent boundary checks.",
                    actionLabel = "Start petition",
                    onAction = { showPetitionDialog = true }
                )
            }
        } else {
            items(persisted.societyPetitions, key = { it.id }) { pet ->
                GaigsCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(pet.name, style = MaterialTheme.typography.titleMedium, color = GaigsText)
                        GaigsTagPill("${pet.founders.size}/${ConstitutionLogic.FORMATION_MIN_FOUNDERS} founders", PillTone.GOLD)
                    }
                    Text("${pet.area} · ${pet.purpose}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.joinFormationPetition(pet.id, "Resident proof ref") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Sign petition", color = GaigsCyan) }
                        Button(
                            onClick = { evaluateTarget = pet },
                            colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Formation audit") }
                    }
                }
            }
        }
    }

    if (showPetitionDialog) {
        var name by remember { mutableStateOf("") }
        var area by remember { mutableStateOf("") }
        var center by remember { mutableStateOf("Sector center") }
        var purpose by remember { mutableStateOf("") }
        var ev by remember { mutableStateOf("Boundary map ref") }
        AlertDialog(
            onDismissRequest = { showPetitionDialog = false },
            containerColor = GaigsPanel,
            title = { Text("Start Formation Petition", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Proposed society name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Boundary description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = center, onValueChange = { center = it }, label = { Text("Center landmark") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("Charter purpose") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ev, onValueChange = { ev = it }, label = { Text("Founder residence reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showPetitionDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.startFormationPetition(name, area, center, purpose, ev)
                        showPetitionDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Create petition") }
            }
        )
    }

    evaluateTarget?.let { pet ->
        val eval = ConstitutionLogic.evaluateFormation(pet.founders, pet.boundaryEvidence, pet.overlapResolved)
        AlertDialog(
            onDismissRequest = { evaluateTarget = null },
            containerColor = GaigsPanel,
            title = { Text("Constitution Audit · ${pet.name}", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GaigsTagPill(if (eval.passed) "ELIGIBLE" else "INCOMPLETE", if (eval.passed) PillTone.GREEN else PillTone.GOLD)
                    eval.reasons.forEach { reason ->
                        Text("• $reason", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { evaluateTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close", color = GaigsCyan) }
            }
        )
    }
}

@Composable
fun MessagesScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var tab by remember { mutableIntStateOf(0) } // 0 = Private DMs, 1 = Public Rooms
    var peerName by remember { mutableStateOf("Steward Coordinator") }
    var dmText by remember { mutableStateOf("") }
    var selectedRoom by remember { mutableStateOf("society") }
    var roomText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageHeader(
            title = "Hybrid Messaging",
            subtitle = "Private peer-chained messages & scoped community rooms with SHA-256 receipts."
        )

        TabRow(selectedTabIndex = tab, containerColor = GaigsPanel2, contentColor = GaigsCyan) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, modifier = Modifier.heightIn(min = 48.dp), text = { Text("Private DMs") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, modifier = Modifier.heightIn(min = 48.dp), text = { Text("Public Rooms") })
        }

        if (tab == 0) {
            OutlinedTextField(
                value = peerName,
                onValueChange = { peerName = it },
                label = { Text("Peer display name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (persisted.privateMessages.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.MarkChatUnread,
                            title = "No private messages yet",
                            message = "Messages are hash-chained with SHA-256 receipts on this device."
                        )
                    }
                } else {
                    items(persisted.privateMessages, key = { it.id }) { m ->
                        GaigsCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${m.senderName} → ${m.recipientName}", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                                GaigsTagPill(m.status, PillTone.GREEN)
                            }
                            Text(m.text, style = MaterialTheme.typography.bodyMedium, color = GaigsText)
                            Text("Receipt: ${HashChain.shortHash(m.receipt, 16)}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = dmText, onValueChange = { dmText = it }, label = { Text("Write private message") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    onClick = { viewModel.sendPrivateMessage(peerName, dmText); dmText = "" },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Send") }
            }
        } else {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("society", "city", "country", "global").forEach { room ->
                    FilterChip(
                        selected = selectedRoom == room,
                        onClick = { selectedRoom = room },
                        label = { Text(room.replaceFirstChar { it.uppercase() }) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            val roomMsgs = persisted.roomMessages.filter { it.roomType == selectedRoom }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (roomMsgs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Forum,
                            title = "No messages in $selectedRoom room",
                            message = "Post a scoped update for members in this tier."
                        )
                    }
                } else {
                    items(roomMsgs, key = { it.id }) { rm ->
                        GaigsCard {
                            Text("${rm.senderName} · ${rm.roomKey}", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                            Text(rm.text, style = MaterialTheme.typography.bodyMedium, color = GaigsText)
                            Text("Chain: ${HashChain.shortHash(rm.receipt, 16)}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = roomText, onValueChange = { roomText = it }, label = { Text("Message $selectedRoom room") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    onClick = { viewModel.sendRoomMessage(selectedRoom, roomText); roomText = "" },
                    colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Post") }
            }
        }
    }
}

@Composable
fun MapScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    val user = persisted.user
    val requestLocation = rememberCoarseLocationRequester(
        onLocationFound = { lat, lng -> viewModel.setDeviceLocation(lat, lng) },
        onDeniedOrUnavailable = { viewModel.showToast(it) }
    )

    val communityPins = persisted.communities.filter { it.lat != null && it.lng != null }
    val postPins = persisted.posts.filter { it.lat != null && it.lng != null }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Community & Action Map",
                subtitle = "Privacy-first spatial view: only rounded (~100 m) community & opted-in post coordinates render here.",
                primaryActionLabel = "Update device location",
                primaryActionTag = "map_location_btn",
                onPrimaryAction = requestLocation
            )
        }

        item {
            GaigsCard {
                Text("Spatial Coordinate Radar", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridColor = Color(0xFF20384F)
                        val stepX = size.width / 6f
                        val stepY = size.height / 4f
                        for (i in 1..5) {
                            drawLine(gridColor, Offset(stepX * i, 0f), Offset(stepX * i, size.height), strokeWidth = 1f)
                        }
                        for (j in 1..3) {
                            drawLine(gridColor, Offset(0f, stepY * j), Offset(size.width, stepY * j), strokeWidth = 1f)
                        }

                        fun mapPoint(lat: Double, lng: Double): Offset {
                            val x = (((lng + 180.0) / 360.0) * size.width).toFloat().coerceIn(16f, size.width - 16f)
                            val y = (((90.0 - lat) / 180.0) * size.height).toFloat().coerceIn(16f, size.height - 16f)
                            return Offset(x, y)
                        }

                        communityPins.forEach { c ->
                            val pt = mapPoint(c.lat!!, c.lng!!)
                            drawCircle(color = GaigsGold, radius = 10f, center = pt)
                        }
                        postPins.forEach { p ->
                            val pt = mapPoint(p.lat!!, p.lng!!)
                            drawCircle(color = GaigsGreen, radius = 8f, center = pt)
                        }
                        if (user?.lat != null && user.lng != null) {
                            val me = mapPoint(user.lat, user.lng)
                            drawCircle(color = GaigsCyan.copy(alpha = 0.25f), radius = 26f, center = me)
                            drawCircle(color = GaigsCyan, radius = 10f, center = me)
                        }
                    }
                    if (user?.lat == null && communityPins.isEmpty() && postPins.isEmpty()) {
                        Text(
                            text = "No coordinates saved yet — tap 'Update device location' to plot your approximate ~100 m marker privately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GaigsMuted,
                            modifier = Modifier.align(Alignment.Center).padding(16.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChipBox("Your pin", if (user?.lat != null) "${user.lat}, ${user.lng}" else "Private / Unset", Modifier.weight(1f))
                    MetricChipBox("Societies", communityPins.size.toString(), Modifier.weight(1f))
                    MetricChipBox("Posts", postPins.size.toString(), Modifier.weight(1f))
                }
            }
        }
    }
}
