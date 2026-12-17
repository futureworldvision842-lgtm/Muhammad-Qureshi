package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.crypto.HashChain
import com.example.domain.logic.GovernanceLogic
import com.example.domain.logic.SocialLogic
import com.example.domain.model.ActionPost
import com.example.domain.model.Proposal
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.GaigsUiState
import com.example.ui.viewmodel.GaigsViewModel

@Composable
fun FeedScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var showRankingDialog by remember { mutableStateOf(false) }
    var showLocalComposer by remember { mutableStateOf(false) }

    val visiblePosts = remember(
        persisted.posts,
        persisted.hiddenPostIds,
        uiState.feedFilter,
        uiState.feedMode,
        persisted.user,
        persisted.followingAuthorIds,
        persisted.savedPostIds,
        persisted.scope
    ) {
        val unhidden = persisted.posts.filter { it.id !in persisted.hiddenPostIds && it.authorId !in persisted.blockedAuthorIds }
        val filtered = SocialLogic.filterPosts(
            posts = unhidden,
            filter = uiState.feedFilter,
            city = persisted.user?.city.orEmpty(),
            following = persisted.followingAuthorIds,
            saved = persisted.savedPostIds
        )
        SocialLogic.rankPosts(filtered, persisted.user, persisted.scope, uiState.feedMode)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Transparent Action Feed",
                subtitle = "No hidden shadow-bans or ad algorithms. Every rank score shows the exact reasons.",
                primaryActionLabel = "New post",
                primaryActionTag = "feed_new_post_btn",
                onPrimaryAction = { showLocalComposer = true },
                secondaryActionLabel = "How ranking works",
                onSecondaryAction = { showRankingDialog = true }
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialLogic.feedFilters.forEach { filter ->
                    FilterChip(
                        selected = uiState.feedFilter == filter,
                        onClick = { viewModel.setFeedFilter(filter) },
                        label = { Text(filter) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Order:", style = MaterialTheme.typography.labelLarge, color = GaigsMuted)
                SocialLogic.feedModes.forEach { (key, label) ->
                    InputChip(
                        selected = uiState.feedMode == key,
                        onClick = { viewModel.setFeedMode(key) },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (visiblePosts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.DynamicFeed,
                    title = "No posts in '${uiState.feedFilter}' yet",
                    message = "Publish a field problem, project update, or evidence post, or inspect another scope filter.",
                    actionLabel = "Create first post",
                    onAction = { showLocalComposer = true }
                )
            }
        } else {
            items(visiblePosts, key = { it.post.id }) { scored ->
                PostCard(
                    post = scored.post,
                    score = scored.score,
                    reasons = scored.reasons,
                    isSaved = scored.post.id in persisted.savedPostIds,
                    isFollowing = scored.post.authorId in persisted.followingAuthorIds,
                    onReact = { viewModel.reactPost(scored.post.id) },
                    onComment = { txt -> viewModel.addComment(scored.post.id, txt) },
                    onSave = { viewModel.toggleSavePost(scored.post.id) },
                    onFollow = { viewModel.toggleFollow(scored.post.authorId) },
                    onReport = { viewModel.reportPost(scored.post.id, "Flagged for society moderation") }
                )
            }
        }
    }

    if (showRankingDialog) {
        AlertDialog(
            onDismissRequest = { showRankingDialog = false },
            containerColor = GaigsPanel,
            title = { Text("Transparent Feed Weights", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Default 'For you' score adds up 5 public signals (no private DMs or financial telemetry used):",
                        style = MaterialTheme.typography.bodySmall,
                        color = GaigsMuted
                    )
                    SocialLogic.RANK_WEIGHTS.forEach { (factor, weight) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(factor.replaceFirstChar { it.uppercase() }, color = GaigsText)
                            Text("$weight%", color = GaigsCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        "Author diversity keeps at most 1 consecutive post per author across top slots.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GaigsMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRankingDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Close", color = GaigsCyan)
                }
            }
        )
    }

    if (showLocalComposer) {
        PostComposerDialog(
            initialScope = uiState.persisted.scope.replaceFirstChar { it.uppercase() },
            hasApproxCoords = persisted.user?.lat != null,
            onDismiss = { showLocalComposer = false },
            onSubmit = { type, scope, text, location, mediaUri, shareCoords ->
                viewModel.createPost(type, scope, text, location, mediaUri, shareCoords)
                showLocalComposer = false
            }
        )
    }
}

@Composable
private fun PostCard(
    post: ActionPost,
    score: Int,
    reasons: List<String>,
    isSaved: Boolean,
    isFollowing: Boolean,
    onReact: () -> Unit,
    onComment: (String) -> Unit,
    onSave: () -> Unit,
    onFollow: () -> Unit,
    onReport: () -> Unit
) {
    var commentText by remember { mutableStateOf("") }
    var showComments by remember { mutableStateOf(false) }

    GaigsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(post.name, style = MaterialTheme.typography.titleSmall, color = GaigsText)
                Text("${post.type} · ${post.location.ifBlank { post.scope }} · ${post.time}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
            }
            GaigsTagPill(post.scope, PillTone.CYAN)
        }

        Text(post.text, style = MaterialTheme.typography.bodyMedium, color = GaigsText)

        if (post.mediaUri.isNotBlank()) {
            AsyncImage(
                model = Uri.parse(post.mediaUri),
                contentDescription = stringResource(id = R.string.cd_attach_media),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rank $score${if (reasons.isNotEmpty()) " · ${reasons.joinToString(", ")}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = GaigsCyanSoft,
                modifier = Modifier.weight(1f)
            )
            if (post.verified) GaigsTagPill("VERIFIED", PillTone.GREEN)
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onReact,
                border = BorderStroke(1.dp, GaigsLine),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = GaigsCyan)
                Spacer(Modifier.width(4.dp))
                Text(
                    "${post.reaction.ifBlank { "Support" }} (${post.reactionCount})",
                    color = GaigsText
                )
            }
            OutlinedButton(
                onClick = { showComments = !showComments },
                border = BorderStroke(1.dp, GaigsLine),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Reply (${post.comments.size})", color = GaigsText)
            }
            OutlinedButton(
                onClick = onSave,
                border = BorderStroke(1.dp, GaigsLine),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isSaved) "Saved" else "Save", color = if (isSaved) GaigsGold else GaigsText)
            }
            OutlinedButton(
                onClick = onFollow,
                border = BorderStroke(1.dp, GaigsLine),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isFollowing) "Following" else "Follow", color = GaigsText)
            }
            TextButton(onClick = onReport, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Report", color = GaigsRed)
            }
        }

        if (showComments) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                post.comments.forEach { c ->
                    Text("${c.authorName}: ${c.text}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        label = { Text("Add public reply") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onComment(commentText)
                            commentText = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Send")
                    }
                }
            }
        }
    }
}

@Composable
fun PostComposerDialog(
    initialTitle: String = "",
    initialText: String = "",
    initialLocation: String = "",
    initialScope: String = "Global",
    hasApproxCoords: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (type: String, scope: String, text: String, location: String, mediaUri: String, shareCoords: Boolean) -> Unit
) {
    val types = listOf("Problem", "Discussion", "Evidence", "Project update", "Learning", "Skill needed", "News")
    val scopes = listOf("Society", "City", "Country", "Global")
    var type by remember { mutableStateOf(types.first()) }
    var scope by remember { mutableStateOf(if (initialScope in scopes) initialScope else "Society") }
    var text by remember { mutableStateOf(listOf(initialTitle, initialText).filter { it.isNotBlank() }.joinToString("\n\n")) }
    var location by remember { mutableStateOf(initialLocation) }
    var mediaUri by remember { mutableStateOf("") }
    var shareCoords by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) mediaUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GaigsPanel,
        title = { Text("Publish Action Post", color = GaigsText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category & Scope", style = MaterialTheme.typography.labelLarge, color = GaigsMuted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { item ->
                        FilterChip(
                            selected = type == item,
                            onClick = { type = item },
                            label = { Text(item) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    scopes.forEach { s ->
                        FilterChip(
                            selected = scope == s,
                            onClick = { scope = s },
                            label = { Text(s) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("What happened or needs civic action?") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("post_text_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Neighborhood / city (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                    border = BorderStroke(1.dp, GaigsLine),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = stringResource(id = R.string.cd_attach_media), tint = GaigsCyan)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (mediaUri.isBlank()) "Attach photo or video (Photo Picker)" else "Media selected",
                        color = GaigsText
                    )
                }
                if (hasApproxCoords) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = shareCoords, onCheckedChange = { shareCoords = it })
                        Text("Attach rounded (~100 m) pin to Action Map", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = GaigsMuted)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(type, scope, text, location, mediaUri, shareCoords) },
                colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                modifier = Modifier.heightIn(min = 48.dp).testTag("post_submit_btn")
            ) {
                Text("Publish", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun GovernanceScreen(
    uiState: GaigsUiState,
    viewModel: GaigsViewModel
) {
    val persisted = uiState.persisted
    var showCreateDialog by remember { mutableStateOf(false) }
    var inspectProposal by remember { mutableStateOf<Proposal?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "Governed Decisions",
                subtitle = "Published quorum rules, evidence checks, and SHA-256 ballot receipts. Nobody can alter a ballot.",
                primaryActionLabel = "New proposal",
                primaryActionTag = "gov_new_proposal_btn",
                onPrimaryAction = { showCreateDialog = true }
            )
        }

        item {
            GaigsCard {
                Text("Active Rules Engine (${GovernanceLogic.VERSION})", style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                GovernanceLogic.rules.values.forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(r.label, style = MaterialTheme.typography.bodySmall, color = GaigsText)
                        Text(
                            "${r.quorumPercent.toInt()}% quorum · ${r.approvalPercent.toInt()}% pass",
                            style = MaterialTheme.typography.bodySmall,
                            color = GaigsMuted
                        )
                    }
                }
            }
        }

        if (persisted.proposals.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.HowToVote,
                    title = "No proposals yet",
                    message = "Open a new governed proposal or enable sample records in Settings to test voting rules and SHA-256 ballot receipts.",
                    actionLabel = "Create proposal",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(persisted.proposals, key = { it.id }) { prop ->
                val userChoice = persisted.votes[prop.id]
                val totalCast = prop.yes + prop.no + prop.abstain
                val turnout = if (prop.eligibleCount != null && prop.eligibleCount > 0) {
                    val tally = GovernanceLogic.tally(prop.yes, prop.no, prop.abstain, prop.eligibleCount, prop.ruleKey)
                    "${tally.turnoutPercent}% (${prop.eligibleCount} eligible)"
                } else {
                    "— (eligible roster untracked)"
                }
                val isVotingOpen = GovernanceLogic.normalizeStatus(prop.status) == "voting"

                GaigsCard(highlighted = userChoice != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GaigsTagPill(prop.scope, PillTone.CYAN)
                            GaigsTagPill(prop.status.uppercase(), if (isVotingOpen) PillTone.GREEN else PillTone.GOLD)
                        }
                        if (prop.budget > 0) {
                            Text("Target: ${prop.budget}", style = MaterialTheme.typography.labelMedium, color = GaigsGold)
                        }
                    }

                    Text(prop.title, style = MaterialTheme.typography.titleMedium, color = GaigsText)
                    Text(prop.summary, style = MaterialTheme.typography.bodyMedium, color = GaigsMuted)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricChipBox("Yes", prop.yes.toString(), Modifier.weight(1f))
                        MetricChipBox("No", prop.no.toString(), Modifier.weight(1f))
                        MetricChipBox("Abstain", prop.abstain.toString(), Modifier.weight(1f))
                    }

                    Text(
                        text = "Turnout: $turnout · Cast: $totalCast · Rule: ${GovernanceLogic.ruleFor(prop.ruleKey).label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GaigsMuted
                    )

                    if (userChoice != null) {
                        ProofBannerBox(
                            title = "Your ballot recorded: ${userChoice.uppercase()}",
                            detail = persisted.ballotReceipts.lastOrNull { it.proposalId == prop.id }?.let {
                                "Receipt SHA-256: ${HashChain.shortHash(it.hash, 18)}"
                            } ?: "Ballot saved.",
                            tone = PillTone.GREEN
                        )
                    } else if (isVotingOpen) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.castVote(prop.id, "yes") },
                                colors = ButtonDefaults.buttonColors(containerColor = GaigsGreen, contentColor = GaigsBg),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vote_yes_${prop.id}")
                            ) { Text("Vote Yes", fontWeight = FontWeight.Bold) }
                            OutlinedButton(
                                onClick = { viewModel.castVote(prop.id, "no") },
                                border = BorderStroke(1.dp, GaigsRed.copy(alpha = 0.6f)),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vote_no_${prop.id}")
                            ) { Text("No", color = GaigsRed) }
                            OutlinedButton(
                                onClick = { viewModel.castVote(prop.id, "abstain") },
                                border = BorderStroke(1.dp, GaigsLine),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Abstain", color = GaigsText) }
                        }
                    }

                    TextButton(
                        onClick = { inspectProposal = prop },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Inspect rules & eligibility audit", color = GaigsCyan)
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ProposalComposerDialog(
            onDismiss = { showCreateDialog = false },
            onSubmit = { title, ruleKey, scope, summary, evidence, budget ->
                viewModel.createProposal(title, ruleKey, scope, summary, evidence, budget)
                showCreateDialog = false
            }
        )
    }

    inspectProposal?.let { p ->
        val rule = GovernanceLogic.ruleFor(p.ruleKey)
        AlertDialog(
            onDismissRequest = { inspectProposal = null },
            containerColor = GaigsPanel,
            title = { Text("Proposal Audit Details", color = GaigsText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(p.title, style = MaterialTheme.typography.titleSmall, color = GaigsCyanSoft)
                    Text("Rules version: ${p.rulesVersion}", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    Text("Required discussion: ${rule.discussionHours}h · Voting: ${rule.votingHours}h", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    Text("Quorum: ${rule.quorumPercent}% · Pass threshold: ${rule.approvalPercent}%", style = MaterialTheme.typography.bodySmall, color = GaigsMuted)
                    Text("Evidence note: ${p.evidenceSummary.ifBlank { p.eligibilityNote }}", style = MaterialTheme.typography.bodySmall, color = GaigsText)
                    if (p.projectWalletId != null) {
                        Text("Project wallet link: ${p.projectWalletId}", style = MaterialTheme.typography.bodySmall, color = GaigsGreen)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectProposal = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Close", color = GaigsCyan)
                }
            }
        )
    }
}

@Composable
fun ProposalComposerDialog(
    initialTitle: String = "",
    onDismiss: () -> Unit,
    onSubmit: (title: String, ruleKey: String, scope: String, summary: String, evidence: String, budget: Long) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var summary by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("0") }
    var scope by remember { mutableStateOf("Society") }
    var ruleKey by remember { mutableStateOf("standard") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GaigsPanel,
        title = { Text("New Governed Proposal", color = GaigsText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Proposal title (5+ chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("proposal_title_input")
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Society", "City", "Country", "Global").forEach { s ->
                        FilterChip(selected = scope == s, onClick = { scope = s }, label = { Text(s) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GovernanceLogic.rules.values.forEach { r ->
                        FilterChip(selected = ruleKey == r.key, onClick = { ruleKey = r.key }, label = { Text(r.key) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Action plan & measurable goal (20+ chars)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("proposal_summary_input")
                )
                OutlinedTextField(
                    value = evidence,
                    onValueChange = { evidence = it },
                    label = { Text("Supporting evidence link or facts (5+ chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it.filter(Char::isDigit) },
                    label = { Text("Target budget (0 if policy only)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = GaigsMuted) }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title, ruleKey, scope, summary, evidence, budgetText.toLongOrNull() ?: 0L) },
                colors = ButtonDefaults.buttonColors(containerColor = GaigsCyan, contentColor = GaigsBg),
                modifier = Modifier.heightIn(min = 48.dp).testTag("proposal_submit_btn")
            ) {
                Text("Open proposal", fontWeight = FontWeight.Bold)
            }
        }
    )
}
