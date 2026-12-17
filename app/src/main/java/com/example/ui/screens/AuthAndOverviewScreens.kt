package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.GaigsRoute
import com.example.domain.model.GaigsScope
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel
import java.time.LocalTime

@Composable
fun AuthScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Create, 1=Login, 2=Preview
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Pakistan") }
    var city by remember { mutableStateOf("Islamabad") }
    var showStory by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GaigsBg)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = GaigsPanel,
                    border = BorderStroke(1.dp, GaigsLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_gaigs_world_hero),
                                contentDescription = stringResource(id = R.string.cd_world_hero),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(GaigsBg.copy(alpha = 0.45f))
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                GaigsTagPill("NEWDAWN CIVIC OS", PillTone.CYAN)
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = GaigsText
                                )
                                Text(
                                    text = stringResource(id = R.string.tagline),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GaigsText.copy(alpha = 0.9f)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GaigsTagPill("NO CNIC / NO PHONE", PillTone.GREEN)
                                GaigsTagPill("SHA-256 RECEIPTS", PillTone.GOLD)
                            }
                            Text(
                                text = "One transparent workspace for scoped community action, rules-engine governance, milestone accountability, and Personal JARVIS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = GaigsMuted
                            )
                            TextButton(
                                onClick = { showStory = !showStory },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showStory) Icons.Default.ExpandLess else Icons.Default.Info,
                                    contentDescription = null,
                                    tint = GaigsCyan
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (showStory) "Hide platform design principles" else "How GAIGS protects trust & limits power",
                                    color = GaigsCyan
                                )
                            }
                            if (showStory) {
                                ProofBannerBox(
                                    title = "Three Core Boundaries",
                                    detail = "1. Votes & moderation are rule-bound — no admin or AI can alter a ballot.\n2. Preview GCR balances are simulation units — never presented as bank money.\n3. Private drafts stay on-device with Android Keystore AES-256-GCM encryption.",
                                    tone = PillTone.CYAN
                                )
                            }
                        }
                    }
                }
            }

            item {
                GaigsCard(highlighted = true) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = GaigsPanel2,
                        contentColor = GaigsCyan
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("auth_tab_register"),
                            text = { Text("Create account") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("auth_tab_login"),
                            text = { Text("Log in") }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("auth_tab_preview"),
                            text = { Text("Preview") }
                        )
                    }

                    if (!uiState.authError.isNullOrBlank()) {
                        ProofBannerBox(
                            title = "Authentication check",
                            detail = uiState.authError,
                            tone = PillTone.RED
                        )
                    }

                    when (selectedTab) {
                        0 -> {
                            Text(
                                text = "Connect to shared gaigs-api account (no CNIC or phone collected).",
                                style = MaterialTheme.typography.bodySmall,
                                color = GaigsMuted
                            )
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Full name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_name_input")
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password (min 10 chars)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = country,
                                    onValueChange = { country = it },
                                    label = { Text("Country") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("City") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = { viewModel.registerAccount(name, email, password, country, city) },
                                enabled = !uiState.authBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("auth_register_button")
                            ) {
                                if (uiState.authBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = GaigsBg)
                                } else {
                                    Text("Create GAIGS account", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        1 -> {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_login_email_input")
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_login_password_input")
                            )
                            Button(
                                onClick = { viewModel.loginAccount(email, password) },
                                enabled = !uiState.authBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("auth_login_button")
                            ) {
                                if (uiState.authBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = GaigsBg)
                                } else {
                                    Text("Log in to GAIGS", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        else -> {
                            ProofBannerBox(
                                title = "INTERACTIVE DEMO · PRIVATE DEVICE MODE",
                                detail = "Explore all workspaces, cryptographic receipt chains, Humanity Lab simulation, and Personal JARVIS immediately. Records stay encrypted on this device unless you create a shared account.",
                                tone = PillTone.GOLD
                            )
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Display name (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = country,
                                    onValueChange = { country = it },
                                    label = { Text("Country") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("City") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = { viewModel.enterPreviewMode(name, country, city) },
                                colors = ButtonDefaults.buttonColors(containerColor = GaigsGreen, contentColor = GaigsBg),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("auth_preview_button")
                            ) {
                                Text("Enter Interactive Preview", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OverviewScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    val user = persisted.user
    val scope = GaigsScope.fromKey(persisted.scope)
    val greeting = remember {
        val h = LocalTime.now().hour
        when {
            h < 12 -> "Good morning"
            h < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val isShared = viewModel.isCloudConnected()
    val topVisited = viewModel.topWorkspaces()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            CapabilityStrip(
                badge = if (isShared) "CONNECTED API" else "INTERACTIVE DEMO",
                tone = if (isShared) PillTone.GREEN else PillTone.GOLD,
                headline = if (isShared) "Connected to shared gaigs-api" else "Private device preview mode",
                detail = if (isShared) {
                    "Shared posts, proposals, and GCR ledger sync with D1 backend."
                } else {
                    "All drafts & SHA-256 receipts stay on this device until you sign in."
                }
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, GaigsCyan.copy(alpha = 0.28f)),
                color = GaigsPanel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(gaigsHeroBrush())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$greeting, ${user?.name?.ifBlank { "Member" } ?: "Member"}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = GaigsText
                            )
                            Text(
                                text = "${scope.label} scope · ${user?.city.orEmpty()} ${user?.country.orEmpty()}".trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = GaigsMuted
                            )
                        }
                        GaigsTagPill(
                            text = "${persisted.wallet.available} GCR",
                            tone = if (isShared) PillTone.GREEN else PillTone.GOLD
                        )
                    }

                    val openVoteCount = persisted.proposals.count { it.status.equals("voting", ignoreCase = true) }
                    Text(
                        text = if (openVoteCount > 0) {
                            "Next move: $openVoteCount decision(s) open for your ballot receipt, or inspect live public mission signals."
                        } else {
                            "Next move: Share an observation in Action Feed, inspect Mission Desk, or start a society proposal."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = GaigsText.copy(alpha = 0.92f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.openPostDraft(scope = scope.label) },
                            colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("overview_new_post")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Post update", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.navigate(GaigsRoute.Governance) },
                            border = BorderStroke(1.dp, GaigsLine),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("overview_decide")
                        ) {
                            Text("Vote ($openVoteCount)", color = GaigsText)
                        }
                    }
                }
            }
        }

        if (topVisited.isNotEmpty()) {
            item {
                GaigsCard {
                    Text("Adaptive home · Frequent workspaces", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        topVisited.forEach { (label, visits) ->
                            GaigsTagPill("$label ($visits)", PillTone.CYAN)
                        }
                    }
                }
            }
        }

        item {
            Text("Core Workspaces", style = MaterialTheme.typography.titleMedium, color = GaigsText)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTileButton(
                        icon = Icons.Default.DynamicFeed,
                        title = "Action Feed",
                        subtitle = "${persisted.posts.size} transparent posts",
                        accent = GaigsCyan,
                        testTag = "tile_feed",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.Feed) }
                    QuickTileButton(
                        icon = Icons.Default.HowToVote,
                        title = "Governance",
                        subtitle = "${persisted.proposals.size} decisions",
                        accent = GaigsGreen,
                        testTag = "tile_governance",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.Governance) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTileButton(
                        icon = Icons.Default.Construction,
                        title = "Projects",
                        subtitle = "${persisted.projects.size} milestone plans",
                        accent = GaigsGold,
                        testTag = "tile_projects",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.Projects) }
                    QuickTileButton(
                        icon = Icons.Default.WorkOutline,
                        title = "Work & Skills",
                        subtitle = "${persisted.serviceRequests.size} requests",
                        accent = GaigsBlue,
                        testTag = "tile_services",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.Services) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTileButton(
                        icon = Icons.Default.Public,
                        title = "Mission Desk",
                        subtitle = "NASA EONET & GDACS",
                        accent = GaigsOrange,
                        testTag = "tile_mission",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.MissionDesk) }
                    QuickTileButton(
                        icon = Icons.Default.SmartToy,
                        title = "Personal JARVIS",
                        subtitle = "${persisted.jarvisMemories.size} encrypted notes",
                        accent = GaigsCyanSoft,
                        testTag = "tile_jarvis",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.JarvisHub) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTileButton(
                        icon = Icons.Default.PlayCircleOutline,
                        title = "Video & Library",
                        subtitle = "260+ creator resources",
                        accent = GaigsGreen,
                        testTag = "tile_library",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.Library) }
                    QuickTileButton(
                        icon = Icons.Default.Science,
                        title = "Humanity Lab",
                        subtitle = "Resilience grid sim",
                        accent = GaigsGold,
                        testTag = "tile_lab",
                        modifier = Modifier.weight(1f)
                    ) { viewModel.navigate(GaigsRoute.HumanityLab) }
                }
            }
        }

        item {
            GaigsCard {
                Text("Network Metrics", style = MaterialTheme.typography.titleMedium, color = GaigsText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChipBox("Proposals", persisted.proposals.size.toString(), Modifier.weight(1f))
                    MetricChipBox("Ballots", persisted.ballotReceipts.size.toString(), Modifier.weight(1f))
                    MetricChipBox("Societies", persisted.communities.size.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChipBox("Ledger entries", persisted.transactions.size.toString(), Modifier.weight(1f))
                    MetricChipBox("Eligible turnout", "—", Modifier.weight(1f))
                    MetricChipBox("Messages", (persisted.privateMessages.size + persisted.roomMessages.size).toString(), Modifier.weight(1f))
                }
            }
        }

        item {
            GaigsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Communities Preview", style = MaterialTheme.typography.titleMedium, color = GaigsText)
                    TextButton(
                        onClick = { viewModel.navigate(GaigsRoute.Communities) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Explore", color = GaigsCyan)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = GaigsCyan, modifier = Modifier.size(16.dp))
                    }
                }
                if (persisted.communities.isEmpty()) {
                    Text(
                        text = "No communities registered locally yet. Open Communities to register your society or request membership.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GaigsMuted
                    )
                } else {
                    persisted.communities.take(3).forEach { com ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GaigsPanel2)
                                .border(1.dp, GaigsLine, RoundedCornerShape(10.dp))
                                .clickable { viewModel.navigate(GaigsRoute.Communities) }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(com.name, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                                Text("${com.location} · members: ${com.members ?: "—"}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                            }
                            GaigsTagPill(com.level, PillTone.CYAN)
                        }
                    }
                }
            }
        }

        if (persisted.posts.isNotEmpty()) {
            item {
                Text("Latest Civic Activity", style = MaterialTheme.typography.titleMedium, color = GaigsText)
            }
            items(persisted.posts.take(3), key = { it.id }) { post ->
                GaigsCard {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(post.name, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                        GaigsTagPill(post.scope, PillTone.CYAN)
                    }
                    Text(post.text, style = MaterialTheme.typography.bodyMedium, color = GaigsText.copy(alpha = 0.9f))
                    Text("${post.type} · ${post.time}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                }
            }
        }

        item {
            ProofBannerBox(
                title = "Transparency & Capability Boundaries",
                detail = "Simulation credits (GCR) are not real fiat money. Unverified member tallies display '—' until an eligible roster is connected. Every local vote, transfer, and message emits a deterministic SHA-256 chain receipt.",
                tone = PillTone.NEUTRAL
            )
        }
    }
}
